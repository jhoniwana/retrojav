#!/usr/bin/env python3
"""Port a J2ME game from MyAbandonware into a single-file HTML for retrojav.

Usage:
  python3 tools/j2me-web-port/port-myabandonware.py \
      https://www.myabandonware.com/game/dig-dug-n \
      --slug dig-dug --genre Arcade --desc "Classic maze chomper, J2ME" \
      --add-to-catalog

What it does:
  1. Fetches the game page (with a cookie session) and finds the J2ME download.
  2. Downloads and extracts the ZIP; accepts a JAR inside or loose classes + MANIFEST/JAD.
  3. Detects screen size (manifest properties, landscape flags, else 240x320).
  4. Calls build.sh to produce games/<slug>.html (TeaVM + MIDP shim).
  5. Generates covers/<slug>.png from the game's own splash/title art or screenshot.
  6. Adds the catalog entry to assets/app.js (with --add-to-catalog).

Also importable: prepare_game(url, slug, args, offline=False) returns the extracted
pack plus manifest metadata, cover hints and catalog metadata.
"""
import argparse
import html as htmllib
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
sys.path.insert(0, str(TOOL))
from envutil import cache_dir
CACHE_DIR = cache_dir()

import threading
_tls = threading.local()


def _get_opener():
    op = getattr(_tls, "opener", None)
    if op is None:
        cj = http.cookiejar.CookieJar()
        op = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(cj))
        op.addheaders = [("User-Agent", UA)]
        _tls.opener = op
    return op


def fetch(url, referer=None):
    req = urllib.request.Request(url, headers={"Referer": referer} if referer else {})
    with _get_opener().open(req, timeout=60) as r:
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
    """Return list of (label, url, english, size_bytes) for J2ME files on a game page."""
    i = page_html.find('id="downloads_j2me"')
    if i < 0:
        return []
    section = page_html[i:i + 120000]
    nxt = re.search(r'id="downloads_[a-z0-9_-]+"', section[10:])
    if nxt:
        section = section[:10 + nxt.start()]
    out = []
    # Every J2ME download lives in a .game-downloads__platform block.
    blocks = re.split(r'<div class="game-downloads__platform ', section)
    for blk in blocks[1:]:
        head = blk[:1500]
        m = re.search(r'href="(/download/[^"]+)"', head)
        if not m:
            continue
        label = re.search(r'platform-title">([^<]*)<', head)
        size = re.search(r'data-file-size="(\d+)"', head)
        eng = bool(re.search(r'/flags/(gb|us)\.svg', blk[:4000]))
        out.append((
            htmllib.unescape(label.group(1).strip()) if label else "J2ME",
            "https://www.myabandonware.com" + m.group(1),
            eng,
            int(size.group(1)) if size else 0,
        ))
    return out


def pick_download(cands):
    if not cands:
        return None
    eng = [c for c in cands if c[2]]
    return (eng or cands)[0]


def parse_screen(props):
    """Detect screen size from manifest/JAD properties. Returns (w, h, is_manifest_hint)."""
    def parse_wh(v):
        parts = re.findall(r"\d{2,4}", v or "")
        if len(parts) >= 2:
            w, h = int(parts[0]), int(parts[1])
            if 100 <= w <= 1024 and 100 <= h <= 1024:
                return w, h
        return None

    for key in (
        "SEMC-Screen-Size", "Nokia-MIDlet-Original-Display-Size",
        "MIDlet-Resolution", "ScreenSize", "X-MIDlet-Screen-Size",
        "MIDlet-Screen-Size", "Original-Display-Size", "Display-Size",
    ):
        if key in props:
            wh = parse_wh(props[key])
            if wh:
                return wh[0], wh[1], True

    # Some jars carry a splash image with exact phone dimensions; leave to default/CLI.
    return 240, 320, False


def screen_hint_from_props(props):
    w, h, known = parse_screen(props)
    orient = (props.get("Nokia-MIDlet-App-Orientation") or "").lower()
    if "landscape" in orient and h > w:
        w, h = h, w
    return w, h, known


