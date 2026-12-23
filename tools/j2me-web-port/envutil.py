"""Shared environment helpers for the retrojav porting toolkit.

Keep machine-specific paths out of scripts:
- cache directory: RETROJAV_PORT_CACHE or ~/.cache/retrojav-port
- browser binary: CHROME or common Chromium/Chrome locations
"""
import os
import shutil
from pathlib import Path


def cache_dir():
    return Path(os.environ.get(
        "RETROJAV_PORT_CACHE",
        str(Path.home() / ".cache" / "retrojav-port"),
    ))


def chrome_path():
    """Return an explicit Chrome/Chromium executable, or None for Playwright's default."""
    candidates = [
        os.environ.get("CHROME"),
        shutil.which("google-chrome"),
        shutil.which("google-chrome-stable"),
        shutil.which("chromium"),
        shutil.which("chromium-browser"),
        "/opt/google/chrome/chrome",
    ]
    for candidate in candidates:
        if candidate and Path(candidate).is_file():
            return candidate
    return None
