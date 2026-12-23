<p align="center">
  <img src="assets/og-image.png" alt="retrojav — Play Java classics. No install. No plugins." width="100%">
</p>

<h1 align="center">retrojav</h1>

<p align="center">
  Classic J2ME phone games, playable in the browser.<br>
  Free, public, no installs and no ads.
</p>

<p align="center">
  <a href="https://jhoniwana.github.io/retrojav/"><img alt="Play retrojav" src="https://img.shields.io/badge/play-jhoniwana.github.io%2Fretrojav-22d3ff?style=flat-square"></a>
  <a href="LEGAL.md"><img alt="Free and non-commercial" src="https://img.shields.io/badge/free%20%26%20non-commercial-ff4fd8?style=flat-square"></a>
  <a href="LICENSE"><img alt="Code license MIT" src="https://img.shields.io/badge/code-MIT-ffd23d?style=flat-square"></a>
</p>

<p align="center">
  <a href="https://jhoniwana.github.io/retrojav/">Play now</a> ·
  <a href="DEVLOG.md">Devlog</a> ·
  <a href="tools/j2me-web-port/README.md">Porting toolkit</a> ·
  <a href="https://jhoniwana.github.io/retrojav/star.html">Leave a star</a>
</p>

## Why this exists

These were the first video games I ever played, and I still have a soft spot for them. I built retrojav so I could open a browser and play them again without installing an emulator — and so other people who remember them can too. It's a static page, no accounts, no ads, no money. Just the ports and the tools that built them.

— Jhon

## Screenshots

![retrojav home page](docs/screenshots/hero.png)

| Catalog | Player |
| --- | --- |
| ![Catalog](docs/screenshots/catalog.png) | ![Player boot screen](docs/screenshots/player.png) |

<p align="center">
  <img src="docs/screenshots/mobile.png" alt="retrojav on mobile" width="280">
</p>

## What's here

- **49 playable J2ME ports** in a catalog grouped by genre, with search, a random featured game, covers and source credits.
- **A small browser player** that loads a game only after you tap Play, with an on-screen phone keypad, keyboard controls, save data and fullscreen.
- **A porting toolkit** in [`tools/j2me-web-port/`](tools/j2me-web-port/README.md): it patches J2ME bytecode, compiles the game with TeaVM plus a custom MIDP/Nokia shim, and packs everything into one HTML file per game.
- **QA scripts** for headless smoke tests, screenshot reviews, cover regeneration and a per-interval performance probe.

## Run it locally

```bash
python3 -m http.server 8000
# http://localhost:8000
```

The site is plain static files. Edit `assets/app.js` or `assets/styles.css` and reload. Every `games/<slug>.html` also works on its own.

## Add or port a game

Games are data-driven: drop the HTML in `games/`, a 3:4 PNG cover in `covers/`, then add one entry to `GAMES` in `assets/app.js`. The player, categories, search, covers and credits are built from that list.

To port a game from MyAbandonware with the toolkit (requirements and details in [the toolkit README](tools/j2me-web-port/README.md)):

```bash
python3 tools/j2me-web-port/port-myabandonware.py \
  "https://www.myabandonware.com/game/pac-mania-5nq" \
  --slug pac-mania --genre Arcade --add-to-catalog

# rebuild cached games offline with the current runtime
python3 tools/j2me-web-port/rebuild_existing.py --workers 3

# regenerate covers / screenshots / check the catalog
python3 tools/j2me-web-port/refresh_covers.py --workers 2
python3 tools/capture_screenshots.py
node tools/validate_site.js
```

See [`CONTRIBUTING.md`](CONTRIBUTING.md) for the QA checklist and issue templates, and [`DEVLOG.md`](DEVLOG.md) for notes on things that broke along the way.

## If you like it

No payments, ads or donations — if you want to help, a star on GitHub makes the project easier for other people to find. That's it.

[★ Star retrojav on GitHub](https://jhoniwana.github.io/retrojav/star.html) · [github.com/jhoniwana/retrojav](https://github.com/jhoniwana/retrojav)

## Credits and legal

Game binaries and resources come from publicly available abandonware pages on MyAbandonware, linked in each catalog entry. All original games, characters, artwork and trademarks stay with their respective owners; “abandonware” doesn't mean public domain, and retrojav isn't affiliated with or endorsed by any of them. If you're a rights holder and want something removed, open an issue.

Original site/toolkit code and docs are MIT-licensed ([`LICENSE`](LICENSE)); third-party game assets are not covered by that license. Full policy, privacy notes and takedown process: [`LEGAL.md`](LEGAL.md).
