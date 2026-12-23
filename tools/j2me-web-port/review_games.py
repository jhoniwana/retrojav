#!/usr/bin/env python3
"""Visual review of built game HTMLs: captures the game canvas, flags blank or
erroring screens, and builds contact sheets for manual inspection.

Usage: python3 tools/j2me-web-port/review_games.py [games/*.html ...]
Outputs screenshots + review_report.json + review_sheet_*.png in
$RETROJAV_REVIEW_OUT (default: <RETROJAV_PORT_CACHE>/review, i.e.
~/.cache/retrojav-port/review).
"""
import base64
import io
import json
import os
import sys
import time
from pathlib import Path
from urllib.parse import quote

from playwright.sync_api import sync_playwright

ROOT = Path(__file__).resolve().parents[2]
TOOL = Path(__file__).resolve().parent
sys.path.insert(0, str(TOOL))
from envutil import cache_dir, chrome_path
OUT = Path(os.environ.get("RETROJAV_REVIEW_OUT", str(cache_dir() / "review")))
CHROME = chrome_path()


def capture(browser, html_path: Path, slug: str):
    url = "file://" + quote(str(html_path.resolve())) + "?booted=1"
    own = None
    if browser is None:
        p = sync_playwright().start()
        launch_kwargs = dict(
            args=["--no-sandbox", "--disable-gpu", "--disable-dev-shm-usage",
                  "--autoplay-policy=no-user-gesture-required"])
        if CHROME:
            launch_kwargs["executable_path"] = CHROME
        own = (p, p.chromium.launch(**launch_kwargs))
        browser = own[1]
    page = browser.new_page(viewport={"width": 700, "height": 760})
    errors = []
    logs = []
    page.on("pageerror", lambda e: errors.append("PAGEERROR: " + str(e)[:200]))
    page.on("console", lambda m: (errors.append("CONSOLE: " + m.text[:200]) if m.type == "error" else logs.append(m.text[:120])))
    rec = {"slug": slug, "ok": False, "errors": errors}
    try:
        page.goto(url, wait_until="load", timeout=25000)
        page.wait_for_timeout(3000)
        for _ in range(3):
            try:
                page.keyboard.press("Enter")
                page.wait_for_timeout(1300)
            except Exception:
                break
        state = page.evaluate("""() => {
          const c = document.getElementById('screen');
          if (!c) return {canvas:false};
          const ctx = c.getContext('2d');
          const d = ctx.getImageData(0, 0, c.width, c.height).data;
          let colors = new Set(), nonblack = 0, white = 0;
          for (let i = 0; i < d.length; i += 16) {
            const k = (d[i] << 16) | (d[i+1] << 8) | d[i+2];
            colors.add(k);
            if (d[i] + d[i+1] + d[i+2] > 20) nonblack++;
            if (d[i] + d[i+1] + d[i+2] > 720) white++;
          }
          const err = document.getElementById('error-overlay');
          return {
            canvas: true, w: c.width, h: c.height,
            colors: colors.size, nonblack, white,
            bootVisible: document.getElementById('start-overlay') &&
              getComputedStyle(document.getElementById('start-overlay')).display !== 'none',
            errorOverlay: err && getComputedStyle(err).display !== 'none',
            errorMsg: document.getElementById('error-msg') ? document.getElementById('error-msg').textContent : '',
            dataUrl: c.toDataURL('image/png')
          };
        }""")
        data_url = state.pop("dataUrl", None)
        if data_url and "," in data_url:
            png = base64.b64decode(data_url.split(",", 1)[1])
            (OUT / f"{slug}.png").write_bytes(png)
        rec.update(state)
        total = max(1, state.get("w", 1) * state.get("h", 1) // 4)
        rec["nonblackPct"] = round(100.0 * state.get("nonblack", 0) / total, 1)
        rec["errors"] = errors[:8]
        ok = (state.get("canvas") and state.get("colors", 0) > 3
              and state.get("nonblack", 0) > 30
              and not state.get("errorOverlay") and not state.get("bootVisible"))
        rec["ok"] = bool(ok)
        rec["bad"] = not ok or state.get("colors", 0) <= 4 or rec["nonblackPct"] < 2.0
    except Exception as e:
        rec["errors"].append("EXCEPTION: " + str(e)[:240])
        rec["bad"] = True
    try:
        page.close()
    except Exception:
        pass
    if own is not None:
        try:
            own[1].close()
            own[0].stop()
        except Exception:
            pass
    return rec


def contact_sheets(recs):
    from PIL import Image, ImageDraw, ImageFont
    try:
        font = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 14)
    except Exception:
        font = ImageFont.load_default()
    cell_w, cell_h = 240, 300
    cols = 5
    per_sheet = 25
    sheets = []
    for si in range(0, len(recs), per_sheet):
        chunk = recs[si:si + per_sheet]
        rows = (len(chunk) + cols - 1) // cols
        sheet = Image.new("RGB", (cols * cell_w, rows * cell_h), (24, 28, 48))
        d = ImageDraw.Draw(sheet)
        for i, r in enumerate(chunk):
            x = (i % cols) * cell_w
            y = (i // cols) * cell_h
            img_path = OUT / f"{r['slug']}.png"
            if img_path.exists():
                try:
                    im = Image.open(img_path).convert("RGB")
                    im.thumbnail((cell_w - 16, cell_h - 48))
                    sheet.paste(im, (x + (cell_w - im.width) // 2, y + 8))
                except Exception:
                    pass
            label = r["slug"][:30]
            color = (255, 120, 150) if r.get("bad") else (190, 255, 220)
            d.text((x + 6, y + cell_h - 38), label, font=font, fill=color)
            meta = f"{r.get('w','?')}x{r.get('h','?')}  c={r.get('colors','?')}  nb={r.get('nonblackPct','?')}%"
            d.text((x + 6, y + cell_h - 20), meta, font=font, fill=(180, 190, 220))
        out = OUT / f"review_sheet_{si // per_sheet + 1}.png"
        sheet.save(out)
        sheets.append(str(out))
    return sheets


def main():
    import subprocess, signal
    OUT.mkdir(parents=True, exist_ok=True)
    args = sys.argv[1:]
    if args and args[0] == "--one":
        f = Path(args[1])
        rec = capture(None, f, f.stem)
        Path(args[2]).write_text(json.dumps(rec), encoding="utf-8")
        return
    if args:
        files = [Path(a) for a in args]
    else:
        files = sorted((ROOT / "games").glob("*.html"))
    t0 = time.time()

    def run_one(f):
        slug = f.stem
        tmp = OUT / f".{slug}.result.json"
        tmp.unlink(missing_ok=True)
        t = time.time()
        proc = subprocess.Popen([sys.executable, __file__, "--one", str(f), str(tmp)],
                                stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL,
                                start_new_session=True)
        try:
            proc.wait(timeout=27)
            rec = json.loads(tmp.read_text()) if tmp.exists() else {"slug": slug, "bad": True, "errors": ["no result"]}
        except subprocess.TimeoutExpired:
            try:
                os.killpg(os.getpgid(proc.pid), signal.SIGKILL)
            except Exception:
                pass
            proc.wait()
            rec = {"slug": slug, "bad": True, "ok": False, "errors": ["TIMEOUT (game froze or blocked)"]}
        return rec, time.time() - t

    import concurrent.futures
    recs = []
    with concurrent.futures.ThreadPoolExecutor(max_workers=3) as ex:
        futs = [ex.submit(run_one, f) for f in files]
        for fut in futs:
            rec, dt = fut.result()
            recs.append(rec)
            slug = rec.get("slug", "?")
            print(f"{'BAD ' if rec.get('bad') else 'OK  '} {slug:42s} {rec.get('w','?')}x{rec.get('h','?')} "
                  f"colors={rec.get('colors','?')} nonblack={rec.get('nonblackPct','?')}% "
                  f"({dt:.1f}s) {rec.get('errors', [])[:1]}", flush=True)
    (OUT / "review_report.json").write_text(json.dumps(recs, indent=1), encoding="utf-8")
    sheets = contact_sheets(recs)
    print(f"done {len(recs)} games in {time.time()-t0:.1f}s; sheets: {', '.join(sheets)}")
    print("flagged:", [r["slug"] for r in recs if r.get("bad")])


if __name__ == "__main__":
    main()
