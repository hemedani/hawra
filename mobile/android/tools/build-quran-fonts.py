#!/usr/bin/env python3
"""Derive the "ink layer" fonts the reader needs for separately colorable letters (حروف),
diacritics (اعراب) and waqf signs (علامات الوقف), for every bundled Quran face.

Why this exists
---------------
The obvious implementation — draw the full verse in the diacritic colour, then draw the
same verse with the marks stripped in the letter colour — does **not** work. Under HarfBuzz
(which Android uses) removing the marks changes glyph selection and advances: e.g. "لِلَّهِ"
is ligated to a single glyph *with* the shadda when the mark is present, and to a different
"llah" glyph when it is not. The two layers then drift apart and the page shows coloured
ghosts. (Verified for Scheherazade New, Amiri, Amiri Quran and KFGQPC Hafs — no font
survives it.)

So instead we keep the *text* untouched and split the *font*:

  * `quran_<face>_letters.ttf` — same tables, same glyph ids, same metrics; every mark
    glyph's outline is emptied.
  * `quran_<face>_marks.ttf`   — same tables, same glyph ids, same metrics; every base
    glyph's outline is emptied.
  * `quran_<face>_waqf.ttf`    — same tables, same glyph ids, same metrics; every glyph
    but the seven waqf signs (U+06D6…U+06DC) is emptied.

Because GSUB/GPOS/cmap/hmtx are untouched, both fonts shape the identical string to the
identical glyph run at the identical positions. Drawing them stacked gives exact
registration and lets each layer carry its own colour.

Three classes, not two
----------------------
The **dagger alef** (U+0670) and the **small high waw / yeh** (U+06E5 / U+06E6) are not
diacritics: they are rasm, the written word. Colour them as marks and "وَلَٰيَتِهِم" reads as
"وليتهم" — the exact defect the owner reported against the reference app. They therefore
live in the **letters** layer ([ORTHOGRAPHIC]), so a dagger alef is printed in the same ink
as the letters, as the Madinah mushaf prints it.

The **waqf signs** (U+06D6…U+06DC) are marks in the font but they are not decoration: **ج**
means "either way", **لا** "do not stop", **صلى** "carry on", **قلى** "better to stop". The reader
gives each its meaning's ink, so they need to be paintable *independently of the diacritics
around them*. A `SpanStyle` cannot do that — a zero-advance mark is part of its base letter's
cluster, so styling it would split the run and re-shape the word. Hence a third layer that inks
**only** these seven glyphs, and a `marks` layer that leaves them empty so nothing is printed
twice. `QuranText` then draws that layer once per hint, clipping each pass to the words that
carry it.

Composite marks need their own closure
--------------------------------------
A mark glyph may be built from *private* components that GDEF never calls marks. Scheherazade
New's `uni064F` (damma) and `uni08F1` (open dammatan) are composites of `_damma`; blanking that
component in the marks font silently erased every O-shaped i'rab in the default face. The
builder now keeps the full component tree of every assigned glyph in that glyph's layer, and
fails the build if any used component ends up with no outline. `uni0647.fina.allah` is the one
intentional exception: its shadda contour is split into the marks layer by `baked`.

Run it whenever a source face changes:

    python3 tools/build-quran-fonts.py

Every face but Vazeh is SIL OFL 1.1 (or an OFL-compatible licence) precisely because the split
*modifies* the font, which the OFL allows and which KFGQPC's EULA forbids — that is why the
KFGQPC Hafs face the reference app uses is **not** bundled.

Vazeh is an exception the owner asked for explicitly. Ketab Mobien offers two settings, «واضح»
and «واضح ۲», backed by **one** font file: the second turns off `jalt`, `dlig` and `kern` and
never justifies the line. Both are derived here, so both get the same three ink layers and the
same registration guarantee. Vazeh is **not** open source — it is © 2015 Reza Bakhtiarifard /
Bakh, all rights reserved — so redistribution and this modification require the owner's own
permission. Its notice ships in `assets/licenses/Vazeh-NOTICE.txt`; do not assume the OFL text
that covers the other faces applies to it.
"""

from __future__ import annotations

import array
import copy
import json
import pathlib
import sys

from fontTools.ttLib import TTFont
from fontTools.ttLib.tables._g_l_y_f import GlyphCoordinates
from fontTools.ttLib.tables.ttProgram import Program

