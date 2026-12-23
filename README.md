<p align="center">
  <img src="assets/og-image.png" alt="retrojav — Play Java classics. No install. No plugins." width="100%">
</p>

<h1 align="center">retrojav</h1>

<p align="center">
  <strong>Play classic J2ME phone games in your browser — no install, no plugins.</strong><br>
  A free, public, non-commercial preservation arcade built as one static site.
</p>

<p align="center">
  <a href="https://jhoniwana.github.io/retrojav/"><img alt="Live site" src="https://img.shields.io/badge/live-jhoniwana.github.io%2Fretrojav-22d3ff?style=flat-square"></a>
  <img alt="49 games" src="https://img.shields.io/badge/catalog-49%20games-9dff57?style=flat-square">
  <img alt="Free and non-commercial" src="https://img.shields.io/badge/free%20%26%20non--commercial-preservation-ff4fd8?style=flat-square">
  <a href="LICENSE"><img alt="Code license MIT" src="https://img.shields.io/badge/code%20license-MIT-ffd23d?style=flat-square"></a>
  <a href="LEGAL.md"><img alt="Legal notice" src="https://img.shields.io/badge/legal-abandonware%20%2B%20takedown-4a6a9c?style=flat-square"></a>
</p>

<p align="center">
  <a href="#screenshots">Screenshots</a> ·
  <a href="#whats-inside">Features</a> ·
  <a href="https://jhoniwana.github.io/retrojav/">Play now</a> ·
  <a href="https://jhoniwana.github.io/retrojav/star.html">★ Star on GitHub</a> ·
  <a href="tools/j2me-web-port/README.md">Porting toolkit</a> ·
  <a href="LEGAL.md">Legal</a>
</p>

## Screenshots

![retrojav home page](docs/screenshots/hero.png)

| Catalog | Player |
| --- | --- |
| ![Catalog](docs/screenshots/catalog.png) | ![Player boot screen](docs/screenshots/player.png) |

<p align="center">
  <img src="docs/screenshots/mobile.png" alt="retrojav on mobile" width="300">
</p>

## What's inside

- **49 playable J2ME ports** in a data-driven catalog grouped by genre, with search, a random featured game, cover art, credits and source links.
- **Mobile-first player**: game iframe loads only after the user taps Play, with a floating phone keypad (touch and mouse), keyboard forwarding, fullscreen support and a standalone boot screen.
- **Low-res native Canvas 2D rendering** scaled with `image-rendering: pixelated`; no decorative WebGL/Three.js, a ~30 FPS loop, lazy iframe loading and CSS-only portal visuals.
- **Local saves and audio**: RMS records use namespaced `localStorage`; MIDI and WAV audio are synthesized/decoded in-browser after the first gesture.
- **Reusable porting toolkit**: patches J2ME bytecode, compiles with TeaVM + a custom MIDP/Nokia shim, and bundles each game into one self-contained HTML file.
- **Built-in QA**: headless smoke tests, visual review contact sheets, per-interval performance probe, catalog validation and CI.

## Run locally

```bash
python3 -m http.server 8000
# open http://localhost:8000
```

No build step is needed for the static site: edit `assets/app.js` / `assets/styles.css` and reload. Each `games/<slug>.html` also works directly on its own.

## How it works

```mermaid
flowchart LR
  Z[J2ME archive / JAR] --> P[ASM bytecode patches]
  P --> C[ECJ compile:<br>game + MIDP shim + vendor stubs]
  C --> T[TeaVM 0.17.1]
  T --> J[game.js]
  Z --> R[PNG/JPEG resources + site font]
  R --> A[assemble.py]
  J --> A
  B[glue/boot.js<br>glue/midisynth.js<br>shell.template.html] --> A
  A --> G[games/slug.html<br>single self-contained HTML]
  G --> W[index.html<br>catalog + lazy iframe player]
```

Each game HTML embeds its resources (base64), the JS runtime bridge, the audio synthesizer, the TeaVM-compiled game and the Pastel Arcade shell. `tools/j2me-web-port/` is documented in detail in [`tools/j2me-web-port/README.md`](tools/j2me-web-port/README.md), including shim coverage, patching steps, troubleshooting and local-source ports.

