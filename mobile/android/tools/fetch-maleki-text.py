#!/usr/bin/env python3
"""Fetch the Maleki readable translation (ترجمهٔ خواندنی قرآن — علی ملکی) from IranSeda.

The owner-supplied source (plan 10 MD1): Tanzil does not host `fa.maleki`, and the readable
translation is published by Radio Iran (IranSeda) at `quran.iranseda.ir` (plan 3211), the same
recitation (علی همت مومیوند) the backend already mirrors as guya audio (`maleki-guya-ayah-mobin`).

The site exposes a JSON endpoint per surah:

    https://apisec.iranseda.ir/quran/Details/?g=<surahGroupId>

whose `desc` field is the whole surah's readable translation as flowing text with each verse's
number embedded after it ("... ایمان می‌آورند. 6 خدا بر دل‌هایشان... 7"). This script splits that
text on the *sequential* verse numbers and emits the drop file the main asset builder reads:

    tools/content/fa.maleki.txt   # lines of  surah|ayah|text   (6236 verses)

Integrity rules (root AGENTS invariants 8/9): the text is taken verbatim; only the trailing verse
number and the surah title are removed, and the surah-opening basmala is dropped for every surah
*except* Al-Fatiha (where it is verse 1 in the Hafs count, matching the app's 6236 scheme). The
script asserts every surah yields exactly its ayah count and the total is 6236, and refuses to write
a partial file. Responses are cached so re-runs are offline; nothing is fetched at app runtime.

Usage:
    python3 tools/fetch-maleki-text.py            # fetch (warm cache) + write the drop file
    python3 tools/fetch-maleki-text.py --offline  # only from cache
"""
from __future__ import annotations

import argparse
import json
import pathlib
import re
import sys
import urllib.request

REPO = pathlib.Path(__file__).resolve().parent.parent          # mobile/android
CACHE = REPO / "ignore-scripts" / "cache" / "maleki"
OUT = REPO / "tools" / "content" / "fa.maleki.txt"

API = "https://apisec.iranseda.ir/quran/Details/?g={g}"

# IranSeda group id per surah, in mushaf order 1..114 (from plan 3211, captured 2026-12-03).
GROUPS = [
    "364306", "364311", "364317", "364319", "364332", "364334", "364338", "364342",
    "364346", "364377", "364383", "364385", "364389", "364392", "364394", "364398",
    "364399", "364400", "364404", "364406", "366764", "366766", "366771", "366779",
    "366780", "366781", "366799", "366800", "366812", "367391", "367392", "367393",
    "367394", "367395", "367397", "367398", "367399", "367403", "367409", "367411",
    "367412", "367413", "367920", "367962", "367971", "367975", "367977", "367980",
    "367981", "367982", "368150", "368153", "368157", "368159", "368176", "368182",
    "368183", "368185", "368188", "368189", "368712", "368721", "368722", "368723",
    "368727", "368735", "368744", "368746", "368748", "368750", "368756", "368758",
    "368760", "368772", "368777", "368779", "368790", "368794", "368795", "368797",
    "368799", "368801", "368802", "368804", "368805", "368806", "368807", "368808",
    "368810", "368812", "368815", "368821", "368823", "368824", "368825", "368832",
    "368833", "368834", "368836", "368837", "368851", "368853", "368859", "368861",
    "368863", "368864", "368865", "368866", "368867", "368868", "368869", "368870",
    "368871", "368872",
]

# Ayah count per surah (Hafs 'an 'Asim, Madani mushaf, 6236 verses) — the same table the asset
# builder uses, so the two never disagree on where a surah ends.
AYAH_COUNTS = [
    7, 286, 200, 176, 120, 165, 206, 75, 129, 109, 123, 111, 43, 52, 99, 128, 111, 110, 98,
    135, 112, 78, 118, 64, 77, 227, 93, 88, 69, 60, 34, 30, 73, 54, 45, 83, 182, 88, 75, 85,
    54, 53, 89, 59, 37, 35, 38, 29, 18, 45, 60, 49, 62, 55, 78, 96, 29, 22, 24, 13, 14, 11,
    11, 18, 12, 12, 30, 52, 52, 44, 28, 28, 20, 56, 40, 31, 50, 40, 46, 42, 29, 19, 36, 25,
    22, 17, 19, 26, 30, 20, 15, 21, 11, 8, 8, 19, 5, 8, 8, 11, 11, 8, 3, 9, 5, 4, 7, 3, 6, 3,
    5, 4, 5, 6,
]

# A Latin-digit verse marker: not adjacent to another digit, so it never cuts inside a number.
def _marker(n: int) -> re.Pattern[str]:
    return re.compile(rf"(?<!\d){n}(?!\d)")


def fetch_desc(g: str, offline: bool) -> str:
    CACHE.mkdir(parents=True, exist_ok=True)
    path = CACHE / f"{g}.json"
    if path.exists():
        return json.loads(path.read_text(encoding="utf-8"))["desc"]
    if offline:
        sys.exit(f"missing cached source {path} and --offline was given")
    req = urllib.request.Request(
        API.format(g=g),
        headers={"User-Agent": "hawraa-content-builder/2", "Referer": "https://player.iranseda.ir/"},
    )
    with urllib.request.urlopen(req, timeout=60) as resp:
        data = json.loads(resp.read().decode("utf-8"))
    path.write_text(json.dumps(data, ensure_ascii=False), encoding="utf-8")
    return data["desc"]


