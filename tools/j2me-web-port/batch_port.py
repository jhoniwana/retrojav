#!/usr/bin/env python3
"""Batch-port top-rated J2ME games from MyAbandonware into retrojav.

Scrapes the top-rated J2ME pages, downloads each game, builds the single-file
HTML with a private copy of the toolkit per worker, smoke-tests it headlessly,
and only then adds the cover + catalog entry. Commits/pushes in batches so the
live site stays updated.

Usage:
  python3 tools/j2me-web-port/batch_port.py --target 100 --workers 3 \
      --pages 1-14 --push-every 10
"""
import argparse
import concurrent.futures
import json
import os
import re
import shutil
import signal
import subprocess
import sys
import time
import urllib.request
import http.cookiejar
from html import unescape
from pathlib import Path

TOOL = Path(__file__).resolve().parent
ROOT = TOOL.parents[1]
CACHE = Path(os.environ.get("RETROJAV_PORT_CACHE", "/home/jhon/.cache/retrojav-port"))
STATE_PATH = CACHE / "batch_state.json"
LOG_DIR = CACHE / "logs"

sys.path.insert(0, str(TOOL))
import importlib.util
spec = importlib.util.spec_from_file_location("port_maw", str(TOOL / "port-myabandonware.py"))
port_maw = importlib.util.module_from_spec(spec)
spec.loader.exec_module(port_maw)

UA = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Safari/537.36"


def scrape_candidates(pages):
    cj = http.cookiejar.CookieJar()
    op = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(cj))
    op.addheaders = [("User-Agent", UA)]
    out = []
    seen_urls = set()
    for pg in pages:
        url = f"https://www.myabandonware.com/browse/platform/j2me/top-rated/page/{pg}/"
        try:
            h = op.open(url, timeout=30).read().decode("utf-8", "ignore")
        except Exception as e:
            print(f"[batch] page {pg} error: {e}", flush=True)
            continue
        cards = re.findall(r'href="(/game/[a-z0-9-]+)" class="c-game-card__title">\s*([^<]+)', h)
        if not cards:
            break
        for path, raw_name in cards:
            full = "https://www.myabandonware.com" + path
            if full in seen_urls:
                continue
            seen_urls.add(full)
            out.append({"url": full, "title": unescape(raw_name).strip()})
    return out


def slugify(title):
    s = title.lower()
    s = s.replace("&", " and ").replace("+", " plus ")
    s = re.sub(r"[^a-z0-9]+", "-", s)
    s = s.strip("-")
    return s or "game"


def existing_slugs():
    app = ROOT / "assets/app.js"
    txt = app.read_text(encoding="utf-8")
    return set(re.findall(r'games/([a-z0-9-]+)\.html', txt))


def load_state():
    if STATE_PATH.exists():
        try:
            return json.loads(STATE_PATH.read_text(encoding="utf-8"))
        except Exception:
            pass
    return {}


def save_state(state):
    STATE_PATH.parent.mkdir(parents=True, exist_ok=True)
    tmp = STATE_PATH.with_suffix(".tmp")
    tmp.write_text(json.dumps(state, indent=1), encoding="utf-8")
    tmp.replace(STATE_PATH)


def make_worker(idx):
    wroot = CACHE / "workers" / f"w{idx}"
    if wroot.exists():
        shutil.rmtree(wroot)
    wtool = wroot / "tools" / "j2me-web-port"
    wtool.mkdir(parents=True)
    # copy toolkit sources (no build artifacts)
    src = TOOL
    ignore = shutil.ignore_patterns("build", "target", "teavm-out", "libs", "__pycache__", "*.pyc")
    for item in ("build.sh", "assemble.py", "gen_stubs.py", "pom.xml", "shell.template.html"):
        shutil.copy2(src / item, wtool / item)
    for d in ("glue", "patcher", "shim"):
        shutil.copytree(src / d, wtool / d, ignore=ignore)
    os.symlink(src / "libs", wtool / "libs")
    # assemble.py looks for <root>/assets/fonts/...
    assets_src = ROOT / "assets"
    os.symlink(assets_src, wroot / "assets")
    (wtool / "build").mkdir(exist_ok=True)
    return wtool


def run_with_timeout(cmd, timeout, cwd=None, env=None):
    """Run command in its own session, kill whole process group on timeout."""
    proc = subprocess.Popen(cmd, cwd=cwd, env=env, stdout=subprocess.PIPE,
                            stderr=subprocess.STDOUT, text=True, start_new_session=True)
    try:
        out, _ = proc.communicate(timeout=timeout)
        return proc.returncode, out or ""
    except subprocess.TimeoutExpired:
        try:
            os.killpg(os.getpgid(proc.pid), signal.SIGKILL)
        except Exception:
            pass
        try:
            out, _ = proc.communicate(timeout=5)
        except Exception:
            out = ""
        return 124, (out or "") + f"\n[timeout after {timeout}s]"


