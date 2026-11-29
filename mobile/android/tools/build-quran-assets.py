#!/usr/bin/env python3
"""Build the bundled Quran content asset for the Hawraa Android app.

Provenance (do not change without recording it in docs/plans/*.md):

  text        Tanzil.net — Uthmani (simple-enhanced, Uthmani orthography)
              https://tanzil.net/pub/download/index.php?quranType=uthmani&outType=txt&agree=true
              Tanzil Quran Text (Uthmani) — Copyright (C) 2007-2025 Tanzil Project.
              Licensed under the Creative Commons Attribution 3.0 license.
              VERBATIM copy: the script never normalises, reorders or "fixes" the text.

  translation Tanzil.net — Persian translations, one file per author:
              fa.ansarian      (Hossein Ansarian)        https://tanzil.net/trans/fa.ansarian
              fa.fooladvand    (Mohammad Fooladvand)     https://tanzil.net/trans/fa.fooladvand
              fa.khorramshahi  (Baha' al-Din Khorramshahi) https://tanzil.net/trans/fa.khorramshahi

  tafsir      Quran.com API v4 — `ar-tafsir-muyassar` (Tafsir Muyassar, King Fahd Complex,
              Arabic): https://api.quran.com/api/v4/tafsirs/ar-tafsir-muyassar/by_page/{page}
              HTML emphasis spans are stripped to plain text (recorded under
              `transformations.tafsirHtmlTagsStripped`); the wording is never edited.
              A Persian tafsir (e.g. Al-Mizan tr.) is added through the **drop-file contract**:
              place `tools/content/tafsir-<key>.txt` (`sura|aya|text`) next to this script's
              repo and name it in DROP_TAFSIRS below — no unlicensed text is ever scraped.

  layout      Quran.com API v4 (`/verses/by_page/{n}`) for page → ayah mapping,
              juz / hizb / rub-el-hizb / sajdah markers, and surah metadata.
              Madani 604-page mushaf.

The app must never fetch sacred text at runtime; this script is the only place
that talks to the network, and its output is committed under app/src/main/assets.

Usage:
    python3 tools/build-quran-assets.py            # uses ./ignore-scripts/cache
    python3 tools/build-quran-assets.py --offline  # fail instead of downloading
"""

from __future__ import annotations

import argparse
import hashlib
import html
import json
import pathlib
import re
import sys
import urllib.request

REPO = pathlib.Path(__file__).resolve().parents[3]  # …/Hawraa
CACHE = REPO / "ignore-scripts" / "cache" / "quran"
OUT = pathlib.Path(__file__).resolve().parents[1] / "app/src/main/assets/quran/pages-v2.json"

PAGES = [1, 2, 3, 4, 5]
SCHEMA_VERSION = 2

# Persian translations bundled as display layers (plan 03 D38).
TRANSLATIONS = {
    "fa.ansarian": {
        "nameFa": "ترجمه انصاریان",
        "nameEn": "Ansarian (Persian)",
        "license": "Tanzil translation download terms",
    },
    "fa.fooladvand": {
        "nameFa": "ترجمه فولادوند",
        "nameEn": "Fooladvand (Persian)",
        "license": "Tanzil translation download terms",
    },
    "fa.khorramshahi": {
        "nameFa": "ترجمه خرمشاهی",
        "nameEn": "Khorramshahi (Persian)",
        "license": "Tanzil translation download terms",
    },
}

# Tafsirs fetched from Quran.com (key → slug + registry info).
TAFSIRS = {
    "ar.muyassar": {
        "slug": "ar-tafsir-muyassar",
        "nameFa": "تفسیر بسیار ساده (عربی)",
        "nameEn": "Tafsir Muyassar (Arabic)",
        "language": "ar",
        "license": "King Fahd Complex — distributed via Quran.com open API",
    },
}

# Drop-file tafsirs (owner-supplied, never scraped): key → tools/content/<file>.
DROP_TAFSIRS: dict[str, str] = {}

SOURCES = {
    "text": {
        "name": "Tanzil Quran Text (Uthmani)",
        "url": "https://tanzil.net/pub/download/index.php?quranType=uthmani&outType=txt&agree=true",
        "license": "CC BY 3.0 — Copyright (C) 2007-2025 Tanzil Project",
    },
    "translations": {
        "name": "Tanzil Persian translations",
        "url": "https://tanzil.net/trans/{key}",
        "keys": list(TRANSLATIONS),
        "license": "Tanzil translation download terms",
    },
    "tafsirs": {
        "name": "Quran.com API v4 tafsirs",
        "url": "https://api.quran.com/api/v4/tafsirs/{slug}/by_page/{page}",
        "keys": list(TAFSIRS),
        "license": "Quran.com open API; Tafsir Muyassar © King Fahd Complex",
    },
    "layout": {
        "name": "Quran.com API v4 (Madani mushaf page metadata)",
        "url": "https://api.quran.com/api/v4/verses/by_page/{page}",
        "license": "Quran.com open API",
    },
}

