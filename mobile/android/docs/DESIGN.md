# DESIGN.md — Hawraa Visual Language

> **The single source of truth for how the app looks.** Every screen, component and token is
> built to this spec. If code and this file disagree, **the code is right and this file is a bug** —
> fix the file in the same change.
>
> **Read this before writing any UI.** Not optional, not "later": a new screen that does not use
> these tokens is a regression even if it compiles.
>
> Companion docs: [`summary.md`](summary.md) (orientation, stack, build quirks),
> [`plans/02-pejvak-design-system.md`](plans/02-pejvak-design-system.md) (the design roadmap and
> progress record), [`../AGENTS.md`](../AGENTS.md) (engineering rules).

**Status:** adopted 2026-11-15. Supersedes the warm-paper "mushaf" look that shipped through
Phases 0–3 (cream paper, deep-green banner, gold-bordered plate). That look is what the owner
called *"the typical look of existing Quranic apps"*; this document is the deliberate departure.

The material language is ported from the owner's Pejvak Android app — **patterns and measurements
only**, never code. Hawraa keeps the same glass/frost/ambient vocabulary and rebuilds it around one
fact Pejvak does not have: the screen frequently holds sacred text that must be read, not decorated.

---

## 1. Design intent

Hawraa is a **reading surface**, not a control panel. The visual language is glassmorphism — light,
floating frosted panes over a soft, colourful ambient field — but it is bent to a text-first app.

Three ideas carry everything:

1. **Chrome floats; the mushaf fills.** Chrome does not touch the edges of the screen: the top bar
   is a floating capsule, and the dock and the action box float above the content with a visible
   gap. **The reader is the exception** (plan 03 D35): the opaque page runs edge-to-edge and the
   scroll passes *under* the floating header — the text is the screen, the chrome rides on it.
2. **Glass is for chrome, never for scripture.** Frosted panes carry navigation, controls and
   metadata. The Quran text sits on the most stable, most opaque surface in the app, because
   legibility of sacred text outranks any material effect (§3.7 — the one deliberate divergence from
   the reference).
3. **One accent means "current".** A single filled white/turquoise circle marks the current dock
   destination, the playing ayah, and the primary action in the action box. Warm gold is reserved
   for *what the reader marked* and for ornament — it is never an interactive colour.

The app is **fa-first and RTL by default**, so the composition is read right-to-left. Every rule
below is stated in *start/end* terms, never left/right.

### 1.1 What we are leaving behind

| Old (pre-2026-11-15) | New |
|---|---|
| Cream paper `#FBF6EC` | Opaque page `#FDFDFE` inside a glass rim, on a deep teal canvas `#33505F` |
| Deep-green banner with gold border | Teal-tinted glass plate, hairline edge, no gradient |
| Gold rosette ornament | Neutral ring that fills with the active hue |
| Full-width bottom transport bar | Floating action box over the selection + a floating dock |
| Green primary / gold secondary / bronze tertiary | White/turquoise accent / gold "marker" / neutral chrome |
| Edge-to-edge opaque screens | Floating panes over an ambient canvas |

### 1.2 What we are NOT doing yet

Authentic Iranian design elements — tilework geometry, `تذهیب` illumination, Persian blue
(`لاجوردی`) fields, arabesque borders — are the **planned next layer**, not this one. Two hooks are
already in place so that layer can be added without re-cutting the foundation:

- the tonal accent is turquoise (`فیروزه`), the most Iranian of the cool hues;
- gold survives as a *marker* colour, so ornament can return without re-theming the app.

Do not add half-hearted "Persian" decoration ad hoc. When that layer lands it gets its own section
here.

---

## 2. The ambient canvas

Glass needs something to refract. A frosted pane over flat white is invisible; over a softly
coloured field it reads as glass. So every screen renders an **ambient canvas** behind its content.

- **`AmbientCanvas`** (`ui/components/AmbientCanvas.kt`) — a full-bleed `#33505F` (light) or
  `#0A0F16` (dark) field with **four** large, soft radial blooms drawn from the cool aurora stops:
  teal, blue, cyan and purple (the `RampTeal`/`RampBlue`/`RampCyan`/`RampPurple` **mid** stops).
  Low frequency, low contrast, no noise, no hard edges.
- **Bloom opacity** is `0.20` in light and `0.38` in dark; a navigation surge lifts it by another
  `0.025` / `0.05` briefly. Cool-only keeps the field dark enough for the contrast contract even
  where two blooms overlap.
- **The canvas is static at rest.** A dedicated `navTrigger` surge (bounded, `NavMotionGeometry`,
  and only when `useMotionEnabled()` is true) is the only movement; it shifts the blooms along the
  navigation current and settles back to zero. There is no idle drift.
- Content scrolls **over** the canvas; the canvas does not scroll. `HawraaShell` registers it as the
  `zIndex = 0f` backdrop source so chrome can sample it (§6).
- A **base tint** sits under the blooms so the field never reaches pure white or pure black.

The light canvas is deliberately a **deep mid-tone cool slate**, not white. This is what lets white
text on glass stay legible in both themes, and it is the single most important colour decision in
this document. Cream would drag the app back to the mushaf look; white would kill the glass.

**Home's live sea (plan 23).** Home is the one screen that puts a living scene over the canvas:
`LiveSeaBackground` (`ui/screens/home/livebackground/`) draws the opaque deep-sea plate, five koi on
separate depth layers, and a theme scrim behind Home's scrolling body only. A slow gyroscope
parallax plus unrelated sine drifts move each layer by a different amount; every per-frame value is
read inside `graphicsLayer`/`draw`, so nothing recomposes. It is **pure decoration** — no pointer
input, no text or chrome on it, and the whole subtree is pinned **LTR** so physical pixel positions
do not flip under RTL. Reduce-motion and battery saver freeze it to the still home frame with no
sensor registered; the Settings toggle (`liveBackground`, default on) removes it. The "static at
rest / no idle drift" rule above still holds for the `AmbientCanvas` every other screen uses.

**Fallback (API 29–30, no `RenderEffect`):** the canvas still renders; frosted chrome paints
`frostFallback` instead of a real blur (§3.3). Legibility never depends on blur.

---

## 3. Colour system

All values live in `ui/theme/`. No colour literal exists outside that package. The contract below is
the shipped token set, not an aspiration.

### 3.1 Canvas

| Token | Light | Dark | Role |
|---|---|---|---|
| `canvas` / `canvasBase` | `#33505F` | `#0A0F16` | the field everything floats on; never near-white |
| `canvasElevated` | `#33505F` | `#0A0F16` | alias for the same field (no second canvas layer) |
| `canvasBlooms` (drawn) | `RampTeal/Blue/Cyan/Purple` **mid** @ 20 % | same mid stops @ 38 % | the four large, static radial blooms |
| `scrim` | `rgba(0,0,0,0.35)` | `rgba(0,0,0,0.35)` | behind modal sheets |

### 3.2 Glass recipe

| Token | Light | Dark | Role |
|---|---|---|---|
| `glassFill` | white 16 % | white 8 % | a normal floating pane |
| `glassFillStrong` | white 26 % | white 14 % | strong glass: sheets, action box, reading rim, cards over busy content |
| `glassFillFallback` | white 30 % | `#141C26` 72 % | API 29–30, no blur |
| `glassBorder` | white 60 % | white 40 % | the bright hairline edge, 1 dp |
| `glassHighlight` | white 75 % | white 55 % | the specular top rim |
| `shadow` | black 16 % | black 55 % | shadow tint (dock/sheet only) |

The **double-border effect** is `glassFill` + a distinct brighter `glassBorder` stroke + a top
`glassHighlight`. That trio makes a pane read as an edge catching light. There is no second dark
line and no gradient plate.

### 3.3 Frost — shell chrome only

Frost is the heavy crystalline material for the **floating header, dock, mini-player and the
selection action box**. It samples the live backdrop through `FrostedSurface` + `Backdrop` (§6).
Content panes never use it.

**A frosted pane must not be a descendant of its own backdrop source** (round 5, D53). A
`backdropSource` descendant that draws frost samples the layer behind it — which now includes
itself — so at best the result is a halo instead of glass, and at worst it is a **crash**: the
current backdrop records a source's content into a `GraphicsLayer` and a `BackdropBlur` inside that
content asks for the same layer, re-entering a record that is already in progress (round 21: a
native stack overflow, not a rendering artefact). No fill value or blur radius can rescue a pane
that is sampling a copy of the page containing it.

This is why the reader mounts the action box in `ScreenFrame`'s `overlay` slot (a sibling of the
body, after the header) rather than inside the scrolling content, and why Home's cards get a
**screen-scoped** backdrop whose only source is the sea (§10.2). `GlassSurface(strong)` is the
fallback for anything that must live inside the body — an honest tinted pane, not a blur that is
pretending.

| Token | Light | Dark | Role |
|---|---|---|---|
| `frostBase` | `#284452` 22 % | `#08121A` 24 % | base slate pane behind the sampled blur |
| `frostScrim` | `#1E4752` 22 % | `#0B2830` 24 % | cool crystalline teal tint |
| `frostSheen` | `#E6F9FF` 14 % | `#DFF6FF` 12 % | pale ice surface highlight |
| `frostFallback` | `#33505F` 82 % | `#06090F` 86 % | API 29–30, no blur |

`FrostGeometry`: chrome blur **22 dp** at a **0.5×** sample scale with a **1.22×** saturation
vibrancy chain; the modal backdrop is **18 dp**; the inner top catchlight is capped at **28 dp**;
micro-grain is **0.12** (a deterministic 64 × 64 tileable shader). Base + scrim + sheen stay near
~48–49 % combined opacity so the blurred canvas still glows through while the contrast contract
holds against the brightest bloom.

### 3.4 Text on glass

| Token | Light | Dark | Contrast target |
|---|---|---|---|
| `text` | `#FFFFFF` | `#F2F6F7` | ≥ 4.5:1 over the worst-case canvas |
| `textSecondary` | white 74 % | `#F0F5F6` 72 % | ≥ 3:1 |
| `textTertiary` | white 52 % | `#F0F5F6` 50 % | ≥ 1.25:1 vs secondary (tier separation) |
| `icon` | `text` | `text` | resting glyphs |

`textSecondary` and `textTertiary` must stay **measurably** different. The pre-glass app shipped two
greys at ~1.07:1 and every two-line row read as one flat block.

### 3.5 Accent & semantic

| Token | Light | Dark | Use |
|---|---|---|---|
| `accent` | `#FFFFFF` | `#FFFFFF` | filled primary bubble, selected dock disc, progress fill |
| `onAccent` | `#0E1720` | `#0E1720` | glyph knocked out of a filled accent |
| `accentTeal` | `#0A635C` | `#5FD9C6` | tonal highlights, "synced", links, crest accents |
| `danger` | `#FFD7DD` | `#FF8296` | destructive, failure |
| `mark` (chrome gold) | `#D9BB78` | `#D9BB78` | ornament / marker on dark-teal chrome |
| `markSoft` | `#D9BB78` 18 % | `#D9BB78` 18 % | marker wash on chrome |
| `track` | white 18 % | `#F0F5F6` 20 % | progress track, dividers |

**`mark` is not an interactive colour.** It never appears on a button, a chip, a toggle or a nav
item. It means *the reader put this here* — a selected verse, a rule under a surah plate, a diamond
bullet. If gold starts looking interactive, the accent has lost its monopoly on "current".

The chrome `mark` is the bright gold in both themes because chrome sits on the dark-teal field. The
mushaf `mark` is theme-specific (§3.7) because it sits on opaque paper.

### 3.6 Aurora ramps (identity)

Eight deterministic `[deep, mid, light]` ramps, selected by `paletteIndexFor(seed)`. They paint the
identity tile and give the canvas its cool field. They are not a user-facing palette picker.

| Ramp | deep | mid | light |
|---|---|---|---|
| teal | `#0A635C` | `#159A8C` | `#5FD9C6` |
| blue | `#123A6B` | `#2D6CB5` | `#7FB6F0` |
| purple | `#3A2A6B` | `#6C4FC1` | `#B79CF0` |
| coral | `#7A2E3A` | `#C75B6B` | `#FF9FAE` |
| amber | `#7A4A12` | `#C78A2D` | `#FFD08A` |
| green | `#1E5A34` | `#3E9A5F` | `#8FD9A8` |
| pink | `#6B2A5A` | `#B54F9A` | `#F09FD9` |
| cyan | `#0E4A5A` | `#2D8FA8` | `#7FD9E8` |

### 3.7 The mushaf surface (Quran-specific)

The reader has its own token set (`QuranColors`, `ui/theme/QuranColors.kt`) because scripture has
requirements chrome does not. It is provided alongside the glass tokens and **never mixed with
them**.

| Token | Light | Dark | Role |
|---|---|---|---|
| `page` | `#F3EEE0` | `#101720` | the reading pane — the most opaque surface; light is **straw/parchment** off-white, not pure white (round 7) |
| `pageVariant` | `#EDE5D2` | `#16222C` | inset rows inside the pane (round 3: parchment-family, not cool grey) |
| `letter` | `#16202A` | `#EDE9E0` | Quranic letters (default ink) |
| `diacritic` | `#7B2233` | `#E09AAB` | the marks (default ink: crimson / burgundy) |
| `translation` | `#41505A` | `#A8B4BE` | translation line |
| `hairline` | `#41505A` 18 % | `#B4C4CB` 20 % | fine rules (boundary wings) |
| `frameEdge` | `#41505A` 30 % | `#B4C4CB` 30 % | the deliberate edge of the verse frame and the layers frame (round 3 D66; round 8 D72) |
| `mark` (paper gold) | `#A98436` | `#D9BB78` | marked verse |
| `markSoft` | `#A98436` 14 % | `#D9BB78` 18 % | marked wash |
| `accent` | `#0A635C` | `#5FD9C6` | playing / current |
| `accentSoft` | `#0A635C` 12 % | `#5FD9C6` 16 % | playing wash / surah plate fill |
| `onAccent` | `#FFFFFF` | `#04231F` | knocked-out glyph on a filled accent |
| `ornamentRing` | accent @ 40 % | accent @ 45 % | ayah rosette, unfilled |
| `ornamentNumber` | `translation` | `translation` | ayah number, unfilled |
| `bannerFill` | `accentSoft` | `accentSoft` | surah plate |
| `bannerEdge` | accent @ 35 % | accent @ 35 % | surah plate hairline |
| `bannerText` | `accent` | `accent` | surah name |
| `bannerSubText` | `translation` | `translation` | juz / surah number |
| `selection` | `markSoft` | `markSoft` | wash behind a tapped pane |
| `selectionEdge` | `mark` | `mark` | leading bar of a tapped pane |
| `playing` | accent @ 12 % | accent @ 12 % | wash behind the reciting ayah |
| `playingEdge` | `accent` | `accent` | leading bar of the reciting ayah |
| `letterMuted` | `letter` @ 34 % | `letter` @ 34 % | silent letters |
| `waqfStop` | `#9A3B24` | `#E8906F` | halt: **م** (لازم), **قلى**, **∴** (تعانق) |
| `waqfContinue` | `#2B4A7D` | `#8FB3E8` | carry on: **لا**, **صلى**, **س** (سكتة) |
| `waqfOpen` | `#6A5C86` | `#BCAEDA` | either is correct: **ج** (جائز) |

**The waqf family is the one place a hue carries meaning** — halt, carry on, or either — and it is
*content*, not state: never reuse these three for selection, playback, error or anything chrome.
Three inks, not seven, because three is what a reciter needs at a glance; the sign's own shape says
which rule it is (`WaqfSigns` holds the map and the mushaf legend behind it). They are the smallest
strokes on the page after the diacritics, so both themes keep them at or above the diacritic's
contrast against `page`; do not add a fourth, and do not derive them from `accent` or `mark`.

**Selection and playback must never look alike.** Selection is warm (`mark`); playback is cool
(`accent`). Selection outranks playback when both apply to the same pane — a verse the reader
deliberately marked keeps its gold while the recitation walks past it.

### 3.8 Ink presets (user choice)

The reader may override `letter` and `diacritic` from Settings (`LetterInk`: ink / green / navy;
`DiacriticInk`: gold / green / grey / burgundy, with **burgundy (crimson) the default**). Those presets are **reader preference, not theme**:
they are exempt from the accent rules, must keep their own contrast against `page`, and every preset
has a light and a dark variant (`ui/theme/Color.kt`). Do not add a preset with only one theme.

---

## 4. Typography

### 4.1 Faces