def worker_job(job, worker_tool):
    """Download, build and smoke-test one game. Returns result dict."""
    slug = job["slug"]
    url = job["url"]
    t0 = time.time()
    log_path = LOG_DIR / f"{slug}.log"

    def log(msg):
        with open(log_path, "a", encoding="utf-8") as f:
            f.write(msg.rstrip() + "\n")

    open(log_path, "w").close()
    log(f"[job] {url} slug={slug}")

    class Args:
        name = None
        genre = None
        desc = None
        controls = None
        w = 0
        h = 0

    pack = None
    try:
        pack = port_maw.prepare_game(url, slug, Args())
        log(f"[job] name={pack['name']} midlet={pack['midlet']} screen={pack['w']}x{pack['h']} "
            f"props={len(pack['props'])} dl={pack['dl'][1]}")
        # skip M3G / Mascot Capsule 3D games (no 3D API support)
        classes_dir = Path(pack["jsrc"])
        is_3d = False
        for p in classes_dir.rglob("*.class"):
            b = p.read_bytes()
            if (b"javax/microedition/m3g/" in b or b"com/mascotcapsule/micro3d/" in b
                    or b"com/superscape/" in b or b"javax/microedition/m3g" in b):
                is_3d = True
                break
        if is_3d:
            raise RuntimeError("3D API (M3G/Mascot Capsule) not supported")
        out_html = ROOT / "games" / f"{slug}.html"
        t1 = time.time()
        try:
            blog = port_maw.build_game(pack, out_html, tool_dir=worker_tool, timeout=240)
        except Exception as e:
            # capture build tail in log
            log(str(e)[-2500:])
            raise
        log(f"[job] build ok in {time.time()-t1:.1f}s: " + "\n".join(blog.strip().splitlines()[-3:]))
        t2 = time.time()
        smoke = str(TOOL / "smoke_test.py")
        rc, sout = run_with_timeout(
            ["python3", smoke, str(out_html), "--w", str(pack["w"]), "--h", str(pack["h"]), "--wait", "3200"],
            timeout=55, cwd=str(ROOT))
        log(f"[job] smoke rc={rc} in {time.time()-t2:.1f}s\n{sout[-1500:]}")
        if rc != 0:
            try:
                out_html.unlink()
            except FileNotFoundError:
                pass
            raise RuntimeError(f"smoke test failed (rc={rc}): {sout.strip().splitlines()[-1] if sout.strip() else 'timeout'}")
        return {"ok": True, "slug": slug, "url": url, "pack": pack,
                "seconds": round(time.time() - t0, 1)}
    except Exception as e:
        msg = str(e).replace("\n", " ")[:240]
        log(f"[job] FAIL: {msg}")
        wd = pack["work"] if pack else None
        if wd:
            shutil.rmtree(wd, ignore_errors=True)
        return {"ok": False, "slug": slug, "url": url, "reason": msg,
                "seconds": round(time.time() - t0, 1)}


