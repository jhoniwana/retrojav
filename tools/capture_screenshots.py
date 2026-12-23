#!/usr/bin/env python3
"""Capture README screenshots and the social preview image from the static site.

Usage:
  python3 tools/capture_screenshots.py

Writes docs/screenshots/{hero,catalog,player,mobile,star}.png and assets/og-image.png.
Requires Playwright + Pillow and a Chromium/Chrome binary (set CHROME if needed).
"""
import base64
import os
import sys
from pathlib import Path
from urllib.parse import quote

from PIL import Image
from playwright.sync_api import sync_playwright

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "docs" / "screenshots"
TOOL = ROOT / "tools" / "j2me-web-port"
sys.path.insert(0, str(TOOL))
from envutil import chrome_path  # noqa: E402

SITE_URL = "file://" + quote(str(ROOT / "index.html"))


def optimize(path: Path) -> None:
    im = Image.open(path)
    if im.mode not in ("RGB",):
        im = im.convert("RGB")
    im.save(path, format="PNG", optimize=True)


OG_TEMPLATE = """<!doctype html><html><head><meta charset="utf-8"><style>
@font-face{{font-family:"Pixelify";src:url(data:font/woff2;base64,{font}) format("woff2");}}
*{{box-sizing:border-box}} html,body{{margin:0;width:1200px;height:630px;overflow:hidden}}
body{{font-family:"DejaVu Sans",Verdana,sans-serif;background:
 radial-gradient(700px 380px at 10% -10%,rgba(255,255,255,.8),transparent 60%),
 radial-gradient(circle at 15% 15%,rgba(255,255,255,.5) 0 1.5px,transparent 2px) 0 0/90px 90px,
 linear-gradient(135deg,#93d2ff 0%,#cdc4ff 48%,#ffd6ec 100%);color:#1d2a5f;}}
.wrap{{position:relative;width:100%;height:100%;padding:58px 64px;display:grid;grid-template-columns:1.15fr .85fr;align-items:center;gap:20px}}
.brand{{display:flex;align-items:center;gap:14px;font:700 34px/1 "Pixelify";letter-spacing:1px;margin-bottom:26px}}
.mark{{width:42px;height:42px;border-radius:11px;background:linear-gradient(180deg,#f7fbff,#b8d4f2 55%,#7d9fd0);border:2px solid #7c9cc9;padding:7px;display:flex;align-items:center;justify-content:center}}
.mark i{{display:block;width:100%;height:100%;border-radius:4px;background:#22d3ff;border:1px solid #0677b5}}
h1{{font:700 64px/1.04 "Pixelify";margin:0 0 18px;text-shadow:0 4px 0 #fff}}
h1 span{{color:#c2189f}}
p{{font-size:24px;line-height:1.4;margin:0 0 30px;color:#33406b;max-width:620px}}
.pills{{display:flex;gap:10px;flex-wrap:wrap}}
.pill{{font:700 17px/1 "Pixelify";letter-spacing:.5px;padding:11px 16px;border-radius:999px;background:#fff;border:1px solid #b8d4f2;box-shadow:0 3px 0 #fff inset,0 4px 12px rgba(50,70,150,.14)}}
.pill.cyan{{background:#e2f6ff;border-color:#8cd9fb;color:#0072bd}}
.pill.lime{{background:#efffe0;border-color:#b9ec8a;color:#3b7d0a}}
.scene{{position:relative;height:520px;display:flex;align-items:center;justify-content:center}}
.card{{position:absolute;width:210px;aspect-ratio:3/4;border-radius:18px;overflow:hidden;border:6px solid #fff;box-shadow:0 20px 40px rgba(40,60,140,.32);background:#0b1030}}
.card img{{width:100%;height:100%;object-fit:cover;display:block}}
.c1{{transform:translate(-110px,-55px) rotate(-11deg)}}
.c2{{transform:translate(115px,-70px) rotate(10deg)}}
.phone{{position:relative;z-index:3;width:270px;height:470px;border-radius:44px;padding:16px 15px 14px;background:linear-gradient(145deg,#f4f9ff,#bed5ef 30%,#88a6d2 52%,#c7dbf2 76%,#eef6ff);border:2px solid #7c9cc9;box-shadow:0 30px 55px rgba(35,55,125,.4),0 3px 0 #ffffffaa inset}}
.speaker{{width:66px;height:7px;border-radius:4px;margin:0 auto 10px;background:linear-gradient(180deg,#9fb4d6,#5a75a4)}}
.screen{{position:relative;height:392px;border-radius:23px;overflow:hidden;border:2px solid #2a3a66;background:#0b1030;box-shadow:0 0 0 1px #05081a}}
.screen img{{width:100%;height:100%;object-fit:contain;display:block}}
.tap{{position:absolute;left:50%;bottom:14px;transform:translateX(-50%);font:700 16px/1 "Pixelify";white-space:nowrap;color:#fff;padding:8px 14px;border-radius:999px;background:rgba(6,10,40,.65);border:1px solid rgba(160,220,255,.45);text-shadow:0 0 10px rgba(34,211,255,.9)}}
.badge{{position:absolute;z-index:5;right:4px;top:30px;transform:rotate(8deg);font:700 16px/1.15 "Pixelify";text-align:center;color:#6a4700;background:linear-gradient(180deg,#fff06a,#ffd23d 60%,#ffb300);border:3px solid #fff;border-radius:14px;padding:10px 13px;box-shadow:0 8px 16px rgba(130,95,20,.3)}}
.foot{{position:absolute;left:64px;bottom:26px;font-size:17px;color:#33406b;opacity:.9}}
</style></head><body><div class="wrap">
<div><div class="brand"><span class="mark"><i></i></span>retrojav</div>
<h1>Play Java classics.<br><span>No install. No plugins.</span></h1>
<p>Old-school J2ME phone games in your browser. Tap a cover and play with on-screen phone controls.</p>
<div class="pills"><span class="pill cyan">49 J2ME games</span><span class="pill">100% browser play</span><span class="pill lime">Free · non-commercial</span></div></div>
<div class="scene">
<div class="card c1"><img src="data:image/png;base64,{c1}"></div>
<div class="card c2"><img src="data:image/png;base64,{c2}"></div>
<div class="phone"><div class="speaker"></div><div class="screen"><img src="data:image/png;base64,{c3}"><div class="tap">▶ TAP TO PLAY</div></div></div>
<div class="badge">FREE<br>TO PLAY</div>
</div>
<div class="foot">jhoniwana.github.io/retrojav</div>
</div></body></html>"""