FONT_DIR = pathlib.Path(__file__).resolve().parents[1] / "app/src/main/res/font"
SOURCE_DIR = pathlib.Path(__file__).resolve().parent / "fonts"
ASSET = pathlib.Path(__file__).resolve().parents[1] / "app/src/main/assets/quran/pages-v2.json"


def text_codepoints() -> set[int]:
    """Every character the bundled mushaf actually contains.

    The split has to know this: whether a component glyph must stay in the letters layer depends
    on whether a letter the text really uses is built from it. Run the asset builder first.
    """
    if not ASSET.exists():
        sys.exit(f"missing {ASSET} — run tools/build-quran-assets.py first")
    data = json.loads(ASSET.read_text(encoding="utf-8"))
    return {
        ord(ch)
        for page in data["pages"]
        for verse in page["verses"]
        for ch in verse["textUthmani"]
    }


TEXT_CODEPOINTS = text_codepoints()

# The bundled faces. `key` is the stable id the app persists; `source` is the unmodified
# upstream file in tools/fonts/; `baked` lists contours of a ligature glyph that are really
# a mark (the shadda of the "Allah" ligature); `aliases` maps a codepoint the face lacks onto
# one it has (kept for a future face — no current face needs it); `instance` pins a variable
# font to a static weight, because an ink layer must not be a variable face; `disable_features`
# is the exact OpenType feature set Ketab Mobien's «واضح ۲» setting switches off.
FACES = [
    {
        "key": "scheherazade",
        "source": "scheherazade-new-regular.ttf",
        "baked": {"uni0647.fina.allah": [0]},
    },
    {
        "key": "noto",
        "source": "NotoNaskhArabic[wght].ttf",
        "instance": {"wght": 400},
    },
    {
        "key": "lateef",
        "source": "Lateef-Regular.ttf",
        "baked": {"uni0647.fina.allah": [0]},
    },
    {
        "key": "harmattan",
        "source": "Harmattan-Regular.ttf",
    },
    {
        "key": "vazeh",
        "source": "Vazeh-Regular.ttf",
    },
    {
        "key": "vazeh2",
        "source": "Vazeh-Regular.ttf",
        "disable_features": {"jalt", "dlig", "kern"},
    },
]

# Phonetic marks — the Arabic diacritic blocks plus the Quranic annotation signs.
MARK_RANGES = [
    (0x0610, 0x061A),
    (0x064B, 0x065F),
    (0x06D6, 0x06ED),
    (0x08D3, 0x08FF),
]

# Rasm written in miniature: these belong to the *letters*, never to the marks.
ORTHOGRAPHIC = {
    0x0670,  # dagger alef      — the alef of وَلَٰيَتِهِم / ٱلرَّحْمَٰن
    0x06E5,  # small high waw   — the waw of إِنَّهُۥ
    0x06E6,  # small high yeh   — the yeh of رَحْمَتُهُۥ
}

# The waqf (sajavandi) signs: ج لا صلى قلى م ∴ س. They get their own layer because they carry
# meaning, not phonetics, and therefore their own ink.
WAQF_CODEPOINTS = range(0x06D6, 0x06DD)  # U+06D6…U+06DC


def is_mark_codepoint(cp: int) -> bool:
    if cp in ORTHOGRAPHIC:
        return False
    return any(lo <= cp <= hi for lo, hi in MARK_RANGES)


def blank(glyph) -> None:
    glyph.numberOfContours = 0
    glyph.coordinates = GlyphCoordinates()
    glyph.endPtsOfContours = []
    glyph.flags = array.array("B")
    glyph.program = Program()
    # A composite must lose its component list too, or it still renders its parts.
    if hasattr(glyph, "components"):
        glyph.components = []


def split_contours(glyph) -> list[list[tuple[int, int, int]]]:
    """Return the glyph's contours as lists of (x, y, flag) points."""
    if glyph.numberOfContours <= 0:
        return []
    coords = list(glyph.coordinates)
    flags = list(glyph.flags)
    out = []
    start = 0
    for end in glyph.endPtsOfContours:
        out.append([(coords[i][0], coords[i][1], flags[i] & 1) for i in range(start, end + 1)])
        start = end + 1
    return out


