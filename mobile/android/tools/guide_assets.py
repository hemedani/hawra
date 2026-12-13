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
    "reader_selection": {
        "fa": "reader-selection-light-fa.png",
        "en": "reader-selection-light-en.png",
        "ar": "reader-selection-light-ar.png",
    },
    "reader_manual_bar": {
        "fa": "reader-manual-bar-light-fa.png",
        "en": "reader-manual-bar-light-en.png",
        "ar": "reader-manual-bar-light-ar.png",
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
    "preset_steps": {
        "fa": "preset-editor-steps-light-fa.png",
        "en": "preset-editor-steps-light-en.png",
        "ar": "preset-editor-steps-light-ar.png",
    },
    "quickmove": {
        "fa": "quick-move-fa.png",
        "en": "quick-move-light-en.png",
        "ar": "quick-move-ar.png",
    },
    "quickmove_pages": {
        "fa": "quick-move-page-tab.png",
        "en": "quick-move-page-tab-en.png",
        "ar": "quick-move-page-tab-ar.png",
    },
    "history": {
        "fa": "history-light-fa.png",
        "en": "history-light-en.png",
        "ar": "history-light-ar.png",
    },
    "history_detail": {
        "fa": "history-detail-light-fa.png",
        "en": "history-detail-light-en.png",
        "ar": "history-detail-light-ar.png",
    },
    "player": {
        "fa": "player-light-fa.png",
        "en": "player-light-en.png",
        "ar": "player-light-ar.png",
    },
    "player_zen": {
        "fa": "player-zen-light-fa.png",
        "en": "player-zen-light-en.png",
        "ar": "player-zen-light-ar.png",
    },
    "player_ambient": {
        "fa": "player-ambient-picker-light-fa.png",
        "en": "player-ambient-picker-light-en.png",
        "ar": "player-ambient-picker-light-ar.png",
    },
    "player_enhancer": {
        "fa": "player-enhancer-light-fa.png",
        "en": "player-enhancer-light-en.png",
        "ar": "player-enhancer-light-ar.png",
    },
    "downloads": {
        "fa": "downloads-library-light-fa.png",
        "en": "downloads-library-light-en.png",
        "ar": "downloads-library-light-ar.png",
    },
    "downloads_media": {
        "fa": "downloads-media-written-light-fa.png",
        "en": "downloads-media-written-light-en.png",
        "ar": "downloads-media-written-light-ar.png",
    },
    "settings": {
        "fa": "settings-light-fa.png",
        "en": "settings-light-en.png",
        "ar": "settings-light-ar.png",
    },
}

WIDTH = 800
QUALITY = 80

# Guide plates whose capture does not exist yet (`pending = true` in GuideAppContent.kt). Empty
# today: every plate the guide references is packaged. Kept so a new card can ship its copy before
# its picture — pass `--include-pending` to package these into `assets/guide/<lang>/` as well.
PENDING_MANIFEST = {}

SOURCE_DIR = os.path.join("app", "build", "screenshots")
ASSET_DIR = os.path.join("app", "src", "main", "assets", "guide")


def main() -> int:
    include_pending = "--include-pending" in sys.argv[1:]
    manifest = dict(MANIFEST)
    if include_pending:
        manifest.update(PENDING_MANIFEST)

    missing = []
    written = []
    for key, languages in manifest.items():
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
