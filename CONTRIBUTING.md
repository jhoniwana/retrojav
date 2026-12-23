# Contributing to retrojav

Thanks for helping keep J2ME phone games playable in the browser. Contributions of ports, compatibility fixes, docs, covers and QA are welcome.

## Ground rules

- retrojav is a **free, public, non-commercial preservation project**; see [`LEGAL.md`](LEGAL.md).
- Only use publicly available abandonware sources consistent with that policy. Include the original game page as `source` in the catalog and keep developer/publisher/year credits when known.
- Do not commit downloaded ZIPs, JARs, `libs/` build dependencies or build output (`build/`, `target/`, `teavm-out/` are ignored by `.gitignore`). The single-file game HTML, cover and one catalog entry are what belong in the repo.
- By submitting original code/docs/artwork for the site or toolkit you agree it can be distributed under the repo's MIT license. Third-party game assets remain with their owners (see `LEGAL.md`).
- For rights-holder removals, use the **Rights holder removal request** issue template instead of a normal bug/PR.

## Report a bug

Use the **Broken game report** issue template. Include:

- game name and slug/URL;
- where it happened (Android Chrome, desktop browser, etc.);
- steps/taps/keys to reproduce;
- expected vs actual behavior;
- console errors or screenshots if available.

If a game only fails inside the catalog iframe, also try opening its standalone page directly. This helps separate catalogue/player issues from game-port issues.

## Add or update a game

### Option A: Port with the toolkit

Requirements and full details: [`tools/j2me-web-port/README.md`](tools/j2me-web-port/README.md).

```bash
python3 tools/j2me-web-port/port-myabandonware.py \
  "https://www.myabandonware.com/game/..." \
  --slug my-game --genre Arcade --desc "Short description" \
  --add-to-catalog
```

`port-myabandonware.py` downloads/caches the archive, builds `games/<slug>.html`, generates a `360×480` cover in `covers/<slug>.png`, and can append the entry to `GAMES` in `assets/app.js`. Review the generated `desc`, `genre`, `controls` and credits; edit them manually if needed. M3G/Mascot Capsule 3D games are not supported.

### Option B: Add an already-built port manually

1. Put the self-contained HTML at `games/<slug>.html` and a **PNG cover with a 3:4 aspect ratio** at `covers/<slug>.png` (the standard is `360×480`; `node tools/validate_site.js` enforces 3:4). `tools/j2me-web-port/refresh_covers.py` can regenerate automated covers with no-crop art and auto-fitted names; `make_cover` falls back to a clean pastel monogram card when no usable screenshot/art exists.
2. Add one entry to `GAMES` in `assets/app.js`:

```js
{
  name: "My Game",
  url: SITE + "games/my-game.html",
  desc: "Short description",
  genre: "Arcade",
  res: "240×320",
  aspect: "3 / 4", // "4 / 3" for landscape
  cover: "covers/my-game.png",
  icon: "MG",
  year: "2005",
  developer: "Studio",
  publisher: "Publisher",
  source: "https://www.myabandonware.com/game/...",
  controls: "<b>Mobile:</b> on-screen keypad<br><b>Keyboard:</b> arrows / WASD · Enter"
}
```

3. Run `node tools/validate_site.js` to check required fields and referenced files.

## Rebuild and test

After changing the MIDP shim, `glue/boot.js` or build pipeline, rebuild cached catalog games offline:

```bash
python3 tools/j2me-web-port/rebuild_existing.py --workers 3
```

For shell/theme/font-only changes:

```bash
python3 tools/j2me-web-port/refresh_shell.py games/*.html
```

QA checks before committing:

```bash
node tools/validate_site.js
node --check assets/app.js
node tools/j2me-web-port/tests/test-midisynth.js

python3 tools/j2me-web-port/smoke_test.py games/<slug>.html
python3 tools/j2me-web-port/review_games.py games/<slug>.html
python3 tools/j2me-web-port/perf_probe.py games/<slug>.html --seconds 15
```

- `smoke_test.py` and `review_games.py` are headless Chromium checks; set `CHROME=/path/to/chrome` if needed. They catch boot/render failures, not every gameplay bug — always play the game for a minute and check visuals, sound and input.
- For performance changes, follow the Android validation protocol in [`tools/j2me-web-port/PERFORMANCE.md`](tools/j2me-web-port/PERFORMANCE.md).
- If you changed the site layout or catalog and want fresh README images, run `python3 tools/capture_screenshots.py` (updates `docs/screenshots/` and `assets/og-image.png`). Update `sitemap.xml` when adding/removing game URLs.

## Pull request checklist

- [ ] `node tools/validate_site.js` passes.
- [ ] `smoke_test.py` passes for every added/changed game.
- [ ] Game has a cover, credits/source metadata and accurate controls.
- [ ] Legal notice or third-party assets were not altered incorrectly.
- [ ] No build artifacts, downloaded archives or caches are committed.
- [ ] Responsive layout checked at 320, 360 and 390 px widths (no horizontal overflow, readable catalog cards, visible controls).
- [ ] Screenshots/docs updated if user-facing behavior or appearance changed.
