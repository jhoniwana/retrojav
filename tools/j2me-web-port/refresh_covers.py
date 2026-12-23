#!/usr/bin/env python3
"""Regenerate catalog cover art (360x480) for games with cached source archives.

Online mode (default) re-fetches the MyAbandonware page (with ZIP cache reuse)
so the current gameplay/title screenshot can be used; --offline only uses the
cached ZIP resources. Existing covers are backed up under the cache directory
and replaced atomically only after a successful 360x480 PNG is generated.
Local-source covers (collider-4d, armadillo-gold-rush) are left untouched.

Usage:
  python3 tools/j2me-web-port/refresh_covers.py [--workers 2] [--only slug,...] [--offline]
"""
import argparse
import concurrent.futures
import importlib.util
import json
import os
import re
import shutil
import subprocess
import sys
from pathlib import Path

TOOL = Path(__file__).resolve().parent
ROOT = TOOL.parents[1]
sys.path.insert(0, str(TOOL))
from envutil import cache_dir

CACHE = cache_dir()
spec = importlib.util.spec_from_file_location("port_maw", str(TOOL / "port-myabandonware.py"))
port_maw = importlib.util.module_from_spec(spec)
spec.loader.exec_module(port_maw)


def load_games():
    code = r'''
const fs=require("fs"); const src=fs.readFileSync(process.argv[1],"utf8");
const i=src.indexOf("const GAMES = ["); const j=src.indexOf("\n];", i);
const SITE=""; const GAMES=eval(src.slice(i,j+3)+"; GAMES");
process.stdout.write(JSON.stringify(GAMES));
'''
    r = subprocess.run(["node", "-e", code, str(ROOT / "assets/app.js")],
                       capture_output=True, text=True, check=True)
    return json.loads(r.stdout)


class Args:
    def __init__(self, entry, w, h):
        self.name = entry["name"]
        self.genre = entry.get("genre")
        self.desc = entry.get("desc")
        self.controls = entry.get("controls")
        self.w = w
        self.h = h


def refresh_one(entry, offline):
    slug = re.search(r"games/([a-z0-9-]+)\.html", entry["url"]).group(1)
    src = entry.get("source")
    if not src:
        return slug, False, "no source URL"
    w, h = [int(x) for x in entry["res"].replace("×", "x").replace("x", "x").split("x")]
    log = CACHE / "cover_logs" / f"{slug}.log"
    log.parent.mkdir(parents=True, exist_ok=True)

    def wlog(msg):
        log.write_text((msg or "")[-4000:] + "\n", encoding="utf-8")

    work = None
    try:
        os.environ["RETROJAV_REUSE_CACHE"] = "1"
        pack = port_maw.prepare_game(src, slug, Args(entry, w, h), offline=offline)
        work = pack["work"]
        tmp_out = CACHE / "refresh_out" / f"{slug}.png"
        tmp_out.parent.mkdir(parents=True, exist_ok=True)
        port_maw.make_cover(pack, tmp_out)
        from PIL import Image
        with Image.open(tmp_out) as im:
            if im.size != (360, 480):
                raise RuntimeError(f"unexpected cover size {im.size}")
        backup = CACHE / "cover_backup" / f"{slug}.png"
        backup.parent.mkdir(parents=True, exist_ok=True)
        live = ROOT / "covers" / f"{slug}.png"
        if live.exists() and not backup.exists():
            shutil.copy2(live, backup)
        shutil.copy2(tmp_out, live)
        wlog(f"OK {slug} screenshot={'yes' if pack.get('screenshot') else 'no'}")
        return slug, True, f"{pack['name']}"
    except Exception as e:
        msg = str(e).replace("\n", " ")[:160]
        wlog("FAIL " + msg)
        return slug, False, msg
    finally:
        if work:
            shutil.rmtree(work, ignore_errors=True)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--workers", type=int, default=2)
    ap.add_argument("--only", default="")
    ap.add_argument("--offline", action="store_true")
    args = ap.parse_args()
    entries = []
    for entry in load_games():
        slug = re.search(r"games/([a-z0-9-]+)\.html", entry["url"]).group(1)
        if slug in ("collider-4d", "armadillo-gold-rush") or not entry.get("source"):
            continue
        if args.only and slug not in args.only.split(","):
            continue
        entries.append(entry)
    ok = fail = 0
    with concurrent.futures.ThreadPoolExecutor(max_workers=max(1, args.workers)) as ex:
        futs = [ex.submit(refresh_one, e, args.offline) for e in entries]
        for fut in concurrent.futures.as_completed(futs):
            slug, good, info = fut.result()
            ok += int(good)
            fail += int(not good)
            print(f"[cover] {'OK  ' if good else 'FAIL'} {slug:42s} {info}", flush=True)
    print(f"[cover] done ok={ok} fail={fail}", flush=True)
    return 0 if fail == 0 else 1


if __name__ == "__main__":
    raise SystemExit(main())
