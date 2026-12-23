/* ============================================================
   retrojav — catalog + player logic (data-driven)
   ------------------------------------------------------------
   HOW TO ADD A REAL GAME (the only two steps):
     1. drop the ported HTML into games/ and the cover into covers/
     2. add one entry to GAMES below (name, url, cover, desc,
        genre, res, aspect, controls, plus optional credits:
        year, developer, publisher, source) — the category grid,
        the player and the start screen update themselves.
   ============================================================ */
"use strict";

const SITE = ""; // empty = relative paths (works on GitHub Pages and locally)

const GAMES = [
  /* ---- games (name, url, desc, genre, res, aspect, cover, icon, credits/source, controls) ---- */
  {
    name: "Collider 4D",
    url: SITE + "games/collider-4d.html",
    desc: "3D corridor shooter, J2ME style",
    genre: "Shooter",
    res: "320×240",
    aspect: "4 / 3",
    cover: "covers/collider-4d-cover.png",
    icon: "4D",
    developer: "HeroCraft",
    publisher: "HeroCraft",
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
    year: "2009",
    developer: "AppAbove Games LLC",
    publisher: "AppAbove Games LLC",
    source: "https://www.myabandonware.com/game/armadillo-gold-rush-w1q",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter to jump"
  },
  {
    name: "Pac-Mania",
    url: SITE + "games/pac-mania.html",
    desc: "Maze-chomping arcade classic",
    genre: "Arcade",
    res: "240×320",
    aspect: "3 / 4",
    cover: "covers/pac-mania.png",
    icon: "PM",
    year: "1991",
    developer: "Namco Limited",
    publisher: "Tengen Inc.",
    source: "https://www.myabandonware.com/game/pac-mania-5nq",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Lemmings",
    url: SITE + "games/lemmings.html",
    desc: "Puzzle game by Psygnosis Limited",
    genre: "Puzzle",
    res: "240×320",
    aspect: "3 / 4",
    cover: "covers/lemmings.png",
    icon: "LE",
    year: "1991",
    developer: "DMA Design Limited",
    publisher: "Psygnosis Limited",
    source: "https://www.myabandonware.com/game/lemmings-16x",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Feeding Frenzy",
    url: SITE + "games/feeding-frenzy.html",
    desc: "Arcade game by GameHouse, Inc.",
    genre: "Arcade",
    res: "240×320",
    aspect: "3 / 4",
    cover: "covers/feeding-frenzy.png",
    icon: "FF",
    year: "2004",
    developer: "Sprout Games, LLC",
    publisher: "GameHouse, Inc.",
    source: "https://www.myabandonware.com/game/feeding-frenzy-g24",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Metal Gear",
    url: SITE + "games/metal-gear.html",
    desc: "Action game by Konami Industry Co. Ltd.",
    genre: "Action",
    res: "240×320",
    aspect: "3 / 4",
    cover: "covers/metal-gear.png",
    icon: "MG",
    year: "1987",
    developer: "Konami Industry Co. Ltd.",
    publisher: "Konami Industry Co. Ltd.",
    source: "https://www.myabandonware.com/game/metal-gear-qlq",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Wonder Zoo",
    url: SITE + "games/wonder-zoo.html",
    desc: "Simulation game by Gameloft S.A.",
    genre: "Simulation",
    res: "240×320",
    aspect: "3 / 4",
    cover: "covers/wonder-zoo.png",
    icon: "WZ",
    year: "2012",
    developer: "Gameloft Madrid S.L.U.",
    publisher: "Gameloft S.A.",
    source: "https://www.myabandonware.com/game/wonder-zoo-vf9",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Gauntlet",
    url: SITE + "games/gauntlet.html",
    desc: "Action game by Mindscape, Inc.",
    genre: "Action",
    res: "240×320",
    aspect: "3 / 4",
    cover: "covers/gauntlet.png",
    icon: "GA",
    year: "1988",
    developer: "Atari Games Corporation",
    publisher: "Mindscape, Inc.",
    source: "https://www.myabandonware.com/game/gauntlet-g6",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "PaperBoy",
    url: SITE + "games/paperboy.html",
    desc: "Arcade game by Mindscape, Inc.",
    genre: "Arcade",
    res: "240×320",
    aspect: "3 / 4",
    cover: "covers/paperboy.png",
    icon: "PA",
    year: "1988",
    developer: "Atari, Inc.",
    publisher: "Mindscape, Inc.",
    source: "https://www.myabandonware.com/game/paperboy-ht",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "R-Type",
    url: SITE + "games/r-type.html",
    desc: "Shooter game by Electric Dreams Software",
    genre: "Shooter",
    res: "240×320",
    aspect: "3 / 4",
    cover: "covers/r-type.png",
    icon: "RT",
    year: "1988",
    developer: "Irem Corp.",
    publisher: "Electric Dreams Software",
    source: "https://www.myabandonware.com/game/r-type-50t",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Immortals",
    url: SITE + "games/immortals.html",
    desc: "Action game by Gameloft S.A.",
    genre: "Action",
    res: "240×320",
    aspect: "3 / 4",
    cover: "covers/immortals.png",
    icon: "IM",
    year: "2011",
    developer: "Gameloft Software Shanghai Ltd.",
    publisher: "Gameloft S.A.",
    source: "https://www.myabandonware.com/game/immortals-w77",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Lemonade Tycoon",
    url: SITE + "games/lemonade-tycoon.html",
    desc: "Simulation game by Brøderbund Software, Inc.",
    genre: "Simulation",
    res: "240×320",
    aspect: "3 / 4",
    cover: "covers/lemonade-tycoon.png",
    icon: "LT",
    year: "2003",
    developer: "Hexacto Games Inc.",
    publisher: "Brøderbund Software, Inc.",
    source: "https://www.myabandonware.com/game/lemonade-tycoon-c4f",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Predators",
    url: SITE + "games/predators.html",
    desc: "Action game by Gameloft S.A.",
    genre: "Action",
    res: "240×320",
    aspect: "3 / 4",
    cover: "covers/predators.png",
    icon: "PR",
    year: "2010",
    developer: "Gameloft Software Beijing Ltd.",
    publisher: "Gameloft S.A.",
    source: "https://www.myabandonware.com/game/predators-w24",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Assassin's Creed: Brotherhood",
    url: SITE + "games/assassin-s-creed-brotherhood.html",
    desc: "Action game by Gameloft S.A.",
    genre: "Action",
    res: "240×320",
    aspect: "3 / 4",
    cover: "covers/assassin-s-creed-brotherhood.png",
    icon: "AS",
    year: "2010",
    publisher: "Gameloft S.A.",
    source: "https://www.myabandonware.com/game/assassin-s-creed-brotherhood-w1w",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Darkest Fear",
    url: SITE + "games/darkest-fear.html",
    desc: "Adventure game by MFORMA Group Inc.",
    genre: "Adventure",
    res: "240×320",
    aspect: "3 / 4",
    cover: "covers/darkest-fear.png",
    icon: "DF",
    year: "2005",
    developer: "Rovio Mobile Oy",
    publisher: "MFORMA Group Inc.",
    source: "https://www.myabandonware.com/game/darkest-fear-wc1",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Lode Runner",
    url: SITE + "games/lode-runner.html",
    desc: "Puzzle game by Brøderbund Software, Inc.",
    genre: "Puzzle",
    res: "240×320",
    aspect: "3 / 4",
    cover: "covers/lode-runner.png",
    icon: "LR",
    year: "1987",
    publisher: "Brøderbund Software, Inc.",
    source: "https://www.myabandonware.com/game/lode-runner-xt",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Midnight Pool",
    url: SITE + "games/midnight-pool.html",
    desc: "Sports game by Gameloft S.A.",
    genre: "Sports",
    res: "240×320",
    aspect: "3 / 4",
    cover: "covers/midnight-pool.png",
    icon: "MP",
    year: "2005",
    developer: "Gameloft Divertissements Inc.",
    publisher: "Gameloft S.A.",
    source: "https://www.myabandonware.com/game/midnight-pool-w4k",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Speed Buggy",
    url: SITE + "games/speed-buggy.html",
    desc: "Racing game by Elite Systems Ltd.",
    genre: "Racing",
    res: "240×320",
    aspect: "3 / 4",
    cover: "covers/speed-buggy.png",
    icon: "SB",
    year: "1987",
    developer: "Tatsumi Electronics Co., Ltd.",
    publisher: "Elite Systems Ltd.",
    source: "https://www.myabandonware.com/game/speed-buggy-6az",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Bubble Bobble",
    url: SITE + "games/bubble-bobble.html",
    desc: "Arcade game by Taito Software Inc.",
    genre: "Arcade",
    res: "240×320",
    aspect: "3 / 4",
    cover: "covers/bubble-bobble.png",
    icon: "BB",
    year: "1988",
    developer: "Taito Corporation",
    publisher: "Taito Software Inc.",
    source: "https://www.myabandonware.com/game/bubble-bobble-m4",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Final Fantasy",
    url: SITE + "games/final-fantasy.html",
    desc: "RPG game by Micro Cabin Corp.",
    genre: "RPG",
    res: "240×320",
    aspect: "3 / 4",
    cover: "covers/final-fantasy.png",
    icon: "FF",
    year: "1989",
    developer: "Square Co., Ltd.",
    publisher: "Micro Cabin Corp.",
    source: "https://www.myabandonware.com/game/final-fantasy-9rk",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Little Big City",
    url: SITE + "games/little-big-city.html",
    desc: "Simulation game by Gameloft S.A.",
    genre: "Simulation",
    res: "240×320",
    aspect: "3 / 4",
    cover: "covers/little-big-city.png",
    icon: "LB",
    year: "2012",
    developer: "Gameloft Co., Ltd.",
    publisher: "Gameloft S.A.",
    source: "https://www.myabandonware.com/game/little-big-city-w58",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Nowhere",
    url: SITE + "games/nowhere.html",
    desc: "Action game by In-Fusio",
    genre: "Action",
    res: "240×320",
    aspect: "3 / 4",
    cover: "covers/nowhere.png",
    icon: "NO",
    year: "2007",
    developer: "Devalley Entertainment",
    publisher: "In-Fusio",
    source: "https://www.myabandonware.com/game/nowhere-w3p",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Zombie Infection 2",
    url: SITE + "games/zombie-infection-2.html",
    desc: "Action game by Gameloft S.A.",
    genre: "Action",
    res: "240×320",
    aspect: "3 / 4",
    cover: "covers/zombie-infection-2.png",
    icon: "ZI",
    year: "2010",
    developer: "Gameloft Software Shanghai Ltd.",
    publisher: "Gameloft S.A.",
    source: "https://www.myabandonware.com/game/zombie-infection-2-vef",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "After Burner II",
    url: SITE + "games/after-burner-ii.html",
    desc: "Action game by SEGA Enterprises Ltd.",
    genre: "Action",
    res: "240×320",
    aspect: "3 / 4",
    cover: "covers/after-burner-ii.png",
    icon: "AB",
    year: "1989",
    developer: "SEGA Enterprises Ltd.",
    publisher: "SEGA Enterprises Ltd.",
    source: "https://www.myabandonware.com/game/after-burner-ii-tf",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Johnny Crash Stuntman Does Texas",
    url: SITE + "games/johnny-crash-stuntman-does-texas.html",
    desc: "Action game by Digital Chocolate, Inc.",
    genre: "Action",
    res: "240×320",
    aspect: "3 / 4",
    cover: "covers/johnny-crash-stuntman-does-texas.png",
    icon: "JC",
    year: "2005",
    developer: "Digital Chocolate Oy",
    publisher: "Digital Chocolate, Inc.",
    source: "https://www.myabandonware.com/game/johnny-crash-stuntman-does-texas-w6i",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Mega Man 3",
    url: SITE + "games/mega-man-3.html",
    desc: "Action game by Nintendo Co., Ltd.",
    genre: "Action",
    res: "240×320",
    aspect: "3 / 4",
    cover: "covers/mega-man-3.png",
    icon: "MM",
    year: "1991",
    developer: "Capcom Co., Ltd.",
    publisher: "Nintendo Co., Ltd.",
    source: "https://www.myabandonware.com/game/mega-man-3-9mq",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Might and Magic II",
    url: SITE + "games/might-and-magic-ii.html",
    desc: "Role-Playing (RPG) game by Gameloft S.A.",
    genre: "RPG",
    res: "240×320",
    aspect: "3 / 4",
    cover: "covers/might-and-magic-ii.png",
    icon: "MA",
    year: "2007",
    developer: "Gameloft Software Beijing Ltd.",
    publisher: "Gameloft S.A.",
    source: "https://www.myabandonware.com/game/might-and-magic-ii-w4m",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Spider-Man: Ultimate Power",
    url: SITE + "games/spider-man-ultimate-power.html",
    desc: "Action game by Gameloft S.E.",
    genre: "Action",
    res: "240×320",
    aspect: "3 / 4",
    cover: "covers/spider-man-ultimate-power.png",
    icon: "SM",
    year: "2014",
    developer: "Gameloft Software Chengdu",
    publisher: "Gameloft S.E.",
    source: "https://www.myabandonware.com/game/spider-man-ultimate-power-vv6",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Uno",
    url: SITE + "games/uno.html",
    desc: "Strategy game by Gameloft S.A.",
    genre: "Strategy",
    res: "240×320",
    aspect: "3 / 4",
    cover: "covers/uno.png",
    icon: "UN",
    year: "2008",
    developer: "Gameloft Software Beijing Ltd.",
    publisher: "Gameloft S.A.",
    source: "https://www.myabandonware.com/game/uno-veo",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "After Dark: Under the Moon Light",
    url: SITE + "games/after-dark-under-the-moon-light.html",
    desc: "Role-Playing (RPG) J2ME game",
    genre: "RPG",
    res: "240×320",
    aspect: "3 / 4",
    cover: "covers/after-dark-under-the-moon-light.png",
    icon: "AD",
    year: "2004",
    developer: "Game Square Interactive Co., Ltd.",
    source: "https://www.myabandonware.com/game/after-dark-under-the-moon-light-wh7",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "American Popstar: Road to Celebrity",
    url: SITE + "games/american-popstar-road-to-celebrity.html",
    desc: "Action game by Gameloft S.A.",
    genre: "Action",
    res: "240×320",
    aspect: "3 / 4",
    cover: "covers/american-popstar-road-to-celebrity.png",
    icon: "AP",
    year: "2007",
    developer: "Gameloft Inc.",
    publisher: "Gameloft S.A.",
    source: "https://www.myabandonware.com/game/american-popstar-road-to-celebrity-w1c",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Arch Angel",
    url: SITE + "games/arch-angel.html",
    desc: "Action game by Wait4u Co., Ltd.",
    genre: "Action",
    res: "240×320",
    aspect: "3 / 4",
    cover: "covers/arch-angel.png",
    icon: "AA",
    year: "2004",
    developer: "WithMobile",
    publisher: "Wait4u Co., Ltd.",
    source: "https://www.myabandonware.com/game/arch-angel-w1p",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Asphalt 4: Elite Racing",
    url: SITE + "games/asphalt-4-elite-racing.html",
    desc: "Racing game by Gameloft S.A.",
    genre: "Racing",
    res: "240×320",
    aspect: "3 / 4",
    cover: "covers/asphalt-4-elite-racing.png",
    icon: "A4",
    year: "2008",
    developer: "Gameloft Software Shanghai Ltd.",
    publisher: "Gameloft S.A.",
    source: "https://www.myabandonware.com/game/asphalt-4-elite-racing-vx1",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Beowulf: The Mobile Game",
    url: SITE + "games/beowulf-the-mobile-game.html",
    desc: "Action game by Gameloft S.A.",
    genre: "Action",
    res: "240×320",
    aspect: "3 / 4",
    cover: "covers/beowulf-the-mobile-game.png",
    icon: "BT",
    year: "2007",
    developer: "Gameloft Software Beijing Ltd.",
    publisher: "Gameloft S.A.",
    source: "https://www.myabandonware.com/game/beowulf-the-mobile-game-wgi",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Big Kahuna Reef",
    url: SITE + "games/big-kahuna-reef.html",
    desc: "Puzzle game by Reflexive Entertainment Inc.",
    genre: "Puzzle",
    res: "240×320",
    aspect: "3 / 4",
    cover: "covers/big-kahuna-reef.png",
    icon: "BK",
    year: "2004",
    developer: "Reflexive Entertainment Inc.",
    publisher: "Reflexive Entertainment Inc.",
    source: "https://www.myabandonware.com/game/big-kahuna-reef-dz8",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Bobby Bearing",
    url: SITE + "games/bobby-bearing.html",
    desc: "Action game by The Edge",
    genre: "Action",
    res: "240×320",
    aspect: "3 / 4",
    cover: "covers/bobby-bearing.png",
    icon: "BB",
    year: "1986",
    publisher: "The Edge",
    source: "https://www.myabandonware.com/game/bobby-bearing-4lf",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "God of War: Betrayal",
    url: SITE + "games/god-of-war-betrayal.html",
    desc: "Action game by Sony Pictures Mobile",
    genre: "Action",
    res: "240×320",
    aspect: "3 / 4",
    cover: "covers/god-of-war-betrayal.png",
    icon: "GO",
    year: "2007",
    developer: "Javaground",
    publisher: "Sony Pictures Mobile",
    source: "https://www.myabandonware.com/game/god-of-war-betrayal-w7e",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Cowboys & Aliens", url: SITE + "games/cowboys-and-aliens.html",
    desc: "Action game by Gameloft S.A.", genre: "Action",
    res: "240×320", aspect: "3 / 4",
    cover: "covers/cowboys-and-aliens.png", icon: "CA",
    year: "2011",
    developer: "Gameloft Software Chengdu",
    publisher: "Gameloft S.A.",
    source: "https://www.myabandonware.com/game/cowboys-aliens-we0",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Fast & Furious 6", url: SITE + "games/fast-and-furious-6.html",
    desc: "Racing game by Gameloft S.E.", genre: "Racing",
    res: "240×320", aspect: "3 / 4",
    cover: "covers/fast-and-furious-6.png", icon: "FF",
    year: "2013",
    developer: "Gameloft Software Beijing Ltd.",
    publisher: "Gameloft S.E.",
    source: "https://www.myabandonware.com/game/fast-furious-6-w91",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Edge", url: SITE + "games/edge.html",
    desc: "Action game by Connect2Media Ltd.", genre: "Action",
    res: "240×320", aspect: "3 / 4",
    cover: "covers/edge.png", icon: "ED",
    year: "2009",
    developer: "Mobigame S.A.R.L.",
    publisher: "Connect2Media Ltd.",
    source: "https://www.myabandonware.com/game/edge-wa2",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Prince of Persia: The Sands of Time", url: SITE + "games/prince-of-persia-the-sands-of-time.html",
    desc: "Action game by Gameloft S.A.", genre: "Action",
    res: "240×320", aspect: "3 / 4",
    cover: "covers/prince-of-persia-the-sands-of-time.png", icon: "PO",
    year: "2003",
    developer: "Gameloft Software Beijing Ltd.",
    publisher: "Gameloft S.A.",
    source: "https://www.myabandonware.com/game/prince-of-persia-the-sands-of-time-w27",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "BurgerTime", url: SITE + "games/burgertime.html",
    desc: "Action game by Mattel Electronics", genre: "Action",
    res: "240×320", aspect: "3 / 4",
    cover: "covers/burgertime.png", icon: "BU",
    year: "1983",
    developer: "Data East Corporation",
    publisher: "Mattel Electronics",
    source: "https://www.myabandonware.com/game/burgertime-f",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Burnout", url: SITE + "games/burnout.html",
    desc: "Racing game by Electronic Arts, Inc.", genre: "Racing",
    res: "240×320", aspect: "3 / 4",
    cover: "covers/burnout.png", icon: "BU",
    year: "2007",
    developer: "Rovio Mobile Oy",
    publisher: "Electronic Arts, Inc.",
    source: "https://www.myabandonware.com/game/burnout-wf4",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Dakar Rally 2010", url: SITE + "games/dakar-rally-2010.html",
    desc: "Racing game by Electronic Arts, Inc.", genre: "Racing",
    res: "240×320", aspect: "3 / 4",
    cover: "covers/dakar-rally-2010.png", icon: "DR",
    year: "2010",
    developer: "ShouJi Mobile Entertainment",
    publisher: "Electronic Arts, Inc.",
    source: "https://www.myabandonware.com/game/dakar-rally-2010-wd0",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Diamond Twister", url: SITE + "games/diamond-twister.html",
    desc: "Puzzle game by Gameloft S.A.", genre: "Puzzle",
    res: "240×320", aspect: "3 / 4",
    cover: "covers/diamond-twister.png", icon: "DT",
    year: "2008",
    developer: "Gameloft Iberica S.A.U.",
    publisher: "Gameloft S.A.",
    source: "https://www.myabandonware.com/game/diamond-twister-wcl",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Dragon Eyes Episode 1: The Fellowship", url: SITE + "games/dragon-eyes-episode-1-the-fellowship.html",
    desc: "Action game by Sejoong Namo, Inc.", genre: "Action",
    res: "240×320", aspect: "3 / 4",
    cover: "covers/dragon-eyes-episode-1-the-fellowship.png", icon: "DE",
    year: "2006",
    developer: "Sejoong Namo, Inc.",
    publisher: "Sejoong Namo, Inc.",
    source: "https://www.myabandonware.com/game/dragon-eyes-episode-1-the-fellowship-wbq",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Driver: San Francisco", url: SITE + "games/driver-san-francisco.html",
    desc: "Racing game by Gameloft S.A.", genre: "Racing",
    res: "240×320", aspect: "3 / 4",
    cover: "covers/driver-san-francisco.png", icon: "DS",
    year: "2011",
    developer: "Gameloft Software Shanghai Ltd.",
    publisher: "Gameloft S.A.",
    source: "https://www.myabandonware.com/game/driver-san-francisco-wbx",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Ferrari GT: Evolution", url: SITE + "games/ferrari-gt-evolution.html",
    desc: "Racing game by Gameloft S.A.", genre: "Racing",
    res: "240×320", aspect: "3 / 4",
    cover: "covers/ferrari-gt-evolution.png", icon: "FG",
    year: "2008",
    developer: "Gameloft S.A.",
    publisher: "Gameloft S.A.",
    source: "https://www.myabandonware.com/game/ferrari-gt-evolution-w95",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "FIFA 09", url: SITE + "games/fifa-09.html",
    desc: "Sports game by Electronic Arts, Inc.", genre: "Sports",
    res: "240×320", aspect: "3 / 4",
    cover: "covers/fifa-09.png", icon: "F0",
    year: "2008",
    developer: "Distinctive Developments Ltd.",
    publisher: "Electronic Arts, Inc.",
    source: "https://www.myabandonware.com/game/fifa-09-w9c",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Harry Potter and the Half-Blood Prince", url: SITE + "games/harry-potter-and-the-half-blood-prince.html",
    desc: "Action game by Electronic Arts, Inc.", genre: "Action",
    res: "240×320", aspect: "3 / 4",
    cover: "covers/harry-potter-and-the-half-blood-prince.png", icon: "HP",
    year: "2009",
    developer: "Electronic Arts Romania SRL",
    publisher: "Electronic Arts, Inc.",
    source: "https://www.myabandonware.com/game/harry-potter-and-the-half-blood-prince-w7t",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Hexic", url: SITE + "games/hexic.html",
    desc: "Puzzle game by Microsoft Corporation", genre: "Puzzle",
    res: "240×320", aspect: "3 / 4",
    cover: "covers/hexic.png", icon: "HE",
    year: "2003",
    developer: "Carbonated Games",
    publisher: "Microsoft Corporation",
    source: "https://www.myabandonware.com/game/hexic-pgp",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "LEGO Star Wars II", url: SITE + "games/lego-star-wars-ii.html",
    desc: "Action game by Tt Games Publishing Ltd.", genre: "Action",
    res: "240×320", aspect: "3 / 4",
    cover: "covers/lego-star-wars-ii.png", icon: "LS",
    year: "2007",
    developer: "Universomo, Ltd.",
    publisher: "Tt Games Publishing Ltd.",
    source: "https://www.myabandonware.com/game/lego-star-wars-ii-w52",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Lost: The Game", url: SITE + "games/lost-the-game.html",
    desc: "Action game by Gameloft S.A.", genre: "Action",
    res: "240×320", aspect: "3 / 4",
    cover: "covers/lost-the-game.png", icon: "LT",
    year: "2007",
    developer: "Gameloft Srl",
    publisher: "Gameloft S.A.",
    source: "https://www.myabandonware.com/game/lost-the-game-w5g",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Miami Nights 2: The City is Yours", url: SITE + "games/miami-nights-2-the-city-is-yours.html",
    desc: "Simulation game by Gameloft S.A.", genre: "Simulation",
    res: "240×320", aspect: "3 / 4",
    cover: "covers/miami-nights-2-the-city-is-yours.png", icon: "MN",
    year: "2009",
    developer: "Gameloft Iberica S.A.U.",
    publisher: "Gameloft S.A.",
    source: "https://www.myabandonware.com/game/miami-nights-2-the-city-is-yours-w4b",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "N.O.V.A.: Near Orbit Vanguard Alliance", url: SITE + "games/n-o-v-a-near-orbit-vanguard-alliance.html",
    desc: "Action game by Gameloft S.A.", genre: "Action",
    res: "240×320", aspect: "3 / 4",
    cover: "covers/n-o-v-a-near-orbit-vanguard-alliance.png", icon: "NO",
    year: "2011",
    developer: "Gameloft Software Beijing Ltd.",
    publisher: "Gameloft S.A.",
    source: "https://www.myabandonware.com/game/n-o-v-a-near-orbit-vanguard-alliance-w3o",
    controls: "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
  },
  {
    name: "Ну, погоди!: На пляже", url: SITE + "games/game.html",
    desc: "Action game by Nomoc World Publishing", genre: "Action",
    res: "240×320", aspect: "3 / 4",
    cover: "covers/game.png", icon: "JV",
    year: "2013",
    developer: "Qplaze Mobile Development",
    publisher: "Nomoc World Publishing",
    source: "https://www.myabandonware.com/game/nu-pogodi-na-plyazhe-wak",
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
const CATEGORY_ORDER = [
  "Action", "Arcade", "Puzzle", "Shooter", "Racing", "Sports",
  "Simulation", "Adventure", "RPG", "Strategy", "Fighting", "Platformer", "Other"
];
let activeCategory = "All";

function gameCardHTML(game, index) {
  const credit = [game.year, game.publisher || game.developer].filter(Boolean).join(" · ");
  return `
    <a class="game-card" href="#game-${index + 1}">
      ${coverHTML(game, "game-cover")}
      <span class="play-chip">
        <svg viewBox="0 0 12 13" aria-hidden="true" fill="currentColor"><path d="M1.5 1.2c0-.8.9-1.3 1.6-.9l8.3 5.3c.7.4.7 1.4 0 1.8L3.1 12.7c-.7.4-1.6-.1-1.6-.9z"/></svg>
        PLAY
      </span>
      <div class="game-meta">
        <b class="gm-name">${esc(game.name)}</b>
        <span class="gm-desc">${esc(game.desc)}</span>
        ${credit ? `<span class="gm-credit">${esc(credit)}</span>` : ""}
        <div class="gm-tags">
          <span class="pill pill-cyan">${esc(game.genre)}</span>
          <span class="pill gm-res">${esc(game.res || "J2ME")}</span>
        </div>
      </div>
    </a>`;
}

function categorySort(a, b) {
  const ia = CATEGORY_ORDER.indexOf(a), ib = CATEGORY_ORDER.indexOf(b);
  return (ia < 0 ? 99 : ia) - (ib < 0 ? 99 : ib) || a.localeCompare(b);
}

function renderCatalog() {
  const q = $("search").value.trim().toLowerCase();
  const all = GAMES
    .map((game, index) => ({ game, index }))
    .filter(({ game }) =>
      (game.name + " " + game.genre + " " + game.desc + " " +
       (game.publisher || "") + " " + (game.developer || "") + " " +
       (game.year || "")).toLowerCase().includes(q));

  const categories = [...new Set(all.map(({ game }) => game.genre || "Other"))].sort(categorySort);
  if (activeCategory !== "All" && !categories.includes(activeCategory)) activeCategory = "All";

  const counts = {};
  for (const { game } of all) counts[game.genre || "Other"] = (counts[game.genre || "Other"] || 0) + 1;
  $("cat-bar").innerHTML = [
    `<button type="button" class="cat-chip${activeCategory === "All" ? " active" : ""}" data-cat="All" role="tab" aria-selected="${activeCategory === "All"}">All <span>${all.length}</span></button>`,
    ...categories.map((cat) =>
      `<button type="button" class="cat-chip${activeCategory === cat ? " active" : ""}" data-cat="${esc(cat)}" role="tab" aria-selected="${activeCategory === cat}">${esc(cat)} <span>${counts[cat]}</span></button>`)
  ].join("");

  const shown = activeCategory === "All"
    ? all
    : all.filter(({ game }) => (game.genre || "Other") === activeCategory);
  const groups = [...new Set(shown.map(({ game }) => game.genre || "Other"))].sort(categorySort);

  $("game-list").innerHTML = groups.map((cat) => {
    const items = shown.filter(({ game }) => (game.genre || "Other") === cat);
    return `<section class="cat-group">
      <div class="cat-heading">
        <h3>${esc(cat)}</h3>
        <span class="pill pill-cyan">${items.length} ${items.length === 1 ? "game" : "games"}</span>
      </div>
      <div class="game-grid">${items.map(({ game, index }) => gameCardHTML(game, index)).join("")}</div>
    </section>`;
  }).join("");

  $("empty").classList.toggle("show", shown.length === 0);
  $("cat-bar").style.display = all.length ? "" : "none";
  $("game-count").textContent = GAMES.length + (GAMES.length === 1 ? " game" : " games");
  $("stat-games").textContent = String(GAMES.length);
}

/* ---------- player ---------- */
let currentGame = null;

function launchUrl(game, skipBoot) {
  if (!game.url) return "#";
  const params = [];
  if (skipBoot) {
    params.push("booted=1");
    params.push("embed=1");
  }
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

  // credits + source link
  const who = [game.developer, game.publisher].filter((v, i, a) => v && a.indexOf(v) === i).join(" / ");
  const creditBits = [];
  if (who) creditBits.push("Original game: " + who);
  if (game.year) creditBits.push(game.year);
  const creditEl = $("player-credit");
  const sourceEl = $("player-source");
  $("player-credit-text").textContent = creditBits.join(" · ");
  if (game.source) {
    sourceEl.href = game.source;
    sourceEl.textContent = "Downloaded from MyAbandonware ↗";
    sourceEl.hidden = false;
  } else {
    sourceEl.hidden = true;
  }
  creditEl.hidden = !creditBits.length && !game.source;
  const sourceLabel = game.source
    ? "via MyAbandonware" + (!creditBits.length && game.year ? " · " + game.year : "")
    : creditBits.join(" · ");
  $("boot-source").textContent = sourceLabel;
  $("boot-source").hidden = !sourceLabel;

  // actions
  $("btn-open").href = game.url ? standaloneUrl(game) : "#";
  $("btn-open").style.display = game.url ? "" : "none";
  $("player-note").textContent = "Inside the game, tap + to show the phone keypad on desktop. Fullscreen fills the whole screen.";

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
    frame.addEventListener("load", () => {
      try { frame.focus(); } catch (e) { /* ignore */ }
    }, { once: true });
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
$("cat-bar").addEventListener("click", (e) => {
  const chip = e.target.closest(".cat-chip");
  if (!chip) return;
  activeCategory = chip.dataset.cat || "All";
  renderCatalog();
});
$("clear-search").addEventListener("click", () => {
  $("search").value = "";
  activeCategory = "All";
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
  // Fullscreen the site's screen container so the iframe (and its in-game
  // keypad) fills the display; the game shell resizes the canvas to fit.
  const target = $("screen");
  if (!target.requestFullscreen) return;
  const cur = document.fullscreenElement || document.webkitFullscreenElement;
  if (cur) {
    (document.exitFullscreen || document.webkitExitFullscreen).call(document);
  } else {
    const req = target.requestFullscreen || target.webkitRequestFullscreen;
    if (req) req.call(target).catch(() => {});
  }
});

window.addEventListener("hashchange", route);

/* Forward keyboard input from the catalog page to the game iframe when it
   does not have focus (e.g. right after tapping play or fullscreen). */
function forwardGameKey(e, type) {
  const frame = $("game-frame");
  if (!frame || frame.hidden || !frame.contentWindow) return;
  if ($("player-view").hidden) return;
  const t = e.target;
  if (t && (t.tagName === "INPUT" || t.tagName === "TEXTAREA" || t.isContentEditable)) return;
  if (document.activeElement === frame) return;
  try {
    frame.contentWindow.dispatchEvent(new KeyboardEvent(type, {
      key: e.key, code: e.code, bubbles: true, cancelable: true, repeat: e.repeat,
      ctrlKey: e.ctrlKey, altKey: e.altKey, metaKey: e.metaKey, shiftKey: e.shiftKey
    }));
  } catch (err) {
    // file:// or cross-origin iframe: fall back to postMessage
    try {
      frame.contentWindow.postMessage({
        type: "retrojav-key", event: type, key: e.key, code: e.code, repeat: e.repeat
      }, "*");
    } catch (err2) { /* ignore */ }
  }
  if (type === "keydown" && ["ArrowUp", "ArrowDown", "ArrowLeft", "ArrowRight", " "].includes(e.key)) {
    e.preventDefault();
  }
}
window.addEventListener("keydown", (e) => forwardGameKey(e, "keydown"));
window.addEventListener("keyup", (e) => forwardGameKey(e, "keyup"));

/* hero featured game: random on each visit (don't repeat the last one) */
(function initHero() {
  if (!GAMES.length) return;
  let featured = GAMES[0];
  try {
    const last = localStorage.getItem("retrojav.featured");
    const pool = GAMES.filter((g) => g.url !== last);
    const pickFrom = pool.length ? pool : GAMES;
    featured = pickFrom[Math.floor(Math.random() * pickFrom.length)];
    localStorage.setItem("retrojav.featured", featured.url);
  } catch (e) {
    featured = GAMES[Math.floor(Math.random() * GAMES.length)];
  }
  const idx = GAMES.indexOf(featured);
  const heroPlay = $("hero-play");
  heroPlay.href = "#game-" + (idx + 1);
  heroPlay.textContent = "Play " + featured.name;
  heroPlay.title = "Play " + featured.name;
  const mini = $("mini-cover");
  if (mini) {
    if (featured.cover) {
      mini.src = featured.cover;
      mini.alt = featured.name + " cover";
      mini.style.display = "";
    } else {
      mini.style.display = "none";
    }
  }
})();

renderCatalog();
route();
