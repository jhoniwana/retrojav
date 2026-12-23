/* =============================================================================
 * test-midisynth.js — Test de Node para el parser SMF de C4DSynth.
 * SOLO parser (sin audio): los 3 primeros SMF se generan en código y se
 * validan con assert; después se procesan los MIDI reales del juego y se
 * imprime una tabla (eventos / duración / noteOns / programas / canales).
 *
 * Ejecutar: node tools/j2me-web-port/tests/test-midisynth.js [midi-dir]
 * ===========================================================================*/
'use strict';

var assert = require('assert');
var fs = require('fs');
var path = require('path');

var C4DSynth = require('../glue/midisynth.js');

// ---------------------------------------------------------------------------
// Utilidades para construir SMF byte a byte
// ---------------------------------------------------------------------------
function vlq(n) { // longitud variable MIDI (1-4 bytes, MSB primero)
  var out = [n & 0x7F];
  n = Math.floor(n / 128);
  while (n > 0) {
    out.unshift((n & 0x7F) | 0x80);
    n = Math.floor(n / 128);
  }
  return out;
}
function be16(v) { return [(v >> 8) & 0xFF, v & 0xFF]; }
function be32(v) { return [(v >>> 24) & 0xFF, (v >>> 16) & 0xFF, (v >>> 8) & 0xFF, v & 0xFF]; }
function chunk(id, data) {
  var out = [id.charCodeAt(0), id.charCodeAt(1), id.charCodeAt(2), id.charCodeAt(3)];
  return out.concat(be32(data.length)).concat(data);
}
function smf(format, tpq, tracks) {
  var out = [0x4D, 0x54, 0x68, 0x64].concat(be32(6)) // "MThd", len=6
    .concat(be16(format)).concat(be16(tracks.length)).concat(be16(tpq));
  for (var i = 0; i < tracks.length; i++) out = out.concat(chunk('MTrk', tracks[i]));
  return new Uint8Array(out);
}
function cat() { // concatena números y arrays en un solo array de bytes
  var a = [];
  for (var i = 0; i < arguments.length; i++) {
    var x = arguments[i];
    if (Array.isArray(x)) a = a.concat(x); else a.push(x);
  }
  return a;
}

// ---------------------------------------------------------------------------
// (a) Formato 0: un tempo + programa + dos nota on/off. tpq=480, tempo 600000.
//     Ticks: on@0, off@480, on@480, off@960 -> 2 negras a 0.6s = 1.2s
// ---------------------------------------------------------------------------
var trackA = cat(
  vlq(0), [0xC0, 0x00],                                   // program 0 (canal 0)
  vlq(0), [0xFF, 0x51, 0x03, 0x09, 0x27, 0xC0],           // tempo 600000 µs/negra
  vlq(0), [0x90, 60, 100],                                // note on 60
  vlq(480), [0x80, 60, 64],                               // note off 60 @480
  vlq(0), [0x90, 64, 100],                                // note on 64 @480
  vlq(480), [0x80, 64, 64],                               // note off 64 @960
  vlq(0), [0xFF, 0x2F, 0x00]                              // fin de pista @960
);
var midA = smf(0, 480, [trackA]);

// ---------------------------------------------------------------------------
// (b) Formato 1: dos pistas (tempo + música) y running status. tpq=96.
//     Tempo 250000 -> negra = 0.25s. Última nota off @288 ticks = 0.75s
// ---------------------------------------------------------------------------
var trackB0 = cat(
  vlq(0), [0xFF, 0x51, 0x03, 0x03, 0xD0, 0x90],           // tempo 250000
  vlq(0), [0xFF, 0x2F, 0x00]
);
var trackB1 = cat(
  vlq(0), [0xC0, 64],                                     // program 64
  vlq(0), [0xB0, 0x07, 100],                              // CC7 = 100
  vlq(0), [0x90, 60, 127],                                // note on 60 @0
  vlq(48), [62, 127],                                     // running status: on 62 @48
  vlq(48), [64, 127],                                     // running status: on 64 @96
  vlq(96), [64, 0],                                       // on-vel0 = off 64 @192
  vlq(48), [62, 0],                                       // off 62 @240
  vlq(48), [60, 0],                                       // off 60 @288
  vlq(0), [0xFF, 0x2F, 0x00]
);
var midB = smf(1, 96, [trackB0, trackB1]);

