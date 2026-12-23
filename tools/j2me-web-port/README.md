# j2me-web-port

Small toolkit for porting J2ME (MIDP) games to a single self-contained HTML file that runs in the browser.

It is based on the Collider 4D web port approach (TeaVM + a MIDP shim + a JS glue layer).

## What it does

1. **Patches game bytecode** (`patcher/`) with ASM:
   - `Class.getResourceAsStream(...)` -> `collider.web.Res.get(...)`
   - `System.getProperty(...)` -> `collider.web.Sys.prop(...)`
   - `System.exit(...)` -> `collider.web.Sys.exit(...)`
   - `Thread.yield()` -> `collider.web.Sys.yield()` (keeps TeaVM's cooperative scheduler moving)
   - renames conflicting obfuscated fields (TeaVM/JS name clashes)
2. **Generates stubs** (`gen_stubs.py`) for missing vendor/mobile classes referenced by the game (Nokia, Sprint, Samsung, ...), while real MIDP/vendor APIs live in `shim/`.
3. **Compiles a MIDP shim** (`shim/`) (Canvas/GameCanvas/Graphics/Image/Font/Display, Form/List/TextField, game API, RMS, MMAPI audio, Nokia UI, MIDlet lifecycle) with ECJ.
4. **Compiles to JavaScript** with TeaVM (Maven plugin, async enabled).
5. **Assembles one HTML** (`assemble.py`) embedding game resources as base64 + the site font + `glue/midisynth.js` + `glue/boot.js` + generated `game.js` into the Pastel Arcade `shell.template.html`.

## Folder layout

- `build.sh` — main build script.
- `assemble.py` — packs resources and builds the final HTML.
- `port-myabandonware.py` — download/extract a game from MyAbandonware, build it, create the cover, and optionally add the catalog entry.
- `batch_port.py` — scrape top-rated J2ME pages, build/smoke-test in parallel workers, add only working games, commit/push in batches.
- `gen_stubs.py` — generates Java stubs for missing vendor APIs from class bytecode references.
- `refresh_shell.py` — re-skins already-built game HTMLs with the latest shell without recompiling TeaVM.
- `smoke_test.py` — headless Chromium check that a built game boots and renders.
- `review_games.py` — visual audit of all built games (canvas screenshots, pixel stats, contact sheets + JSON report).
- `rebuild_existing.py` — rebuilds all catalog games from cached source ZIPs with the current shim/boot.js, smoke-testing and replacing each HTML atomically.
- `perf_probe.py` — per-interval performance probe: JS heap, canvas creations, surface misses, save/restore depth, C4DJ primitives/sec and timing, tick+blit/rAF percentiles and long tasks (`--headed` for real GPU window, `--interval` for long runs).
- `PERFORMANCE.md` — performance notes and diagnostics for reviewing with an expert.
- `shell.template.html` — game HTML shell (Pastel Arcade theme, canvas, overlays, mobile keypad).
- `glue/boot.js` — JS runtime bridge (`C4DJ`: canvas primitives, RMS, WAV, input/render loop).
- `glue/midisynth.js` — real-time MIDI synthesizer used by the audio shim.
- `patcher/src/collider/patch/` — bytecode patchers (`PatchGame`, `FixHands`).
- `shim/src/` — MIDP/web shim (`javax.microedition.*`, `collider.web.*`, `Main.java`).
- `pom.xml` — TeaVM Maven config.

## Requirements

- Java JDK 17+ (`java`, `javac`)
- Maven 3.9+
- Python 3 + Pillow (`pip install pillow`) for JPG->PNG resource transcoding
- `curl`, `unzip`
- `ecj.jar` (Eclipse Compiler for Java) and `asm.jar` (ASM 9). `build.sh` can download them.

## Build a game

1. Extract the game JAR into a folder (classes + resources):

```bash
mkdir -p /tmp/game-src
unzip -q /path/to/game.jar -d /tmp/game-src
```

2. Run the build:

```bash
cd tools/j2me-web-port
GAME_SRC=/tmp/game-src \
GAME_NAME="My Game" \
GAME_TITLE="My Game" \
OUT_HTML=../../games/my-game.html \
MANIFEST=/tmp/game-src/META-INF/MANIFEST.MF \
./build.sh
```

### Environment variables

- `GAME_SRC` (required): extracted game directory (class files + assets).
- `OUT_HTML` (required): output HTML path.
- `GAME_NAME`: display name (default: `J2ME Game`).
- `GAME_TITLE`: HTML title (default: `GAME_NAME`).
- `MANIFEST`: path to MANIFEST.MF to copy MIDlet properties (name/vendor/version/icon). Optional.
- `SCREEN_W` / `SCREEN_H`: canvas size (default: `240x320`, common phone portrait). Use `320x240` for landscape games.
- `MVN`: maven binary (default: `mvn`).
- `JRE`: JAVA_HOME for TeaVM (default: current java home).
- `ECJ`: path to `ecj.jar` (auto-downloaded to `libs/` if missing).
- `ASM`: path to `asm.jar` (auto-downloaded to `libs/` if missing).
- `TEAVM_VERSION`: TeaVM version (default: `0.17.1`).

## Port from MyAbandonware

```bash
# single game (download + build + cover + catalog entry)
python3 tools/j2me-web-port/port-myabandonware.py \
  "https://www.myabandonware.com/game/pac-mania-5nq" \
  --slug pac-mania --add-to-catalog

# batch: top-rated pages 2-3, 3 workers, stop after 18 working ports,
# commit + push every 10 new games
python3 tools/j2me-web-port/batch_port.py --target 18 --workers 3 \
  --pages 2-3 --push-every 10
```

The batch runner only adds covers/catalog entries for games that pass
`smoke_test.py`; failures keep their log in

```
/home/jhon/.cache/retrojav-port/logs/<slug>.log
```

3D games that need M3G / Mascot Capsule are skipped.

## Rebuild existing games with a new shim / runtime

```bash
python3 tools/j2me-web-port/rebuild_existing.py --workers 3
```

It uses the cached downloads in `/home/jhon/.cache/retrojav-port/*.download.zip`.

## Refresh the shell of existing games

```bash
python3 tools/j2me-web-port/refresh_shell.py games/*.html
```

## Notes / limits

- This is a pragmatic shim, not a full MIDP implementation. APIs used by the target game may need to be added.
- Audio: MIDI playback is synthesized in-browser (`midisynth.js`); WAV/PCM is handled by the JS bridge.
- Save data (RMS) is stored in browser `localStorage`, namespaced per game (`c4d.rms.<game>.<store>`); legacy unprefixed keys are still read.
- Some games rely on device-specific classes (Nokia/Samsung/etc.) or unsupported APIs; `gen_stubs.py` covers no-op vendor calls, and real APIs are added in `shim/` as needed. M3G/Mascot 3D APIs are not supported.
- Obfuscated field/method name collisions are handled by `PatchGame`, but other bytecode edge cases may appear.

## Example in this repo

`Armadillo Gold Rush` (J2ME, MIDP 2.0, 240x320) was ported with this toolkit:

```bash
mkdir -p /tmp/armadillo && unzip -q /path/to/Armadillo*.jar -d /tmp/armadillo
cd tools/j2me-web-port
GAME_SRC=/tmp/armadillo GAME_NAME="Armadillo Gold Rush" GAME_TITLE="Armadillo Gold Rush" \
SCREEN_W=240 SCREEN_H=320 OUT_HTML=../../games/armadillo-gold-rush.html \
MANIFEST=/tmp/armadillo/META-INF/MANIFEST.MF ./build.sh
```
