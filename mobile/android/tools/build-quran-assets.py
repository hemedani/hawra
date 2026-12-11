#!/usr/bin/env python3
"""Build the bundled Quran content asset for the Hawraa Android app.

Provenance (do not change without recording it in docs/plans/*.md):

  text        Quran.com API v4 — `qpc_hafs`: the **KFGQPC Hafs** (Uthmanic script) text of
              the Madinah mushaf, https://api.quran.com/api/v4/quran/verses/qpc_hafs
              © King Fahd Glorious Quran Printing Complex, served through the Quran.com
              open API. This is the rasm the printed Madinah mushaf uses and the one the
              owner's reference app (Inoor, quran.inoor.ir) shows: it carries the
              sajavandi/waqf signs (ۖ ۗ ۘ ۙ ۚ ۛ ۜ) that Tanzil's Uthmani text omits, and it
              writes the sukun as U+06E1. Four edits only: drop the ayah-number suffix the
              API appends to every verse (`\u00a0٧٢`), which the reader draws itself;
              re-encode the QPC tanwin signs (U+065E/U+0656/U+0657) as the open dammatan,
              open kasratan and open fathatan (U+08F1/U+08F2/U+08F0) that the owner's
              reference app prints; and attach the 68 prohibited-stop marks (لا, U+06D9)
              that Tanzil's Uthmani text carries but this payload drops, using the
              precomputed anchors in `tools/waqf_mamnu.py`.
              The rest of the old Tanzil Uthmani text is retired: it lacked the waqf layer
              and spelled rasm words with daggers where the mushaf prints an alef.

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
import concurrent.futures
import hashlib
import html
import json
import pathlib
import re
import sys
import time
import unicodedata
import urllib.request

from waqf_mamnu import SIGNS as WAQF_MAMNU

REPO = pathlib.Path(__file__).resolve().parents[3]  # …/Hawraa
CACHE = REPO / "ignore-scripts" / "cache" / "quran"
ASSETS = pathlib.Path(__file__).resolve().parents[1] / "app/src/main/assets/quran"
OUT = ASSETS / "pages-v2.json"
CATALOGUE_OUT = ASSETS / "content-catalogue.json"
PACKS_OUT = REPO / "back" / "uploads" / "content"

PAGES = list(range(1, 605))
SCHEMA_VERSION = 2
PACK_SCHEMA_VERSION = 1
CATALOGUE_SCHEMA_VERSION = 1

# The written translations bundled in the APK (plan 09 AD38, extended by plan 10 MD1): the reader
# reads text + Ansarian + Maleki with nothing downloaded. Everything else is a download-only pack.
# A bundled key whose source is a **drop file** (`"drop"`) is *optional*: it is bundled only when the
# owner has placed `tools/content/<file>` (the same contract as the Persian tafsirs). Absent file →
# the base bundles Ansarian only and the build logs a notice; it never fails and never scrapes.
BUNDLED_TRANSLATIONS = {"fa.ansarian", "fa.maleki"}

# Persian translations. The bundled ones ship inline; the rest are download-only packs. A `"drop"`
# entry is read from tools/content/<file> (`sura|aya|text`) instead of being fetched from Tanzil.
TRANSLATIONS = {
    "fa.ansarian": {
        "nameFa": "ترجمه انصاریان",
        "nameEn": "Ansarian (Persian)",
        "license": "Tanzil translation download terms",
        "sourceUrl": "https://tanzil.net/trans/fa.ansarian",
    },
    # ترجمهٔ خواندنی قرآن — علی ملکی (Ali Maleki). Not on Tanzil; the owner supplies the licensed
    # text at tools/content/fa.maleki.txt. Its guya audio (fa.maleki) is already mirrored in the
    # backend; the text is the only piece that arrives this way.
    "fa.maleki": {
        "nameFa": "ترجمهٔ خواندنی ملکی",
        "nameEn": "Maleki (Persian)",
        "license": "Owner-supplied — ترجمهٔ خواندنی قرآن (علی ملکی)",
        "sourceUrl": "https://qurantr.com/",
        "drop": "fa.maleki.txt",
    },
    "fa.fooladvand": {
        "nameFa": "ترجمه فولادوند",
        "nameEn": "Fooladvand (Persian)",
        "license": "Tanzil translation download terms",
        "sourceUrl": "https://tanzil.net/trans/fa.fooladvand",
    },
    "fa.khorramshahi": {
        "nameFa": "ترجمه خرمشاهی",
        "nameEn": "Khorramshahi (Persian)",
        "license": "Tanzil translation download terms",
        "sourceUrl": "https://tanzil.net/trans/fa.khorramshahi",
    },
}

# Tafsirs fetched from Quran.com (key → slug + registry info). All are download-only packs.
TAFSIRS = {
    "ar.muyassar": {
        "slug": "ar-tafsir-muyassar",
        "nameFa": "تفسیر بسیار ساده (عربی)",
        "nameEn": "Tafsir Muyassar (Arabic)",
        "language": "ar",
        "license": "King Fahd Complex — distributed via Quran.com open API",
        "sourceUrl": "https://api.quran.com/api/v4/tafsirs/ar-tafsir-muyassar",
    },
}

# Drop-file tafsirs (owner-supplied, never scraped): key → tools/content/<file>.
DROP_TAFSIRS: dict[str, str] = {}

SOURCES = {
    "text": {
        "name": "KFGQPC Hafs Uthmani text (Madinah mushaf) via Quran.com API v4",
        "url": "https://api.quran.com/api/v4/quran/verses/qpc_hafs",
        "license": "© King Fahd Glorious Quran Printing Complex — served by the Quran.com open API",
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

# Persian surah names (the Quran.com chapter payload is Arabic/English only).
SURAH_NAMES_FA = {
    1: "فاتحه", 2: "بقره", 3: "آل‌عمران", 4: "نساء", 5: "مائده", 6: "انعام",
    7: "اعراف", 8: "انفال", 9: "توبه", 10: "یونس", 11: "هود", 12: "یوسف",
    13: "رعد", 14: "ابراهیم", 15: "حجر", 16: "نحل", 17: "اسراء", 18: "کهف",
    19: "مریم", 20: "طه", 21: "انبیا", 22: "حج", 23: "مؤمنون", 24: "نور",
    25: "فرقان", 26: "شعراء", 27: "نمل", 28: "قصص", 29: "عنکبوت", 30: "روم",
    31: "لقمان", 32: "سجده", 33: "احزاب", 34: "سبأ", 35: "فاطر", 36: "یس",
    37: "صافات", 38: "ص", 39: "زمر", 40: "غافر", 41: "فصلت", 42: "شوری",
    43: "زخرف", 44: "دخان", 45: "جاثیه", 46: "احقاف", 47: "محمد", 48: "فتح",
    49: "حجرات", 50: "ق", 51: "ذاریات", 52: "طور", 53: "نجم", 54: "قمر",
    55: "الرحمن", 56: "واقعه", 57: "حدید", 58: "مجادله", 59: "حشر",
    60: "ممتحنه", 61: "صف", 62: "جمعه", 63: "منافقون", 64: "تغابن", 65: "طلاق",
    66: "تحریم", 67: "ملک", 68: "قلم", 69: "حاقه", 70: "معارج", 71: "نوح",
    72: "جن", 73: "مزمل", 74: "مدثر", 75: "قیامت", 76: "انسان", 77: "مرسلات",
    78: "نبأ", 79: "نازعات", 80: "عبس", 81: "تکویر", 82: "انفطار", 83: "مطففین",
    84: "انشقاق", 85: "بروج", 86: "طارق", 87: "اعلی", 88: "غاشیه", 89: "فجر",
    90: "بلد", 91: "شمس", 92: "لیل", 93: "ضحی", 94: "شرح", 95: "تین", 96: "علق",
    97: "قدر", 98: "بینه", 99: "زلزله", 100: "عادیات", 101: "قارعه",
    102: "تکاثر", 103: "عصر", 104: "همزه", 105: "فیل", 106: "قریش",
    107: "ماعون", 108: "کوثر", 109: "کافرون", 110: "نصر", 111: "مسد",
    112: "اخلاص", 113: "فلق", 114: "ناس",
}


def fetch(url: str, filename: str, offline: bool) -> bytes:
    CACHE.mkdir(parents=True, exist_ok=True)
    path = CACHE / filename
    if path.exists():
        return path.read_bytes()
    if offline:
        sys.exit(f"missing cached source {path} and --offline was given")
    print(f"  downloading {url}")
    last: Exception | None = None
    for attempt in range(5):
        try:
            req = urllib.request.Request(url, headers={"User-Agent": "hawraa-content-builder/2"})
            with OPENER.open(req, timeout=120) as resp:
                data = resp.read()
            path.write_bytes(data)
            return data
        except Exception as error:  # noqa: BLE001 — retried; the last one is re-raised
            last = error
            time.sleep(1.5 * (attempt + 1))
    raise last  # type: ignore[misc]


def prefetch(items: list[tuple[str, str]], offline: bool) -> None:
    """Warm the cache concurrently. Each (url, filename) is independent; failures propagate."""
    pending = [(u, f) for u, f in items if not (CACHE / f).exists()]
    if not pending:
        return
    if offline:
        sys.exit(f"missing {len(pending)} cached sources (first: {pending[0][1]}) and --offline was given")
    # The upstream API refuses bursts; four workers plus retries is the sweet spot.
    workers = min(4, len(pending))
    with concurrent.futures.ThreadPoolExecutor(max_workers=workers) as pool:
        list(pool.map(lambda pair: fetch(pair[0], pair[1], offline), pending))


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

# The QPC payload appends the ayah number to every verse after a no-break space
# (`…بَصِيرٌ\u00a0٧٢`). The reader draws its own MahiMark, so the suffix is dropped — and
# only the suffix: the rasm before it is never touched.
AYAH_NUMBER_TAIL = re.compile("\u00a0[\u0660-\u0669]+\\s*$")

# The KFGQPC payload writes dammatan as U+065E, kasratan as U+0656 and *inverted damma*
# fathatan as U+0657. The reference mushaf the owner compares against (Inoor / Ketab Mobin)
# prints the *open* forms U+08F1 (ࣱ), U+08F2 (ࣲ) and U+08F0 (ࣰ) for exactly the same marks —
# 51:6 `لَوَٰقِعࣱ`, 51:8 `قَوۡلࣲ مُّخۡتَلِفࣲ`, 2:262 `مَنࣰّا وَلَآ أَذࣰى`. Same rasm, same
# recitation; only the sign's codepoint changes. Plain fathatan U+064B is already the
# reference form and stays untouched, as does U+06E8 (the small high noon of `نُـۨجِي`,
# not a tanwin at all).
OPEN_TANWIN: dict[str, str] = {"\u065e": "\u08f1", "\u0656": "\u08f2", "\u0657": "\u08f0"}
OPEN_TANWIN_TABLE = str.maketrans(OPEN_TANWIN)
TANWIN_REENCODED: dict[str, int] = {source: 0 for source in OPEN_TANWIN}
WAQF_MAMNU_ATTACHED = 0


def attach_waqf_mamnu(text: str, indices: tuple[int, ...], key: tuple[int, int]) -> str:
    """Attach Tanzil's standalone لا token to the word it is printed above in the mushaf."""
    global WAQF_MAMNU_ATTACHED
    # The QPC payload also uses NBSP (after the sajdah remz of 73:20), so split on *any*
    # whitespace but keep the separators verbatim — only the target word is edited.
    parts = re.split(r"(\s+)", text)
    word_at = [i for i, part in enumerate(parts) if part and not part.isspace()]
    for index in indices:
        if index >= len(word_at) or "\u06d9" in parts[word_at[index]]:
            sys.exit(f"{key}: waqf mamnu anchor {index} is out of range or already marked")
        parts[word_at[index]] += "\u06d9"
        WAQF_MAMNU_ATTACHED += 1
    return "".join(parts)