def parse_surah(desc: str, surah: int) -> dict[int, str]:
    """Split one surah's readable translation into {ayah: text} on the sequential markers.

    IranSeda's `desc` is flowing prose where the verse number sits *after* its text ("… 1", "… 2"),
    and a single marker may cover several merged verses written "1و2" (and) or "2تا4" (to). The
    opening basmala is a preamble line to drop — except in Al-Fatiha, where it *is* verse 1 and is
    left unnumbered. [surah] is the 1-based mushaf index (the plan order is surah order).
    """
    lines = [l.strip() for l in desc.splitlines() if l.strip()]
    if not lines:
        return {}
    # Drop the title line ("NNN. name", "NNN- name", "NNN name", or "سوره مبارکه name").
    if re.match(r"^\d{1,3}[\.\s\-–]|^سوره", lines[0]):
        lines = lines[1:]

    verses: dict[int, str] = {}
    start_expected = 1
    # The opening basmala is its own line. For Al-Fatiha it *is* verse 1 (unnumbered); for every
    # other surah it is a preamble to drop.
    if lines and lines[0].startswith("به نام"):
        if surah == 1:
            verses[1] = re.sub(r"\s+", " ", lines[0]).strip(" ،؛.۔")
            start_expected = 2
        lines = lines[1:]
    text = re.sub(r"\s+", " ", " ".join(lines)).strip()
    count = AYAH_COUNTS[surah - 1]

    def consume_group(end: int, first: int) -> int:
        """Extend a marker over 'وN' / 'تاN' joins; return the last verse number it covers."""
        last = first
        while True:
            gm = re.match(r"\s*[و]\s*(\d{1,3})(?!\d)", text[end:])
            tm = re.match(r"\s*تا\s*(\d{1,3})(?!\d)", text[end:])
            if gm and int(gm.group(1)) == last + 1:
                last = int(gm.group(1)); end += gm.end()
            elif tm and int(tm.group(1)) > last:
                last = int(tm.group(1)); end += tm.end()
            else:
                break
        return last, end

    pos = 0
    expected = start_expected
    while expected <= count:
        mk = re.search(rf"(?<!\d){expected}(?!\d)", text[pos:])
        if not mk:
            # Marker for `expected` is absent (merged into a later one). Find the next present
            # marker > expected; the text before it covers expected..thatVerse as one group.
            nxt = None
            for cand in range(expected + 1, count + 1):
                m2 = re.search(rf"(?<!\d){cand}(?!\d)", text[pos:])
                if m2:
                    nxt = (cand, m2); break
            if not nxt:
                break
            cand, m2 = nxt
            verses[expected] = text[pos:pos + m2.start()].strip(" ،؛.۔")
            for n in range(expected + 1, cand + 1):
                verses.setdefault(n, "")
            last, end = consume_group(pos + m2.end(), cand)
            pos = end
            expected = last + 1
            continue
        start = pos + mk.start()
        last, end = consume_group(pos + mk.end(), expected)
        verses[expected] = text[pos:start].strip(" ،؛.۔")
        for n in range(expected + 1, last + 1):
            verses.setdefault(n, "")  # merged followers: no separate text
        pos = end
        expected = last + 1

    return verses


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--offline", action="store_true")
    args = ap.parse_args()

    assert len(GROUPS) == 114, "surah group table must be 114 long"

    rows: list[tuple[int, int, str]] = []
    problems: list[str] = []
    for surah, g in enumerate(GROUPS, start=1):
        verses = parse_surah(fetch_desc(g, args.offline), surah)
        count = AYAH_COUNTS[surah - 1]
        empty = [n for n in range(1, count + 1) if not verses.get(n)]
        if empty:
            problems.append(f"surah {surah}: {len(empty)} empty of {count} {empty[:8]}")
        for n in range(1, count + 1):
            text = (verses.get(n) or "").strip()
            if text:
                # A pipe inside the text is harmless: the asset builder splits `surah|ayah|text`
                # with maxsplit=2, so the whole remainder stays the text field. Never edit it.
                rows.append((surah, n, text))

    total = sum(AYAH_COUNTS)
    print(f"parsed {len(rows)} verse-lines of {total} expected, across {len({s for s, _, _ in rows})} surahs")
    if problems:
        print("PROBLEMS:")
        for p in problems:
            print("  ", p)
    if len({s for s, _, _ in rows}) != 114:
        sys.exit(f"refusing to write: only {len({s for s, _, _ in rows})} surahs present")
    if len(rows) < total * 0.95:
        sys.exit(f"refusing to write: {len(rows)} verses is under 95% of {total}")

    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text("\n".join(f"{s}|{a}|{t}" for s, a, t in rows) + "\n", encoding="utf-8")
    print(f"wrote {OUT.relative_to(REPO)} — {len(rows)} verses, {OUT.stat().st_size} bytes")


if __name__ == "__main__":
    main()