## Add a game

Games are data-driven: put the HTML in `games/`, its cover in `covers/`, then add one entry to `GAMES` in `assets/app.js`:

```js
{
  name: "My Game",
  url: SITE + "games/my-game.html",
  desc: "Short description",
  genre: "Arcade",          // category grouping
  res: "240×320",           // native canvas resolution
  aspect: "3 / 4",          // "3 / 4" or "4 / 3"
  cover: "covers/my-game.png",
  icon: "MG",               // fallback monogram
  year: "2005",             // optional credits
  developer: "Studio",
  publisher: "Publisher",
  source: "https://www.myabandonware.com/game/...",
  controls: "<b>Mobile:</b> on-screen keypad<br><b>Keyboard:</b> arrows / WASD · Enter"
}
```

The catalog, category tabs, search, hero, player and credits are generated from this array. Validate changes with `node tools/validate_site.js`. See [`CONTRIBUTING.md`](CONTRIBUTING.md) for the full contribution workflow and issue templates.

## Porting a game (quick start)

Full guide: [`tools/j2me-web-port/README.md`](tools/j2me-web-port/README.md).

Requirements: JDK 17+, Maven 3.9+, Python 3 with Pillow and Playwright (`pip install pillow playwright`), Node.js for the SMF self-test, and Chromium/Chrome (auto-detected or set `CHROME`).

```bash
# Port one game from MyAbandonware (download/cache, build, cover, optional catalog entry)
python3 tools/j2me-web-port/port-myabandonware.py \
  "https://www.myabandonware.com/game/pac-mania-5nq" \
  --slug pac-mania --genre Arcade --desc "Maze-chomping arcade classic" \
  --add-to-catalog

# Rebuild every cached catalog game with the current shim/boot.js (offline from cache)
python3 tools/j2me-web-port/rebuild_existing.py --workers 3

# Refresh shell/theme/boot.js without recompiling TeaVM
python3 tools/j2me-web-port/refresh_shell.py games/*.html

# Regenerate 360x480 catalog covers (no-crop art + auto-fitted name band)
python3 tools/j2me-web-port/refresh_covers.py --workers 2

# QA tools
python3 tools/j2me-web-port/smoke_test.py games/god-of-war-betrayal.html
python3 tools/j2me-web-port/review_games.py games/uno.html games/collider-4d.html
python3 tools/j2me-web-port/perf_probe.py games/collider-4d.html --seconds 30 --interval 10
node tools/j2me-web-port/tests/test-midisynth.js
node tools/validate_site.js
python3 tools/capture_screenshots.py   # refresh docs screenshots + assets/og-image.png
```

Downloaded ZIPs and build logs are cached under `~/.cache/retrojav-port` by default (`RETROJAV_PORT_CACHE` overrides it). `rebuild_existing.py` skips the local-source ports `collider-4d` and `armadillo-gold-rush`; rebuild them with the same `build.sh` flow from their source archives. M3G / Mascot Capsule 3D games are not supported.

## Controls

- **Keyboard:** arrows / WASD, Enter or Space for fire, Z/X for soft keys, digits, `*`, `#`, Backspace.
- **Touch / mouse:** each game supplies its own floating phone keypad; on touch devices it appears automatically, on desktop click the `+` button to show it. Fullscreen fills the screen.
- **Direct pages:** `games/<slug>.html` works standalone with its own boot card/cover; the catalog opens it with `?booted=1` to skip the duplicate boot screen and forward keyboard events.

## Performance and validation

Design and validation details live in [`tools/j2me-web-port/PERFORMANCE.md`](tools/j2me-web-port/PERFORMANCE.md). Key points:

- native low-res canvases (`240×320` / `320×240`) with no DPR scaling; `{ alpha: false }` visible canvas;
- drift-correcting ~30 FPS loop, paused ticks when hidden, dirty-only presentation;
- `WeakRef` surfaces with Java `JSObject` handles; bounded `drawRGB` buffers; allocation-free `drawRegion`; correct MIDP clip semantics;
- `C4DJ.perfEnable(true)` / `C4DJ.perfStats()` / `C4DJ.bufferInfo()` instrumentation and `perf_probe.py` with per-interval metrics;
- desktop numbers are development references; the acceptance test is a 15-minute Android run with manual gameplay and screenshots per minute (protocol and console snippet are in `PERFORMANCE.md`; still pending on a physical phone).

