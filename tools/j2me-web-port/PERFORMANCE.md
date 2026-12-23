# Performance and validation

These notes describe how the retrojav web runtime is built for low-end/mobile browsers, how it is instrumented, and how to validate a game on a real phone.

## Runtime architecture

- Each J2ME game is compiled with **TeaVM 0.17.1** into one `game.js`, together with the Java MIDP shim (`shim/src`) and the `C4DJ` JS bridge (`glue/boot.js`).
- Games draw onto native-resolution Canvas 2D surfaces (usually `240×320`; landscape ports such as Collider 4D use `320×240`). The visible canvas stays at that native resolution and is scaled by CSS with `image-rendering: pixelated`; there is no device-pixel-ratio enlargement.
- `glue/boot.js` exposes stateless primitives (`fillRect`, `drawRegion`, `drawRGB`, `drawString`, …) and a `requestAnimationFrame` loop that presents the active game surface to `#screen`.
- The catalog is static HTML/CSS (no Three.js or decorative WebGL canvas). A game iframe is created only after the user taps Play, and decorative CSS animations pause while a game is open (`body.playing`).

## Correctness and performance fixes

1. **Balanced `save()/restore()` and paths.** Every primitive restores its canvas state; `drawLine` uses `fillRect` for pixel-exact 1px strokes (also important for bitmap fonts); path operations call `beginPath()`. `prep()` skips `clip()` when the clip covers the whole canvas.
2. **Surface lifetime.** `glue/boot.js` stores canvases in `WeakRef`s instead of strong references; each Java `Image` keeps a strong `JSObject` handle (`Canvas2D.surfaceHandle`) while it is alive, and `Image.surf()` reads it so optimizers cannot eliminate it. The screen surface is kept strong in JS (`markScreen`). `Image.recreate()` disposes the old canvas (`width = height = 0`). Dead weak refs are pruned in `createSurface`, `surfaceFromPixels` and `surfaceFromRegion`. `getSurf()` increments `window.__surfMisses` if a live surface disappears.
3. **`drawRegion` without per-sprite allocations.** `Graphics.drawRegion` calls `C4DJ.drawRegion` directly. All eight MIDP transforms are implemented in JS (`boot.js`) and Java (`Image.java`), verified with an asymmetric 3×3 pattern (including `MIRROR_ROT270` / transform 4 and `MIRROR_ROT90` / transform 7).
4. **Bounded `drawRGB` buffers.** Without alpha: `putImageData(img, dx, dy, 0, 0, dw, dh)`. With alpha: `putImageData` into a temporary buffer plus `drawImage`. Each buffer grows **independently per dimension** (`max(dw, currentWidth)`, `max(dh, currentHeight)`, no doubling). The clip is first clamped to the destination surface (`surf.width/height`) and then to the blit rectangle, so huge/negative `setClip` values cannot inflate buffers or write outside. `C4DJ.bufferInfo()` reports `rgbW/rgbH/tmpW/tmpH`. Test with heights 20→30→50→100→200: both buffers stay `240×200`, only 3 canvases total are created (target + 2 buffers), huge clips stay bounded, pixel `[255,0,0,255]` is correct.
5. **MIDP clip semantics.** The clip is stored in **device pixels**; `translate()` does not move it. `setClip`/`clipRect` receive coordinates relative to the current origin and intersect with the canvas; `getClip*` return coordinates relative to that same origin. This fixed missing world sprites in God of War: Betrayal (camera translation previously shifted the clip off-screen). `TiledLayer` reads `getClipX/Y` directly.
6. **Loop pacing and presentation.** The loop uses a drift-correcting accumulator targeting ~30 FPS (`lastPresent += minDt * floor(elapsed/minDt)`), pauses ticks when `document.hidden`, and only redraws `#screen` when the active surface version changed. The visible canvas uses `{ alpha: false }` and `imageSmoothingEnabled = false`.
7. **Instrumentation.** `C4DJ.perfEnable(true)` resets counters and wraps C4DJ primitives; `C4DJ.perfStats()` returns tick+blit p50/p95/p99/max, primitive count/sec and ms; `C4DJ.bufferInfo()` reports drawRGB buffer sizes; `window.__surfMisses` counts missing live surfaces. `perf_probe.py` resets counters at every interval and also tracks heap, canvas creations, rAF cadence and long tasks.
8. **Portal and input.** No Three.js; CSS animations pause while playing. The catalog forwards keyboard input to the game iframe (focus or `postMessage` fallback). `boot.js` maps arrows/WASD, Enter/Space, Z/X, digits, `*`, `#` and provides a multi-touch/keypad overlay.

## Desktop profiling

Reproducible probe for development:

```bash
# quick run
python3 tools/j2me-web-port/perf_probe.py games/collider-4d.html --seconds 30 --interval 10

# headed desktop window + GPU (optional reference, not a substitute for Android)
python3 tools/j2me-web-port/perf_probe.py games/collider-4d.html --headed --seconds 900 --interval 60
```

`--enable-precise-memory-info` is always enabled in the probe. Every interval resets its counters (`C4DJ.perfEnable(true)`, `__surfMisses`, frame/rAF/long-task queues) and reports:

- JS heap (`heapKB`, `heapDeltaKB`);
- canvases created in the interval;
- `surfaceMisses`;
- `save/restore` depth (final/max);
- frames + rAF p50/p95/p99/max;
- long tasks (`count/max/p95`);
- primitives/second, total/average primitive ms;
- tick+blit p50/p95/p99/max;
- `bufferInfo()` (`rgbW/rgbH/tmpW/tmpH`).

