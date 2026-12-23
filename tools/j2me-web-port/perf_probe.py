#!/usr/bin/env python3
"""Headless Chrome performance probe for a built game HTML.

Usage: python3 tools/j2me-web-port/perf_probe.py games/uno.html [--seconds 15] [--headed]
Reports save/restore depth, canvas creations, JS heap (precise memory on),
primitives/sec, rAF cadence percentiles and long tasks over the run.
For a real GPU test use --headed --seconds 900 (15 min).
"""
import argparse, json, time
from pathlib import Path
from urllib.parse import quote
from playwright.sync_api import sync_playwright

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
})();
"""

def pct(arr, p):
    if not arr:
        return 0
    a = sorted(arr)
    return round(a[min(len(a) - 1, int(len(a) * p / 100.0))], 2)

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("html")
    ap.add_argument("--seconds", type=int, default=15)
    ap.add_argument("--headed", action="store_true", help="real window + GPU (no --disable-gpu) for long runs")
    args = ap.parse_args()
    path = Path(args.html).resolve()
    url = "file://" + quote(str(path)) + "?booted=1"
    with sync_playwright() as p:
        args_list = ["--no-sandbox", "--enable-precise-memory-info",
                     "--autoplay-policy=no-user-gesture-required"]
        if not args.headed:
            args_list += ["--disable-gpu", "--disable-dev-shm-usage"]
        b = p.chromium.launch(executable_path="/opt/google/chrome/chrome",
                              headless=not args.headed, args=args_list)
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
        baseline = pg.evaluate("() => ({canvases: __perf.canvases, heap: performance.memory ? Math.round(performance.memory.usedJSHeapSize/1024) : -1, depth: __perf.depth})")
        t0 = time.time()
        while time.time() - t0 < args.seconds:
            pg.wait_for_timeout(2500)
            pg.keyboard.press("ArrowRight")
            pg.keyboard.press("Enter")
        final = pg.evaluate("""() => ({
          depth: __perf.depth, maxDepth: __perf.maxDepth, canvases: __perf.canvases,
          frames: __perf.frames,
          heapKB: performance.memory ? Math.round(performance.memory.usedJSHeapSize/1024) : -1,
          tickDraw: (window.C4DJ && C4DJ.perfStats) ? C4DJ.perfStats() : null,
          raf: __perf.raf, long: __perf.long
        })""")
        raf = final.pop("raf"); long = final.pop("long")
        report = {
            "game": path.name,
            "baseline": baseline,
            "after": final,
            "canvasesCreatedDuringRun": final["canvases"] - baseline["canvases"],
            "heapDeltaKB": final["heapKB"] - baseline["heap"] if final["heapKB"] >= 0 else None,
            "rafMs": {"p50": pct(raf, 50), "p95": pct(raf, 95), "p99": pct(raf, 99),
                      "max": round(max(raf), 2) if raf else 0},
            "longTaskMs": {"count": len(long), "max": round(max(long), 2) if long else 0,
                           "p95": pct(long, 95)},
            "tickDrawMs": final.pop("tickDraw", None),
        }
        print(json.dumps(report, indent=1))
        b.close()

if __name__ == "__main__":
    main()
