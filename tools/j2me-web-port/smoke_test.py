#!/usr/bin/env python3
"""Headless browser smoke test for a ported J2ME single-file HTML game.

Usage: python3 tools/j2me-web-port/smoke_test.py games/dig-dug.html
Checks: no fatal JS/boot errors, game started, canvas is rendering non-empty frames.
"""
import sys
from pathlib import Path
from urllib.parse import quote
from playwright.sync_api import sync_playwright

path = Path(sys.argv[1]).resolve()
url = "file://" + quote(str(path)) + "?booted=1"

with sync_playwright() as p:
    browser = p.chromium.launch(executable_path="/opt/google/chrome/chrome",
                                args=["--autoplay-policy=no-user-gesture-required", "--no-sandbox", "--disable-gpu", "--disable-dev-shm-usage"])
    page = browser.new_page(viewport={"width": 900, "height": 800})
    errors = []
    page.on("pageerror", lambda e: errors.append("PAGEERROR: " + str(e)))
    page.on("console", lambda m: errors.append("CONSOLE: " + m.text) if m.type == "error" else None)
    page.goto(url, wait_until="load", timeout=60000)
    page.wait_for_timeout(2500)
    state = page.evaluate("""() => {
      const c = document.getElementById('screen');
      if (!c) return {canvas:false};
      const ctx = c.getContext('2d');
      const d = ctx.getImageData(0,0,c.width,c.height).data;
      let colors = new Set(), nonblack = 0;
      for (let i=0;i<d.length;i+=16) {
        const k = (d[i]<<16)|(d[i+1]<<8)|d[i+2];
        colors.add(k);
        if (d[i]+d[i+1]+d[i+2] > 20) nonblack++;
      }
      return {
        canvas: true, w: c.width, h: c.height,
        colors: colors.size, nonblack,
        bootVisible: document.getElementById('start-overlay') &&
                     getComputedStyle(document.getElementById('start-overlay')).display !== 'none',
        errorOverlay: document.getElementById('error-overlay') &&
                      getComputedStyle(document.getElementById('error-overlay')).display !== 'none',
        errorMsg: document.getElementById('error-msg') ? document.getElementById('error-msg').textContent : ''
      };
    }""")
    print(path.name, state)
    for e in errors[:12]:
        print(" ", e[:300])
    browser.close()
    ok = (state.get("canvas") and state.get("colors", 0) > 2
          and not state.get("errorOverlay") and not any("bootFail" in e or "PAGEERROR" in e for e in errors))
    print("RESULT:", "OK" if ok else "FAIL")
    sys.exit(0 if ok else 1)