## Support the project

retrojav asks for **no money**: no ads, no donations, no subscriptions. If you enjoy the games, the only way to support the project is a **GitHub star** — it helps other people discover the catalog and keeps the preservation work visible.

Open the star page at **[jhoniwana.github.io/retrojav/star.html](https://jhoniwana.github.io/retrojav/star.html)** or click **Star** on [github.com/jhoniwana/retrojav](https://github.com/jhoniwana/retrojav).

<p align="center">
  <a href="https://jhoniwana.github.io/retrojav/star.html"><img src="docs/screenshots/star.png" alt="Star retrojav on GitHub page" width="72%"></a>
</p>

## Repository layout

```text
index.html                  site shell, catalog, player, legal panel
star.html                   friendly "Star on GitHub" page (no payments/ads)
404.html                    pastel GitHub Pages 404
site.webmanifest            PWA metadata/icons
robots.txt / sitemap.xml    crawler metadata (50 URLs)
LEGAL.md                    free/non-commercial policy, abandonware sources, takedown
LICENSE                     MIT license for original code/docs (not third-party game assets)
CONTRIBUTING.md             contribution, QA and PR workflow
assets/
  app.js                    GAMES catalog + catalog/player logic
  styles.css                Pastel Arcade theme
  fonts/pixelify-sans.woff2 site/game pixel font
  og-image.png              social preview (1200×630)
  icon-192.png / icon-512.png
games/<slug>.html           self-contained game ports
covers/<slug>.png           catalog/boot cover art
docs/screenshots/           README screenshots (updated by tools/capture_screenshots.py)
tools/
  capture_screenshots.py    reproducible site screenshots + OG image
  validate_site.js          catalog/file validation (also run in CI)
  j2me-web-port/            J2ME→HTML toolkit, shim, glue, tests and QA tools
.github/workflows/ci.yml    syntax + MIDI + catalog validation on push/PR
.github/ISSUE_TEMPLATE/     broken-game and rights-holder removal forms
```

## Publishing and CI

- GitHub Pages serves the `main` branch root (`.nojekyll` included). Commit changes to `assets/`, `covers/`, `games/`, docs or tools and push `main`; GitHub Pages can cache old files for a few minutes.
- The catalog uses relative paths (`SITE = ""`), so it works locally and under `https://jhoniwana.github.io/retrojav/`.
- Open Graph/Twitter tags, `site.webmanifest`, `robots.txt` and `sitemap.xml` are included for sharing and discovery. Refresh screenshots/OG image with `tools/capture_screenshots.py` and update `sitemap.xml` when game URLs change.
- `.github/workflows/ci.yml` checks JS syntax, the MIDI parser self-test, Python compilation and `tools/validate_site.js` on pushes and pull requests.

## Free, non-commercial and license

retrojav is a **free, public, non-commercial preservation project**:

- No ads, subscriptions, paywalls, affiliate links or paid access; no revenue is generated from the site or games. Everything is publicly visible and freely accessible.
- Game binaries/resources come from **publicly available abandonware pages on MyAbandonware**, with a source link in every catalog entry and player.
- “Abandonware” is **not** public domain or a transfer of copyright: all original games, characters, artwork, music and trademarks remain the property of their respective owners. retrojav claims no ownership and is not affiliated with or endorsed by MyAbandonware or any rights holder.
- Ports are rebuilt for browser compatibility, accessibility and historical preservation and are provided “as is” without warranty.
- **Original code, tooling, documentation and site design are MIT-licensed** ([`LICENSE`](LICENSE)). **Third-party game assets are excluded from that license** and remain with their owners.
- Rights holders can request removal via the GitHub issue tracker; valid requests are honored promptly.

Read [`LEGAL.md`](LEGAL.md) for the full legal notice, privacy/local-storage notes, license scope and takedown policy.
