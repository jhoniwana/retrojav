# Rendimiento — notas para revisión con experto

## Arquitectura del port
- Cada juego J2ME se compila con **TeaVM 0.17.1** a un único `game.js`, con un **MIDP shim en Java** (`shim/src`) y un puente JS **C4DJ** (`glue/boot.js`).
- El juego dibuja sobre superficies Canvas 2D de tamaño nativo (normalmente 240×320; Collider 4D 320×240). El canvas visible conserva exactamente esa resolución y se escala por CSS con `image-rendering: pixelated` (sin DPR).
- `glue/boot.js` expone primitivas “stateless” (`fillRect`, `drawRegion`, `drawRGB`, `drawString`, …) y un bucle `requestAnimationFrame` que presenta la superficie de pantalla en `#screen`.
- El catálogo es un HTML estático con CSS (sin Three.js ni canvas de fondo). El juego va en un `<iframe>` y solo se carga tras el tap.

## Qué se corrigió tras las revisiones
1. **`save()/restore()` y paths**: todas las primitivas balancean `save/restore`; `drawLine` usa `fillRect` para líneas de 1px (arregla fuentes bitmap como UNO) y las operaciones de path hacen `beginPath()`. `prep()` ya no aplica `clip()` cuando el rectángulo cubre todo el lienzo.
2. **Ciclo de vida de superficies**: `glue/boot.js` guarda `WeakRef`s al canvas en lugar de referencias fuertes; cada `Image` de Java mantiene una referencia `JSObject` al canvas mientras vive (`Canvas2D.surfaceHandle`), de modo que los canvas pueden ser recolectados al morir la imagen Java. La superficie de pantalla se conserva fuerte en JS (`markScreen`). `Image.recreate()` descarta la superficie anterior con `width = height = 0` (`disposeSurface`). `getSurf()` incrementa `window.__surfMisses` si una superficie viva desaparece; las pruebas de GC forzado comprueban que quede en 0.
3. **`drawRegion` sin asignaciones**: `Graphics.drawRegion` llama directo a `C4DJ.drawRegion` (sin crear un `Image`/canvas por sprite); se corrigieron las 8 transformaciones MIDP, incluidas `MIRROR_ROT270` (4) y `MIRROR_ROT90` (7), verificadas con un patrón asimétrico (3×3 tipo “F”).
4. **`drawRGB` con buffers contenidos**: sin alfa `putImageData(img, dx, dy, 0, 0, dw, dh)`; con alfa `putImageData` en temporal + `drawImage`. Cada buffer crece **por dimensión por separado** (`max(dw, ancho_actual)`, `max(dh, alto_actual)`, sin duplicar). El clip se recorta primero a `surf.width/height` y luego al rectángulo del blit, así `setClip` enormes/negativos no inflan los buffers ni dibujan fuera. `C4DJ.bufferInfo()` expone los tamaños resultantes. Prueba con alturas 20→30→50→100→200: ambos buffers terminan en 240×200, se crean solo 3 canvas y el píxel/clip son correctos.
5. **Semántica de clip MIDP**: el clip se guarda en coordenadas de **dispositivo**; `translate()` no lo mueve. `setClip`/`clipRect` reciben coordenadas relativas al origen actual y se intersectan con el lienzo; `getClip*` las devuelve relativas a ese mismo origen. Antes el clip se desplazaba con la traslación y recortaba fuera de pantalla los sprites del mundo (God of War: Betrayal perdía a Kratos y enemigos al mover la cámara). `TiledLayer` usa `getClipX/Y` directamente.
6. **Riesgo `canvasRef`/WeakRef**: `Image.canvasRef` se lee en `Image.surf()` antes de devolver el id (`if (canvasRef == null) holdSurface()`) además del chequeo con GC forzado; el barrido de `WeakRef` muertas se hace en `createSurface`, `surfaceFromPixels` y `surfaceFromRegion`.
7. **Bucle**: acumulador para mantener ~30 FPS sin caer a 20 por jitter (`lastPresent += minDt * floor(elapsed/minDt)`); pausa ticks cuando `document.hidden`; contexto del canvas visible con `{ alpha: false }`; instrumentación opcional `C4DJ.perfEnable(true)` / `C4DJ.perfStats()` para p50/p95/p99 de tick+dibujo y primitivas por segundo.
8. **Portal**: no hay Three.js; se pausan las animaciones CSS decorativas del hero mientras el player está abierto (`body.playing`).
9. **Teclado**: el catálogo reenvía teclas (WASD/flechas/Enter/Z/X/números) al iframe si el foco está en la página padre, con fallback `postMessage` (file://).

## Diagnóstico
Herramienta reproducible:

```bash
python3 tools/j2me-web-port/perf_probe.py games/collider-4d.html --seconds 30 --interval 10
# prueba real de 15 min con ventana/GPU (primer plano):
python3 tools/j2me-web-port/perf_probe.py games/collider-4d.html --headed --seconds 900 --interval 60
```

`--headed` usa ventana real sin `--disable-gpu`; `--enable-precise-memory-info` ya se activa siempre. **Cada intervalo reinicia contadores** (`C4DJ.perfEnable(true)` y `__surfMisses`, rAF/cola de frames) y reporta: heap (`heapKB`/`heapDeltaKB`), canvas creados en el intervalo, fallos de superficie, profundidad de `save/restore` (final/máx), frames rAF + percentiles, long tasks, primitivas/segundo + ms totales/medias, y p50/p95/p99/max de tick+dibujo. `perfTicks` conserva solo las últimas 3000 muestras, por eso el resumen por intervalo es necesario en una prueba de 15 min. `bufferInfo` reporta `rgbW/rgbH/tmpW/tmpH`.

Nota: si la ventana de Chrome queda oculta/detrás de otra en el escritorio, Chromium throttlea `requestAnimationFrame` (~1 s); la prueba larga debe hacerse con la ventana en primer plano o en un dispositivo Android real vía `chrome://inspect`.

## Muestras (Chrome; pendiente prueba Android de 15 min)
- **Collider 4D** (headless 30 s, intervalos de 10 s, memoria precisa): `depth` final 0 / máx 1; `surfaceMisses` 0; `rgb` 320×212 al entrar en escena; primitivas 72→567→1762/s con 0,018→0,008→0,009 ms de media por primitiva; tick+blit p95 0,1→0,2→0,3 ms; rAF p95 16,7–16,8 ms. Picos de canvas (487 en arranque, 353 al cargar otra escena, 2 en intervalo estable) y de heap coinciden con cargas únicas de superficies (`surfaceFromPixels`), no con el bucle de render; 0 fallos de superficie. Prueba headed corta 10 s: intervalo de 5 s con 456 frames rAF (p95 16,7 ms), tick+blit p95 0,1 ms, 0 fallos.
- **UNO** (headless 10 s, memoria precisa): `depth` máx 2 / final 0; `canvases` 0 nuevos en intervalo; `surfaceMisses` 0; heap +1036 KB (arranque); 1862 primitivas (186/s), 3,2 ms totales (0,002 ms/primitiva); tick+blit p95 0,1 ms / p99 0,2 ms; rAF p95 16,7 ms; 0 long tasks durante la partida.
- **UNO** (headed 8 s anterior, ventana real): mismo `depth`/canvas; 1862 primitivas (186/s), 4,7 ms totales; rAF p95 16,7 ms (pico de arranque).
- **Might and Magic II** (headless 10 s): `depth` máx 1 / final 0; `surfaceMisses` 0; 2782 primitivas (277/s), 42,1 ms totales (0,015 ms/primitiva); tick+blit p95 0,1 ms; rAF p95 16,8 ms; heap +5989 KB y 2 canvas nuevos por carga de escena.
- **Test JS aislado `drawRGB`**: 14 llamadas de tamaños variables; solo 2 canvas de buffer (no se recrean por tamaño); tamaño final 240×200 para `rgb` y `tmp`; clip enorme recortado sin crecimiento; píxel `[255,0,0,255]` correcto.
- **GC forzado** (4× `HeapProfiler.collectGarbage` + seguir jugando): Spider-Man (19 colores / 8657 px no negros), Wonder Zoo (195 / 14415) y UNO (84 / 19045) con `__surfMisses = 0` y sin errores; God of War (265 colores / 18270 px no negros) también con 0 fallos.
- **God of War: Betrayal**: tras corregir el clip MIDP se ven Kratos y enemigos en gameplay (240×320, 320 colores, 18565 px no negros, 0 fallos), con la cámara/traslación activa.
- **Transformaciones 4 y 7** corregidas y verificadas con patrón 3×3 asimétrico: las 8 coinciden con las fórmulas MIDP.

## Prueba de 15 min en Android (criterios acordados)
`--headed` en el PC (y el modo headless) **no sustituyen a Android**: cambian GPU, memoria, gestión térmica y rendimiento sostenido.

1. Abrir el `games/<juego>.html` directamente en Chrome Android (no hace falta el catálogo) y pegar en la consola de `chrome://inspect`:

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

2. **Jugar de verdad**: permanecer en la misma escena de juego; anotar captura (o miniatura/hash del canvas) por intervalo para demostrar que sigue en partida. El `perf_probe.py` de escritorio solo pulsa derecha y Enter periódicamente, así que en 15 min puede terminar en un menú; no vale como prueba de "sigue en partida". Comparar intervalos de la misma escena (la subida 72→1762 primitivas/s de Collider 4D coincide con una carga de escena).
3. Criterios de aceptación:
   - p95 de `tick+blit` estable por debajo de **20 ms**;
   - heap sube y baja (cargas/GC) pero **no crece sin parar**;
   - `misses` se mantiene en **0**;
   - al minuto 15 se siente igual que al minuto 1.
4. Si las métricas están estables pero se nota peor: grabar 10 s en el panel **Performance**, dejar enfriar el teléfono y repetir en frío para descartar throttling térmico antes de culpar al código.

## Otros puntos a revisar si aparece lag
- `Graphics.drawString` usa `ctx.fillText` (fuente del navegador); un atlas bitmap o cache de strings daría píxeles más nítidos y evitaría coste de texto.
- `Image.createImage(w,h)` crea un canvas por superficie; Collider 4D crea ~500 al arrancar/cambiar de escena. Si el perfil de 15 min en Android muestra pausas repetidas, considerar pool/atlas, pero no se observó crecimiento continuo en los intervalos estables.
- `Surface` de Java: si se añaden APIs que crean `int surf` fuera de `Image`, recordar guardar su `JSObject`.
- Medir en Android con `chrome://inspect`: p95 de tick+presentación < 20 ms y heap estable tras 15 min; registrar cada minuto con `--interval 60`; probar desactivar “Accelerated 2D canvas” en `chrome://flags` si Chrome degrada con el tiempo.
