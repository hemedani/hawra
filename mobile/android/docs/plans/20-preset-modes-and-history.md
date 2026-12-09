# Plan 20 — two kinds of pattern, and a history that remembers its sound

**Status:** implemented and green — `assembleDebug` + `testDebugUnitTest` pass (**807 tests, 0
failures, 0 skipped**); **awaiting the owner's on-device pass** (the ruler on a real thumb, and a
manual session across a backgrounding). Backend half is **plan only**:
[`back/docs/plans/05-preset-modes-and-history.md`](../../../../back/docs/plans/05-preset-modes-and-history.md)
(`BD1`–`BD12`).

Round 11 (the eleventh owner round, after the player-motion round 10). Two requests, one subject:
*the pattern is the unit of recitation, and history is the record of a pattern being used.*
**Round 12** reworked the manual affordance after the owner's first on-device look — see D120.

1. **A preset can be manual.** Today a preset is only automatic: an ordered recipe (verse →
   translation → pause) that runs to a stop point. A **manual** preset is a name and a description;
   the reader recites at their own pace and **says where they got to** with a seal on the reading
   surface, which is what creates the history item.
2. **A history item is a session, not a position.** It must remember the ambient bed, its level, the
   volume, the enhancer curve and — most importantly — **which pattern** it belongs to, so it can be
   resumed or used as the basis of a new sitting. History is **segmented by pattern**.

## Decisions

