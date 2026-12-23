/* ============================================================
   retrojav — catalog + player logic (data-driven)
   ------------------------------------------------------------
   HOW TO ADD A REAL GAME (the only two steps):
     1. drop the ported HTML into games/ and the cover into covers/
     2. add one entry to GAMES below (name, url, cover, desc,
        genre, res, aspect, controls) — the grid, the player and
        the start screen update themselves.
   ============================================================ */
"use strict";

const SITE = ""; // empty = relative paths (works on GitHub Pages and locally)

const GAMES = [
  /* ---- real games ---- */
  {
    name: "Collider 4D",
    url: SITE + "games/collider-4d.html",
    desc: "3D corridor shooter, J2ME style",
    genre: "Action",
    res: "320×240",
    aspect: "4 / 3",
    cover: "covers/collider-4d-cover.png",
    icon: "4D",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter to fire"
  },
  {
    name: "Armadillo Gold Rush",
    url: SITE + "games/armadillo-gold-rush.html",
    desc: "Puzzle platformer, J2ME",
    genre: "Puzzle",
    res: "240×320",
    aspect: "3 / 4",
    cover: "covers/armadillo-gold-rush-cover.png",
    icon: "AG",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter to jump"
  },
  {
    name: "Pac-Mania", url: SITE + "games/pac-mania.html",
    desc: "Maze-chomping arcade classic", genre: "Arcade",
    res: "240×320", aspect: "3 / 4",
    cover: "covers/pac-mania.png", icon: "PM",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Lemmings", url: SITE + "games/lemmings.html",
    desc: "Classic J2ME mobile game", genre: "Action",
    res: "240×320", aspect: "3 / 4",
    cover: "covers/lemmings.png", icon: "LE",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Feeding Frenzy", url: SITE + "games/feeding-frenzy.html",
    desc: "Classic J2ME mobile game", genre: "Action",
    res: "240×320", aspect: "3 / 4",
    cover: "covers/feeding-frenzy.png", icon: "FF",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Metal Gear", url: SITE + "games/metal-gear.html",
    desc: "1987 by Konami Industry Co", genre: "Action",
    res: "240×320", aspect: "3 / 4",
    cover: "covers/metal-gear.png", icon: "MG",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Wonder Zoo", url: SITE + "games/wonder-zoo.html",
    desc: "Classic J2ME mobile game", genre: "Simulation",
    res: "240×320", aspect: "3 / 4",
    cover: "covers/wonder-zoo.png", icon: "WZ",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Gauntlet", url: SITE + "games/gauntlet.html",
    desc: "1988 by Mindscape", genre: "Action",
    res: "240×320", aspect: "3 / 4",
    cover: "covers/gauntlet.png", icon: "GA",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Ghouls 'N Ghosts", url: SITE + "games/ghouls-n-ghosts.html",
    desc: "Classic J2ME mobile game", genre: "Action",
    res: "240×320", aspect: "3 / 4",
    cover: "covers/ghouls-n-ghosts.png", icon: "GN",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "PaperBoy", url: SITE + "games/paperboy.html",
    desc: "Classic J2ME mobile game", genre: "Action",
    res: "240×320", aspect: "3 / 4",
    cover: "covers/paperboy.png", icon: "PA",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "R-Type", url: SITE + "games/r-type.html",
    desc: "Classic J2ME mobile game", genre: "Action",
    res: "240×320", aspect: "3 / 4",
    cover: "covers/r-type.png", icon: "RT",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Immortals", url: SITE + "games/immortals.html",
    desc: "Classic J2ME mobile game", genre: "Action",
    res: "240×320", aspect: "3 / 4",
    cover: "covers/immortals.png", icon: "IM",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Lemonade Tycoon", url: SITE + "games/lemonade-tycoon.html",
    desc: "Classic J2ME mobile game", genre: "Simulation",
    res: "240×320", aspect: "3 / 4",
    cover: "covers/lemonade-tycoon.png", icon: "LT",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Predators", url: SITE + "games/predators.html",
    desc: "Classic J2ME mobile game", genre: "Action",
    res: "240×320", aspect: "3 / 4",
    cover: "covers/predators.png", icon: "PR",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Assassin's Creed: Brotherhood", url: SITE + "games/assassin-s-creed-brotherhood.html",
    desc: "Classic J2ME mobile game", genre: "Action",
    res: "240×320", aspect: "3 / 4",
    cover: "covers/assassin-s-creed-brotherhood.png", icon: "AS",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Darkest Fear", url: SITE + "games/darkest-fear.html",
    desc: "Classic J2ME mobile game", genre: "Adventure",
    res: "240×320", aspect: "3 / 4",
    cover: "covers/darkest-fear.png", icon: "DF",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Lode Runner", url: SITE + "games/lode-runner.html",
    desc: "Classic J2ME mobile game", genre: "Action",
    res: "240×320", aspect: "3 / 4",
    cover: "covers/lode-runner.png", icon: "LR",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Midnight Pool", url: SITE + "games/midnight-pool.html",
    desc: "Classic J2ME mobile game", genre: "Sports",
    res: "240×320", aspect: "3 / 4",
    cover: "covers/midnight-pool.png", icon: "MP",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Speed Buggy", url: SITE + "games/speed-buggy.html",
    desc: "Classic J2ME mobile game", genre: "Racing",
    res: "240×320", aspect: "3 / 4",
    cover: "covers/speed-buggy.png", icon: "SB",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Bubble Bobble", url: SITE + "games/bubble-bobble.html",
    desc: "Classic J2ME mobile game", genre: "Action",
    res: "240×320", aspect: "3 / 4",
    cover: "covers/bubble-bobble.png", icon: "BB",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Final Fantasy", url: SITE + "games/final-fantasy.html",
    desc: "Classic J2ME mobile game", genre: "Action",
    res: "240×320", aspect: "3 / 4",
    cover: "covers/final-fantasy.png", icon: "FF",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Little Big City", url: SITE + "games/little-big-city.html",
    desc: "Classic J2ME mobile game", genre: "Simulation",
    res: "240×320", aspect: "3 / 4",
    cover: "covers/little-big-city.png", icon: "LB",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Nowhere", url: SITE + "games/nowhere.html",
    desc: "Classic J2ME mobile game", genre: "Action",
    res: "240×320", aspect: "3 / 4",
    cover: "covers/nowhere.png", icon: "NO",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Prince of Persia: The Forgotten Sands", url: SITE + "games/prince-of-persia-the-forgotten-sands.html",
    desc: "2010 by Gameloft S", genre: "Action",
    res: "240×320", aspect: "3 / 4",
    cover: "covers/prince-of-persia-the-forgotten-sands.png", icon: "PO",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Zombie Infection 2", url: SITE + "games/zombie-infection-2.html",
    desc: "Classic J2ME mobile game", genre: "Action",
    res: "240×320", aspect: "3 / 4",
    cover: "covers/zombie-infection-2.png", icon: "ZI",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  }
];