// ---------------------------------------------------------------------------
// (c) Formato 0 multi-tempo con delta-times varlen largos (2 y 3 bytes).
//     tpq=480. Tempo 500000 (@0) y 250000 (@1920).
//     Ticks: 0 ->1920 (2.0s), 1920->9600 (4.0s), 9600->25984 (8.5333s)
//     Duración total = 14.5333333s
// ---------------------------------------------------------------------------
var trackC = cat(
  vlq(0), [0xFF, 0x51, 0x03, 0x07, 0xA1, 0x20],           // tempo 500000 @0
  vlq(0), [0xC0, 40],                                     // program 40 @0
  vlq(0), [0x90, 60, 90],                                 // on 60 @0
  vlq(1920), [0x80, 60, 64],                              // off @1920 (varlen 0x8F 0x00)
  vlq(0), [0xFF, 0x51, 0x03, 0x03, 0xD0, 0x90],           // tempo 250000 @1920
  vlq(0), [0x90, 67, 90],                                 // on 67 @1920
  vlq(7680), [0x80, 67, 64],                              // off @9600 (varlen 0xBC 0x00)
  vlq(0), [0xC0, 48],                                     // program 48 @9600
  vlq(0), [0xE0, 0x00, 0x40],                             // pitch bend centro @9600
  vlq(0), [0xB1, 0x0A, 32],                               // CC10 pan en canal 1 @9600
  vlq(0), [0x90, 72, 90],                                 // on 72 @9600
  vlq(16384), [0x80, 72, 64],                             // off @25984 (varlen 0x81 0x80 0x00)
  vlq(0), [0xFF, 0x2F, 0x00]
);
var midC = smf(0, 480, [trackC]);

// ---------------------------------------------------------------------------
// Tests de los SMF sintéticos
// ---------------------------------------------------------------------------
console.log('== Tests con SMF sintéticos ==');

var rA = C4DSynth.__test(midA);
assert.ok(rA, 'A: el parser devolvió null');
assert.strictEqual(rA.events, 5, 'A: eventos (prog + 2 on + 2 off)');
assert.strictEqual(rA.noteOns, 2, 'A: noteOns');
assert.ok(Math.abs(rA.duration - 1.2) < 0.001, 'A: duración 1.2s, obtenida ' + rA.duration);
assert.deepStrictEqual(rA.programs, [0], 'A: programas');
assert.strictEqual(rA.channels, 1, 'A: canales');
console.log('A) formato 0, tempo + 2 notas ............ OK  ' + JSON.stringify(rA));

var rB = C4DSynth.__test(midB);
assert.ok(rB, 'B: el parser devolvió null');
assert.strictEqual(rB.events, 8, 'B: eventos (prog + cc + 3 on + 3 off)');
assert.strictEqual(rB.noteOns, 3, 'B: noteOns (vel 0 no cuenta)');
assert.ok(Math.abs(rB.duration - 0.75) < 0.001, 'B: duración 0.75s, obtenida ' + rB.duration);
assert.deepStrictEqual(rB.programs, [64], 'B: programas');
assert.strictEqual(rB.channels, 1, 'B: canales');
console.log('B) formato 1, 2 pistas, running status .. OK  ' + JSON.stringify(rB));

var durC = 2 + 4 + (16384 * 250000) / (480 * 1e6); // 14.5333333s
var rC = C4DSynth.__test(midC);
assert.ok(rC, 'C: el parser devolvió null');
assert.strictEqual(rC.events, 10, 'C: eventos (2 prog + bend + cc + 3 on + 3 off)');
assert.strictEqual(rC.noteOns, 3, 'C: noteOns');
assert.ok(Math.abs(rC.duration - durC) < 0.001, 'C: duración ' + durC + 's, obtenida ' + rC.duration);
assert.deepStrictEqual(rC.programs, [40, 48], 'C: programas distintos');
assert.strictEqual(rC.channels, 2, 'C: canales (0 y 1)');
console.log('C) multi-tempo + varlen largos ........... OK  ' + JSON.stringify(rC));