| ID | Decision | Why | Cost / risk |
|---|---|---|---|
| D111 | **A preset has a stored `PresetMode` (`AUTOMATIC` / `MANUAL`)** — a column, a wire field and a `Preset` property. It is **never** inferred from `steps.isEmpty()`. `edited(mode=)`/`sanitized(mode=)` keep the mode through a rename or a clamp, and `isPlayable` is `mode.isManual \|\| playableSteps.isNotEmpty()`. | The brief's two modes are two *kinds of pattern*, and a manual one legitimately has no steps. Inferring the mode would mean "I haven't added a step yet" reads as "this is a manual session", and deleting a recipe's last step would silently rewrite its kind. Storing it also makes an old server payload (no `mode`) degrade to automatic, which is the only safe default. | A schema bump (Room v4) and a wire field the backend does not yet know — see plan 05. Switching modes keeps the stored steps, so exploring is non-destructive. |
| D112 | **A manual preset is a *session*, not a run: opening one loads the pattern but does not start playing.** `onStartManualPreset` starts the sitting, loads a one-ayah recipe at the selected verse and leaves the transport to the reader. | The reader is the clock in manual mode. Autoplaying would make the app the reciter, which is the opposite of the request — but the app still needs a position to mark, which is exactly what a loaded, paused sitting is. Reusing `PresetSequenceBuilder` with a one-ayah recipe means the voice, gaps, ambience and sitting events all work unchanged. | One more state flag (`manualPresetActive`) threaded through the reader; the seal is the only new affordance. |
| D113 | **The seal is a real control on the physical left edge** (`MarkSeal`, 64 dp accent disc, drawn `recite` mark, press-scale, `LongPress` haptic, `testTag reader_mark_seal`), mounted **only** while a manual session is open, in both locales. | The brief says "left side of the screen" and means a place a thumb goes, not a centre overlay or a dock action. Left is *physical*: the reading surface is RTL but the hand is not, and the box already owns the top-centre. It exists only during a manual session because an automatic run needs no seal — its own end is the statement. | A second interactive element on a page whose rule is "one control". Justified: the seal is not on the paper, it is at the rim, and it is the round's whole point. |
| D114 | **A mark *closes* the sitting at the marked verse and immediately opens the next one there.** `PresetSittingTracker.mark` sets the end of the range (not a widening), `markedManually = true`, and finalizes as `completed`; `reopen` inherits pattern, voice, sound, speed and place with zeroed counters. | "Read up to this point" is a statement about an interval that **ended**, so the row must end at the mark, or history would keep growing a row the reader has already declared finished. And the next stretch has to be recorded somewhere or continued recitation vanishes from history. | Two rows per mark instead of one; the tail is deleted if it never became anything (D119). A mark *behind* the sitting's start keeps the range it had (it would describe an empty stretch) but is still recorded. |
| D115 | **The sound is a snapshot: `PlaybackConditions`** (bed id, level, volume, enhancer enabled + three gains), captured at the moment the session opens and stored as seven columns. Level 0 ⇒ `ambientTone = "none"`; an unknown bed degrades to `"none"` with level 0. | A row that remembers only *where* the reader stopped is half a memory: the same verse with the rain and the bass removed is a different session. Flat fields because the device, the wire and the database all want them flat, and a JSON blob would make "which sessions were heard with rain" unqueryable. The level-zero rule is Pejvak's, and it is right: the picker keeps the last bed id while the slider sits at zero, and recording that id would claim rain was playing in silence. | Seven columns, and a rule the UI must not break: conditions are captured **once**, at open — never re-read at finalize, which would record the sound at the end instead of the sound that was heard. |
| D116 | **History is segmented by pattern**, not by mode and not by day alone. The rail is a `GlassSegments`-style *choice* (filled accent for the active one), one segment per pattern **that has history** (newest-used first, with its mode mark and row count), led by «همه». A live preset's current name wins over the snapshot; a deleted preset keeps its snapshot name; a segment that loses its last row falls back to «همه». | The brief asks for segmentation "based on the available recitation patterns" — *available* meaning the ones with something to show. A filter that answers "nothing" is a dead end, and a segment for an unused preset would be exactly that. Plain reading appears only under «همه» because it has no pattern to belong to. | The state is a merge of two streams (pattern sittings + plain reading), so the ViewModel owns one `combine` of three flows (rows, presets, UI controls) — a 4-flow combine with mutable `selected`/`detail` outside the flow was tried and produced a segment that could point at nothing. |
| D117 | **Resume restores the sound and lands on the *verse*.** The detail sheet's resume applies the snapshot through `AudioEffectsRepository`/`SettingsRepository` (volume, bed + level, enhancer, reciter, speed), activates the layout preset **for automatic patterns only**, and navigates with `reader?page=…&surah=…&ayah=…`. | "Resume the session" that restores only the page is a different session. A manual pattern has no layers, so activating it as the layout would blank the translations — it is offered where it belongs, the selection box. The nav route gained two optional args (`-1` = absent) because the reader could previously only be told a page index; `ReaderUiState.focusVerse` then scrolls to the verse once the content is ready. | The old row is never mutated — resume is a **new** sitting, the same rule that keeps play/pause from creating rows. A `-1` default is how "absent" survives a typed nav argument. |
| D118 | **Each mode has its own drawn mark**: `presetAuto` (alias of the existing `preset` mark) and the new **`recite`** — a two-segment check landing on a filled khatam seal. It appears on the selection-box pill, the preset card, the history segment, the history row and the detail sheet. | "Each preset should have its own distinct icon so they can be easily differentiated." A text badge is not an icon, and at 13 dp the difference has to survive without reading. The pair also states the difference correctly: one mark means *a recipe runs itself*, the other *the reader recites and marks the point*. | One more drawn glyph in the family (`ICONS.md`), pinned by `IconCatalogTest`. |
| D119 | **A manual tail that never became anything is deleted, not archived.** `isEmptyTail` = manual, not marked, no ayah/step completed, `< 3 s`, and the range never moved; `finish` deletes it via `deleteOpen`. | A mark opens the next row immediately so events have somewhere to land. If the reader leaves without marking again and nothing played, that row describes nothing — showing it would put "0 seconds" rows in history, which reads as a bug. Scoped to manual: an untouched *automatic* row is still history, because the reader did start that pattern. | A 3-second floor; a deleted row is a real local delete, so it must also be deleted server-side (plan 05, `presetSession/delete`). |
| D120 | **The manual affordance is a *ruler*, not a seal, and a manual session owns a sitting rather than a run.** `MarkSeal` (D113) is retired. `ReadUpToBar`: a **1 px rule** held at the vertical middle of the screen, a **glass tab** (`FrostedSurface`, `recite` mark, «تا اینجا خواندم») at the **physical right edge**, and a glass **close** button beside it. The target is the verse the rule is **crossing** — never the sounding one. The session is a separate `manualPreset` field; `activePreset` is strictly an automatic run, so play/pause/stop/a verse tap cannot end it. Only the close button (or choosing another pattern) does. | Three owner findings, one cause: the round-11 seal was an **opaque disc** (it read as a piece of another app over scripture), it was **on the left** (the owner wants the right, with the line pointing inward at the page), and — the real bug — it **vanished the moment a verse's play seal was tapped**, because `onPlayElement` had to call `onExitPreset()` to hand the engine over: the manual session *was* a loaded run, so a play tap tore it down. A control that disappears when the reader listens to a verse cannot be used to say where they got to. Modelling the session as a sitting removes the conflict entirely; a fixed rule plus "the verse it crosses" also removes the last inference from the design — the mark is a position, not a playback fact. | `MarkSeal.kt` deleted, `ReadUpToBar.kt` added; `ReaderViewModel` gained `manualPreset` + `onCloseManualPreset` and lost the loaded sequence, the sounding-verse preference and the `manualPresetActive` clears in `stopPlayback`/`onFinished`. `mark` now bills the **wall clock** into `activeSec` (nothing ever plays, so the running-gap rule filed every manual row as «۰ ثانیه»). The rule's length needs the tab's measured width, so it is drawn one frame after first composition (the bar animates in, so it is invisible). |

