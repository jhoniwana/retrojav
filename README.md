# retrojav

A tiny chill Y2K-style web page for playing retro Java-phone-style games in the browser.

**Live site:** https://jhoniwana.github.io/retrojav/

## What's inside

- `index.html` — the main site (game catalog + player).
- `juegos/collider-4d.html` — **Collider 4D** (self-contained HTML5 port, 320x240).

## Add another game

1. Put the game's `.html` file inside `juegos/`.
2. Add an entry to the `JUEGOS` array in `index.html`:

```js
const JUEGOS = [
  { nombre: "Collider 4D", url: "juegos/collider-4d.html", desc: "3D shooter, J2ME style (320x240)", icono: "4D" },
  { nombre: "My Game", url: "juegos/my-game.html", desc: "Short description", icono: "JG" },
];
```

## Run locally

```bash
python3 -m http.server 8000
```

Then open `http://localhost:8000`.