def parse_qpc_hafs(data: bytes) -> dict[tuple[int, int], str]:
    """`/quran/verses/qpc_hafs` → {(surah, ayah): text}, reference-encoded and number-free."""
    out: dict[tuple[int, int], str] = {}
    for verse in json.loads(data)["verses"]:
        surah, ayah = (int(x) for x in verse["verse_key"].split(":"))
        text = AYAH_NUMBER_TAIL.sub("", verse["text_qpc_hafs"]).strip()
        if not text:
            sys.exit(f"empty QPC text for {verse['verse_key']}")
        for source in OPEN_TANWIN:
            TANWIN_REENCODED[source] += text.count(source)
        text = text.translate(OPEN_TANWIN_TABLE)
        if (surah, ayah) in WAQF_MAMNU:
            text = attach_waqf_mamnu(text, WAQF_MAMNU[(surah, ayah)], (surah, ayah))
        out[(surah, ayah)] = text
    if len(out) != 6236:
        sys.exit(f"expected 6236 verses, parsed {len(out)} — source changed?")
    if WAQF_MAMNU_ATTACHED != sum(len(v) for v in WAQF_MAMNU.values()):
        sys.exit(f"expected {sum(len(v) for v in WAQF_MAMNU.values())} waqf mamnu signs, attached {WAQF_MAMNU_ATTACHED}")
    return out


