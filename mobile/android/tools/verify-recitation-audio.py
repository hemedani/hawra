#!/usr/bin/env python3
"""Verify that every recitation URL in the bundled catalog actually resolves.

The catalog (`app/src/main/assets/quran/recitations-v1.json`) holds URL *templates*. A template is
only useful if the host serves real audio for the ayahs we will ask for, so this script probes a
spread of them with a ranged GET (1000 bytes is enough: a 206 with `audio/mpeg` proves the file
exists and supports the seeking Media3 will do).

Two template shapes exist, and they are checked differently on purpose:

* **Absolute** (`https://…`) — an upstream origin. Probed across the whole mushaf, because the app
  can stream any verse from it.
* **Server-relative** (`/uploads/recitation/…`) — this project's own mirror. Probed only over mushaf
  pages 1–5, which is what `deno task bootstrap` (the `dev` profile) guarantees locally. Asking a
  development server for 114:6 would report a dead voice when the only truth is that the production
  bootstrap has not run yet. Pass `--full` after `deno task bootstrap --profile=full` to check all of
  it.

Placeholders understood (the same set the backend's `buildManifest.ts` fills, via `AyahUrl.kt`):
`{ayah}` global 1…6236 · `{surah3}{ayah3}` padded in-surah pair · `{surah}`/`{surah3}` ·
`{juz}`/`{juz2}`.

Nothing in the app calls this. It is the gate you run when adding a reciter, and it fails loudly
rather than letting a dead URL ship.

Usage:
    python3 tools/verify-recitation-audio.py
    python3 tools/verify-recitation-audio.py --reciter alafasy --verbose
    python3 tools/verify-recitation-audio.py --base http://192.168.1.111:1407 --full
"""

from __future__ import annotations

import argparse
import json
import re
import sys
import urllib.error
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
CATALOG = ROOT / "app" / "src" / "main" / "assets" / "quran" / "recitations-v1.json"
LOCAL_PROPERTIES = ROOT / "local.properties"

# Ayah count per surah, 1-based order. Needed to turn a verse into the global number `{ayah}` wants.
AYAH_COUNTS = [
    7, 286, 200, 176, 120, 165, 206, 75, 129, 109, 123, 111, 43, 52, 99, 128, 111, 110, 98, 135,
    112, 78, 118, 64, 77, 227, 93, 88, 69, 60, 34, 30, 73, 54, 45, 83, 182, 88, 75, 85, 54, 53,
    89, 59, 37, 35, 38, 29, 18, 45, 60, 49, 62, 55, 78, 96, 29, 22, 24, 13, 14, 11, 11, 18, 12,
    12, 30, 52, 52, 44, 28, 28, 20, 56, 40, 31, 50, 40, 46, 42, 29, 19, 36, 25, 22, 17, 19, 26,
    30, 20, 15, 21, 11, 8, 8, 19, 5, 8, 8, 11, 11, 8, 3, 9, 5, 4, 7, 3, 6, 3, 5, 4, 5, 6,
]
assert sum(AYAH_COUNTS) == 6236, sum(AYAH_COUNTS)

# al-Fatiha 1:1, al-Baqarah 2:255 (long), 2:286 (last of the surah), Yasin 36:30 (mid-mushaf),
# an-Nas 114:6 (last ayah of the mushaf).
FULL_PROBES = ((1, 1), (2, 255), (2, 286), (36, 30), (114, 6))
# Mushaf pages 1-5 are 1:1 through 2:29 — the scope `deno task bootstrap` fills by default.
MIRROR_PROBES = ((1, 1), (1, 7), (2, 1), (2, 29))
JUZ_PROBES = (1, 30)

TIMEOUT_SEC = 25


def global_ayah(surah: int, ayah: int) -> int:
    return sum(AYAH_COUNTS[: surah - 1]) + ayah


def default_base() -> str:
    """`hawraa.baseUrl` from local.properties, else loopback on the backend's port."""
    if LOCAL_PROPERTIES.exists():
        for line in LOCAL_PROPERTIES.read_text(encoding="utf-8").splitlines():
            key, _, value = line.partition("=")
            if key.strip() == "hawraa.baseUrl" and value.strip():
                return value.strip().rstrip("/")
    return "http://localhost:1407"


def fill(template: str, surah: int, ayah: int, juz: int | None = None) -> str:
    url = template
    if "{surah3}" in url:
        url = url.replace("{surah3}", f"{surah:03d}")
    if "{surah}" in url:
        url = re.sub(r"\{surah\}", str(surah), url)
    if "{ayah3}" in url:
        url = url.replace("{ayah3}", f"{ayah:03d}")
    if "{ayah}" in url:
        url = url.replace("{ayah}", str(global_ayah(surah, ayah)))
    if "{juz2}" in url:
        url = url.replace("{juz2}", f"{juz or 1:02d}")
    if "{juz}" in url:
        url = url.replace("{juz}", str(juz or 1))
    return url


