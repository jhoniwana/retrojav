# j2me-web-port

Small toolkit for porting J2ME (MIDP) games to a single self-contained HTML file that runs in the browser.

It is based on the Collider 4D web port approach (TeaVM + a MIDP shim + a JS glue layer).

## What it does

1. **Patches game bytecode** (`patcher/`) with ASM:
   - `Class.getResourceAsStream(...)` -> `collider.web.Res.get(...)`
   - `System.getProperty(...)` -> `collider.web.Sys.prop(...)`
   - `System.exit(...)` -> `collider.web.Sys.exit(...)`
   - renames conflicting obfuscated fields (TeaVM/JS name clashes)
2. **Compiles a MIDP shim** (`shim/`) (Canvas/GameCanvas/Graphics/Image/Font/Display, RMS, Audio/Player, MIDlet lifecycle) with ECJ.
3. **Compiles to JavaScript** with TeaVM (Maven plugin, async enabled).
4. **Assembles one HTML** (`assemble.py`) embedding game resources as base64 + `glue/midisynth.js` + `glue/boot.js` + generated `game.js` into `shell.template.html`.

## Folder layout

- `build.sh` — main build script.
- `assemble.py` — packs resources and builds the final HTML.
- `shell.template.html` — HTML shell (canvas, overlays, mobile keypad).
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
- `TEAVM_VERSION`: TeaVM version (default: `0.11.0`).

## Notes / limits

- This is a pragmatic shim, not a full MIDP implementation. APIs used by the target game may need to be added.
- Audio: MIDI playback is synthesized in-browser (`midisynth.js`); WAV/PCM is handled by the JS bridge.
- Save data (RMS) is stored in browser `localStorage`.
- Some games rely on device-specific classes (Nokia/Samsung/etc.) or unsupported APIs; those need extra shims/patches.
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
