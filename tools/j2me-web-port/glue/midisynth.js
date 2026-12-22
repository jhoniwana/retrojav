/* ============================================================================
 * C4DSynth — Sintetizador "General MIDI lite" + reproductor de Standard MIDI
 * File (SMF) en JavaScript puro sobre Web Audio API.
 * Port web de Collider 4D (subagente 3: audio/música).
 *
 * Fichero AUTOCONTENIDO: sin módulos ES, sin imports, sin dependencias.
 * Pensado para inlinearse dentro de un único HTML servido desde file://.
 *
 * API pública (NINGUNA función lanza excepciones; todo error -> console.warn):
 *   C4DSynth.init()             -> AudioContext|null (lazy; master 0.7 -> comp -> destino)
 *   C4DSynth.ctx()              -> AudioContext|null
 *   C4DSynth.load(name, b64)    -> duración en segundos (>=0) | -1 si falla el parseo
 *   C4DSynth.play(name, loop)   -> bool (loop: -1 = infinito, N = N+1 pasadas)
 *   C4DSynth.stop()             -> void (corta voces, timers y estados)
 *   C4DSynth.setVolume(v)       -> void (0..100, master)
 *   C4DSynth.isPlaying()        -> bool
 *   C4DSynth.__test(bytes)      -> {events,duration,noteOns,programs,channels}
 *                                  Parser PURO (sin audio). null si el SMF no vale.
 *
 * Limitaciones asumidas (GM "lite"): solo division ticks-per-quarter (SMPTE se
 * sustituye por 480), meta/sysex distintos de tempo/fin se saltan, aftertouch
 * ignorado. "events" cuenta note-on/off, program, CC y pitch-bend (el tempo se
 * pliega al mapa de tempos y no se cuenta como evento).
 * ==========================================================================*/
