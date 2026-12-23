# retrojav

A static web catalog for playing retro Java (J2ME) phone games in the browser.

**Live site:** https://jhoniwana.github.io/retrojav/

## What's inside

- `index.html` — the site shell (hero with a random featured game, catalog grouped by category, player).
- `assets/app.js` — the `GAMES` catalog (grouped by category, with credits/source links) and player logic.
- `assets/styles.css` — Pastel Arcade theme (CSS variables in `:root`).
- `games/` — self-contained HTML game ports.
- `covers/` — catalog/boot cover art.
- `tools/j2me-web-port/` — J2ME→single-HTML toolkit (TeaVM + MIDP shim) and `port-myabandonware.py`.

## Add a game

1. Put the game's `.html` file inside `games/`.
2. Add an entry to the `GAMES` array in `assets/app.js`:

```js
{
  name: "My Game",
  url: SITE + "games/my-game.html",
  desc: "Short description",
  genre: "Arcade",
  res: "240×320",
  aspect: "3 / 4",   // "4 / 3" for landscape, "3 / 4" for portrait
  cover: "covers/my-game.png",
  icon: "MG",
  year: "2005",
  developer: "Studio",
  publisher: "Publisher",
  source: "https://www.myabandonware.com/game/...",
  controls: "<b>Mobile:</b> on-screen keypad<br><b>Keyboard:</b> arrows / WASD · Enter"
}
```

`port-myabandonware.py` in `tools/j2me-web-port/` can generate the HTML, cover, and catalog entry automatically.

## Customize the look

At the top of `assets/styles.css` there is a `:root` CSS block with theme variables (`--bg-*`, `--cyan`, `--magenta`, `--paper`, `--radius`, fonts, etc.). Change them to restyle the page. Game pages use the same palette via `tools/j2me-web-port/shell.template.html`.

## Convert a J2ME game

See [`tools/j2me-web-port/README.md`](tools/j2me-web-port/README.md) for the full conversion pipeline (bytecode patching, MIDP shim, TeaVM build, single-HTML assembly).

## Run locally

```bash
python3 -m http.server 8000
```

Then open `http://localhost:8000`.