# The build host may expose a system HTTP proxy (macOS System Configuration) that is not
# running; urllib honours it and fails with ECONNREFUSED while curl bypasses it. The builder
# talks to public APIs directly, so ignore any proxy configuration.
OPENER = urllib.request.build_opener(urllib.request.ProxyHandler({}))

# Combining marks and Uthmani annotation signs. The basmala is identical in base letters at
# every surah opening, but Tanzil prints a shadda variant (95:1, 97:1); comparing base-letter
# sequences keeps the strip exact without ever editing the source text.
_MARK_EXTRA = {"\u0670", "\u06df", "\u06e0", "\u06e5", "\u06e6", "\u06e9", "\u06dd"}


def _is_mark(ch: str) -> bool:
    return unicodedata.category(ch) in ("Mn", "Cf") or ch in _MARK_EXTRA


def _base_letters(text: str) -> str:
    return "".join(ch for ch in text if not _is_mark(ch))


def strip_basmala(text: str, basmala: str) -> str | None:
    """Strip a basmala prefix (same base letters, any marks). None when it is not one."""
    target = _base_letters(basmala)
    seen: list[str] = []
    for index, ch in enumerate(text):
        if _is_mark(ch):
            continue
        seen.append(ch)
        if len(seen) == len(target):
            if "".join(seen) != target:
                return None
            rest = text[index + 1:]
            skip = 0
            while skip < len(rest) and _is_mark(rest[skip]):
                skip += 1
            return rest[skip:].lstrip()
    return None