def write_contours(glyph, contours: list[list[tuple[int, int, int]]]) -> None:
    if not contours:
        blank(glyph)
        return
    coords = []
    ends = []
    flags = []
    for contour in contours:
        for x, y, flag in contour:
            coords.append((x, y))
            flags.append(flag)  # preserve on-curve/off-curve so curves stay curves
        ends.append(len(coords) - 1)
    glyph.numberOfContours = len(contours)
    glyph.coordinates = GlyphCoordinates(coords)
    glyph.endPtsOfContours = ends
    glyph.flags = array.array("B", flags)
    glyph.program = Program()


def disable_features(font: TTFont, tags: set[str]) -> None:
    """Remove feature records — not their lookups — so a browser's feature switch is reproduced.

    Ketab Mobien's «واضح ۲» is the same Vazeh file as «واضح» with `jalt`, `dlig` and `kern`
    turned off (`font-feature-settings:"jalt","dlig","kern" off` in its stylesheet). Dropping the
    records is the font-level equivalent: HarfBuzz no longer sees those features, while GSUB/GPOS
    lookups, glyph ids, metrics and every *other* feature stay byte-identical. All three ink
    layers are derived from the same pruned font, so they still register exactly.
    """
    if not tags:
        return
    for table_tag in ("GSUB", "GPOS"):
        if table_tag not in font:
            continue
        table = font[table_tag].table
        features = table.FeatureList
        kept = [record for record in features.FeatureRecord if record.FeatureTag not in tags]
        if len(kept) == len(features.FeatureRecord):
            continue
        removed = sorted({r.FeatureTag for r in features.FeatureRecord} - {r.FeatureTag for r in kept})
        features.FeatureRecord = kept
        features.FeatureCount = len(kept)
        print(f"  {table_tag}: disabled {', '.join(removed)}")


def load_source(config: dict) -> TTFont:
    path = SOURCE_DIR / config["source"]
    if not path.exists():
        sys.exit(f"missing source font {path}")
    font = TTFont(path)
    instance = config.get("instance")
    if instance and "fvar" in font:
        from fontTools.varLib.instancer import instantiateVariableFont

        font = instantiateVariableFont(font, instance, inplace=False, updateFontNames=False)
    disable_features(font, set(config.get("disable_features", ())))
    for missing, present in config.get("aliases", {}).items():
        if missing in font.getBestCmap() or present not in font.getBestCmap():
            continue
        glyph_name = font.getBestCmap()[present]
        for table in font["cmap"].tables:
            if table.isUnicode():
                table.cmap[missing] = glyph_name
    return font


def reachable_lookups(table) -> set[int]:
    """Lookup indices a shaper can actually reach from a feature.

    The lookups a feature names directly are the substitutions a shaper applies to *any* glyph in
    the feature's scope. A lookup reached only through a chaining rule applies in that specific
    letter context, so treating its output as a mark variant is wrong: Vazeh's `rlig` chain, for
    example, turns the sign `ssin` into `bsin`, a baseline swoosh used in the Bismillah ligature.
    Following that edge inked the swoosh and the letter pieces around it with the waqf colour
    under every stop sign. Only the direct feature lookups are used for classification; the full
    GSUB table stays in the font, so shaping is untouched.
    """
    if table is None:
        return set()
    indices: set[int] = set()
    for record in table.FeatureList.FeatureRecord:
        value = record.Feature.LookupListIndex
        if isinstance(value, int):
            indices.add(value)
        else:
            indices.update(v for v in value if isinstance(v, int))
    return indices


def gsub_edges(font: TTFont) -> tuple[dict[str, set[str]], list[tuple[tuple[str, ...], str]]]:
    """(single/alternate substitutions, ligatures) as plain glyph-name relations.

    A mark is rarely just its cmap glyph: GSUB swaps in contextual variants (`uni064E.medi`,
    `uni0670.fina`, …) that GDEF does not always class as marks. Classifying by *provenance*
    means following those edges, or a dagger alef ends up gold on one face and ink on another.
    Only feature-reachable lookups count — see [reachable_lookups].
    """
    single: dict[str, set[str]] = {}
    ligatures: list[tuple[tuple[str, ...], str]] = []
    if "GSUB" not in font:
        return single, ligatures

    def walk(subtable) -> None:
        if hasattr(subtable, "ExtSubTable"):
            walk(subtable.ExtSubTable)
            return
        mapping = getattr(subtable, "mapping", None)
        if isinstance(mapping, dict):
            for source, target in mapping.items():
                targets = target if isinstance(target, list) else [target]
                for item in targets:
                    if isinstance(item, str):
                        single.setdefault(source, set()).add(item)
        alternates = getattr(subtable, "alternates", None)
        if isinstance(alternates, dict):
            for source, targets in alternates.items():
                for item in targets:
                    single.setdefault(source, set()).add(item)
        ligs = getattr(subtable, "ligatures", None)
        if isinstance(ligs, dict):
            for first, entries in ligs.items():
                for entry in entries:
                    ligatures.append(((first, *entry.Component), entry.LigGlyph))

    lookups = font["GSUB"].table.LookupList.Lookup
    for index in reachable_lookups(font["GSUB"].table):
        for subtable in lookups[index].SubTable:
            walk(subtable)
    return single, ligatures