## Tasks

- [x] **0.** Baseline: `assembleDebug` + `testDebugUnitTest` green on the plan-19 tree.
- [x] **1.** Domain: `PresetMode` + `Preset.mode`/`edited`/`sanitized`/`isPlayable` (D111);
  `PlaybackConditions` (D115); `PresetSittingTracker.mark`/`reopen`/`isEmptyTail` (D114/D119);
  `PresetSequenceBuilder`'s manual one-ayah recipe (D112).
- [x] **2.** Storage: Room **v4** — `presets.mode`, and on `preset_sessions`: `mode`, `reciterName`,
  the seven sound columns, `completed`, `markedManually`; `MIGRATION_3_4` as additive `ALTER TABLE …
  DEFAULT` with the old-row defaults (`'automatic'`, `'none'`, `0`, `100`, `0`); DAO `finalizeMarked`,
  `deleteOpen`, `delete`; `readingSessionDao.delete`. Schema `4.json` generated.
- [x] **3.** Repositories: `PresetSittingRepository.start(… reciterName, conditions)` /
  `markReadUpTo` (mark → finalize → reopen → sync) / `finish` deleting an empty manual tail /
  `delete`; `PresetRepository.create(… mode)`; entity↔domain mapping for every new column.
- [x] **4.** Wire: `PresetDto.mode`; `PresetSittingDto` + codec + `PresetSync` carrying the mode, the
  seven conditions and `completed`/`markedManually` (backend plan 05 makes the server agree).
- [x] **5.** Editor: description field, `GlassSegments` mode chooser, manual hint replacing the step
  list, `canSave` = name for manual / a playable step for automatic, `MAX_DESCRIPTION = 200`; the
  presets list leads each card with its mode mark and shows a manual card's description with **no
  coverage block**; the reader's layout sheet filters manual patterns out.
- [x] **6.** Reader: `SelectionActionBox` pills carry `mode` and the mode mark, manual taps open a
  session instead of setting the layout; `MarkSeal` on the physical left edge, visible only while a
  manual session is open, with a bounded stamp flash driven by `markCount`; `onMarkReadUpTo` prefers
  the sounding verse.
- [x] **7.** History: `HistoryViewModel` rewritten around `HistoryKind`/`HistorySegment`/`HistoryRow`
  (+ `HistoryDay`), merging sittings and plain reading; `HistoryScreen` rewritten with the segment
  rail, the outcome-ruled row and the `Fact`-based detail sheet; resume/replay/delete wired.