def clean_manifest(props, game_name, midlet_fallback=None):
    props = dict(props)
    if not props.get("MIDlet-Name"):
        props["MIDlet-Name"] = game_name
    if not props.get("MIDlet-1"):
        props["MIDlet-1"] = f"{game_name}, , {midlet_fallback or 'GameMIDlet'}"
    return props


def _extract_zip(zbytes, dest):
    with zipfile.ZipFile(io.BytesIO(zbytes)) as z:
        for info in z.infolist():
            # prevent zip-slip
            target = (dest / info.filename).resolve()
            if not str(target).startswith(str(dest.resolve())):
                continue
            if info.is_dir():
                target.mkdir(parents=True, exist_ok=True)
            else:
                target.parent.mkdir(parents=True, exist_ok=True)
                target.write_bytes(z.read(info))


def _find_jar(src: Path):
    jars = sorted(src.rglob("*.jar"), key=lambda p: p.stat().st_size, reverse=True)
    for j in jars:
        try:
            with zipfile.ZipFile(j) as z:
                if "META-INF/MANIFEST.MF" in z.namelist():
                    props = manifest_props(z.read("META-INF/MANIFEST.MF"))
                    if props.get("MIDlet-1") or props.get("MIDlet-Name"):
                        return j
        except Exception:
            continue
    return jars[0] if jars else None


def _find_class_root(src: Path):
    """Find directory holding classes + MANIFEST.MF for loose-class zips."""
    manifests = list(src.rglob("META-INF/MANIFEST.MF"))
    if manifests:
        return manifests[0].parents[1]
    # look for .jad
    jads = list(src.rglob("*.jad"))
    if jads:
        return jads[0].parent
    # directory containing .class files closest to root
    cand = sorted(src.rglob("*.class"), key=lambda p: len(p.parts))
    if cand:
        # climb up to the package root: parent of first component directory
        p = cand[0]
        return p.parent
    return None


def _midlet_from_jad(jad_bytes):
    props = manifest_props(jad_bytes)
    return props


def _guess_midlet_class(root: Path):
    """Fallback: find a class file that references MIDlet and startApp."""
    try:
        for p in sorted(root.rglob("*.class")):
            b = p.read_bytes()
            if b"javax/microedition/midlet/MIDlet" in b and (b"startApp" in b or b"destroyApp" in b):
                # derive binary class name from path relative to root
                rel = p.relative_to(root).with_suffix("")
                return ".".join(rel.parts)
    except Exception:
        pass
    return None


def extract_metadata(page_html, fallback_genre=None):
    """Read JSON-LD VideoGame metadata (developer, publisher, year, genre)."""
    out = {"genre": None, "year": None, "developer": None, "publisher": None}
    for m in re.finditer(r'<script type="application/ld\+json">(.*?)</script>', page_html, re.S):
        try:
            data = json.loads(m.group(1))
        except Exception:
            continue
        if isinstance(data, dict) and data.get("@type") == "VideoGame":
            def first(v):
                if isinstance(v, list):
                    return first(v[0]) if v else ""
                if isinstance(v, dict):
                    return v.get("name", "") or ""
                return str(v or "")
            out["developer"] = first(data.get("author")) or None
            out["publisher"] = first(data.get("publisher")) or None
            out["year"] = str(data.get("datePublished", ""))[:4] or None
            out["genre"] = first(data.get("genre")) or None
            break
    if not out["genre"] and fallback_genre:
        out["genre"] = fallback_genre
    return out


def normalize_genre(g):
    g = (g or "Action").split("/")[0].strip()
    gl = g.lower()
    if "racing" in gl:
        return "Racing"
    if "role-play" in gl or "(rpg)" in gl or gl == "rpg":
        return "RPG"
    if "shoot" in gl:
        return "Shooter"
    if "platform" in gl:
        return "Platformer"
    if "fight" in gl:
        return "Fighting"
    if "puzzle" in gl:
        return "Puzzle"
    if "adventure" in gl:
        return "Adventure"
    if "simulation" in gl:
        return "Simulation"
    if "sport" in gl:
        return "Sports"
    if "strateg" in gl:
        return "Strategy"
    if "arcade" in gl:
        return "Arcade"
    if "action" in gl:
        return "Action"
    return g[:16] if g else "Action"


