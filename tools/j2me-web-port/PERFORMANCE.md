# Rendimiento — notas para revisión con experto

## Arquitectura del port
- Cada juego J2ME se compila con **TeaVM 0.17.1** a un único `game.js`, con un **MIDP shim en Java** (`shim/src`) y un puente JS **C4DJ** (`glue/boot.js`).
- El juego dibuja sobre superficies Canvas 2D de tamaño nativo (normalmente 240×320; Collider 4D 320×240). El canvas visible conserva exactamente esa resolución y se escala por CSS con `image-rendering: pixelated` (sin DPR).
- `glue/boot.js` expone primitivas “stateless” (`fillRect`, `drawRegion`, `drawRGB`, `drawString`, …) y un bucle `requestAnimationFrame` que presenta la superficie de pantalla en `#screen`.
- El catálogo es un HTML estático con CSS (sin Three.js ni canvas de fondo). El juego va en un `<iframe>` y solo se carga tras el tap.

## Qué se corrigió tras la revisión
1. **`save()/restore()` y paths**: todas las primitivas balancean `save/restore`; `drawLine` usa `fillRect` para líneas de 1px (arregla fuentes bitmap como UNO) y las operaciones de path hacen `beginPath()`. `prep()` ya no aplica `clip()` cuando el rectángulo cubre todo el lienzo.
2. **Ciclo de vida de superficies**: `glue/boot.js` guarda `WeakRef`s al canvas en lugar de referencias fuertes; cada `Image` de Java mantiene una referencia `JSObject` al canvas mientras vive (`Canvas2D.surfaceHandle`), de modo que los canvas pueden ser recolectados al morir la imagen Java. La superficie de pantalla se conserva fuerte en JS (`markScreen`). `Image.recreate()` descarta la superficie anterior con `width = height = 0` (`disposeSurface`).
3. **`drawRegion` sin asignaciones**: `Graphics.drawRegion` llama directo a `C4DJ.drawRegion` (sin crear un `Image`/canvas por sprite); se corrigieron las 8 transformaciones MIDP, incluidas `MIRROR_ROT270` (4) y `MIRROR_ROT90` (7) verificadas con un patrón asimétrico (3×3 tipo “F”).
   **`drawRGB`** usa buffers crecientes (`ImageData` del tamaño máximo visto, stride = ancho del buffer): sin alfa `putImageData(img, dx, dy, 0, 0, dw, dh)`; con alfa `tmpCtx.putImageData(...)` + `ctx.drawImage(tmp, 0, 0, dw, dh, dx, dy, dw, dh)`.
4. **Riesgo `canvasRef`/WeakRef**: `Image.canvasRef` se lee en `Image.surf()` antes de devolver el id (`if (canvasRef == null) holdSurface()`) además del chequeo con GC forzado; el barrido de `WeakRef` muertas se hace en `createSurface`, `surfaceFromPixels` y `surfaceFromRegion`.
5. **Bucle**: acumulador para mantener ~30 FPS sin caer a 20 por jitter (`lastPresent += minDt * floor(elapsed/minDt)`); pausa ticks cuando `document.hidden`; contexto del canvas visible con `{ alpha: false }`; instrumentación opcional `C4DJ.perfEnable(true)` / `C4DJ.perfStats()` para p50/p95/p99 de tick+dibujo.
6. **Portal**: no hay Three.js; se pausan las animaciones CSS decorativas del hero mientras el player está abierto (`body.playing`).
7. **Teclado**: el catálogo reenvía teclas (WASD/flechas/Enter/Z/X/números) al iframe si el foco está en la página padre, con fallback `postMessage` (file://).

## Diagnóstico
Herramienta reproducible: `python3 tools/j2me-web-port/perf_probe.py games/<juego>.html --seconds 15`

Mide:
- profundidad de `save/restore` (debe quedar estable, idealmente 0 al final de cada frame),
- canvas creados (no debe crecer durante la partida),
- heap JS con `--enable-precise-memory-info`, cadencia rAF (p50/p95/p99), tareas largas,
- primitivas C4DJ por segundo y tiempo dentro de primitivas (`C4DJ.perfStats()`), además del tick+blit del bucle rAF.

Para prueba real: `python3 tools/j2me-web-port/perf_probe.py games/uno.html --headed --seconds 900` (ventana real, GPU, 15 min). El modo headless usa `--disable-gpu` y no reproduce la ruta GPU de Chrome. Nota: si la ventana de Chrome queda oculta/detrás de otra en el escritorio, Chromium throttlea `requestAnimationFrame` (~1 s); la prueba larga debe hacerse con la ventana en primer plano o en un dispositivo Android real vía `chrome://inspect`.

Muestras (Chrome, 10 s headless / 8-12 s headed; pendiente prueba Android de 15 min):
- UNO (headless 10 s, memoria precisa): `depth` máx. 2 / final 0; `canvases` 14→14 (0 nuevos); heap 8697→9715 KB (+1 MB por buffers de arranque, no por frame); tick+blit p95 0.1 ms / p99 0.2 ms; primitivas 1862 (186/s), 4.4 ms en total (0.002 ms/primitiva); 0 long tasks.
- UNO (headed 8 s, ventana real): mismo `depth`/canvas; 1862 primitivas (186/s), 4.7 ms total; rAF p95 16.7 ms (un pico de 1 s durante arranque).
- Might and Magic II (headless 10 s): `depth` máx. 1 / final 0; `canvases` 5→7 (solo carga de menú); heap delta 0 KB; tick+blit p95 0.1 ms, p99 0.2 ms; rAF p95 16.8 ms.
- Test JS aislado `drawRGB` con 14 llamadas de tamaños variables: solo 2 canvas de buffer (no se recrean por tamaño), píxel y clip correctos.
- Test GC forzado (3× `HeapProfiler.collectGarbage`): Spider-Man (19 colores / 8657 px no negros) y Wonder Zoo (40 / 14460) idénticos antes/después, sin errores: los canvas siguen vivos con las referencias Java.
- Transformaciones 4 y 7 corregidas y verificadas con patrón 3×3 asimétrico: las 8 coinciden con las fórmulas MIDP.

## Otros puntos a revisar si aparece lag
- `Graphics.drawString` usa `ctx.fillText` (fuente del navegador); un atlas bitmap o cache de strings daría píxeles más nítidos y evitaría coste de texto.
- `Image.createImage(source, …)` sigue creando un canvas temporal (ahora recolectable); si un juego lo usa cada frame, considerar un pool pequeño.
- `Graphics.drawString` usa `ctx.fillText`; un atlas bitmap/cache de strings es la mejora pendiente para texto.
- `Surface` de Java: si se añaden APIs que crean `int surf` fuera de `Image`, recordar guardar su `JSObject`.
- Medir en Android con `chrome://inspect`: p95 de tick+presentación < 20 ms y heap estable tras 15 min; probar desactivar “Accelerated 2D canvas” en `chrome://flags` si Chrome degrada con el tiempo.
