#!/usr/bin/env python3
"""Port a J2ME game from MyAbandonware into a single-file HTML for retrojav.

Usage:
  python3 tools/j2me-web-port/port-myabandonware.py \
      https://www.myabandonware.com/game/dig-dug-n \
      --slug dig-dug --genre Arcade --desc "Classic maze chomper, J2ME"

What it does:
  1. Fetches the game page (with a cookie session) and finds the J2ME download.
  2. Downloads and extracts the ZIP, chooses the game JAR and reads its manifest.
  3. Detects screen size (manifest properties, then safe default 240x320).
  4. Calls build.sh to produce games/<slug>.html (TeaVM + MIDP shim).
  5. Generates covers/<slug>.png from the game's own splash/title art, or from
     the MyAbandonware screenshot as a fallback.
  6. Prints the exact GAMES entry to paste into assets/app.js (or appends it
     automatically with --add-to-catalog).
"""
import argparse
import http.cookiejar
import io
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile
import urllib.parse
import urllib.request
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
TOOL = Path(__file__).resolve().parent
UA = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Safari/537.36"

_cj = http.cookiejar.CookieJar()
_opener = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(_cj))
_opener.addheaders = [("User-Agent", UA)]


def fetch(url, referer=None):
    req = urllib.request.Request(url, headers={"Referer": referer} if referer else {})
    with _opener.open(req, timeout=60) as r:
        return r.read(), r.headers


def manifest_props(raw):
    props = {}
    curk, curv = None, ""
    text = raw.decode("latin1", "ignore").replace("\r\n", "\n").replace("\r", "\n")
    for line in text.split("\n"):
        if not line.strip():
            if curk:
                props[curk] = curv.strip()
            curk, curv = None, ""
            continue
        if line.startswith(" "):
            curv += line[1:]
            continue
        if curk:
            props[curk] = curv.strip()
        if ":" in line:
            k, v = line.split(":", 1)
            curk, curv = k.strip(), v.lstrip()
    if curk:
        props[curk] = curv.strip()
    return props


def j2me_downloads(page_html):
    """Return list of (label, url, english) for J2ME files on a game page."""
    i = page_html.find('id="downloads_j2me"')
    if i < 0:
        return []
    section = page_html[i:i + 60000]
    # stop at next platform block
    nxt = re.search(r'id="downloads_[a-z0-9_-]+"', section[10:])
    if nxt:
        section = section[:10 + nxt.start()]
    out = []
    for m in re.finditer(
        r'<div class="game-downloads__platform-header">(.*?)</div>\s*<div class="game-downloads__platform-info">',
        section, re.S
    ):
        head, info = m.group(1), section[m.end():m.end() + 600]
        title = re.search(r'platform-title">([^<]*)<', head)
        link = re.search(r'href="(/download/[^"]+)"', head)
        if not link:
            continue
        eng = bool(re.search(r'/flags/(gb|us)\.svg', info))
        out.append(((title.group(1).strip() if title else "J2ME"),
                    "https://www.myabandonware.com" + link.group(1), eng))
    return out


def pick_download(cands):
    if not cands:
        return None
    eng = [c for c in cands if c[2]]
    return (eng or cands)[0]


def parse_screen(props):
    for key in ("MIDlet-Resolution", "Nokia-MIDlet-Original-Display-Size",
                "Nokia-MIDlet-App-Orientation", "ScreenSize"):
        v = props.get(key, "")
        m = re.search(r"(\d{2,4})\s*[xX×]\s*(\d{2,4})", v)
        if m:
            w, h = int(m.group(1)), int(m.group(2))
            if 100 <= w <= 800 and 100 <= h <= 800:
                return w, h
    return 240, 320


def pick_jar(tmpdir):
    jars = sorted(tmpdir.rglob("*.jar"), key=lambda p: p.stat().st_size, reverse=True)
    if not jars:
        return None
    # prefer jars with a MIDlet-1 manifest entry
    for j in jars:
        try:
            with zipfile.ZipFile(j) as z:
                mf = z.read("META-INF/MANIFEST.MF")
                p = manifest_props(mf)
                if p.get("MIDlet-1") or p.get("MIDlet-Name"):
                    return j
        except Exception:
            continue
    return jars[0]


