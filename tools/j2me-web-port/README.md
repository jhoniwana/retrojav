# j2me-web-port

Toolkit for porting J2ME (Java ME / MIDP) games into a **single self-contained HTML file** that runs in the browser, and for maintaining the retrojav catalog at scale.

It is based on the original Collider 4D TeaVM web-port approach: patch the game bytecode, compile the game together with a MIDP shim to JavaScript using TeaVM, then pack the generated JS, game resources and a small JS bridge into one HTML file.

## How it works

1. **Patch game bytecode** (`patcher/src/collider/patch/PatchGame.java`, ASM 9):
   - `Class.getResourceAsStream(name)` -> `collider.web.Res.get(class, name)` (embedded `C4D_RES` table)
   - `System.getProperty(name)` -> `collider.web.Sys.prop(name)` (phone properties such as `Nokia/E62`)
   - `System.exit(code)` -> `collider.web.Sys.exit(code)` (controlled browser shutdown)
   - `Thread.yield()` -> `collider.web.Sys.yield()` (yields to TeaVM's cooperative scheduler so busy-waits do not deadlock)
   - Renames obfuscated fields that collide by name/descriptor or with methods, because TeaVM's JS naming model would merge them.
   - `FixHands.java` applies a Collider-4D-specific compatibility fix when its layout is detected.
2. **Generate per-game config** (`build.sh`):
   - `collider.web.Cfg` from the game's `MANIFEST.MF`/JAD (MIDlet properties, screen size).
   - `RetroJavLauncher` with the detected MIDlet class and browser callbacks (tick, key, key repeat, char, pointer, visibility).
   - Neither file is checked into `shim/src`; they are generated per build.
3. **Generate missing API stubs** (`gen_stubs.py`):
   - Scans compiled game classes for referenced types not covered by the shim/JDK and writes no-op Java stubs so TeaVM can link.
   - Real implementations live in `shim/src`; stubs are only for vendor-specific classes that are optional or unused at runtime.
4. **Compile the shim + game**:
   - MIDP shim compiled with ECJ (`libs/ecj.jar`), then game classes and stubs are compiled together.
   - TeaVM (`pom.xml`, `teavm-maven-plugin` 0.17.1) emits minified `teavm-out/game.js` with async support enabled.
5. **Assemble one HTML** (`assemble.py`):
   - Inlines the site font, all game resources (JPEGs transcoded to PNG; everything base64 in `window.C4D_RES`), `glue/midisynth.js`, `glue/boot.js`, `teavm-out/game.js` and the Pastel Arcade shell (`shell.template.html`).

The resulting file is standalone: opening `games/<slug>.html` directly works offline. The catalog embeds it with `?booted=1` to skip the standalone boot overlay and forwards keyboard events into the iframe.

## Folder layout

| Path | Purpose |
|---|---|
| `build.sh` | Manual build entry point: patch, config, stubs, ECJ compile, TeaVM, assemble. |
| `assemble.py` | Packs resources + font + synth + bridge + `game.js` into `shell.template.html`. |
| `shell.template.html` | Pastel Arcade game page shell (canvas, boot/error overlays, keypad, fullscreen). |
| `pom.xml` | TeaVM Maven plugin configuration (`RetroJavLauncher` -> `game.js`). |
| `port-myabandonware.py` | Port one game from a MyAbandonware page: download/cache, extract, inspect metadata, build, cover, optional catalog entry. |
| `batch_port.py` | Scrape top-rated MyAbandonware pages, port in parallel workers, smoke-test, add covers/catalog entries, commit/push in batches. |
| `rebuild_existing.py` | Rebuild every cached catalog game with the current shim/shell/boot.js, atomically replacing HTMLs only after smoke tests. Works offline from cached ZIPs. |
| `refresh_covers.py` | Regenerate 360×480 catalog covers from MyAbandonware screenshots/game art (with ZIP cache reuse) or offline from cached ZIP resources; keeps backups in the cache dir. |
| `refresh_shell.py` | Refresh the HTML shell + embedded `boot.js` of existing ports without recompiling TeaVM. |
| `gen_stubs.py` | Generate no-op Java stubs for missing vendor APIs referenced by game bytecode. |
| `patcher/src/` | ASM bytecode patchers (`PatchGame.java`, `FixHands.java`). |
| `glue/boot.js` | Runtime bridge (`C4DJ`): canvases/surfaces, drawing primitives, RMS, audio hooks, keyboard/keypad, 30 FPS loop, fullscreen/wake lock, perf instrumentation. |
| `glue/midisynth.js` | Self-contained General MIDI-lite synthesizer/player for SMF MIDI data over Web Audio. |
| `shim/src/` | Java implementations of MIDP 2.0 / CLDC / Nokia / Collider web APIs. |
| `tests/test-midisynth.js` | Node self-test for the SMF parser (synthetic files, plus optional real `.mid` directory). |
| `smoke_test.py` | Headless Chromium check: boots, renders non-black output, no fatal JS errors, expected canvas size. |
| `review_games.py` | Screenshot/contact-sheet visual audit of built ports with blank/error detection. |
| `perf_probe.py` | Per-interval Chrome performance probe (heap, canvases, misses, primitives, tick+blit/rAF, long tasks, buffers). |
| `envutil.py` | Shared default for cache dir (`RETROJAV_PORT_CACHE`) and Chrome binary (`CHROME`). |
| `PERFORMANCE.md` | Runtime design decisions, profiling results and the Android 15-minute validation protocol. |
| `.gitignore` | Excludes `libs/`, `build/`, `target/`, `teavm-out/`, `__pycache__/` and `*.class`. |

## Requirements

- **JDK 17+** (`java`, `javac`) and **Maven 3.9+** (`mvn`).
- **Python 3** with **Pillow** (JPEG transcoding and cover generation) and **Playwright** (`pip install pillow playwright && playwright install chromium`, or use an existing Chrome via `CHROME`).
- **Node.js** only for `tests/test-midisynth.js`.
- `curl` and `unzip` for downloads/extraction.
- On first build, `build.sh` downloads `ecj.jar`, `asm.jar`, `teavm-jso*.jar` into `libs/` if missing.

Environment variables used by the Python tools:

| Variable | Default | Meaning |
|---|---|---|
| `RETROJAV_PORT_CACHE` | `~/.cache/retrojav-port` | Cache root: downloaded ZIPs, temp work dirs, build/review logs, worker copies. |
| `CHROME` | auto-detect (`/opt/google/chrome/chrome`, `google-chrome`, `chromium`) | Explicit Chrome/Chromium binary for Playwright. |
| `RETROJAV_REUSE_CACHE` | unset | Set to `1` to reuse an existing `<cache>/<slug>.download.zip` during online porting. |
| `RETROJAV_REVIEW_OUT` | `<cache>/review` | Output directory for `review_games.py`. |

## Build a game manually

Extract the JAR (or loose classes + resources + `META-INF/MANIFEST.MF`) into a directory, then:

```bash
cd tools/j2me-web-port
GAME_SRC=/tmp/game-src \
GAME_NAME="My Game" \
GAME_TITLE="My Game" \
SCREEN_W=240 SCREEN_H=320 \
MANIFEST=/tmp/game-src/META-INF/MANIFEST.MF \
OUT_HTML=../../games/my-game.html \
./build.sh
```

Build environment variables:

- `GAME_SRC` (required): extracted game directory (`.class` files, resources, optional manifest).
- `OUT_HTML` (required): output HTML path.
- `GAME_NAME` / `GAME_TITLE`: catalog/HTML display names.
- `MANIFEST`: `MANIFEST.MF` path used for `Cfg`/MIDlet detection (defaults to `$GAME_SRC/META-INF/MANIFEST.MF`).
- `MIDLET_CLASS`: override the auto-detected MIDlet class.
- `SCREEN_W` / `SCREEN_H`: native canvas size (default `240×320`; use `320×240` for landscape games).
- `MVN`, `JRE`, `ECJ`, `ASM`, `TEAVM_VERSION`: tool overrides.

## Port from MyAbandonware

Single game — downloads the J2ME ZIP, caches it, builds the HTML, generates a `360×480` cover and can add the catalog entry:

```bash
python3 tools/j2me-web-port/port-myabandonware.py \
  "https://www.myabandonware.com/game/pac-mania-5nq" \
  --slug pac-mania --genre Arcade --desc "Maze-chomping arcade classic" \
  --add-to-catalog
```

Options: `--slug` (required), `--name`, `--genre`, `--desc`, `--controls`, `--w`, `--h`, `--add-to-catalog`, `--no-build`. It extracts screen size from manifest/JAD properties, guesses the MIDlet class when needed, reads JSON-LD metadata for year/developer/publisher/genre, and writes the catalog entry (`year`, `developer`, `publisher`, `source` included when known). The downloaded ZIP is stored at `<cache>/<slug>.download.zip`.

Batch porting — scrapes top-rated pages, builds in isolated workers, smoke-tests before adding a game, commits/pushes in batches:

```bash
python3 tools/j2me-web-port/batch_port.py --target 18 --workers 3 \
  --pages 2-3 --push-every 10 [--resume] [--retry-failed]
```

- Per-game logs: `<cache>/logs/<slug>.log`; state: `<cache>/batch_state.json`; worker copies: `<cache>/workers/`.
- Games referencing M3G / Mascot Capsule 3D APIs (`javax/microedition/m3g`, `com/mascotcapsule/micro3d`, `com/superscape`) are skipped.
- Only games that pass `smoke_test.py` are added to `games/`, `covers/` and `assets/app.js`.

## Rebuild, refresh and local-source ports

Rebuild all cached catalog games with the current shim/glue/shell (no network needed):

```bash
python3 tools/j2me-web-port/rebuild_existing.py --workers 3
# or a subset:
python3 tools/j2me-web-port/rebuild_existing.py --only uno,god-of-war-betrayal --workers 1
```

- It loads the catalog from `assets/app.js`, extracts each game from `<cache>/<slug>.download.zip` (`offline=True`), builds in worker copies, runs `smoke_test.py`, and only then atomically replaces `games/<slug>.html`. A failed build restores the previous file. Covers/catalog entries are left untouched.
- Logs go to `<cache>/rebuild_logs/<slug>.log`; rolling backups to `<cache>/rebuild_backup/`.
- `collider-4d` and `armadillo-gold-rush` are local-source ports (their original archives are not on MyAbandonware) and are skipped by the batch rebuild; rebuild them locally with the same `build_game()` / `build.sh` flow when needed.

Regenerate catalog covers from cached source packs (online mode reuses the page for MyAbandonware screenshots; `--offline` uses only cached resources):

```bash
python3 tools/j2me-web-port/refresh_covers.py --workers 2
python3 tools/j2me-web-port/refresh_covers.py --only spider-man-ultimate-power,lode-runner
```

`make_cover` renders a 360×480 PNG with a blurred backdrop + contained full art (no cropping of the source screenshot/logo) and a dark title band whose font auto-fits the full game name in up to two/three lines. Games with no usable screenshot/art get a clean pastel monogram cover instead of a blank image. Existing covers are backed up under `<cache>/cover_backup/`.

Refresh shell/theme/font and embedded `boot.js` without recompiling TeaVM:

```bash
python3 tools/j2me-web-port/refresh_shell.py games/*.html
```

This updates the page head, font, keypad markup and `boot.js`; it does **not** recompile `game.js`, the Java shim, `midisynth.js` or change the canvas resolution. Use `rebuild_existing.py` for runtime/shim changes.

Example manual local build (Armadillo Gold Rush):

```bash
mkdir -p /tmp/armadillo && unzip -q /path/to/Armadillo*.jar -d /tmp/armadillo
cd tools/j2me-web-port
GAME_SRC=/tmp/armadillo GAME_NAME="Armadillo Gold Rush" GAME_TITLE="Armadillo Gold Rush" \
SCREEN_W=240 SCREEN_H=320 OUT_HTML=../../games/armadillo-gold-rush.html \
MANIFEST=/tmp/armadillo/META-INF/MANIFEST.MF ./build.sh
```

## Testing and QA

```bash
# 1. Headless boot/render smoke check (no fatal errors, non-empty canvas, expected size)
python3 tools/j2me-web-port/smoke_test.py games/uno.html
python3 tools/j2me-web-port/smoke_test.py games/n-o-v-a-near-orbit-vanguard-alliance.html --w 320 --h 240

# 2. Visual review: screenshots + contact sheets + review_report.json
python3 tools/j2me-web-port/review_games.py                 # all games/*.html
python3 tools/j2me-web-port/review_games.py games/uno.html  # selected games

# 3. Performance probe (desktop reference; counters reset every interval)
python3 tools/j2me-web-port/perf_probe.py games/collider-4d.html --seconds 30 --interval 10
python3 tools/j2me-web-port/perf_probe.py games/uno.html --seconds 15

# 4. MIDI parser self-test (optional path to a directory of real .mid files)
node tools/j2me-web-port/tests/test-midisynth.js
```

- `smoke_test.py` presses Enter after boot and checks canvas non-black/color content, boot/error overlays, JS errors and, when `--w/--h` are given, native canvas dimensions. `--wait` controls how long it waits before pressing Enter.
- `review_games.py` runs up to 3 headless workers, flags blank/low-content/erroring captures and writes `review_sheet_*.png` + `review_report.json` to `RETROJAV_REVIEW_OUT` (default `<cache>/review`). Splash/logo screens can be flagged as low-content; inspect the sheet.
- `perf_probe.py` reports per interval: precise JS heap + delta, canvases created, `surfaceMisses`, `save/restore` depth, rAF percentiles, long tasks, C4DJ primitives/sec + ms, tick+blit percentiles and `bufferInfo()`. `--headed` uses a real window/GPU (do not pass `--disable-gpu`). It auto-presses Right+Enter, so for long Android runs use the manual direct-HTML protocol in `PERFORMANCE.md` instead.
- Neither smoke nor review proves gameplay correctness; always play a bit (or capture gameplay frames) when adding a game.

## Runtime and shim coverage

### Canvas / MIDP rendering
- `Graphics` implements MIDP clip/translate semantics correctly: the clip is stored in device pixels, `translate()` does not move it, `setClip`/`clipRect` take coordinates relative to the current origin, and `getClip*` return coordinates relative to that origin; clips are clamped to the destination.
- `Image` decodes PNG in pure Java (`collider.web.Png`), supports mutable images, all 8 MIDP region transforms, RGB images and `getRGB`; immutable images keep an ARGB copy for `getRGB`, and surfaces are tracked with `WeakRef` in JS plus strong `JSObject` handles in Java.
- `Graphics.drawRegion` calls the JS bridge directly (no temporary canvas per sprite). `drawRGB` uses grow-only buffers sized independently per dimension and clips first to the destination surface. `drawString` uses browser fonts measured through `Canvas2D.measureText`.
- `GameCanvas`, `Canvas`, `Display`, `Form`, `List`, `Alert`, `TextBox`, `TextField`, `ChoiceGroup`, `Gauge`, `Spacer`, `ImageItem`, `StringItem`, `DateField`, `CustomItem`, `Command`, `Ticker`, and the game API (`Sprite`, `TiledLayer`, `LayerManager`, `Layer`) are provided.
- JPEG resources are transcoded to PNG during assembly because the runtime PNG decoder is pure Java.

### Audio, storage, input and lifecycle
- **RMS:** `RecordStore` is implemented on `localStorage`, namespaced as `c4d.rms.<game>.<store>` (with legacy key fallback). Storage failures/quota are tolerated in memory.
- **MMAPI / Nokia Sound:** `Manager` supports WAV (`audio/x-wav`) and MIDI (`audio/midi`) over Web Audio; WAV is decoded with `decodeAudioData`; MIDI uses `C4DSynth` (General MIDI-lite synth). Audio requires a user gesture (`C4DSynth.init()` is triggered on tap/key). `VolumeControl`, `MIDIControl`, `ToneControl`/`playTone` exist as lightweight controls (tones are silent-safe).
- **Nokia UI:** `FullCanvas`, `DirectGraphics`/`DirectUtils`, and `Sound`/`SoundListener`.
- **Java network/IO/wireless APIs:** connection classes exist for linking (not full network implementations); `platformRequest` is ignored and logged.
- **Input:** keyboard mapping in `boot.js` mirrors the phone keypad (`-1..-8` game codes, digits, `*`, `#`); the parent catalog forwards keys via focus or `postMessage`; the floating keypad supports multi-touch routing and mouse clicks; `Canvas` pointer events reach pointer-enabled games.
- **Shell:** standalone boot card/cover overlay, embedded `?booted=1` fast path, fullscreen API, screen wake lock request while playing, CSS-only decorative portal.

### Performance notes
See [`PERFORMANCE.md`](PERFORMANCE.md) for design details, measurements and Android validation. In short: native low-res 2D canvas + `image-rendering: pixelated`, no per-frame DPR/resize scaling, a 30 FPS drift-correcting loop with paused ticks when hidden, dirty-only presentation, balanced `save/restore`, weak surface references, and optional `C4DJ.perfEnable(true)`/`perfStats()`/`bufferInfo()` instrumentation.

## Adding APIs and troubleshooting

- **Missing class during TeaVM build:** `gen_stubs.py` generally creates a no-op stub. For real behavior, implement the class in `shim/src/` under the same package; the build picks it up automatically (real shim classes are found before stubs).
- **Black or blank canvas:** check the browser console and the page's error overlay (`bootFail` logs `[boot] ...`), wait for loading screens, click/tap once if the game asks for sound, and inspect the build log for `[patch]` / `[cfg]` output. Run `smoke_test.py` with a larger `--wait` for slow loaders.
- **`RecordStoreNotFoundException` / `InvalidRecordIDException` on first launch:** usually harmless; games often probe for a save file before creating it.
- **Game needs audio:** browsers block audio until a gesture; open the game standalone and tap the boot card or keypad. `C4DSynth` warnings are non-fatal.
- **Unsupported 3D:** M3G / Mascot Capsule games are not supported and are skipped by `batch_port.py`.
- **Rebuild network errors:** `rebuild_existing.py` is offline and only needs the cached ZIP (`~/.cache/retrojav-port/<slug>.download.zip`). Online porting still fetches the MyAbandonware page; set `RETROJAV_REUSE_CACHE=1` to reuse a cached ZIP once metadata has been fetched.
- **Chrome not found:** install Chromium/Chrome or set `CHROME=/path/to/chrome`. Playwright's bundled browser also works if no system browser is found.
- **Old game build vs new changes:** `refresh_shell.py` only updates the shell + `boot.js`; use `rebuild_existing.py` after changing `shim/`, `glue/midisynth.js` or the build pipeline.

## Limitations

- This is a pragmatic MIDP shim, not a complete Java ME implementation. Obfuscated bytecode edge cases, device-specific APIs and 3D APIs may need patches or additional shim classes.
- Vendor stubs intentionally do nothing; a game that depends on a stubbed API for gameplay may boot but behave incorrectly.
- Audio synthesis, timing and key repeat are approximations of phone hardware.
- Single-file HTML ports embed original game resources for browser preservation; game rights remain with their respective owners.

## License and legal

Original toolkit code and documentation are released under the MIT License (`../../LICENSE`). Third-party J2ME games, embedded resources, artwork and trademarks are **not** covered by that license and remain the property of their respective owners; see `../../LEGAL.md` for the free, non-commercial preservation policy, source attributions and removal process.
