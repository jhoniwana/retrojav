#!/usr/bin/env python3
"""Assemble a single self-contained HTML:
   shell + base64 resources + MIDI synth + glue + TeaVM-generated JS."""
import base64
import io
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
FONT = os.path.join(ROOT, "assets", "fonts", "pixelify-sans.woff2")
GAME_DIR = os.environ.get("GAME_SRC")
OVERRIDE_DIR = os.environ.get("OVERRIDE_DIR", os.path.join(HERE, "extra"))
OUT = os.environ.get("OUT_HTML")
GAME_NAME = os.environ.get("GAME_NAME", "J2ME Game")
GAME_TITLE = os.environ.get("GAME_TITLE", GAME_NAME)
SCREEN_W = int(os.environ.get("SCREEN_W", "240"))
SCREEN_H = int(os.environ.get("SCREEN_H", "320"))

if not GAME_DIR:
    print("[assemble] GAME_SRC env var is required", file=sys.stderr)
    sys.exit(2)
if not OUT:
    print("[assemble] OUT_HTML env var is required", file=sys.stderr)
    sys.exit(2)

SKIP_EXT = {".class"}
SKIP_DIRS = {"META-INF"}
IMAGE_EXT = {".png", ".jpg", ".jpeg"}


def transcode_jpg(data: bytes) -> bytes:
    """Convert JPEG to PNG (the runtime decodes PNG in pure Java)."""
    from PIL import Image
    img = Image.open(io.BytesIO(data))
    if img.mode not in ("RGBA", "RGB"):
        img = img.convert("RGBA" if "transparency" in img.info else "RGB")
    out = io.BytesIO()
    img.save(out, format="PNG")
    return out.getvalue()


def collect_resources():
    res = {}
    for root, dirs, files in os.walk(GAME_DIR):
        dirs[:] = [d for d in dirs if d not in SKIP_DIRS]
        for f in files:
            ext = os.path.splitext(f)[1].lower()
            if ext in SKIP_EXT:
                continue
            path = os.path.join(root, f)
            rel = os.path.relpath(path, GAME_DIR).replace(os.sep, "/")
            with open(path, "rb") as fh:
                data = fh.read()
            if ext in {".jpg", ".jpeg"}:
                try:
                    data = transcode_jpg(data)
                except Exception as e:
                    print(f"[assemble] warning: could not transcode {rel}: {e}")
            res[rel] = data
    if os.path.isdir(OVERRIDE_DIR):
        for root, dirs, files in os.walk(OVERRIDE_DIR):
            for f in files:
                path = os.path.join(root, f)
                rel = os.path.relpath(path, OVERRIDE_DIR).replace(os.sep, "/")
                with open(path, "rb") as fh:
                    res[rel] = fh.read()
                print(f"[assemble] override applied: {rel}")
    return res


def js_safe(code: str) -> str:
    """Avoid closing the <script> tag if JS contains '</script'."""
    return code.replace("</script", "<\\/script")


def main():
    res = collect_resources()
    total = sum(len(v) for v in res.values())
    print(f"[assemble] resources: {len(res)} files, {total/1024:.0f} KiB")

    parts = []
    parts.append("window.C4D_RES = {")
    for k in sorted(res):
        b64 = base64.b64encode(res[k]).decode("ascii")
        parts.append(f'"{k}":"{b64}",')
    parts.append("};")
    parts.append(f"window.GAME_NAME={GAME_NAME!r};")
    parts.append(f"window.SCREEN_W={SCREEN_W};window.SCREEN_H={SCREEN_H};")
    resources_js = "".join(parts)

    with open(os.path.join(HERE, "glue", "midisynth.js"), encoding="utf-8") as f:
        midisynth = f.read()
    with open(os.path.join(HERE, "glue", "boot.js"), encoding="utf-8") as f:
        boot = f.read()
    with open(os.path.join(HERE, "teavm-out", "game.js"), encoding="utf-8") as f:
        game = f.read()

    with open(os.path.join(HERE, "shell.template.html"), encoding="utf-8") as f:
        html = f.read()

    font_css = ""
    if os.path.isfile(FONT):
        with open(FONT, "rb") as f:
            b64 = base64.b64encode(f.read()).decode("ascii")
        font_css = ('@font-face{font-family:"Pixelify Sans";font-style:normal;'
                    'font-weight:400 700;font-display:swap;'
                    f'src:url("data:font/woff2;base64,{b64}") format("woff2");}}')

    html = html.replace("/*__FONT__*/", font_css)
    html = html.replace("{{GAME_TITLE}}", GAME_TITLE)
    html = html.replace("{{GAME_NAME}}", GAME_NAME)
    html = html.replace("{{SCREEN_W}}", str(SCREEN_W))
    html = html.replace("{{SCREEN_H}}", str(SCREEN_H))
    html = html.replace("/*__RESOURCES__*/", js_safe(resources_js))
    html = html.replace("/*__MIDISYNTH__*/", js_safe(midisynth))
    html = html.replace("/*__BOOT__*/", js_safe(boot))
    html = html.replace("/*__GAME__*/", js_safe(game))

    os.makedirs(os.path.dirname(os.path.abspath(OUT)), exist_ok=True)
    with open(OUT, "w", encoding="utf-8") as f:
        f.write(html)
    print(f"[assemble] OK -> {OUT} ({os.path.getsize(OUT)/1024/1024:.2f} MiB)")


if __name__ == "__main__":
    sys.exit(main())
