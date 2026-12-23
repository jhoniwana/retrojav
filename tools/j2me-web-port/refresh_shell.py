#!/usr/bin/env python3
"""Refresh the HTML shell (pastel theme, font, keypad) of already-built games
without recompiling their TeaVM bytecode.

Usage: python3 tools/j2me-web-port/refresh_shell.py games/*.html
"""
import base64
import json
import os
import re
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
FONT = os.path.join(ROOT, "assets", "fonts", "pixelify-sans.woff2")
MARKER = "<script>window.C4D_RES ="


def render_shell(game_name, game_title, screen_w, screen_h):
    with open(os.path.join(HERE, "shell.template.html"), encoding="utf-8") as f:
        html = f.read()
    font_css = ""
    if os.path.isfile(FONT):
        with open(FONT, "rb") as f:
            b64 = base64.b64encode(f.read()).decode("ascii")
        font_css = ('@font-face{font-family:"Pixelify Sans";font-style:normal;'
                    'font-weight:400 700;font-display:swap;'
                    f'src:url("data:font/woff2;base64,{b64}") format("woff2");}}')
    return (html.replace("/*__FONT__*/", font_css)
                .replace("{{GAME_TITLE}}", game_title)
                .replace("{{GAME_NAME}}", game_name)
                .replace("{{SCREEN_W}}", str(screen_w))
                .replace("{{SCREEN_H}}", str(screen_h)))


def refresh(path):
    with open(path, encoding="utf-8") as f:
        old = f.read()
    idx = old.find(MARKER)
    if idx < 0:
        print(f"[refresh] skip {path}: not an assembled port", file=sys.stderr)
        return False
    tail = old[idx:]
    title = re.search(r"<title>(.*?)</title>", old[:idx])
    game_title = title.group(1) if title else "J2ME Game"
    name = re.search(r"window\.GAME_NAME=(['\"])(.*?)\1;", tail)
    if not name:
        name = re.search(r'<h1>(.*?)</h1>', old[:idx])
    game_name = name.group(2) if name and name.lastindex == 2 else (name.group(1) if name else game_title)
    canvas = re.search(r'<canvas id="screen" width="(\d+)" height="(\d+)"', old[:idx])
    w = re.search(r"window\.SCREEN_W=(\d+);", tail)
    h = re.search(r"window\.SCREEN_H=(\d+);", tail)
    screen_w = int(canvas.group(1)) if canvas else (int(w.group(1)) if w else 240)
    screen_h = int(canvas.group(2)) if canvas else (int(h.group(1)) if h else 320)
    head = render_shell(game_name, game_title, screen_w, screen_h)
    head = head[:head.index("<script>/*__RESOURCES__*/</script>")]

    # Inject W/H/name globals for older builds that didn't embed them.
    if (not re.search(r"window\.SCREEN_W\s*=\s*\d+", tail)
            or not re.search(r"window\.GAME_NAME\s*=", tail)):
        globals_js = (
            "<script>"
            f"window.GAME_NAME={json.dumps(game_name)};"
            f"window.SCREEN_W={screen_w};window.SCREEN_H={screen_h};"
            "</script>\n"
        )
        tail = globals_js + tail

    # Keep the embedded runtime bridge (RMS namespacing, FPS cap, save hooks)
    # in sync with glue/boot.js when refreshing existing games.
    try:
        with open(os.path.join(HERE, "glue", "boot.js"), encoding="utf-8") as f:
            boot_src = f.read().strip()
        pos = tail.find("var C4DJ = window.C4DJ")
        if pos >= 0:
            s0 = tail.rfind("<script>", 0, pos)
            s1 = tail.find("</script>", pos)
            if s0 >= 0 and s1 >= 0:
                tail = tail[:s0] + "<script>\n" + boot_src + "\n" + tail[s1:]
    except Exception as e:
        print(f"[refresh] boot update skipped: {e}", file=sys.stderr)

    with open(path, "w", encoding="utf-8") as f:
        f.write(head + tail)
    print(f"[refresh] {path}: {game_name} ({screen_w}x{screen_h})")
    return True


if __name__ == "__main__":
    ok = all(refresh(p) for p in sys.argv[1:])
    sys.exit(0 if ok else 1)
