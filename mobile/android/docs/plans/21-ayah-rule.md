# Plan 21 — the ayah opens on a rule

**Status:** implemented and green — `clean assembleDebug testDebugUnitTest --no-build-cache` passes
(**848 tests, 0 failures, 0 skipped**), **zero Kotlin warnings**; fresh ayah-rule captures in both
themes. The rule sits **above** the Arabic (D128). **Awaiting the owner's on-device pass.**

Round 19 of the reader's furniture (after plan 18's verse-frame-at-the-top and plan 19's player
motion). One request: the verse-number marker and its play seal are a **vertical column** in the verse
frame's end gutter (D44/D56/D68); that column steals width from the Arabic and floats at the vertical
middle of a long ayah. The owner asks to give the ayah the **horizontal rule** a translation already
has, with its marks at the **end** of the line.

## Decisions

| ID | Decision | Why | Cost / risk |
|---|---|---|---|
| D127 | **The ayah number + play seal move from the end-gutter column to a horizontal `AyahRule` below the Arabic pane.** The Arabic now spans the full frame width; the rule runs khatam · hairline · `MahiMark` · play seal · boteh, the marks set horizontally at the rule's end — the same shape `VerseDivider` uses for a layer's name + seal. The rule stays **inside** the verse frame, so the frame still wraps Arabic + number as one unit (D58-rev) and the number still closes the verse at the end edge (physically left) in both locales (D44). It is placed **below** the Arabic (a number closes the ayah it follows; a layer rule labels the pane under it). It reuses `layerRuleHeight` (44 dp) — the height a labelled layer rule already grows to for the seal — so no new geometry token. No new colour, font or motif. | The owner's report: the gutter "takes too much space" and on a long ayah "the text took almost all of the page," with the marker "vertically centred" against a tall block. The named fix is "a nice separator line just like what we have for translations and place the icon horizontally at the end of that line." Mirroring `VerseDivider` meets it exactly and keeps the page in one hand. | `VerseBlock`'s first `Row` (Arabic + gutter column) becomes a stacked `Column` (Arabic pane + `AyahRule`); `ornamentGap` / `playSealGap` stop being used in the verse frame (the layer rules keep their own gaps). The ayah seal's content description and `testTag` are unchanged, so `verse_seal_plays_that_ayah_only` / `sounding_seal_toggles_playback` still bind. |
| D128 | **The `AyahRule` sits above the Arabic pane, not below** (owner review; supersedes D127's placement only). The rule's own anatomy, `layerRuleHeight`, end-edge RTL placement and inset matching the Arabic are unchanged — only its position flips to the top of the verse frame, with the frame's `verseFramePaddingV` air moving with it (top on the rule, bottom on the pane). | The owner asked to place it "just like the translations." Reading the whole block as one repeated rhythm — ayah rule → Arabic → layer rule → translation → … — instead of the ayah being the one element whose rule hangs below. | A reorder in `VerseBlock` (rule first, then `Pane`); no new code paths, the same two tests still bind. |

## Tasks

- [x] **0.** Baseline: current tree green (`clean assembleDebug testDebugUnitTest --no-build-cache`).
- [x] **1.** `AyahRule` composable in `ui/quran/MushafMarkers.kt` — mirror `VerseDivider`'s ornament
      frame, but place `MahiMark` + `ReaderPlayControl` at the end instead of a text label. Seal only
      when `canPlay`; the rule always shows the number.
- [x] **2.** `VerseBlock` in `ui/screens/reader/ReaderScreen.kt`: drop the side-by-side gutter `Row`,
      make the Arabic `Pane` full width, add the `AyahRule` below it inside the verse frame. Preserve
      the selection/playing highlight precedence (`mark` > `accent`) and the play/pause toggle.
- [x] **3.** `docs/DESIGN.md`: record D127 and revise §9.5 (VerseBlock, MahiMark, ReaderPlayControl,
      MushafMarkers) + §5.6 (ayah rule reuses `layerRuleHeight`) so the doc and the code agree.
- [x] **4.** `ReaderScreenshotTest.kt`: add an ayah-rule capture (resting + marked + sounding) in
      light and dark on the furniture stage, so a motif regression cannot hide behind verse text.
- [x] **5.** Gate: `clean assembleDebug testDebugUnitTest --no-build-cache`, zero Kotlin warnings, all
      tests pass. Inspect the new PNGs.
- [x] **6.** Update `summary.md` (a status row + any pitfall note) and leave the change uncommitted for
      the owner's on-device pass.

## Progress log

- 2026-12-10 — Docs written first (this file + `prompts/21-ayah-rule.md`, D127). Read the reader
  contract: `AGENTS.md`, `docs/DESIGN.md` §5.6/§9.5/§7, `ICONS.md`, and the current `VerseBlock` /
  `VerseDivider` / `MahiMark` / `ReaderPlayControl` / `Ornament`. Confirmed the gutter is a vertical
  `Column` beside a weighted Arabic `Column` (ReaderScreen.kt:964–1033), that the ayah seal's content
  descriptions (`پخش آیه %s` / `توقف آیه %s`) are pinned by two tests, and that `QuranText` fills width
  and defaults to `TextAlign.Center` (so the Arabic alignment is not part of this change). Next: task 1.
- 2026-12-10 — Implemented D127. Added `AyahRule` to `MushafMarkers.kt` (khatam · hairline · `MahiMark`
  · `ReaderPlayControl` · boteh, at `layerRuleHeight`, RTL from the block). Rewrote the `VerseBlock`
  first `Row` into a stacked `Column`: full-width Arabic `Pane` + `AyahRule` beneath it, keeping the
  `mark > accent` precedence and the play/pause toggle and the unchanged seal content description +
  `testTag`. Removed the now-dead `ornamentGap` / `playSealGap` tokens from `ReaderGeometry` and the
  stale gutter text from `AGENTS.md` (which also still described the pre-D49 layer rails). Synced
  `DESIGN.md` §5.6/§9.5. Added `reader_ayah_rule_light` / `_dark` captures.
  Gate: `clean assembleDebug testDebugUnitTest --no-build-cache` → **BUILD SUCCESSFUL, 848/848,
  zero Kotlin warnings**. Verified the captures: every ayah's Arabic now spans the full frame width and
  closes on the horizontal rule with the number + seal at the end (the isolated sheet shows resting /
  marked / sounding / no-play). One inspection note: on the longest verse (2:282) a vision read first
   mistook an inline **waqfOpen (ج, purple)** sign for the marker — the marker itself is on the rule, as
   the short-verse capture confirms. Left uncommitted for the owner's on-device pass.
- 2026-12-10 — **D128 (owner review):** moved the `AyahRule` **above** the Arabic pane, "just like the
  translations." Reordered `VerseBlock` (rule first, then the full-width `Pane`) and swapped the frame's
  `verseFramePaddingV` air (top on the rule, bottom on the pane); no other logic changed. Updated
  `DESIGN.md` §5.6/§9.5 (below → above) and appended D128 to `prompts/21`. Re-ran the gate
  (`assembleDebug testDebugUnitTest --no-build-cache`) → **BUILD SUCCESSFUL, 848/848, zero Kotlin
  warnings**; re-inspected the captures. Left uncommitted for the owner's on-device pass.
