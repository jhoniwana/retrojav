# retrojav

A static web arcade for playing ported J2ME (Java ME / MIDP) phone games in the browser.

**Live site:** https://jhoniwana.github.io/retrojav/

No install, no plugins and no backend: each game is a single self-contained HTML file, and the catalog is a static page that loads a game only after the user taps Play.

## What's in the site

- **Data-driven catalog** grouped by genre, with search, a random featured game, covers and credits/source links.
- **Mobile-first player** with lazy iframe loading, fullscreen support, an in-game floating phone keypad (touch and mouse) and keyboard forwarding.
- **49 playable ports** (see `assets/app.js` for the current list). Games keep their original resolution on a low-res Canvas 2D surface scaled with `image-rendering: pixelated`.
- **No decorative WebGL/Three.js**: the portal visuals are pure CSS, and CSS animations pause while a game is open.
- **Local saves and audio**: RMS records use namespaced `localStorage`; MIDI and WAV audio are synthesized/decoded in the browser and unlock after the first user gesture.
- **Porting toolkit** in `tools/j2me-web-port/` that patches J2ME bytecode, compiles the game with TeaVM, supplies a MIDP shim and assembles the single-file HTML.

## Repository layout

```text
index.html                  landing page + player shell
assets/
  app.js                    GAMES catalog + catalog/player logic
  styles.css                Pastel Arcade theme (CSS variables in :root)
  fonts/pixelify-sans.woff2 site/game font
games/<slug>.html           self-contained game ports
covers/<slug>.png           catalog and boot-screen cover art
favicon*                    site icons
LEGAL.md                    legal notice, abandonware sources, removal policy
tools/j2me-web-port/        J2ME -> single-HTML toolkit, QA tools and docs
  README.md                 complete toolkit and build guide
  PERFORMANCE.md            runtime architecture, profiling and Android validation
  envutil.py                shared cache/browser path defaults
  build.sh                  manual build entry point
  assemble.py               packs resources, glue and game.js into the HTML shell
  patcher/                  ASM bytecode patches (PatchGame, FixHands)
  shim/src/                 MIDP / Nokia / Collider web Java shim
  glue/                     boot.js runtime bridge + midisynth.js
  tests/test-midisynth.js   SMF parser self-test
  port-myabandonware.py     single-game port + cover + optional catalog entry
  batch_port.py             parallel scraper/porter
  rebuild_existing.py       offline rebuild of cached ports
  refresh_shell.py          restyle existing HTML without recompiling TeaVM
  smoke_test.py             headless boot/render check
  review_games.py           screenshot/contact-sheet visual audit
  perf_probe.py             per-interval performance probe
```

## Catalog data (`assets/app.js`)

Games are added in two steps: put the ported file in `games/`, put its cover in `covers/`, then add one entry to the `GAMES` array in `assets/app.js`:

```js
{
  name: "My Game",
  url: SITE + "games/my-game.html",
  desc: "Short description",
  genre: "Arcade",          // category grouping in the catalog
  res: "240×320",           // native canvas resolution
  aspect: "3 / 4",          // "3 / 4" portrait or "4 / 3" landscape
  cover: "covers/my-game.png",
  icon: "MG",               // fallback monogram
  year: "2005",             // optional credits
  developer: "Studio",
  publisher: "Publisher",
  source: "https://www.myabandonware.com/game/...",
  controls: "<b>Mobile:</b> on-screen keypad<br><b>Keyboard:</b> arrows / WASD · Enter"
}
```

The catalog, category tabs, search, random hero and player are generated from this array. `year`, `developer`, `publisher` and `source` are optional; `port-myabandonware.py` can generate the entry, cover and HTML automatically.

## Controls and direct game pages

- **Keyboard:** arrows / WASD, Enter or Space for fire, Z/X for soft keys, digits, `*`, `#`, Backspace.
- **Touch / mouse:** the game's floating keypad can be toggled with the on-screen `+` button; on touch devices it appears automatically.
- Every game page also works standalone (`games/<slug>.html`): it shows its own boot card/cover until tapped. The catalog embeds it with `?booted=1` to skip the duplicate boot screen and forward keyboard events.

