# Plan 12 — Reader framing & rhythm (round 3)

> **For agentic workers:** execute task-by-task; tick a box and append a progress-log entry after
> **every** small task. A UI change is not done until a rendered screenshot proves it.

**Goal:** a refinement pass on the Quran reader page (`ui/screens/reader/`). Not a redesign: keep the
continuous-scroll mushaf, the Iranian-Islamic + wave/fish identity, `MahiMark`, and the full-bleed
page. Make the verse unit and its translation/commentary layers properly framed, put everything on
one alignment grid, and give the page a calm, deliberate vertical rhythm.

**Spec:** this document. **Audit authority:** round-3 brief (2026-12-03), measured against the
current round-7 build.

**Precedence:** code > plan > AGENTS.md > docs. Where a doc and the code disagree, the code is right
and the doc is a bug.

---

## 1. Measured audit (proof, not assumption)

Rendered `ReaderScreenshotTest` (1233 × 2673 px, xxhdpi = 3×) and measured the PNGs with PIL:

| Finding | Current | Proof |
|---|---|---|
| Marker → verse-frame clearance | **~3 px = 1.0 dp** | first verse frame hairline at x 66–68, `MahiMark` chamber stroke at x 72–76 (`reader-light.png`, y 860) |
| Verse-frame inner horizontal padding | `spacing.xxs` = **2 dp** | `VerseBlock` frame Row |
| Arabic text start vs translation text start | **14 dp vs 38 dp** | frame 4 + frame pad 2 + pane pad 8 vs `translationIndent` 30 + pane pad 8 |
| Rule → its pane | **0 dp** | no spacer between `VerseDivider` and `Pane` |
| Divider band / motif | **28 dp / 28 dp** | `ReaderGeometry.dividerHeight`; `motif = dividerHeight` |
| Between verse units | **8 dp** | 2 × 4 dp block padding |
| Basmala bottom | **2 dp** (+4 dp next block) | `ReaderGeometry.basmalaBottom` |
| Translation line height | **22 sp literal** | two `Text` call sites |
| `pageVariant` light | `#F4F7F9` (cool) | on warm `#F3EEE0` paper |
| Frame edge | `hairline` 18 % light | too faint to read as framing |
| Pane wash radius | `radius.lg` (20) inside frame `lg` (20), 2 dp apart | curves fight |

Contrast check for the palette edit (`pageVariant` `#EDE5D2`, `translation` `#41505A`):
translation **6.64:1** (≥ 4.5), Quran letter **13.14:1** on the inset (≥ 7), Quran letter on
`page` **14.22:1**. No threshold is weakened.

---

## 2. Decisions

New D-numbers, appended to the plan-03 D-table. They supersede only the clauses named.

