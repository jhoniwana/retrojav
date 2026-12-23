#!/usr/bin/env python3
"""Headless browser smoke test for a ported J2ME single-file HTML game.

Usage: python3 tools/j2me-web-port/smoke_test.py games/foo.html [--w 240 --h 320]
Checks: no fatal JS/boot errors, game started, canvas renders non-empty frames.
Exit 0 = OK, 1 = FAIL. Wrap with a hard timeout in batch scripts.
"""
import argparse
import sys
from pathlib import Path
from urllib.parse import quote

from playwright.sync_api import sync_playwright

sys.path.insert(0, str(Path(__file__).resolve().parent))
from envutil import chrome_path


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("path")
    ap.add_argument("--w", type=int, default=0)
    ap.add_argument("--h", type=int, default=0)
    ap.add_argument("--wait", type=int, default=3000)
    args = ap.parse_args()
    path = Path(args.path).resolve()
    url = "file://" + quote(str(path)) + "?booted=1"

    browser = None
    try:
        with sync_playwright() as p:
            launch_kwargs = dict(
                args=["--no-sandbox", "--disable-gpu", "--disable-dev-shm-usage",
                      "--autoplay-policy=no-user-gesture-required"],
            )
            chrome = chrome_path()
            if chrome:
                launch_kwargs["executable_path"] = chrome
            browser = p.chromium.launch(**launch_kwargs)
            page = browser.new_page(viewport={"width": 900, "height": 800})
            errors = []
            logs = []
            page.on("pageerror", lambda e: errors.append("PAGEERROR: " + str(e)))
            page.on("console", lambda m: (logs.append(m.text) if m.type != "error"
                                          else errors.append("CONSOLE: " + m.text)))
            page.goto(url, wait_until="load", timeout=25000)
            page.wait_for_timeout(args.wait)
            # Nudge past "press any key" alerts / title screens like a player would.
            try:
                page.keyboard.press("Enter")
                page.wait_for_timeout(1200)
            except Exception:
                pass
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
              const boot = document.getElementById('start-overlay');
              const err = document.getElementById('error-overlay');
              const pad = document.getElementById('gamepad');
              return {
                canvas: true, w: c.width, h: c.height,
                colors: colors.size, nonblack, white,
                bootVisible: boot && getComputedStyle(boot).display !== 'none',
                errorOverlay: err && getComputedStyle(err).display !== 'none',
                errorMsg: document.getElementById('error-msg') ? document.getElementById('error-msg').textContent : '',
                hasPad: !!pad,
                started: !!window.C4DJ && typeof window.C4DJ.tick === 'function'
              };
            }""")
            print(path.name, state)
            for e in errors[:10]:
                print(" ", e[:300])
            browser.close()
            browser = None
    except Exception as e:
        print(f"{path.name} EXCEPTION: {str(e)[:300]}")
        if browser is not None:
            try:
                browser.close()
            except Exception:
                pass
        sys.exit(1)

    ok = (state.get("canvas") and state.get("colors", 0) > 3
          and state.get("nonblack", 0) > 30
          and not state.get("errorOverlay")
          and not state.get("bootVisible")
          and not any("PAGEERROR" in e or "bootFail" in e for e in errors))
    if args.w and state.get("w") != args.w:
        print(f"  canvas width {state.get('w')} != {args.w}")
        ok = False
    if args.h and state.get("h") != args.h:
        print(f"  canvas height {state.get('h')} != {args.h}")
        ok = False
    print("RESULT:", "OK" if ok else "FAIL")
    sys.exit(0 if ok else 1)


if __name__ == "__main__":
    main()