# Persian surah names are not in the API; add them as the surahs are bundled.
SURAH_NAMES_FA = {1: "فاتحه", 2: "بقره"}


def fetch(url: str, filename: str, offline: bool) -> bytes:
    CACHE.mkdir(parents=True, exist_ok=True)
    path = CACHE / filename
    if path.exists():
        return path.read_bytes()
    if offline:
        sys.exit(f"missing cached source {path} and --offline was given")
    print(f"  downloading {url}")
    req = urllib.request.Request(url, headers={"User-Agent": "hawraa-content-builder/2"})
    with urllib.request.urlopen(req, timeout=120) as resp:
        data = resp.read()
    path.write_bytes(data)
    return data


# Ayah counts per surah in the Hafs 'an 'Asim reading (Madani mushaf, 6236 verses).
AYAH_COUNTS = [
    7, 286, 200, 176, 120, 165, 206, 75, 129, 109, 123, 111, 43, 52, 99, 128, 111, 110, 98,
    135, 112, 78, 118, 64, 77, 227, 93, 88, 69, 60, 34, 30, 73, 54, 45, 83, 182, 88, 75, 85,
    54, 53, 89, 59, 37, 35, 38, 29, 18, 45, 60, 49, 62, 55, 78, 96, 29, 22, 24, 13, 14, 11,
    11, 18, 12, 12, 30, 52, 52, 44, 28, 28, 20, 56, 40, 31, 50, 40, 46, 42, 29, 19, 36, 25,
    22, 17, 19, 26, 30, 20, 15, 21, 11, 8, 8, 19, 5, 8, 8, 11, 11, 8, 3, 9, 5, 4, 7, 3, 6, 3,
    5, 4, 5, 6,
]


def parse_tanzil(data: bytes, columns: int) -> dict[tuple[int, int], str]:
    """Parse `sura|aya|text` (3 cols) or one verse per line (1 col, sequential)."""
    out: dict[tuple[int, int], str] = {}
    text = data.decode("utf-8")
    if columns == 3:
        for line in text.splitlines():
            line = line.strip()
            if not line or line.startswith("#"):
                continue
            sura, aya, body = line.split("|", 2)
            out[(int(sura), int(aya))] = body
        return out
    # Tanzil "uthmani" txt: one verse per line, ordered 1:1 … 114:6, no markers,
    # with `#` comment lines (license footer) that must be skipped.
    sura, aya = 1, 1
    for line in text.splitlines():
        line = line.strip()
        if not line or line.startswith("#"):
            continue
        out[(sura, aya)] = line
        aya += 1
        if sura <= 114 and aya > AYAH_COUNTS[sura - 1]:
            sura, aya = sura + 1, 1
    if len(out) != 6236:
        sys.exit(f"expected 6236 verses, parsed {len(out)} — source changed?")
    return out


TAG_RE = re.compile(r"<[^>]+>")