- [x] **8.** Navigation: `Routes.READER` carries optional `surah`/`ayah`; `ReaderUiState.focusVerse`
  scrolls to the verse; `HistoryScreen(onOpenReader = …)` navigates a new sitting (D117).
- [x] **9.** Strings: both `values/` and `values-en/` — editor mode + description + manual hint,
  mode names, seal action/done/hint, segment labels, row statuses, every detail-sheet fact, ambience
  off / enhancer off / no-conditions, enhancer band names.
- [x] **10.** Tests: `PresetSittingTest` +7 (mode/sound on a manual sitting, the seal closing at the
  mark, a mark behind the start, a seal on a closed row, `reopen` inheritance, empty-tail rules);
  new `PlaybackConditionsTest` +6 (level 0 ⇒ none, live bed, flat curve, unknown bed, round trip,
  wire defaults); `PresetSequenceTest` +2 (the manual one-ayah recipe ignores stored steps, manual
  without steps is playable); `HistoryScreenshotTest` rewritten to the new state (segment rail with
  both modes, a manual row with sound, a plain reading row) × light/dark × fa/en.
- [x] **11.** Docs: `DESIGN.md` §7 (`recite`), §9.5 (selection box modes + `MarkSeal`), §10.3
  (History rewritten), §10.6 (the mode chooser, the layout-sheet rule); `ICONS.md` (`recite`);
  `AGENTS.md` (three new non-negotiables); `summary.md` (§2, §8, the pitfalls, the file map);
  this plan + `docs/prompts/20-*`; backend plan 05 + prompt 05.
- [x] **12.** Round 12 (D120): `ReadUpToBar` replaces `MarkSeal` — glass tab + close at the physical
  right edge, page-ink rule at the vertical middle, `verseAtRule` hit-test on the lazy list; the
  manual session becomes `manualPreset` (no run, no sequence, engine left alone) with
  `onCloseManualPreset`; `onMarkReadUpTo` takes the rule's verse; `mark` bills the wall clock;
  strings (`reader_mark_action` = «تا اینجا خواندم» / "Read up to here", `reader_mark_close`);
  three reader captures (`reader-manual-rule-{light,dark,en}.png`).

## Progress log

- **2026-12-09** — Recon + decisions. The two requests are one design: the pattern is the unit, and a
  history item is a pattern being used. Read Pejvak's history management for the *shape* of the
  record (a conditions snapshot, grouping by what produced a row, a fact-labelled detail sheet) and
  adopted its level-zero rule for the ambient bed; rejected its tombstone delete (rows here are
  device-owned and never shared) and its per-track queues (out of scope).
- **2026-12-09** — Tasks 1–5. `PresetMode` stored, never inferred; a manual pattern plays a plain
  one-ayah recipe so the existing cue machinery is reused unchanged; Room v4 with eleven additive
  columns and explicit old-row defaults; `PlaybackConditions.capture` maps level 0 to `"none"`.
