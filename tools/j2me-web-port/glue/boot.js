/* ============================================================
 * retrojav — glue del runtime web de ports J2ME (puente Java/TeaVM <-> página)
 * C4DJ: superficies canvas, primitivas, RMS (localStorage), audio, callbacks,
 * presentación ~30/60 Hz y gamepad táctil.
 * ============================================================ */
(function () {
    'use strict';

    // ================= C4DJ =================
    var surfaceRefs = {};
    var screenSurfStrong = null;
    var nextSurf = 1;
    var hasWeakRef = (typeof WeakRef !== 'undefined');
    function storeSurface(id, c) {
        surfaceRefs[id] = hasWeakRef ? new WeakRef(c) : c;
    }
    function getSurf(id) {
        var e = surfaceRefs[id];
        var c = null;
        if (e) {
            if (hasWeakRef) c = e.deref ? (e.deref() || null) : e;
            else c = e;
        }
        if (!c && id) window.__surfMisses = (window.__surfMisses || 0) + 1;
        return c;
    }
    function pruneSurfaces(force) {
        if (!hasWeakRef) return;
        if (!force && (nextSurf & 63) !== 0) return;
        for (var k in surfaceRefs) {
            var e = surfaceRefs[k];
            if (e && e.deref && !e.deref()) delete surfaceRefs[k];
        }
    }
    var screenSurfId = null;
    var measureCtx = null;
    var tmpCanvasEl = null, tmpCtx = null, tmpImg = null;
    var rgbBufCanvas = null, rgbBufCtx = null, rgbBuf = null;
    var bridge = { tick: null, key: null, keyrep: null, ch: null, pointer: null, visible: null };
    var rmsMem = {};
    var perfOn = false, perfTicks = [];
    var perfPrims = 0, perfPrimMs = 0, perfStart = 0, perfWrapped = false;
    var PERF_METHODS = ['fillRect','drawRect','drawLine','drawRoundRect','fillRoundRect',
        'drawArc','fillArc','fillTriangle','drawString','drawImage','drawRegion','drawRGB','copyArea'];
    function installPerfWrappers() {
        if (perfWrapped) return;
        perfWrapped = true;
        for (var i = 0; i < PERF_METHODS.length; i++) {
            var name = PERF_METHODS[i];
            var orig = C4DJ[name];
            if (typeof orig !== 'function') continue;
            C4DJ[name] = (function (orig) {
                return function () {
                    var t = performance.now();
                    try { return orig.apply(this, arguments); }
                    finally {
                        perfPrims++;
                        perfPrimMs += performance.now() - t;
                    }
                };
            })(orig);
        }
    }

    function colorCss(rgb) {
        return 'rgb(' + ((rgb >> 16) & 255) + ',' + ((rgb >> 8) & 255) + ',' + (rgb & 255) + ')';
    }

    function ctxOf(id) {
        var s = getSurf(id);
        return s ? s.getContext('2d') : null;
    }

    /** Prepara el contexto con clip; devuelve ctx (ya en save()).
     *  Cada primitiva termina con restore(). Evita clip() si cubre todo
     *  el lienzo (el caso habitual). */
    function prep(id, cx, cy, cw, ch) {
        var c = getSurf(id);
        if (!c) return null;
        var ctx = c.getContext('2d');
        if (!ctx) return null;
        c.__c4dVer = (c.__c4dVer|0) + 1;
        ctx.save();
        if (cw > 0 && ch > 0 && !(cx <= 0 && cy <= 0 && cx + cw >= c.width && cy + ch >= c.height)) {
            ctx.beginPath();
            ctx.rect(cx, cy, cw, ch);
            ctx.clip();
        }
        return ctx;
    }

    // MIDP transform mapping (0 none, 1 mirror_rot180, 2 mirror, 3 rot180,
    // 4 mirror_rot270, 5 rot90, 6 rot270, 7 mirror_rot90)
    function regionDims(w, h, transform) {
        return (transform === 4 || transform === 5 || transform === 6 || transform === 7)
            ? [h, w] : [w, h];
    }
    function applyRegionTransform(ctx, transform) {
        switch (transform) {
            case 1: ctx.scale(-1, 1); ctx.rotate(Math.PI); break;
            case 2: ctx.scale(-1, 1); break;
            case 3: ctx.rotate(Math.PI); break;
            case 4: ctx.scale(-1, 1); ctx.rotate(Math.PI * 0.5); break;
            case 5: ctx.rotate(Math.PI * 0.5); break;
            case 6: ctx.rotate(Math.PI * 1.5); break;
            case 7: ctx.scale(-1, 1); ctx.rotate(Math.PI * 1.5); break;
            default: break;
        }
    }

    var C4DJ = window.C4DJ = {

        // ---- superficies ----
        _touch: function (id) { var c = getSurf(id); if (c) c.__c4dVer = (c.__c4dVer|0) + 1; },
        createSurface: function (w, h) {
            var c = document.createElement('canvas');
            c.width = w;
            c.height = h;
            c.__c4dVer = 0;
            var id = nextSurf++;
            storeSurface(id, c);
            pruneSurfaces(false);
            return id;
        },

        freeSurface: function (id) {
            var c = getSurf(id);
            if (c) { c.width = 0; c.height = 0; }
            delete surfaceRefs[id];
        },

        disposeSurface: function (id) {
            var c = getSurf(id);
            if (c) { c.width = 0; c.height = 0; }
            delete surfaceRefs[id];
        },

        surfaceFromPixels: function (w, h, argb) {
            var c = document.createElement('canvas');
            c.width = w;
            c.height = h;
            var ctx = c.getContext('2d');
            var img = ctx.createImageData(w, h);
            var d = img.data;
            for (var i = 0; i < w * h; i++) {
                var p = argb[i] | 0;
                d[i * 4] = (p >>> 16) & 255;
                d[i * 4 + 1] = (p >>> 8) & 255;
                d[i * 4 + 2] = p & 255;
                d[i * 4 + 3] = (p >>> 24) & 255;
            }
            ctx.putImageData(img, 0, 0);
            c.__c4dVer = 1;
            var id = nextSurf++;
            storeSurface(id, c);
            pruneSurfaces(false);
            return id;
        },

        surfaceFromRegion: function (srcId, x, y, w, h, transform) {
            var src = getSurf(srcId);
            if (!src) return 0;
            var dims = regionDims(w, h, transform);
            var nw = dims[0], nh = dims[1];
            var c = document.createElement('canvas');
            c.width = nw;
            c.height = nh;
            var ctx = c.getContext('2d');
            ctx.imageSmoothingEnabled = false;
            ctx.translate(nw / 2, nh / 2);
            applyRegionTransform(ctx, transform);
            ctx.drawImage(src, x, y, w, h, -w / 2, -h / 2, w, h);
            c.__c4dVer = 1;
            var id = nextSurf++;
            storeSurface(id, c);
            pruneSurfaces(false);
            return id;
        },

        markScreen: function (id) {
            screenSurfId = id;
            screenSurfStrong = getSurf(id);
        },

        getSurface: function (id) {
            return getSurf(id);
        },

        perfEnable: function (on) {
            perfOn = !!on;
            if (perfOn) {
                perfTicks = [];
                perfPrims = 0;
                perfPrimMs = 0;
                perfStart = performance.now();
                installPerfWrappers();
            }
        },

        perfStats: function () {
            var a = perfTicks.slice().sort(function (x, y) { return x - y; });
            function q(p) {
                if (!a.length) return 0;
                return Math.round(a[Math.min(a.length - 1, Math.floor(a.length * p / 100))] * 100) / 100;
            }
            var secs = Math.max(0.001, (performance.now() - perfStart) / 1000);
            return {
                samples: a.length, p50: q(50), p95: q(95), p99: q(99), max: q(100),
                primitives: perfPrims,
                primitivesPerSec: Math.round(perfPrims / secs),
                primitiveMsTotal: Math.round(perfPrimMs * 100) / 100,
                primitiveMsAvg: perfPrims ? Math.round(perfPrimMs / perfPrims * 1000) / 1000 : 0
            };
        },

        bufferInfo: function () {
            return {
                rgbW: rgbBuf ? rgbBuf.width : 0, rgbH: rgbBuf ? rgbBuf.height : 0,
                tmpW: tmpImg ? tmpImg.width : 0, tmpH: tmpImg ? tmpImg.height : 0
            };
        },

        // ---- primitivas (stateless) ----

        fillRect: function (id, cx, cy, cw, ch, rgb, x, y, w, h) {
            if (w <= 0 || h <= 0) return;
            var ctx = prep(id, cx, cy, cw, ch);
            if (!ctx) return;
            ctx.fillStyle = colorCss(rgb);
            ctx.fillRect(x, y, w, h);
            ctx.restore();
            this._touch(id);
        },

        drawRect: function (id, cx, cy, cw, ch, rgb, dotted, x, y, w, h) {
            if (w <= 0 || h <= 0) return;
            var ctx = prep(id, cx, cy, cw, ch);
            if (!ctx) return;
            if (dotted) {
                ctx.strokeStyle = colorCss(rgb);
                ctx.lineWidth = 1;
                ctx.setLineDash([1, 2]);
                ctx.strokeRect(x + 0.5, y + 0.5, w - 1, h - 1);
                ctx.setLineDash([]);
            } else {
                // caja de 1px tipo Java2D (contorno exterior w×h)
                ctx.fillStyle = colorCss(rgb);
                var x2 = x + w - 1;
                var y2 = y + h - 1;
                if (w > 1) {
                    ctx.fillRect(x, y, w, 1);
                    if (h > 1) ctx.fillRect(x, y2, w, 1);
                }
                if (h > 2) {
                    ctx.fillRect(x, y + 1, 1, h - 2);
                    if (w > 1) ctx.fillRect(x2, y + 1, 1, h - 2);
                } else if (h > 0 && w > 1) {
                    ctx.fillRect(x, y, 1, 1);
                }
            }
            ctx.restore();
        },

        drawLine: function (id, cx, cy, cw, ch, rgb, dotted, x1, y1, x2, y2) {
            var ctx = prep(id, cx, cy, cw, ch);
            if (!ctx) return;
            if (!dotted && (x1 === x2 || y1 === y2)) {
                // Pixel-exact MIDP lines: zero-length draws one pixel, single-pixel
                // strokes via fillRect (also used by bitmap fonts).
                ctx.fillStyle = colorCss(rgb);
                if (x1 === x2) {
                    var y0 = Math.min(y1, y2);
                    ctx.fillRect(x1, y0, 1, Math.abs(y2 - y1) + 1);
                } else {
                    var x0 = Math.min(x1, x2);
                    ctx.fillRect(x0, y1, Math.abs(x2 - x1) + 1, 1);
                }
            } else {
                ctx.strokeStyle = colorCss(rgb);
                ctx.lineWidth = 1;
                if (dotted) ctx.setLineDash([1, 2]);
                if (x1 === x2 && y1 === y2) {
                    ctx.fillStyle = colorCss(rgb);
                    ctx.fillRect(x1, y1, 1, 1);
                } else {
                    ctx.beginPath();
                    ctx.moveTo(x1 + 0.5, y1 + 0.5);
                    ctx.lineTo(x2 + 0.5, y2 + 0.5);
                    ctx.stroke();
                }
                if (dotted) ctx.setLineDash([]);
            }
            ctx.restore();
        },

        drawRoundRect: function (id, cx, cy, cw, ch, rgb, dotted, x, y, w, h, aw, ah) {
            if (w <= 0 || h <= 0) return;
            var ctx = prep(id, cx, cy, cw, ch);
            if (!ctx) return;
            ctx.strokeStyle = colorCss(rgb);
            ctx.lineWidth = 1;
            if (dotted) ctx.setLineDash([1, 2]);
            ctx.strokeRect(x + 0.5, y + 0.5, Math.max(0, w - 1), Math.max(0, h - 1));
            if (dotted) ctx.setLineDash([]);
            ctx.restore();
        },

        fillRoundRect: function (id, cx, cy, cw, ch, rgb, x, y, w, h, aw, ah) {
            if (w <= 0 || h <= 0) return;
            var ctx = prep(id, cx, cy, cw, ch);
            if (!ctx) return;
            ctx.fillStyle = colorCss(rgb);
            var r = Math.max(aw, ah) / 2;
            if (r > 0) {
                ctx.beginPath();
                ctx.moveTo(x + r, y);
                ctx.arcTo(x + w, y, x + w, y + h, r);
                ctx.arcTo(x + w, y + h, x, y + h, r);
                ctx.arcTo(x, y + h, x, y, r);
                ctx.arcTo(x, y, x + w, y, r);
                ctx.closePath();
                ctx.fill();
            } else {
                ctx.fillRect(x, y, w, h);
            }
            ctx.restore();
        },

        drawArc: function (id, cx, cy, cw, ch, rgb, dotted, x, y, w, h, a0, a1) {
            if (w <= 0 || h <= 0) return;
            var ctx = prep(id, cx, cy, cw, ch);
            if (!ctx) return;
            ctx.strokeStyle = colorCss(rgb);
            ctx.lineWidth = 1;
            if (dotted) ctx.setLineDash([1, 2]);
            ctx.beginPath();
            ctx.ellipse(x + w / 2, y + h / 2, w / 2, h / 2,
                a0 * Math.PI / 180, (a0 + a1) * Math.PI / 180, a1 < 0);
            ctx.stroke();
            if (dotted) ctx.setLineDash([]);
            ctx.restore();
        },

        fillArc: function (id, cx, cy, cw, ch, rgb, x, y, w, h, a0, a1) {
            if (w <= 0 || h <= 0) return;
            var ctx = prep(id, cx, cy, cw, ch);
            if (!ctx) return;
            ctx.fillStyle = colorCss(rgb);
            ctx.beginPath();
            ctx.moveTo(x + w / 2, y + h / 2);
            ctx.ellipse(x + w / 2, y + h / 2, w / 2, h / 2,
                a0 * Math.PI / 180, (a0 + a1) * Math.PI / 180, a1 < 0);
            ctx.closePath();
            ctx.fill();
            ctx.restore();
        },

        fillTriangle: function (id, cx, cy, cw, ch, rgb, x1, y1, x2, y2, x3, y3) {
            var ctx = prep(id, cx, cy, cw, ch);
            if (!ctx) return;
            ctx.fillStyle = colorCss(rgb);
            ctx.beginPath();
            ctx.moveTo(x1, y1);
            ctx.lineTo(x2, y2);
            ctx.lineTo(x3, y3);
            ctx.closePath();
            ctx.fill();
            ctx.restore();
            this._touch(id);
        },

        drawString: function (id, cx, cy, cw, ch, rgb, fontCss, s, x, y, baseline) {
            var ctx = prep(id, cx, cy, cw, ch);
            if (!ctx) return;
            ctx.font = fontCss;
            ctx.fillStyle = colorCss(rgb);
            ctx.textBaseline = baseline === 1 ? 'top' : baseline === 2 ? 'bottom'
                : baseline === 3 ? 'middle' : 'alphabetic';
            ctx.fillText(s, x, y);
            ctx.restore();
        },

        drawImage: function (id, cx, cy, cw, ch, srcId, dx, dy) {
            var src = getSurf(srcId);
            if (!src) return;
            var ctx = prep(id, cx, cy, cw, ch);
            if (!ctx) return;
            ctx.drawImage(src, dx, dy);
            ctx.restore();
        },

        /** drawRegion sin asignar un canvas nuevo por sprite (ruta crítica J2ME). */
        drawRegion: function (id, cx, cy, cw, ch, srcId, sx, sy, sw, sh, transform, dx, dy) {
            var src = getSurf(srcId);
            if (!src || sw <= 0 || sh <= 0) return;
            var ctx = prep(id, cx, cy, cw, ch);
            if (!ctx) return;
            var dims = regionDims(sw, sh, transform);
            var nw = dims[0], nh = dims[1];
            ctx.save();
            ctx.translate(dx + nw / 2, dy + nh / 2);
            applyRegionTransform(ctx, transform);
            ctx.imageSmoothingEnabled = false;
            ctx.drawImage(src, sx, sy, sw, sh, -sw / 2, -sh / 2, sw, sh);
            ctx.restore();
            ctx.restore();
            this._touch(id);
        },

        /** Blit de un int[] ARGB con buffers crecientes por dimension separada. */
        drawRGB: function (id, cx, cy, cw, ch, argb, offset, scanlength, x, y, w, h, processAlpha) {
            if (w <= 0 || h <= 0) return;
            var surf = getSurf(id);
            if (!surf) return;
            var ctx = surf.getContext('2d');
            // el clip puede venir enorme/negativo: recortarlo al lienzo destino
            var cL = Math.max(0, cx);
            var cT = Math.max(0, cy);
            var cR = Math.min(surf.width, cx + cw);
            var cB = Math.min(surf.height, cy + ch);
            var clipL = Math.max(0, cL - x);
            var clipT = Math.max(0, cT - y);
            var clipR = Math.min(w, cR - x);
            var clipB = Math.min(h, cB - y);
            if (clipR <= clipL || clipB <= clipT) return;
            var dx = x + clipL;
            var dy = y + clipT;
            var dw = clipR - clipL;
            var dh = clipB - clipT;
            if (!processAlpha) {
                if (!rgbBuf || rgbBuf.width < dw || rgbBuf.height < dh) {
                    var nw = Math.max(dw, rgbBuf ? rgbBuf.width : 0);
                    var nh = Math.max(dh, rgbBuf ? rgbBuf.height : 0);
                    if (!rgbBufCanvas) rgbBufCanvas = document.createElement('canvas');
                    rgbBufCanvas.width = nw;
                    rgbBufCanvas.height = nh;
                    rgbBufCtx = rgbBufCanvas.getContext('2d');
                    rgbBuf = rgbBufCtx.createImageData(nw, nh);
                }
                var d = rgbBuf.data;
                var stride = rgbBuf.width * 4;
                for (var row = 0; row < dh; row++) {
                    var srcRow = offset + (clipT + row) * scanlength + clipL;
                    var base = row * stride;
                    for (var col = 0; col < dw; col++) {
                        var px = argb[srcRow + col] | 0;
                        var q = base + col * 4;
                        d[q] = (px >>> 16) & 255;
                        d[q + 1] = (px >>> 8) & 255;
                        d[q + 2] = px & 255;
                        d[q + 3] = 255;
                    }
                }
                ctx.putImageData(rgbBuf, dx, dy, 0, 0, dw, dh);
            } else {
                if (!tmpImg || tmpImg.width < dw || tmpImg.height < dh) {
                    var nw2 = Math.max(dw, tmpImg ? tmpImg.width : 0);
                    var nh2 = Math.max(dh, tmpImg ? tmpImg.height : 0);
                    if (!tmpCanvasEl) tmpCanvasEl = document.createElement('canvas');
                    tmpCanvasEl.width = nw2;
                    tmpCanvasEl.height = nh2;
                    tmpCtx = tmpCanvasEl.getContext('2d');
                    tmpImg = tmpCtx.createImageData(nw2, nh2);
                }
                var d2 = tmpImg.data;
                var stride2 = tmpImg.width * 4;
                for (var row2 = 0; row2 < dh; row2++) {
                    var srcRow2 = offset + (clipT + row2) * scanlength + clipL;
                    var base2 = row2 * stride2;
                    for (var col2 = 0; col2 < dw; col2++) {
                        var px2 = argb[srcRow2 + col2] | 0;
                        var q2 = base2 + col2 * 4;
                        d2[q2] = (px2 >>> 16) & 255;
                        d2[q2 + 1] = (px2 >>> 8) & 255;
                        d2[q2 + 2] = px2 & 255;
                        d2[q2 + 3] = (px2 >>> 24) & 255;
                    }
                }
                tmpCtx.putImageData(tmpImg, 0, 0, 0, 0, dw, dh);
                ctx.save();
                ctx.beginPath();
                ctx.rect(cL, cT, cR - cL, cB - cT);
                ctx.clip();
                ctx.drawImage(tmpCanvasEl, 0, 0, dw, dh, dx, dy, dw, dh);
                ctx.restore();
            }
            this._touch(id);
        },

        copyArea: function (id, sx, sy, w, h, dx, dy) {
            var surf = getSurf(id);
            if (!surf) return;
            var ctx = surf.getContext('2d');
            ctx.save();
            ctx.drawImage(surf, sx, sy, w, h, dx, dy, w, h);
            ctx.restore();
            this._touch(id);
        },

        // ---- métricas de fuente ----

        _measureCtx: function () {
            if (!measureCtx) {
                var c = document.createElement('canvas');
                c.width = 8;
                c.height = 8;
                measureCtx = c.getContext('2d');
            }
            return measureCtx;
        },

        measureText: function (css, s) {
            var ctx = this._measureCtx();
            ctx.font = css;
            return ctx.measureText(s).width;
        },

        fontAscent: function (css) {
            var ctx = this._measureCtx();
            ctx.font = css;
            var m = ctx.measureText('Mg');
            if (m.fontBoundingBoxAscent !== undefined) return m.fontBoundingBoxAscent;
            return parseFloat(css) * 1.05;
        },

        fontDescent: function (css) {
            var ctx = this._measureCtx();
            ctx.font = css;
            var m = ctx.measureText('Mg');
            if (m.fontBoundingBoxDescent !== undefined) return m.fontBoundingBoxDescent;
            return parseFloat(css) * 0.3;
        },

        // ---- RMS (localStorage, namespaced per game) ----

        _rmsPrefix: function () {
            var g = (window.GAME_NAME || 'game').replace(/[^a-z0-9._-]+/gi, '_');
            return 'c4d.rms.' + g + '.';
        },
        rmsSave: function (name, b64) {
            var p = this._rmsPrefix();
            rmsMem[p + name] = b64;
            try {
                localStorage.setItem(p + name, b64);
            } catch (e) {
                /* cuota / modo privado: queda en memoria */
            }
        },

        rmsLoad: function (name) {
            var p = this._rmsPrefix();
            try {
                var v = localStorage.getItem(p + name);
                if (v !== null) return v;
                // legacy (pre-namespace) key
                v = localStorage.getItem('c4d.rms.' + name);
                if (v !== null) return v;
            } catch (e) { /* sin localStorage */ }
            return Object.prototype.hasOwnProperty.call(rmsMem, p + name)
                ? rmsMem[p + name]
                : (Object.prototype.hasOwnProperty.call(rmsMem, name) ? rmsMem[name] : null);
        },

        rmsDelete: function (name) {
            var p = this._rmsPrefix();
            try {
                localStorage.removeItem(p + name);
                localStorage.removeItem('c4d.rms.' + name);
            } catch (e) { /* ignorar */ }
            delete rmsMem[p + name];
            delete rmsMem[name];
        },

        rmsList: function () {
            var names = [];
            var p = this._rmsPrefix();
            try {
                for (var i = 0; i < localStorage.length; i++) {
                    var k = localStorage.key(i);
                    if (k && k.indexOf(p) === 0) names.push(k.substring(p.length));
                    else if (k && k.indexOf('c4d.rms.') === 0) {
                        var n = k.substring(8);
                        if (n.indexOf('.') < 0 && names.indexOf(n) < 0) names.push(n);
                    }
                }
            } catch (e) { /* ignorar */ }
            for (var mk in rmsMem) {
                var n2 = mk.indexOf(p) === 0 ? mk.substring(p.length)
                    : (mk.indexOf('c4d.rms.') === 0 ? mk.substring(8) : null);
                if (n2 && names.indexOf(n2) < 0) names.push(n2);
            }
            return names.join(';');
        },

        // ---- WAV (Web Audio, AudioContext compartido con el sintetizador) ----

        _audioCtx: function () {
            return (typeof C4DSynth !== 'undefined' && C4DSynth.ctx()) ? C4DSynth.ctx() : null;
        },

        wavLoad: function (name, b64) {
            var self = this;
            try {
                var ctx = this._audioCtx();
                if (!ctx) {
                    window.__c4dWavPend = window.__c4dWavPend || {};
                    window.__c4dWavPend[name] = { b64: b64 };
                    return;
                }
                var bin = atob(b64);
                var buf = new Uint8Array(bin.length);
                for (var i = 0; i < bin.length; i++) buf[i] = bin.charCodeAt(i);
                ctx.decodeAudioData(buf.buffer, function (audioBuf) {
                    window.__c4dWavBufs = window.__c4dWavBufs || {};
                    window.__c4dWavBufs[name] = audioBuf;
                    if (window.__c4dWavWant && window.__c4dWavWant[name]) {
                        window.__c4dWavWant[name] = false;
                        self.wavPlay(name, window.__c4dWavLoops ? window.__c4dWavLoops[name] : 1,
                            audioBuf.duration);
                    }
                }, function (err) {
                    console.warn('[wav] no se pudo decodificar ' + name);
                });
            } catch (e) {
                console.warn('[wav] load: ' + e);
            }
        },

        wavPlay: function (name, loopCount, durationSec) {
            try {
                var ctx = this._audioCtx();
                if (!ctx) return;
                window.__c4dWavBufs = window.__c4dWavBufs || {};
                window.__c4dWavSrcs = window.__c4dWavSrcs || {};
                window.__c4dWavWant = window.__c4dWavWant || {};
                window.__c4dWavLoops = window.__c4dWavLoops || {};
                window.__c4dWavLoops[name] = loopCount;
                var buf = window.__c4dWavBufs[name];
                if (!buf) {
                    // aún decodificando: reproducir al terminar
                    window.__c4dWavWant[name] = true;
                    return;
                }
                var old = window.__c4dWavSrcs[name];
                if (old) {
                    try { old.stop(); } catch (e) { /* ya parado */ }
                }
                var src = ctx.createBufferSource();
                src.buffer = buf;
                src.connect(ctx.destination);
                if (loopCount < 0) {
                    src.loop = true;
                    src.start();
                } else if (loopCount > 0) {
                    src.loop = true;
                    src.start(0, 0, buf.duration * (loopCount + 1));
                } else {
                    src.start();
                }
                window.__c4dWavSrcs[name] = src;
            } catch (e) {
                console.warn('[wav] play: ' + e);
            }
        },

        wavStop: function (name) {
            try {
                window.__c4dWavWant = window.__c4dWavWant || {};
                window.__c4dWavWant[name] = false;
                var srcs = window.__c4dWavSrcs || {};
                var src = srcs[name];
                if (src) {
                    src.stop();
                    delete srcs[name];
                }
            } catch (e) { /* ignorar */ }
        },

        // ---- callbacks desde Java ----

        setTick: function (fn) { bridge.tick = fn; },
        setKey: function (fn) { bridge.key = fn; },
        setKeyRep: function (fn) { bridge.keyrep = fn; },
        setChar: function (fn) { bridge.ch = fn; },
        setPointer: function (fn) { bridge.pointer = fn; },
        setVisible: function (fn) { bridge.visible = fn; },

        // ---- gamepad táctil (ruta interna + control externo/pruebas) ----

        /** Simula pulsar (true) o soltar (false) una tecla del juego. */
        virtualKey: function (code, pressed) {
            if (pressed) padDown(code); else padUp(code);
        },
        /** Un punto de contacto sobre el gamepad: 'start' | 'move' | 'end'. */
        padTouch: function (kind, id, x, y) {
            padPoint(kind, id, x, y);
        },
        /** Muestra u oculta el gamepad en pantalla. */
        padVisible: function (on) {
            setPad(on);
        },

        // ---- ciclo de vida ----

        gameExit: function () {
            try {
                if (typeof C4DSynth !== 'undefined') C4DSynth.stop();
            } catch (e) { /* ignorar */ }
            var ov = document.getElementById('exit-overlay');
            if (ov) ov.style.display = 'flex';
            window.__c4dExited = true;
        },

        bootFail: function (msg) {
            console.error('[boot] ' + msg);
            var ov = document.getElementById('error-overlay');
            if (ov) {
                document.getElementById('error-msg').textContent = String(msg).substring(0, 400);
                ov.style.display = 'flex';
            }
        }
    };

    // ---- diagnóstico: envolver métodos para capturar stacks ----
    (function wrapC4DJ() {
        Object.keys(C4DJ).forEach(function (k) {
            if (typeof C4DJ[k] === 'function' && k !== '_measureCtx' && k !== '_audioCtx') {
                var orig = C4DJ[k];
                C4DJ[k] = function () {
                    try {
                        return orig.apply(C4DJ, arguments);
                    } catch (e) {
                        console.error('[C4DJ.' + k + '] ' + (e && e.stack ? e.stack : e));
                        throw e;
                    }
                };
            }
        });
    })();

    // ================= shell de la página =================

    var W = window.SCREEN_W || 240, H = window.SCREEN_H || 320;
    var displayCanvas = null;
    var displayCtx = null;
    var started = false;

    function $(id) { return document.getElementById(id); }

    function initShell() {
        displayCanvas = $('screen');
        if (!displayCanvas) return;
        // Embedded inside the catalog player iframe: use full-bleed game +
        // floating overlay controls instead of the standalone phone layout.
        try {
            var embedParam = new URLSearchParams(location.search).get('embed') === '1';
            if (embedParam || window.self !== window.top) document.body.classList.add('embed');
        } catch (e) {
            document.body.classList.add('embed');
        }
        displayCanvas.width = W;
        displayCanvas.height = H;
        displayCtx = displayCanvas.getContext('2d', { alpha: false });
        displayCtx.imageSmoothingEnabled = false;

        // Optional cover art passed by the catalog page: ?cover=covers/foo.png
        try {
            var params = new URLSearchParams(location.search);
            var cover = params.get('cover');
            var coverEl = $('boot-cover');
            if (cover && coverEl && !/^https?:/i.test(cover) && !cover.startsWith('//')) {
                coverEl.src = cover;
                coverEl.classList.add('show');
                coverEl.onerror = function () { coverEl.classList.remove('show'); };
            }
        } catch (e) {}

        initPad();
        fitScreen();
        window.addEventListener('resize', fitScreen);

        // arranque con gesto del usuario (necesario para Web Audio)
        window.addEventListener('keydown', function (e) {
            if (!started) {
                startGame();
                e.preventDefault();
                return;
            }
            onKey(e, true);
        });
        window.addEventListener('keyup', function (e) {
            if (started) onKey(e, false);
        });
        // Keyboard forwarded by the parent catalog page (postMessage fallback
        // for file:// or cross-origin embed contexts).
        window.addEventListener('message', function (ev) {
            var d = ev.data;
            if (!d || d.type !== 'retrojav-key' || typeof d.key !== 'string') return;
            var type = d.event === 'keyup' ? 'keyup' : 'keydown';
            try {
                window.dispatchEvent(new KeyboardEvent(type, {
                    key: d.key, code: d.code || '', repeat: !!d.repeat, bubbles: true, cancelable: true
                }));
            } catch (e) { /* ignore */ }
        });
        $('start-overlay').addEventListener('click', function () {
            if (!started) startGame();
        });
        // Embedded in the catalog player: parent page already showed the cover
        // and granted the tap gesture, so skip our internal boot overlay.
        if (new URLSearchParams(location.search).get('booted') === '1') {
            startGame();
            var unlock = function () {
                try { if (typeof C4DSynth !== 'undefined') C4DSynth.init(); } catch (e) {}
            };
            window.addEventListener('pointerdown', unlock, { passive: true });
            window.addEventListener('keydown', unlock, { passive: true });
        }
        $('exit-overlay').addEventListener('click', function () {
            location.reload();
        });

        // puntero: ratón + táctil (escala a coordenadas del "teléfono")
        function pointerXY(e) {
            var r = displayCanvas.getBoundingClientRect();
            var px, py;
            if (e.touches && e.touches.length > 0) {
                px = e.touches[0].clientX;
                py = e.touches[0].clientY;
            } else {
                px = e.clientX;
                py = e.clientY;
            }
            var x = Math.floor((px - r.left) / r.width * W);
            var y = Math.floor((py - r.top) / r.height * H);
            if (x < 0) x = 0;
            if (y < 0) y = 0;
            if (x >= W) x = W - 1;
            if (y >= H) y = H - 1;
            return { x: x, y: y };
        }

        displayCanvas.addEventListener('mousedown', function (e) {
            e.preventDefault();
            if (started && bridge.pointer) {
                var p = pointerXY(e);
                bridge.pointer(p.x, p.y, 0);
            }
        });
        displayCanvas.addEventListener('mousemove', function (e) {
            if (started && bridge.pointer && (e.buttons & 1) !== 0) {
                var p = pointerXY(e);
                bridge.pointer(p.x, p.y, 1);
            }
        });
        displayCanvas.addEventListener('mouseup', function (e) {
            if (started && bridge.pointer) {
                var p = pointerXY(e);
                bridge.pointer(p.x, p.y, 2);
            }
        });
        displayCanvas.addEventListener('touchstart', function (e) {
            e.preventDefault();
            if (started && bridge.pointer) {
                var p = pointerXY(e);
                bridge.pointer(p.x, p.y, 0);
            }
        }, { passive: false });
        displayCanvas.addEventListener('touchmove', function (e) {
            e.preventDefault();
            if (started && bridge.pointer) {
                var p = pointerXY(e);
                bridge.pointer(p.x, p.y, 1);
            }
        }, { passive: false });
        displayCanvas.addEventListener('touchend', function (e) {
            e.preventDefault();
            if (started && bridge.pointer) {
                bridge.pointer(W - 1, H - 1, 2);
            }
        }, { passive: false });

        document.addEventListener('visibilitychange', function () {
            if (bridge.visible) bridge.visible(document.hidden ? 0 : 1);
            if (!document.hidden && started) reqWake();
        });

        window.addEventListener('error', function (ev) {
            if (!window.__c4dExited) {
                console.error('[page] ' + ev.message);
            }
        });

        // bucle de presentación a 60 Hz
        requestAnimationFrame(loop);
    }

    function fitScreen() {
        if (!displayCanvas) return;
        var holder = document.getElementById('stage') || document.body;
        var vw = holder.clientWidth || window.innerWidth;
        var vh = holder.clientHeight || window.innerHeight;
        if (!vw || !vh) { vw = window.innerWidth; vh = window.innerHeight; }
        // Fill the available stage exactly at the game's aspect ratio. No
        // integer rounding: fractional scaling avoids letterboxing/cropping
        // differences between games and screen sizes.
        var s = Math.min(vw / W, vh / H);
        if (!isFinite(s) || s <= 0) s = 1;
        s = Math.round(s * 1000) / 1000;
        displayCanvas.style.width = (W * s) + 'px';
        displayCanvas.style.height = (H * s) + 'px';
        displayCanvas._cssScale = s;
    }

    function activeGameSurface() {
        if (bridge.canvasId) {
            var bc = getSurf(bridge.canvasId);
            if (bc) return bc;
        }
        if (screenSurfStrong) return screenSurfStrong;
        if (screenSurfId !== null) {
            var sc = getSurf(screenSurfId);
            if (sc) return sc;
        }
        return null;
    }

    var lastPresent = 0;
    function loop(ts) {
        try {
            if (!window.__c4dExited && !document.hidden) {
                // ~30 FPS target with drift-correcting accumulator (avoids the
                // double-rAF 20 FPS jitter of a naive `now - last >= 33` cap).
                var minDt = 33;
                if (!ts) ts = performance.now();
                if (!lastPresent) lastPresent = ts;
                var elapsed = ts - lastPresent;
                if (elapsed >= minDt) {
                    if (elapsed > minDt * 4) lastPresent = ts;
                    else lastPresent += minDt * Math.floor(elapsed / minDt);
                    var pt0 = perfOn ? performance.now() : 0;
                    if (bridge.tick) bridge.tick();
                    var scr = activeGameSurface();
                    if (scr && displayCtx) {
                        var v = (typeof scr.__c4dVer === 'number') ? scr.__c4dVer : -1;
                        if (v !== lastPresentVer || scr !== lastPresentScr) {
                            displayCtx.drawImage(scr, 0, 0);
                            lastPresentVer = v;
                            lastPresentScr = scr;
                        }
                    }
                    if (perfOn) {
                        perfTicks.push(performance.now() - pt0);
                        if (perfTicks.length > 3000) perfTicks.shift();
                    }
                }
            }
        } catch (e) {
            console.error('[loop] ' + e);
        }
        requestAnimationFrame(loop);
    }

    var lastPresentVer = -2;
    var lastPresentScr = null;

    function startGame() {
        if (started) return;
        started = true;
        try {
            if (typeof C4DSynth !== 'undefined') C4DSynth.init();
        } catch (e) {
            console.warn('[audio] ' + e);
        }
        reqWake();
        var ov = $('start-overlay');
        if (ov) ov.style.display = 'none';
        try {
            if (typeof main === 'function') main();
        } catch (e) {
            console.error('[stack] ' + (e && e.stack ? e.stack : e));
            if (window.C4DJ) C4DJ.bootFail(e && e.stack ? e.stack : e);
        }
    }

    // ---- teclado (mapa idéntico al port de escritorio) ----

    var K_UP = -1, K_DOWN = -2, K_LEFT = -3, K_RIGHT = -4, K_FIRE = -5;
    var K_SOFT_L = -6, K_SOFT_R = -7, K_CLEAR = -8;

    function mapKey(e) {
        switch (e.key) {
            case 'ArrowUp': case 'w': case 'W': return K_UP;
            case 'ArrowDown': case 's': case 'S': return K_DOWN;
            case 'ArrowLeft': case 'a': case 'A': return K_LEFT;
            case 'ArrowRight': case 'd': case 'D': return K_RIGHT;
            case 'Enter': return K_FIRE;
            case ' ': return K_FIRE;
            case 'Backspace': return K_CLEAR;
            case 'z': case 'Z': return K_SOFT_L;
            case 'x': case 'X': return K_SOFT_R;
        }
        if (e.key >= '0' && e.key <= '9') return e.key.charCodeAt(0);
        if (e.key === '*') return 42;
        if (e.key === '#') return 35;
        var ch = e.key.length === 1 ? e.key : null;
        if (ch && ch >= 'a' && ch <= 'z') return ch.charCodeAt(0);
        if (ch && ch >= 'A' && ch <= 'Z') return ch.toLowerCase().charCodeAt(0);
        return 0;
    }

    function gameKey(e) {
        var k = e.key;
        return k === 'ArrowUp' || k === 'ArrowDown' || k === 'ArrowLeft' || k === 'ArrowRight'
            || k === ' ' || k === 'Backspace' || k === '*' || k === '#' || k === 'Enter'
            || (k.length === 1 && k.charCodeAt(0) >= 32);
    }

    function onKey(e, pressed) {
        var code = mapKey(e);
        if (pressed) {
            if (code !== 0 && e.repeat && bridge.keyrep) {
                bridge.keyrep(code);
            } else if (code !== 0 && bridge.key) {
                bridge.key(code, true);
            }
            // caracteres imprimibles para los Form/TextField
            if (!e.repeat && bridge.ch && e.key.length === 1) {
                var c = e.key.charCodeAt(0);
                if (c >= 32 && c !== 127) bridge.ch(c);
            }
            if (!e.repeat && e.key === 'Backspace' && bridge.ch) {
                bridge.ch(8); // '\b'
            }
        } else {
            if (code !== 0 && bridge.key) {
                bridge.key(code, false);
            }
        }
        if (gameKey(e)) e.preventDefault();
    }

    // ================= gamepad táctil =================
    // Enruta cada dedo al botón virtual que hay bajo él (multitáctil,
    // con deslizamiento entre botones) y genera pulsación + repetición
    // automática igual que un teléfono real.

    var padEl = null;
    var padTouchKeys = {};   // identifier -> tecla que sostiene ese dedo
    var padStickIds = {};    // identifier -> direcciones mantenidas por el joystick
    var padMouseKey = 0;     // tecla sostenida con el ratón (PC)
    var padMouseStick = false;
    var lastTouchAt = 0;
    var padRefs = {};        // tecla -> nº de dedos que la sostienen
    var padRep = {};         // tecla -> temporizadores de auto-repetición

    function padIsTouch() {
        return ('ontouchstart' in window) || ((navigator.maxTouchPoints | 0) > 0);
    }

    function padBtnAt(x, y) {
        var el = document.elementFromPoint(x, y);
        while (el && el !== document.documentElement) {
            if (el.classList && el.classList.contains('vbtn')) {
                var k = parseInt(el.getAttribute('data-k'), 10);
                return isNaN(k) ? 0 : k;
            }
            el = el.parentElement;
        }
        return 0;
    }

    function padDown(code) {
        padRefs[code] = (padRefs[code] || 0) + 1;
        if (padRefs[code] > 1) return; // ya estaba pulsada por otro dedo
        if (bridge.key) bridge.key(code, true);
        // dígitos y borrado también como caracteres (Forms/TextField del juego)
        if (bridge.ch && ((code >= 48 && code <= 57) || code === -8)) {
            bridge.ch(code === -8 ? 8 : code);
        }
        try { if (navigator.vibrate) navigator.vibrate(8); } catch (e) { /* sin vibración */ }
        var r = { t: 0, i: 0 };
        r.t = setTimeout(function () {
            r.i = setInterval(function () {
                if (bridge.keyrep) bridge.keyrep(code);
            }, 110);
        }, 400);
        padRep[code] = r;
    }

    function padUp(code) {
        if (!padRefs[code]) return;
        if (--padRefs[code] > 0) return; // aún la sostiene otro dedo
        delete padRefs[code];
        var r = padRep[code];
        if (r) {
            clearTimeout(r.t);
            clearInterval(r.i);
            delete padRep[code];
        }
        if (bridge.key) bridge.key(code, false);
    }

    // Virtual joystick: one thumb controls the whole stick and can hold
    // diagonals (e.g. up+right), which is much more natural than four tiny
    // separate arrow buttons on a phone screen.
    function stickKnob() {
        var dpad = document.getElementById('dpad');
        return dpad ? dpad.querySelector('.center') : null;
    }

    function stickRelease(id) {
        if (!(id in padStickIds)) return;
        var held = padStickIds[id] || [];
        for (var i = 0; i < held.length; i++) padUp(held[i]);
        delete padStickIds[id];
        if (Object.keys(padStickIds).length === 0) {
            var knob = stickKnob();
            if (knob) knob.style.transform = '';
        }
        padRepaint();
    }

    function stickApply(id, x, y) {
        var dpad = document.getElementById('dpad');
        if (!dpad) return;
        var r = dpad.getBoundingClientRect();
        if (!r.width || !r.height) return;
        var cx = r.left + r.width / 2;
        var cy = r.top + r.height / 2;
        var max = Math.max(18, r.width * 0.225);
        var dx = x - cx;
        var dy = y - cy;
        var dist = Math.sqrt(dx * dx + dy * dy);
        if (dist > max) {
            dx = dx / dist * max;
            dy = dy / dist * max;
        }
        var nx = dx / max;
        var ny = dy / max;
        var knob = stickKnob();
        if (knob) knob.style.transform = 'translate(' + dx.toFixed(1) + 'px,' + dy.toFixed(1) + 'px)';
        var thr = 0.34;
        var next = [];
        if (ny <= -thr) next.push(-1);
        if (ny >= thr) next.push(-2);
        if (nx <= -thr) next.push(-3);
        if (nx >= thr) next.push(-4);
        var prev = padStickIds[id] || [];
        var changed = false;
        for (var i = 0; i < prev.length; i++) {
            if (next.indexOf(prev[i]) < 0) { padUp(prev[i]); changed = true; }
        }
        for (var j = 0; j < next.length; j++) {
            if (prev.indexOf(next[j]) < 0) { padDown(next[j]); changed = true; }
        }
        padStickIds[id] = next;
        if (changed) padRepaint();
    }

    function padPoint(kind, id, x, y) {
        var prev = padTouchKeys[id] || 0;
        var cur = kind === 'end' ? 0 : padBtnAt(x, y);
        if (cur !== prev) {
            if (prev) padUp(prev);
            if (cur) padDown(cur);
            if (cur) padTouchKeys[id] = cur; else delete padTouchKeys[id];
            padRepaint();
        }
    }

    function padRepaint() {
        if (!padEl) return;
        var held = {};
        for (var id in padTouchKeys) held[padTouchKeys[id]] = true;
        if (padMouseKey) held[padMouseKey] = true;
        var btns = padEl.querySelectorAll('.vbtn');
        for (var i = 0; i < btns.length; i++) {
            var k = parseInt(btns[i].getAttribute('data-k'), 10);
            btns[i].classList.toggle('press', !!held[k]);
        }
    }

    function padReleaseAll() {
        for (var id in padTouchKeys) {
            if (padTouchKeys[id]) padUp(padTouchKeys[id]);
            delete padTouchKeys[id];
        }
        var stickIds = Object.keys(padStickIds);
        for (var si = 0; si < stickIds.length; si++) stickRelease(stickIds[si]);
        if (padMouseStick) {
            padMouseStick = false;
            stickRelease('mouse');
        }
        if (padMouseKey) {
            padUp(padMouseKey);
            padMouseKey = 0;
        }
        padRepaint();
    }

    function setPad(on) {
        if (!padEl) return;
        padEl.classList.toggle('on', !!on);
        try { localStorage.setItem('c4d.pad', on ? '1' : '0'); } catch (e) { /* sin almacenamiento */ }
        padReleaseAll();
        document.body.classList.toggle('pad-on', !!on);
        if (!on) {
            document.body.classList.remove('t9-open');
            var t9Btn = $('t9-toggle');
            if (t9Btn) { t9Btn.textContent = '123'; t9Btn.setAttribute('aria-pressed', 'false'); }
        }
        fitScreen();
    }

    function initPad() {
        padEl = $('gamepad');
        if (!padEl) return;
        var isTouch = padIsTouch();

        var pref = null;
        try { pref = localStorage.getItem('c4d.pad'); } catch (e) { /* sin almacenamiento */ }
        var showPad = pref === null ? isTouch : pref === '1';
        padEl.classList.toggle('on', showPad);
        document.body.classList.toggle('pad-on', showPad);
        if (isTouch) document.body.classList.add('touch-ui');

        function padEv(e) {
            e.preventDefault();
            lastTouchAt = Date.now();
            var end = (e.type === 'touchend' || e.type === 'touchcancel');
            var ts = e.changedTouches;
            for (var i = 0; i < ts.length; i++) {
                var id = ts[i].identifier;
                var x = ts[i].clientX;
                var y = ts[i].clientY;
                if (end) {
                    if (id in padStickIds) stickRelease(id);
                    else padPoint('end', id, x, y);
                    continue;
                }
                var el = document.elementFromPoint(x, y);
                var onStick = id in padStickIds ||
                    !!(el && el.closest && el.closest('#dpad'));
                if (onStick) stickApply(id, x, y);
                else padPoint('move', id, x, y);
            }
        }
        padEl.addEventListener('touchstart', padEv, { passive: false });
        padEl.addEventListener('touchmove', padEv, { passive: false });
        padEl.addEventListener('touchend', padEv, { passive: false });
        padEl.addEventListener('touchcancel', padEv, { passive: false });
        // sin menú contextual ni selección al mantener pulsado
        padEl.addEventListener('contextmenu', function (e) { e.preventDefault(); });

        // PC: botones del teclado virtual clicables con ratón (mantener pulsado
        // también repite, igual que con el dedo).
        function padBtnEl(target) {
            var el = target;
            while (el && el !== padEl) {
                if (el.classList && el.classList.contains('vbtn')) return el;
                el = el.parentElement;
            }
            return null;
        }
        padEl.addEventListener('mousedown', function (e) {
            if (e.button !== 0 || Date.now() - lastTouchAt < 800) return;
            var el = padBtnEl(e.target);
            if (!el) return;
            e.preventDefault();
            var k = parseInt(el.getAttribute('data-k'), 10);
            if (isNaN(k) || !k) return;
            if (padMouseKey) padUp(padMouseKey);
            padMouseKey = k;
            padDown(k);
            padRepaint();
        });
        window.addEventListener('mouseup', function (e) {
            if (!padMouseKey) return;
            e.preventDefault();
            padUp(padMouseKey);
            padMouseKey = 0;
            padRepaint();
        });
        window.addEventListener('blur', function () {
            if (padMouseStick) {
                padMouseStick = false;
                stickRelease('mouse');
            }
            if (padMouseKey) {
                padUp(padMouseKey);
                padMouseKey = 0;
                padRepaint();
            }
        });

        // PC mouse drag on the virtual joystick
        var dpadEl = $('dpad');
        if (dpadEl) {
            dpadEl.addEventListener('mousedown', function (e) {
                if (e.button !== 0 || Date.now() - lastTouchAt < 800) return;
                e.preventDefault();
                padMouseStick = true;
                stickApply('mouse', e.clientX, e.clientY);
            });
            window.addEventListener('mousemove', function (e) {
                if (!padMouseStick) return;
                e.preventDefault();
                stickApply('mouse', e.clientX, e.clientY);
            });
            window.addEventListener('mouseup', function () {
                if (!padMouseStick) return;
                padMouseStick = false;
                stickRelease('mouse');
            });
        }

        var tgl = $('pad-toggle');
        if (tgl) tgl.addEventListener('click', function () {
            setPad(!padEl.classList.contains('on'));
        });

        var t9Btn = $('t9-toggle');
        if (t9Btn) t9Btn.addEventListener('click', function () {
            var open = document.body.classList.toggle('t9-open');
            t9Btn.textContent = open ? 'PAD' : '123';
            t9Btn.setAttribute('aria-pressed', open ? 'true' : 'false');
            padReleaseAll();
            fitScreen();
        });

        var fsBtn = $('fs-btn');
        if (fsBtn) fsBtn.addEventListener('click', function () {
            try {
                var doc = document;
                var cur = doc.fullscreenElement || doc.webkitFullscreenElement;
                if (!cur) {
                    var req = doc.documentElement.requestFullscreen
                        || doc.documentElement.webkitRequestFullscreen;
                    if (req) {
                        var p = req.call(doc.documentElement);
                        if (p && p.then) p.then(function () {
                            try {
                                if (screen.orientation && screen.orientation.lock) {
                                    screen.orientation.lock('landscape')
                                        .catch(function () { /* no soportado */ });
                                }
                            } catch (e2) { /* no soportado */ }
                            fitScreen();
                        }).catch(function () { /* denegado */ });
                    }
                } else {
                    var exit = doc.exitFullscreen || doc.webkitExitFullscreen;
                    if (exit) exit.call(doc);
                }
            } catch (e) { /* sin pantalla completa */ }
        });
        document.addEventListener('fullscreenchange', function () {
            var b = $('fs-btn');
            var cur = document.fullscreenElement || document.webkitFullscreenElement;
            if (b) b.style.display = cur ? 'none' : '';
            fitScreen();
        });
        document.addEventListener('webkitfullscreenchange', function () {
            var b = $('fs-btn');
            var cur = document.fullscreenElement || document.webkitFullscreenElement;
            if (b) b.style.display = cur ? 'none' : '';
            fitScreen();
        });
    }

    // mantener la pantalla encendida mientras se juega
    var wakeLock = null;
    function reqWake() {
        try {
            if ('wakeLock' in navigator && navigator.wakeLock && navigator.wakeLock.request) {
                navigator.wakeLock.request('screen').then(function (wl) {
                    wakeLock = wl;
                }).catch(function () { /* denegado */ });
            }
        } catch (e) { /* sin wake lock */ }
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', initShell);
    } else {
        initShell();
    }
})();
