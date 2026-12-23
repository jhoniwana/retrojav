#!/usr/bin/env python3
"""Rebuild every existing catalog game with the current shim/shell/boot.js.

Uses the cached MyAbandonware ZIPs in RETROJAV_PORT_CACHE (~/.cache/retrojav-port
by default) completely offline, builds in isolated worker copies of the
toolkit, smoke-tests the result and only then atomically replaces
games/<slug>.html (restoring the old file on failure). Catalog entries and
covers are left untouched. Local-source ports (collider-4d, armadillo-gold-rush)
are skipped; rebuild those separately when their source JARs change.
"""
import argparse, concurrent.futures, html, importlib.util, json, os, re, shutil, signal, subprocess, sys, time
from pathlib import Path

TOOL = Path(__file__).resolve().parent
ROOT = TOOL.parents[1]
sys.path.insert(0, str(TOOL))
from envutil import cache_dir
CACHE = cache_dir()

spec = importlib.util.spec_from_file_location("port_maw", str(TOOL / "port-myabandonware.py"))
port_maw = importlib.util.module_from_spec(spec); spec.loader.exec_module(port_maw)

def load_games():
    code = r'''
const fs=require("fs"); const src=fs.readFileSync(process.argv[1],"utf8");
const i=src.indexOf("const GAMES = ["); const j=src.indexOf("\n];", i);
const SITE=""; const GAMES=eval(src.slice(i,j+3)+"; GAMES");
process.stdout.write(JSON.stringify(GAMES));
'''
    r = subprocess.run(["node", "-e", code, str(ROOT / "assets/app.js")], capture_output=True, text=True, check=True)
    return json.loads(r.stdout)

def make_worker(idx):
    wroot = CACHE / "rebuild_workers" / f"w{idx}"
    if wroot.exists(): shutil.rmtree(wroot)
    wtool = wroot / "tools" / "j2me-web-port"
    wtool.mkdir(parents=True)
    ignore = shutil.ignore_patterns("build", "target", "teavm-out", "libs", "__pycache__", "*.pyc")
    for item in ("build.sh", "assemble.py", "gen_stubs.py", "pom.xml", "shell.template.html"):
        shutil.copy2(TOOL / item, wtool / item)
    for d in ("glue", "patcher", "shim"):
        shutil.copytree(TOOL / d, wtool / d, ignore=ignore)
    os.symlink(TOOL / "libs", wtool / "libs")
    os.symlink(ROOT / "assets", wroot / "assets")
    return wtool

def run_timeout(cmd, timeout, **kw):
    p = subprocess.Popen(cmd, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, start_new_session=True, **kw)
    try:
        out, _ = p.communicate(timeout=timeout); return p.returncode, out or ""
    except subprocess.TimeoutExpired:
        try: os.killpg(os.getpgid(p.pid), signal.SIGKILL)
        except Exception: pass
        p.communicate(); return 124, "TIMEOUT"

class Args:
    def __init__(self, e, w, h):
        self.name = e["name"]; self.genre = e.get("genre"); self.desc = e.get("desc")
        self.controls = e.get("controls"); self.w = w; self.h = h

def rebuild_one(entry, wtool):
    slug = re.search(r"games/([a-z0-9-]+)\.html", entry["url"]).group(1)
    src = entry.get("source")
    t0 = time.time()
    log = CACHE / "rebuild_logs" / f"{slug}.log"
    log.parent.mkdir(parents=True, exist_ok=True)
    def wlog(m):
        with open(log, "a", encoding="utf-8") as f: f.write(m.rstrip() + "\n")
    open(log, "w").close()
    if not src:
        return slug, False, "no source URL (local port; rebuild separately)"
    w, h = [int(x) for x in entry["res"].replace("×", "x").lower().split("x")]
    tmp_out = CACHE / "rebuild_out" / f"{slug}.html"
    tmp_out.parent.mkdir(parents=True, exist_ok=True)
    backup = CACHE / "rebuild_backup" / f"{slug}.html"
    backup.parent.mkdir(parents=True, exist_ok=True)
    if not backup.exists():
        shutil.copy2(ROOT / "games" / f"{slug}.html", backup)
    pack = None
    try:
        os.environ["RETROJAV_REUSE_CACHE"] = "1"
        pack = port_maw.prepare_game(src, slug, Args(entry, w, h), offline=True)
        wlog(f"[rebuild] {entry['name']} {w}x{h} {src}")
        out = port_maw.build_game(pack, tmp_out, tool_dir=wtool, timeout=240)
        wlog("\n".join(out.strip().splitlines()[-3:]))
        rc, sout = run_timeout([sys.executable, str(TOOL / "smoke_test.py"), str(tmp_out), "--w", str(w), "--h", str(h)], 45)
        wlog(f"[smoke] rc={rc}\n{sout[-1200:]}")
        if rc != 0:
            raise RuntimeError(f"smoke failed rc={rc}")
        shutil.copy2(tmp_out, ROOT / "games" / f"{slug}.html")
        shutil.rmtree(pack["work"], ignore_errors=True)
        return slug, True, f"{time.time()-t0:.1f}s"
    except Exception as e:
        msg = str(e).replace("\n", " ")[:180]
        wlog("[fail] " + msg)
        if pack:
            shutil.rmtree(pack["work"], ignore_errors=True)
        # restore backup if something partially wrote
        if backup.exists():
            shutil.copy2(backup, ROOT / "games" / f"{slug}.html")
        return slug, False, msg

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--workers", type=int, default=3)
    ap.add_argument("--only", default="")
    args = ap.parse_args()
    games = load_games()
    entries = []
    for e in games:
        slug = re.search(r"games/([a-z0-9-]+)\.html", e["url"]).group(1)
        if slug in ("collider-4d", "armadillo-gold-rush"):
            continue
        if args.only and slug not in args.only.split(","):
            continue
        entries.append(e)
    tools = [make_worker(i) for i in range(args.workers)]
    ok = fail = 0
    with concurrent.futures.ThreadPoolExecutor(max_workers=args.workers) as ex:
        futs = {}
        next_idx = 0
        def submit():
            nonlocal next_idx
            while next_idx < len(entries) and len(futs) < args.workers:
                e = entries[next_idx]; next_idx += 1
                used = set(futs.values())
                avail = [t for t in tools if t not in used]
                if not avail:
                    next_idx -= 1; return
                futs[ex.submit(rebuild_one, e, avail[0])] = avail[0]
        submit()
        while futs:
            done, _ = concurrent.futures.wait(list(futs.keys()), return_when=concurrent.futures.FIRST_COMPLETED)
            for fut in done:
                futs.pop(fut, None)
                slug, good, info = fut.result()
                if good: ok += 1
                else: fail += 1
                print(f"[rebuild] {'OK  ' if good else 'FAIL'} {slug:42s} {info}", flush=True)
                submit()
    print(f"[rebuild] done ok={ok} fail={fail}", flush=True)

if __name__ == "__main__":
    main()