- **D64 — reader framing & rhythm contract.** One token contract in `ReaderGeometry`:
  - verse frame: inner **8 dp H / 4 dp V**, stroke **1 dp** `frameEdge`, radius `lg` (20);
  - wash/pane radius **`radius.xs`** (8): a one-line layer pane is ~32 dp tall, so `md` (16)
    rounds into a capsule; 8 dp keeps it a pane (see the screenshot pass);
  - translation/commentary inset: `pageVariant` + 1 dp `frameEdge` + **`radius.xs`** (8), inner
    **8 dp H / 6 dp V**;
  - layer inset **4 dp** start and end (the verse frame's own outer margins);
  - rule → pane **4 dp**; layer gap **8 dp**;
  - between verse units **12 dp** (6 + 6); basmala bottom **8 dp**;
  - divider band **22 dp**, motif **15 dp** (separate token), label stays `dividerLabelSp` (11 sp);
  - translation line height **1.55 × bodyMedium**, via a pure helper.
- **D65 — translation/commentary panes are quiet framed insets again.** Supersedes **D58-rev's**
  "translations are unframed" clause only. The verse frame still wraps the Arabic pane **and**
  `MahiMark` (D58-rev stands); the selection/playing wash and 3 dp leading bar still draw over the
  inset. Each layer is now a distinct, calm object rather than two paragraphs bleeding together.
- **D66 — warm inset + a reading-surface frame edge.** `pageVariant` light moves from cool
  `#F4F7F9` to parchment-family straw **`#EDE5D2`**; dark `#16222C` stays. `QuranColors` gains
  `frameEdge` (light `#41505A` @ 30 %, dark `#B4C4CB` @ 30 %) for the verse frame and inset borders;
  `hairline` keeps its quieter role for fine rules (boundary wings). Contrast re-verified after the
  edit, never lowered.
- **D67 — the alignment grid is Option A (full grid).** Translation/commentary rules and panes share
  the verse frame's **4 dp / 4 dp** outer margins. Hierarchy comes from fill, smaller type and the
  named rule, not from a ragged indent. The retired 30 dp `translationIndent` becomes
  `ReaderGeometry.layerInset` (4 dp). Option B (a deliberate 12 dp shared indent) is captured for
  the owner's eye at `reader-align-option-b-*`, but A ships as the default.

**MahiMark** is unchanged in behaviour: vertically centred, adaptive width, state contract
(`ornamentRing` / `mark` / `accent`, selection outranks playback), rim drift only while reciting.
Its rim must clear the frame's bottom hairline — after the change the chamber sits 4 dp above the
frame edge before its internal rim padding.

**Deliberately left alone:** no khatam ticks on the verse frame's corners (the optional idea reads
as decoration at frame scale in the trial); no ornament hue change; no motion changes; no
`ReaderItems`/session/recitation/shell refactor.

---

## 3. Files

**Create**
- `docs/plans/12-reader-framing-and-rhythm.md` — this plan.
- `app/src/test/kotlin/ir/hawraa/quran/TranslationTypeScaleTest.kt` — pure line-height helper test.

**Modify**
- `app/src/main/kotlin/ir/hawraa/quran/ui/theme/Tokens.kt` — `ReaderGeometry` tokens.
- `app/src/main/kotlin/ir/hawraa/quran/ui/theme/QuranColors.kt` — `frameEdge`.
- `app/src/main/kotlin/ir/hawraa/quran/ui/theme/Color.kt` — `PageVariantLight`, `FrameEdge*`.
- `app/src/main/kotlin/ir/hawraa/quran/ui/quran/QuranTypeScale.kt` — `translationLineHeight`.
- `app/src/main/kotlin/ir/hawraa/quran/ui/screens/reader/ReaderScreen.kt` — `VerseBlock`, `Pane`.
- `app/src/main/kotlin/ir/hawraa/quran/ui/quran/MushafMarkers.kt` — divider band/motif.
- `app/src/main/kotlin/ir/hawraa/quran/ui/quran/MushafBanner.kt` — rule padding token.
- `app/src/main/kotlin/ir/hawraa/quran/ui/quran/QuranText.kt` — bleed token.
- `app/src/main/kotlin/ir/hawraa/quran/ui/quran/AyahOrnament.kt` — size default from token.
- `app/src/test/kotlin/ir/hawraa/quran/ReaderScreenshotTest.kt` — matrix captures.
- `docs/DESIGN.md`, `docs/plans/03-estedad-layout-presets.md`, `docs/summary.md` (if tokens listed).

---

## 4. Tasks

### Task 1: Plan + TDD type scale
- [ ] Write this plan.
- [ ] **RED:** `TranslationTypeScaleTest` — `translationLineHeight(14f) == 21.7f`, scales linearly,
      never below the body's own size.
- [ ] **GREEN:** `translationLineHeight(sp) = sp * 1.55f` in `QuranTypeScale.kt`.

### Task 2: Tokens & palette
- [x] `ReaderGeometry`: `verseFramePaddingH/V`, `frameStroke`, `panePaddingH`,
      `layerInset`, `ruleToPane`, `unitGap`, `dividerMotif`, `dividerHeight` 22, `basmalaBottom` 8,
      `quranTextBleed`, `boundarySpacing`. (No separate pane-radius token: the pane uses
      `Radius.xs`; the line-height ratio stayed in `QuranTypeScale` with its test.)
