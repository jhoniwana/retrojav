# retrojav

A chill Y2K-style web page for playing retro Java (J2ME) games in the browser.

**Live site:** https://jhoniwana.github.io/retrojav/

## What's inside

- `index.html` — the main site (game catalog + player). Styled with easy-to-edit CSS variables.
- `games/` — self-contained HTML game ports.
  - `collider-4d.html` — Collider 4D (3D shooter, 320x240).
  - `armadillo-gold-rush.html` — Armadillo Gold Rush (puzzle platformer, 240x320).
- `tools/j2me-web-port/` — toolkit/docs used to convert J2ME jars into single-file HTML games (TeaVM + MIDP shim).

## Add a game

1. Put the game's `.html` file inside `games/`.
2. Add an entry to the `GAMES` array in `index.html`:

```js
const GAMES = [
  {
    name: "My Game",
    url: "games/my-game.html",
    desc: "Short description",
    icon: "MG",
    aspect: "3 / 4",   // "4 / 3" for landscape, "3 / 4" for portrait
    meta: "240x320 · genre"
  }
];
```

## Customize the look

At the top of `index.html` there is a `:root` CSS block with theme variables (`--bg-*`, `--accent*`, `--paper`, `--radius`, fonts, etc.). Change them to restyle the whole page.

## Convert a J2ME game

See [`tools/j2me-web-port/README.md`](tools/j2me-web-port/README.md) for the full conversion pipeline (bytecode patching, MIDP shim, TeaVM build, single-HTML assembly).

## Run locally

```bash
python3 -m http.server 8000
```

Then open `http://localhost:8000`.