def propagate(single, ligatures, seeds: set[str]) -> set[str]:
    """Grow a glyph class through GSUB until it stops growing."""
    members = set(seeds)
    changed = True
    while changed:
        changed = False
        for source, targets in single.items():
            if source in members and not targets <= members:
                members |= targets
                changed = True
        for components, ligature in ligatures:
            if ligature not in members and all(c in members for c in components):
                members.add(ligature)
                changed = True
    return members


def component_closure(seeds: set[str], glyf) -> set[str]:
    """Every glyph a set of composites is ultimately built from, recursively.

    A composite can reference a private component that the face's GDEF never calls a mark —
    Scheherazade's `uni064F` → `_damma` is the case that erased every damma from the mushaf.
    Walking the tree, rather than guessing from names, keeps the fix valid for all faces.
    """
    parts: set[str] = set()
    pending = list(seeds)
    while pending:
        name = pending.pop()
        glyph = glyf.get(name)
        if glyph is None or glyph.numberOfContours != -1:
            continue
        for component in glyph.components:
            if component.glyphName not in parts:
                parts.add(component.glyphName)
                pending.append(component.glyphName)
    return parts


def strip_for_waqf(font: TTFont) -> None:
    """Drop what a waqf-only layer never needs, so the third file stays small.

    Everything that decides *shaping and position* stays — GSUB, GPOS, GDEF, cmap, hmtx, and the
    full glyph order — because that is what makes the layer register with the other two. What goes
    is naming and hinting: glyph names (`post` 3.0), bytecode, and the vendor tables.
    """
    if "post" in font:
        post = font["post"]
        post.formatType = 3.0
        post.glyphOrder = None
        post.extraNames = []
        post.mapping = {}
        post.macStyle = 0
    for tag in ("prep", "cvt ", "fpgm", "gasp", "DSIG", "Silt", "LTSH", "hdmx", "VDMX"):
        if tag in font:
            del font[tag]