def capture_og(browser) -> None:
    font = base64.b64encode((ROOT / "assets/fonts/pixelify-sans.woff2").read_bytes()).decode()
    covers = []
    for name in ("wonder-zoo.png", "n-o-v-a-near-orbit-vanguard-alliance.png", "god-of-war-betrayal.png"):
        covers.append(base64.b64encode((ROOT / "covers" / name).read_bytes()).decode())
    html = OG_TEMPLATE.format(font=font, c1=covers[0], c2=covers[1], c3=covers[2])
    page = browser.new_page(viewport={"width": 1200, "height": 630}, device_scale_factor=1)
    page.set_content(html, wait_until="load")
    page.wait_for_timeout(250)
    out = ROOT / "assets" / "og-image.png"
    page.screenshot(path=str(out))
    page.close()
    optimize(out)
    print(f"[og-image] {out.relative_to(ROOT)}: {out.stat().st_size // 1024} KiB")


def launch(p, headless=True):
    kwargs = dict(headless=headless, args=["--no-sandbox", "--disable-dev-shm-usage", "--hide-scrollbars"])
    chrome = chrome_path()
    if chrome:
        kwargs["executable_path"] = chrome
    return p.chromium.launch(**kwargs)


def main() -> int:
    OUT.mkdir(parents=True, exist_ok=True)
    with sync_playwright() as p:
        browser = launch(p)
        # Desktop context: deterministic featured game, reduced motion for stable captures.
        ctx = browser.new_context(
            viewport={"width": 1440, "height": 920},
            device_scale_factor=1,
            reduced_motion="reduce",
        )
        page = ctx.new_page()
        page.add_init_script("localStorage.clear(); Math.random = () => 0.72;")
        page.goto(SITE_URL, wait_until="load", timeout=30000)
        page.evaluate("document.fonts && document.fonts.ready")
        page.wait_for_timeout(700)
        page.screenshot(path=str(OUT / "hero.png"))

        # Catalog view (top of the games section).
        y = page.evaluate("() => document.getElementById('games').offsetTop - 14")
        page.evaluate(f"window.scrollTo(0, {y})")
        page.wait_for_timeout(350)
        page.screenshot(path=str(OUT / "catalog.png"))

        # Player boot screen for a colorful port (Wonder Zoo, catalog index 6).
        page.evaluate("window.scrollTo(0, 0)")
        page.wait_for_timeout(150)
        page.locator("a.game-card", has_text="Wonder Zoo").first.click()
        page.wait_for_timeout(900)
        page.evaluate("""() => {
            const el = document.getElementById('player-view');
            window.scrollTo(0, el.offsetTop - 18);
        }""")
        page.wait_for_timeout(350)
        page.screenshot(path=str(OUT / "player.png"))

        # Star-on-GitHub page.
        page.goto("file://" + quote(str(ROOT / "star.html")), wait_until="load", timeout=30000)
        page.evaluate("document.fonts && document.fonts.ready")
        page.wait_for_timeout(500)
        page.screenshot(path=str(OUT / "star.png"))
        ctx.close()

        # Mobile viewport (iPhone-ish size, touch UI).
        mctx = browser.new_context(
            viewport={"width": 390, "height": 844},
            device_scale_factor=2,
            is_mobile=True,
            has_touch=True,
            reduced_motion="reduce",
        )
        mpage = mctx.new_page()
        mpage.add_init_script("localStorage.clear(); Math.random = () => 0.72;")
        mpage.goto(SITE_URL, wait_until="load", timeout=30000)
        mpage.evaluate("document.fonts && document.fonts.ready")
        mpage.wait_for_timeout(700)
        mpage.screenshot(path=str(OUT / "mobile.png"))
        mctx.close()
        capture_og(browser)
        browser.close()

    for name in ("hero.png", "catalog.png", "player.png", "mobile.png", "star.png"):
        path = OUT / name
        optimize(path)
        im = Image.open(path)
        print(f"[screenshot] {name}: {im.width}x{im.height} {path.stat().st_size // 1024} KiB")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
