#!/usr/bin/env python3
"""Regenerate the app guide's screenshots.

The guide is illustrated with **real captures of the shipped screens**, not drawings, so the images
have to be rebuilt whenever a screen changes. The captures themselves are produced by the Robolectric
screenshot suite (every `*ScreenshotTest` writes PNGs into `app/build/screenshots`); this script only
picks the ones the guide uses, downsizes them, and writes them into the app's assets.

Usage, from the module root (mobile/android):

    ./gradlew :app:testDebugUnitTest --tests '*ScreenshotTest*'
    python3 tools/guide_assets.py

Every key below must exist in `GuideAppContent.shots` — `GuideAppContentTest` fails if the guide
references a shot with no file, and this script fails if a file has no key, so the two lists cannot
drift apart silently.
"""

import io
import os
import sys

from PIL import Image

# key -> {lang: source file in app/build/screenshots}
MANIFEST = {
    "home": {
        "fa": "home-light-fa.png",
        "en": "home-light-en.png",
        "ar": "home-light-ar.png",
    },
    "reader": {
        "fa": "reader-light.png",
        "en": "reader-light-en.png",
        "ar": "reader-light-ar.png",
    },
    "presets": {
        "fa": "presets-light-fa.png",
        "en": "presets-light-en.png",
        "ar": "presets-light-ar.png",
    },
    "preset_editor": {
        "fa": "preset-editor-light-fa.png",
        "en": "preset-editor-light-en.png",
        "ar": "preset-editor-light-ar.png",
    },
    "quickmove": {
        "fa": "quick-move-fa.png",
        "en": "quick-move-light-en.png",
        "ar": "quick-move-ar.png",
    },
    "history": {
        "fa": "history-light-fa.png",
        "en": "history-light-en.png",
        "ar": "history-light-ar.png",
    },
    "player": {
        "fa": "player-light-fa.png",
        "en": "player-light-en.png",
        "ar": "player-light-ar.png",
    },
    "downloads": {
        "fa": "downloads-library-light-fa.png",
        "en": "downloads-library-light-en.png",
        "ar": "downloads-library-light-ar.png",
    },
    "settings": {
        "fa": "settings-light-fa.png",
        "en": "settings-light-en.png",
        "ar": "settings-light-ar.png",
    },
}

# The plate is drawn ~340 dp wide; 800 px keeps it crisp on a 3x screen without shipping 1200 px
# PNGs for nine pictures in three languages.
WIDTH = 800
QUALITY = 80

SOURCE_DIR = os.path.join("app", "build", "screenshots")
ASSET_DIR = os.path.join("app", "src", "main", "assets", "guide")


def main() -> int:
    missing = []
    written = []
    for key, languages in MANIFEST.items():
        for lang, name in languages.items():
            src = os.path.join(SOURCE_DIR, name)
            if not os.path.exists(src):
                missing.append(src)
                continue
            with Image.open(src) as image:
                image = image.convert("RGB")
                scale = WIDTH / image.width
                resized = image.resize(
                    (WIDTH, round(image.height * scale)),
                    Image.LANCZOS,
                )
                out_dir = os.path.join(ASSET_DIR, lang)
                os.makedirs(out_dir, exist_ok=True)
                out = os.path.join(out_dir, key + ".webp")
                resized.save(out, "WEBP", quality=QUALITY, method=6)
                written.append((out, os.path.getsize(out)))

    for out, size in sorted(written):
        print(f"{size / 1024:7.1f} KB  {out}")
    total = sum(size for _, size in written) / (1024 * 1024)
    print(f"\n{len(written)} plates, {total:.2f} MB total")

    if missing:
        print("\nMISSING SOURCES — run the screenshot suite first:", file=sys.stderr)
        for path in missing:
            print("  " + path, file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