def git_commit_push(count, slugs):
    paths = ["assets/app.js"]
    for sl in slugs:
        paths += [f"games/{sl}.html", f"covers/{sl}.png"]
    subprocess.run(["git", "add", "--"] + paths, cwd=str(ROOT), check=True)
    msg = f"Port {count} more J2ME games from MyAbandonware"
    c = subprocess.run(["git", "commit", "-m", msg], cwd=str(ROOT), capture_output=True, text=True)
    if c.returncode != 0:
        print(f"[batch] commit: {c.stdout.strip()} {c.stderr.strip()}", flush=True)
        return False
    r = subprocess.run(["git", "push", "origin", "main"], cwd=str(ROOT),
                       capture_output=True, text=True)
    if r.returncode != 0:
        print(f"[batch] push failed: {r.stderr[-300:]}", flush=True)
        return False
    print(f"[batch] pushed: {msg}", flush=True)
    return True


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--target", type=int, default=100)
    ap.add_argument("--workers", type=int, default=3)
    ap.add_argument("--pages", default="1-14")
    ap.add_argument("--push-every", type=int, default=10)
    ap.add_argument("--retry-failed", action="store_true")
    ap.add_argument("--resume", action="store_true")
    args = ap.parse_args()

    a, _, b = args.pages.partition("-")
    pages = list(range(int(a), int(b or a) + 1))
    LOG_DIR.mkdir(parents=True, exist_ok=True)
    state = load_state() if args.resume else {}
    if not args.resume:
        save_state(state)

    cands = scrape_candidates(pages)
    print(f"[batch] scraped {len(cands)} candidate games from pages {pages[0]}-{pages[-1]}", flush=True)
    have = existing_slugs()
    used_slugs = set(have)
    queue = []
    for c in cands:
        slug = slugify(c["title"])
        base = slug
        n = 2
        while slug in used_slugs:
            slug = f"{base}-{n}"
            n += 1
        used_slugs.add(slug)
        c["slug"] = slug
        if slug in state:
            if state[slug].get("status") == "ok":
                continue
            if state[slug].get("status") == "failed" and not args.retry_failed:
                continue
        if c["url"] in {v.get("url") for v in state.values() if v.get("status") == "ok"}:
            continue
        queue.append(c)

    # create workers
    worker_tools = [make_worker(i) for i in range(args.workers)]
    # remove old stray game outputs if retrying
    successes = 0
    processed = 0
    since_commit = 0
    pending_slugs = []
    # simple queue with futures
    next_idx = 0
    running = {}
    with concurrent.futures.ThreadPoolExecutor(max_workers=args.workers) as ex:
        def submit_next():
            nonlocal next_idx
            while next_idx < len(queue) and len(running) < args.workers:
                job = queue[next_idx]
                next_idx += 1
                # assign worker tool by slot (must not be reused concurrently)
                in_use = set(running.values())
                avail = [wt for wt in worker_tools if wt not in in_use]
                if not avail:
                    next_idx -= 1
                    return
                wt = avail[0]
                fut = ex.submit(worker_job, job, wt)
                running[fut] = wt

        submit_next()
        while running:
            done, _ = concurrent.futures.wait(running.keys(),
                                              return_when=concurrent.futures.FIRST_COMPLETED)
            for fut in done:
                running.pop(fut, None)
                try:
                    res = fut.result()
                except Exception as e:
                    print(f"[batch] worker crash: {e}", flush=True)
                    submit_next()
                    continue
                processed += 1
                slug = res["slug"]
                if res["ok"]:
                    pack = res["pack"]
                    try:
                        port_maw.make_cover(pack, ROOT / "covers" / f"{slug}.png")
                        entry = port_maw.catalog_entry(pack)
                        entry["slug"] = slug
                        port_maw.append_to_catalog(entry)
                    except Exception as e:
                        print(f"[batch] post-build failed for {slug}: {e}", flush=True)
                        try:
                            (ROOT / "games" / f"{slug}.html").unlink()
                        except Exception:
                            pass
                        state[slug] = {"status": "failed", "reason": f"post: {e}", "url": res["url"]}
                        save_state(state)
                        shutil.rmtree(pack["work"], ignore_errors=True)
                        submit_next()
                        continue
                    shutil.rmtree(pack["work"], ignore_errors=True)
                    state[slug] = {"status": "ok", "url": res["url"], "port": res["seconds"],
                                   "res": f"{pack['w']}x{pack['h']}"}
                    save_state(state)
                    successes += 1
                    since_commit += 1
                    pending_slugs.append(slug)
                    print(f"[batch] OK ({successes}/{args.target}) {slug} [{pack['name']}] "
                          f"{pack['w']}x{pack['h']} in {res['seconds']}s", flush=True)
                    if since_commit >= args.push_every:
                        if git_commit_push(since_commit, pending_slugs):
                            since_commit = 0
                            pending_slugs = []
                    if successes >= args.target:
                        # stop submitting new work
                        next_idx = len(queue)
                        for f in list(running.keys()):
                            f.cancel()
                        break
                else:
                    state[slug] = {"status": "failed", "reason": res.get("reason", ""), "url": res["url"]}
                    save_state(state)
                    print(f"[batch] fail {slug}: {res.get('reason','?')[:120]}", flush=True)
                submit_next()
            if successes >= args.target:
                break
        # wait for any still-running futures (can't really cancel running)
        if running:
            for fut in concurrent.futures.as_completed(list(running.keys())):
                try:
                    fut.result()
                except Exception:
                    pass

    if since_commit > 0 or pending_slugs:
        # stage any per-game files and commit what's left
        if git_commit_push(max(1, since_commit), pending_slugs):
            pass
    print(f"[batch] done: {successes} new games, {processed} processed, total catalog "
          f"{len(existing_slugs())}", flush=True)


if __name__ == "__main__":
    main()