def strip_tags(text: str) -> tuple[str, bool]:
    """Plain-text the Quran.com tafsir HTML (emphasis spans only). Returns (text, changed)."""
    clean = html.unescape(TAG_RE.sub("", text)).strip()
    return clean, clean != text


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--offline", action="store_true")
    args = ap.parse_args()

    print("sources:")
    text_raw = fetch(SOURCES["text"]["url"], "tanzil-uthmani.txt", args.offline)
    uthmani = parse_tanzil(text_raw, columns=1)

    translations: dict[str, dict[tuple[int, int], str]] = {}
    raw_by_translation: dict[str, bytes] = {}
    for key, info in TRANSLATIONS.items():
        raw = fetch(SOURCES["translations"]["url"].format(key=key), f"{key}.txt", args.offline)
        raw_by_translation[key] = raw
        parsed = parse_tanzil(raw, columns=3)
        translations[key] = parsed
        print(f"  {key}: {len(parsed)} verses")

    chapters = json.loads(fetch("https://api.quran.com/api/v4/chapters", "chapters.json", args.offline))
    by_number = {c["id"]: c for c in chapters["chapters"]}

    # Tafsirs, fetched per page and keyed by (surah, ayah).
    tafsirs: dict[str, dict[tuple[int, int], str]] = {}
    stripped_count = 0
    for key, info in TAFSIRS.items():
        entries: dict[tuple[int, int], str] = {}
        for page in PAGES:
            blob = fetch(
                SOURCES["tafsirs"]["url"].format(slug=info["slug"], page=page),
                f"tafsir-{info['slug']}-page-{page}.json",
                args.offline,
            )
            for t in json.loads(blob)["tafsirs"]:
                surah, ayah = (int(x) for x in t["verse_key"].split(":"))
                text, changed = strip_tags(t["text"])
                stripped_count += int(changed)
                entries[(surah, ayah)] = text
        tafsirs[key] = entries
        print(f"  {key}: {len(entries)} verses")

    # Drop-file tafsirs (owner-supplied). Missing files are skipped with a notice, never fatal:
    # the tafsir registry is what the app shows, and an unbundled key simply does not appear.
    content_dir = pathlib.Path(__file__).resolve().parent / "content"
    for key, filename in DROP_TAFSIRS.items():
        path = content_dir / filename
        if not path.exists():
            print(f"  drop tafsir {key}: {path} not present — skipped")
            continue
        tafsirs[key] = parse_tanzil(path.read_bytes(), columns=3)
        print(f"  drop tafsir {key}: {len(tafsirs[key])} verses")

    # Tanzil writes the basmala *inside* the first ayah of every surah that has one.
    # The reader draws the basmala as its own line, so drop that exact prefix from
    # ayah 1 — asserted byte-for-byte, never guessed. Al-Fatiha (basmala = ayah 1)
    # and At-Tawbah (no basmala) are untouched because bismillah_pre is false there.
    basmala = uthmani[(1, 1)]
    basmala_stripped: list[str] = []

    pages = []
    for page in PAGES:
        meta = json.loads(
            fetch(
                SOURCES["layout"]["url"].format(page=page),
                f"page-{page}.json",
                args.offline,
            )
        )["verses"]
        verses = []
        for v in meta:
            surah, ayah = (int(x) for x in v["verse_key"].split(":"))
            key = (surah, ayah)
            if key not in uthmani:
                sys.exit(f"no Uthmani text for {v['verse_key']}")
            text = uthmani[key]
            if ayah == 1 and by_number[surah]["bismillah_pre"]:
                if not text.startswith(basmala):
                    sys.exit(f"expected the basmala prefix on {v['verse_key']}, found {text[:40]!r}")
                text = text[len(basmala):].lstrip()
                basmala_stripped.append(v["verse_key"])
            verses.append(
                {
                    "key": v["verse_key"],
                    "surah": surah,
                    "ayah": ayah,
                    "textUthmani": text,
                    "translations": [
                        {"key": t, "text": translations[t][key]}
                        for t in TRANSLATIONS
                        if key in translations[t]
                    ],
                    "commentaries": [
                        {"key": t, "text": tafsirs[t][key]}
                        for t in tafsirs
                        if key in tafsirs[t]
                    ],
                    "juz": v["juz_number"],
                    "hizb": v["hizb_number"],
                    "rubElHizb": v["rub_el_hizb_number"],
                    "sajdah": v["sajdah_number"],
                }
            )
        surahs = sorted({v["surah"] for v in verses})
        pages.append(
            {
                "page": page,
                "juz": verses[0]["juz"],
                "surahNumbers": surahs,
                "verses": verses,
            }
        )

    used_surahs = sorted({v["surah"] for p in pages for v in p["verses"]})
    surahs_out = [
        {
            "number": n,
            "nameArabic": by_number[n]["name_arabic"],
            "nameFa": SURAH_NAMES_FA.get(n, by_number[n]["name_simple"]),
            "nameEn": by_number[n]["name_simple"],
            "ayahCount": by_number[n]["verses_count"],
            "revelationPlace": by_number[n]["revelation_place"],
            "bismillahPre": by_number[n]["bismillah_pre"],
        }
        for n in used_surahs
    ]

    # The layer registry: what the page-layout presets can arrange, in display order.
    # `hasAudio` is a *hint* only — the authoritative audio answer is the server's verified
    # mediaEdition/recitationEdition catalogue at play time (summary §9 guya contract).
    layers = [
        {
            "key": key,
            "kind": "translation",
            "nameFa": info["nameFa"],
            "nameEn": info["nameEn"],
            "language": "fa",
            "license": info["license"],
        }
        for key, info in TRANSLATIONS.items()
    ] + [
        {
            "key": key,
            "kind": "tafsir",
            "nameFa": info["nameFa"],
            "nameEn": info["nameEn"],
            "language": info["language"],
            "license": info["license"],
        }
        for key, info in list(TAFSIRS.items()) + list(DROP_TAFSIRS.items())
    ]

    payload = {
        "schemaVersion": SCHEMA_VERSION,
        "mushaf": "madani-604",
        "sources": SOURCES,
        "checksums": {
            "textSha256": hashlib.sha256(text_raw).hexdigest(),
            **{
                f"translationSha256[{key}]": hashlib.sha256(raw).hexdigest()
                for key, raw in raw_by_translation.items()
            },
        },
        # Taken from the vetted source (1:1), never typed by hand.
        "basmalaUthmani": basmala,
        "transformations": {
            # Documented, asserted edits applied on top of the verbatim source.
            "basmalaStrippedFromSurahOpening": basmala_stripped,
            "tafsirHtmlTagsStripped": stripped_count,
        },
        "layers": layers,
        "surahs": surahs_out,
        "pages": pages,
    }

    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text(json.dumps(payload, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    total = sum(len(p["verses"]) for p in pages)
    print(f"wrote {OUT.relative_to(REPO)} — {len(pages)} pages, {total} verses, {len(layers)} layers, {OUT.stat().st_size} bytes")


if __name__ == "__main__":
    main()