// ---------------------------------------------------------------------------
// Robustez sin Web Audio (Node): la API nunca debe lanzar excepciones
// ---------------------------------------------------------------------------
console.log('\n== Robustez sin Web Audio (avisos capturados, no es error) ==');
var warnReal = console.warn;
var avisos = 0;
console.warn = function () { avisos++; };
try {
  // Presencia de la API completa
  ['init', 'ctx', 'load', 'play', 'stop', 'setVolume', 'isPlaying', '__test'].forEach(function (fn) {
    assert.strictEqual(typeof C4DSynth[fn], 'function', 'API: falta ' + fn);
  });
  assert.strictEqual(C4DSynth.ctx(), null, 'ctx() sin audio');
  assert.strictEqual(C4DSynth.init(), null, 'init() sin AudioContext devuelve null');
  assert.strictEqual(C4DSynth.isPlaying(), false, 'isPlaying() sin audio');
  C4DSynth.stop();
  C4DSynth.setVolume(50); C4DSynth.setVolume('abc'); C4DSynth.setVolume(300);
  assert.strictEqual(C4DSynth.play('no-existe', -1), false, 'play() de canción inexistente');
  assert.strictEqual(C4DSynth.__test(null), null, '__test(null)');
  assert.strictEqual(C4DSynth.__test(new Uint8Array(30)), null, '__test(basura sin MThd)');
  assert.strictEqual(C4DSynth.load('mal', '###base64-no-valida###'), -1, 'load() base64 inválido');
  assert.strictEqual(C4DSynth.load('mal2', Buffer.from('hola mundo').toString('base64')), -1, 'load() sin MThd');
  // load() correcto vía base64 (Node >= 16 tiene atob) + play() sin audio
  if (typeof atob === 'function') {
    var dA = C4DSynth.load('sintA', Buffer.from(midA).toString('base64'));
    assert.ok(Math.abs(dA - 1.2) < 0.001, 'load(A) devuelve la duración');
    assert.strictEqual(C4DSynth.play('sintA', -1), false, 'play() sin AudioContext');
    C4DSynth.stop();
  }
} finally {
  console.warn = warnReal;
}
console.log('OK: la API no lanza excepciones sin audio (' + avisos + ' avisos capturados)');

// ---------------------------------------------------------------------------
// MIDI reales opcionales: pasa un directorio como argumento (p. ej. assets de
// un juego extraído) para validar también sus .mid con el parser.
// ---------------------------------------------------------------------------
var DIR = process.argv[2] || process.env.MIDI_TEST_DIR || null;
if (!DIR) {
  console.log('\nOK: tests sintéticos completados (sin directorio MIDI externo).');
  process.exit(0);
}

var files = fs.readdirSync(DIR).filter(function (f) { return /\.mid$/i.test(f); }).sort();
assert.ok(files.length > 0, 'no hay .mid en ' + DIR);

console.log('\n== MIDI reales de ' + DIR + ' (' + files.length + ') ==');
console.log(
  'archivo'.padEnd(20) + 'eventos'.padStart(9) + 'duración'.padStart(12) +
  'noteOns'.padStart(9) + 'programas'.padStart(24) + 'canales'.padStart(9)
);
console.log('-'.repeat(83));

var totEv = 0, totOn = 0;
files.forEach(function (f) {
  var buf = fs.readFileSync(path.join(DIR, f));
  var bytes = new Uint8Array(buf); // Buffer -> Uint8Array (sin atob)
  var r = C4DSynth.__test(bytes);
  assert.ok(r, f + ': el parser devolvió null');
  assert.ok(r.events > 0, f + ': sin eventos');
  assert.ok(r.duration > 0, f + ': duración 0');
  assert.ok(r.noteOns > 0, f + ': sin note-ons');
  assert.ok(r.channels >= 1 && r.channels <= 16, f + ': canales fuera de rango');
  totEv += r.events; totOn += r.noteOns;
  var progs = r.programs.join(',');
  if (r.programs.length > 10) progs = r.programs.slice(0, 10).join(',') + ',+' + (r.programs.length - 10);
  if (progs === '') progs = '(ninguno)';
  console.log(
    f.padEnd(20) + String(r.events).padStart(9) + (r.duration.toFixed(2) + 's').padStart(12) +
    String(r.noteOns).padStart(9) + progs.padStart(24) + String(r.channels).padStart(9)
  );
});
console.log('-'.repeat(83));
console.log(
  'TOTAL'.padEnd(20) + String(totEv).padStart(9) + ''.padStart(12) +
  String(totOn).padStart(9) + ''.padStart(24) + ''.padStart(9)
);

console.log('\nTODO OK: parser SMF validado (3 sintéticos + ' + files.length + ' reales).');