def prepare_game(url, slug, args, offline=False):
    """Download or reuse cached ZIP, extract it and inspect the game.

    With offline=True no network request is made: the cached
    <cache>/<slug>.download.zip must already exist and catalog metadata comes
    from args (used by rebuild_existing.py).
    """
    CACHE_DIR.mkdir(parents=True, exist_ok=True)
    zpath = CACHE_DIR / f"{slug}.download.zip"
    cached = zpath.exists()
    if offline and not cached:
        raise RuntimeError(f"cached ZIP not found for offline rebuild: {zpath}")

    if offline:
        page_html = ""
        cands = []
        dl = None
        name = args.name or slug
        genre = getattr(args, "genre", None)
        meta_desc = getattr(args, "desc", None) or ""
        year = getattr(args, "year", None)
        pub = getattr(args, "publisher", None)
        dev = getattr(args, "developer", None)
    else:
        page, _ = fetch(url)
        page_html = page.decode("utf-8", "ignore")
        title_m = re.search(r'class="game-intro__title[^"]*"[^>]*>\s*([^<]+)', page_html)
        if not title_m:
            title_m = re.search(r"<h1[^>]*>\s*([^<]+)", page_html)
        raw_name = title_m.group(1).strip() if title_m else slug
        name = args.name or re.sub(r"\s+", " ", htmllib.unescape(raw_name)).strip()

        # light metadata for the catalog (genre / description / year)
        genre = None
        for m in re.finditer(r'href="/browse/genre/[^"]*/"[^>]*>([^<]+)</a>', page_html):
            genre = htmllib.unescape(m.group(1)).strip()
            if genre and genre.lower() not in ("genres", "genre"):
                break
        meta_desc = ""
        dm = re.search(r'<meta name="description" content="([^"]+)"', page_html)
        if dm:
            meta_desc = htmllib.unescape(dm.group(1)).strip()
        year = None
        ym = re.search(r'(\d{4}), the year .*? was released', meta_desc)
        if ym:
            year = ym.group(1)
        pub = None
        pm = re.search(r'Published by ([^.,]+)', meta_desc)
        if pm:
            pub = pm.group(1).strip()
        ld = extract_metadata(page_html, genre)
        if ld.get("genre"):
            genre = ld["genre"]
        if ld.get("year"):
            year = ld["year"]
        if ld.get("publisher"):
            pub = ld["publisher"]
        dev = ld.get("developer")

        cands = j2me_downloads(page_html)
        dl = pick_download(cands)
        if not dl:
            raise RuntimeError("no J2ME download found")

    if cached and (offline or os.environ.get("RETROJAV_REUSE_CACHE") == "1"):
        data = zpath.read_bytes()
    else:
        data, _ = fetch(dl[1], url)
        zpath.write_bytes(data)
    work = Path(tempfile.mkdtemp(prefix=f"retrojav-{slug}-", dir=str(CACHE_DIR)))
    extracted = work / "zip"
    extracted.mkdir()
    try:
        _extract_zip(data, extracted)
    except zipfile.BadZipFile:
        # sometimes the download is a raw JAR/class file
        (extracted / "game.jar").write_bytes(data)

    jar = _find_jar(extracted)
    manifest_path = None
    if jar:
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
        manifest_path = jsrc / "META-INF" / "MANIFEST.MF"
        props = manifest_props(manifest_path.read_bytes()) if manifest_path.exists() else {}
    else:
        root = _find_class_root(extracted)
        if root is None:
            raise RuntimeError("no JAR or class files found in zip")
        jsrc = root
        # ensure a manifest exists for build.sh / Cfg
        manifests = list(jsrc.rglob("META-INF/MANIFEST.MF"))
        jads = list(jsrc.rglob("*.jad"))
        props = {}
        if manifests:
            manifest_path = manifests[0]
            props = manifest_props(manifest_path.read_bytes())
        elif jads:
            props = _midlet_from_jad(jads[0].read_bytes())
            manifest_path = work / "MANIFEST.MF"
            manifest_path.write_text(
                "Manifest-Version: 1.0\n"
                f"MIDlet-Name: {props.get('MIDlet-Name', name)}\n"
                f"MIDlet-1: {props.get('MIDlet-1', '')}\n",
                encoding="utf-8")
            # build.sh reads MANIFEST env; jsrc doesn't need the file inside
        else:
            mid = _guess_midlet_class(jsrc)
            if not mid:
                raise RuntimeError("no manifest/JAD and no MIDlet class found")
            props = {"MIDlet-Name": name, "MIDlet-1": f"{name}, , {mid}"}
            manifest_path = work / "MANIFEST.MF"
            manifest_path.write_text(
                "Manifest-Version: 1.0\n"
                f"MIDlet-Name: {name}\n"
                f"MIDlet-1: {name}, , {mid}\n",
                encoding="utf-8")

    guessed_midlet = None
    m1_parts = [x.strip() for x in props.get("MIDlet-1", "").split(",")]
    if len(m1_parts) < 3 or not m1_parts[2]:
        guessed_midlet = _guess_midlet_class(jsrc)
    props = clean_manifest(props, name, guessed_midlet)
    # write a synthetic manifest with MIDlet-1 so Cfg sees the guessed class
    if guessed_midlet and manifest_path:
        try:
            txt = Path(manifest_path).read_text(encoding="latin1", errors="ignore")
        except Exception:
            txt = ""
        if "MIDlet-1:" not in txt:
            txt = txt.rstrip() + f"\nMIDlet-1: {name}, , {guessed_midlet}\n"
            try:
                Path(manifest_path).write_text(txt, encoding="latin1")
            except Exception:
                pass
    hint_w, hint_h, _ = screen_hint_from_props(props)
    if args.w and args.h:
        w, h = args.w, args.h
    else:
        w, h = hint_w, hint_h
    midlet = (props.get("MIDlet-1", "").split(",") + ["", "", ""])[2].strip()
    if not midlet or midlet == "Main" and guessed_midlet:
        midlet = guessed_midlet or midlet or "GameMIDlet"

    # screenshot fallback for cover (online port only)
    shot = None
    if page_html:
        m = re.search(r'href="(/media/screenshots/[^"]+\.(?:png|jpg|gif))"', page_html)
        if m:
            try:
                shot, _ = fetch("https://www.myabandonware.com" + m.group(1))
            except Exception:
                pass

    return {
        "url": url, "slug": slug, "name": name, "downloads": cands, "dl": dl,
        "zip_path": zpath, "work": work, "jsrc": jsrc, "jar": jar,
        "manifest": manifest_path, "props": props, "midlet": midlet,
        "w": w, "h": h, "screen_known": bool(args.w and args.h),
        "screenshot": shot,
        "meta_genre": genre,
        "meta_desc": meta_desc,
        "meta_year": year,
        "meta_publisher": pub,
        "meta_developer": dev,
    }


