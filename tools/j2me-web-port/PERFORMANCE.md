# Rendimiento — notas para revisión con experto

## Arquitectura del port
- Cada juego J2ME se compila con **TeaVM 0.17.1** a un único `game.js`, con un **MIDP shim en Java** (`shim/src`) y un puente JS **C4DJ** (`glue/boot.js`).
- El juego dibuja sobre superficies Canvas 2D de tamaño nativo (normalmente 240×320; Collider 4D 320×240). El canvas visible conserva exactamente esa resolución y se escala por CSS con `image-rendering: pixelated` (sin DPR).
- `glue/boot.js` expone primitivas “stateless” (`fillRect`, `drawRegion`, `drawRGB`, `drawString`, …) y un bucle `requestAnimationFrame` que presenta la superficie de pantalla en `#screen`.
- El catálogo es un HTML estático con CSS (sin Three.js ni canvas de fondo). El juego va en un `<iframe>` y solo se carga tras el tap.

## Qué se corrigió tras la revisión
1. **`save()/restore()` y paths**: todas las primitivas balancean `save/restore`; `drawLine` usa `fillRect` para líneas de 1px (arregla fuentes bitmap como UNO) y las operaciones de path hacen `beginPath()`. `prep()` ya no aplica `clip()` cuando el rectángulo cubre todo el lienzo.
2. **Ciclo de vida de superficies**: `glue/boot.js` guarda `WeakRef`s al canvas en lugar de referencias fuertes; cada `Image` de Java mantiene una referencia `JSObject` al canvas mientras vive (`Canvas2D.surfaceHandle`), de modo que los canvas pueden ser recolectados al morir la imagen Java. La superficie de pantalla se conserva fuerte en JS (`markScreen`). `Image.recreate()` descarta la superficie anterior con `width = height = 0` (`disposeSurface`).
3. **`drawRegion` sin asignaciones**: `Graphics.drawRegion` llama directo a `C4DJ.drawRegion` (sin crear un `Image`/canvas por sprite); se corrigieron las 8 transformaciones MIDP (`ROT90/180/270`, espejos). `drawRGB` reutiliza buffers `ImageData`/canvas temporal y marca la superficie como sucia.
4. **Bucle**: acumulador para mantener ~30 FPS sin caer a 20 por jitter (`lastPresent += minDt * floor(elapsed/minDt)`); pausa ticks cuando `document.hidden`; contexto del canvas visible con `{ alpha: false }`; instrumentación opcional `C4DJ.perfEnable(true)` / `C4DJ.perfStats()` para p50/p95/p99 de tick+dibujo.
5. **Portal**: no hay Three.js; se pausan las animaciones CSS decorativas del hero mientras el player está abierto (`body.playing`).
6. **Teclado**: el catálogo reenvía teclas (WASD/flechas/Enter/Z/X/números) al iframe si el foco está en la página padre, con fallback `postMessage` (file://).

## Diagnóstico
Herramienta reproducible: `python3 tools/j2me-web-port/perf_probe.py games/<juego>.html --seconds 15`

Mide:
- profundidad de `save/restore` (debe quedar estable, idealmente 0 al final de cada frame),
- canvas creados (no debe crecer durante la partida),
- heap JS, cadencia rAF (p50/p95/p99), tareas largas.

Muestras medidas (Chrome headless, 10 s, `perf_probe.py`):
- UNO: `depth` máx. 2 / final 0; `canvases` 14→14 (0 nuevos); heap 9766→9766 KB; tick+dibujo p50 0.0 ms, p95 0.1 ms, p99 0.2 ms.
- Might and Magic II: `depth` máx. 1 / final 0; `canvases` 5→7 (2 de carga de menú); heap 9766→9766 KB; tick+dibujo p95 0.1 ms, p99 0.2 ms; rAF p95 16.8 ms (navegador a 60 Hz; el juego presenta a ~30 fps).

## Otros puntos a revisar si aparece lag
- `Graphics.drawString` usa `ctx.fillText` (fuente del navegador); un atlas bitmap o cache de strings daría píxeles más nítidos y evitaría coste de texto.
- `Image.createImage(source, …)` sigue creando un canvas temporal (ahora recolectable); si un juego lo usa cada frame, considerar un pool.
- `Surface` de Java: si se añaden APIs que crean `int surf` fuera de `Image`, recordar guardar su `JSObject`.
- Medir en Android con `chrome://inspect`: p95 de tick+presentación < 20 ms y heap estable tras 15 min; probar desactivar “Accelerated 2D canvas” en `chrome://flags` si Chrome degrada con el tiempo.