var C4DSynth = (function () {
  'use strict';

  // ------------------------------------------------------------------
  // Estado interno
  // ------------------------------------------------------------------
  var _ctx = null;          // AudioContext (lazy)
  var _master = null;       // GainNode maestro
  var _comp = null;         // DynamicsCompressorNode
  var _noiseBuf = null;     // AudioBuffer de ruido blanco (1 s, lazy)
  var _songs = {};          // name -> { events, duration, ... }
  var _volume = 70;         // volumen master 0..100 (0.7 por defecto)

  // Reproducción
  var _timer = null;        // setInterval del scheduler
  var _song = null;         // canción en curso
  var _loopCount = 0;       // -1 = infinito, N = N+1 pasadas
  var _playsDone = 0;       // pasadas completadas
  var _cycleStart = 0;      // tiempo ctx de inicio de la pasada actual
  var _evIndex = 0;         // índice del próximo evento a programar
  var _playing = false;     // música activa (false durante el drenaje de colas)

  var _voices = [];         // voces vivas (programadas o sonando)
  var _voiceId = 0;
  var _channels = null;     // array de 16 estados de canal

  var MAX_VOICES = 24;      // polifonía máxima
  var LOOKAHEAD = 0.15;     // antelación de programación (s)
  var TICK_MS = 25;         // periodo del scheduler (ms)
  var DEFAULT_USPQ = 500000;// µs por negra por defecto

  function warn(tag, e) {
    try { console.warn('[C4DSynth] ' + tag + ': ' + (e && e.message ? e.message : e)); }
    catch (e2) { /* noop */ }
  }

  // ------------------------------------------------------------------
  // Grafo de audio: init / ctx / ruido / volumen
  // ------------------------------------------------------------------
  function init() {
    try {
      if (_ctx) {
        if (_ctx.state === 'suspended' && _ctx.resume) { try { _ctx.resume(); } catch (e2) { /* noop */ } }
        return _ctx;
      }
      var AC = null;
      if (typeof window !== 'undefined') AC = window.AudioContext || window.webkitAudioContext;
      if (!AC && typeof AudioContext !== 'undefined') AC = AudioContext;
      if (!AC) { console.warn('[C4DSynth] init: Web Audio API no disponible'); return null; }
      _ctx = new AC();
      // Cadena master: masterGain(0.7) -> DynamicsCompressor -> destination
      _master = _ctx.createGain();
      _master.gain.value = _volume / 100;
      _comp = _ctx.createDynamicsCompressor();
      try {
        _comp.threshold.value = -18; _comp.knee.value = 20;
        _comp.ratio.value = 6; _comp.attack.value = 0.004; _comp.release.value = 0.18;
      } catch (e3) { /* parámetros por defecto */ }
      _master.connect(_comp);
      _comp.connect(_ctx.destination);
      if (_ctx.state === 'suspended' && _ctx.resume) { try { _ctx.resume(); } catch (e4) { /* noop */ } }
      return _ctx;
    } catch (e) { warn('init', e); _ctx = null; _master = null; return null; }
  }

  function ctx() { return _ctx; }

  function noiseBuffer() {
    if (_noiseBuf || !_ctx) return _noiseBuf;
    try {
      var sr = _ctx.sampleRate;
      var buf = _ctx.createBuffer(1, sr, sr); // 1 segundo de ruido blanco
      var d = buf.getChannelData(0);
      for (var i = 0; i < d.length; i++) d[i] = Math.random() * 2 - 1;
      _noiseBuf = buf;
    } catch (e) { warn('ruido', e); _noiseBuf = null; }
    return _noiseBuf;
  }

  function setVolume(v) {
    try {
      var n = Number(v);
      if (isNaN(n)) return;
      if (n < 0) n = 0; else if (n > 100) n = 100;
      _volume = n;
      if (_master && _ctx) {
        try { _master.gain.setTargetAtTime(n / 100, _ctx.currentTime, 0.02); }
        catch (e2) { _master.gain.value = n / 100; }
      }
    } catch (e) { warn('setVolume', e); }
  }

  // ------------------------------------------------------------------
  // Canales: estado (programa/CC/bend) + nodos (panner -> gain)
  // ------------------------------------------------------------------
  function resetChannels() {
    _channels = [];
    for (var i = 0; i < 16; i++) {
      _channels.push({
        program: 0, cc7: 100, cc10: 64, cc11: 127, bend: 8192,
        sustain: false, sustained: [], nodes: null
      });
    }
  }

  function resetChannelValues(t) {
    if (!_channels) return;
    for (var i = 0; i < 16; i++) {
      var st = _channels[i];
      st.program = 0; st.cc7 = 100; st.cc10 = 64; st.cc11 = 127;
      st.bend = 8192; st.sustain = false; st.sustained = [];
      if (st.nodes) applyChannelParams(i, t);
    }
  }

  function ensureChannelNodes(ch) {
    var st = _channels[ch];
    if (!st || !_ctx || !_master) return null;
    if (st.nodes) return st.nodes;
    try {
      var gain = _ctx.createGain();
      gain.gain.value = (st.cc7 / 127) * (st.cc11 / 127); // CC7 * expresión
      var pan = null;
      if (typeof _ctx.createStereoPanner === 'function') {
        pan = _ctx.createStereoPanner();
        pan.pan.value = (st.cc10 / 127) * 2 - 1;
        pan.connect(gain);
      }
      gain.connect(_master);
      st.nodes = { gain: gain, pan: pan };
    } catch (e) { warn('canal ' + ch, e); st.nodes = null; return null; }
    return st.nodes;
  }

  function applyChannelParams(ch, t) {
    var st = _channels[ch];
    if (!st || !st.nodes) return;
    try { st.nodes.gain.gain.setValueAtTime((st.cc7 / 127) * (st.cc11 / 127), t); }
    catch (e) { /* noop */ }
    if (st.nodes.pan) {
      try { st.nodes.pan.pan.setValueAtTime((st.cc10 / 127) * 2 - 1, t); }
      catch (e2) { /* noop */ }
    }
  }

  function disposeChannelNodes() {
    if (!_channels) return;
    for (var i = 0; i < _channels.length; i++) {
      var n = _channels[i] && _channels[i].nodes;
      if (n) {
        try { if (n.pan) n.pan.disconnect(); } catch (e) { /* noop */ }
        try { n.gain.disconnect(); } catch (e2) { /* noop */ }
        _channels[i].nodes = null;
      }
    }
  }

  // ------------------------------------------------------------------
  // Recetas GM-lite por familia de programa (8 programas por familia)
  // OS(tipo, semitonos relativos, desafinación cents, mezcla)
  // a=attack, d=tau de decay, s=sustain (0..1), r=release (s), g=ganancia
  // ------------------------------------------------------------------
  function OS(type, semi, det, g) { return { type: type, semi: semi, det: det, g: g }; }

  function recipeFor(prog) {
    var fam = prog >> 3;
    switch (fam) {
      case 0: // 0-7 piano: triangle + sine, decay medio
        return { oscs: [OS('triangle', 0, 0, 1), OS('sine', 0, 0, 0.5)], a: 0.004, d: 0.35, s: 0.25, r: 0.25, g: 0.9 };
      case 1: // 8-15 percusión cromática: square con decay corto
        return { oscs: [OS('square', 0, 0, 0.6)], a: 0.002, d: 0.12, s: 0.10, r: 0.10, g: 0.7 };
      case 2: // 16-23 órgano: senos aditivos sostenidos (1, 2ª, 3ª)
        return { oscs: [OS('sine', 0, 0, 1), OS('sine', 12, 0, 0.45), OS('sine', 19, 0, 0.22)], a: 0.012, d: 0.05, s: 0.85, r: 0.09, g: 0.8 };
      case 3: // 24-31 guitarra: sawtooth "pluck"
        return { oscs: [OS('sawtooth', 0, 0, 0.8)], a: 0.005, d: 0.10, s: 0.15, r: 0.12, g: 0.7 };
      case 4: // 32-39 bajo: sine+triangle una octava abajo
        return { oscs: [OS('sine', -12, 0, 1), OS('triangle', -12, 0, 0.5)], a: 0.004, d: 0.25, s: 0.35, r: 0.15, g: 0.9 };
      case 5: // 40-47 cuerdas: 2 saw desafinados ±6 cents, attack lento
        return { oscs: [OS('sawtooth', 0, -6, 0.5), OS('sawtooth', 0, 6, 0.5)], a: 0.15, d: 0.10, s: 0.80, r: 0.30, g: 0.6 };
      case 6: // 48-55 ensemble: pad de 3 saw
        return { oscs: [OS('sawtooth', 0, -8, 0.4), OS('sawtooth', 0, 8, 0.4), OS('sawtooth', 12, 0, 0.25)], a: 0.30, d: 0.10, s: 0.85, r: 0.45, g: 0.55 };
      case 7: // 56-63 metales: saw, attack medio
        return { oscs: [OS('sawtooth', 0, 0, 0.8), OS('sawtooth', 0, 7, 0.3)], a: 0.07, d: 0.10, s: 0.75, r: 0.20, g: 0.7 };
      case 8: case 9: // 64-79 cañas/flautas: sine+triangle suave
        return { oscs: [OS('sine', 0, 0, 0.8), OS('triangle', 0, 0, 0.35)], a: 0.05, d: 0.08, s: 0.85, r: 0.18, g: 0.7 };
      case 10: case 11: // 80-95 synth lead/pad: saw+square
        return { oscs: [OS('sawtooth', 0, 0, 0.5), OS('square', 0, 7, 0.28)], a: 0.008, d: 0.08, s: 0.80, r: 0.25, g: 0.6 };
      default: // 96-127 resto: sawtooth con envolvente por defecto
        return { oscs: [OS('sawtooth', 0, 0, 0.75)], a: 0.01, d: 0.20, s: 0.60, r: 0.20, g: 0.65 };
    }
  }

  // ------------------------------------------------------------------
  // Voces melódicas
  // ------------------------------------------------------------------
  function currentLevel(v, t) {
    // Nivel analítico de la envolvente en el instante t (para cortes suaves)
    if (t <= v.t0) return 0;
    var aEnd = v.t0 + v.a;
    if (t < aEnd) return v.peak * (t - v.t0) / v.a;
    var sus = v.peak * v.sus;
    var d = v.d || 0.01;
    return sus + (v.peak - sus) * Math.exp(-(t - aEnd) / d);
  }

  function stopOscs(v, when) {
    if (v.stopped) return;
    v.stopped = true;
    for (var i = 0; i < v.oscs.length; i++) {
      try { v.oscs[i].stop(when); } catch (e) { /* ya parado */ }
    }
  }

  function release(v, t) {
    // Note-off: rampa de release en el tiempo absoluto t
    if (v.released || v.drum || !v.env) return;
    v.released = true;
    try {
      var lvl = Math.max(0.0001, currentLevel(v, t));
      var g = v.env.gain;
      g.cancelScheduledValues(t);          // anula attack/decay pendientes
      g.setValueAtTime(lvl, t);            // fija el nivel actual (termina el setTarget)
      g.linearRampToValueAtTime(0.0001, t + v.rel);
      stopOscs(v, t + v.rel + 0.03);
      v.end = t + v.rel + 0.05;
    } catch (e) {
      try { stopOscs(v, t + 0.1); } catch (e2) { /* noop */ }
      v.end = t + 0.1;
    }
  }

  function kill(v) {
    // Corte rápido (stop, robo de voz, all-sound-off)
    try {
      var now = _ctx ? _ctx.currentTime : 0;
      if (v.env && !v.drum) {
        var lvl = Math.max(0.0001, currentLevel(v, now));
        try { v.env.gain.cancelScheduledValues(now); } catch (e2) { /* noop */ }
        try {
          v.env.gain.setValueAtTime(lvl, now);
          v.env.gain.linearRampToValueAtTime(0.0001, now + 0.025);
        } catch (e3) { /* noop */ }
      }
      stopOscs(v, now + 0.06);
      v.released = true;
      v.killed = true;
      v.end = Math.min(v.end, now + 0.1);
    } catch (e) { warn('kill', e); }
  }

  function activeMelodic() {
    var n = 0;
    for (var i = 0; i < _voices.length; i++) {
      var v = _voices[i];
      if (!v.released && !v.drum) n++;
    }
    return n;
  }

  function stealOldest() {
    // Roba la voz melódica activa más antigua; si no hay, la más antigua cualquiera
    var best = null, i, v;
    for (i = 0; i < _voices.length; i++) {
      v = _voices[i];
      if (v.drum || v.released) continue;
      if (!best || v.t0 < best.t0) best = v;
    }
    if (!best) {
      for (i = 0; i < _voices.length; i++) {
        v = _voices[i];
        if (!best || v.t0 < best.t0) best = v;
      }
    }
    if (best) kill(best);
  }

  function noteOn(ch, note, vel, t) {
    if (!_ctx || !_master || !_channels) return;
    if (ch === 9) { drumHit(note, vel, t); return; } // canal 10 = percusión GM
    var st = _channels[ch];
    if (!st || note < 0 || note > 127) return;
    // Polifonía máxima: robar la voz más antigua
    var guard = 0;
    while (activeMelodic() >= MAX_VOICES && guard++ < 40) stealOldest();
    // Re-trigger: cortar una nota igual anterior que siga sonando
    for (var r = _voices.length - 1; r >= 0; r--) {
      var pv = _voices[r];
      if (pv.ch === ch && pv.note === note && !pv.released && !pv.drum) { release(pv, t); break; }
    }
    var nodes = ensureChannelNodes(ch);
    if (!nodes) return;
    var out = nodes.pan || nodes.gain;
    var rec = recipeFor(st.program);
    var env = _ctx.createGain(); // gain de envolvente de la voz
    env.connect(out);
    var freq = 440 * Math.pow(2, (note - 69) / 12);
    var bendCents = ((st.bend - 8192) / 8192) * 200;   // ±2 semitonos
    var peak = Math.max(0.02, vel / 127) * rec.g;        // velocity -> ganancia
    var oscs = [], baseDet = [];
    for (var i = 0; i < rec.oscs.length; i++) {
      var os = rec.oscs[i];
      try {
        var osc = _ctx.createOscillator();
        osc.type = os.type;
        osc.frequency.value = freq * Math.pow(2, os.semi / 12);
        osc.detune.value = os.det + bendCents;
        var mix = _ctx.createGain();
        mix.gain.value = os.g;
        osc.connect(mix);
        mix.connect(env);
        osc.start(t);
        oscs.push(osc);
        baseDet.push(os.det);
      } catch (e) { warn('nota', e); }
    }
    if (oscs.length === 0) { try { env.disconnect(); } catch (e4) { /* noop */ } return; }
    // ADSR: attack lineal, decay exponencial hasta sustain
    var g = env.gain;
    g.setValueAtTime(0.0001, t);
    g.linearRampToValueAtTime(peak, t + rec.a);
    g.setTargetAtTime(Math.max(0.0001, peak * rec.s), t + rec.a, rec.d);
    _voices.push({
      id: ++_voiceId, ch: ch, note: note, t0: t, end: t + 30, // tope de seguridad
      peak: peak, a: rec.a, d: rec.d, sus: rec.s, rel: rec.r,
      oscs: oscs, baseDet: baseDet, env: env,
      drum: false, released: false, sustained: false, killed: false, stopped: false
    });
  }

  function noteOff(ch, note, t) {
    if (ch === 9) return; // percusión: one-shot, sin note-off
    var st = _channels[ch];
    if (!st) return;
    for (var i = _voices.length - 1; i >= 0; i--) {
      var v = _voices[i];
      if (v.ch === ch && v.note === note && !v.released && !v.drum) {
        if (st.sustain) { v.sustained = true; st.sustained.push(v); } // pedal abajo: aplazar
        else release(v, t);
        return;
      }
    }
  }

  function releaseChannel(ch, t) {
    for (var i = 0; i < _voices.length; i++) {
      var v = _voices[i];
      if (v.ch === ch && !v.released) release(v, t);
    }
    if (_channels[ch]) _channels[ch].sustained = [];
  }

  function killChannel(ch) {
    for (var i = 0; i < _voices.length; i++) {
      if (_voices[i].ch === ch) kill(_voices[i]);
    }
    if (_channels[ch]) _channels[ch].sustained = [];
  }

  function releaseAll(t) {
    // Fin de pasada: corta (con release) notas colgadas
    for (var i = 0; i < _voices.length; i++) {
      if (!_voices[i].released) release(_voices[i], t);
    }
    if (_channels) {
      for (var c = 0; c < 16; c++) if (_channels[c]) _channels[c].sustained = [];
    }
  }

  // ------------------------------------------------------------------
  // Percusión GM (canal 10): percusión one-shot con ruido pre-renderizado
  // ------------------------------------------------------------------
  function drumHit(note, vel, t) {
    try {
      if (!_ctx || !_master) return;
      var nodes = ensureChannelNodes(9);
      if (!nodes) return;
      var out = nodes.pan || nodes.gain;
      var g = Math.max(0.05, vel / 127);
      var srcs = [];
      var endT = t + 0.1;
      var env = _ctx.createGain(); // gantera por golpe (permite desconectar al purgar)
      env.gain.value = 1;
      env.connect(out);
      // Tono con caída de pitch (bombo, toms...)
      function tone(type, f0, f1, drop, dur, gain) {
        var osc = _ctx.createOscillator();
        var gn = _ctx.createGain();
        osc.type = type;
        osc.frequency.setValueAtTime(f0, t);
        if (f1 > 0 && f1 !== f0) osc.frequency.exponentialRampToValueAtTime(f1, t + drop);
        gn.gain.setValueAtTime(gain * g, t);
        gn.gain.exponentialRampToValueAtTime(0.0001, t + dur);
        osc.connect(gn); gn.connect(env);
        osc.start(t);
        srcs.push(osc);
        if (t + dur + 0.03 > endT) endT = t + dur + 0.03;
      }
      // Ráfaga de ruido blanco filtrado (caja, hats, crash, clap...)
      function noise(filt, freq, q, dur, gain, delay) {
        var nb = noiseBuffer();
        if (!nb) return;
        var t0 = t + (delay || 0);
        var src = _ctx.createBufferSource();
        src.buffer = nb;
        var f = _ctx.createBiquadFilter();
        f.type = filt; f.frequency.value = freq; f.Q.value = q;
        var gn = _ctx.createGain();
        gn.gain.setValueAtTime(gain * g, t0);
        gn.gain.exponentialRampToValueAtTime(0.0001, t0 + dur);
        src.connect(f); f.connect(gn); gn.connect(env);
        // trozo aleatorio del buffer de 1 s para no repetir el mismo ruido
        src.start(t0, Math.random() * 0.5, dur + 0.03);
        srcs.push(src);
        if (t0 + dur + 0.03 > endT) endT = t0 + dur + 0.03;
      }
      switch (note) {
        case 35: case 36: // bombo
          tone('sine', 150, 45, 0.12, 0.45, 1.0); break;
        case 38: case 40: // caja
          noise('bandpass', 1800, 0.9, 0.20, 0.9);
          tone('triangle', 240, 160, 0.08, 0.12, 0.5);
          break;
        case 42: case 44: // hi-hat cerrado / pedal
          noise('highpass', 8000, 0.7, note === 42 ? 0.055 : 0.09, 0.5); break;
        case 46: // hi-hat abierto
          noise('highpass', 7200, 0.7, 0.38, 0.45); break;
        case 49: // crash
          noise('highpass', 4800, 0.5, 1.3, 0.8); break;
        case 51: case 59: // ride
          noise('highpass', 9000, 0.6, 0.9, 0.35);
          tone('sine', 3300, 0, 0, 0.4, 0.06);
          break;
        case 39: case 63: // clap: ráfagas de ruido
          noise('bandpass', 1500, 1.2, 0.10, 0.7, 0);
          noise('bandpass', 1500, 1.2, 0.10, 0.7, 0.012);
          noise('bandpass', 1500, 1.2, 0.22, 0.8, 0.024);
          break;
        case 41: tone('sine', 95, 60, 0.20, 0.35, 0.9); break;  // tom grave
        case 43: tone('sine', 115, 70, 0.20, 0.32, 0.9); break;
        case 45: tone('sine', 135, 85, 0.18, 0.30, 0.9); break;
        case 47: tone('sine', 165, 100, 0.16, 0.28, 0.9); break;
        case 48: tone('sine', 195, 120, 0.14, 0.25, 0.9); break;
        case 50: tone('sine', 230, 140, 0.12, 0.22, 0.9); break; // tom agudo
        case 37: noise('bandpass', 3200, 1.5, 0.06, 0.6); break; // palo lateral
        case 56: case 62: noise('bandpass', 2500, 1.0, 0.09, 0.4); break; // cencerro
        default: tone('sine', 320, 180, 0.08, 0.12, 0.5); break;
      }
      _voices.push({
        id: ++_voiceId, ch: 9, note: note, t0: t, end: endT,
        oscs: srcs, env: env, drum: true,
        released: true, sustained: false, killed: false, stopped: false
      });
    } catch (e) { warn('percusión', e); }
  }

  // ------------------------------------------------------------------
  // Despacho de eventos MIDI (en tiempo absoluto programado)
  // ------------------------------------------------------------------
  function handleEvent(ev, when) {
    if (!_channels) return;
    var st = _channels[ev.ch];
    if (!st) return;
    switch (ev.type) {
      case 'on': noteOn(ev.ch, ev.note, ev.vel, when); break;
      case 'off': noteOff(ev.ch, ev.note, when); break;
      case 'prog': if (ev.ch !== 9) st.program = ev.prog & 0x7F; break;
      case 'cc': handleCC(ev.ch, ev.cc, ev.val, when); break;
      case 'bend': handleBend(ev.ch, ev.val, when); break;
    }
  }

  function handleCC(ch, cc, val, t) {
    var st = _channels[ch];
    if (!st) return;
    var i;
    switch (cc) {
      case 7: st.cc7 = val; applyChannelParams(ch, t); break;   // volumen de canal
      case 10: st.cc10 = val; applyChannelParams(ch, t); break; // pan
      case 11: st.cc11 = val; applyChannelParams(ch, t); break; // expresión
      case 64: // sustain pedal
        st.sustain = val >= 64;
        if (!st.sustain) {
          for (i = 0; i < st.sustained.length; i++) release(st.sustained[i], t);
          st.sustained = [];
        }
        break;
      case 120: killChannel(ch); break;      // all sound off (corte duro)
      case 121: // reset all controllers (básico)
        st.cc7 = 100; st.cc10 = 64; st.cc11 = 127; st.bend = 8192;
        st.sustain = false; st.sustained = [];
        applyChannelParams(ch, t);
        break;
      case 123: releaseChannel(ch, t); break; // all notes off
      default: break; // resto de CC ignorados
    }
  }

  function handleBend(ch, val, t) {
    var st = _channels[ch];
    if (!st) return;
    st.bend = val; // 14 bits, 8192 = centro
    var cents = ((val - 8192) / 8192) * 200; // ±2 semitonos
    for (var i = 0; i < _voices.length; i++) {
      var v = _voices[i];
      if (v.ch !== ch || v.drum || v.released) continue;
      for (var j = 0; j < v.oscs.length; j++) {
        try { v.oscs[j].detune.setTargetAtTime(cents + (v.baseDet ? v.baseDet[j] : 0), t, 0.008); }
        catch (e) { /* noop */ }
      }
    }
  }

  // ------------------------------------------------------------------
  // Scheduler: setInterval(25 ms) + antelación de 150 ms
  // ------------------------------------------------------------------
  function purgeVoices(now) {
    var keep = [];
    for (var i = 0; i < _voices.length; i++) {
      var v = _voices[i];
      if (v.end > now - 0.1) { keep.push(v); continue; }
      if (v.env) { try { v.env.disconnect(); } catch (e) { /* noop */ } }
    }
    _voices = keep;
  }

  function cleanup() {
    if (_timer) { clearInterval(_timer); _timer = null; }
    for (var i = 0; i < _voices.length; i++) {
      if (_voices[i].env) { try { _voices[i].env.disconnect(); } catch (e) { /* noop */ } }
    }
    _voices = [];
    disposeChannelNodes();
    _song = null;
    _evIndex = 0;
    _playsDone = 0;
  }

  function schedulerTick() {
    try {
      if (!_ctx || !_master) return;
      var now = _ctx.currentTime;
      // Si el navegador mantiene el contexto suspendado, intentar reanudar
      if (_ctx.state === 'suspended' && _ctx.resume) {
        try { _ctx.resume(); } catch (e2) { /* noop */ }
      }
      purgeVoices(now);
      if (!_playing) {
        // Fin natural: drenar colas hasta que no quede nada sonando
        if (_voices.length === 0) cleanup();
        return;
      }
      if (!_song) { _playing = false; cleanup(); return; }
      var horizon = now + LOOKAHEAD;
      var evs = _song.events;
      var guard = 0;
      while (guard++ < 4096) {
        // 1) Programar eventos de la pasada actual dentro del horizonte
        while (_evIndex < evs.length && _cycleStart + evs[_evIndex].time <= horizon) {
          handleEvent(evs[_evIndex], _cycleStart + evs[_evIndex].time);
          _evIndex++;
        }
        if (_evIndex < evs.length) break; // quedan eventos futuros en esta pasada
        // 2) Pasada completamente programada: ¿ha llegado su fin?
        var cycleEnd = _cycleStart + _song.duration;
        if (cycleEnd > horizon) break;
        releaseAll(cycleEnd); // corta notas colgadas en el límite del bucle
        _playsDone++;
        if (_loopCount !== -1 && _playsDone > _loopCount) {
          _playing = false; // N+1 reproducciones completadas -> drenar
          break;
        }
        // 3) Siguiente pasada desde t0 + k*duration
        _cycleStart = cycleEnd;
        _evIndex = 0;
        resetChannelValues(_cycleStart);
      }
    } catch (e) { warn('scheduler', e); }
  }

  // ------------------------------------------------------------------
  // Control de reproducción (semántica J2ME)
  // ------------------------------------------------------------------
  function stop() {
    try {
      if (!_ctx) {
        if (_timer) { clearInterval(_timer); _timer = null; }
        _voices = []; _song = null; _playing = false; _evIndex = 0; _playsDone = 0;
        return;
      }
      for (var i = 0; i < _voices.length; i++) kill(_voices[i]); // corte rápido
      _voices = [];
      if (_timer) { clearInterval(_timer); _timer = null; }
      disposeChannelNodes();
      _song = null;
      _playing = false;
      _evIndex = 0;
      _playsDone = 0;
    } catch (e) { warn('stop', e); }
  }

  function play(name, loopCount) {
    try {
      var song = _songs[name];
      if (!song) { console.warn('[C4DSynth] play: canción no cargada: ' + name); return false; }
      if (!(song.duration > 0.01)) { console.warn('[C4DSynth] play: duración nula: ' + name); return false; }
      if (!init()) { console.warn('[C4DSynth] play: Web Audio no disponible'); return false; }
      stop(); // detiene la reproducción actual (voces, timers, estados)
      var lc = Number(loopCount);
      if (typeof loopCount === 'undefined' || lc === null || isNaN(lc)) lc = 0;
      _loopCount = lc < -1 ? -1 : Math.floor(lc); // -1 infinito; N -> N+1 pasadas
      _song = song;
      _playing = true;
      _playsDone = 0;
      _evIndex = 0;
      resetChannels();
      _cycleStart = _ctx.currentTime + 0.06; // pequeña holgura inicial
      if (_timer) { clearInterval(_timer); _timer = null; }
      _timer = setInterval(schedulerTick, TICK_MS);
      schedulerTick(); // programa ya mismo los primeros ~150 ms
      return true;
    } catch (e) {
      warn('play', e);
      _playing = false;
      return false;
    }
  }

  function isPlaying() { return !!(_playing && _timer); }

  // ------------------------------------------------------------------
  // Parser SMF (puro, sin audio; lo usan load() y __test())
  // ------------------------------------------------------------------
  function parseSMF(bytes) {
    if (!bytes || bytes.length < 14) return null;
    var p = 0;
    function u8() { return p < bytes.length ? bytes[p++] : 0; }
    function u16() { var v = u8(); return (v << 8) | u8(); }
    function u32() {
      var v = u8(); v = (v << 8) | u8(); v = (v << 8) | u8();
      return ((v << 8) | u8()) >>> 0;
    }
    function tag() { return String.fromCharCode(u8(), u8(), u8(), u8()); }
    function vlq() { // delta/longitud variable (máx 4 bytes)
      var v = 0, b, n = 0;
      do { b = u8(); v = (v << 7) | (b & 0x7F); } while ((b & 0x80) && ++n < 4);
      return v;
    }

    // --- Cabecera MThd (longitud 6: formato, ntrks, division) ---
    if (tag() !== 'MThd') return null;
    var hlen = u32();
    var format = u16();
    var ntrks = u16();
    var division = u16();
    if (hlen > 6) p += hlen - 6; // cabeceras extendidas: saltar extras
    // Solo ticks-per-quarter; SMPTE (bit 0x8000) -> fallback 480
    var tpq = (division & 0x8000) ? 480 : (division > 0 ? division : 480);

    var events = [];   // lista plana (se ordena por tiempo al final)
    var tempos = [];   // cambios de tempo {tick, uspq, order}
    var maxTick = 0;
    var order = 0;     // orden de aparición (desempate estable)
    var nTracks = 0;

    // --- Chunks MTrk ---
    while (p + 8 <= bytes.length && nTracks < ntrks) {
      var id = tag();
      var len = u32();
      var end = p + len;
      if (end > bytes.length) end = bytes.length;
      if (id === 'MTrk') {
        var tick = 0;
        var running = 0; // running status
        while (p < end) {
          tick += vlq();
          if (p >= end) break;
          var status = bytes[p];
          if (status < 0x80) {
            if (!running) break; // dato sin status previo: pista corrupta
            status = running;    // usa el último status (sin consumir byte)
          } else {
            p++;
            running = (status < 0xF0) ? status : 0; // meta/sysex lo cancelan
          }
          var hi = status & 0xF0;
          var ch = status & 0x0F;
          if (status === 0xFF) { // meta evento
            var mtype = u8();
            var mlen = vlq();
            if (mtype === 0x51 && mlen >= 3 && p + 3 <= end) { // tempo µs/negra
              var uspq = (bytes[p] << 16) | (bytes[p + 1] << 8) | bytes[p + 2];
              if (uspq > 0) tempos.push({ tick: tick, uspq: uspq, order: order++ });
            } else if (mtype === 0x2F) { // fin de pista
              if (tick > maxTick) maxTick = tick;
              break;
            }
            p += mlen; // resto de meta: saltar
          } else if (status === 0xF0 || status === 0xF7) { // sysex: saltar
            p += vlq();
          } else if (hi === 0x90) { // note-on (vel 0 = note-off)
            var n1 = u8(), v1 = u8();
            events.push(v1 === 0
              ? { tick: tick, type: 'off', ch: ch, note: n1, vel: 0, order: order++ }
              : { tick: tick, type: 'on', ch: ch, note: n1, vel: v1, order: order++ });
          } else if (hi === 0x80) { // note-off
            var n2 = u8(), v2 = u8();
            events.push({ tick: tick, type: 'off', ch: ch, note: n2, vel: v2, order: order++ });
          } else if (hi === 0xB0) { // control change
            events.push({ tick: tick, type: 'cc', ch: ch, cc: u8(), val: u8(), order: order++ });
          } else if (hi === 0xC0) { // program change
            events.push({ tick: tick, type: 'prog', ch: ch, prog: u8(), order: order++ });
          } else if (hi === 0xE0) { // pitch bend 14 bits
            var lo = u8(), hb = u8();
            events.push({ tick: tick, type: 'bend', ch: ch, val: (hb << 7) | lo, order: order++ });
          } else if (hi === 0xA0) { u8(); u8(); } // poly aftertouch: ignorar
          else if (hi === 0xD0) { u8(); }         // channel aftertouch: ignorar
          // Otros mensajes de sistema no aparecen en SMF: ignorar
          if (tick > maxTick) maxTick = tick;
        }
        p = end; // saltar posibles restos del chunk
        nTracks++;
      } else {
        p = end; // chunk desconocido: saltarlo entero
      }
    }
    if (nTracks === 0) return null; // sin pistas válidas

    // --- Mapa de tempos (default 500000 µs/negra) -> tabla acumulada ---
    tempos.sort(function (a, b) { return a.tick - b.tick || a.order - b.order; });
    var map = [{ tick: 0, uspq: DEFAULT_USPQ, time: 0 }];
    for (var i = 0; i < tempos.length; i++) {
      var tp = tempos[i];
      var last = map[map.length - 1];
      if (tp.tick <= last.tick) { last.uspq = tp.uspq; continue; } // mismo tick: gana el último
      var tsec = last.time + (tp.tick - last.tick) * last.uspq / (tpq * 1e6);
      map.push({ tick: tp.tick, uspq: tp.uspq, time: tsec });
    }
    function tickToSec(tick) { // búsqueda binaria del tramo de tempo
      var lo = 0, hi2 = map.length - 1, m;
      while (lo < hi2) {
        m = (lo + hi2 + 1) >> 1;
        if (map[m].tick <= tick) lo = m; else hi2 = m - 1;
      }
      var e = map[lo];
      return e.time + (tick - e.tick) * e.uspq / (tpq * 1e6);
    }

    // --- Ticks -> segundos absolutos; lista plana ordenada por tiempo ---
    for (var j = 0; j < events.length; j++) events[j].time = tickToSec(events[j].tick);
    events.sort(function (a, b) { return a.time - b.time || a.order - b.order; });
    var duration = tickToSec(maxTick);

    return { events: events, duration: duration, tpq: tpq, format: format, ntrks: nTracks, tempos: map };
  }

  // ------------------------------------------------------------------
  // Carga (base64 -> Uint8Array -> SMF) y test puro del parser
  // ------------------------------------------------------------------
  function load(name, base64) {
    try {
      if (typeof atob !== 'function') { console.warn('[C4DSynth] load: atob no disponible'); return -1; }
      var bin = atob(String(base64).replace(/\s+/g, '')); // puede lanzar: capturado
      var bytes = new Uint8Array(bin.length);
      for (var i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);
      var song = parseSMF(bytes);
      if (!song) { console.warn('[C4DSynth] load: SMF inválido: ' + name); return -1; }
      _songs[name] = song;
      return song.duration; // segundos (>= 0)
    } catch (e) { warn('load', e); return -1; }
  }

  function __test(bytes) {
    try {
      var song = parseSMF(bytes);
      if (!song) return null;
      var progs = {}, chans = {}, noteOns = 0, i, ev, k;
      for (i = 0; i < song.events.length; i++) {
        ev = song.events[i];
        if (ev.type === 'on') noteOns++;
        else if (ev.type === 'prog') progs[ev.prog] = 1;
        chans[ev.ch] = 1;
      }
      var plist = [];
      for (k in progs) if (Object.prototype.hasOwnProperty.call(progs, k)) plist.push(k | 0);
      plist.sort(function (a, b) { return a - b; });
      var nch = 0;
      for (k in chans) if (Object.prototype.hasOwnProperty.call(chans, k)) nch++;
      return {
        events: song.events.length,
        duration: song.duration,
        noteOns: noteOns,
        programs: plist,
        channels: nch
      };
    } catch (e) { warn('__test', e); return null; }
  }

  // ------------------------------------------------------------------
  // API pública
  // ------------------------------------------------------------------
  return {
    init: init,
    ctx: ctx,
    load: load,
    play: play,
    stop: stop,
    setVolume: setVolume,
    isPlaying: isPlaying,
    __test: __test
  };
})();

// Exportación: navegador (inline en HTML) y Node (tests del parser)
if (typeof window !== 'undefined') window.C4DSynth = C4DSynth;
if (typeof module !== 'undefined' && module.exports) module.exports = C4DSynth;