/* ---------- helpers ---------- */
const $ = (id) => document.getElementById(id);

const esc = (s) => String(s)
  .replace(/&/g, "&amp;").replace(/</g, "&lt;")
  .replace(/>/g, "&gt;").replace(/"/g, "&quot;");

/* generated cover for entries without artwork (the cover template) */
function coverHTML(game, extraCls) {
  if (game.cover) {
    return `<img class="${extraCls}" src="${esc(game.cover)}" alt="${esc(game.name)} cover" loading="lazy" decoding="async">`;
  }
  const hue = game.hue ?? 210;
  const grad = `linear-gradient(160deg, hsl(${hue} 92% 64%), hsl(${(hue + 42) % 360} 85% 50%))`;
  return `<div class="cover-gen ${extraCls}" style="background:${grad}">
    <span class="cg-brand">retrojav</span>
    <span class="cg-icon">${esc(game.icon || "J2")}</span>
  </div>`;
}

/* ---------- catalog ---------- */
function renderCatalog() {
  const q = $("search").value.trim().toLowerCase();
  const items = GAMES
    .map((game, index) => ({ game, index }))
    .filter(({ game }) =>
      (game.name + " " + game.genre + " " + game.desc).toLowerCase().includes(q));

  $("game-list").innerHTML = items.map(({ game, index }) => `
    <a class="game-card" href="#game-${index + 1}">
      ${coverHTML(game, "game-cover")}
      <span class="play-chip">
        <svg viewBox="0 0 12 13" aria-hidden="true" fill="currentColor"><path d="M1.5 1.2c0-.8.9-1.3 1.6-.9l8.3 5.3c.7.4.7 1.4 0 1.8L3.1 12.7c-.7.4-1.6-.1-1.6-.9z"/></svg>
        PLAY
      </span>
      <div class="game-meta">
        <b class="gm-name">${esc(game.name)}</b>
        <span class="gm-desc">${esc(game.desc)}</span>
        <div class="gm-tags">
          <span class="pill pill-cyan">${esc(game.genre)}</span>
          <span class="pill gm-res">${esc(game.res || "J2ME")}</span>
        </div>
      </div>
    </a>`).join("");

  $("empty").classList.toggle("show", items.length === 0);
  $("game-count").textContent = GAMES.length + (GAMES.length === 1 ? " game" : " games");
  $("stat-games").textContent = String(GAMES.length);
}

/* ---------- player ---------- */
let currentGame = null;

function launchUrl(game, skipBoot) {
  if (!game.url) return "#";
  const params = [];
  if (skipBoot) params.push("booted=1");
  if (game.cover && !game.cover.startsWith("http")) {
    // game pages live in /games/, covers in /covers/
    params.push("cover=" + encodeURIComponent("../" + game.cover.replace(/^\//, "")));
  }
  if (!params.length) return game.url;
  return game.url + (game.url.includes("?") ? "&" : "?") + params.join("&");
}

function standaloneUrl(game) { return launchUrl(game, false); }

function showPlayer(game) {
  currentGame = game;
  $("player-view").hidden = false;
  $("player-title").textContent = game.name;
  $("player-meta").textContent = (game.res ? game.res + " · " : "") + game.genre;

  // reset screen state → boot screen first
  $("screen").style.aspectRatio = game.aspect || "4 / 3";
  const frame = $("game-frame");
  frame.hidden = true;
  frame.src = "about:blank";

  const boot = $("boot");
  boot.hidden = false;
  boot.classList.remove("gone");
  boot.setAttribute("aria-label", "Tap to play — start " + game.name);
  // boot cover: real cover image or generated template
  const hue = game.hue ?? 210;
  boot.querySelector(".boot-cover-slot")?.remove();
  boot.querySelector(".boot-cover")?.remove();
  const coverEl = document.createElement(game.cover ? "img" : "div");
  coverEl.className = "boot-cover" + (game.cover ? "" : " cover-gen");
  if (game.cover) {
    coverEl.src = game.cover;
    coverEl.alt = game.name + " cover";
  } else {
    coverEl.style.background = `linear-gradient(160deg, hsl(${hue} 92% 64%), hsl(${(hue + 42) % 360} 85% 50%))`;
    coverEl.innerHTML = `<span class="cg-icon">${esc(game.icon || "J2")}</span>`;
    coverEl.setAttribute("aria-hidden", "true");
  }
  boot.insertBefore(coverEl, boot.querySelector(".boot-info"));
  $("boot-title").textContent = game.name;
  $("boot-meta").textContent = "J2ME · " + (game.res || "");
  $("boot-controls").innerHTML = game.controls ||
    "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows + Enter";

  // actions
  $("btn-open").href = game.url ? standaloneUrl(game) : "#";
  $("btn-open").style.display = game.url ? "" : "none";
  $("player-note").textContent = "Use the on-screen keypad inside the game. Fullscreen gives the best feel on mobile.";

  window.scrollTo({ top: $("player-view").offsetTop - 10, behavior: "smooth" });
}

function hidePlayer() {
  $("player-view").hidden = true;
  $("game-frame").src = "about:blank";
  $("game-frame").hidden = true;
  $("boot").hidden = true;
  $("boot").classList.remove("gone");
  currentGame = null;
}

/* boot → play (iframe loads only after the tap: perf + audio gesture) */
function startGame() {
  if (!currentGame) return;
  const boot = $("boot");
  boot.classList.add("gone");
  setTimeout(() => {
    if (!currentGame) return;               // user navigated away mid-boot
    boot.hidden = true;
    const frame = $("game-frame");
    frame.hidden = false;
    frame.src = launchUrl(currentGame, true);
  }, 300);
}

/* ---------- routing ---------- */
function route() {
  const match = location.hash.match(/^#game-(\d+)$/);
  const game = match && GAMES[Number(match[1]) - 1];
  if (game) {
    showPlayer(game);
  } else {
    hidePlayer();
    if (location.hash) {
      const target = document.getElementById(location.hash.slice(1));
      if (target) target.scrollIntoView({ behavior: "smooth" });
    }
  }
}

/* ---------- wiring ---------- */
$("search").addEventListener("input", renderCatalog);
$("clear-search").addEventListener("click", () => {
  $("search").value = "";
  renderCatalog();
  $("search").focus();
});

$("boot").addEventListener("click", startGame);
$("boot").addEventListener("keydown", (e) => {
  if (e.key === "Enter" || e.key === " ") {
    e.preventDefault();
    startGame();
  }
});

$("btn-fullscreen").addEventListener("click", () => {
  // Prefer fullscreening the game's canvas (lowest overhead). Fall back to iframe/screen.
  try {
    const frame = $("game-frame");
    const inner = frame.contentDocument;
    const canvas = inner && inner.getElementById("screen");
    const target = (canvas && canvas.requestFullscreen && canvas) ||
                   (frame.requestFullscreen && frame) ||
                   $("screen");
    if (target && target.requestFullscreen) target.requestFullscreen().catch(() => {
      if (frame.requestFullscreen) frame.requestFullscreen();
    });
  } catch (e) {
    const frame = $("game-frame");
    if (frame.requestFullscreen) frame.requestFullscreen();
  }
});

window.addEventListener("hashchange", route);

/* hero featured game (first entry) */
(function initHero() {
  if (!GAMES.length) return;
  const featured = GAMES[0];
  const heroPlay = $("hero-play");
  heroPlay.href = "#game-1";
  heroPlay.textContent = "Play " + featured.name;
  const mini = $("mini-cover");
  if (mini) {
    if (featured.cover) { mini.src = featured.cover; }
    else { mini.style.display = "none"; }
  }
})();

renderCatalog();
route();