## Porting a game (quick start)

Full instructions, environment variables, shim coverage and troubleshooting are in [`tools/j2me-web-port/README.md`](tools/j2me-web-port/README.md).

Requirements: JDK 17+, Maven 3.9+, Python 3 with Pillow and Playwright (`pip install playwright pillow`), Node.js for the SMF self-test, and a Chromium/Chrome binary (set `CHROME` if it is not auto-detected).

```bash
# Port one game from MyAbandonware (download, build, cover, optional catalog entry)
python3 tools/j2me-web-port/port-myabandonware.py \
  "https://www.myabandonware.com/game/pac-mania-5nq" \
  --slug pac-mania --add-to-catalog

# Rebuild every cached catalog game with the current shim/boot.js (offline from cache)
python3 tools/j2me-web-port/rebuild_existing.py --workers 3

# QA
python3 tools/j2me-web-port/smoke_test.py games/god-of-war-betrayal.html
python3 tools/j2me-web-port/review_games.py games/uno.html games/collider-4d.html
python3 tools/j2me-web-port/perf_probe.py games/collider-4d.html --seconds 30 --interval 10
node tools/j2me-web-port/tests/test-midisynth.js
```

Downloaded ZIPs and build logs are cached under `~/.cache/retrojav-port` by default; override with `RETROJAV_PORT_CACHE`. `rebuild_existing.py` skips the local-source ports `collider-4d` and `armadillo-gold-rush`; rebuild those from their source archives separately.

## Performance and validation

Runtime design and measurements live in [`tools/j2me-web-port/PERFORMANCE.md`](tools/j2me-web-port/PERFORMANCE.md). Key points:

- games render at native low resolution (240×320 or 320×240) with no DPR scaling; the visible canvas uses `{ alpha: false }`;
- the loop targets ~30 FPS with a drift-correcting accumulator, pauses ticks when the page is hidden and presents only when the surface changed;
- surfaces use `WeakRef` + Java `JSObject` handles so dead images can be collected; `C4DJ.perfEnable(true)` / `C4DJ.perfStats()` expose frame and primitive timing;
- desktop probes (`perf_probe.py`) are useful for development, but final long-run validation must be done on Android; the protocol and console snippet are in `PERFORMANCE.md`.

## Run locally

```bash
python3 -m http.server 8000
# open http://localhost:8000
```

No build step is needed for the static site. Edit `assets/app.js` / `assets/styles.css` and reload; game pages are standalone HTML files.

## Publishing

The live site is served by GitHub Pages from the `main` branch root (`.nojekyll` is included). Commit changes to `assets/`, `covers/` and `games/` and push `main`; GitHub Pages may cache old files for a few minutes. The catalog uses relative paths (`SITE = ""`), so it works both locally and under the `jhoniwana.github.io/retrojav/` subpath.

## Free, non-commercial and legal notice

retrojav is a **free, public, non-commercial preservation project**:

- No ads, subscriptions, paywalls, affiliate links or paid access; no revenue is generated from the site or the games.
- Everything hosted here is publicly visible and freely accessible, without accounts or private distribution.
- Game binaries/resources come from **publicly available abandonware pages on MyAbandonware**, and each catalog entry links to its source page (the player also shows the source).
- “Abandonware” does not mean public domain or a transfer of copyright: all original games, characters, artwork, music and trademarks remain the property of their respective owners. retrojav claims no ownership and is not affiliated with or endorsed by MyAbandonware or any rights holder.
- Ports are rebuilt for browser compatibility, accessibility and historical preservation and are provided as-is without warranty.
- Rights holders can request removal via the GitHub issue tracker; valid requests are honored promptly.

See [`LEGAL.md`](LEGAL.md) for the full legal notice, privacy/local-storage notes and takedown policy.