- [x] `QuranColors.frameEdge`; `PageVariantLight = #EDE5D2`; `FrameEdgeLight/Dark`.
- [x] Contrast re-check recorded (6.64:1 / 13.14:1 / 14.22:1 — unchanged thresholds).

### Task 3: Verse frame + panes
- [x] Frame inner padding 8 dp H / 4 dp V; border = `frameEdge` + `frameStroke`.
- [x] `Pane(framed = true)` for translation/commentary: `pageVariant`, `frameEdge` border,
      `radius.xs`, 8 dp H / 6 dp V; selection wash + bar draw over it.
- [x] Rule + pane both inset by `layerInset` (same outer edges as the verse frame — measured);
      explicit `ruleToPane` gap.
- [x] Translation line height from the helper (both call sites).

### Task 4: Rhythm & divider
- [x] `unitGap` (6 + 6) between blocks; basmala bottom 8.
- [x] Divider band 22, motif 15; label unchanged.
- [x] Banner rule padding from `Spacing.xxs`; `QuranText` bleed token;
      `AyahOrnament` default from `ReaderGeometry`.
- [x] Sweep: no `.dp`/`.sp`/`Color(0x…)` left in `ReaderScreen`, `QuranText`; the only
      remaining `1.dp.toPx()` / letter-spacing literals are pre-existing drawn-stroke internals
      in the ornament files.

### Task 5: Screenshot matrix
- [x] Both themes × both locales: rest (`reader-light/dark` + `-en`), selected verse/translation,
      playing (`reader-recitation*`), dual (`reader-dual*`).
- [x] Font extremes: `reader-framing-large` (44 sp) and `reader-framing-small-dark` (22 sp);
      numbers 1/2/3-digit in the same frame; `reader-mahi-286-isolated` unchanged.
- [x] Longest verse alone: `reader-framing-282`.
- [x] Alignment: measured edges — verse frame and layer panes share the same outer x (Option A
      is literally true, so no B capture was needed).
- [x] Inspected PNGs; measured frame/edge alignment and pane height. Known consequence: on a
      pathological multi-screen verse (2:282) the vertically-centred marker lands far down the
      frame — the D56 centre rule is kept, so this is recorded, not silently changed.

### Task 6: Verify & sync docs
- [x] `./gradlew assembleDebug` green; APK at `app/build/outputs/apk/debug/app-debug.apk`.
- [x] `./gradlew test`: 692 tests, only the 2 known `QuranContentPacksTest` failures.
- [x] DESIGN.md §3.7/§5.6/§9.5/§10.1 + D-table; plan-03 D64–D67; this log.

---

## 5. Progress log

- 2026-12-03 — Plan written. Audit measured from PNGs (marker clearance 3 px = 1 dp; ragged 14/38 dp
  text starts; 0 dp rule→pane; 28 dp band; 22 sp literal). Decisions D64–D67 recorded. No code yet.
- 2026-12-03 — Task 1: RED→GREEN `TranslationTypeScaleTest`; `translationLineHeight = 1.55 × body`.
- 2026-12-03 — Task 2: `ReaderGeometry` tokens, `frameEdge` in both palettes, `PageVariantLight`
  warmed; contrast unchanged. Build green.
- 2026-12-03 — Task 3: verse frame 8/4 + `frameEdge`/1 dp; framed layer panes (`pageVariant`,
  `frameEdge`, `radius.xs`, 8/6) with rule+pane on the frame's 4 dp margins; token line heights.
- 2026-12-03 — Task 4: 12 dp unit gap, basmala 8, divider 22/15, banner/bleed/ornament tokens.
- 2026-12-03 — Task 5: screenshots regenerated (light/dark/fa/en, selected, recitation, dual,
  44 sp, 22 sp dark, 2:282). Measured: verse frame and layer panes share x 67–1165; pane ~31 dp;
  marker ≥ 30 dp clear of the frame's bottom hairline. Pane radius dropped `md`→`xs` after the
  first pass read as a capsule.
- 2026-12-03 — Task 6: `assembleDebug` green; `test` = 692, only the 2 known failures. DESIGN.md
  (palette, 5.6 geometry, 9.5 parts, 10.1 spec), plan-03 D64–D67 and this log synced.