def images_from_game(pack):
    """Return [(name, bytes)] for image resources inside jar or class-dir."""
    out = []
    try:
        if pack["jar"]:
            with zipfile.ZipFile(pack["jar"]) as z:
                for n in z.namelist():
                    if n.lower().endswith((".png", ".jpg", ".jpeg", ".gif", ".bmp")):
                        out.append((n, z.read(n)))
        else:
            root = Path(pack["jsrc"])
            for p in root.rglob("*"):
                if p.is_file() and p.suffix.lower() in (".png", ".jpg", ".jpeg", ".gif", ".bmp"):
                    out.append((str(p.relative_to(root)), p.read_bytes()))
    except Exception:
        pass
    return out


COVER_PALETTES = (
    ((34, 195, 255), (10, 107, 189)),
    ((255, 106, 213), (194, 24, 159)),
    ((157, 255, 87), (63, 122, 0)),
    ((255, 210, 61), (255, 138, 0)),
    ((147, 210, 255), (90, 76, 207)),
    ((189, 196, 255), (76, 58, 160)),
    ((255, 214, 236), (180, 70, 150)),
    ((126, 240, 255), (0, 114, 189)),
)


def _cover_font(size):
    from PIL import ImageFont
    for path in ("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
                 "/usr/share/fonts/truetype/liberation/LiberationSans-Bold.ttf"):
        try:
            return ImageFont.truetype(path, size)
        except Exception:
            pass
    return ImageFont.load_default()


