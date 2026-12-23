# Seguimiento para el experto — dudas abiertas y siguientes pasos

**Repo:** https://github.com/jhoniwana/retrojav · commit `041b3a6` (49 juegos reconstruidos)

## Estado
- Los dos puntos de la revisión anterior están cerrados:
  - `drawRGB` con buffers `rgb`/`tmp` acotados por dimensión (240×200 final en la prueba 20→200, 2 canvas de buffer, clip enorme seguro, `C4DJ.bufferInfo()`).
  - `__surfMisses` en `getSurf()`: 0 fallos tras GC forzado + seguir jugando en Spider-Man, Wonder Zoo, UNO y God of War.
- **Collider 4D** (headless 30 s, intervalos 10 s): 1762 primitivas/s × ~0,009 ms ≈ 15 ms/s (~1,5 % del tiempo). El puente no parece cuello de botella en lo medido. La subida 72→1762 prim/s coincide con un cambio de escena; compararemos intervalos de la misma escena.
- **God of War: Betrayal**: arreglada la semántica del clip MIDP (`translate()` ya no desplaza el clip; `setClip/clipRect` relativos al origen actual; `getClip*` relativos al origen actual). Kratos y enemigos se dibujan correctamente.
- Aceptado el protocolo de prueba Android (HTML directo + snippet cada 60 s + jugar de verdad + captura por intervalo, p95 <20 ms, heap sin crecimiento sostenido, `misses=0`, sensación igual al minuto 15; si empeora con métricas estables, 10 s en Performance y repetir en frío para descartar calor). De momento no hay teléfono conectado en este equipo (`adb devices` vacío), así que la prueba larga queda pendiente de hacerla en el teléfono.

## Preguntas — prueba en Android y atribución
1. En Android Chrome con `file://` ¿es fiable `performance.memory?.usedJSHeapSize` sin flags, o conviene usar CDP/HeapProfiler para la tendencia de heap? ¿Añadirías `canvas` vivos/creados a la instrumentación (hoy `C4DJ.perfStats()` no expone el número de superficies)?
2. Para demostrar que sigue en partida sin estar mirando: ¿te parece bien un modo opt-in (`?perf=1`) que muestre HUD/log y guarde una captura/hash por intervalo (p. ej. en `window.__perfShots` o `localStorage`), o preferís que la prueba sea estrictamente manual con capturas? ¿Merece la pena un "piloto" que detecte si estamos en menú frente a gameplay, o es frágil?
3. Si las métricas están estables pero al minuto 15 se siente peor: además de grabar 10 s en Performance en frío/caliente, ¿qué eventos concretos mirarías (long tasks, GC, raster/GPU, input latency, audio)? ¿Conviene repetir la prueba con sonido activado y desactivado?
4. `tick+blit` mide solo el callback rAF; si el juego hace trabajo en otros hilos/timers, ¿cómo lo atribuimos sin meter demasiado overhead (marcas `performance.mark` dentro de `paint`/`run`, o solo Chrome tracing)? ¿Cada cuánto muestrear para no distorsionar el rendimiento?

## Preguntas — runtime y optimización
5. Collider 4D crea ~487 canvas al arrancar (y ~350 al cambiar de escena, vía `surfaceFromPixels`/`Image.createImage`), luego 0–2 por intervalo estable; el heap sube ~6 MB en esas cargas. ¿Es aceptable o recomendáis pool/atlas de superficies? ¿Cómo distinguir en Android una carga de escena de una fuga?
6. Texto: `Graphics.drawString` usa `ctx.fillText`; God of War y otros juegos usan fuentes bitmap propias. ¿Vale la pena un atlas/caché de texto ahora o solo si el perfil de Android lo señala?
7. `drawRegion`: la ruta actual hace `save/translate/drawImage/restore` incluso con transform 0. En Collider el puente no pesa, pero God of War hace muchísimas regiones por frame. ¿Añadiríais un fast path para transform 0 / sprites precortados, o mediríais primero God of War en Android?
8. Archivos: 49 HTML autocontenidos (63 MB en `games/`, el mayor 6,3 MB con recursos en base64). ¿Separar `game.js`/recursos para que GitHub Pages los cachee y el móvil no decodifique tanto base64, o mantener self-contained? ¿El coste de parseo/memoria es significativo en Android?
9. Repo: `.git` pesa ~286 MB por puertos pesados antiguos ya eliminados (p. ej. Edge 52 MB). ¿Afecta a GitHub Pages o conviene limpiar historia? ¿Y compresión/brotli de los HTML?
10. Audio: sintetizador MIDI/WAV en JS. ¿Medir con audio activo dentro de los 15 min o en prueba aparte? ¿Recomendáis audio off por defecto en móvil por batería/calor?
11. Límite de 30 FPS con acumulador y presentación solo si cambia la superficie: ¿lo dejaríais así o añadiríais bajada dinámica de FPS si el dispositivo calienta? ¿Qué pacing consideráis más seguro en Android?

## Preguntas — portear mejor y más rápido
12. **Build actual**: cada juego compila shim + stubs + juego con ECJ y TeaVM (~35–120 s); reconstruir 49 con 4 workers tardó varios minutos y `prepare_game` volvió a pedir la página de MyAbandonware aunque el ZIP estaba cacheado (fallos por DNS en 28 juegos; hubo que reintentar). ¿Qué optimización daría más retorno: builds realmente offline desde el ZIP cacheado, cachear patcher/shim compilado, TeaVM incremental, actualizar versión de TeaVM u otra arquitectura de build?
13. **Selección de juegos**: ¿cómo detectar temprano incompatibilidades (M3G/Mascot, APIs vendor, anti-tamper/DRM como las comprobaciones `_B_B._BB` de God of War) antes de gastar build? ¿Podemos puntuar portabilidad escaneando referencias de clases y qué APIs son señales rojas fiables?
14. **Verificación funcional**: `smoke_test.py` y `review_games.py` solo pulsan Enter y miran que haya píxeles; no detectaron los sprites ausentes de God of War (eso lo vimos a ojo). ¿Recomendáis un emulador J2ME de referencia + golden screenshots, o un test harness Java del shim (Image/Graphics/clip/transformaciones/alfa/Font/RecordStore/GameCanvas)? ¿Cuál es el mínimo práctico que evitaría regresiones como esta?
15. **Cobertura del shim**: ¿priorizar más APIs (Nokia FullCanvas, Samsung/Sprint, FileConnection, Location, M3G…) o portar más juegos con lo actual? Los stubs actuales son silenciosos en parte; ¿añadiríais log de APIs no implementadas tras `?debug=1`?
16. Juegos ofuscados o con comprobaciones anti-tamper: ¿parcharlas de forma genérica, evitarlas o hay una pauta de depuración rápida (logs JS, instrumentar `Graphics`, comparar contra emulador)?
17. Si tuvieras que priorizar **5 mejoras** después de la prueba Android —tanto de rendimiento como de velocidad/calidad de porteo— ¿cuáles serían y por qué?