- **2026-12-09** — Tasks 6–8. The seal marks *and closes*: a mark finalizes the row at the verse and
  reopens the next one there, so the reader's continued recitation is not lost; an untouched tail is
  deleted on exit rather than shown as a 0-second row. History merges sittings and plain reading, and
  the segment rail is derived from the rows that exist. Two compile breaks caught and fixed
  (`PresetMode` import missing in `ReaderScreen`/`ReaderViewModel`; `ALL_SEGMENT` referenced from a
  data-class default while living in the ViewModel's companion — moved to a top-level `const`).
  `HistoryViewModel`'s first draft mixed a 3-arg `combine` with a separate `Triple` pipeline and kept
  `selected`/`detail` as mutable fields outside the flow; rewritten as one `combine(rows, presets,
  controls)` with a private `Controls` value, which also made the segment fallback deterministic.
- **2026-12-09** — Task 8 navigation. `Routes.READER` gained `surah`/`ayah` (default `-1` = absent)
  and `ReaderUiState.focusVerse` scrolls to the verse after the content loads, so a resume lands on
  the line the row is about rather than on its page. `HomeViewModel` had imported `toSummary` from
  the old history file; the mapper now lives at the data edge
  (`data/local/ReadingSessionSummary.kt`) where an entity→domain mapping belongs.
- **2026-12-09** — Tasks 9–10. Strings in both locales; the screenshot test rewritten to seed what
  the screen now actually receives (a rail with both modes, a manual row carrying a rain bed at level
  40 / volume 80 / +3 dB bass, a plain reading row with no conditions). Captures inspected:
  `history-light-fa` and `history-dark-en` show the filled «همه» pill, the `presetAuto`/`recite`
  marks at 13 dp, the accent outcome rule, and every fact legible on glass.
  **Verified:** `assembleDebug` green; `testDebugUnitTest` **804 tests, 0 failures, 0 errors, 0
  skipped** (789 before this round + 15 new).
- **2026-12-09** — Task 11. Decision ids renumbered **D111–D119**: the round had been written as
  D102–D110, which plan 19 already owns (its zen/morph decisions), so every reference in code and
  docs was renumbered rather than left to collide. Backend plan 05 authored from the *shipped* client
  (`PresetWire.kt`, `PresetSync.kt`, `MIGRATION_3_4`) so the two halves cannot disagree on field
  spelling; no backend code written, per the owner's standing instruction.
- **2026-12-09** — Round 12 (owner's first on-device look, three findings, decision **D120**).
  (1) The seal was opaque and read as foreign chrome → `FrostedSurface` for both the tab and the
  close button. (2) The owner wanted it on the **right**, with a **1 px rule** pointing at the page
  and the mark taken from the **verse under the line**, not from playback. (3) The real bug: tapping a
  verse's play seal made the whole control vanish. Root cause was architectural — a manual pattern was
  modelled as a *loaded run*, so `onPlayElement` had to `onExitPreset()` before handing the engine over.
  The session is now a `manualPreset` (sitting + place) and `activePreset` is only ever an automatic
  run, so playback cannot end it; the close button is the only exit. Along the way: `mark` now bills
  the wall clock into `activeSec` (a manual row was being filed as «۰ ثانیه»), and the rule is drawn
  from page ink (`quran.hairline` → `quran.accent`) because a white chrome hairline is invisible on
  parchment. Captures inspected: `reader-manual-rule-{light,dark,en}` — the rule meets the tab, the
  close sits on the outer edge, the label fits in both locales.
  **Verified:** `assembleDebug` green; `testDebugUnitTest` **807 tests, 0 failures, 0 errors, 0
  skipped** (804 + 3 captures).

**Done** pending the owner's on-device pass — the ruler under a real thumb, a manual session across
backgrounding, and the history rail with a real (non-seeded) database.

## Open questions for the owner

1. **A mark behind the start.** Marking a verse *before* the sitting's opening verse keeps the row's
   range and records the mark (it would otherwise describe an empty stretch). With the ruler this is
   easier to hit than it was with the seal — the line can sit on any verse, and the session may have
   opened below it. If the owner would rather the row move backwards (re-anchor its `from`), the
   range rule in `PresetSittingTracker.mark` is the single place.
2. **The tab's ink.** The label is `glass.text` (white) on the frosted tab, which is what the header,
   the dock and the selection box do — but over the light page the pane is a light sage, so the
   contrast is low (~1.7:1). Switching the tab to `quran.letter` would fix it and make the control
   read as a page annotation; it would also make it the only chrome element that does not use the
   chrome ink. Owner's call.
3. **Replay.** The detail sheet offers «از ابتدا» (replay from the row's opening verse) for every
   row. For a plain reading row it is a plain page open — fine, but worth confirming it should exist
   there at all.
4. **A history delete is local-only until the backend catches up.** `presetSession/delete` is planned
   (plan 05, BD8) and not implemented, so removing a row that was already synced leaves the server's
   copy behind. That is harmless *today* only because nothing pulls preset history down yet
   (`HistoryViewModel` reads the two local DAOs; server-side history restore is still on the "not yet"
   list in `docs/summary.md`). When that restore lands, the delete act must land first — otherwise a
   deleted row comes back on the next fetch.
