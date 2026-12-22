# Icons — HAWRAA Android

The app uses Material Rounded behind `ICON_GLYPHS` (`ui/components/Icon.kt`) for chrome. This file
records the **drawn** marks that live beside that catalog (`quickMove`, `playUntil`, `preset`,
`translationName`, `recite`): they are `ImageVector`s built in `Icon.kt` because no stock glyph
carries their meaning. Screens never name a drawn mark by its `ImageVector`; they ask for a semantic
key.

## Origin

The drawn family came from the reading surface's hand-made marks (round 4/D50) and the atlas (D54).
Values below were read from those paths in `Icon.kt`, not from a picture. `translationName` (round 9)
follows them: an open book with a nameplate under it, so a translation's label reads as a name rather
than another verse. `zen` (round 10, redrawn by D90) is the sun sunk into still water: the entry inside the
featured verse card. Both are static label marks — neither fills on selection. `recite` (round 11,
D118) is the manual pattern's mark: a check landing on a filled khatam seal, the reader's own stroke
and the point it marked.

## Rules

- Canvas: 24 × 24 viewBox, DefaultWidth/Height 24 dp. Live area 4.2–19.8; no art at the edges.
- Construction: Compose `path` with `SolidColor(Black)`; the caller tints through `Icon`. Closed
  outlines use `stroke`, solid accents (the play inside a preset) use `fill`.
- Weight: `strokeLineWidth = 1.7f` for every part. Caps `StrokeCap.Round`, joins `StrokeJoin.Round`.
- Geometry: true curves (`quadTo`) for book pages, arches and ribbons; `arcTo` for anything meant to be
  **round** — a quadratic bows a parabola, whose straight shoulders make a sun read as a hill; straight
  rules only where a map's band or a nameplate is meant to be straight. No hand-typed jitter.
- Tones: one colour. A second tone is the *caller's* alpha, never a second colour in the vector.
- Detail: two or three parts maximum at 13 dp. Gaps ≥ 1 dp at 13 dp. No letters or numerals.
- Signature: rounded ends everywhere; a small solid accent only when the mark means "play".

## Sizes

Drawn marks are shown at `geometry.icons.xs` (13 dp) beside a label and at `sm`–`lg` (15–22 dp) in
the dock/preset chips. One drawing serves all those sizes: the 24-unit canvas keeps 1.7 units of
  stroke ≈ 0.9 dp at 13 dp. `translationName` and `zen` were rendered and checked at 13 dp on a dark
  surface.

## Decisions

- The book is drawn with strokes, not a filled silhouette: a filled book at 13 dp becomes a blob and
  the nameplate line would disappear into it.
- `translationName` is the second drawn glyph allowed in chrome (after `quickMove`); it is still a
  semantic key in `ICON_GLYPHS`, so `IconCatalogTest` pins it and screens cannot import an icon set.
- **`zen` is a circle, not a curve (D90).** The sun is 230° of a true circle centred on (12, 11.2) at
  r 5.2, and its two legs end *on* the horizon at y 13.4 — a body half-submerged, not an arc floating
  over a line. Do not "simplify" it back to a `quadTo` (the first drawing was one, and at 13 dp it read
  as a hill with a corner for a crown), and do not lift the sun clear of the line: that join is the
  meaning. The ripple is 1.35 dp clear of the horizon — the tightest gap in the family.
- **`recite` is a check with a knot at its tip (round 11, D118).** Two parts and no more: a two-segment
  check (4.4,13.2 → 9.4,18 → 17.2,8.2) and a **filled** khatam diamond at (18.6, 6.7) — the seal the
  stroke arrives at. It is the pair to `preset` (`presetAuto` in the catalog): one means "a recipe runs
  itself", the other "the reader recites and marks the point", and at 13 dp the difference must be
  visible without reading the label. Do **not** fill the check or stroke the diamond — the filled knot
  is the only solid in the family that is not a play triangle, which is exactly why the mode reads at a
  glance. `presetAuto` is an alias of `preset`, not a second drawing, so the two keys cannot drift.
  Since round 12 (D120) it also labels the manual session's glass tab, so it is the one drawn mark
  that appears both in a list (13 dp, beside `presetAuto`) and as the primary action of a control
  (18 dp, white on glass). It keeps its filled knot at both sizes; do not swap in a stock check for
  the tab, or the tab stops naming the pattern it belongs to.
- **`quickMove` is a compass (redrawn).** A true circle centred on (12, 12) at r 7.8, with a
  two-tone needle diamond pointing north-east: one half filled, one half outlined. It replaces the
  three-band ruler + knot, which at 13 dp read as sliders (settings) rather than navigation. Keep
  the ring a true `arcTo` circle, not a `quadTo`, and keep the needle inside the ring with clear air
  between its tips and the stroke.
- Pejvak's wave chips are Canvas art in the picker, not icons; they are not part of this catalog.

## Neighbors

Render a new chrome mark beside `quickMove`, `playUntil`, `preset`/`recite` at 13 dp, light and dark.
