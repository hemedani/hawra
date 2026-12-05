#!/usr/bin/env python3
"""Build the bundled mushaf index (604 pages, 60 hizbs, 240 rub' quarters) for Hawraa.

Provenance (do not change without recording it in docs/plans/*.md):

  boundaries  Tanzil.net — Quran metadata `quran-data.xml`
              https://tanzil.net/res/text/metadata/quran-data.xml
              Copyright (C) 2008-2009 Tanzil.info. Licensed CC BY.
              The file carries **coordinates only** (`sura` + `aya`); not a byte of
              sacred text is copied here. AGENTS.md forbids guessing sacred division
              data, so every boundary comes from this vetted source and is asserted.

  The app must never fetch this at runtime; this script is the only place that talks
  to the network, and its output is committed under app/src/main/assets/quran.

Why 604 + 60 + 240 from one file:
  `pages` lists the first verse of each of the 604 Madani pages.
  `hizbs` lists 240 quarters; a hizb is every fourth quarter, so hizb h starts at
  quarter (h-1)*4 + 1. This keeps page/hizb/rub' boundaries on the same provenance and
  in one artefact instead of tables that could drift. The rub' (quarter) spans are
  emitted too, because the mini-player's "play until" offers a quarter-Hizb stop.

Usage:
    python3 tools/build-mushaf-index.py            # uses ./ignore-scripts/cache
    python3 tools/build-mushaf-index.py --offline  # fail instead of downloading
"""

from __future__ import annotations

import argparse
import hashlib
import json
import pathlib
import sys
import urllib.request
import xml.etree.ElementTree as ET

REPO = pathlib.Path(__file__).resolve().parents[3]  # …/Hawraa
CACHE = REPO / "ignore-scripts" / "cache" / "quran"
OUT = pathlib.Path(__file__).resolve().parents[1] / "app/src/main/assets/quran/mushaf-index.json"

SOURCE_URL = "https://tanzil.net/res/text/metadata/quran-data.xml"
SCHEMA_VERSION = 1

# The same Hafs 'an 'Asim surah lengths the app pins in AyahNumbering.kt.
AYAH_COUNTS = [
    7, 286, 200, 176, 120, 165, 206, 75, 129, 109, 123, 111, 43, 52, 99, 128, 111, 110, 98,
    135, 112, 78, 118, 64, 77, 227, 93, 88, 69, 60, 34, 30, 73, 54, 45, 83, 182, 88, 75, 85,
    54, 53, 89, 59, 37, 35, 38, 29, 18, 45, 60, 49, 62, 55, 78, 96, 29, 22, 24, 13, 14, 11,
    11, 18, 12, 12, 30, 52, 52, 44, 28, 28, 20, 56, 40, 31, 50, 40, 46, 42, 29, 19, 36, 25,
    22, 17, 19, 26, 30, 20, 15, 21, 11, 8, 8, 19, 5, 8, 8, 11, 11, 8, 3, 9, 5, 4, 7, 3, 6, 3,
    5, 4, 5, 6,
]


def fetch(offline: bool) -> bytes:
    CACHE.mkdir(parents=True, exist_ok=True)
    path = CACHE / "quran-data.xml"
    if path.exists():
        return path.read_bytes()
    if offline:
        sys.exit(f"missing cached source {path} and --offline was given")
    print(f"  downloading {SOURCE_URL}")
    req = urllib.request.Request(SOURCE_URL, headers={"User-Agent": "hawraa-content-builder/2"})
    with urllib.request.urlopen(req, timeout=120) as resp:
        data = resp.read()
    path.write_bytes(data)
    return data


def global_ayah(surah: int, ayah: int) -> int:
    if not (1 <= surah <= 114) or not (1 <= ayah <= AYAH_COUNTS[surah - 1]):
        raise SystemExit(f"invalid ayah {surah}:{ayah}")
    return sum(AYAH_COUNTS[: surah - 1]) + ayah


def surah_ayah(global_index: int) -> tuple[int, int]:
    if not (1 <= global_index <= sum(AYAH_COUNTS)):
        raise SystemExit(f"invalid global ayah {global_index}")
    remaining = global_index
    for index, count in enumerate(AYAH_COUNTS, start=1):
        if remaining <= count:
            return index, remaining
        remaining -= count
    raise SystemExit(f"unreachable: {global_index}")