def strip_tags(text: str) -> tuple[str, bool]:
    """Plain-text the Quran.com tafsir HTML (emphasis spans only). Returns (text, changed)."""
    clean = html.unescape(TAG_RE.sub("", text)).strip()
    return clean, clean != text


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--offline", action="store_true")
    args = ap.parse_args()

    # Warm every network source concurrently. The builder is still the only place that talks
    # to the network; its output is committed under app/src/main/assets.
    page_sources = [
        (SOURCES["layout"]["url"].format(page=page), f"page-{page}.json") for page in PAGES
    ]
    tafsir_sources = [
        (
            SOURCES["tafsirs"]["url"].format(slug=info["slug"], page=page),
            f"tafsir-{info['slug']}-page-{page}.json",
        )
        for info in TAFSIRS.values()
        for page in PAGES
    ]
    print("sources:")
    prefetch(page_sources + tafsir_sources, args.offline)

    text_raw = fetch(SOURCES["text"]["url"], "qpc-hafs.json", args.offline)
    uthmani = parse_qpc_hafs(text_raw)

    content_dir = pathlib.Path(__file__).resolve().parent / "content"
    translations: dict[str, dict[tuple[int, int], str]] = {}
    raw_by_translation: dict[str, bytes] = {}
    for key, info in TRANSLATIONS.items():
        drop = info.get("drop")
        if drop:
            # Owner-supplied text (drop-file contract): read locally, never fetched. An absent file
            # simply omits the layer — an optional bundle must not fail the build.
            path = content_dir / drop
            if not path.exists():
                print(f"  {key}: drop file {path} not present — skipped (optional bundle)")
                continue
            raw = path.read_bytes()
        else:
            raw = fetch(SOURCES["translations"]["url"].format(key=key), f"{key}.txt", args.offline)
        raw_by_translation[key] = raw
        parsed = parse_tanzil(raw, columns=3)
        # A Tanzil translation must be complete (6236). A drop-file readable translation may
        # legitimately merge a few verses into one paragraph, so it is gap-tolerant — but refuse a
        # grossly short file (a truncated or wrong drop file must never half-bundle the scripture).
        min_verses = 6236 if not drop else int(6236 * 0.95)
        if len(parsed) < min_verses:
            sys.exit(f"{key}: expected at least {min_verses} verses, parsed {len(parsed)}")
        translations[key] = parsed
        print(f"  {key}: {len(parsed)} verses")

    chapters = json.loads(fetch("https://api.quran.com/api/v4/chapters", "chapters.json", args.offline))
    by_number = {c["id"]: c for c in chapters["chapters"]}

    # Tafsirs, keyed by (surah, ayah). A tafsir may legitimately lack a verse; gaps are kept.
    tafsirs: dict[str, dict[tuple[int, int], str]] = {}
    tafsir_source_sha: dict[str, str] = {}
    stripped_count = 0
    for key, info in TAFSIRS.items():
        entries: dict[tuple[int, int], str] = {}
        digest = hashlib.sha256()
        for page in PAGES:
            blob = fetch(
                SOURCES["tafsirs"]["url"].format(slug=info["slug"], page=page),
                f"tafsir-{info['slug']}-page-{page}.json",
                args.offline,
            )
            digest.update(blob)
            for t in json.loads(blob)["tafsirs"]:
                surah, ayah = (int(x) for x in t["verse_key"].split(":"))
                text, changed = strip_tags(t["text"])
                stripped_count += int(changed)
                entries[(surah, ayah)] = text
        tafsirs[key] = entries
        tafsir_source_sha[key] = digest.hexdigest()
        print(f"  {key}: {len(entries)} verses")

    # Drop-file tafsirs (owner-supplied). Missing files are skipped with a notice, never fatal:
    # the tafsir registry is what the app shows, and an unbundled key simply does not appear.
    drop_source_sha: dict[str, str] = {}
    for key, filename in DROP_TAFSIRS.items():
        path = content_dir / filename
        if not path.exists():
            print(f"  drop tafsir {key}: {path} not present — skipped")
            continue
        raw = path.read_bytes()
        tafsirs[key] = parse_tanzil(raw, columns=3)
        drop_source_sha[key] = hashlib.sha256(raw).hexdigest()
        print(f"  drop tafsir {key}: {len(tafsirs[key])} verses")

    # The QPC text does **not** repeat the basmala inside ayah 1 of a surah (Tanzil did), so
    # the strip is conditional and asserted the other way round: if a basmala prefix is there
    # it must be the exact one from 1:1, and if it is not, the verse must not start with it.
    # Al-Fatiha (basmala = ayah 1) and At-Tawbah (no basmala) are untouched because
    # bismillah_pre is false there.
    basmala = uthmani[(1, 1)]
    basmala_stripped: list[str] = []
    basmala_absent: list[str] = []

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
                stripped = strip_basmala(text, basmala)
                if stripped is not None:
                    text = stripped
                    basmala_stripped.append(v["verse_key"])
                else:
                    # Expected with the QPC source: the basmala is simply not there.
                    if _base_letters(text).startswith(_base_letters(basmala)):
                        sys.exit(f"half a basmala on {v['verse_key']}: {text[:40]!r}")
                    basmala_absent.append(v["verse_key"])
            # The base carries only the bundled translations that are actually present (plan 10):
            # Ansarian always, Maleki when its drop file landed. Everything else is a pack.
            bundled = [
                {"key": t, "text": translations[t][key]}
                for t in TRANSLATIONS
                if t in BUNDLED_TRANSLATIONS and t in translations and key in translations[t]
            ]
            if not bundled:
                sys.exit(f"bundled translation missing for {v['verse_key']}")
            verses.append(
                {
                    "key": v["verse_key"],
                    "surah": surah,
                    "ayah": ayah,
                    "textUthmani": text,
                    "translations": bundled,
                    "commentaries": [],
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
    # It lists only the bundled translations that are present (Ansarian, + Maleki when its drop file
    # landed); installed packs add their layers at load time.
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
        if key in BUNDLED_TRANSLATIONS and key in translations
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
            "basmalaAbsentFromSurahOpening": basmala_absent,
            "ayahNumberSuffixStripped": 6236,
            "qpcTanwinReencodedToOpen": dict(TANWIN_REENCODED),
            "waqfMamnuAttachedFromTanzil": WAQF_MAMNU_ATTACHED,
            "tafsirHtmlTagsStripped": stripped_count,
        },
        "layers": layers,
        "surahs": surahs_out,
        "pages": pages,
    }

    # ---- assertions on the base ----------------------------------------------------
    total_verses = sum(len(p["verses"]) for p in pages)
    if len(pages) != 604:
        sys.exit(f"expected 604 pages, built {len(pages)}")
    if total_verses != 6236:
        sys.exit(f"expected 6236 verses, built {total_verses}")
    if len(surahs_out) != 114:
        sys.exit(f"expected 114 surahs, built {len(surahs_out)}")
    layer_keys = [l["key"] for l in layers]
    if "fa.ansarian" not in layer_keys:
        sys.exit(f"base must bundle Ansarian, got {layer_keys}")
    for k in layer_keys:
        if k not in BUNDLED_TRANSLATIONS:
            sys.exit(f"base registry lists a non-bundled layer {k}: {layer_keys}")

    # Page tiling must match the committed mushaf index, page for page.
    index_path = ASSETS / "mushaf-index.json"
    if index_path.exists():
        index = json.loads(index_path.read_text(encoding="utf-8"))
        for expected, built in zip(index["pages"], pages):
            first, last = built["verses"][0], built["verses"][-1]
            got = (first["surah"], first["ayah"], last["surah"], last["ayah"])
            want = (
                expected["fromSurah"],
                expected["fromAyah"],
                expected["toSurah"],
                expected["toAyah"],
            )
            if got != want:
                sys.exit(f"page {built['page']} tiling {got} disagrees with the mushaf index {want}")

    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text(json.dumps(payload, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")

    # ---- packs + catalogue ---------------------------------------------------------
    PACKS_OUT.mkdir(parents=True, exist_ok=True)
    catalogue: list[dict] = []

    def emit_pack(
        key: str,
        kind: str,
        name_fa: str,
        name_en: str,
        language: str,
        license_text: str,
        source: str,
        source_url: str,
        source_sha: str,
        entries: dict[tuple[int, int], str],
        upstream_url: str = "",
    ) -> None:
        pack = {
            "schemaVersion": PACK_SCHEMA_VERSION,
            "key": key,
            "kind": kind,
            "nameFa": name_fa,
            "nameEn": name_en,
            "language": language,
            "license": license_text,
            "source": source,
            "sourceUrl": source_url,
            "sha256OfSource": source_sha,
            "verses": {f"{s}:{a}": text for (s, a), text in sorted(entries.items())},
        }
        raw = (json.dumps(pack, ensure_ascii=False, indent=1) + "\n").encode("utf-8")
        path = PACKS_OUT / f"{key}.json"
        path.write_bytes(raw)
        catalogue.append(
            {
                "key": key,
                "kind": kind,
                "nameFa": name_fa,
                "nameEn": name_en,
                "language": language,
                "license": license_text,
                "source": source,
                "sourceUrl": source_url,
                "bytes": len(raw),
                "sha256": hashlib.sha256(raw).hexdigest(),
                "path": f"/uploads/content/{key}.json",
                "verseCount": len(entries),
                # Fallback origin (plan 10): when the backend mirror is unreachable, the app fetches
                # the raw upstream text and rebuilds the pack locally, verifying it against this source
                # checksum. Empty for sources with no single-file endpoint (e.g. the paginated tafsir).
                "upstreamUrl": upstream_url,
                "sourceSha256": source_sha,
            }
        )
        print(f"  pack {key}: {len(entries)} verses, {len(raw)} bytes")

    for key, info in TRANSLATIONS.items():
        if key in BUNDLED_TRANSLATIONS:
            continue
        emit_pack(
            key=key,
            kind="translation",
            name_fa=info["nameFa"],
            name_en=info["nameEn"],
            language="fa",
            license_text=info["license"],
            source="Tanzil.net",
            source_url=info["sourceUrl"],
            source_sha=hashlib.sha256(raw_by_translation[key]).hexdigest(),
            entries=translations[key],
            upstream_url=info["sourceUrl"],  # tanzil.net/trans/<key> returns the raw sura|aya|text
        )

    for key, info in list(TAFSIRS.items()) + list(DROP_TAFSIRS.items()):
        if key not in tafsirs:
            continue
        is_drop = key in DROP_TAFSIRS
        emit_pack(
            key=key,
            kind="tafsir",
            name_fa=info.get("nameFa", key) if not is_drop else key,
            name_en=info.get("nameEn", key) if not is_drop else key,
            language=info.get("language", "fa") if not is_drop else "fa",
            license_text=info.get("license", "owner-supplied") if not is_drop else "owner-supplied",
            source="owner drop-file" if is_drop else "Quran.com API v4",
            source_url=info.get("sourceUrl", "") if not is_drop else "",
            source_sha=drop_source_sha[key] if is_drop else tafsir_source_sha[key],
            entries=tafsirs[key],
        )

    keys = [pack["key"] for pack in catalogue]
    if len(keys) != len(set(keys)):
        sys.exit(f"duplicate pack keys: {keys}")

    catalogue_payload = {
        "schemaVersion": CATALOGUE_SCHEMA_VERSION,
        "packs": catalogue,
    }
    CATALOGUE_OUT.write_text(
        json.dumps(catalogue_payload, ensure_ascii=False, indent=1) + "\n", encoding="utf-8"
    )
    print(f"wrote {OUT.relative_to(REPO)} — {len(pages)} pages, {total_verses} verses, "
          f"{len(layers)} layers, {OUT.stat().st_size} bytes")
    print(f"wrote {CATALOGUE_OUT.relative_to(REPO)} — {len(catalogue)} packs")
    print(f"wrote packs to {PACKS_OUT.relative_to(REPO)}")



if __name__ == "__main__":
    main()