def make_cover(jar, screenshot_bytes, out_path, name, w, h):
    """Generate a 3:4 or 4:3 cover from in-game splash/title art or screenshot."""
    from PIL import Image, ImageDraw, ImageFont

    def img_from_bytes(data):
        try:
            return Image.open(io.BytesIO(data)).convert("RGBA")
        except Exception:
            return None

    splash = None
    try:
        with zipfile.ZipFile(jar) as z:
            imgs = [(n, z.read(n)) for n in z.namelist()
                    if n.lower().endswith((".png", ".jpg", ".gif"))]
        # prefer explicit splash/title/cover art
        named = [(n, d) for n, d in imgs
                 if re.search(r"splash|title|logo|cover|menu|intro", n, re.I)]
        for n, d in sorted(named, key=lambda x: -len(x[1])):
            im = img_from_bytes(d)
            if im and im.width >= 120 and im.height >= 100:
                splash = im
                break
        # else: largest image with plausible aspect / size
        if splash is None:
            for n, d in sorted(imgs, key=lambda x: -len(x[1])):
                im = img_from_bytes(d)
                if im and im.width >= 160 and im.height >= 120:
                    splash = im
                    break
    except Exception:
        pass
    if splash is None and screenshot_bytes:
        splash = img_from_bytes(screenshot_bytes)

    # target: 3:4 portrait for portrait games, 4:3 landscape for landscape
    cw, ch = (360, 480) if h >= w else (480, 360)
    canvas = Image.new("RGB", (cw, ch), (14, 22, 52))
    if splash:
        # cover-fit art into upper ~75% of the cover
        avail_h = int(ch * 0.76)
        scale = max(cw / splash.width, avail_h / splash.height)
        sw, sh = int(splash.width * scale), int(splash.height * scale)
        big = splash.resize((sw, sh), Image.LANCZOS)
        left, top = (cw - sw) // 2, (avail_h - sh) // 2
        canvas.paste(big.convert("RGB"), (max(0, left), max(0, top)))
    # bottom title band
    d = ImageDraw.Draw(canvas)
    band_y = int(ch * 0.76)
    d.rectangle((0, band_y, cw, ch), fill=(16, 26, 66))
    d.rectangle((0, band_y, cw, band_y + 4), fill=(34, 211, 255))
    try:
        font = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 22)
        small = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 14)
    except Exception:
        font = small = ImageFont.load_default()
    # wrap title
    words, lines, cur = name.split(), [], ""
    for word in words:
        test = (cur + " " + word).strip()
        if d.textlength(test, font=font) > cw - 28 and cur:
            lines.append(cur)
            cur = word
        else:
            cur = test
    if cur:
        lines.append(cur)
    lines = lines[:2]
    ty = band_y + 14
    for line in lines:
        d.text((14, ty), line, font=font, fill=(255, 255, 255))
        ty += 28
    d.text((14, ch - 26), f"retrojav  ·  J2ME  {w}×{h}", font=small, fill=(130, 220, 255))
    canvas.save(out_path)
    return out_path


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("url", help="MyAbandonware game page URL")
    ap.add_argument("--slug", required=True, help="File slug (games/<slug>.html)")
    ap.add_argument("--name", help="Display name (default: page title)")
    ap.add_argument("--genre", default="Arcade")
    ap.add_argument("--desc", default="Classic J2ME game")
    ap.add_argument("--w", type=int, default=0)
    ap.add_argument("--h", type=int, default=0)
    ap.add_argument("--add-to-catalog", action="store_true")
    args = ap.parse_args()

    # 1. page
    page, _ = fetch(args.url)
    page_html = page.decode("utf-8", "ignore")
    title_m = re.search(r'class="game-intro__title[^"]*"[^>]*>\s*([^<]+)', page_html)
    if not title_m:
        title_m = re.search(r"<h1[^>]*>\s*([^<]+)", page_html)
    name = args.name or (title_m.group(1).strip() if title_m else args.slug)
    cands = j2me_downloads(page_html)
    dl = pick_download(cands)
    if not dl:
        print("[error] no J2ME download found on", args.url, file=sys.stderr)
        sys.exit(1)
    print(f"[port] {name}: {len(cands)} J2ME file(s), using {dl[0]} {dl[1]}")

    # 2. download + extract
    data, hdrs = fetch(dl[1], args.url)
    work = Path(tempfile.mkdtemp(prefix="retrojav-", dir="/tmp/opencode"))
    zpath = work / "game.zip"
    zpath.write_bytes(data)
    gsrc = work / "src"
    gsrc.mkdir()
    with zipfile.ZipFile(zpath) as z:
        for info in z.infolist():
            target = (gsrc / info.filename).resolve()
            if not str(target).startswith(str(gsrc.resolve())):
                continue
            if info.is_dir():
                target.mkdir(parents=True, exist_ok=True)
            else:
                target.parent.mkdir(parents=True, exist_ok=True)
                target.write_bytes(z.read(info))
    jar = pick_jar(gsrc)
    if not jar:
        print("[error] no JAR found in zip", file=sys.stderr)
        sys.exit(1)
    jsrc = work / "jar"
    jsrc.mkdir()
    with zipfile.ZipFile(jar) as z:
        for info in z.infolist():
            target = (jsrc / info.filename).resolve()
            if not str(target).startswith(str(jsrc.resolve())):
                continue
            if info.is_dir():
                target.mkdir(parents=True, exist_ok=True)
            else:
                target.parent.mkdir(parents=True, exist_ok=True)
                target.write_bytes(z.read(info))
    props = manifest_props((jsrc / "META-INF/MANIFEST.MF").read_bytes()) if (jsrc / "META-INF/MANIFEST.MF").exists() else {}
    w, h = (args.w, args.h) if args.w and args.h else parse_screen(props)
    midlet = (props.get("MIDlet-1", "").split(",") + ["", "", ""])[2].strip()
    print(f"[port] jar={jar.name} midlet={midlet or '?'} screen={w}x{h} props={len(props)}")

    # 3. screenshot (fallback cover art)
    shot = None
    m = re.search(r'href="(/media/screenshots/[^"]+\.(?:png|jpg|gif))"', page_html)
    if m:
        try:
            shot, _ = fetch("https://www.myabandonware.com" + m.group(1))
        except Exception:
            pass

    # 4. build HTML via toolkit
    out_html = ROOT / "games" / (args.slug + ".html")
    env = os.environ.copy()
    env.update({
        "GAME_SRC": str(jsrc),
        "OUT_HTML": str(out_html),
        "GAME_NAME": name,
        "GAME_TITLE": name,
        "SCREEN_W": str(w),
        "SCREEN_H": str(h),
        "MANIFEST": str(jsrc / "META-INF/MANIFEST.MF"),
    })
    subprocess.run([str(TOOL / "build.sh")], env=env, check=True, cwd=str(TOOL))

    # 5. cover
    cover = ROOT / "covers" / (args.slug + ".png")
    make_cover(jar, shot, cover, name, w, h)
    print(f"[port] cover -> {cover}")

    # 6. catalog entry
    aspect = "3 / 4" if h >= w else "4 / 3"
    entry = {
        "name": name,
        "url": f"games/{args.slug}.html",
        "desc": args.desc,
        "genre": args.genre,
        "res": f"{w}×{h}",
        "aspect": aspect,
        "cover": f"covers/{args.slug}.png",
        "icon": "".join(p[0] for p in name.split()[:2]).upper()[:2],
    }
    js = (
        "  {\n"
        f'    name: {json.dumps(entry["name"])}, url: {json.dumps(entry["url"])},\n'
        f'    desc: {json.dumps(entry["desc"])}, genre: {json.dumps(entry["genre"])},\n'
        f'    res: {json.dumps(entry["res"], ensure_ascii=False)}, aspect: {json.dumps(entry["aspect"])},\n'
        f'    cover: {json.dumps(entry["cover"])}, icon: {json.dumps(entry["icon"])}\n'
        "  }"
    )
    print("[port] catalog entry:\n" + js)
    if args.add_to_catalog:
        app = ROOT / "assets/app.js"
        s = app.read_text(encoding="utf-8")
        idx = s.rindex("];", 0, s.index("/* ---------- helpers"))
        s = s[:idx].rstrip().rstrip(",") + ",\n" + js + "\n" + s[idx:]
        app.write_text(s, encoding="utf-8")
        print("[port] appended to assets/app.js")
    shutil.rmtree(work, ignore_errors=True)


if __name__ == "__main__":
    main()