def _cover_font_small(size):
    from PIL import ImageFont
    for path in ("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
                 "/usr/share/fonts/truetype/liberation/LiberationSans-Regular.ttf"):
        try:
            return ImageFont.truetype(path, size)
        except Exception:
            pass
    return ImageFont.load_default()


def _fit_cover_title(draw, text, maxw, cw):
    """Pick the largest font size that keeps the full title in <=2-3 lines."""
    for size in range(23, 12, -1):
        font = _cover_font(size)
        words, lines, cur = text.split(), [], ""
        for word in words:
            test = (cur + " " + word).strip()
            if draw.textlength(test, font=font) > maxw and cur:
                lines.append(cur)
                cur = word
            else:
                cur = test
        if cur:
            lines.append(cur)
        max_lines = 2 if size >= 18 else 3
        if len(lines) <= max_lines and all(draw.textlength(l, font=font) <= maxw for l in lines):
            return font, lines
    # safety fallback for an exceptionally long unbroken word
    font = _cover_font(12)
    return font, [text]


def _cover_art_candidate(name, im):
    """Score a game resource as cover artwork; return 0 to reject."""
    n = name.replace("\\", "/").lower()
    base = n.rsplit("/", 1)[-1]
    if im.width < 160 or im.height < 100:
        return 0
    ar = im.width / float(im.height)
    if ar < 0.35 or ar > 3.0:
        return 0
    score = 0.0
    if re.search(r"(?:^|[/_.-])(title|splash|cover|intro|start|box|front)(?:[/_.-]|$)", base):
        score += 10
    elif re.search(r"(?:^|[/_.-])(menu|logo)(?:[/_.-]|$)", base):
        score += 2
    if re.search(r"(?:^|[/_.-])(icon|tile|tiles|sprite|sprites|sheet|font|flag|button|btn|cursor|pointer|hud|mini|small)(?:[/_.-]|$)", base):
        score -= 12
    if re.search(r"(?:^|[/_.-])(background|bg)(?:[/_.-]|$)", base):
        score -= 0.5
    area = im.width * im.height / (240.0 * 320.0)
    score += min(4.0, area * 2.0)
    return score


def _fallback_cover_base(name, icon):
    """Clean pastel brand cover when a game has no usable screenshot/art."""
    import hashlib
    from PIL import Image, ImageDraw
    w, h = 360, 480
    digest = hashlib.md5(name.encode("utf-8")).digest()
    (c1, c2) = COVER_PALETTES[digest[0] % len(COVER_PALETTES)]
    img = Image.new("RGB", (w, h), c2)
    d = ImageDraw.Draw(img, "RGBA")
    # vertical gradient with soft corner light
    for y in range(h):
        t = y / float(h - 1)
        col = tuple(int(c1[i] * (1 - t) + c2[i] * t) for i in range(3))
        d.line([(0, y), (w, y)], fill=col)
    d.ellipse((-60, -80, 230, 210), fill=(255, 255, 255, 42))
    d.ellipse((220, 240, 430, 450), fill=(255, 255, 255, 26))
    for yy in range(16, 330, 28):
        for xx in range(14, w, 28):
            d.ellipse((xx, yy, xx + 3, yy + 3), fill=(255, 255, 255, 50))
    # monogram tile
    tile = 150
    tx, ty = (w - tile) // 2, 92
    d.rounded_rectangle((tx - 8, ty - 8, tx + tile + 8, ty + tile + 8), radius=36, fill=(255, 255, 255, 210))
    d.rounded_rectangle((tx, ty, tx + tile, ty + tile), radius=30, fill=(12, 20, 54, 255))
    mono = (icon or "J2")[:2].upper()
    f = _cover_font(66)
    tw = d.textlength(mono, font=f)
    d.text((tx + (tile - tw) / 2, ty + 38), mono, font=f, fill=(255, 255, 255, 255))
    d.text((18, 24), "retrojav  ·  J2ME", font=_cover_font_small(15), fill=(255, 255, 255, 235))
    return img


