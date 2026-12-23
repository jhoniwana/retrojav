#!/usr/bin/env python3
"""Headless/headed Chrome performance probe for a built game HTML.

Usage:
  python3 tools/j2me-web-port/perf_probe.py games/uno.html
  python3 tools/j2me-web-port/perf_probe.py games/collider-4d.html --headed --seconds 900 --interval 60

Every interval reports: precise JS heap, canvases created, surface misses
(getSurf nulls), save/restore depth, C4DJ primitive count/sec and ms, tick+blit
percentiles, rAF percentiles and long tasks. Counters are reset per interval
so a 15-minute run shows drift instead of hiding it in a final average.
"""
import argparse
import json
import sys
import time
from pathlib import Path
from urllib.parse import quote

from playwright.sync_api import sync_playwright

sys.path.insert(0, str(Path(__file__).resolve().parent))
from envutil import chrome_path

INIT = r"""
(() => {
  const P = CanvasRenderingContext2D.prototype;
  window.__perf = { depth: 0, maxDepth: 0, canvases: 0, frames: 0, last: 0, raf: [], long: [] };
  const s = P.save, r = P.restore, c = document.createElement.bind(document);
  P.save = function () { __perf.depth++; if (__perf.depth > __perf.maxDepth) __perf.maxDepth = __perf.depth; return s.call(this); };
  P.restore = function () { __perf.depth--; return r.call(this); };
  document.createElement = (t, o) => { if (String(t).toLowerCase() === 'canvas') __perf.canvases++; return c(t, o); };
  (function f(ts) {
    if (__perf.last) __perf.raf.push(ts - __perf.last);
    __perf.last = ts; __perf.frames++;
    requestAnimationFrame(f);
  })(0);
  try {
    new PerformanceObserver((list) => {
      for (const e of list.getEntries()) __perf.long.push(e.duration);
    }).observe({ entryTypes: ['longtask'] });
  } catch (e) {}
  window.__surfMisses = 0;
})();
"""

SNAP_JS = r"""
() => {
  const s = (window.C4DJ && C4DJ.perfStats) ? C4DJ.perfStats() : null;
  const out = {
    heapKB: (performance.memory && performance.memory.usedJSHeapSize !== undefined)
      ? Math.round(performance.memory.usedJSHeapSize / 1024) : -1,
    canvases: __perf.canvases,
    surfaceMisses: window.__surfMisses || 0,
    depth: __perf.depth,
    maxDepth: __perf.maxDepth,
    frames: __perf.frames,
    perf: s,
    raf: __perf.raf.slice(),
    long: __perf.long.slice(),
    buffers: (window.C4DJ && C4DJ.bufferInfo) ? C4DJ.bufferInfo() : null
  };
  __perf.maxDepth = __perf.depth;
  __perf.raf = [];
  __perf.long = [];
  __perf.frames = 0;
  window.__surfMisses = 0;
  if (window.C4DJ && C4DJ.perfEnable) C4DJ.perfEnable(true);
  return out;
}
"""


def pct(arr, p):
    if not arr:
        return 0
    a = sorted(arr)
    return round(a[min(len(a) - 1, int(len(a) * p / 100.0))], 2)


def summarize_interval(idx, elapsed, snap, prev_canvases, prev_heap):
    s = snap.get("perf") or {}
    raf = snap.get("raf") or []
    long = snap.get("long") or []
    heap = snap.get("heapKB")
    return {
        "interval": idx,
        "elapsedSec": round(elapsed, 1),
        "heapKB": heap,
        "heapDeltaKB": (heap - prev_heap) if (heap is not None and prev_heap is not None) else None,
        "canvasesCreated": snap.get("canvases", 0) - prev_canvases,
        "surfaceMisses": snap.get("surfaceMisses", 0),
        "depth": snap.get("depth"),
        "maxDepth": snap.get("maxDepth"),
        "frames": snap.get("frames", 0),
        "rafMs": {"p50": pct(raf, 50), "p95": pct(raf, 95),
                  "p99": pct(raf, 99), "max": round(max(raf), 2) if raf else 0},
        "longTaskMs": {"count": len(long), "max": round(max(long), 2) if long else 0,
                       "p95": pct(long, 95)},
        "primitives": s.get("primitives", 0),
        "primitivesPerSec": s.get("primitivesPerSec", 0),
        "primitiveMsTotal": s.get("primitiveMsTotal", 0),
        "primitiveMsAvg": s.get("primitiveMsAvg", 0),
        "tickDrawMs": {"samples": s.get("samples", 0), "p50": s.get("p50", 0),
                       "p95": s.get("p95", 0), "p99": s.get("p99", 0),
                       "max": s.get("max", 0)},
        "buffers": snap.get("buffers"),
    }


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("html")
    ap.add_argument("--seconds", type=int, default=15)
    ap.add_argument("--interval", type=int, default=60)
    ap.add_argument("--headed", action="store_true",
                    help="real window + GPU (no --disable-gpu) for long runs")
    args = ap.parse_args()
    path = Path(args.html).resolve()
    url = "file://" + quote(str(path)) + "?booted=1"

    with sync_playwright() as p:
        launch_args = ["--no-sandbox", "--enable-precise-memory-info",
                       "--autoplay-policy=no-user-gesture-required"]
        if not args.headed:
            launch_args += ["--disable-gpu", "--disable-dev-shm-usage"]
        launch_kwargs = dict(headless=not args.headed, args=launch_args)
        chrome = chrome_path()
        if chrome:
            launch_kwargs["executable_path"] = chrome
        b = p.chromium.launch(**launch_kwargs)
        pg = b.new_page(viewport={"width": 360, "height": 520})
        pg.add_init_script(INIT)
        pg.goto(url, wait_until="load", timeout=25000)
        pg.wait_for_timeout(1800)
        pg.keyboard.press("Enter")
        pg.wait_for_timeout(800)
        try:
            pg.evaluate("() => window.C4DJ && C4DJ.perfEnable && C4DJ.perfEnable(true)")
        except Exception:
            pass
        prev_canvases = pg.evaluate("() => __perf.canvases")
        heap_start = pg.evaluate("() => (performance.memory && performance.memory.usedJSHeapSize) ? Math.round(performance.memory.usedJSHeapSize/1024) : -1")
        prev_heap = heap_start
        baseline = {"heapKB": heap_start, "canvases": prev_canvases}
        report = {"game": path.name, "headed": bool(args.headed), "baseline": baseline,
                  "intervals": []}
        t0 = time.time()
        idx = 1
        next_log = t0 + args.interval
        while True:
            now = time.time()
            if now - t0 >= args.seconds:
                break
            pg.wait_for_timeout(2500)
            pg.keyboard.press("ArrowRight")
            pg.keyboard.press("Enter")
            now = time.time()
            if now >= next_log or now - t0 >= args.seconds:
                snap = pg.evaluate(SNAP_JS)
                iv = summarize_interval(idx, now - t0, snap, prev_canvases, prev_heap)
                prev_canvases = snap.get("canvases", prev_canvases)
                if snap.get("heapKB") is not None:
                    prev_heap = snap.get("heapKB")
                report["intervals"].append(iv)
                print(json.dumps(iv), flush=True)
                idx += 1
                next_log += args.interval
                if next_log < now:
                    next_log = now + args.interval
        print(json.dumps(report, indent=1), flush=True)
        b.close()


if __name__ == "__main__":
    main()
