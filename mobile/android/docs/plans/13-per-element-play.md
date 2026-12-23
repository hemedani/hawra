# Plan 13 — Per-element play seals

**Status:** done. Round 8 (seals D68–D70; live seal border + pause + single layers frame D71–D72;
single selection + preset chooser D73, and both frames share `radius.lg`).

The reader is an audio Quran, but the only play affordance lived in the selection action box and
the dock. A reader had to select an element before they could hear it, and a plain tap still did
not say "play this verse" or "hear this translation". This round puts a play control on **every
element** — the ayah itself and each translation/tafsir layer — and makes it play **only that
element**.

## Decisions

| # | Decision | Why | Where |
|---|---|---|---|
| D68 | **Every element gets a drawn play seal.** The recitation seal sits **under `MahiMark`**, forming one vertically centred number+play column in the verse frame's left gutter. Each translation/tafsir rule carries its seal at the **end**, replacing the two medium glyphs (narrated/written). A labelled rule grows 22 dp → **`layerRuleHeight` 44 dp** so the seal keeps a real touch target; a plain rule stays slim. | A tap on a translation should be able to mean "hear this", not only "select this"; the rule's medium glyphs spent the best space on a fact the label already implies. 44 dp is the smallest honest touch target. | `ReaderPlayControl`; `VerseDivider`; `VerseBlock`; `ReaderGeometry`. |
| D69 | **A seal plays exactly its element.** `ReaderViewModel.onPlayElement(element)` takes the element itself: VERSE → recite that ayah only (a one-verse queue); TRANSLATION/COMMENTARY → speak that layer only (guya audio when verified, TTS otherwise). Nothing widens to a selection or the arranged run. The verse seal appears only when the recitation catalogue is available; layer seals always show because speech is the fallback. | The control's whole promise is its scope. Reusing a selection plan would silently widen a single tap into a run. | `ReaderViewModel`; `ReaderContent` wiring; interaction tests `verse_seal_plays_that_ayah_only` / `layer_seal_plays_that_layer_only`. |
| D70 | **The seal's hand is drawn, not imported, and the old mark set retires with the glyphs.** Soft `accentSoft` fill, 1 dp `accent` rim, one rounded right-pointing triangle; when the element is sounding the disc fills with `accent` and the triangle flips to `onAccent`. Touch square `playSealTouch` 44 dp around the drawn `playSealSize` 30 dp. `ReaderMarks.kt` and its four kind/medium marks are deleted — nothing on the reading surface used them after D68. | The page is ornament; an unrimmed triangle would read as another mark. Keeping a mark set that no screen shows would be dead code. Extends D50. | `ui/quran/ReaderPlay.kt`; `Tokens.kt`; `ReaderMarks.kt` deleted. |
| D71 | **The sounding seal's border is the player — only the seal's.** While an element sounds, its seal shows **pause** (two rounded bars) and **its own rim** becomes the playback rail: a slow sine wave, the played portion stroked solid, a dot riding the head. The **disc fill is drawn from the same wavy path**, so no background spills past the edge. Fill/ink are picked so the ink is the **lighter** pair — teal + white in light, dark + mint in dark. Frames stay quiet 1 dp `frameEdge` jadval. `progress()` is read ~60×/s; a preset cue's audio (recitation or guya) still runs through the engine, so it shows **real progress**, while a declared gap or a text-only (TTS) cue is negative and **sweeps** (round 8 second pass — a preset run no longer sweeps forever like a stuck loader). Motion is gated by `useMotionEnabled()`. Tapping pauses/resumes; it never restarts. An ad-hoc seal/selection listen is one-shot, so the **dock mini-player stays closed** for it — only a preset/surah run clears that. | Wave belongs on the **play icon's border**, not the whole ayah/translation frame, which decorated the text being read. Syncing fill to the wave removes the "background spills" artifact; a light ink keeps the dark theme legible. Hiding the mini-player keeps a tap-to-hear from feeling like starting a session. | `ReaderPlay.kt`; `ReaderViewModel` (`playingElement`, `progressFraction()`, `suppressMini`); `VerseDivider`; `VerseBlock`. |
| D72 | **One verse = two frames.** The Arabic pane keeps its `radius.lg` frame; **all** translations/tafsirs share **one** `pageVariant` frame, with `VerseDivider` rules as dividers **inside** it. Per-layer outer frames are retired. Both frames share **`radius.lg`** (round 8 follow-up) so the two shapes are visually in sync. | A stack of one frame per translation buried the verse and made the page look like a card list. One annotated block reads as "the verse and its translations", which is the unit the reader thinks in; mismatched radii made it read as two unrelated cards. | `ReaderScreen.kt` (`VerseBlock`); DESIGN.md §10.1. |
| D73 | **Selection is single; the floating box is a preset chooser (supersedes D32/D41's selection play).** `VerseSelection` holds one `VerseElement?`; tapping another element replaces it, tapping it again clears it. `SelectionActionBox` lists **every saved preset** as a labelled pill (play triangle + name); tapping one calls `onPlayPreset(clientId, selectedVerse)`, so the preset's own recipe (recite / translations / tafsir) decides what sounds from that verse. **Round 8 second pass:** tapping a preset pill also applies that preset's page layout (`onSetLayout(clientId)`), and a leading **default** pill restores the bare default layout (`onSetLayout(null)`) and plays the built-in default recipe — so what is read and what is heard never disagree, and "default" is a one-tap reset (the default pill and bare-layout row were removed in round 27; the box lists saved presets only). Download stays icon-only. There is **no** multi-verse/ad-hoc "play selection" run: `SelectionPlan`, `VerseSelection.playbackPlan()` and the `playSelection`/`playAyah` box actions are gone. | The owner judged multi-select playback a bad idea: a reader could not see the set they had built, and the bespoke run competed with presets. One selected element + an explicit preset is one promise and one place to change it. | `VerseSelection.kt`; `SelectionActionBox.kt`; `ReaderScreen.kt`; `ReaderViewModel` (`onPlayElement`, `onSetLayout`); `VerseSelectionTest`; screenshots `reader-shell*`, `reader-selected-verse`. |

## Tasks

- [x] Render the seal (soft wash / solid / ring) at display size and pick the soft one.
- [x] `ReaderViewModel.onPlayElement(element)` (verse / translation / tafsir) + interaction tests.
- [x] `ReaderGeometry`: `playSealSize` 30, `playSealRing` 1, `playSealTouch` 44, `playSealGap` 6,
      `layerRuleHeight` 44.
- [x] `ReaderPlayControl` (ripple, `Role.Button`, content description, playing state).
- [x] `VerseDivider`: drop `kind`/`narrated` and the medium glyphs; add `onPlay`, `playing`.
- [x] Retire `ReaderMarks.kt` and its capture; update §7/§9.5 and the summary tree.
- [x] `VerseBlock`: play seal under `MahiMark`; seal on every layer rule; wire the seal to
      `onPlayElement` (D73 kept the seal exact; only the multi-select plan it once shared is gone).
- [x] fa/en `reader_play_layer`; retire `reader_layer_audio` / `reader_layer_text`.
- [x] Screenshots: `reader-play-seals[-dark]`, plus the reader matrix re-captured with seals.
- [x] Interaction tests: verse seal plays one ayah, layer seal plays one layer.
- [x] DESIGN.md §5.6 / §9.5 / §10.1 synced.
- [x] Pause state on the sounding seal (D71): `pauseBars`, `accent` fill, 0.92 fade, tap resumes/pauses.
- [x] Live **seal border**: wavy rim + matching wavy fill, played arc, moving dot, ~60 Hz progress, motion gate.
- [x] Theme-aware live ink (light = the lighter of accent/onAccent) so the border/progress read in dark.
- [x] Keep the dock mini-player closed for ad-hoc seal/selection plays; presets and surah runs reopen it.
- [x] `ReaderViewModel`: `playingElement` from both engine and preset cues; `progressFraction()` (-1 = TTS sweep).
- [x] Group translations into one frame with internal dividers (D72); both frames stay quiet jadval.
- [x] Sync both frames to `radius.lg` (round 8 follow-up).
- [x] Single selection + preset-pill chooser in the box (D73); retire the multi-select plan and its actions.
- [x] Screenshots: `reader-live-seal[-dark]`, `reader-live-seal-layer`; test `sounding_seal_toggles_playback`.

## Progress log

- **2026-12-03** — Round opened; three candidate seals drawn and rendered via the draw-icons sheet.
  Picked the soft-wash + rim seal (clearest as a control, quietest on the page).
- **2026-12-03** — Pure plan helper written test-first (RED → GREEN).
- **2026-12-03** — Seal, tokens, divider, verse gutter and wiring in place. `assembleDebug` green.
- **2026-12-03** — Full suite: 703 tests, only the 2 pre-existing `QuranContentPacksTest`
  Maleki-bundled failures. Screenshots inspected light/dark/fa/en: the seal reads as a control in
  both themes, the verse gutter stays centred, the rule keeps its khatam→label→seal→boteh order.
- **2026-12-03** — DESIGN.md and the D-table synced.
- **2026-12-03** — Round continued (D71–D72): pause glyph + fade, live wave/progress on the **seal
  border only** (frames stay quiet), and the single translations frame. `assembleDebug` green; `ReaderScreenshotTest` green incl. the new
  captures; inspected light/dark. Docs (DESIGN.md §9.5/§10.1, this plan) synced.
- **2026-12-03** — Owner feedback round 2: fill now follows the wavy path (no spill), the live ink is
  theme-aware (lighter pair), and progress is read ~60×/s for a gliding dot. Also suppressed the
  dock mini-player for ad-hoc seal/selection plays (presets/surah runs clear it). `assembleDebug` +
  `ReaderScreenshotTest` + the download/reader tests green; re-inspected light/dark.
- **2026-12-03** — Owner correction: the wave belongs on the **play icon's border**, not the whole
  verse/translation frame. Moved the ripple, played arc and dot from a frame composable onto
  `ReaderPlayControl`'s own rim (tokens `playSealLiveRing/WaveAmplitude/WaveLength/Dot`); the two
  frames are quiet jadval again. `ReaderFrame.kt` removed. Re-captured `reader-live-seal*` and
  inspected light/dark; `assembleDebug` + `ReaderScreenshotTest` + the seal interaction tests green.
- **2026-12-03** — Progress made truly smooth: the ~60×/s samples ease toward the engine's clock
  (`delay(16)` loop, snap on a backward repeat/seek) so a stepping position cannot make the dot
  stutter — `withFrameNanos` was rejected because it keeps Compose from ever going idle in tests.
  Full suite 706 tests, only the 2 pre-existing `QuranContentPacksTest` failures; captures
  `reader-live-seal*` re-inspected light/dark (dark ink is the lighter mint pair, pause bars legible).
- **2026-12-03** — Downloads admission (plan 08 follow-up): an already-complete span disables the
  action and says «دریافت شد · نیازی به دانلود دوباره نیست» (`downloads_action_done`);
  `DownloadsScreenshotTest.voice_sheet_all_downloaded_admits_it` captures it.

- **2026-12-03** — Owner round 3: frames' radii were out of sync (Arabic `lg`, layers `xs`) — both
  are now `radius.lg`. Multi-select playback is removed: `VerseSelection` is a single element,
  `SelectionPlan`/`playbackPlan`/`playSelection`/`playAyah` are gone, and the floating box lists
  every saved preset (tap = play that preset from the selected verse). The seal still plays exactly
  its element via `onPlayElement`; presets started from the box reopen the dock mini-player.
  `assembleDebug` + `VerseSelectionTest` + `ReaderScreenshotTest` green; `reader-shell*` re-inspected.
- **2026-12-04** — Owner round 4 (second pass). The seal's wave no longer sticks in loading
  (D71 refined): a preset cue's recitation/guya audio reports the engine's real fraction; only gaps
  and text-only TTS sweep. A text-only cue now clears the engine before speaking. The floating box
  gained a **default** pill and every preset pill now also applies that preset's layout (D73).
  `assembleDebug` + `ReaderScreenshotTest` green; `reader-selected-verse` inspected.