def make_cover(pack, out_path):
    """Generate a 360x480 cover without cropping the source art.

    Layout: blurred background + full contained art/screenshot in the top area,
    dark navy title band with auto-fitted full game name. Games without usable
    art get a clean pastel monogram cover instead of a blank image.
    """
    from PIL import Image, ImageDraw, ImageEnhance, ImageFilter, ImageOps

    def img_from_bytes(data):
        try:
            return Image.open(io.BytesIO(data)).convert("RGBA")
        except Exception:
            return None

    def contain(im, max_w, max_h):
        scale = min(max_w / float(im.width), max_h / float(im.height))
        nw, nh = max(1, int(round(im.width * scale))), max(1, int(round(im.height * scale)))
        resample = Image.NEAREST if max(im.width, im.height) <= 320 else Image.LANCZOS
        return im.resize((nw, nh), resample)

    def cover_crop(im, tw, th):
        scale = max(tw / float(im.width), th / float(im.height))
        nw, nh = max(1, int(round(im.width * scale))), max(1, int(round(im.height * scale)))
        big = im.resize((nw, nh), Image.LANCZOS)
        left, top = (nw - tw) // 2, (nh - th) // 2
        return big.crop((left, top, left + tw, top + th))

    name = pack["name"]
    w, h = pack["w"], pack["h"]
    cw, ch = 360, 480
    band_y = int(ch * 0.72)
    art_h = band_y

    images = []
    for n, data in images_from_game(pack):
        im = img_from_bytes(data)
        if im is not None:
            images.append((n, data, im))

    # 1) MyAbandonware's gameplay/title screenshot (best representative art);
    # 2) strong title/splash/menu resource; 3) reasonable other resource;
    # 4) clean brand fallback instead of a blank or random sprite-sheet cover.
    scored = sorted(((_cover_art_candidate(n, im), n, data, im) for n, data, im in images),
                    key=lambda x: (-x[0], -len(x[2])))
    art = None
    if pack.get("screenshot"):
        shot = img_from_bytes(pack["screenshot"])
        if shot is not None and shot.width >= 100 and shot.height >= 80:
            art = shot
    if art is None and scored and scored[0][0] >= 6.0:
        art = scored[0][3]
    if art is None and scored and scored[0][0] > 0:
        art = scored[0][3]

    if art is None:
        canvas = _fallback_cover_base(name, _icon(name))
    else:
        bg = ImageEnhance.Brightness(cover_crop(art.convert("RGB"), cw, art_h)).enhance(0.55)
        bg = bg.filter(ImageFilter.GaussianBlur(16))
        canvas = Image.new("RGB", (cw, ch), (13, 22, 58))
        canvas.paste(bg.convert("RGB"), (0, 0))
        fg = contain(art, cw - 12, art_h - 10)
        # soft drop shadow behind contained art
        shadow = Image.new("RGBA", (cw, art_h), (0, 0, 0, 0))
        sd = ImageDraw.Draw(shadow)
        px, py = (cw - fg.width) // 2, (art_h - fg.height) // 2
        sd.rounded_rectangle((px + 4, py + 7, px + fg.width + 4, py + fg.height + 7),
                             radius=10, fill=(0, 0, 0, 115))
        shadow = shadow.filter(ImageFilter.GaussianBlur(9))
        overlay = Image.new("RGBA", (cw, ch), (0, 0, 0, 0))
        overlay.paste(shadow, (0, 0))
        canvas = Image.alpha_composite(canvas.convert("RGBA"), overlay).convert("RGB")
        mask = fg.getchannel("A") if fg.mode == "RGBA" else None
        canvas.paste(fg.convert("RGB"), (px, py), mask)

    # title band
    d = ImageDraw.Draw(canvas)
    d.rectangle((0, band_y, cw, ch), fill=(13, 22, 58))
    d.rectangle((0, band_y, cw, band_y + 4), fill=(34, 211, 255))
    # subtle bottom gradient in the band
    for i in range(42):
        a = int(255 * (i / 42.0))
        y = ch - 42 + i
        d.line([(0, y), (cw, y)], fill=(9, 15, 42))
    title_font, lines = _fit_cover_title(d, name, cw - 28, cw)
    ty = band_y + 15
    for line in lines:
        d.text((14, ty), line, font=title_font, fill=(255, 255, 255))
        ty += int(title_font.size * 1.28) if hasattr(title_font, "size") else 26
    d.text((14, ch - 25), f"retrojav  ·  J2ME  {w}×{h}",
           font=_cover_font_small(14), fill=(130, 220, 255))

    out_path = Path(out_path)
    out_path.parent.mkdir(parents=True, exist_ok=True)
    canvas.save(out_path, optimize=True)
    return out_path