Why intervals: `perfTicks` keeps only the latest 3000 samples (~100 s at 30 FPS), so a 15-minute final summary would hide drift. Compare intervals from the **same scene** (menu/loading vs gameplay changes primitive rates).

If a Chrome window is hidden/behind another window on the desktop, Chromium throttles `requestAnimationFrame` (~1 s); keep the window in the foreground for desktop runs.

### Reference measurements (Desktop Chrome, not phone)

- **Collider 4D** (headless 30 s, 10 s intervals): final depth 0 / max 1; `surfaceMisses` 0; `rgb` buffer 320×212 in the gameplay interval; primitives 72→567→1762/s with 0.018→0.008→0.009 ms average per primitive (~15 ms/s at the active rate, ≈1.5% of wall time); tick+blit p95 0.1→0.2→0.3 ms; rAF p95 16.7–16.8 ms. Canvas/heap peaks (487 at startup, 353 on a scene load, 2 in a stable interval) coincide with one-off `surfaceFromPixels` scene loads, not per-frame leaks; 0 missing surfaces.
- **UNO** (headless 10 s, precise memory): max depth 2 / final 0; 0 new canvases in the interval; 0 misses; heap +1036 KB at startup; 1862 primitives (186/s), 3.2 ms total (0.002 ms/primitive); tick+blit p95 0.1 ms / p99 0.2 ms; rAF p95 16.7 ms.
- **Might and Magic II** (headless 10 s): max depth 1 / final 0; 0 misses; 2782 primitives (277/s), 42.1 ms total (0.015 ms/primitive); tick+blit p95 0.1 ms; rAF p95 16.8 ms; 2 new canvases and +5989 KB heap on a scene load.
- **Forced GC** (4× CDP `HeapProfiler.collectGarbage` while continuing to play): Spider-Man (19 colors / 8657 non-black pixels), Wonder Zoo (195 / 14415), UNO (84 / 19045) and God of War (265 / 18270) all had `__surfMisses = 0` and no errors.
- **`drawRGB` isolated test**: 14 variable-size calls; 2 buffer canvases; final buffer 240×200 for both `rgb` and `tmp`; huge clip clamped; output pixel correct.
- **God of War: Betrayal**: after the clip fix, Kratos and enemies render in gameplay (`240×320`, 320 colors, 18565 non-black pixels, 0 misses) with camera translation active.

## Android 15-minute validation

Desktop `--headed` runs are a development reference only: a phone has a different GPU, memory budget, thermal behavior and sustained performance. The acceptance test is run on Android Chrome by opening the game HTML **directly** (not through the catalog) and pasting this into the `chrome://inspect` console:

```js
C4DJ.perfEnable(true);
setInterval(() => {
  console.log(JSON.stringify({
    ...C4DJ.perfStats(),
    ...C4DJ.bufferInfo(),
    misses: window.__surfMisses || 0,
    heap: performance.memory?.usedJSHeapSize
  }));
  C4DJ.perfEnable(true);
}, 60000);
```

### Procedure and acceptance criteria

1. **Play the game manually and stay in the same gameplay scene.** Record a screenshot (or a canvas hash/thumbnail) per minute to prove the game is still in gameplay. The desktop `perf_probe.py` auto-presses Right+Enter and may wander into a menu over 15 minutes, so it is not valid evidence of staying in gameplay.
2. Compare intervals from the same scene; loading/menu transitions can produce temporary canvas/heap bursts and primitive-rate changes.
3. The test passes if:
   - p95 of `tick+blit` stays **below 20 ms**;
   - the heap rises and falls with loading/GC but **does not grow continuously**;
   - `misses` stays at **0**;
   - minute 15 feels the same as minute 1.
4. If metrics look flat but the phone feels slower: record 10 seconds in Chrome's **Performance** panel, let the phone cool down, and repeat a cold run to rule out thermal throttling before blaming the port.
5. Optional/extended checks: repeat with audio off/on, log live canvas counts via CDP, and compare with the GPU/raster view in Performance when `tick+blit` does not explain a slowdown (it measures only the rAF callback, not work done by game timers/threads outside it).

Current status: the desktop measurements above are complete; the 15-minute Android run is still to be performed on a physical phone (no device was connected during the last pass).

## Optional follow-ups if a phone profile calls for them

Do these only if the Android profile shows a concrete problem:

- **Text atlas/cache** if `drawString`/`fillText` dominates raster time/pixel jitter (many games use their own bitmap fonts; the shim uses browser fonts).
- **`Image.createImage` pool or atlas** if repeated scene loads cause visible long tasks on a low-end phone. Collider 4D creates ~500 offscreen surfaces at startup/scene changes (via `surfaceFromPixels`), which is one-time per scene, not continuous growth.
- **`drawRegion` fast path for transform 0** if sprite-heavy games such as God of War show high primitive time on Android; Collider 4D shows the bridge overhead itself is small.
- **Split runtime/assets instead of single-file HTML** if parse/memory of multi-MB base64 resources is significant on low-memory phones.
- **Dynamic FPS or audio-default policy** if the phone heats up over 15 minutes; measure first with sound on/off.
- **Cleanup of old repository history** (`.git` contains previously removed large ports) does not affect GitHub Pages serving, only clone size.