def build(config: dict) -> tuple[pathlib.Path, pathlib.Path, pathlib.Path, int, int]:
    font = load_source(config)
    order = font.getGlyphOrder()
    cmap = font.getBestCmap()

    gdef = font["GDEF"].table
    class_defs = getattr(getattr(gdef, "GlyphClassDef", None), "classDefs", {}) or {}
    seed_marks: set[str] = {name for name, cls in class_defs.items() if cls == 3}
    for cp, name in cmap.items():
        if is_mark_codepoint(cp):
            seed_marks.add(name)
    seed_ortho = {cmap[cp] for cp in ORTHOGRAPHIC if cp in cmap}

    single, ligatures = gsub_edges(font)
    mark_glyphs = propagate(single, ligatures, seed_marks - seed_ortho)
    # Rasm mini-letters and everything they substitute to stay in the letters layer.
    ortho_glyphs = propagate(single, ligatures, seed_ortho)
    mark_glyphs -= ortho_glyphs

    # The waqf signs leave the marks layer for a layer of their own. GSUB closure matters here as
    # much as for the marks: a face may swap in a positional variant of the sign.
    seed_waqf = {cmap[cp] for cp in WAQF_CODEPOINTS if cp in cmap}
    waqf_glyphs = propagate(single, ligatures, seed_waqf)
    waqf_glyphs -= ortho_glyphs
    mark_glyphs -= waqf_glyphs

    # A glyph that a **letter we actually render** is built from must stay in the letters layer
    # even when GDEF calls it a mark: Noto Naskh builds ب from "dotless beh" + a dot component,
    # so blanking the dot glyph erases every dot in the mushaf. The test is deliberately narrow —
    # only composites of codepoints the bundled text really contains — because a fatha used as a
    # component of some unused letter (Harmattan's U+0870) must stay a mark.
    component_keep: set[str] = set()
    glyf = font["glyf"]
    for cp in TEXT_CODEPOINTS:
        name = cmap.get(cp)
        if name is None or name in mark_glyphs:
            continue
        glyph = glyf[name]
        if glyph.numberOfContours == -1:
            for component in glyph.components:
                if component.glyphName in mark_glyphs:
                    component_keep.add(component.glyphName)
    mark_glyphs -= component_keep
    mark_glyphs -= ortho_glyphs
    mark_glyphs -= waqf_glyphs

    # A composite mark is only as visible as its components. GDEF/GSUB classify `uni064F`
    # (damma) as a mark, but its private `_damma` component is not a mark *codepoint* — left to
    # the default branch it is blanked in the marks font, and every O-shaped i'rab disappears
    # (Scheherazade New's damma and open dammatan were exactly this). Keep the whole component
    # closure of every glyph that ends up in the marks or waqf layer in that same layer.
    # Only glyphs reachable from codepoints the mushaf actually uses are considered, so an
    # unused corner of the face cannot pull a shared component into a second layer.
    used: set[str] = set()
    for cp in TEXT_CODEPOINTS:
        name = cmap.get(cp)
        if name is not None:
            used.add(name)
    used |= propagate(single, ligatures, used)
    mark_parts = component_closure(mark_glyphs & used, glyf)
    waqf_parts = component_closure(waqf_glyphs & used, glyf)
    conflict = (mark_parts & waqf_glyphs) | (waqf_parts & mark_glyphs)
    if conflict:
        sys.exit(f"glyphs needed by two ink layers: {sorted(conflict)}")

    letters = font
    marks = copy.deepcopy(font)
    waqf = copy.deepcopy(font)

    baked_count = 0
    for name in order:
        l_glyph = letters["glyf"][name]
        m_glyph = marks["glyf"][name]
        w_glyph = waqf["glyf"][name]

        # A waqf sign is inked in exactly one layer.
        if name in waqf_glyphs or name in waqf_parts:
            blank(l_glyph)
            blank(m_glyph)
            continue
        blank(w_glyph)

        if name in mark_glyphs or name in mark_parts:
            blank(l_glyph)
            continue

        baked = config.get("baked", {}).get(name)
        if baked and l_glyph.numberOfContours > 0:
            contours = split_contours(l_glyph)
            mark_contours = [c for i, c in enumerate(contours) if i in baked]
            letter_contours = [c for i, c in enumerate(contours) if i not in baked]
            write_contours(l_glyph, letter_contours)
            write_contours(m_glyph, mark_contours)
            baked_count += 1
            continue

        blank(m_glyph)

    # Fail the build rather than ship another invisible i'rab: every composite we assigned to a
    # layer must still have ink in *that* layer after the split, components included.
    for label, layer, names in (
        ("marks", marks, mark_glyphs & used),
        ("waqf", waqf, waqf_glyphs & used),
    ):
        for name in names:
            for part in component_closure({name}, glyf) | {name}:
                if layer["glyf"][part].numberOfContours == 0:
                    sys.exit(f"{config['key']}: {label} glyph {name} lost component {part}")

    strip_for_waqf(waqf)

    letters_out = FONT_DIR / f"quran_{config['key']}_letters.ttf"
    marks_out = FONT_DIR / f"quran_{config['key']}_marks.ttf"
    waqf_out = FONT_DIR / f"quran_{config['key']}_waqf.ttf"
    letters.save(letters_out)
    marks.save(marks_out)
    waqf.save(waqf_out)
    return letters_out, marks_out, waqf_out, len(mark_glyphs), baked_count


def main() -> None:
    FONT_DIR.mkdir(parents=True, exist_ok=True)
    total = 0
    for config in FACES:
        letters, marks, waqf, marks_count, baked = build(config)
        size = letters.stat().st_size + marks.stat().st_size + waqf.stat().st_size
        total += size
        print(
            f"{config['key']:14} mark glyphs {marks_count:4}  baked {baked}  "
            f"{letters.name} + {marks.name} + {waqf.name} — {size // 1024} KiB"
        )
    print(f"total {total // 1024} KiB in {len(FACES) * 3} files")


if __name__ == "__main__":
    main()