def build_game(pack, out_html=None, tool_dir=TOOL, timeout=300):
    """Run build.sh and return stdout+stderr text (raises on failure/timeout)."""
    out_html = Path(out_html) if out_html else ROOT / "games" / (pack["slug"] + ".html")
    env = os.environ.copy()
    env.update({
        "GAME_SRC": str(pack["jsrc"]),
        "OUT_HTML": str(out_html),
        "GAME_NAME": pack["name"],
        "GAME_TITLE": pack["name"],
        "SCREEN_W": str(pack["w"]),
        "SCREEN_H": str(pack["h"]),
        "MANIFEST": str(pack["manifest"]),
        "MIDLET_CLASS": pack["midlet"],
    })
    import signal
    proc = subprocess.Popen([str(Path(tool_dir) / "build.sh")], env=env,
                            cwd=str(tool_dir), stdout=subprocess.PIPE,
                            stderr=subprocess.STDOUT, text=True,
                            start_new_session=True)
    try:
        out, _ = proc.communicate(timeout=timeout)
    except subprocess.TimeoutExpired:
        try:
            os.killpg(os.getpgid(proc.pid), signal.SIGKILL)
        except Exception:
            pass
        proc.communicate()
        raise RuntimeError(f"build.sh timed out after {timeout}s")
    log = out or ""
    if proc.returncode != 0:
        raise RuntimeError(f"build.sh failed (rc={proc.returncode})\n" + log[-3000:])
    return log


def _aspect(w, h):
    import math
    g = math.gcd(w, h) or 1
    return f"{w // g} / {h // g}"


def _icon(name):
    words = [w for w in re.split(r"[^A-Za-z0-9]+", name) if w]
    if not words:
        return "JV"
    if len(words) == 1:
        w = words[0]
        return (w[:2] if len(w) >= 2 else w + "J").upper()
    return (words[0][0] + words[1][0]).upper()


def catalog_entry(pack, desc=None, genre=None, controls=None, icon=None):
    if desc is None:
        g0 = (pack.get("meta_genre") or "Arcade")
        gshort = re.split(r"\s*/\s*", g0)[0].strip() or "Arcade"
        if pack.get("meta_publisher"):
            desc = f"{gshort} game by {pack['meta_publisher']}"
        else:
            desc = f"{gshort} J2ME game"
        if len(desc) > 64:
            desc = desc[:61].rstrip() + "..."
    if genre is None:
        genre = normalize_genre(pack.get("meta_genre") or "Action")
    if len(genre) > 16:
        genre = "Action"
    if controls is None:
        controls = "<b>Mobile:</b> on-screen keypad — D-pad + FIRE<br><b>Keyboard:</b> arrows / WASD · Enter"
    entry = {
        "name": pack["name"],
        "url": f"games/{pack['slug']}.html",
        "desc": desc,
        "genre": genre,
        "res": f"{pack['w']}×{pack['h']}",
        "aspect": _aspect(pack["w"], pack["h"]),
        "cover": f"covers/{pack['slug']}.png",
        "icon": icon or _icon(pack["name"]),
        "year": pack.get("meta_year"),
        "developer": pack.get("meta_developer"),
        "publisher": pack.get("meta_publisher"),
        "source": pack.get("url"),
        "controls": controls,
    }
    for k in ("year", "developer", "publisher", "source"):
        if not entry.get(k):
            entry.pop(k, None)
    return entry