def probe(url: str) -> tuple[bool, str]:
    request = urllib.request.Request(
        url,
        headers={"Range": "bytes=0-999", "User-Agent": "hawraa-asset-verify/1"},
    )
    try:
        with urllib.request.urlopen(request, timeout=TIMEOUT_SEC) as response:
            status = response.status
            kind = response.headers.get("Content-Type", "?")
            body = response.read(64)
    except urllib.error.HTTPError as error:
        return False, f"HTTP {error.code}"
    except Exception as error:  # noqa: BLE001 - any transport failure is a failure
        return False, type(error).__name__

    if status not in (200, 206):
        return False, f"HTTP {status}"
    if "audio" not in kind:
        return False, f"content-type {kind}"
    # The same container set the backend's `src/recitationAudio/mp3.ts` accepts, so the gate and the
    # mirror agree about what counts as audio. An ID3 tag, an MPEG frame sync (11 set bits), or a
    # RIFF/WAVE, Ogg or FLAC header. Content-type is not enough: the KetabMobin archive serves AlMuiqly
    # 2:1 as `audio/mpeg` while its bytes are a WAV, and ExoPlayer plays it regardless of the name.
    if body[:3] == b"ID3":
        return True, f"HTTP {status} {kind}"
    if body[:4] == b"RIFF" and body[8:12] == b"WAVE":
        return True, f"HTTP {status} {kind} (wav in an .mp3)"
    if body[:4] in (b"OggS", b"fLaC"):
        return True, f"HTTP {status} {kind}"
    if len(body) >= 2 and body[0] == 0xFF and body[1] & 0xE0 == 0xE0:
        return True, f"HTTP {status} {kind}"
    return False, f"HTTP {status} {kind} (not audio: {body[:8]!r})"


def main() -> int:
    parser = argparse.ArgumentParser(
        description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter
    )
    parser.add_argument("--reciter", help="only check this catalog key")
    parser.add_argument("--base", help="origin for server-relative templates")
    parser.add_argument(
        "--full",
        action="store_true",
        help="probe the whole mushaf even for server-relative (mirror) templates",
    )
    parser.add_argument("--verbose", action="store_true")
    args = parser.parse_args()

    base = (args.base or default_base()).rstrip("/")
    catalog = json.loads(CATALOG.read_text(encoding="utf-8"))
    reciters = catalog["reciters"]
    if args.reciter:
        reciters = [r for r in reciters if r["key"] == args.reciter]
        if not reciters:
            print(f"no reciter named {args.reciter!r} in {CATALOG.name}", file=sys.stderr)
            return 2

    failures = 0
    for reciter in reciters:
        template = reciter["urlTemplate"]
        granularity = reciter.get("granularity", "ayah")
        server_relative = template.startswith("/")

        if server_relative:
            url = base + template
        else:
            url = template

        if granularity == "juz":
            if "{juz}" not in url and "{juz2}" not in url:
                print(f"{reciter['key']}: juz template has no {{juz}}/{{juz2}} placeholder")
                failures += 1
                continue
            probes = [(s, a, j) for j in JUZ_PROBES for (s, a) in [(1, 1)]]
        else:
            verse_placeholders = [p for p in ("{ayah}", "{ayah3}", "{surah3}", "{surah}") if p in url]
            if not verse_placeholders:
                print(f"{reciter['key']}: template has no verse placeholder")
                failures += 1
                continue
            pairs = FULL_PROBES if (not server_relative or args.full) else MIRROR_PROBES
            probes = [(s, a, None) for (s, a) in pairs]

        note = ""
        if server_relative and granularity != "juz" and not args.full:
            note = f"  [mirror, pages 1-5 only — run `deno task bootstrap` first]"

        reciter_failures = 0
        for surah, ayah, juz in probes:
            resolved = fill(url, surah, ayah, juz)
            ok, detail = probe(resolved)
            label = f"juz {juz}" if juz is not None else f"{surah}:{ayah}"
            if not ok:
                reciter_failures += 1
                print(f"  FAIL {reciter['key']:<14} {label:<8} {detail}  {resolved}")
            elif args.verbose:
                print(f"  ok   {reciter['key']:<14} {label:<8} {detail}")
        failures += reciter_failures
        state = "ok  " if reciter_failures == 0 else "FAIL"
        print(
            f"{state} {reciter['key']}: {len(probes) - reciter_failures}/{len(probes)} probes{note}"
        )

    if failures:
        print(f"\n{failures} probe(s) failed", file=sys.stderr)
        return 1
    print(f"\nall {len(reciters)} reciter(s) resolve per-ayah audio")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