def build_spans(starts: list[tuple[int, int]], count: int) -> list[dict]:
    """Turn [`count`] first-verse coordinates into `{index, from, to, ayahCount}` spans."""
    if len(starts) != count:
        raise SystemExit(f"expected {count} starts, got {len(starts)}")
    end_global = sum(AYAH_COUNTS)
    starts_global = [global_ayah(s, a) for (s, a) in starts]
    if starts_global[0] != 1:
        raise SystemExit(f"first division must start at 1:1, got {starts[0]}")
    for previous, current in zip(starts_global, starts_global[1:]):
        if current <= previous:
            raise SystemExit(f"starts not strictly increasing: {previous} then {current}")
    spans = []
    for index in range(count):
        from_surah, from_ayah = starts[index]
        from_global = starts_global[index]
        to_global = starts_global[index + 1] - 1 if index + 1 < count else end_global
        to_surah, to_ayah = surah_ayah(to_global)
        spans.append(
            {
                "index": index + 1,
                "fromSurah": from_surah,
                "fromAyah": from_ayah,
                "toSurah": to_surah,
                "toAyah": to_ayah,
                "ayahCount": to_global - from_global + 1,
            }
        )
    # Contiguous, gap-free, overlap-free coverage of the whole mushaf.
    covered = 0
    cursor = 1
    for span in spans:
        start = global_ayah(span["fromSurah"], span["fromAyah"])
        end = global_ayah(span["toSurah"], span["toAyah"])
        if start != cursor:
            raise SystemExit(f"gap/overlap at division {span['index']}: expected start {cursor}, got {start}")
        covered += span["ayahCount"]
        cursor = end + 1
    if covered != end_global:
        raise SystemExit(f"coverage {covered} != {end_global}")
    return spans


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--offline", action="store_true")
    args = ap.parse_args()

    raw = fetch(args.offline)
    root = ET.fromstring(raw)

    page_rows = root.findall("./pages/page")
    quarter_rows = root.findall("./hizbs/quarter")
    if len(page_rows) != 604:
        raise SystemExit(f"expected 604 pages, got {len(page_rows)}")
    if len(quarter_rows) != 240:
        raise SystemExit(f"expected 240 quarters, got {len(quarter_rows)}")

    page_starts = [(int(p.get("sura")), int(p.get("aya"))) for p in page_rows]
    quarter_starts = [(int(q.get("sura")), int(q.get("aya"))) for q in quarter_rows]
    hizb_starts = [quarter_starts[(h - 1) * 4] for h in range(1, 61)]

    pages = build_spans(page_starts, 604)
    quarters = build_spans(quarter_starts, 240)
    hizbs = build_spans(hizb_starts, 60)

    payload = {
        "schemaVersion": SCHEMA_VERSION,
        "mushaf": "madani-604",
        "source": {
            "name": "Tanzil Quran metadata (quran-data.xml)",
            "url": SOURCE_URL,
            "license": "CC BY — Copyright (C) 2008-2009 Tanzil.info",
            "sha256": hashlib.sha256(raw).hexdigest(),
        },
        "pageCount": 604,
        "hizbCount": 60,
        "quarterCount": 240,
        "pages": pages,
        "hizbs": hizbs,
        "quarters": quarters,
    }

    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text(json.dumps(payload, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    print(
        f"wrote {OUT.relative_to(REPO)} — {len(pages)} pages, {len(hizbs)} hizbs, "
        f"{len(quarters)} quarters, {OUT.stat().st_size} bytes · page 1 = "
        f"{pages[0]['fromSurah']}:{pages[0]['fromAyah']}"
        f"–{pages[0]['toSurah']}:{pages[0]['toAyah']} · page 604 = "
        f"{pages[-1]['fromSurah']}:{pages[-1]['fromAyah']}–{pages[-1]['toSurah']}:{pages[-1]['toAyah']}"
        f" · hizb 60 starts {hizbs[-1]['fromSurah']}:{hizbs[-1]['fromAyah']}"
        f" · rub' 1 = {quarters[0]['fromSurah']}:{quarters[0]['fromAyah']}"
    )


if __name__ == "__main__":
    main()