def catalog_entry_js(entry):
    js = (
        "  {\n"
        f'    name: {json.dumps(entry["name"], ensure_ascii=False)}, url: SITE + {json.dumps(entry["url"])},\n'
        f'    desc: {json.dumps(entry["desc"], ensure_ascii=False)}, genre: {json.dumps(entry["genre"], ensure_ascii=False)},\n'
        f'    res: {json.dumps(entry["res"], ensure_ascii=False)}, aspect: {json.dumps(entry["aspect"])},\n'
        f'    cover: {json.dumps(entry["cover"])}, icon: {json.dumps(entry["icon"])},\n'
        + "".join(
            f'    {k}: {json.dumps(entry[k], ensure_ascii=False)},\n'
            for k in ("year", "developer", "publisher", "source") if entry.get(k)
        ) +
        f'    controls: {json.dumps(entry["controls"], ensure_ascii=False)}\n'
        "  }"
    )
    return js


def append_to_catalog(entry):
    slug = entry.get("slug") or entry["url"].rsplit("/", 1)[-1].rsplit(".", 1)[0]
    app = ROOT / "assets/app.js"
    s = app.read_text(encoding="utf-8")
    if f'games/{slug}.html' in s:
        return False
    idx = s.rindex("];", 0, s.index("/* ---------- helpers"))
    js = catalog_entry_js(entry)
    s = s[:idx].rstrip().rstrip(",") + ",\n" + js + "\n" + s[idx:]
    app.write_text(s, encoding="utf-8")
    return True


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("url", help="MyAbandonware game page URL")
    ap.add_argument("--slug", required=True, help="File slug (games/<slug>.html)")
    ap.add_argument("--name", help="Display name (default: page title)")
    ap.add_argument("--genre", default=None)
    ap.add_argument("--desc", default=None)
    ap.add_argument("--controls", default=None)
    ap.add_argument("--w", type=int, default=0)
    ap.add_argument("--h", type=int, default=0)
    ap.add_argument("--add-to-catalog", action="store_true")
    ap.add_argument("--no-build", action="store_true")
    args = ap.parse_args()

    pack = prepare_game(args.url, args.slug, args)
    print(f"[port] {pack['name']}: {len(pack['downloads'])} J2ME file(s), using {pack['dl'][1]}")
    print(f"[port] midlet={pack['midlet']} screen={pack['w']}x{pack['h']} props={len(pack['props'])}")
    if args.no_build:
        # keep work dir for inspection
        print("[port] work dir:", pack["work"])
        print(json.dumps(catalog_entry(pack, desc=args.desc, genre=args.genre, controls=args.controls), ensure_ascii=False))
        return
    out_html = ROOT / "games" / (args.slug + ".html")
    log = build_game(pack, out_html)
    print("\n".join(log.strip().splitlines()[-6:]))
    make_cover(pack, ROOT / "covers" / (args.slug + ".png"))
    print(f"[port] cover -> covers/{args.slug}.png")
    entry = catalog_entry(pack, desc=args.desc, genre=args.genre, controls=args.controls)
    entry["slug"] = args.slug
    if args.add_to_catalog:
        append_to_catalog(entry)
        print("[port] added to assets/app.js")
    print("[port] catalog entry:\n" + catalog_entry_js(entry))
    shutil.rmtree(pack["work"], ignore_errors=True)


if __name__ == "__main__":
    main()