| Role | Face | Notes |
|---|---|---|
| Quran text | **Scheherazade New**, **Noto Naskh Arabic**, **Lateef**, **Harmattan** (all SIL OFL), plus **واضح / واضح ۲** (Vazeh — proprietary, bundled at the owner's request), each split into `quran_<face>_{letters,marks,waqf}.ttf` | **Three** derived ink layers per face with identical tables and metrics (`ui/quran/QuranFont.kt`). See `summary.md` — do not "simplify" this to one font, and do not collapse the layers to two. |
| UI body | system sans (`Roboto` for Latin; the platform Naskh face for Persian) | the `HawraaTypography` default |
| UI chrome + Persian content (Estedad) | bundled **Estedad** (OFL 1.1) | header titles, sheet titles, primary buttons, identity numerals, shared empty/error states, **translation/commentary panes and the ayah numerals** (plan 03 D33 — supersedes Vazirmatn by owner request). |
| Reading-surface control | **drawn in code** (`ui/quran/ReaderPlay.kt`) | the per-element play seal (round 8, D68); the round-4 layer marks it replaced are retired. No icon pack, no drawable. |

Estedad is bundled in `res/font/` (regular/medium/semibold/bold; sources in `tools/fonts/`,
licence in `assets/licenses/Estedad-OFL.txt`) and wrapped as `Estedad` in `ui/theme/Fonts.kt`.
**Persian app: every Material text slot uses Estedad** (`HawraaTypographyPersian`, round 7); a call site
may still `.copy(fontFamily = Estedad)`. **Latin app keeps system sans**; scripture uses `QuranFont`.
The header overline + subtitle and chips carry Estedad too (e.g. «صفحه»).

### 4.2 Scale

The shipped scale is Material's slots, customised in `ui/theme/Type.kt`. Sizes are sp / line height
sp.

| Slot | Size / line | Weight | Use |
|---|---|---|---|
| `displayLarge` | 34 / 40 | 700 | large screen title |
| `headlineLarge` | 30 / 38 | 700 | hero headings |
| `headlineMedium` | 20 / 26 | 600 | sheet and dialog titles |
| `titleLarge` | 28 / 34 | 700 | Now Playing title, screen wordmark rows |
| `titleMedium` | 16 / 23 | 700 | card titles, small-tile numerals |
| `bodyLarge` | 16 / 23 | 400 | primary copy, translations in the player |
| `bodyMedium` | 14 / 20 | 400 | secondary copy |
| `bodySmall` | 13 / 18 | 400 | detail line |
| `labelLarge` | 14 / 20 | 500 | buttons, dock mini title |
| `labelSmall` | 11 / 15 | 600, +1.3 tracking | overlines, dock mini subtitle |
| `caption` | 12 / 16 | 400 | scrubber clocks, metadata |
| `heroNumeral` | 56 / 64 | 700 | large identity tiles (retired from the player header; retained in `PaletteTile`) |

**Rules:** anything that counts (durations, counters, ayah spans) sets
`fontFeatureSettings = "tnum"` so digits do not jitter (`HistoryScreen`, `Scrubber`). Persian
numerals are rendered with `toPersianDigits()` at the display layer only — never in identifiers or
storage. Quran text sizes are a reader setting (22–44 sp, step 2, default 32) and are **never** taken
from this table.

### 4.3 Quran text sizing

`fontSizeSp` is user-controlled. `quranLineHeight(sp)` (`ui/quran/QuranTypeScale.kt`) multiplies it by
**1.85**, because Uthmani marks stack above and below the letters and a tight line height clips the
very diacritics the app is built to show. Never set an absolute line height on Quran text.

That overhang is also why `QuranText` gives its canvas `reader.quranTextBleed` of vertical room, and
why the waqf clip boxes are widened by the same amount: a sajavandi sign is drawn **outside** a
normal ascent/descent box, so a clip that stopped at `getLineTop` would erase it. The boxes are also
wide enough for the waqf layer's own nudge (§4.4).

**The text is re-encoded, never edited.** QPC Hafs writes dammatan/kasratan/inverted-damma
fathatan as U+065E/U+0656/U+0657; the reference mushaf prints the open forms U+08F1/U+08F2/U+08F0.
`tools/build-quran-assets.py` translates those three codepoints at build time
(`transformations.qpcTanwinReencodedToOpen`) so `51:6` reads `لَوَٰقِعࣱ`, `51:8`
`قَوۡلࣲ مُّخۡتَلِفࣲ` and `2:262` `مَنࣰّا وَلَآ أَذࣰى`. Plain fathatan (U+064B) and the small
high noon of `نُـۨجِي` (U+06E8) are **not** these marks and must not be folded into the rule.
The QPC payload also drops every prohibited stop (لا, U+06D9) that Tanzil's Uthmani text carries;
the builder attaches all 68 from the precomputed anchors in `tools/waqf_mamnu.py`, so `2:262`
ends `أَذࣰىۙ`. The sign is printed above that word in the mushaf, so it is attached to it with
no space before it — otherwise it would fall into the next word's cluster.

### 4.4 The three ink layers

`QuranText` never draws a face as shipped. It lays the same string out **once per layer** — letters,
marks, waqf — and stacks them; because the three files share every shaping table and metric, the
glyph runs and positions are identical and registration is exact. No vowel mark is repositioned, so
the spacing between a letter and its diacritics is the face's own. Where a face's sajavandi signs
are **zero-advance** marks, the **waqf layer alone** is nudged `0.22 em` toward the word's trailing
edge (`QuranInkLayers.waqfGapEm`): such a sign hangs on the last letter and, above a dense word like
`ٱللَّهِ`, reads as one blob with the shadda. Vazeh's signs are **spacing** marks with their own
advance, so Vazeh sets the gap to zero — nudging them pushed `2:24`'s صلى off its word. The clip
boxes are padded wider than the nudge so no sign is cut off.

| Layer | Carries | Ink |
|---|---|---|
| `letters` | everything that is *written*, including the dagger alef (U+0670) and the small high waw/yeh (U+06E5/06E6) — those are rasm, not diacritics | `letter` (or the reader's `LetterInk` preset) |
| `marks` | fatha…sukun, shadda, madda — the phonetic marks | `diacritic` (or `DiacriticInk`) |
| `waqf` | the seven sajavandi signs U+06D6…U+06DC (plus legacy U+0615 where present) and nothing else | `waqfStop` / `waqfContinue` / `waqfOpen` / `waqfProhibited` (لا, red) |

A mark glyph may be a **composite** of private components that GDEF never classifies as marks —
Scheherazade New's damma (U+064F) and open dammatan (U+08F1) are built from `_damma`. The splitter
keeps each assigned glyph's whole component tree in its own layer and asserts that no used
component is left without an outline, so an i'rab can never silently disappear again.

Classification follows only the GSUB lookups a feature names **directly**. Context-only lookups
must not redefine a mark: Vazeh's `rlig` chain substitutes the stop sign `ssin` with `bsin`, a
baseline swoosh belonging to the Bismillah ligature, and following that edge painted swooshes and
letter pieces in the waqf ink under every sign. The whole GSUB table stays in the font, so shaping
is unaffected.

`واضح` and `واضح ۲` are Ketab Mobien's two settings. Both use the same Vazeh outline; the builder
prunes `jalt`, `dlig` and `kern` from the second before splitting, matching that setting's
`font-feature-settings`. Each variant gets all three layers, the same text and the same inks. Vazeh
is **not** OFL: its notice is `assets/licenses/Vazeh-NOTICE.txt`, and redistribution of the split
requires the owner's permission.

Silent letters (`SilentLetters`) are muted by clipping a second pass over the **same unsplit**
letter layout; a `SpanStyle` over them would end the shaping run, and an Arabic word shaped in two
runs is a different word — in `ٱللَّهِ` it moved the lām into its own shadda. A waqf sign cannot be
styled at all: it is a zero-advance mark inside its base letter's cluster. That is the whole reason
the third layer exists — it lets each meaning be drawn as its own pass, clipped to the words that
carry it (`WaqfSigns.words`).

**There is no weight control, because the bundled faces are single-weight** (round 20, **D129**). An earlier build
offered a letters-only thickness slider that drew a second `Stroke` pass over the rasm. It was
removed once the six shipped faces were checked: every one of them exposes exactly one weight
(`FontWeight.Normal`). The only multi-weight family in the app is Estedad — Regular / Medium /
SemiBold / Bold — and it is the Persian **UI** face; it never draws scripture. Stroking glyphs to
fake a weight rounds the corners and clogs the counters at the sizes this app reads at, so
`ReadingSettings` no longer carries `letterWeightEm`, `QuranText` draws the rasm once, and Settings
has no slider to hide it behind. A screenshot gate pins that absence
(`settings_has_no_letter_weight_control`) so the control cannot come back without a real
multi-weight family to drive it.

What survives from that work is the mute rule: the silent-letter pass scales the ink's **own
alpha** (`letterColor.alpha × MUTED_LETTER_ALPHA`), so a translucent or invisible chosen ink stays
invisible when muted.

Two words in the whole Quran carry signs of different meaning: `مَّرۡقَدِنَاۜۗ` (36:52) resolves
to STOP (`WaqfHint.rank`), so its سكتة is printed in the stop ink; `مَلَٰٓئِكَةࣰۖۙ` (74:31) resolves
to PROHIBITED, so its صلى is printed in the red do-not-stop ink. Paint order follows rank, leaving
the strictest instruction on top.

---

## 5. Shape & spacing

### 5.1 Radius ramp

One strictly-increasing ramp (`Radius` in `ui/theme/Tokens.kt`). Never hard-code a corner.

| Token | dp | Alias |
|---|---|---|
| `xs` | 8 | — |
| `sm` | 12 | `badge`, `tile` |
| `md` | 16 | inline control, text field |
| `lg` | 20 | `segment`, inset row, segmented track |
| `card` | 28 | **cards, floating panels** (`panel`) |
| `xl` | 32 | dock, sheets, reading pane, header capsule |
| `xxl` | 40 | expanded sheet, hero |
| `pill` | 999 | chips, nav-only dock, search, drag handle |

`tileRadius(size)` scales a tile's corner with its size (8 → 20 dp).

### 5.2 Spacing — a 4 dp rhythm

`0, 2, 4, 8, 12, 16, 20, 24, 32, 44, 64` (`none, xxs, xs, sm, md, lg, xl, xxl, xxxl, huge, giant`).

Screen padding 20 · card gap 12–16 · card inner padding 16.

| Group | Tokens (dp) |
|---|---|
| Tiles | `sm 32, md 40, lg 48, xl 56, hero 76, numeralHero 152` |
| Controls (circular) | `sm 36, md 40, lg 44, xl 52, play 64` |
| Bars | `thin 4, thick 6` (seeker track 2, thumb 12; wave scrubber lives in `ScrubberGeometry`) |
| Icons | `xs 13, sm 15, md 18, lg 22, xl 26, hero 44` |
| Max content width | 760 |

### 5.3 Dock geometry — the numbers are the contract

```
playerHeight 58   navHeight 58   indicator 40
icon 22           iconActive 20  touch 44
margin 10         inset 12
```

- Both halves are **equal height** (58) so the seam divides the panel in half rather than cutting a
  tall nav off a short player.
- The selected indicator is a **true circle** (40), not a lozenge. A pill-shaped indicator reads as
  a filter tag, not as "you are here".
- `iconActive` (20) is **smaller** than `icon` (22) on purpose: it sits inside a 40 dp disc, so 20 dp
  is exactly half the disc and rhymes with the mini-player's play bubble. Trust the number; do not
  "fix" it to match `icon`.

**`dockInset = playerHeight + navHeight + margin × 2 + inset = 148`**
(`navInset = 90` collapsed.)

Screens owe the dock `dockInset` (`DockGeometry`), sized for the dock **at its tallest**, never a
literal and never the collapsed height. A screen cannot know whether something will start playing
while it is open, and reserving later would make its list jump. The shell measures the real dock
height and publishes it as `LocalShellInsets.bottom`; screens use that measured value.

### 5.4 Header & frame geometry

```
margin 10   minHeight 72   contentPadding 20   capsule radius.xl
```

`GlassHeader` owns the status-bar inset and the morphing search capsule. `ScreenFrame` mounts the
header (and an optional floating sub-header) as siblings **outside** the screen body's
`backdropSource`, and reports the combined top inset so lists can scroll smoothly behind both.

### 5.5 Span grid geometry (`DownloadsGeometry`)

The downloads sheet's numbered span grid is the one control in the app with more than a hundred
cells, so its numbers are tokens rather than one-offs:

```
spanCell 40   spanDisc 30   spanDiscAnchor 34   spanAreaMax 236
```

`spanCell` is the **touch target**; the visible disc is smaller, because `§11` asks for a 44 dp
target, not a 44 dp mark, and eleven columns of solid discs would push the estimate and the action
off the sheet. `spanAreaMax` caps the grid's height so it scrolls on its own while everything below
it stays put — 114 surahs is fifteen rows, and the download button must never be scrolled away from
the span being picked.

### 5.6 Reader geometry (`ReaderGeometry`)

One contract for the verse unit's frame, its layer insets and the page rhythm (round 3, D64–D67):

```
verseFramePaddingH 8   verseFramePaddingV 4   frameStroke 1
panePaddingH 8         panePaddingV 6         layerInset 4
ruleToPane 4           layerSpacing 8         unitGap 12
dividerHeight 22       dividerMotif 15        basmalaBottom 8
boundarySpacing 8      quranTextBleed 6
playSealSize 30        playSealRing 1         playSealTouch 44
layerRuleHeight 44     dividerLabelGap 8      markGap 5
playSealLiveRing 1.4   playSealWaveAmplitude 0.6
playSealWaveLength 9   playSealDot 2.4
```

The verse frame (`radius.lg`) and the single layers frame (`radius.xs`, because a one-line row is
only about 32 dp tall) sit on the **same 4 dp outer margins** — the layers are not indented under the
verse, they are the second rank of one grid. Round 8 (D72) collapses all translations/tafsirs into
that one frame; the numbered rules are dividers inside it. The numbered rule is 22 dp; its motif is
15 dp and no longer equals the band height. `translationIndent` is retired. Translation leading is
`translationLineHeight = 1.55 × body` (`ui/quran/QuranTypeScale.kt`), never a literal.

The **play seal** (round 8, D68) is drawn at 30 dp inside a 44 dp touch square:
`playSealSize` is the visible disc, `playSealTouch` the hit area. A labelled layer rule grows from
`dividerHeight` 22 to `layerRuleHeight` 44 to hold that square; a plain rule keeps 22. **Round 19
(D127):** the verse's number and seal no longer share a vertical column in the frame's left gutter —
they sit **horizontally at the end of an `AyahRule`** above the Arabic pane, the same rank a layer's
name + seal hold on their rule. The ayah rule reuses `layerRuleHeight` (44), so the seal keeps its
full touch target and no new geometry token is minted; `ornamentGap` and `playSealGap` are removed
with the gutter (the rule uses the layer rules' own `dividerLabelGap` / `markGap`). While sounding,
the seal's own rim becomes a sine wave of `playSealWaveAmplitude`
around a `playSealWaveLength` wavelength, with a `playSealDot` at the progress head (D71); the
`playSealLiveRing` is that live stroke.

---

## 6. Depth: blur, borders & elevation

Depth is **not** a drop shadow. It is a three-part recipe, in order of importance:

1. **Background blur** (custom `Backdrop`, `ui/components/Backdrop.kt`; API 31+). Shell chrome
   samples the ambient canvas (`zIndex = 0f`) and each screen body (`zIndex = 1f`) into sharp
   `GraphicsLayer`s and composites only the region behind each pane into a **0.5×** downscaled,
   padded, offscreen layer with a **22 dp** blur and a **1.22×** saturation boost. Invalidation is
   draw-phase only (`Snapshot.registerApplyObserver`), so scrolling never recomposes the chrome.
2. **Translucent fill** (`glassFill` / `glassFillStrong`, or the frost trio) — gives the pane its
   colour and keeps text legible over busy content.
3. **Bright hairline + top rim** — a 1 dp `glassBorder` stroke plus a **3 dp** top-edge
   `glassHighlight` gradient. Never a highlight over the upper half; it blows out.

**Modal backdrop.** While a sheet is open, or as the full player opens, the shell blurs the content
box (canvas + nav + dock) by up to **18 dp** (`FrostGeometry.backdrop`). The sheet/player is a
sibling *outside* that blur — it is the surface the blur exists to reveal. On API 29–30 there is no
`RenderEffect`, so the sheet fades the same progress into a frost scrim (`scrimMax = 0.30`) instead.

**A dialog window inherits no `CompositionLocal`** (round 5, D54). `GlassSheet` renders into its own
`Dialog`/`DialogWindowProvider`, which is a separate composition: design locals provided above it in
the app tree are simply absent, so a sheet drawn from `LocalHawraaTokens` silently falls back to the
default palette — dark canvas, wrong accent — while every value in the calling screen looks correct.
`GlassSheet` therefore captures `LocalHawraaTokens`, `LocalGlassColors`, `LocalQuranColors`,
`LocalHawraaGeometry`, `LocalHawraaDarkTheme`, `LocalMotionPreference` and `LocalHapticsEnabled` at
its call site and re-provides them inside the window. Any new global token added to the design system
must be added to that list, or sheets will drift one round behind the app.

| Elevation | dp | Use |
|---|---|---|
| `None` | 0 | content cards, rows, reading panes |
| `Dock` | 5 | a control lifted like the dock |
| `Panel` | 6 | action box, reading pane, floating panes |
| `Float` | 12 | sheets, menus |

The dock's frost pane itself carries a soft **8 dp** lift (`dockElevation()`), deliberately shallower
than `Float`: a floating *control* is lifted off the page; a dock is a *surface*. Content cards get
**no** shadow — their fill + border + rim draw the edge.

**API 29–30 fallback:** no blur; content glass raises to `glassFillFallback`, chrome paints
`frostFallback`, and border + rim stay. The pane still reads as a distinct surface; legibility never
depends on blur.

---

## 7. Iconography

- **One family:** Material **Rounded**, behind the semantic `ICON_GLYPHS` catalog in
  `ui/components/Icon.kt`. Screens ask for `"play"`, `"history"`, `"back"` — never import an icon set
  directly. Only `Icon.kt` imports one. A glyph that is missing is added to the catalog, never
  hand-drawn per screen. `IconCatalogTest` pins the catalog.
- **Interactive glyphs live in circular bubbles** (`BubbleButton`): outlined by default, filled
  `accent` for the primary action (play, the one main action) and the selected dock destination.
- **Directional glyphs are auto-mirrored** (`Icons.AutoMirrored…`) so back/next stay correct in RTL.
- A glyph whose meaning changes (play ↔ pause, playing ↔ paused) **cross-fades**; it never swaps
  instantly in place.
- The password eye (`ui/components/EyeGlyph.kt`) is drawn from two quadratics and a disc rather than
  imported, because the core icon set has no `Visibility`/`VisibilityOff`. Before adding an icon
  dependency, check whether the glyph is two shapes in a `Canvas` — it usually is.
- **The reading surface's controls are drawn, not imported.** Round 4 (D50) gave layers four drawn
  marks (book, book-and-lamp, voice, qalam); round 8 (D68) retired them from the rule in favour of
  the layer's **name + play seal**, so `ReaderMarks.kt` is gone. The page's one control,
  `ReaderPlayControl` (`ui/quran/ReaderPlay.kt`), keeps that hand: a drawn accent disc, rim and
  rounded triangle, never a Material play glyph. A borrowed duotone pack is still forbidden on the
  reading surface: at 15 dp a two-tone glyph collapses into a smudge. Chrome — header, dock, sheets
  — still uses `ICON_GLYPHS` and nothing else.
- **`zen` is a drawn glyph in the chrome catalog** (round 10, D88; redrawn by D90): the sun sunk into
  still water — 230° of a true circle whose legs land on the horizon, one ripple under it — the entry
  inside the featured verse card. Like `translationName` it is a semantic key in
  `ICON_GLYPHS`, and its construction rules live in `ICONS.md`.
- **`translationName` is a drawn glyph in the chrome catalog** (round 9, D84): an open book over a
  nameplate, marking the layer name above a player translation. It is the second drawn chrome glyph,
  after `quickMove`, and its construction rules live in `ICONS.md` at the module root.
- **`quickMove` is a drawn glyph in the chrome catalog** (round 5, D54; redrawn): a thin compass
  ring with a two-tone needle resting inside it, pointing north-east — the universal "find a place
  and go there" mark, in the app's 1.7-stroke outline family. The old three-band ruler read as
  sliders (settings) rather than navigation. It is built as an `ImageVector` in `Icon.kt` beside the
  imports, because the core set has no outline glyph for it.
- **A preset's mode is told by its mark** (round 11, D118): `presetAuto` (the drawn preset mark, a
  recipe on a line) for an automatic pattern, and **`recite`** — a check landing on a filled **khatam
  seal** — for a manual one. The pair appears everywhere a pattern is named: the selection box pill,
  the preset card, the history segment rail, the history row and the detail sheet. Two patterns the
  reader distinguishes by *what they do* must be distinguishable *without reading*, so the mode is a
  mark and never a text badge. Construction rules live in `ICONS.md`.
- **The shipped list is two patterns** (narrowed from round 16's three): **خودکار** — automatic,
  the default and the default layout, Shakernejad then Maleki then Ansarian; and **دستی** — the same
  Shakernejad voice, the flow Shakernejad then Ansarian then Maleki (the page arranged Ansarian then
  Maleki), recited by the reader with nothing played by itself. The two rows share the voice and
  the two translations, and their marks (`presetAuto` / `recite`) say which one plays. A fresh
  install seeds nothing else; the list is a statement about how this app is meant to be used, not a
  settings inventory. The layout sheet and the selection box list only these saved presets: there
  is no bare «چیدمان پیش‌فرض» / "Default layout" row or pill (removed round 27).

---

## 8. Motion

Motion is governed by `useMotionEnabled()` (`ui/theme/Motion.kt`) = OS "remove animations" × the
in-app preference (`System` / `Full` / `Reduced`). When false, substitute the **final value** — never
rely on the platform flag alone.

- **Springs** (`HawraaSpring`): bouncy/gentle/sheet/snap/page, plus `playerOpen` (a hair of
  overshoot) and `playerClose` (no bounce on dismiss).
- **Duration ladder** (`HawraaDuration`): instant 120, exit 130, quick 180, base 260, crossfade 400,
  screen 420, scrubber 380, playback tick 1000, pulse 900.
- **Page transitions (ocean current):** dock tab switches glide laterally along `tabOrder` with
  `OceanSwellEasing`; pushes rise while the parent recedes; pops reverse. Each transition fires a
  bounded `AmbientCanvas` surge and a `WaveSweep` crest (aqua band, dual sine crests, a glider with a
  twin wake). Both are absent under reduced motion. `WaveSweep` mirrors the logical tab direction for
  RTL itself.
- **Reveal stagger (`OceanCascade` + `Modifier.oceanEntrance`):** initially visible list items
  (`index < 10`, first 850 ms) enter sequentially (`stagger(..., step 32, max 230)`), rising 14 dp
  with a 5 dp lateral weave and a 0.978 → 1 settle. Items composed later while scrolling skip the
  delay. Layer-only transforms; no relayout.
- **Player morph:** one normalised `t` (`0` = dock capsule, `1` = full screen) drives bounds, corner
  (`mini × (1 − t^1.6)`), the dock-row/content cross-fade, and the hero identity flight. Opening and
  closing are springs; a downward pull moves the same `t` and either settles back or dismisses by
  distance (`pullDismiss = 105 dp`) or velocity (`pullFling = 520 dp`), normalised over at least
  `pullFloor = 420 dp`.
- **`WavyProgress` drift** (`rememberWavePhase`, the mini-player's ambient wave) and the player header's
   **playing equaliser** (`PlayingPulse`) are the only unbounded animations. The wave's callers pass
   `0f` under reduced motion so it holds its resting phase; the equaliser holds `pulseStaticPhase`.
   `PlayingPulse` itself is retired with the header it lived in (plan 18 D91), so on a verse run the
   wave is the only unbounded animation left; `pulseStaticPhase` stays for whatever names it next.
   Everything else is bounded.
- **The player loader is a bounded-by-motion unbounded animation** (plan 19 D99): the `SwimmerLoader`
   orbits a circular current only while a source resolves, and under reduced motion it holds a static
   ring with one glider at a fixed angle — never an idle loop. It is the third permitted unbounded
   animation, with the wave drift and the pulse; every other player motion (the play↔loader swap, the
   chrome/zen fades, the verse crossfade) is bounded.
- **One owner per animated property** (plan 19 D98/D103/D105): a surface must not animate the same dimension twice.
   The featured verse card's height is a **single explicit `animateFloatAsState` value** (D105) — not
   `animateContentSize`, which does not interpolate when combined with `weight`/`fillMaxSize` and lays
   content out at the *final* size; the text inside crossfades with `AnimatedContent` and carries **no**
   `SizeTransform` and **no** slide, so the two cannot fight the way plan 16 D86 combined them. The verse
   reads from the **top** (D103) so the zen grow is smooth, and `weight(1f, fill=true)` only reserves the
   card's slot so the scrubber is pinned (D105), never pushed off-screen.
- **No travel motion on the dock indicator itself** — a tab tap is a press spring
  (1 → 0.92 → 1.05 → 1) and a haptic, nothing more.
- **Haptics** via `Haptics.trigger(HapticIntent)` / `rememberHaptics()` (`HapticIntent`: tap, select,
  press, success, warning, error, scrub), with a master switch; fires once on press.

**Never animate:** Quran text size, scroll position after a deliberate reader scroll, or the canvas at
idle (the navigation surge is its only movement).

---

## 9. Component specifications

Every component is a glass/frost pane unless noted. Compose names in parentheses; paths are relative
to `app/src/main/kotlin/ir/hawraa/quran/`.

### 9.1 Surfaces

- **GlassSurface** (`ui/components/GlassSurface.kt`): the base pane — `glassFill` + 1 dp
  `glassBorder` + 3 dp top rim. Variants: `strong` (sheets, action box, reading rim,
  `glassFillStrong`), `filled = false` (outline only), `rimLight = false` (quiet rows), and
  `elevation: None | Dock | Panel | Float`. This recipe is legible without blur.
- **FrostedSurface** (`ui/components/FrostedSurface.kt`): crystalline shell pane. `frostBase` +
  sampled `BackdropBlur` (or `frostFallback` on API 29–30) + `frostScrim` + `frostSheen` +
  deterministic grain + curved inner top catchlight + contour-following bevel border. Used **only**
  by the header, dock, mini-player and player capsule.
- **GlassSheet** (`ui/components/GlassSheet.kt`): modal bottom sheet on `canvasBase`, `radius.xl`,
  hairline border, 36 × 4 drag handle, scrim. It raises `SheetPresence` so the shell frosts the
  content behind it. Title + optional subtitle + icon bubble + close bubble + `HairlineWave`.
  Round 8: on dismiss it ebbs *and* **slides its own window down** (`sheetState.hide()`) so the exit
  matches the enter instead of cutting out in one frame; and the reader's layout sheet **morphs in
  place** into the preset editor (`AnimatedContent`) instead of closing one sheet to open another.

### 9.2 Header & frame

- **GlassHeader** (`ui/components/ScreenHeader.kt`): the one floating heavy-frost capsule. Anatomy:
  `[leading bubble] [overline + title + optional subtitle] [weight] [ActionCluster]`. Owns the
  status-bar inset. A trailing search bubble morphs the capsule into an inline search field; query
  and results stay in the view model. `userTitle = true` enables per-text RTL detection
  (`isRtlText`) and the Estedad face for Persian titles. `onTitleClick` (optional) makes the title
  block itself a tap target (`testTag("header-title")`) with a `Select` haptic; the reader uses it
  so tapping the surah name opens quick move on the `SURAHS` tab.
- **ScreenFrame** (`ui/components/ScreenFrame.kt`): composes a screen's header + optional sub-header
  outside the body's `backdropSource(zIndex = 1f)` and reports the combined top inset.
- **Back bubble policy.** `History` is a top-level peer and shows **no** back bubble. `Settings` is
  also a dock peer but shows one, because it is reachable from Home too and the shell can pop it;
  `Downloads`, `Guide` and `Reader` show one (`BubbleButton` with `ICON_GLYPHS["back"]`) as pushes.
  The preset manager is a **sheet from Settings**, not a pushed screen, so it closes with its own
  bubble instead. Home shows settings, not back.

### 9.3 Controls

- **BubbleButton** (`ui/components/BubbleButton.kt`): circular glass icon button. `filled = true` →
  solid `accent` disc with an `onAccent` glyph (the primary action); `filled = false` → outlined
  disc with `glassBorder` and an `icon`-coloured glyph. `busy` swaps the glyph for in-place
  `SpinnerRing` and keeps the press. Minimum 44 dp touch.
- **PrimaryButton** (`ui/components/Buttons.kt`): the one filled pill for a screen's main action,
  `controls.xl` tall, Estedad label, `onAccent` text; no shadow of its own.
- **GlassChip** (`ui/components/GlassChip.kt`): a **filter/toggle** pill. Selected = `accentSoft`
  fill + `accent` hairline + `accent` label; unselected = `glassFill` + `glassBorder` +
  `textSecondary`. A chip is a filter; a segmented control is a choice.
- **GlassSegments** (`ui/components/GlassSegments.kt`): one-of-N choice. One `glassFill` track with a
  hairline border and 4 dp inner padding; the selected segment is a filled `accent` pill with an
  `onAccent` label. It reads `LocalGlassColors`, not `MaterialTheme.colorScheme`, so it matches every
  pane around it. **Anything choosing one-of-N uses `GlassSegments`.** (`SegmentedPill` is the
  Material-palette legacy sibling; do not reach for it on a glass screen.)
- **Fields** (auth): hand-built inset tracks with a visible label above, hairline border that warms to
  `accent` on focus. No Material outlined field, no floating label.

### 9.4 The dock (`ui/components/AppDock.kt`)

**One panel, two halves.** The mini-player row and the icon nav are one `FrostedSurface`, so their
geometry cannot disagree.

```
╭─────────────────────────────────────────╮  FrostedSurface, radius.xl (pill when nav-only)
│  ▢  فاتحه · آیۀ ۳      (▶) (⌒▶) (▮▶) (✕) │  playerHeight 58   ← only while playing
├─────────────────────────────────────────┤  seam: HairlineWave, inset 12
│    ⌂        ▤         ◷        ⚙        │  navHeight 58
╰─────────────────────────────────────────╯
   margin 10 from the safe-area edge, inset 12 horizontal
```

- **Collapses when idle.** Height animates between `navHeight` and `playerHeight + navHeight + seam`
  from one shared value; the seam lives inside the fading group so it cannot outlive the row.
- **Navigation is icon-only, four peers in reading order:** `Home` · `Read` · `History` · `Settings`
  (`DockTab`). No labels, no raised centre action. Selected = filled `accent` circle (40) with the
  glyph tinted `onAccent` at `iconActive` (20); unselected = `textSecondary` at `icon` (22). Every
  peer has a 44 dp target, `Role.Tab`, and a `selected` semantic.
- **The nav current explains the switch** (§8); under reduced motion it is instant and the crest is
  absent.
- **MiniPlayerRow** (same file): identity tile 40 dp, title (`labelLarge`) over subtitle
  (`labelSmall`, `textSecondary`), a `WavyProgress` leaf, then exactly four actions: play/pause
  (filled accent, 40), **play until** (outlined, 36), **change preset** (outlined, 36) and **close**
  (outlined, 36). The whole leading region is one tap target that opens the full player; the trailing
  bubbles sit outside it. No surface of its own — the dock owns the panel.
- **The two choosers are drawn glyphs, not stock icons** (`Icon.kt`): **play until** is a soft
  open-footed **mihrab arch** (the division boundary) with a play triangle resting inside;
  **change preset** is a **bookmark ribbon** with a play triangle in its body. Both are hand-built
  `ImageVector`s in the Rounded family and registered as `playUntil` / `preset`.
- **Play until** stops the current run at the end of the chosen division — `page · surah · rub' ·
  hizb · juz` — using the bundled `MushafIndex` (pages, hizbs and 240 rub' quarters) and the pinned
  `AyahNumbering` table. It opens the **floating popover** (`DockPopover.kt`), not a modal sheet or
  a stock dropdown. A plain queue is trimmed to the boundary and keeps its place; a preset hands the
  boundary to `PresetPlayer`, which ends before the first later-verse cue. A whole-juz file disables
  the action (there is no verse boundary inside a single juz track). The chosen division is carried
  in `PlayerUi.playUntilScope` / `NowPlayingUi.playUntilScope`, so the active chip is selected in
  both the popover and the player's chips; it is cleared when the run stops, ends or a new run
  starts.
- **Change preset** opens the same popover listing `تلاوت ساده` and every saved preset; the running
  one is selected. **Close** stops the sound (and closes the preset sitting) before hiding the row —
  it is not the full-screen sheet's collapse, which keeps playing.
- **The popover is a floating card, not a sheet** (`ui/components/DockPopover.kt`,
  `DockPopoverKind` / `DockPopoverLayer`): a `FrostedSurface` card that rises just above the
  mini-player (`bottomInset` = the measured dock height), pinned BottomCenter inside the dock's own
  margins, with a full-bleed transparent scrim that dismisses on an outside tap. Header = accent
  icon disc + title/subtitle + close bubble; body = a `FlowRow` of `GlassChip`s (`dock-until-<scope>`,
  `dock-preset-plain`, `dock-preset-<id>`). It is a **sibling of the dock and the blurred shell**, so
  it samples the same backdrop and never reflows the page. The full-screen player's capsule row
  mounts the same layer above itself. Enter/exit (fade + rise + 0.94→1 scale) is gated by
  `useMotionEnabled()`.
- The dock is a **sibling** of the scrolling content, never inside it.

### 9.5 Reader parts

- **SelectionActionBox** (`ui/components/SelectionActionBox.kt`): the floating action box over the
  current selection. **A selection is single** (round 8 follow-up): one verse, or one of its
  translations/tafsirs, and the box is a **preset chooser** — each saved preset is a labelled pill
  with a play triangle, and tapping one starts *that preset's recipe* from the selected verse
  **and switches the page layout to it**, so the reading surface and the sound agree (round 8
  follow-up, superseding D32's ad-hoc "play selection"). The pills are the saved presets only —
  the old leading **Default layout** pill was removed in round 27. **Round 11 (D118):** a pill's
  mark is its pattern's **mode** — `presetAuto` for an automatic recipe, `recite` for a manual one
  — and the two are offered together, because the reader is choosing *how* to recite, not browsing
  a settings list. Tapping a **manual** pill does not start a run: it opens a manual session (see
  `ReadUpToBar` below) and applies **its arrangement** as the page layout — round 15, D124: a
  manual pattern arranges panes exactly like an automatic one, and only its *behaviour* differs. A
  manual pattern that arranges nothing sets no layout, so it cannot blank the page. **Round 14
  (D123):** the box asks exactly one question, so it **closes on the answer** — any pill dismisses
  it — and its first control is a **close** bubble at the *beginning* of the row (physical right in
  RTL, left in LTR) behind a hairline, so the exit is not at the end of a scroll. The trailing **download**
  bubble is gone: downloading is a *page* task that the player sheet owns, and in this row it read
  as one more thing to do with *this verse*. **Round 26:** the box ends in a fixed **`+` bubble**
  (`selection-new-preset`, behind a hairline and **outside** the horizontal scroll) that opens the
  preset editor sheet (`PresetEditorSheet`) over the reader. The selection stays put behind the
  sheet, so the freshly saved preset appears in the box on dismiss. The preset row scrolls
  horizontally inside the box and never overflows the page. It appears when something is selected
  and disappears when cleared; the
  reader anchors it above the verse, flips it below when there is no room, and keeps it clear of the
  dock. It replaces the old permanent bottom bar. It is a **`FrostedSurface`** — real blur, the same
  glass as the header and the dock (round 5, D53) — and the reader mounts it in `ScreenFrame`'s
  `overlay` slot, **not** inside the scrolling body: a `backdropSource` descendant would composite a
  copy of the page that contains itself, so a frosted pane nested in the content can never match the
  header no matter how its fill is tuned.
- **ReadUpToBar** (`ui/screens/reader/ReadUpToBar.kt`, round 12 **D120** — supersedes round 11's
  `MarkSeal`): the manual pattern's **ruler**. A hairline held at the **vertical middle of the
  screen**, a **glass tab** at the **physical right edge** carrying the drawn `recite` mark and the
  words «تا اینجا خواندم», and a small glass **close** button beside it. The reader scrolls the
  mushaf until the verse they finished sits on the line, then taps the tab: the verse the rule is
  *crossing* is a **boundary**, so the one that gets recorded is the verse **above** it — never the
  sounding verse, because a manual pattern is self-paced and the reader may be listening to something
  else or to nothing at all. It **closes** the history item at that verse, and the session with it.
  **Three rules, all earned:** (1) it is glass — a `FrostedSurface` tab and close button, the same
  real-blur pane as the header, the dock and the selection box, because the round-11 opaque disc
  with an accent rim read as a piece of another app floating over scripture; (2) **playback never
  takes it away** — a play tap, a pause, a stop and the end of a run all leave it alone (the seal
  used to be torn down by any verse play, which made it useless for exactly the statement it exists
  for); a **mark** is the one thing that does end it, because the recitation is over (D121);
  (3) **the rule is page ink, not chrome** — it fades from `quran.hairline` at the
  far end to `quran.accent` under the tab, because a white chrome hairline is invisible on
  parchment. It is mounted in `ScreenFrame`'s overlay (the blur must not sample itself) and is
  centred, which is where the rule sits. `testTag`s: `reader_mark_tab`, `reader_mark_close`. After a
  tap the tab reads «ثبت شد» / "Saved" for the hold (1.6 s), then the bar leaves with it — a
  confirmation that flips back to the action label on its way out is a control that looks like it
  failed.
- **MahiMark** (`ui/quran/MahiMark.kt`, round 7 **D56**): the **verse-number element** — a completely
  new, **drawn** marker replacing the licensed Rub-el-Hizb shamsa **on the reading surface**. A Persian
  numeral (Estedad, `tnum`, `toPersianDigits`) in a clear **rounded chamber** framed by **khatam corner
  ticks** with one **hairline sine-wave rim** across its base (`Ornament.mahiCradle`); Iranian-Islamic
  tilework meeting the app's **wave/fish motion language**. The chamber can never be smaller than the
  numeral and its **width adapts to digit count** (`mahiNumberScale` + `reader.ornamentDigitExtra`), so a
  large verse number (up to 286) **never spills**. Unfilled = `ornamentRing`; selected = `mark`; playing =
  `accent`; **selection outranks playback**; round 2 D44 placement kept — the pair sits at the block's
  **end, physically left, in both locales** (round 19, D127: set **horizontally at the end of the
  `AyahRule`**, not a vertical gutter column). **Motion** (`useMotionEnabled`, reduced-motion → resting
  rim): static rim at rest; **only the verse being recited** drifts its rim phase (`rememberWavePhase`);
  no numeral animation, no per-verse infinite animation. **No new colour, no new font.** **`AyahOrnament`**
  (`ui/quran/AyahOrnament.kt`): retained for the **player's featured-verse card**; still the licensed
  Rub-el-Hizb (`res/drawable/ayah_marker.xml`, Delapouite, CC BY 3.0, `assets/licenses/…`); **not** used
  for verse numbers on the reading surface.
- **VerseBlock / Pane** (`ui/screens/reader/ReaderScreen.kt`): one verse is a Column — the Arabic
   pane spans the **full width of the frame**, and the verse-number marker + its play seal open it on
   an **`AyahRule`** above the text (round 19, **D127**; placement above set by **D128**, superseding the
   end-gutter column of D44/D56/D68).
  Every translation/commentary pane below spans the **full width of the page**. The old 26 dp name
  column is gone (round 4, D49): the layer's name rides the rule above its own pane. Each pane owns its
  selection state and draws its own wash and `reader.selectionBar` (3 dp) leading-edge bar. **Round 7
  (D58, revised by D127):** the **verse frame wraps the Arabic pane AND the verse-number marker** as one
  unit — 1 dp `hairline` + `radius.lg`; `MahiMark` sits inside the frame, **at the end of the `AyahRule`
  under the Arabic** (not a centred gutter column). **Round 3 (D64–D67, supersedes D58-rev's "translations are unframed"):** the verse frame is
  1 dp `frameEdge` + `radius.lg`, inner **8 dp H / 4 dp V**; the verse's translations/commentaries
  share **one** quiet framed inset — `pageVariant` fill + 1 dp `frameEdge` + **`radius.lg`**, inner
  **8 dp H / 6 dp V** — on the **same 4 dp outer margins as the verse frame** (one full grid).
  **Round 8 (D72):** that inset is a single frame around **all** layers, with the `VerseDivider`
  rules as dividers inside it (no per-layer frame). **Round 8 follow-up:** both frames share
  `radius.lg`, so the verse and its layers read as one unit rather than two differently-rounded
  shapes. `ruleToPane` 4 dp between rule and pane, `layerSpacing` 8 dp between layers,
  `unitGap` 12 dp between verse units. Selection/playing wash and the 3 dp bar draw over the inset.
  Translation line height is `translationLineHeight` (**1.55 × body**), not a literal. **Round 7 (D57):** the layer-name label
  on `VerseDivider` is smaller (`reader.dividerLabelSp`, Estedad).
- **MushafBanner** (`ui/quran/MushafBanner.kt`): the surah heading as a **tazhib cartouche** (round
  4, D51) — the name in a pointed, tinted, double-ruled tablet, «سورۀ N» and «جزء N» in smaller
  tablets on the same axis, a double rule with a diamond knot between them, and a terminal knot at
  each margin. The full-width tinted band is retired: the tint marks the *title*, not the page.
- **MushafMarkers** (`ui/quran/MushafMarkers.kt`): the Iranian-Islamic rules.
  `VerseDivider` is the rule above a layer's pane (round 4, D49; play seal round 8, D68): khatam
  star at the start, hairline, then at the **end** — set horizontally — the layer's name in Estedad
  and its **play seal**, closed by a boteh. It carries the **same horizontal padding as the pane
  below it**, so the label and the rule line up with the text they name. The layer-name label is
  **`reader.dividerLabelSp`** (≈11 sp, round 7 **D57**), smaller than `bodySmall`. The old kind and
  medium glyphs are retired: the name already says what the layer is, and the play seal is the one
  action the rule offers. With no label it is the plain ornament: khatam · hairline · three-diamond
  cluster · hairline · boteh (no seal — there is no layer to play).
  `AyahRule` (round 19, **D127**; placed **above** the Arabic by **D128**, like a layer rule above its
  pane) is the verse's own rule, set inside the verse frame: the same khatam · hairline · boteh frame
  as `VerseDivider`, but the caption is the
  **`MahiMark` number** and the action is the ayah's **play seal** — so the number and the seal sit
  horizontally at the rule's end, exactly as a layer's name and seal sit at the end of its rule. It
  carries the **same horizontal padding as the Arabic text below it**, and reuses `layerRuleHeight` for
  the seal's touch target. The seal is drawn only when the ayah can be played; the number always rides
  the rule. Ornament hues only (`mark`, `hairline`) — the one accent on it is the play seal, the page's
  single control.
  `BoundarySeparator`: a **double** hairline with the label centred on it inside a pointed
  **cartouche** (round 4, D51 — a rounded rectangle is an app chip, a cartouche is a heading). It
  takes a `BoundaryText(from, to, context)` rather than a finished string (round 5, D52): a boundary
  is a *crossing*, so the two ends are kept apart and the crossing is **drawn** — `pageTurn()`, a
  hairline shaft and a rounded chevron head, «صفحۀ ۱ ⟨←⟩ صفحۀ ۲ · جزء ۱ · حزب ۱». The old `‖` was a
  break symbol on the one line whose job is to say the reader carries on. The whole row is pinned
  `LayoutDirection.Rtl` in every locale: the label's words are Persian and its arrow points the way
  the reader reads, so following the locale would flip the ends and point the arrow backwards. Juz and
  hizb boundaries are one separator reading end ⟨←⟩ start. Ornament hues only: `hairline`, `mark`,
  `translation` — never the accent. The **page** boundary is the one tap target: it is a
  `Role.Button` (`Select` haptic, labelled with the pages tab) that opens quick-move on its `PAGES`
  tab, because the label is the page the reader is about to cross; juz/hizb/rub' boundaries stay
  ornament with no click action.
- **ReaderPlayControl** (`ui/quran/ReaderPlay.kt`): the page's per-element **play seal** (round 8,
  D68) — a soft `accentSoft` disc, a 1 dp `accent` rim and one rounded right-pointing triangle,
  drawn on the page's own hand, never a Material glyph. This is the one control the
  reading surface carries, so it is the one place the accent is interactive. Idle: wash + rim +
  accent triangle. Sounding: the disc fills `accent`, the glyph becomes **two rounded pause bars**
  on the lighter live ink, and the whole seal fades to **0.92** — a gentle "this is the live one"
  without competing with the page (D71). Tap while sounding to pause; tap again to resume. The
  invisible touch square is `playSealTouch` (44); the visible disc is `playSealSize` (30). One seal
  per element — beside `MahiMark` at the end of the ayah's `AyahRule` (round 19, D127), at the end of
  each layer rule — and each seal plays **only** its element (D69).
- **Seal border = the player** (round 8, D71). While an element sounds, **only its play seal's
  border** animates — never the verse or layer frame, which stay quiet 1 dp `frameEdge` jadval. The
  seal's rim becomes a slow **sine wave**, the played portion of that ring is stroked solid, and a
  **dot** rides the head. The disc's **fill is drawn from the same wavy path as the border**, so the
  background can never spill past the animated edge. Fill and ink are chosen so the ink is always
  the **lighter** of the pair — teal fill + white wave in light, dark fill + mint wave in dark — so
  the border and progress read clearly in both themes. `progress()` is read ~60 times a second —
  0…1 is a true fraction, **negative** means the source has no duration (TTS or a preset run, which
  drives its own player) and the head **sweeps** instead of claiming a percentage. Motion is gated
  by `useMotionEnabled()`; with it off the ring is flat and the dot sits still at the true fraction.
  A verse still uses two frames and no more (D72): the Arabic frame, and one frame around **all**
  translations/tafsirs — never a frame per layer.
- **QuickMoveSheet** (`ui/screens/reader/QuickMoveSheet.kt`): the header's `quickMove` bubble opens
  the **atlas** (round 5, D54) — see §10.9. Its inks come from `LocalHawraaTokens`, not
  `LocalQuranColors`: the sheet is shell, not paper, and `hairline` is a dark ink meant for a light
  page (on the dark canvas every tick and ruler vanished).
- **PageFrame** (`ui/quran/PageFrame.kt`): the page's margin rule (round 4, D51) — a double gold
  jadval fixed to the viewport and drawn behind the scroll, fading out at both ends instead of
  meeting the floating header and the dock at a hard corner. The frame is the page; the text moves
  inside it.
- **QuranText** (`ui/quran/QuranText.kt`): the only entry point for Quran typography, so letters,
  diacritics and waqf signs stay independently colorable (§4.4). Never draw Quran text with a plain
  `Text`. It reads its face from `LocalQuranFace`; the third pass is drawn only for the 2648 verses
  that carry a sign, and is offset from the word by the face's `waqfGapEm` so `51:50`'s صلى no longer
  touches `ٱللَّهِ` in the OFL faces. Vazeh uses zero offset for the reason given in §4.4.

### 9.6 Player parts

- **Scrubber** (`ui/components/player/Scrubber.kt`): a wave-shaped seeker with a glowing head and
  `tnum` clocks; indeterminate while waiting. **WavyProgress** is the dock's ambient wave.
- **TransportControls** (`ui/components/player/Transport.kt`): previous / play-pause / next; play is
  the 64 dp filled bubble, the others 48 dp outlined bubbles. While a source resolves the filled bubble
  becomes a **`SwimmerLoader`** (plan 19 D99) — the same accent disc, but a glider with a twin wake circling
  a current instead of a Material arc (the `WaveSweep` fish at 64 dp), and the play⇄loader swap runs through
  an `AnimatedContent` so the loader fades in rather than appearing in one frame (D100). The press ("stop
  waiting") and the disc's size are unchanged.
- **PlaybackStatusLine**: waiting/error state under the scrubber; never a bare caption. Its waiting mark is
  an inline **wave**, not a second Material spinner (plan 19 D101), so the player speaks one water language.
- **PaletteTile** (`ui/components/PaletteTile.kt`): the identity tile. Hawraa ships no bundled cover
  imagery and fetches none, so identity is a deterministic aurora gradient from the number, with the
  numeral in the UI face. It is 40 dp on the dock row; the full player names the surah instead of
  enlarging the tile (the 180 dp `heroNumeral` tile was retired with the header rework). It is
  **not** a filled accent disc and **not** set in the mushaf face — three filled accent objects in
  one row, or a calligraphic «۱» at 19 sp, both read as mistakes.
- **FeaturedVerseCard** (`ui/screens/player/PlayerContent.kt`): the verse on an opaque `quran.page`
  inside a glass frame; the translation is separated by the mushaf hairline and carries its layer's
  short name in Estedad beside `translationName`, the drawn book-and-nameplate mark — both in the
  **accent**, because the sounding layer is the current thing and the name used to be set in the same
  ink as the words under it (plan 18 D95). The frame has its own bar: `zen` and `close` bubbles at the
  start edge, the surah's name beside its ayah marker at the other, marker nearest the edge as in the
  reader (D92). The frame animates its own **size** with `animateContentSize` and **crossfades** its text
  with an `AnimatedContent` that carries no competing `SizeTransform` (plan 19 D98, superseding plan 16
  D86) — one height owner, so a verse swap settles instead of glitching — and its bar **crossfades** the
  enter/exit icons rather than cutting them (D104). The verse reads from the **top** in both modes (D103),
  and the card's height is a single **explicit animated value** (D105), not `animateContentSize` — one
  height owner, so a verse swap settles instead of glitching. A juz track has no featured verse, and so
  keeps the chrome header (D97).
- **Zen mode** (plan 16 D87, framed by plan 18 D93/D94, re-timed by plan 19 D102/D103/D104/D105/D106): a state
  of the full player, not a screen. The featured card grows into the space the chrome gives back; header,
  status, origin, transport, sound rows and options fade, slide **and shrink their own height**
  (`shrinkVertically`/`expandVertically`) together on `OceanSwellEasing`, all matched to the **same 420 ms**
  as the grow so the whole thing is one motion (D105/D106). The chrome's height must animate, not just its
  opacity: a fading-but-still-laid-out chrome holds the card's `weight` slot fixed until it is removed, then
  snaps, and the card can only crawl-then-jump behind it. Only the verse, the
  translation currently sounding, the progress bar and a way back remain — and the way back now sits
  **inside the frame**, in the bar the enter mark used to occupy, drawn as the collapse chevron rather than
  a second `close` (a `close` that means two different things is two bugs). The grow is smooth because the
  card is sized by one `animateFloatAsState` height (D105): `weight(1f, fill=true)` only **reserves the
  slot** so the scrubber is pinned and rides the card's bottom (it is no longer pushed off-screen), the
  glass is measured against the animating height, and the verse reads from the **top** (D103) so it never
  snaps to a centred full-screen position mid-grow. A `slotHeightPx > 0f` guard holds the natural height on
  the first zen frame (the `weight`'d box is measured only after the flip) so the card never collapses to
  zero (D106). The verse scrolls under the pinned bar (bounded by the
  content's `weight`, so a scrollable is never measured with infinite height). Every transition is gated by
  `useMotionEnabled()`.
- **LevelSliderRow / GainSliderRow** (`ui/components/player/PlayerParts.kt`): the sound controls.
  Both draw the `WaveSlider` track; the level row is a 0…100 percentage (volume, ambient bed), the
  gain row a signed dB band for the enhancer. Values read out on the header row. A level row whose
  header opens a picker (the ambient bed) makes the whole header the target and ends in a chevron —
  a clickable word alone is a 20 dp strip nobody finds. The wave's gesture is deliberate: a tap
  places the value at the touched point, a horizontal drag tracks the finger (consuming the moves),
  and a vertical swipe is left to the scrolling body; the gesture compares against its own last
  emitted value, so a drag can return to the value it started from even before recomposition lands.
- **AmbientToneSheet** (`ui/screens/player/AmbientToneSheet.kt`): the seven-bed picker, a glass sheet
  whose rows carry a per-tone drawn crest, the tone's own name + hint, and an accent check on the one
  sounding; the level slider and the recording credits share the sheet. The inline player row names
  the *selected* bed, never the category.

### 9.7 States

`EmptyState` / `InlineNotice` / `SkeletonRows` (`ui/components/States.kt`): four distinct states
(empty / loading / failed / offline). The skeleton is static (no shimmer loop); an error is a
danger-tinted notice with retry, never bare text. Never leave a blank list.

### 9.8 Transient notices (`ui/components/NoticeBanner.kt`)

One floating glass card, **at the top of the screen**, gone in `HawraaDuration.NOTICE` (4 s). It
replaces the platform `Toast` outright, and for two reasons that are not cosmetic: a `Toast` is
drawn by the system window, so it cannot be set in **Estedad**, and it always appears at the
**bottom**, over the dock — where the reader is already looking.

```
╭──────────────────────────────────────────╮
│  ◍ ⤓   فایل صوتی ذخیره نشد              │  ← filled accent disc, glyph in `onAccent`
│        پخش ادامه دارد، اما دفعۀ بعد…     │  ← title `titleSmall` / body `bodySmall`, Estedad
│  ▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬                   │  ← drain: `accent` @ 70 % on `track`, 2 dp, inset
╰──────────────────────────────────────────╯
```

- **Two lines, not one.** The halves answer different questions: what happened (title) and what it
  means for the reader (body). A single sentence about a failed download reads like an error; this
  reads like a status.
- **Frosted, not plain glass.** `FrostedSurface(radius.lg, softElevation = Float)` — the same
  surface as the header beside it. It sits above the header *and* the page.
- **A scrim under the text, because the frost samples the page.** `ScreenFrame` keeps the header
  and the overlay outside the body's backdrop source, so a pane there blurs the **page** — cream in
  light mode. Frost alone would put white text on a pale sage field, well under the 4.5:1 §11 asks
  for. `scrim` (black 35 %) goes *under* the content and over the frost: still glass, still
  translucent at the edges, but dark enough to read in four seconds. This is the one place a
  `GlassSurface` would have been wrong: it has no scrim to fall back on.
- **The accent names the subject, it does not mark the current thing.** A 36 dp filled `accent`
  disc with the glyph knocked out in `onAccent` — the dock's selected-disc recipe, reused. Not a
  wash: chrome sits on a dark field in both themes, so `accentTeal` would sink into the card in
  light mode and a white-on-white wash is no disc at all. Not `danger` either — the verse does
  play, it just will not be kept.
- **The drain is a measure, not a progress bar.** `bars.seekerTrack` tall, inset by `spacing.lg`
  and fully rounded, so it runs out inside the card instead of bleeding off a corner. Under reduced
  motion the bar is omitted rather than frozen — a bar that never moves reads as stuck.
- The whole card is the dismiss target (`Role.Button`); no close button competes with the message.
- `AudioNoticeHost` holds one notice at a time, and `key(generation)` restarts the drain when the
  same kind of notice repeats — the reader's gesture was new even if the message was not.

### 9.9 The support ask (`ui/components/SupportToast.kt`)

A **periodic** ask, not a transient notice: it appears **once every three days**, hangs **directly below
the header** so it is visible on every screen, and stays until the reader dismisses it (then returns on
the cadence). It is chrome, so it borrows the header's whole recipe — the way the mini-player hangs off
the dock.

```
╭──────────────────────────────────────────╮  ← square top (tucked under the header), rounded bottom
│  ◍ ♥   برای ادامه دادن به کمک شما…        │  ← filled accent disc (`favorite`), message, ✕ bubble
│        …حمایتمان کنید: http://…          │  ← one localised line, `bodyMedium`, Estedad
╰──────────────────────────────────────────╯  ← slides DOWN out from beneath the header, UP back under it
```

- **Mounted by `ScreenFrame`, not each screen.** The frame already measures the header's real height, so
  the ask lands exactly under it on all nine screens without opting in, and stays outside the body's
  backdrop source so its frost samples the page (the same exclusion §3.3 and §9.8 rely on). The cadence
  itself lives once in `SupportToastStore` (shell-owned, like the player store), so the animation runs
  once per process, not once per navigation.
- **The header is drawn ON TOP of the ask, which tucks beneath it.** In `ScreenFrame` the banner is mounted
  **before** the header, so the capsule paints over it — never the other way round. The reveal line is
  raised by the header's corner radius above the capsule's bottom edge (`headerHeight − header.margin −
  radius.xl`) and clipped there, and the banner's own **top padding is `radius.xl + spacing.md`**: the
  `radius.xl` strip is what hides behind the capsule (so the flat top corners sit behind the header's
  straight sides — no "muffin top"), and the extra `spacing.md` is a little air so the first text line
  breathes just below the header rather than sitting flush on it. **Square top, rounded bottom**
  (`RoundedCornerShape(0, 0, radius.xl, radius.xl)`) reads as the
  header continuing down into the ask.
- **Overlay, never push.** It floats over the top of the body instead of growing the content inset — a
  dismissible, three-day ask must not reflow a list the instant it arrives or leaves.
- **The URL is a distinct, clickable link** (`SupportMessageText`), not plain text. `support_message` is
  the localised sentence alone (fa/en/ar, key-for-key, no baked-in URL); the URL is appended through a
  `LinkAnnotation.Clickable` styled with `TextLinkStyles(SpanStyle(accent, underline, semi-bold))` — the
  universal "this is pressable" cue. The card itself is **not** broadly clickable: the link is the single
  CTA, so a tap is never ambiguous. (Compose 1.12.1: `TextLinkStyles` + `linkInteractionListener`.)
- **A persistent twin lives at the end of Settings.** `SupportCard` reuses this same link and adds a
  filled `PrimaryButton`, so a reader who dismissed or never saw the periodic ask still has a standing
  path to support the app. The ask is transient and time-gated; the card is durable (§10).
- **Every reader in the shell is asked — guests included.** `HawraaShell` evaluates the cadence on the
  shell branch (signed-in *or* guest), not only for a signed-in session, so a guest install sees the ask
  on its first launch and on the same three-day rhythm. The stamp is written when the ask *appears*:
  dismissing hides it for the running process, and the next launch at least three days after that
  appearance shows it again.
- **Motion:** a pure vertical slide (no height-expand) that travels down out from behind the clip line on
  a gentle spring (`dampingRatio 0.82 / stiffness 260`) with a short `QUICK` fade to soften the leading
  edge; the exit springs back up under the header (`dampingRatio 1.0 / stiffness 320`) with an `EXIT`
  fade. Reduced motion takes the final value with an instant fade. A 600 ms beat of air before the
  descent so it reads as an arrival, not a first frame.

---

## 10. Screen specifications

All screens render over the ambient canvas and owe the dock their measured `LocalShellInsets.bottom`.
They mount chrome through `ScreenFrame` + `GlassHeader`. The UI is fa-RTL by default.

### 10.1 Reader — the signature screen

```
┌─────────────────────────────────────────┐  AmbientCanvas (behind the page)
│  ╭───────────────────────────────────╮  │
│  ╭───────────────────────────────────╮  │
│  │ ←   بقره ◆ صفحه ۲·جزء ۱·حزب ۱  ⌕ ⊞ ▦ │  │  floating capsule; search + quick-move + layout (plan 29, D42, D54)
│  ╰───────────────────────────────────╯  │
│ ┌───────────────────────────────────────┐│  opaque page, edge-to-edge (D35)
│ ┆ ─── ◆ ⟨صفحۀ ۱ ← صفحۀ ۲ · جزء ۱⟩ ◆ ─── ┆│  │  boundary rule, drawn arrow (D52)
│ ┆ ╭ سورۀ ۲ ╮──◆──⟨ بقره ⟩──◆──╭ جزء ۱ ╮ ┆│  │  surah heading: tazhib cartouche (D51)
│ ┆   بِسْمِ ٱللَّهِ…            ❉ ▶     ┆│  │  verse frame · text right, number+play LEFT
│ ┆ ╭ ✳ ─── انصاریان ◉ ╮                 ┆│  │  ONE layers frame (D72) · rule+seal inside
│ ┆   به نام خدا…                         ┆│  │  full-width pane, no name column (D49)
│ ┆   ٱلْحَمْدُ لِلَّهِ…              ❉    ┆│  │  sounding seal border = wave + dot (D71)
│ ┆        ⋮  (scrolls under the header)  ┆│
│ └───────────────────────────────────────┘│  ← double jadval frame, fixed (D51)
│         ╭─────────────────────╮         │
│         │ ✕ │ ▶ پیش‌تنظیم ۱  ▶ پیش‌تنظیم ۲ │         │  ← SelectionActionBox (floating)
│         ╰─────────────────────╯         │     close first (RTL start), no download (D123)
│  ╭───────────────────────────────────╮  │  ← AppDock
│  │ ▢ بقره · آیۀ ۳         (▶)  (⏭)  │  │
│  │   ⌂     ▤      ◷      ⚙          │  │
│  ╰───────────────────────────────────╯  │
└─────────────────────────────────────────┘
```

- The reading surface is the **opaque `page` field, full-bleed** (plan 03 D35): it fills the screen
  edge-to-edge and the mushaf scrolls **under** the floating frosted header. Scripture still never
  sits on a translucent surface — the page colour is the most stable field on the screen.
- The scroll is continuous — no pager, no page-turn chrome — but it **is demarcated** (D39): page
  rosettes, hizb/rub' bands and juz start/end markers inline, derived from the asset's per-verse
  columns. `LazyColumn` items: `MarkerItem` / `MushafBanner` / `BasmalaItem` / `VerseItem`; top
  content padding is the measured header inset, bottom is `LocalShellInsets.bottom`.
- The header carries back (push), a **dynamic** page · juz · hizb overline from the first visible
  verse, and **three actions**: the `search` bubble (plan 29, opens the offline search screen —
  §10.14), the `quickMove` bubble (round 5 D54, opens the atlas on its `MAP` tab — §10.9) and the
  `layout` bubble (round 2 D42). The **surah name itself is a tap target**: tapping
  the title opens the same quick-move sheet straight on the `SURAHS` tab, because the name is what
  the reader wants to change. **A page boundary is a tap target too**: tapping the cartouche rule
  that names the page being entered opens quick-move straight on the `PAGES` tab (juz/hizb/rub'
  boundaries stay ornament). Settings live on the dock, downloads on the Downloads screen, and
  the player opens from the dock row — the mushaf header draws none of them. All three actions are
  outline bubbles of equal size; none is filled, because no single action on the reader outranks
  the others.
- **The header names the verse under the reader, not the page's first verse (round 24).** Title,
  juz and hizb come from the first visible `VerseItem` (the overline's page from the first visible
  item). A page can carry the end of one surah and the start of the next — page 551 closes
  al-Mumtahana (60) and opens as-Saff (61) — and deriving the title from `page.verses.first()`
  left the header reading «ممتحنه» while the reader was already in «صف». The title now crosses
  with the banner. Quick-move, resume and history landings scroll with a negative offset of
  `topInset + spacing.sm`, so the surah banner or verse arrives **below** the floating header
  rather than under it; ayah 1 of a surah lands on its banner (`ReaderItems.indexOfLanding`).
- The verse block is always RTL (D34) whatever the app locale, and its identity lives on the
  **left** (round 2 D44): the ayah number inside the shamsa at the end edge, every Persian pane
  flowing right-to-left. Each layer is named on the rule above its own pane — horizontally, at the
  rule's end, aligned with the text (round 4 D49). Chrome — header, dock, action box — follows the
  locale.
- **Every element can be heard on its own** (round 8 D68–D70): a play seal sits under the ayah
  number and at the end of every layer rule, and each seal plays **only** its element — the ayah's
  recitation, or that translation/tafsir (guya audio when verified, TTS otherwise). It never widens
  to the highlighted set or the layout run. The verse seal appears only when a recitation catalogue
  is available; a layer seal always does. This does not replace the selection actions — it removes
  the need to select before listening. Selecting a verse (or one of its layers) is still useful:
  the floating box then offers every saved preset to play *from that verse* (round 8 follow-up).
- **Framing & rhythm** (round 3 D64–D67; regrouped round 8 D72, radius synced by the round-8
  follow-up): the Arabic pane and its marker share one `radius.lg` frame (1 dp `frameEdge`, 8/4
  inner air). **All** translations/commentaries of a verse now share **one** `radius.lg` inset
  (`pageVariant`, 1 dp `frameEdge`, 8/6);
  the layer rules are **dividers inside that frame**, so there are exactly two frames per verse and
  two translations read as one annotated block rather than a stack of cards. A numbered rule is
  22 dp with a 15 dp motif; 4 dp between rule and pane, 8 dp between layers, 12 dp between verse
  units. Nothing in the layer stack is a permanent bar or a capsule.
- The page carries a **double jadval frame** fixed to the viewport (`PageFrame`), and the surah
  heading is a **tazhib cartouche** rather than a tinted band (round 4 D51). Both are ornament: gold
  and hairline only, never the accent.
- The dock is always present; the action box only while something is selected. With a layout preset
  active the primary action reads **"پخش با چیدمان"** and plays the layout's recipe from the tapped
  verse (D41).
- **A seal answers on the frame it is tapped.** Both seals take their element's identity
  synchronously (`showLoading`), so the spinner/wave appears before any disk check, manifest call or
  queue build — a verse and a translation behave identically, and a reader never presses twice. When
  a run turns out to have nothing to play, the claim is withdrawn rather than left spinning. Audio
  that could not be **kept** says so in a transient notice at the top of the screen (§9.8) — the
  verse still plays, so this is a status, not a failure to dismiss.

### 10.2 Home

**Home is a front door, not a dashboard (round 21, D134).** The retired today strip (minutes / goal /
streak) and the single "continue reading" hero are gone: a reader arriving at Home wants the verse
they left, not a report about themselves.

**The header carries the screen's four actions (round 24, superseding D139/D140; search added by
plan 29).** `GlassHeader` — title, overline, and four `BubbleButton`s in reading order: **search**
(`search_action`, opens the offline search screen — §10.14), **quick move** (`reader_move_action`,
opens the atlas sheet — §10.9), **help** (`home_guide`, the Guide), **user** (`home_user`, the user
page — §10.12). Settings lives on the dock tab and is deliberately not
duplicated here. The guide no longer sits on the body's trailing edge (D140 retired): one row of
bubbles is where a reader looks for a page action, and splitting the same kind of control between
header and body made two columns of one. All four are outline bubbles of equal size; none is
filled, because no one of them outranks the others. The mark stays in the body — a header names a
destination, not the logo.

**The mark** is `HomeLogo`, top to bottom:

- `LogoHeadpiece` — the tazhib headpiece, drawn from the page's own vocabulary
  (`ui/quran/Ornament.kt`): an eight-point **khatam** at the centre, a **diamond** knot on each side,
  two rules that **taper outward** (strong at the khatam, faint where the boteh takes over), and a
  **boteh** tip at each end. It is gold (`mark`) and therefore not interactive — a printer's mark
  above a title. Tokens: `home.ornamentWidth / ornamentHeight / ornamentKhatam / ornamentBoteh /
  ornamentKnot / ornamentRuleGap`.
- the wordmark «حوراء» (`home_wordmark`) in **Estedad Bold** at `home.wordmarkSizeSp = 38`, accent
  ink. A single clean face rather than the mushaf face with ink layers: at display size the mushaf
  face read as scripture being quoted, not as a logo. `home.headpieceGap = 10` keeps the wordmark
  off the headpiece. It stays in **Persian script in every locale** — a logo is not a caption, and
  the same mark must read the same on an English phone. Only the tagline under it translates
  (`home_tagline`), separated from the wordmark by `home.taglineGap` so it is not read as a
  descender.
- **Breathing room is part of the component**: `home.logoSpaceAbove` (40 dp) / `logoSpaceBelow`
  (32 dp) are applied by `HomeLogo` itself, so no placement of the mark can crowd it; the
  headpiece is `home.ornamentWidth = 124` × `ornamentHeight = 26`, slightly larger than before so
  the mark section holds its own above the cards.

**The mark's parallax is the sea's, and it is its own (D141).** It reads the same gyroscope the fish
do — same sensor, same ~30 Hz low-pass damping, same `pitchScale` on the vertical axis — and it moves
in the **same direction** they do: near objects travel further than far ones, and the mark is in
front of the water, so it drifts with the fish rather than receding with the plate behind them. The
amplitudes are calibrated against the fish (`FishSpec.parallaxDp` reaches 25.6 dp on the nearest
layer): the headpiece travels `16`, the wordmark `10`, the tagline `5.5`. Three amplitudes are what
make it read as depth rather than as one plate sliding around, and each is applied in a
`graphicsLayer`, so a tilting phone redraws the mark without recomposing it.

What the mark does **not** share with the sea is the switch: turning the live background off removes
a decoration from *behind* the cards and must not also flatten the app's face. `HomeLogo` calls
`rememberTiltParallax` itself, gated only by the accessibility motion preference and the lifecycle —
never by `liveBackgroundEnabled`.

**The presets open on a rule, not on a heading (D142).** `SectionRule` draws **khatam · hairline ·
«ادامه» · boteh** — the reader's layer rule (`VerseDivider`, §10.1) spoken at the page's scale. Above
every layer of the mushaf a rule runs from a khatam at its start to a boteh at its end and carries
that layer's name at the end of the line; the front door's sections get the same treatment, so
«ادامه» (`home_continue`) is the line's own caption rather than a label floating over a divider. The
ornament is gold and the label is `textSecondary` — gold is the printer's hand, never the accent, and
the rule is not interactive. Tokens: `home.ruleHeight / ruleMotif / ruleLabelSp / ruleLabelGap`; the
row follows the layout direction, so it mirrors by itself in an LTR app, and the caption takes
Estedad only when it is RTL text.

**One card per recitation pattern**, newest-used first, each carrying **the one or two verses the
reader last reached with it** (`RECENT_PER_PRESET = 2`). The header row leads with the pattern's
**mode mark** on an `accentSoft` tile (`tiles.sm`, `presetAuto` / `recite`) — "which of these plays
by itself" is the first thing a reader needs and the last thing a name tells them — then the name in
the face it was written in (Estedad when the text is RTL, but **the paragraph direction stays the
row's**: forcing RTL inside an LTR card pushed the name to the far edge and left a hole where the
tile was, and bidi already shapes the script correctly on its own). Each verse is a **quotation**,
not the page: a locator line (surah · ayah · page, in the locale's digits) over an opaque `page`
slip at `home.recentVerseSizeSp = 19` / `recentVerseLines = 2`. The locator line carries
`spacing.sm` on its **logical start** (`padding(start = …)`), so the surah name never kisses the
card's edge — right in the RTL app, left in the LTR one. Tapping a row opens that sitting's
**`HistoryDetailSheet`** — the same record History shows, so the resume lives in exactly one place.
**A fresh install has no history**, so each pattern falls back to the book's **first verse** (1:1)
with key `first-verse:<clientId>` and no row; that fallback is *not* a sitting, so it opens the
reader at the verse **with that pattern** instead of pretending something was recited.

**«آیهٔ روز» (D137)** is one verse for the whole calendar day: `VerseOfDay` picks deterministically
from the eligible set (splitmix64 over the day, `Math.floorMod`), so the card survives recomposition
and rotation, and a **prostration verse is never chosen** — the payload records only the `sajdah`
ordinal, not its kind, so *every* marked verse is excluded rather than guessing which are obligatory.
The card is a `book` tile, the title over a hint, the verse on an opaque slip at
`dailyVerseSizeSp = 23` / `dailyVerseLines = 3`, and a footer of locator plus «باز کردن».
**Round 26:** tapping the card opens the reader at that verse **already selected** (the reader
route carries `select=1` alongside the landing verse), which raises the floating preset box above
it — the daily verse is the one-tap path into reciting, not just into scrolling there.

**The glossary is a row, not a card** (`radius.lg`, `glossary` glyph): it is one destination and says
so by shape. The page behind it does not exist yet and says so — a button that promises content and
then apologises is worse than one that never existed, so it is honest about being a placeholder.

**Every container here is a frosted pane (D136)**, like the header and the dock — which is only
possible because the cards do **not** sample the body they live in. `LiveSeaBackground` is recorded
at `zIndex = 0f` into a **screen-scoped** `rememberBackdrop()`, and that backdrop is re-provided
around the scrolling content via `LocalBackdrop`; a card therefore frosts the **water behind it**
instead of compositing a copy of itself into a halo (§3.3, D53). The sea stays inside the
`ScreenFrame` body, so the shell's header and dock keep frosting the scrolling content as they do
everywhere else. Scripture is never painted on glass: every verse sits on an opaque
`QuranColors.page` slip, exactly as the old continue-reading card did. Cards are `FrostedSurface`,
`radius.card`, padding 16, and enter in reading order through `OceanCascade` / `oceanEntrance`.

### 10.3 History

Top-level peer, **no back bubble**. `GlassHeader` (title + overline, plus the trailing **person**
bubble opening the user page — the same action Home's header carries, §10.2/§10.12 — and an
**insights** bubble that opens the Voyage, §10.3.1). Summary card (time / pages / streak) in
`tnum`, then **the pattern rail** (round 11, D116), then day sections (Today / Yesterday / date)
with one glass row per session. Rows use an inset hairline that starts at the text, not at the
pane edge. The summary card is itself a door to the Voyage: tapping it and tapping the insights
bubble both navigate to `Routes.HISTORY_STATS`.

**The rail is a choice, not a filter** — it is segmented by **recitation pattern**, and it uses
`GlassSegments`' selected treatment (filled accent) rather than a chip's quiet outline. Segments are
**only the patterns that actually have history**, newest-used first, each carrying its mode mark and
its row count; «همه» leads and shows every pattern. A pattern whose preset was deleted keeps its
**snapshot name** in the rail, so history never loses the ability to name what it is showing; a
segment that loses its last row falls back to «همه» instead of showing an empty screen under a filter
that no longer exists. An empty preset is never offered — a filter that answers "nothing" is a dead
end.

**History is patterns only (round 13, D121).** Opening the mushaf and turning pages is *browsing*,
not recitation: it feeds the home card's minutes and "continue reading", and it never appears here.
A row exists only where a pattern was actually used to its end — an automatic recipe that played
through, or a manual session the reader closed with a mark that had at least one full verse behind
it. That is why there is no plain-reading row and no "partial" status left to see.

A **row** leads with the outcome rule (accent when the session reached a declared end), then the mode
mark, the pattern name, the surah and ayah span, the listened time and the status in words. Colour
alone is not a status a reader can quote, so the row says «نشان‌گذاری‌شده» / «کامل».

The **detail sheet** (`GlassSheet`) is a *record*, not a paragraph: icon-labelled `Fact` rows for
the pattern, its mode, **the start page and the end page**, listened time, speed, reciter, ambient
bed, volume, enhancer curve and status, then one accent **resume** action, a delete bubble and a
quiet «از ابتدا» text action. Every value is the **snapshot** the row was heard with (D115) —
renaming a preset or changing the ambient bed never rewrites the past. **Round 26:** the facts
**scroll** between the header and a **fixed action footer** (resume + delete + «از ابتدا»), so on a
small screen the resume action is always on screen instead of sitting at the end of a long scroll.
Resume restores that sound, lands on the **verse** (D117) and **starts the pattern** (D121) —
playing for an automatic one, a session plus its bar for a manual one — as a **new** sitting; the
old row is never mutated, which is the same rule that keeps play/pause from creating rows.

**History and presets sync with the account (round 26).** Every push runs first (presets LWW on
`updatedAtMs`, sittings append-only, coverage high-water, history deletes as tombstones via
`presetSession/delete`), then the device **pulls** the account's presets (`preset/gets`, archived
included, LWW merge) and completed history (`presetSession/getMyPresetHistory`, insert-only, with
the preset relation projected so the resume link survives). Local tombstones hide a deleted row from
every reader-facing query until the server confirms. A sync is requested at launch when signed in,
right after sign-in, and after local mutations; the periodic worker is the safety net.

**History is local-first and says when it is syncing (round 27).** Local rows render immediately;
opening History while signed in requests an immediate sync (pull-then-show, never blanking the
list). While that request is queued or running, a slim glass strip with an animated accent
hairline wave (`SyncWaveIndicator`, `history_syncing`) sits above the summary; an empty history
that is still syncing shows that strip in the empty state instead of «هنوز تاریخچه‌ای ثبت نشده
است». A guest (or signed-out device) has no server copy, so it **never** shows sync UI or enqueues
a sync.

### 10.3.1 The Voyage (سیاحت‌نامه)

A **pushed page** inside History (`Routes.HISTORY_STATS = "history/stats"`), opened from the
header's **insights** bubble or by tapping the summary card. It carries a back bubble and the
title «سیاحت‌نامه» / "The Voyage" / «سجلّ الرحلة». `HistoryStatsViewModel` reads **one** stream —
pattern sittings, the same rows the History list draws — and runs the pure
`domain/activity/ReadingVoyage.kt` (`ReadingVoyageCalculator.of(sittings, today, zone)`) over it,
so the page can never disagree with the list, and "today" comes from the injected `Clock` so the
twelve-week window is reproducible. **Nothing is stored**: the voyage is derived on every
emission. It is computed from **history sittings only** (completed patterns), not the browsing
ledger, and the footnote (`stats_scope_note`) says so.

The page is five hand-drawn instruments, each answering a different question about the same
sittings, plus a hero card and an empty state. Each instrument is one `Canvas` that reads only
theme tokens and `StatsGeometry` (`LocalHawraaGeometry.current.stats`), so it re-themes and
re-localises like every other surface; no chart uses a colour literal or a dp literal.

| Plate | Instrument | Question it answers |
|---|---|---|
| Hero (`stats_hero`) | Total-time numeral + `CoverageRing` + three fact tiles | How much, how many days, what streak, best day |
| «نبض روزها» (`stats_tide`) | `TideChart`: 12-week swell, one crest per day, sqrt-scaled, gold `mark` bead on days with a sealed manual sitting | **When** — and scrub/tap (or drag) selects a day whose readout (`stats_tide_readout`, merged semantics) names the date, time, sessions and seal |
| «حلقهٔ مصحف» (`stats_ring`) | `MushafRing`: 114 surah rays **true-scale by ayah count**, session arcs outside from first to last verse, 30 juz ticks inside, gold dot on surahs with a manual sitting | **Where** in the mushaf — plus surahs/juz/pages covered and the five longest surahs |
| «ساعت تلاوت» (`stats_clock`) | `ClockRose`: 24 hour petals (0 at top, clockwise), glowing peak tip, four hour labels drawn with `TextMeasurer` | **At what hour** — peak range and share, then four day-part bars (night/morning/afternoon/evening) |
| «رشتهٔ نشست‌ها» (`stats_strand`) | `PearlStrand`: one pearl per sitting (newest at the start edge, RTL-mirrored), diameter by sqrt duration, gold for manual, thin ring on the longest | **How long** each sitting was — longest, typical (median), total verses, uninterrupted share |
| «رودها» (`stats_rivers`) | `RiverBands`: stacked streamgraph of the top five patterns + «سایر», wavy boundaries, aurora ramp per pattern key | **With which pattern** — share legend, then favourite reciter, average speed, ambience share |

Rules that keep the charts honest and consistent with the rest of the app:

- **`mark` gold means "the reader put this here"** — sealed manual sittings, manual days on the
  tide, manual surah dots on the ring, manual pearls, manual session arcs. `accent` (white) is
  the reader's time / the selected day / the current focus. Pattern bands use the aurora ramps via
  `paletteIndexFor(key)` for content identity, never for state.
- **Coverage is a union, never a sum** (`mergeIntervals`): re-reading a page does not cover it
  twice. Time per surah is apportioned by verse count across a cross-surah sitting.
- **Touch maths mirrors in RTL**: `tideIndexAt` flips the fraction so the oldest day sits at the
  physical right in Persian/Arabic; `PearlStrand` and `RiverBands` mirror the same way.
- **Every chart has a content description** (`stats_*_a11y`); the tide's readout is the
  accessible copy of the selected day, and the hint says "drag across the chart".
- The **empty state** (`stats_empty`) is a single glass card with the `insights` glyph, title and
  one sentence; the page never shows empty charts.
- Strings live in `res/values*/strings.xml` key-for-key (`history_stats_*`, `stats_*`). Persian
  and Arabic use their own digits and percent sign.
- **Tests:** `ReadingVoyageTest` (12 pure cases: window, streaks, hours, surah split, coverage
  union, patterns, strand cap, durations, sound stats, manual/uninterrupted), `HistoryStatsTest`
  (both doors, empty state, all six plates scroll, tide tap selects a day, `tideIndexAt` LTR/RTL)
  and `HistoryStatsScreenshotTest` (top plate in fa/en/ar light + fa/en dark, each instrument in
  fa light + en dark, and the empty card).

### 10.4 Settings

Push-capable peer (dock tab), so it shows a **back bubble** — and, at the other end of the header,
the trailing **person** bubble that opens the user page (§10.12), the same action Home and History
carry.

**Every section is icon-led.** A `SettingsSection` is a `GlassSurface` card (`radius.card`, inner
padding 16) whose title sits beside an accent-soft tile (`tiles.sm`) holding one glyph from
`ICON_GLYPHS`. The icon is not decoration: it is the thing a reader scans by once they know the
page, because the titles are words and the icons are shapes. A card that leads somewhere uses
`LinkRow` (icon, title, hint, chevron) instead of a bare text link; a card that *does* something
uses `ActionRow` (accent-soft tile, accent label, no chevron), so "go" and "do" never look alike.

The page opens with a full-width **Guide entry** that is now **two rows in one card** (round 23,
**D143**): **App guide** (`help` glyph, strong — the manual of every screen, §10.10) and, beneath
it, the original **Guide** (`book` glyph — what the small marks mean). They share a card because
they answer one question — "how do I use this?" — but they are separate rows because they are
separate documents: the first is a pictured tour of the app, the second a glossary of the mushaf's
symbols. The strong row is the app guide, since a reader who has just installed the app needs the
tour before the diacritics. Tuning ink comes after both. Then, in order:

- **ظاهر و زبان / Appearance & language** (`palette`) — theme mode (light/dark/system) and app
  language (system / فارسی / English / العربية) as two `GlassSegments`. One card, because both are
  "how the app looks and speaks" and neither changes the mushaf.
- **خواندن / Reading** (`textSize`) — font size (22–44 sp, 2 sp steps) as the **only** slider, then
  a live `QuranText` preview on `page`, then the horizontally scrolling **face gallery**: each face
  is its own glass tile with a real mushaf sample drawn in that face, selected by a border and a
  tick. Letter-ink and diacritic-ink `GlassSegments` and the four-ink waqf legend follow. There is
  **no translation switch** (a preset's arrangement decides which layers print) and **no weight
  slider** (the bundled faces are single-weight — §4.4).
- **پیش‌فرض‌ها / Defaults** (`tune`) — **one** card holding what used to be two (round 20, **D133**): the default
  translation chips (with an «خودکار / Automatic» chip) and the default reciter chips. They belong
  together because they answer the same question — "when nothing else says otherwise, which text
  and which voice?" — and merging them removed a card whose only content was a single chip row.
  The card is omitted entirely when neither catalogue has loaded.
- **الگوهای تلاوت / Recitation presets** (`preset`) — the **recent presets container** (round 20, **D131**). Three rows,
  in the shared preset order (owner request, 2026-12-23 — see §10.6): the reader's own presets first,
  then the shipped built-ins (خودکار, دستی), default before newer edit inside each group, capped at
  `RECENT_PRESET_COUNT`, each showing
  the mode mark (`presetAuto` for automatic, `recite` for manual), the name, the default badge and
  the preset's own description — or «بدون توضیح / No description» when it has none, because an
  empty second line reads as a rendering bug. Below the rows: an **add** action that opens the
  editor sheet in place (no navigation), and a **manage all** link to the dedicated page. Settings
  therefore shows the three patterns a reader actually uses and keeps the full list one tap away;
  the fourth and older ones live only on that page.
- **Downloads** — a single `LinkRow` (§10.5). It is one destination, so it gets no section header:
  a header would only repeat the row's own title.

Credits sit as centred `labelSmall` footnotes, not a card. The ayah-marker CC BY attribution and
the audio-CDN credit are asserted by a test, not merely written, because the licence requires them
in the product.

### 10.5 Downloads — the audio asset manager

Push (back bubble). This is not a download form; it is where the reader **sees the voices that
exist, what each costs, what is already on this device, and takes any span of the mushaf offline**
(plans 07–08). Three jobs, three tabs, chosen with `GlassSegments`:

- **کتابخانه** — what is on the device: a storage card, then one card per edition.
- **قاری‌ها** — what exists to fetch: a searchable, region-filtered list of reciters.
- **ترجمه و تفسیر** («Spoken» in English) — **written content packs** (متن‌های نوشتاری) first, then
  verse-by-verse **spoken translation** (ترجمه‌گویا) and **spoken tafsir** (تفسیرگویا), each a card
  under its own section heading (plan 09).

The opening tab follows the state: an empty library opens on the voices (the only useful action),
a populated one opens on the library (the question the reader arrived with). The choice is theirs
after the first tap.

**Media is its own tab, not a reciter** (plan 08 AD17, superseding plan 07 AD17). A spoken
translation is not a tilāwa voice; the reader who wants Ansarian should not scroll 31 reciters to
find it. No verified verse-by-verse tafsir exists yet, so its section states the honest "not yet"
rather than hiding (AD37). A media batch's rows carry `reciterKey = media.key`, so the library
resolves its title through `mediaEditions` instead of printing the raw key. Guya stays wired for
preset playback through its own repository.

**The tab carries written text as well as voice** (plan 09 AD43). The **written texts** section sits
above the spoken ones and is one row per catalogue pack (Fooladvand, Khorramshahi, Muyassar): a kind
tile (translate / book), the layer's name, `kind · size · verse count`, the licence verbatim, and a
single stateful action — **نصب / Install**, **در حال نصب… / Installing…**, or **حذف / Remove** once
installed. A written pack is *not* a reciter and *not* an audio edition: it is one whole-Quran file
the reader installs, and removing it simply drops its panes from the reader on the next open (a
preset that names it degrades like any missing layer). Only `ERROR_CODE`-free, sha256-verified bytes
are installed; a truncated or tampered pack is refused and never reaches the scripture.

**A style is chosen, not an edition row** (AD19). Three reciters publish one style from two
archives; the reader cannot arbitrate that, and the fallback chain already does. The sheet shows
`مرتل / مجوّد / ترتیل / تحقیق / تحذیر / آموزشی` — the reader's own names, never `labelFa`, which
renders both `murattal` and `tartil` as «ترتیل» (AD26). The resolved archive is the sub-line.

**Every download is verse by verse** (AD20). The unit is only how the span is *described*: `کل قرآن
· سوره · جزء · حزب · صفحه`. A page span resolves against the 604-page mushaf index before anything
is sent — the wire has no page scope. **Hizb is present** (plan 08, superseding AD21): the 60 hizb
starts come from the Tanzil-derived `mushaf-index.json`, never an approximation; because the wire has
no hizb scope either, `RangeUnit.HIZB` resolves to a verse range on the client (AD36).

- **The span is a numbered grid, not two sliders** (AD22). First tap sets, second tap extends;
  dragging two thumbs over 1…114 produced a control whose span nobody could read. Each cell carries
  its coverage, so a surah already on disk is visible before it is asked for again (AD23).
- **The grid is the only scrolling part of the sheet, and it is capped** (`spanAreaMax`). The
  estimate and the one action must never leave the screen while a span is being picked. Its bottom
  edge fades (`DstOut`) rather than slicing a row in half, which reads as a bug rather than as
  "more below".
- **The estimate is on the button**, and the already-held verse count sits above it — a large
  download started by accident, or re-downloading al-Baqarah, is a bad afternoon. When the whole
  span is already done the button says so («دریافت شد · نیازی به دانلود دوباره نیست» / en
  "Downloaded · no need to download again") and is disabled, so a finished pick is never offered
  again (plan 08 follow-up).
- **The technical line is prose, not a token.** It is `۱۲۸ کیلوبیت · آیه‌به‌آیه` in Persian and
  `128 kbps · Verse by verse` in English, so it follows the locale; forcing LTR was wrong for the
  Persian half.
- **A sheet is still in the app's language and direction.** `ModalBottomSheet` opens its own window,
  which does not inherit the tree's locale, so `GlassSheet` re-provides the caller's
  context/configuration/layout direction. A Persian UI on an English device must show Persian inside
  the sheet, not English.
- **The storage card answers a disk decision** (AD24): bytes on disk, `File.getUsableSpace()` free
  space, and one queue line. **No bar there** — a bar under "Storage used" reads as "storage is
  90% full", and the only number available for it is library completeness, which the edition cards
  already draw.
- **Progress bars fill from the layout's start edge** (`CoverageBar`). `LinearProgressIndicator`
  fills from the left in every direction, so on a Persian screen a 5%-held voice drew its fill at
  the *end* of the track — a divider with a stray tick.
- **A reciter's tile numeral is its place in the whole catalogue**, not its row in the filtered
  result: a number that changes under a search is a lie about identity.
- **A filter row always carries "همه"**, selected by default; a row of three country chips with no
  active state and no way back is a dead end.
- **The empty library is not a blank screen**: it says what to do and offers it as a filled action.
  A chip is a filter (`§10.3`), never the primary way out of a screen.
- **Feedback is in place, not a snackbar**, and it sits directly under the storage card — below a
  thirty-voice list it is hundreds of points under the fold, which is the same as not showing it.
  The sheet repeats the line where the action was taken.
- Holdings are grouped **per edition**, not per batch: the header says how much of this voice is
  held, the bar says whether it is finished, the rows say which spans. Delete is offered per span
  (surgical) and per edition (free this space); retry appears only where something failed.


### 10.6 Presets — the layout editor

Managed from a **dedicated page** (`PresetsScreen`, route `presets`) — round 20, **D131** — reached from the presets
container in Settings (§10.4), with the **editor as a `GlassSheet`** (`PresetEditorSheet`) that the
page and Settings both open. Two things, two surfaces: the page owns the *list* — every preset,
coverage, set-default, delete, "new preset" — while the sheet owns *one* preset at a time and
dismisses back to wherever it was opened. Settings therefore hosts the editor without also hosting
the list, and the sheet no longer has to morph between two very different bodies.

A preset is a recitation **and** a page layout (plan 03 D36): the reader picks the active one from a
glass sheet on the header's `layout` bubble, and its ordered steps arrange the verse block. The
recipe is a line with arrows (`آیه ← ترجمه ← تفسیر`); order is the feature.

**Every preset list shows the reader's own presets first, then the shipped built-ins (owner request,
2026-12-23).** The rule lives once in `PresetOrder.userFirst` and is applied at `PresetRepository`
(over `observePresets()` / `presets()`), so the presets page, Home's pattern cards, Settings' recent
rows and every picker met while reading — the selection action box, the layout sheet, the player's
preset chips and the dock's chooser — share one order and cannot drift apart. User-created presets
come first; the built-ins (`خودکار`, `دستی`) follow. Inside each group the default preset leads,
then the most recently updated; a built-in edited most recently still sorts after every user preset.
Coverage lives here, not in History: percentage, bar, and the runs (at most four, then an
ellipsis). No coverage is a sentence, not a zero. The editor is a name plus an ordered list of
steps; each step row carries its explicit choices (D37):

- **ayah step** — repeat stepper and its own per-ayah reciter chip row (round 27: the list lives
  inside the step, never at preset level — see below),
- **translation/tafsir step** — layer chips from the bundled registry + a pinned-audio chip row
  when the server has verified guya for that text,
- **silence step** — a duration stepper and the **"مکث به اندازهٔ تلاوت آیه"** chip (pause ≈ the
  verse's own tartil, measured at play time).

**Round 26 — the editor explains itself, pins Save, and drops the reciter picker.**
- Two collapsible **`NoteDisclosure`** boxes frame the form: an **about** note above the fields
  (`editor_about`, what a preset decides) and a **history** note at the bottom
  (`editor_history_note`) whose text follows the selected mode — an automatic run files a row when
  one full cycle of steps finishes on a verse, a manual session files one when sealed with «تا اینجا
  خواندم». Both are collapsed by default and animate open only when motion is enabled.
- The **preset-level reciter section is removed** — no voice row sits above the steps, and a new
  preset pins no voice (`reciterKey = null`); an older preset's stored `reciterKey` is round-tripped
  untouched. An ayah step still chooses its own reciter inside its row (round 27 below).
- **Save is pinned** as a footer below the scrolling fields (`PresetEditorSheetBody`), with
  `imePadding` on the sheet container so the keyboard lifts the footer above itself and the focused
  field scrolls into the remaining space. The pushed page (`PresetEditorContent`) keeps Save at the
  end of its own scroll.
- The same sheet is the reader selection box's `+` modal, so the new preset can be created without
  leaving the verse.

**Round 27 — the reciter list lives in the verse step.** The preset-level voice row stays gone
(round 26), but tapping **«افزودن آیه» / "Add verse"** adds a verse step whose row lists the
per-ayah reciters as `GlassChip`s (`editor_reciter_<key>`) — the same pattern as a translation
step's translation chips — under the small «قاری این گام» / "Reciter for this step" label. A step
left unpinned follows the reader's current reciter; picking one sets that step's
`PresetStep.reciterKey`, and the player resolves the cue through `voiceResolver` (`resolvePinnedVoice`)
so the recipe sounds in the chosen reciter for that step. Only reciters that serve per-ayah
playback are offered.

**Round 7 — create a new layout from the Quran page.** The reader's layout sheet (header `layout`
bubble) lists the saved presets that arrange the page (no bare "Default layout" row since round 27)
and adds a **"create new layout"** row; it opens a `GlassSheet` hosting the **same editor body**
(`PresetEditorBody`, extracted from `PresetEditorScreen`, backed by `PresetEditorViewModel`) —
**every** configuration option the preset manager offers (name, ordered add/remove steps, repeat,
per-step reciter, translation/tafsir key + inline pack download, pinned audio, silence +
pause-from-verse, save). On save it **activates** the new preset as the layout (`createdClientId` →
`onSetLayout`). Nothing in the manager is hidden here.

**Round 11 — a preset has a mode (D111).** The editor opens with a `GlassSegments` choice between
**خودکار** and **دستی** (automatic / manual), above everything else, because it changes what the rest
of the form *is*. **Automatic** is the recipe editor described above. **Manual** replaces the step
list with a hint: the reader names the pattern, writes a **description** (≤ 200 chars), and recites
at their own pace — the pattern contributes a name, a description and a place in history, not an
order of operations. Switching modes **keeps** the stored steps (nothing is destroyed by exploring),
but save is enabled for a manual pattern on the **name alone** and for an automatic one only when a
step is playable. A manual card in the list shows its description in place of the recipe line and
**no coverage block**: coverage measures a run that a manual pattern never performs.

**Round 15 — the two modes share the fields above the list, and differ below it (D124).** A **voice**
row (one-of-N `GlassChip`s, led by «صدای فعلی من» / "My current voice") sat under the mode choice in
**both** modes (round 26 removed it — see the round-26 note above). Below the voice row the form
splits:

- **automatic** — the recipe list (repeat steppers, per-step reciter and audio, silence, add-ayah),
- **manual** — an **arrangement** list: one row per **pane** (translation/tafsir), each with its
  order arrows (↑ / ↓, text glyphs — the icon set has no plain up/down arrow) and a `Remove`, then
  the layer chips for *which* translation, plus «افزودن ترجمه» / «افزودن تفسیر». There is **no**
  repeat, gap, silence or ayah control: nothing plays in this mode, so timing controls would describe
  nothing, and a verse step would say nothing the page does not already show. An arrangement with no
  row is legal and reads «هنوز ترجمه یا تفسیری اضافه نشده؛ صفحه فقط آیه را نشان میدهد».

Both modes therefore open with the same four fields and end with the same save action; the reader
can tell where the shared part ends only by what the controls are. A pattern switched from automatic
keeps its recipe steps (D111) — the manual editor leaves them anchored in the list and reorders only
the panes around them, so switching back loses nothing.

**Round 15 — a manual pattern arranges the page.** Since its arrangement is real, the layout sheet
(§9.5) now lists manual patterns **that arrange something** — choosing one there sets the page
without opening a session — while a manual pattern with no panes stays out of it, exactly as before:
choosing it would blank the translations. Opening a manual session also applies its arrangement and
its pinned voice, so the page and the sound agree from the first tap.

**Round 11 — the layout sheet offered automatic patterns only.** That rule was the consequence of a
manual pattern having no layers; D124 removed the cause, so the filter is now "arranges something"
rather than "is not manual". A manual pattern is still offered where it belongs first: the selection
box (§9.5) — and, since round 12, the dock's pattern chips, which open the same session at the page
on screen.

**Round 12 — a manual pattern is a sitting, not a run (D120).** Selecting one opens a session that
owns **no audio**: it starts nothing, pauses nothing, and stays open while the reader plays a verse,
a translation or nothing at all. Its only chrome is the reader's ruler (§9.5); the dock keeps naming
the voice that is actually sounding, because a manual pattern has none of its own. A row's duration
is the **span the reader spent** between opening the session and marking the point — nothing plays,
so a playback-seconds counter would file every manual row as zero.

### 10.6.1 The presets' statistics page

A **pushed page** (`PresetStatsScreen`, route `Routes.PRESET_STATS = "presets/stats"`), opened from
the presets page by a labelled **«آمار تلاوت» / "Statistics"** pill (`presets_stats_open`) that sits
beside the primary «الگوی تازه» pill in the list's first row. It is a labelled soft-accent pill
(`ui/components/StatsPill.kt`, shared with the History record's entry below), not a header glyph
(History's Voyage entry is a header bubble): the page is a destination a reader looks for, and an
unlabelled icon would only be a signpost for people who already know it. The page carries a back
bubble, the title «آمار تلاوت» / "Recitation statistics" / «إحصاءات التلاوة» and the overline
«قرآن در آینهٔ الگوها» / "The Quran through your presets".

**Two scopes, one page.** The same route also serves the **single-preset** page opened from a
History record (and from a Home preset's record, which shares `HistoryDetailSheet`):
`Routes.presetStats(clientId)` = `"presets/stats?preset=<id>"` (`Routes.PRESET_STATS_SCOPED`, the
optional `preset` nav argument is read by `PresetStatsViewModel` from `SavedStateHandle`; absent or
blank means every preset). `HistoryDetailSheet` carries a full-width `StatsPill`
(`history_detail_stats`, label «آمار این الگو» / "Preset statistics") above its resume row on
**every** record — automatic, manual, and a record whose preset was deleted while the session was
open (a null `presetClientId`, which asks for the all-presets page: `Routes.presetStats(null)` =
`presets/stats`). Tapping it dismisses the record and navigates. A manual record is never a dead
end: manual presets write no coverage ledger (nothing plays, so no cue ever finishes), so a scoped
preset with **no ledger rows** is folded from its completed sittings instead —
`PresetStatisticsCalculator.fromSittings(preset, sittings, id)` merges each finished sitting's
contiguous `from…to` range into the ledger's own shape (one row per ayah, `plays` = how many
sittings covered it, the sitting's `activeSec` spread evenly over the range with the remainder to
the first verses, `firstAt`/`lastAt` from the sitting's stamps), and that shape goes through the
same `of` fold. Abandoned or backwards sittings are ignored; when the preset is gone from the
table the newest sitting's snapshot names the row (and the row reads as archived).

Scoped, the ViewModel folds with `PresetStatisticsCalculator.forPreset(presets, entries, id)` when
the ledger has rows for that preset, or `fromSittings` when it does not, so every chart is that
one preset's own numbers and never another preset's coverage: the header overline becomes «آمار
این الگو» / "Preset statistics", the hero adds the preset's name (and its archived badge) and its
journey span from the stamps (`preset_stats_journey`, `yyyy/MM/dd` in the reader's digits), the
presets' share plate is dropped, and two personal instruments take its place — the most returned
verses and the surah skyline. The footnote names the source: `preset_stats_scope_note` (the
ledger) or `preset_stats_manual_note` when the figures come from sittings, and a scoped manual
preset with no sittings yet gets `preset_stats_empty_manual_body` instead of the automatic
preset's empty copy.

`PresetStatsViewModel` combines **three** streams — every preset including archived ones
(`PresetRepository.observeAllPresets`, so old coverage keeps its name), the whole per-ayah coverage
ledger (`PresetProgressRepository.observeLedger`, a new `observeAll` on `preset_ayah_progress`), and
the bundled Quran content for surah names — and runs the pure
`domain/preset/PresetStatistics.kt` (`PresetStatisticsCalculator.of(presets, entries)`) on every
emission. **Nothing is stored**: the statistics are derived from the same ledger the presets page's
coverage bars read, so the two pages can never disagree. The footnote (`preset_stats_scope_note`)
says the figures come from the automatic presets' ledger and that manual sessions are not recorded
there.

The page is five glass plates (one `LazyColumn`, `preset_stats_screen`), every measurement from
`LocalHawraaGeometry.current.presetStats` (`PresetStatsGeometry`) and every colour from the theme
tokens, so it re-themes and re-localises like the Voyage:

| Plate | Instrument | Question it answers |
|---|---|---|
| Hero (`preset_stats_hero`) | Covered-verses numeral + `PresetCoverageRing` (share of the Quran) + three fact tiles (completed surahs / juz, recitation time) | **How much** of the Quran, and how much of it is finished |
| «حلقهٔ تلاوت» (`preset_stats_ring`) | `RecitationRing`: **6,236 radial ticks**, one per ayah, starting at 12 o'clock and running clockwise — the order of the mushaf. A tick's height and brightness are its repeat tier: untouched = a faint stub on the base circle, once / twice / 3× / 4×+ = 12 / 24 / 36 / 48 dp rays at alpha 0.38 / 0.58 / 0.78 / 1.0. Thirty juz ticks sit inside the baseline, a ceiling guide marks the tallest tier, and the centre names the coverage share. Below: the five-tier legend (untouched is a **hollow** ring — the 6,236 overlapping stubs read as one solid base ring, so a faint filled dot would misdescribe them), covered / repeated / most-repeated facts, and the five most-recited surahs | **Where** in the Quran the recitation landed, and **how often** each part was returned to |
| «بازگشت‌ها» (`preset_stats_echo`) | `BucketRow` × 4: one bar per repeat tier (once, twice, 3×, 4×+), scaled to the fullest tier, filled at the ring's own tier alpha — plus extra passes (`totalPlays − coveredAyahs`) and complete khatms | **How the returns distribute** — most verses read once, a few read many times |
| «سی جزء» (`preset_stats_juz`) | A 5-column grid of 30 tiles (`preset_stats_juz_1…30`): fill = coverage fraction, accent border = completed juz, accent dot = the juz holds repeated verses | **Which juz** are finished, and which hold returns |
| «الگوها» (`preset_stats_presets`, all-presets scope only) | One `PresetShareRow` per preset with coverage (fullest first): name, archived badge, a bar of its share of the whole Quran, and `percent · verses` | **Which preset** carried the reader furthest |
| «پرتکرارترین آیه‌ها» (`preset_stats_echoes`, single-preset scope) | `RepeatedVerseRow` × up to 8 (`PresetStatistics.topRepeated`): surah name + ayah, a row of **beads** — one per recitation, capped at `echoMaxBeads = 8` with a `+n` tail — at the tier's brightness, and the count in accent; empty state `preset_stats_echoes_empty` | **Which verses** the reader keeps returning to |
| «خط آسمان سوره‌ها» (`preset_stats_surahs`, single-preset scope) | `SurahConstellation`: 114 bars in mushaf order, height = that surah's coverage, brightness = its highest repeat tier, untouched surahs a faint stub on a baseline hairline; in RTL the skyline mirrors so surah 1 sits at the right edge. Below: the completed-surah count or `preset_stats_surahs_none` | **How far through the book** the preset got, surah by surah, and where its returns are |

Rules the fold and the charts keep:

- **Coverage is a union, passes are a sum.** The hero, the ring and the juz tiles count distinct
  global ayahs; `playsByAyah[i]` sums `plays` across presets, so an ayah completed under two
  presets is two passes — exactly the "recited multiple times" question the ring answers. The
  per-preset bars are each preset's own union, so their sum may exceed the hero's total; the
  fixture `statsFixturePresetStatistics` pins this (186 covered, 279 passes, 42 repeated).
- **Tiers are capped at 4+** (`RepeatTier`): a verse repeated twenty times does not stretch the
  scale for a verse repeated twice. `khatms` is the minimum pass count over all 6,236 ayahs when
  the whole Quran is covered, else 0. `extraPlays = totalPlays − coveredAyahs`.
- A legacy ledger row with `plays = 0` still means "heard once" (matching the presets page's
  coverage); rows outside 1…6,236 are ignored rather than crashing the page. A row whose preset
  no longer exists keeps its coverage with an empty name («الگوی بی‌نام» / "Untitled preset").
- **One emphasis colour, no gold.** The page uses only `accent` and its brightness ladder: height
  and alpha mean "how many times", never "selected". Gold `mark` is absent because nothing on this
  page was placed by the reader by hand.
- **The ring is not mirrored in RTL**: it is drawn in screen coordinates in every locale, 1:1 at 12
  o'clock with the book running clockwise. The bars, the juz grid and the preset rows follow the
  layout direction (they fill from the start edge; the grid reads right-to-left in Persian/Arabic),
  and the surah skyline is mirrored so surah 1 is the rightmost bar in Persian/Arabic.
- **Most returned verses** (`topRepeated`) are the ayahs with two or more passes, ranked by passes
  descending then mushaf order, capped at `PresetStatistics.TOP_REPEATED = 8`, each carrying its
  `(globalAyah, surah, ayah, plays)` so the row can name the verse without a second lookup.
- **Manual presets fold from sittings, never from the ledger.** One completed sitting is one pass
  over its declared range, so reading the same range in three sessions is three passes (the
  `topRepeated` list and the repeat tiers follow); a sitting's recitation time is its own
  `activeSec`, apportioned over the verses it covers so the surah and juz slices add up to it
  exactly. The two sources never mix for one page: ledger rows win whenever the preset has any.
- **Every chart has a content description** (`preset_stats_ring_a11y`, `preset_stats_echo_a11y`,
  `preset_stats_juz_a11y`, `preset_stats_presets_a11y`, `preset_stats_echoes_a11y`,
  `preset_stats_surahs_a11y`) and every juz tile names itself
  (`preset_stats_juz_tile`: juz, covered verses, total verses).
- **The empty state** (`preset_stats_empty`) is the Voyage's card: `insights` glyph, title «هنوز
  آماری نیست» / "No statistics yet" and one sentence; the page never shows empty charts. Loading
  renders nothing.
- Strings live in `res/values*/strings.xml` key-for-key (`presets_stats_open`, `preset_stats_*`).
  Persian uses Persian digits and `٪` / `٫`; percentages take one decimal below 1 % and whole
  numbers above, like the presets page's coverage line.
- **Tests:** `PresetStatisticsTest` (22 pure cases: empty shape, passes across presets, tiers,
  legacy zero, surah/juz slices, khatm, out-of-range rows, preset order/archived/unknown, stamps,
  shares, `topRepeated` ranking/cap/coordinates and its empty case, `forPreset` isolation and the
  fixture's per-preset folds; `fromSittings` range/time/cross-surah/khatm/invalid/deleted-preset
  cases and the manual fixture), `PresetStatsTest` (the Statistics action opens, all five
  all-presets plates scroll, ring and juz grid compose, empty/loading states, back, English copy;
  the scoped page's plates, its echoes rows and skyline, its empty-echoes copy; the manual scoped
  page's figures, echoes, skyline and manual footnote, its manual empty copy; and the History
  record's pill on automatic, manual and preset-less records), `PresetStatsScreenshotTest`
  (all-presets top in fa/en/ar light + fa/en dark, each plate in fa light + en dark, the juz plate
  in ar light, the empty card; the scoped page's top in fa light / en dark / ar light and its
  echoes and surah-skyline plates in fa light + en dark; the manual page's top in fa light + en
  dark and its echoes plate) and `HistoryScreenshotTest` (the record in fa/en/ar light, plus an
  automatic record in fa/en light, all showing the statistics pill). `PresetManagerScreenshotTest`
  asserts the Statistics pill on the presets page.

### 10.7 Now Playing — the morph

Owned by the shell (`ui/HawraaShell.kt` → `ui/screens/player/NowPlayingSheet.kt`): it is mounted
**above** the blurred shell box (a sibling of the wrapper that holds the nav host, dock and wave
sweep) and reads `NowPlayingStore`. The player is the dock's mini half **unfolding**, not a second
surface appearing over it.

- **No header band on a verse run** (plan 18 D91): the verse frame is the top of the player and carries
  its own bar — actions at the start edge, the surah's name beside its ayah marker at the other. A juz
  track has no verse to feature and therefore keeps the header: close bubble (start) and one name
  centred, «جزء N». There is no hero tile, numeral or playing equaliser either way: the reciter, preset
  and audio origin already appear where they act, so repeating them only pushed the name off-centre.
- **Body:** the featured verse card (opaque page inside glass, the translation under the mushaf hairline
  with its layer's name and drawn mark in the accent), the wave scrubber with its clocks, status line,
  transport, then the sound controls: the volume `WaveSlider` and an ambient-bed row that names the
  sounding bed and opens the seven-tone picker. The action chips are speed alone, then enhancer +
  download; presets and "پخش تا" follow. There is **no reciter list and no repeat-verse chip** here —
  those controls were meaningless in the player (plan 15 D80). "پخش تا" is absent on a juz track,
  which has no verse to stop at; on a verse run its chips mark the active division (`playUntilScope`),
  as does the dock's chooser. The enhancer chip probes the device (`probeEnhancer`) before its sheet
  opens so availability is a fact, not a guess. The `zen` mark in the frame's bar opens zen mode, which leaves only
   that frame, the progress bar and the collapse chevron in the same bar that returns here
   (plan 16 D87, plan 18 D93).
- **One contextual note lives in the frame:** when the sounding verse is the last one its page carries,
  a quiet line under the translation says «پایان صفحۀ ۲۵» (D96). Nothing else about the verse's place in
  the mushaf is repeated here — the page, juz and hizb are the header's and the atlas' job, and a frame
  annotated on every verse is a form, not a page.
- **The card follows the voice.** The featured translation is the layer currently sounding
  (`activeTextKey`), defaulting to Ansarian; text and audio never disagree.
- **Audio enhancement** is cross-cutting (`data/audio/AudioEffectsController`, the `PlaybackEffects`
  the engine binds to). Volume rides the player's own session; the enhancer is a native
  `Equalizer` + `LoudnessEnhancer` (a device that refuses it still plays, and the sheet says so);
  the ambient bed is a second looping player that keeps a Bluetooth route awake and follows the
  **recitation run**: it runs through loading, verse changes and spoken translations (a short grace
  covers the gap between cues) but stops when the run is paused or ends (plan 16 D85). The
  `AudioEnhancerSheet` edits loudness boost, bass and treble in dB. A signed gain label is
  LTR-isolated so `+4.0 dB` never renders as `dB 4.0+` in a Persian row, and the speed pill's
  number+`×` is LTR-isolated for the same reason (`PlaybackSpeed.label`).
- **Morph channels:** bounds interpolate from `NowPlayingStore.miniPlayerRect` to the viewport; the
  corner releases as `mini × (1 − t^1.6)`; the dock row fades over `t 0.12 → 0.52` while
  `PlayerContent` fades in over `0.34 → 0.90` (scale 0.84 → 1); glass fades through to the opaque
  reading canvas. Pull to dismiss normalises over `pullFloor` and settles by distance/velocity.
- **Ownership:** the shell owns the store and the sheet; the **reader keeps the engine and session
  tracking** (`ui/screens/reader/ReaderViewModel.kt`), while the foreground `RecitationPlaybackService`
  (`ui/recitation/`) owns the media notification and the lock-screen/headset session around that same
  player. Only a sustained pause ends a sitting — a brief focus duck does not (plan 22). The store
  publishes a `PlayerUi` snapshot,
  binds transport commands, and collects position through a leaf `positionProvider` so a 1 Hz tick
  never recomposes the sheet or dock. `PlayerUi` is null when nothing is queued; a juz track sets
  `juzNumber` and the row says `جزء N` instead of a verse.

### 10.8 The account gate

The one screen with no dock, no back and no content: it is the condition for the rest of the app to
exist. Three bands — a drawn eight-point medallion with a radial accent glow, the wordmark, and one
centred `GlassSurface(strong, Panel)` card at `radius.card`.

The first-launch tour (§10.13) runs **before** this screen: a fresh install meets the tutorial, and
the gate is what the shell shows once the tour is finished or skipped (a returning reader lands here
directly).

- One screen, two verbs (sign in / register) switched by `GlassSegments`; switching clears the error.
- Fields are hand-built with labels above the box; the hairline border is the only focus affordance.
  Email and passwords are LTR even inside a Persian sentence.
- Two password fields, each with its own `PasswordReveal` (drawn eye, 40 dp target,
  `rememberSaveable`).
- The primary action has three states: filled `accent` when pressable, `accentSoft` + spinner while
  working, flat `glassFill` + `textTertiary` when not. The shadow is only under the live button.
- The error is a tinted `danger` strip, not bare red text. The footnote says why the gate exists.
- No language switcher here.
- **Signing out is a decision made on the user page (§10.12), never here.** The gate is what the
  shell falls back to when the session ends (`AuthRepository.signOut()` clears the stored token and
  cached account and publishes `SignedOut`); it is not a settings menu.
- **«ورود بدون حساب» (round 27):** a full-width glass pill (`auth-guest`) sits under the primary
  action in both modes. Tapping it sets the persisted `guest_mode` flag and opens the app without a
  session; the reader can read and build presets/history locally, and those rows upload to the
  account on the first successful sign-in or registration (which clears the flag). Sync is
  suppressed while guest — neither the scheduler nor the worker pushes rows, and History shows no
  sync strip.
- A server refusal of a stored session while restoring (`LesanException`) and an explicit sign-out
  both clear the previous account's local presets, sitting history and coverage
  (`AccountLocalData`); the reading ledger (`reading_sessions`) is not account-scoped and stays. A
  launch without a session or a network failure keeps local data intact.

### 10.9 Quick move — the atlas (`ui/screens/reader/QuickMoveSheet.kt`)

The reader's answer to "take me to al-Kahf 10" without a menu of four dropdowns (rounds 5–6,
D54/D55; round 24 added `SURAHS` and brought the sheet to Home's header). A `GlassSheet` in the
shell palette. A `GlassSegments` **tab** splits three modes — **`MAP`** (the atlas: **a command
line over a map of the book**, below), **`SURAHS`** (`SurahJumpPanel`, a focused **surah
navigator**), and **`PAGES`** (`PageJumpPanel`, a dedicated, focused **page navigator**). Round 8
replaced the pages panel's one-page stepper with what a reader holding a number actually wants: a
numeric field on top and, beneath it, **every page as its own button** in a capped, scrolling grid
that opens on the page in front of the reader (the current page filled with the accent). Tapping a
page jumps straight to its first verse via `MushafAtlas.indexOfPage` (the same index the map uses;
can't disagree). `SURAHS` is its peer: the same capped grid, one button per surah (number + name,
`AtlasGeometry.surahCellMin = 132`), opened at the surah the reader is already in, the current one
filled with the accent. Tapping a surah jumps to its **opening** — `ReaderItems.indexOfLanding`
puts ayah 1 on the surah's banner, not on a verse buried behind it. Both grids are shortcuts for a
reader who already knows the name or number; the map remains the way to *find* an unknown place.
The Home header opens the same sheet (with Home's current verse as its starting position), so
there is one atlas in the app, not a second picker. The sheet opens on `MAP` from the quick-move
bubble (reader and Home); tapping the surah name in the reader header passes `initialTab = SURAHS`
so the surah navigator is already in front of the reader.

```
┌───────────────────────────────────────────┐
│  ⊞  رفتن به                            ×  │  title only — the field says the rest
│  ╭─────────────────────────────────────╮  │
│  │ ⌕  مثلاً ۱۱۵ یا نجم ۱۲              │  │  the command line (D55)
│  ╰─────────────────────────────────────╯  │
│  هر چه می‌دانی بنویس: شمارۀ صفحه، نام      │  the note: the rule, stated live (D55)
│  سوره با شمارۀ آیه، یا شمارۀ جزء و حزب.    │
│  [۱۱۵] [نجم ۱۲] [جزء ۵]                   │  …and three examples that fill the field
│                                           │
│  ╭───────── سورهها ─────────────╮        │  114 spans at true scale
│  │▏  ▏   ▏ ▏▏  ▏ ▌▏  ▏  ▏      │        │  taps/drag scrub the page
│  ├───────── جزءها ──────────────┤        │  30 spans
│  ├───────── حزبها ──────────────┤        │  60 spans
│  ├─╂──┼──┼────┼──┼─────┼──┼─╂──┤        │  page ruler, needle ◆ at page
│                                           │
│  آیۀ ۱۰ از ۱۱۰                            │  ayah caption, then the scoped ribbon
│  │ ۱ ·· ۵ ▮ ۱۰ ·· ۱۱۰│                    │
│                                           │
│  صفحۀ ۲۹۳   حزب ۳۰   جزء ۱۵   کهف        │  four live coordinates (surah · juz · hizb · page)
│  ╭─────────────────────────────────────╮  │
│  │          رفتن به صفحۀ ۲۹۳           │  │  names the destination, not the verb
│  ╰─────────────────────────────────────╯  │
└───────────────────────────────────────────┘
```

and for a bare number that could mean several things:

```
│  ╭─────────────────────────────────────╮  │
│  │ ⌕  ۵                            ×  │  │  a number the book uses four times
│  ╰─────────────────────────────────────╯  │
│  ۵ را چه بخوانم؟                          │  the question, in the reader's own digits
│  ( صفحۀ ۵ ) ( جزء ۵ ) ( حزب ۵ ) ( سورۀ مائده )   the readings, previewed one at a time
```

- **Why an atlas and not a picker.** Every other way to move through a 604-page book makes the
  reader name their destination before they can see it: a wheel of 114 names, a grid of 30 juz, four
  dropdowns that each hide the other three. The atlas inverts that — the *whole book* is one
   picture, always the same picture, and the reader points at where they want to be. It needs no
   legend because it has no controls to learn: bands, a needle, a button. The round-8 `PAGES` grid
   does not reopen that question: it is the reader who already knows the number, given the one
   honest shortcut, while the map remains the way to *find* an unknown place.
- **The bands are true-scale, not even.** Surah band widths come from each `SurahSpan`'s real page
  extent, juz and hizb from `MushafAtlas.juzBoundaries()` / `hizbBoundaries()`. Even divisions would
  be a bar chart of nothing: al-Baqarah is 48 pages and al-Kawthar is a third of one, and that
  asymmetry *is* the map — a reader can find the long surahs by their width the way they find a
  country by its shape.
- **One needle, one gesture.** Dragging anywhere on a band (or the ruler) moves the needle to that
  fraction of the book; a tap is a drag of zero length. `Modifier.scrub()` uses a single
  `awaitEachGesture`/`awaitFirstDown` detector and mirrors the fraction for RTL, so the right edge is
  page 1 in Persian and page 604 in English. The needle is a hairline with a **diamond pin** at each
  end and a `halo` ring at the current page — the same khatam vocabulary as the page furniture, at
  the one place in the app where the accent is allowed to draw it.
- **The command line** (round 6, D55). One field accepts what a reader already knows: `115` (page),
  «نجم ۱۲» / `najm 12` / `An-Najm 12` / `53:12` / `53 12` (verse), «کهف» (surah), «صفحه ۴۰» ·
  «جزء ۵» · «حزب ۳۰» · «آیه ۵» (the last one inside the surah under the needle). Names match in
  either language, with or without the article, the hyphen, the ZWNJ, Persian or Arabic-Indic
  digits, and with one typo: the parser folds the text first (`MoveQuery.fold`) and then scores
  exact, prefix, containment and edit distance, ties going to the earlier surah so the same query
  always lands in the same place.
- **A bare number is a page, and the sheet says so out loud.** Page is what the mushaf prints and
  what the header shows, so it is the reading that costs least when the reader is wrong — and when
  they are wrong the sheet does not argue: it **asks**, in one line, and offers the other readings
  as pills («صفحۀ ۵» · «جزء ۵» · «حزب ۵» · «سورۀ مائده»), only those actually in range, with the
  previewed one marked in the accent. The surah reading shows a **name** rather than a number,
  because that is what tells the reader it is a different kind of answer. Nothing here is a mode
  switch: the reader never has to declare "I am typing a page now".
- **One position, two hands.** Typing moves the needle and the ayah ribbon on every keystroke;
  dragging the map **clears the text**, because a query that no longer describes the needle would be
  a lie. Both directions meet in `QuickMoveState`, which holds the query, the page and the verse and
  derives everything else, so the map, the ribbon and the four coordinates cannot disagree for a
  frame. A query that cannot be read leaves the needle where it was and dims the action instead of
  moving somewhere plausible.
- **The note is the manual.** Under the field, one line that never lies: the rule plus three
  tappable examples when the field is empty («۱۱۵» · «نجم ۱۲» · «جزء ۵» — tapping one fills the
  field, which is documentation that *demonstrates* instead of describing), what it read and where
  that lands when it understood («کهف ۱۲ · صفحۀ ۲۹۳»), the question when it is ambiguous, and the
  reason when it is impossible («کهف فقط ۱۱۰ آیه دارد»). There is no help screen because there is
  nothing left for one to say.
- **Coordinates, not a preview.** Four readouts — surah · juz · hizb · page, in that order — update
  under the thumb in tabular figures, so the reader confirms the landing *before* committing; the
  ayah is stated once, in the ribbon's own caption («آیۀ ۱۰ از ۱۱۰»), because it is the only
  coordinate that means nothing without its surah. The button repeats the destination page in its
  own label — «رفتن به صفحۀ ۲۹۳» — so the last thing read is the thing that happens. There is no
  "OK", no "Cancel" in the button row: dismiss is the scrim, the back gesture, or the sheet's own
  close. Nothing sits under the button: the map and the note are the explanation.
- **The ayah ribbon is scoped.** It appears only for the surah the needle is over, because 6 236
  ayah ticks across 604 pages is a smear, not a control. It is a second, finer scrub inside the
  first: move the needle to a surah, then to an ayah.
- **Geometry is a contract** (`AtlasGeometry`): `height` 62, `surahBand` 18, `juzBand` 13,
  `hizbBand` 10, `bandGap` 4, `ruler` 7, `needle` 2, `knot` 9, `halo` 14, `ayahHeight` 26,
  `ayahTick` 5 / `ayahTickActive` 14, `readoutGap` 18, `goHeight` 50, `searchHeight` 46,
  `optionHeight` 32, `pagesGridMax` 300, `pageCellMin` 52, `surahCellMin` 132. The bands are sized
  so a thumb can hit any of them and so a 10 dp hizb band still reads as a band and not a hairline.
  Both grids cap their own scroll (`pagesGridMax`) so the field above never leaves the sheet, and
  both open on the reader's current position rather than at the first entry.
- **The landing sits below the header.** Committing a jump scrolls the reader's `LazyColumn` to
  `ReaderItems.indexOfLanding(surah, ayah)` with a negative offset of `topInset + spacing.sm`
  (the floating header's measured inset plus one step of air). `scrollToItem` alone places the
  target at the viewport's top edge — under the header — which is why a surah name or page opening
  used to arrive hidden behind it. The same offset is applied by the reader's own restore effect
  (`state.focusVerse` / `startPageIndex`), so a jump and a resume land the same way.

### 10.10 Guide — the app manual and the symbols reference

A pushed page from the first card on Settings (§10.4), with a back bubble. It has **two documents**
behind one destination, chosen by `?topic=` (round 23, **D143**):

- `GuideTopic.APP` — the **app guide**, a pictured manual of every screen, and **the first row of
  the topic list** (it is `GuideTopic.entries.first()`, which is also what makes its row the strong
  pane). Settings' own "App guide" row opens this topic directly.
- every other topic — the original **symbols reference** and its Coming Soon siblings.

The order is deliberate: the manual answers "what is this app?" for a reader on day one; the
symbols reference answers "what is that mark?" for a reader on day thirty. The topic list is
therefore not alphabetical and not historical — it is the order of the questions.

**The guide speaks the app's language — it has no switcher of its own** (round 20, **D130**). It used to carry a local
Arabic / English / Persian segmented control, which meant two language controls could disagree and
a reader could be looking at an Arabic guide inside an English app. `GuideLanguage.fromLocale()`
now maps the resolved app locale (`Configuration.appLocale()`) onto the guide copy, so the whole
surface moves together; `values-ar` makes Arabic a real locale rather than a Persian fallback, and
`LocalizedApp` supplies the matching `LayoutDirection`. The copy itself is still kept as
`LocalizedText(ar, en, fa)` triples next to the mark they describe, because a symbol's Arabic name,
English explanation and Persian explanation belong on one card — that is what makes translation
review possible without losing the sign being discussed.

#### The app guide (`ui/screens/guide/GuideAppContent.kt`, `AppGuidePage.kt`)

**It is a manual in seven chapters, and the chapters are the app's own surfaces** — not a feature
list. Each chapter is a `GuideAppCategory(key, icon, title, intro, items)`; each item is a
`GuideAppItem(title, body, bullets, shot)`. The order is the order a reader meets the app:

| # | key | title (en) | icon | what it explains |
|---|-----|-----------|------|------------------|
| 1 | `start` | Getting started | `home` | the four dock destinations, Home's header → help → wordmark → «Continue» rhythm |
| 2 | `page` | The Quran page | `book` | the mushaf page **in full** — §10.1's layers, rules, ornaments, header |
| 3 | `presets` | Recitation presets | `presetAuto` | what a preset is, its two modes, its editor, the recent list |
| 4 | `move` | Moving through the book | `quickMove` | the atlas, its command line, the page ruler |
| 5 | `history` | History | `history` | what is recorded, the detail sheet, resuming |
| 6 | `audio` | Audio and downloads | `volume` | the player, the three download tabs, offline spans |
| 7 | `settings` | Settings | `settings` | every section, what is tunable and what is not |

The two chapters the owner asked to be described **in depth** are 2 and 3, and the content test
enforces it (`the_page_and_the_presets_are_described_in_depth`): the page chapter must carry at
least six items that between them name the page, the surah, the layer, the boundary, the ayah, the
ornament, the header and the face; the presets chapter at least four naming preset, mode, field,
recent and reader. Depth is a **tested property**, not an aspiration — a future edit that trims the
manual back to one-liners fails the build.

**Every chapter is introduced by an index, not by a table of contents.** `ChapterIndex` is a
`FlowRow` of pills (`guide-chapter-<key>`) reading "۱ شروع", "۲ صفحهٔ قرآن", … — numbered with the
locale's own digits — and each pill scrolls its chapter into view through a `BringIntoViewRequester`.
A reader who came for one thing is one tap from it; a reader who came to browse reads down. Chapter
headers carry the glyph on an accent-soft tile, the "n / N" position and the chapter's intro line,
so the page always says where it is.

**Each item is a `GuideItemCard`: title, body, optional bullets, optional screenshot plate.** Bullets
are marked with a small accent dot, not a bullet glyph — the same "this is the current thing" accent
as the rest of the app. The card is `GlassSurface`: prose is chrome, and only scripture earns the
opaque `quran.page` token. Nothing in the manual ever draws Quran text on glass — the screenshots
themselves are plates of the real page, which is opaque in its own right (§3.2).

**Screenshots are assets, generated from the test suite, and gated by a test.** `ShotPlate` renders
`guide-shot-<key>` at `GuideGeometry.shotAspect` (0.72) on the `quran.page` token, cropped from the
top centre, with the caption *below* the plate rather than over it — a caption over a screenshot
hides the thing being described. The bytes come from `assets/guide/<lang>/<key>.webp`, loaded with
`rememberGuideShot` on `Dispatchers.IO` and `runCatching` → `null`, so a missing plate degrades to
an empty frame instead of crashing a page a reader is only browsing.

Because the plate crops to its **top**, a plate shows the top of whatever the capture handed it —
so the capture is responsible for *being* the subject. A screen whose interesting part sits below
the fold (a sheet's recipe steps, a record's actions) is cropped **in the test**, to the bounds the
subject was measured at, never re-laid-out in the guide: the plate keeps its one geometry and the
screenshot is framed to fit it. Where the subject is still taller than a plate, the **tail** is
kept, because the actions a card draws last are exactly what its caption promises. Two consequences
worth knowing before adding a plate:

- **A sheet is a window of its own.** `GlassSheet` is a `ModalBottomSheet`, so a root capture
  photographs the scrim and the screen behind it and the sheet is simply absent. Sheet plates
  capture `isDialog()` and trim to the sheet's measured rect — the `glass_sheet` tag — and a sheet
  taller than a plate is trimmed to its body, not its header, whose title the first fact repeats.
- **Names are user data and are never translated.** A preset or reciter name printed on a plate is
  the name a reader *in that language* would have stored, so the tests build it per language
  (`Reciter.displayName(persian)`: Persian gets `nameFa`, English *and* Arabic get `nameEn`). One
  fixed Arabic string would put a Persian name on the English plate — a state the app cannot be in.

The pipeline is one command and is deliberately not hand-maintained:

1. `:app:testDebugUnitTest` writes PNGs to `app/build/screenshots` — the same Robolectric captures
   that gate every screen, now including Arabic stages (§11).
2. `tools/guide_assets.py` maps eighteen keys (`home`, `reader`, `reader_selection`,
   `reader_manual_bar`, `presets`, `preset_editor`, `preset_steps`, `quickmove`, `quickmove_pages`,
   `history`, `history_detail`, `player`, `player_zen`, `player_ambient`, `player_enhancer`,
   `downloads`, `downloads_media`, `settings`) × three languages to those PNGs, resizes to 800 px
   wide and writes WebP (`quality=80, method=6`) into `app/src/main/assets/`. It **fails loudly**
   listing missing sources rather than shipping a guide with a hole in it.
3. `GuideAppContentTest` fails if any shot referenced by the copy has no file for any language, if
   a plate is under 4 000 bytes, or if it does not start with `RIFF`.

That three-way link is the point: the copy cannot reference a picture that does not exist, and the
picture cannot be stale-by-omission because the test names every file. Current output: **54 plates,
1.84 MB**.

**Copy rules.** No blank string in any language; at most two Arabic strings may be byte-identical to
their Persian counterparts (the languages are close enough that identical copy usually means an
untranslated line); terminology must match the UI it describes — «الگوهای تلاوت» not "patterns",
«راهنمای برنامه» for the guide, `Settings → Recitation presets` as the path — because a manual that
renames its own subject teaches the reader the wrong words.

#### The symbols reference

The first topic, **Quranic symbols**, is a complete reference rather than a stub. It covers the
eight waqf marks (صلى, قلى, م, لا, ج, ∴, س and the legacy ط), mixed signs and the rule that the
stricter meaning wins, all vowel/shadda/tanwin forms including the open tanwin codepoints, madd,
dagger alef, hamza, small high yeh and the juz marker. Every card carries the sign's name, its
meaning, a prose explanation, its Unicode code point, a **real glyph preview drawn through the
same split font layers the reader uses** (neutral carrier `ا` for zero-advance marks), and a
mushaf example with its surah:ayah. A colour key explains stop/continue/open/prohibited ink and a
three-step practice row tells the reader what to look for on the page.

Each vowel card answers two different questions: the **meaning** line says what the mark is called,
the **detail** line says what it does ("the mouth opens on a short a; it stays short unless an alif
or a hamza follows"). They were once the same string, which made every card say its own name twice.

The remaining topics — recitation, memorisation, tajweed and daily plan — are tappable rows that
open an honest **Coming Soon** page in the same guide language; they are never dead buttons and
never claim content that does not exist. Each topic carries a distinct glyph (`book`, `mic`,
`favorite`, `tune`, `schedule`); `recite` is deliberately **not** used here, because it is the
manual-preset "marked point" check and would read as "done", not "recitation".

---

### 10.11 Glossary — «واژه‌نامه»

A pushed page from Home's last row, with a back bubble, in the reader's language.

**It is honestly empty (D138).** The glossary of Quranic terms does not exist yet, so the page says
so: one centred `GlassSurface` card carrying «به‌زودی» (`glossary_coming_soon`) over a line that
names what will live there (`glossary_coming_soon_hint`), `testTag("glossary-coming-soon")`. It is
the same promise the Guide's unfinished topics make (§10.10) — never a dead button, never invented
content — but it is its own destination with its own copy, because a glossary is a *place in the
app*, not a topic inside the guide. When the content lands, the card is replaced; the route, the
row and the glyph do not move.

**It is `GlassSurface`, not `FrostedSurface`, and that is not a downgrade.** Frost is for chrome and
for Home's cards, whose backdrop holds **only** the sea; a pushed page's body *is* a backdrop source
(`ScreenFrame` records it at `zIndex = 1f`), so a frosted pane in here would sample the very layer
it is being recorded into — the D53 cycle, which on API 31+ is a native stack overflow, not a bad
look. Body cards use the shell's ordinary glass, exactly like History and Settings.

### 10.12 User page — the account (`ui/screens/user/`)

A pushed page from the **person bubble in the Home, History and Settings headers** (§10.2/§10.3/§10.4), with a back bubble and an
ordinary `GlassHeader` (`user_title` / `user_overline`). It is the one place that answers "who is
signed in, and what does this device know about me", and the one place a session can end.

- **It follows the auth state, not a screen state (round 27).** `AuthState.Restoring` shows a quiet
  line (`user_restoring`); `SignedOut` shows the **shared auth form** (`AuthFormPane`: the same
  mode toggle and fields as the gate, without the guest action) so a reader without a session lands
  on a real sign-in/register form on this page too — the page never renders a profile it does not
  have; a successful sign-in or registration flips the page to the profile in place. `SignedIn`
  shows the account cards below. The state comes from the same `AuthRepository` the gate and the
  shell read, so the page cannot disagree with the app.
- **Profile** (`user_profile`): avatar tile (`person` on `accentSoft`), greeting name
  (`Account.greetingName`, Estedad) over the email (LTR), then labelled rows for display name
  (`user_no_name` when absent), email and user id — the latter two forced `TextDirection.Ltr` so a
  Persian locale cannot reverse them.
- **Reading numbers** (`user_stats`): four `StatTile`s in a 2×2 grid — sessions, time
  (`durationLabel`, the same formatting History uses), pages touched and streak days. The numbers
  come from finished pattern sittings and the preset list (`UserViewModel`), so they are the
  History numbers, not a second accounting. Values are in the locale's digits, `tnum`, accent ink.
- **Library** (`user_library`): the preset count, on the same `playlist` tile vocabulary.
- **Session** (`user_sign_out`): a full-width row with a `danger` `logout` tile, the sign-out label
  and a hint; tapping it clears `guest_mode`, calls `AuthRepository.signOut()` and shows a spinner
  in the tile while it runs (the page is not re-tappable). Sign-out drops the account's local
  presets, history and coverage (§10.8) while leaving the reading ledger untouched. Because signing
  out publishes `SignedOut`, the shell itself returns to the gate — no confirmation dialog, no
  manual navigation.
- **Cards are `GlassSurface`**, for the same backdrop reason as the glossary above; they enter
  through `OceanCascade` in reading order. No language switcher: the page reads the app locale.

### 10.13 First-launch tour — the tutorial (`ui/screens/onboarding/`)

A one-time, seven-page introduction shown **once per install, before the gate**: `HawraaShell` reads
`SettingsRepository.onboardingSeen` (a tri-state flow: `null` = DataStore has not answered yet →
canvas only, `false` → the tour, `true` → the ordinary app), and both **Skip** and the last page's
primary button write the flag through `ShellViewModel.completeOnboarding()`. There is no dock and no
`GlassHeader`: the tour sits directly on the ambient canvas.

**It must reappear after a remove & reinstall.** `android:allowBackup` restores `hawraa_settings`
(theme, language, layout — deliberately) and with it `onboarding_seen = true`, so a restored flag
would hide the tour from a freshly installed app. `SettingsRepository.applyOnboardingInstallReset`
runs before `onboardingSeen` emits its first value: an install marker in `noBackupFilesDir` (never
backed up, wiped on uninstall) is absent on a new installation, and the package timestamps separate
a reinstall (`firstInstallTime == lastUpdateTime` → clear the flag) from a plain update
(`lastUpdateTime > firstInstallTime` → keep the reader's dismissal). The marker then records the
install stamp so later launches only read one file.

**The seven pages**, in order, each a `OnboardingPage` (`key`, `title`, `body`, a short list of
`bullets`, a `plate`, and an optional closing `dedication`) in `OnboardingPages.all`:

1. **`script`** — six edited Uthmani faces with a live preview; separate, adjustable colours for
   letters, diacritics and waqf states; rendered properly in light and dark.
2. **`presets`** — several translations and tafsirs at once on one page, a separate play button for
   every verse and translation, and automatic/manual playback patterns built on a clever mechanism
   (the Shakernejad → Maleki → Ansarian → Minshawi example).
3. **`page`** — the layout follows the chosen pattern; modern design for the surah heading and
   hizb/juz/page boundaries; a clean separate frame for the verse and its translations with handy
   buttons; one continuous Quran with complete information and signs.
4. **`move`** — searching across pages and verses: one unified atlas plus a smart advanced search
   (`53:12`, `Juz 5`, `Najm 14`), the **Go** modal for juz/hizb/surah/page/ayah, and the advanced
   Search page with its many features and in-page guide.
5. **`history`** — a record is created on every full automatic cycle or manual reading; khatms
   tracked with user-defined presets; comprehensive details kept on each start and stop; creative
   charts of the reading journey; server sync for sittings and presets when signed in.
6. **`player`** — the mini-player at the foot of the page and the full-screen player it opens
   into: ambient sound, professional sound enhancement, synced verse and translation, zen mode,
   and more.
7. **`settings`** — appearance/language/live background, font customisation (type, size, letter
   and diacritic colours), recitations, presets, downloads and account; the closing dedication.

**Anatomy of a page** (inside a `HorizontalPager`, one page per viewport, keyed by `key` so a
language switch never re-identifies a page):

- `OnboardingPlateView(plate, index)` — a `GlassSurface(strong)` card, `radius.card`, at least
  `OnboardingGeometry.plateMinHeight` (232 dp), `testTag("onboarding-plate-<index>")`.
- Title (`headlineSmall`, Estedad Bold, `text`), body (`bodyMedium`, `textSecondary`), then its
  bullets with a `DiamondBullet` in `accent` and `bodySmall` copy. The closing page may end with a
  centred `dedication` beneath the bullets, in `textTertiary` `bodySmall`. Each page scrolls
  vertically on short screens.
- **Plates are drawn in Compose**, never shipped as bitmaps — the same rule as the auth medallion
  and the guide's drawn parts. They reuse the real components (`QuranText`, `AyahOrnament`,
  `MushafBanner`, `BoundarySeparator`, `PageFrame`, `ChevronIcon`) and tokens, so a plate cannot
  depict a screen the app no longer has, re-themes with the app, and stays sharp at any density:
  - `ScriptPlate`: two `MiniMushafPage`s side by side — one forced `ThemeMode.LIGHT`, one `DARK` —
    each rendering Ar-Ra\'d 13:28 (a short, hopeful verse on remembrance and the Quran, carrying a
    waqf mark so the waqf ink shows) through `QuranText` with its `AyahOrnament`, above an `InkLegend`
    strip on `pageVariant` naming the five inks (letters, diacritics, waqf stop / continue / open)
    in the colours they actually print in. The legend strip is always light parchment because that
    is the surface the inks were chosen for.
  - `PresetsPlate`: the pattern header (mode tile, name, filled play seal) over three numbered
    `PresetStep` rows — verse, translation · layer 1, translation · layer 2 — each on a parchment
    slip with its own play seal, closed by a caption row with the `queue` glyph.
  - `ReaderPagePlate`: a miniature mushaf page inside `LocalQuranColors.page` with `PageFrame`, a
    `MushafBanner` (surah division), a `BoundarySeparator` carrying the juz/hizb context, one verse
    frame (QuranText + `AyahOrnament` + play seal), a `LayerRule` and a `pageVariant` translation
    pane with its own play seal.
  - `MovePlate`: the quick-move sheet in miniature — header, the command line holding a typed,
    understood query (`onboarding_plate_move_query`, accent border, clear bubble), the live resolved
    line under it (`onboarding_plate_move_resolved`), a `MoveExamples` flow of four outlined query
    pills (`۵۳:۱۲`, `جزء ۵`, `حزب ۳۰`, `صفحه ۱۱۵`), three tabs, a canvas `AtlasMock`
    (surah/juz/hizb bands, page ruler, khatam-topped needle, mirrored in RTL), four coordinates
    (surah · juz · hizb · page) and the accent go pill naming its destination.
  - `HistoryPlate`: the Voyage in miniature — the `insights` tile over the page title and overline,
    the hero row (time numeral + the real `CoverageRing` with the coverage percent), three
    `HistoryFact` tiles (active days · streak · best day), a `HistoryTide` canvas swell (the
    twelve-week tide with a gold bead on the sealed day) and Today's automatic sitting row
    (`presetAuto` tile, chip `onboarding_plate_history_chip_auto`).
  - `PlayerPlate`: three stacked pieces on the plate's glass —
    - `PlayerShot`: the full player in miniature over `GlassColors.canvas` (the real player's
      background), with the featured verse card on `LocalQuranColors.page` (zen and close bubbles,
      surah name, `AyahOrnament`, `QuranText` verse, hairline, translation), then the real
      `WavyProgress` scrubber, transport bubbles, the ambient bed's name and level, and an equal
      three-chip row (playback speed via `PlaybackSpeed.label`, Enhance, Download) so no label can
      squeeze its neighbour;
    - `PlayerFeatureStrip`: three icon-labelled names — `player_zen_enter`, `player_tone_title`,
      `player_enhancer_title` — so Zen mode, ambient sound and sound enhancement are spelled out;
    - `MiniPlayerCapsule`: the dock's mini-player row (`PaletteTile`, surah and `Ayah n · reciter`,
      filled pause bubble and the play-until / preset / close bubbles) with the caption
      `onboarding_plate_player_mini`.
    The plate re-themes (light canvas / dark canvas / dark page) and mirrors in RTL.
  - `SettingsPlate`: four real `SettingRow`-style rows (appearance/language with its value, live
    background, manage presets, app guide) with RTL-aware `ChevronIcon`s.

**Top bar and language pills.** The top row holds a `GlassSurface` capsule of three pills —
**العربية · فارسی · English**, in their own scripts, so they never translate — and **Skip**
(`onboarding-skip`). Picking a pill sets the tour's own language through a **nested
`LocalizedApp`** (every string, including the reused `reader_move_*`/`settings_*`/`user_stat_*`
keys, resolves in that locale, and RTL follows), and reports the pick through `onLanguage`, which
`HawraaShell` forwards to `SettingsRepository.setAppLanguage` — the app the reader lands in speaks
the language they chose. The tour's initial language follows the app's current UI locale, falling
back to Persian. The selected pill is filled `accent`; the others are flat on the capsule
(`selected` semantics, `Role.Tab`, `testTag("onboarding-lang-<fa|ar|en>")`).

**Foot.** Dots (`dot` / `dotActiveWidth`, animated, `onboarding-dots`) and the step counter
(`onboarding_step`, locale digits, `tnum`, `onboarding-step`); below, a `SecondaryPill` **Back**
(`onboarding-back`, only when page > 0; the system back gesture walks the tour the same way) and a
`PrimaryButton` **Next** (`onboarding-next`), which becomes **Get started** (`onboarding_start`)
on the last page and calls `onDone`. Skipping calls `onDone` from any page.

Copy lives in `strings.xml` in all three locales (`values/`, `values-en/`, `values-ar/`,
key-for-key identical, prefixed `onboarding_`); geometry lives in `OnboardingGeometry` (Tokens.kt) —
no literal sizes or colours in the tour's composables.

### 10.14 Search — the offline concordance (`ui/screens/search/`, plan 29)

**Search is a pushed screen (`Routes.SEARCH`) with a back bubble, reached from the search bubble in
the Home header and in the reader header (§10.1, §10.2).** It is a research surface over the
bundled mushaf and any installed content packs, not a decorated text box: the reader arrives from
the mushaf, finds a verse, and returns to it in the reader at the right ayah. It uses the same
`ScreenFrame` + `GlassHeader` shell as every other pushed screen, the same `GlassSurface` field and
chips, and the same opaque `quran.page` surface for scripture.

```
┌─────────────────────────────────────────┐
│  ⌕  جست‌وجو در قرآن        ⟲  ♡  ?     │  GlassHeader: title, overline, back, save (query non-blank), help
│  ╭─────────────────────────────────╮    │
│  │ ⌕  …الرحيم                ✕  ▶  │    │  SearchQueryField (GlassSurface pill, fieldHeight)
│  ╰─────────────────────────────────╯    │
│  [ ساده | عبارت | پیشرفته | الگو ]      │  GlassSegments — one mode per screen, hint below
│  ( تنظیم‌ها ) ( دامنۀ جست‌وجو ) ( … )   │  SearchOptionChips — profile · scope · sort · fuzzy · builder
│  ╭─────────────────────────────────╮    │
│  │ ۴۵ آیه · ۱۷ سوره · ۹۱ بار …      │    │  SearchSummaryCard + SurahDistribution (114 true-scale bars)
│  │ ▁▂▁▁▃▁▁▁▁▂▁▁…                   │    │
│  ╰─────────────────────────────────╯    │
│  ╭─────────────────────────────────╮    │
│  │ بقره · آیۀ ۱۷ · صفحه ۳   ۳ بار  │    │  SearchResultCard: identity row + MatchKindBadge
│  │ ─────── ﴿ …﴾ ───────           │    │  QuranText(highlights = …) on quran.page (opaque)
│  │   متن ترجمه با هایلایت          │    │  TranslationMatchBlock (only when translation scope)
│  │                     رفتن به آیه ›│    │
│  ╰─────────────────────────────────╯    │
└─────────────────────────────────────────┘
```

- **One accent means "the current thing".** The selected mode segment, the active chips and the
  submit bubble are the accent; gold `mark` is never interactive and never used here. A match is a
  **wash painted behind the ink** (`quran.accentSoft`, `search.highlightAlpha`), never a changed
  glyph: `QuranText(highlights = List<CharSpan>)` draws one rounded wash per line segment from the
  original-offset spans the engine returns, so scripture is highlighted without being re-shaped or
  re-ordered. Translation matches use `AnnotatedString` `SpanStyle(background = accentSoft)` in
  `HighlightedText`. A `MatchKindBadge` (`badgeRadius`, `badgeAlpha`) names the kind of match
  (exact phrase, exact word, prefix, fuzzy, regex, reference …); the badge is a caption, not a
  verdict.
- **Four modes, one field.** `GlassSegments` switches `SIMPLE / PHRASE / ADVANCED / REGEX`; the hint
  under the segments says what the mode expects. The option chips open the **options sheet**
  (`SearchOptionsSheet`): normalization profile (Strict / Diacritic-insensitive / Orthographic /
  Extended) with a one-line explanation, scope (Quran text, surah names, installed translation
  layers — a scope may never be emptied), result ordering (relevance, Quran order, frequency) and
  fuzzy matching with its distance hint. In `ADVANCED` a builder chip opens the **query builder**
  (`QueryBuilderSheet`): clauses with connector chips (AND / OR / NOT), a value field and optional
  field filters (`surah:`, `juz:`, `page:`, `hizb:`), plus a live LTR preview of the generated
  query. The save bubble opens `SaveSearchSheet` to name the current query; recent and saved
  queries appear on the initial state (`SearchInitialContent`) with per-row remove and a clear-all
  action.
- **Every state is a designed state.** `IDLE` shows the intro card ("دنبال چی میگردید؟" — a
  question, then one line on what can be searched offline), two example groups (six everyday
  queries, then six **advanced** ones: proximity, field, range, `AND NOT`, grouped `OR`, named
  surah + ayah), recent and saved queries; `SEARCHING` shows a status row and `SkeletonRows` (never
  a blank flash); `RESULTS` shows the summary card (totals, occurrences, elapsed ms, surah
  distribution) and the hit cards; an empty result shows `EmptyState` with suggestion chips; a
  typed engine error shows `SearchErrorNotice` with the localized message and the offending
  position; a cancelled search shows an `InlineNotice`. Debounce is the ViewModel's, never the
  field's. An example chip is a query-language expression: applying one while the screen is in
  `PHRASE` or `REGEX` mode switches to `ADVANCED` so the example parses as written; `SIMPLE` and
  `ADVANCED` share the parser and stay as they are.
- **A hit opens the reader at its verse.** Tapping a card records the query in recent history and
  navigates to `Routes.reader(pageIndex, surah, ayah)`; the reader scrolls to the ayah and the
  reader's own back stack returns to the search results. Search never modifies the mushaf, never
  paginates, and never runs on the main thread.
- **The manual is one tap away.** The header's **help** bubble (`help` glyph, always present,
  after the contextual save bubble) opens `SearchHelpSheet` — a `GlassSheet` (`search_help_sheet`)
  that explains the whole surface: the four modes, the query-language reference (operators,
  phrases, wildcards, fuzzy, `NEAR/N`, regex, fields, verse addresses), the normalization profiles
  with their hints, scope, ordering and fuzzy matching, the match-kind badges, how to read the
  summary and the distribution strip, the visual builder, the engine's limits, and finally the
  tappable examples (every chip example plus a `juz:` one; tapping runs the query in a
  parser-safe mode and closes the sheet). Names in the guide are read from the same enums and
  label composables the controls use (`SearchMode`, `ArabicNormalizationProfile`, `MatchKind`,
  `modeLabel`, `profileLabel`, `matchKindLabel`), so it cannot drift from the screen. Its copy
  lives under `search_help_*` in all three locales.
- **Tokens:** `HawraaGeometry.search` (`SearchGeometry`) owns every size on this screen —
  `fieldHeight`, `verseSizeSp`, `verseMaxLines`, `translationSizeSp`, `distributionHeight`,
  `resultGap`, `badgeRadius`, `highlightAlpha`, `builderFieldHeight`, `maxSuggestions`. Copy lives
  in `strings.xml` (`search_*`) in all three locales, key-for-key; digits follow the UI locale.

---

## 11. Accessibility & the contrast contract

Glassmorphism's failure mode is invisible hierarchy. The contract:

- `text` on any pane ≥ **4.5:1**; `textSecondary` ≥ **3:1**; `textSecondary` vs `textTertiary`
  ≥ **1.25:1**.
- **Quranic text ≥ 7:1** against `page` — stricter than body copy, because diacritics are small
  strokes and the reader may be reading for a long time.
- Filled-bubble glyph (`onAccent` on `accent`) ≥ 4.5:1.
- Every interactive target ≥ **44 dp**, even when the visible glyph is smaller.
- Every icon-only button carries a `contentDescription`; the dock reports `Role.Tab` + `selected`.
- Focus order follows reading order. Persian is RTL: never hard-code `left`/`right`, always
  `start`/`end`.
- Reduced motion substitutes final values; content is never withheld to make an animation work.
- **A palette edit that breaks a threshold fails review. Never weaken a threshold to make it pass.**

Contrast is computed against the **worst-case** backdrop (the brightest bloom under the thinnest
pane), not a fixed flat colour; the mid-tone light canvas (§3.1) is what lets white text pass.
The shipped gate is the screenshot suite plus review; a dedicated contrast test is still planned.

---

## 12. Light & dark themes

Both are first-class, switched by `themeMode` (`System` / `Light` / `Dark`, resolved in
`ui/theme/Theme.kt`). **A fresh install opens on `Dark`** (`ThemeMode.DEFAULT`); `System` remains
selectable but is not the initial value. The difference is **canvas base and glass/frost opacity**,
not structure:

- **Light** — deep slate-teal canvas (`#33505F`) with the brighter cool blooms, white glass at
  16 % / 26 %, white text. Reads as frosted panes over a coloured sky.
- **Dark** — near-black canvas (`#0A0F16`) with the dimmer deep blooms, white glass at 8 % / 14 %,
  near-white text. Reads as glass over deep water.

The accent, aurora ramps and semantics are shared; only canvas/glass/text alphas differ. The chrome
`mark` is the bright gold in both; the mushaf `mark` follows the paper (dark gold on light, bright
gold on dark). No screen may branch on the theme to pick a colour — ask the token.

---

## 13. RTL & Persian content

- Three app locales ship (round 20, **D132**): Persian (`fa`, the **default**), English (`en`, LTR) and Arabic (`ar`,
  RTL). All three are declared in `res/xml/locales_config.xml` and selected by `AppLanguage`;
  **a fresh install opens in Persian** (`AppLanguage.DEFAULT`), and `System` remains selectable
  but is not the initial value.
- `values/` is Persian, so `values-ar` must be **complete**, not partial: a missing Arabic key
  falls back to Persian, and a Persian sentence inside an Arabic screen is worse than no Arabic at
  all. A parity check across the three files (413 keys each) is the guard.
- **Digits follow the language, not the platform default**: `toPersianDigits()` (۰–۹) for Persian,
  `toArabicDigits()` (٠–٩) for Arabic, plain digits otherwise. The two blocks are different
  codepoints — sharing one table prints Persian shapes in an Arabic screen.
- All layout uses `start`/`end`; `LocalLayoutDirection` decides the leading edge for bars, indents
  and icon mirroring. Directional icons are auto-mirrored.
- Per-text detection (`isRtlText` in `core/TextFold.kt`) lets a user-supplied title opt into
  `LayoutDirection.Rtl` and Estedad even inside an otherwise LTR composition.
- Persian digits via `toPersianDigits()` at display time only; page rosettes use
  `toArabicIndicDigits()` (Uthmani-script numerals, plan 03 D39).
- **The whole verse block is RTL content, not chrome** (plan 03 D34, amended by D44): Arabic and
  Persian panes flow under `LayoutDirection.Rtl` even when the app locale is English, and the
  shamsa-with-number unit plus the icon/name gutter strips live on the **left in both locales**.
  The surah plate too.
  Only the header, dock and action box follow the locale.
- **The page's furniture is RTL in every locale, including its direction** (round 5, D52). A
  boundary rule's words are Persian and its arrow means "the reader carries on", so the row is pinned
  `LayoutDirection.Rtl` rather than inheriting the locale: in English the two ends of a transition
  would swap and the arrow would point backwards at the only readers who can read the label. Pin the
  direction wherever a drawn mark *means* a direction in the content's own reading order — and do not
  compute a `forward` flag from `LocalLayoutDirection` inside that subtree, because the pin makes it
  constant.
- Mixed Persian + Latin strings rely on the platform bidi algorithm; do not hand-insert marks. A
  technical token such as `48 kbps · ayah` is deliberately kept LTR.
- Every string lives in `values/strings.xml` (fa) and `values-en/strings.xml`. A hardcoded string is a
  bug.

---

## 14. Assets

- **No bundled cover imagery.** Identity is a `PaletteTile` from an aurora ramp (§3.6); the same
  number paints the same gradient on every device, offline. There is no network image path.
- **Quran face:** six selectable faces — **Scheherazade New**, **Noto Naskh Arabic**, **Lateef**,
  **Harmattan** (all SIL OFL) and **واضح / واضح ۲** (Vazeh, proprietary, included at the owner's
  request) — each bundled as **three** derived ink layers,
  `res/font/quran_<face>_{letters,marks,waqf}.ttf`, built by `tools/build-quran-fonts.py`. Licences
  and notices in `assets/licenses/` (the four OFL texts plus `Vazeh-NOTICE.txt`). The reader picks
  a face in Settings (`QuranFace`). The split *modifies* each font, which the OFL allows and which
  KFGQPC's EULA — the face the reference apps ship — forbids; that is why the KFGQPC Hafs face is
  **not** bundled. Vazeh's modification/redistribution rights are the owner's responsibility.
- **UI face:** bundle **Estedad** (OFL 1.1) under `res/font/` (estedad_regular/medium/semibold/bold.ttf;
  sources in `tools/fonts/`, licence in `assets/licenses/Estedad-OFL.txt`). It superseded Vazirmatn
  by the owner's request (plan 03 D33).
- **Ayah marker / shamsa:** `res/drawable/ayah_marker.xml` (Delapouite's "Rub el Hizb", CC BY 3.0).
  Attribution in `assets/licenses/ayah-marker-game-icons.txt`.
- **Reading-surface control:** the play seal is drawn in `ui/quran/ReaderPlay.kt` — no drawable, no
  licence, no pack (round 8, D68). The round-4 layer marks (`ReaderMarks.kt`, D50) and the round-2
  Phosphor duotone vectors (`res/drawable/ph_*.xml`, with their MIT notice) are gone: the rule now
  carries the layer's name and its seal, so nothing on the page needs a kind/medium glyph.
- **Ornament:** `ui/quran/Ornament.kt` holds every motif the page draws — khatam, diamond, boteh,
  cartouche — so the plate, the rules and the frame come from one hand.
- **Ambient beds:** `assets/tones/{rain,forest,river,ocean,wind,birds}.mp3` are Pejvak's field
  recordings (work, artist and licence in the picker's `player_tone_credits` line from
  `TONE_CREDITS`); the seventh bed, `room`, is generated into `cacheDir` at 22.05 kHz. No bed is
  fetched. Recordings play straight from the APK via a local `asset:///` URI — no copy, no decode on
  the main thread (plan 15 D83).
- Canvas blooms and the auth medallion are drawn in code — no image assets.
- **Onboarding plates** (`ui/screens/onboarding/OnboardingPlates.kt`) are drawn in Compose from the
  app's tokens, faces and `QuranText` — no bitmaps either, so each plate re-themes and re-localises
  (§10.13). The guide's captures (§10.10) photograph shipped screens; the tour's plates compose them.
- **Guide plates:** `assets/guide/<fa|en|ar>/<key>.webp` — 54 pictures (18 keys × 3 languages,
  1.84 MB), the only bundled raster UI. They are **captures of the shipped screens**, produced by the
  screenshot suite and post-processed by `tools/guide_assets.py` (§10.10), never drawn or
  hand-edited, so they cannot depict a screen the app no longer has. 800 px wide, WebP quality 80 —
  the plate is drawn ~340 dp, so 800 px stays crisp at 3× without shipping 1200 px PNGs eighteen
  times over three languages.
- **Sacred text is never fetched at runtime.** It ships with the app and is never modified by code.

---

## 15. Compose implementation

- **Tokens:** `HawraaTheme` provides `LocalHawraaTokens` (`HawraaTokens`), `LocalGlassColors`,
  `LocalQuranColors`, `LocalHawraaGeometry` and `LocalHawraaDarkTheme`. Read them; never carry a raw
  value into a composable.
- **Backdrop:** `Backdrop.kt` uses `Modifier.Node`s (`DrawModifierNode` +
  `GlobalPositionAwareModifierNode` + `requireGraphicsContext()`) to record `AmbientCanvas`
  (`zIndex = 0f`) and the `ScreenFrame` body (`zIndex = 1f`) into sharp `GraphicsLayer`s, invalidated
  at the draw phase via `Snapshot.registerApplyObserver`. Each `FrostedSurface` renders `BackdropBlur`
  into a 0.5×, blur-padded, `CompositingStrategy.Offscreen` layer with
  `RenderEffect.createChainEffect(vibrancy, createBlurEffect(sigma, …))` on API 31+ (API 29–30 paints
  `frostFallback`). While a modal is open the shell blurs the whole content box with `Modifier.blur`;
  `backdrop.paused = true` reuses the cached effect layer without re-recording.
- **Frost pane:** `FrostedSurface` layers `frostBase` + blur/fallback + `frostScrim` + `frostSheen` +
  deterministic grain + top sheen + contour-gradient bevel border.
- **Base pane:** `GlassSurface` uses `clip(shape)` + `background(fill)` + a 3 dp top rim
  (`drawWithContent`) + `border(1.dp, glassBorder, shape)`.
- **Canvas:** `AmbientCanvas` is a `Canvas` painting four radial gradients from the cool ramps, and a
  bounded `Animatable` surge driven by `navTrigger` (snapped to zero under reduced motion).
- **Dock:** one `FrostedSurface` containing a `Column`; the nav row is a `Row` of equal-weight peers,
  so it cannot overflow. The player half is `AnimatedVisibility` and stays composed while exiting so
  its measured rect survives the morph.
- **Player:** `NowPlayingStore` publishes `PlayerUi`; `NowPlayingSheet` reads the store and drives
  every channel from one `t`. `MorphMath.kt` holds the pure, unit-tested morph functions. Position
  ticks are isolated to leaf composables (`ScrubberSection`, `MiniWave`).
- **State:** `StateFlow` + `collectAsStateWithLifecycle`. Keep high-frequency ticks in leaves.
- **Selection:** `VerseSelection` is a set of layer-keyed elements plus one `active`; the action box
  reads `active`, each pane reads its own membership. Do not add a parallel `isSelected` boolean.
- **Verification:** the Robolectric screenshot suite (`app/build/screenshots/`, `*ScreenshotTest`)
  renders real composables in both themes and both locales through a shared `TestShell`. Compose what
  the app composes; measure the pixels for anything about contrast or occlusion.

---

## 16. Do / Don't

**Do**

- Read this file before building a screen.
- Keep the canvas mid-tone in both themes so glass and white text stay legible.
- Use the radius ramp, the 4 dp rhythm, tabular figures, and one icon family.
- Keep the reading pane the most opaque surface on the screen.
- Make the filled accent circle mean exactly one thing.
- Reserve `LocalShellInsets.bottom` on every scrollable screen.
- Gate motion with `useMotionEnabled()` and substitute the final value.
- Check both themes and both locales before calling UI work done.

**Don't**

- Don't put glass behind Quran text; don't lower the reading pane's opacity "for the effect".
- Don't highlight a search match by editing the Quran string — `QuranText(highlights = …)` paints a
  wash behind the ink; the text passed to the shaper is always the unmodified Uthmani verse.
- Don't add hard drop shadows to content cards — depth is blur + fill + hairline + rim.
- Don't hard-code a colour literal; a raw corner/gap/clearance is a bug to fix.
- Don't reintroduce a raised centre dock action, per-tab labels, or a full-width bottom bar.
- Don't use `mark` (gold) as an interactive colour.
- Don't import an icon pack onto the reading surface, and don't rotate a layer's name up the
  margin: the name rides the rule above its pane, horizontally, in the pane's own padding (D49).
- Don't draw a rectangular fill behind a cartouche, and don't print "ترجمه"/"تفسیر" beside a layer's
  name — the mark already says which it is (D50/D51).
- Don't type a symbol where the design means a direction: a boundary is a `BoundaryText` and a drawn
  `pageTurn` mark, never a `‖`, `→` or `»` character that has to exist in a font and cannot know
  which way the reader reads (D52).
- Don't nest a frosted pane inside the body it floats over, and don't assume a sheet sees your
  `CompositionLocal`s — both look like "the glass is broken" and neither is a tuning problem
  (D53/D54).
- Don't paginate the reader — no pager, no page-turn chrome. Inline page/hizb/juz **demarcation**
  is required (plan 03 D39); a surah plate at a page break is not (that is pagination in disguise).
- Don't give `History` a back bubble — it is a top-level peer.
- Don't teach the backend about pages, or animate Quran text size / reader scroll.
- Don't copy GPL code from reference projects — patterns and measurements only.
- Don't weaken a contrast threshold to make a palette edit pass.

---

## 17. Enforcement

| Rule | Gate |
|---|---|
| No colour literal outside `ui/theme/` | review (`rg "Color\\(0x"`) |
| No hardcoded user-facing string | review (`strings.xml` only) |
| Token values match this document | review + `ui/theme` |
| Icon name exists in `ICON_GLYPHS` | `IconCatalogTest` |
| Quran text contrast ≥ 7:1 | `ContrastContractTest` (planned, §11) |
| Tier separation ≥ 1.25:1 | same test |
| Screens render in both themes + both locales | `*ScreenshotTest` + `PersianLaunchTest` |
| No page chrome in the reader | `ReaderItemsTest` |
| A capture shows the composition the app really builds (canvas + dock, real glyphs) | `TestShell` used by every `*ScreenshotTest` |
| The dock/sheet fill actually occludes scrolling text | measured from the PNG (§3.2) |

The screenshot suite (`app/build/screenshots/`) is the visual gate: it renders real Skia + HarfBuzz
on the JVM, so a regression is caught before the APK reaches a device. Two rules keep it honest:
**compose what the app composes** (a bare screen on the window's white is a screen the app never
shows), and **measure the pixels** for anything about contrast or occlusion.
