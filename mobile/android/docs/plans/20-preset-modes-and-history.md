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
| D121 | **History is written by a *finished pattern*, and by nothing else.** Three rules, one decision: (a) **browsing is not history** — the History screen reads pattern sittings only; a page turn no longer writes a row at all, because the reading ledger is a *visit* (one session per visit, widening across pages) that feeds the home statistics and "continue reading", never the list; (b) **an automatic row needs its whole cycle** — `finish(completed = false)` **deletes** the sitting instead of archiving it, so a half-played recipe leaves no trace; (c) **a manual row needs one full verse behind the rule** — the screen hands over the verse *before* the one the line crosses, and `mark` refuses a target before the session's opening verse, so "select the pattern and tap immediately" files nothing. A successful mark also **ends the session**: the bar stays just long enough to show «ثبت شد» / "Saved", then leaves. "Continue from here" now carries the **pattern** in the route (`reader?…&preset=`), so resuming starts the recitation — playing for an automatic pattern, a session plus its bar for a manual one — instead of merely opening the page. | The owner's report was precise: *"we are currently generating too many unnecessary history items! For instance, a history item is currently created every time the Quran page is opened"*, plus the two completion rules and *"the button itself should disappear, as the reading session has concluded"*. Every one of them is the same principle: a history item is evidence that a recitation happened, and only a completed unit (a full recipe, or a marked stretch with something behind it) is that evidence. A page open is evidence of browsing. | `HistoryKind`/`readingClientId` are gone from the row model; `PresetSittingTracker` lost `reopen`, `isEmptyTail` and `MIN_TAIL_SEC` (a mark no longer reopens a tail, and an unfinished sitting is deleted outright); `mark` returns `PresetSitting?` so "refused" is expressible; `PresetSessionDao.observeHistory` filters `completed = 1` as a guard against older rows and recovered (abandoned) sittings; `ReadingSessionRepository` keeps one open session per visit (`onPageVisible` no longer closes on a page change) so the ledger stops writing a row per page; `Routes.reader` gained `preset` and `ReaderViewModel.resumePattern` is the single path the selection box, the dock and a history resume share. |

| D122 | **Every teardown names its own row.** `PresetSittingRepository.finish(completed, clientId)` takes the id as a **required** argument; a mismatch is a no-op. There is no longer any way to close "whatever is open". Replacing a pattern closes the old row *by name* inside the same suspend sequence that `start`s the new one, and the reader screen keeps `runSittingId`/`manualSittingId` as the only source of a name. | The owner reported the bar vanishing **once**, without a tap, and no entry in history — a one-in-N race, which is exactly what "close whatever is open" produces. `onExitPreset` (the engine hand-over when a translation one-shot is armed) still ended the manual session, and *every* teardown is asynchronous, so a close decided for row A could run after row B had opened and delete B — the bar's flag went with the session, and the marked history with the row. Naming the row removes the class of bug instead of the instance: a stale close now finds nothing to close. | `finish`'s `clientId` lost its `null` default, so the compiler lists every teardown; `ReaderViewModel` gained `manualSittingId`, `closeOpenSittings()` and named closes in `stopPlayback`/`onCloseManualPreset`/`onCleared`/`onFinished`; `forgetManualSession` deliberately **keeps** the id so the caller can name it. Pinned by `PresetSittingRepositoryTest.a_stale_teardown_cannot_close_the_row_that_replaced_it`. |
| D123 | **The selection box asks one question and closes on the answer.** Choosing a preset — automatic, manual or the bare default — **dismisses the box**. Its first control is a **close** button at the *beginning* of the row (the right edge in RTL, the left in LTR), separated from the pills by a hairline; the trailing **download** bubble is gone. | Two owner notes: *"I would like this window to close automatically once a preset is selected"* and *"remove the redundant button at the end of this window and add a 'Close' button at the beginning instead."* A row that survives the choice invites a second tap on a pattern that is already running, and it covers the verse just chosen. Download was never a property of the selection: it is a **page** task, it already lives in the player sheet (`downloadCurrentPage`), and at the end of this row it read as one more thing to do with *this verse*. | `SelectionActionBox(presets, onClose)` — the `actions` list and the `SelectionAction` type are deleted, `ReaderScreen` lost its `onDownloadPage` parameter and clears `selection` after every preset tap. Pinned by `choosing_a_preset_closes_the_box`, `the_close_button_dismisses_the_box_without_playing` and `the_box_offers_no_download_bubble`. |
| D124 | **A manual pattern carries the same components as an automatic one — a page arrangement and a voice — and differs only in behaviour.** Its arrangement **is** its ordered `translation`/`tafsir` steps (`Preset.arrangement`, `PresetStep.arrangesPage`): the same list `PageLayout.fromPreset` projects into panes and `PresetSequenceBuilder` deliberately ignores. Its `reciterKey` becomes the **session's voice**: opening the session applies it to the reader's selected voice (a juz-only voice is refused, since it cannot start at an arbitrary verse), so the reader's own play taps sound in it and the dock says whose voice it is. Opening a session also applies the arrangement as the page layout, the same way an automatic pattern's is applied — skipped when the pattern arranges nothing, which would otherwise blank the page. | The owner's correction: *"It was a mistake to limit manual presets to just a name and description; let's include the reciter and translation settings as well… presets can be either automatic or manual; while they share most of the same components, their playback behavior differs."* One representation follows from the code that already exists: a preset's panes have only ever been its text steps, and the manual builder already ignores steps on purpose. A separate `layers` field would have been a second source of truth that disagrees with itself for every automatic pattern, whose arrangement *is* its recipe. | No schema change and no wire change: `steps` + `reciterKey` + `mode` already travel (backend plan 06). Editor: a shared **voice** row (new for both modes — `Preset.reciterKey` had no UI at all) and, in manual mode, an **arrangement** list with order arrows instead of the recipe list (no repeat, no gap, no silence, no ayah — the owner's "silence isn't needed"). `PresetEditorUiState` gained `reciterKey`, `arrangementIndices`, `withLayer`, `movedLayer` (pure, so the reordering is testable without Hilt). The layout sheet now lists manual patterns **that arrange something**; history resume applies the arrangement for both modes. |
| D125 | **The install defaults are the owner's four choices, and the shipped presets are the same story in both modes.**A fresh install opens **dark**, with the **forest** ambient bed (`tone_forest` = «جنگل», i.e. the jungle bed) at **25 %**, **Ansarian + Maleki** on the page (the dual layout), and the catalogue's `defaultReciter` — **Shakernejad** — as the voice. The seed set is three Persian presets: `dual` (automatic, Shakernejad → Ansarian → Maleki, **the default**), `manual` (the same voice and the same two panes, recited by the reader), and `single` (verse → Ansarian). Both Shakernejad presets **pin** `reciterKey = "shakernejad"` instead of inheriting the selection. | The owner listed them as defaults: *"the default ambient sound should be the jungle sounds… the default recitation should be the Hamed Shakernejad… the default translations for Persian language should be Ansarian translations… the default theme should be the dark theme"*, then *"one auto preset with Shakernejad -> Ansarian Translations -> Maleki Translations, and one manual preset"* with the same chain. Three of the four were already true and are now **pinned by a test** rather than assumed; the two that were not are the bed (it defaulted to the generated `room` tone, and the level defaulted to **0** — a default bed nobody can hear) and the manual preset (there was none). Pinning the voice on the presets keeps "the default reciter" and "what the default presets use" from drifting apart, and is only safe because he is published **verse by verse** (round 17). | `AmbientTone.DEFAULT_TONE_ID` → `forest`, new `DEFAULT_TONE_LEVEL = 25` (under `TONE_PICK_LEVEL` so a deliberate pick still reads as an increase); `SettingsRepository.audioEffects` maps an absent level to it, and `AudioEffectsState`'s own default follows so the pre-load state cannot contradict the stored one. `BuiltInPresets` gained `MANUAL_CLIENT_ID`/`DEFAULT_RECITER_KEY` and the `manual` preset, and `all` is `[dual, manual, single]`. `ThemeMode.DEFAULT` was already `DARK` and `recitationSettings.reciterKey` already `null` (⇒ catalogue default) — both now asserted in `SettingsRepositoryTest.a_fresh_install_opens_on_the_owner_defaults`. |
| D126 | **A changed install default must be carried forward by a one-shot migration, because `allowBackup` restores the old value.** `SettingsRepository.applyAmbientDefaultsMigration()` runs once per `AMBIENT_DEFAULTS_VERSION` and writes `DEFAULT_TONE_ID` + `DEFAULT_TONE_LEVEL` **only when the reader has never touched the ambient controls** (`ambientChosenKey`, set by both setters). It is invoked from `AudioEffectsRepository.load()` — the one first read of the session. | The owner reinstalled the app and still heard the old bed: *"I uninstall and delete all data of the hawraa app from my phone and install it again, but the ambiance default sound is still Ocean (maybe Room or Wind)."* The cause is not the default — it is that `android:allowBackup="true"` with no `dataExtractionRules` makes Auto Backup **restore** `files/datastore/hawraa_settings.preferences_pb` on reinstall, so the old `ambient_tone_id` comes back and the new default never applies. Android's backup rules are **file-level**, so one key cannot be excluded without losing the reader's language, font size and layout choice; carrying the default forward is the only option that keeps both. | The migration moves the **level** with the bed (a restored `0` would make the new default silent and look like a second bug), never overwrites a bed chosen *from this build onward*, and is a no-op after the first run. **The honest limit:** a file written before this build has no `ambientChosenKey`, so an old choice and an old default are indistinguishable — such a device is reset to the new default **once**. That is the price of the owner's requirement, and it is the right trade for a bed that ships as a product default. Pinned by `a_restored_file_with_the_old_default_moves_to_the_new_bed`, `the_migration_never_overrides_a_choice` and `the_migration_runs_once`, all of which seed the DataStore directly rather than through the setters (the setters are what set the choice flag). |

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
- **2026-12-09** — Round 13 (owner: *"we are currently generating too many unnecessary history
  items"*, decision **D121**). Four changes:
  1. **Browsing is not history.** `HistoryViewModel` reads `preset_sessions` only; the reading ledger
     (today's minutes, streak, "continue reading") stays for the home card but is no longer a source
     of history rows. The row model lost `HistoryKind` and `readingClientId`.
  2. **One session per visit, not per page.** `onPageVisible` no longer closes the open session when
     the page changes — that finalize was what wrote a row per page turn. `onReadingActivity` and
     the preset's playback progress no longer require the session to have opened on *that* page.
  3. **Only a finished pattern is a row.** `PresetSittingRepository.finish(completed = false)` now
     **deletes** the sitting (`isEmptyTail`/`MIN_TAIL_SEC`/`reopen` deleted); a manual `mark` refuses
     a target before the session's start (`mark` returns `PresetSitting?`) and the screen hands it the
     verse *before* the rule, so one full verse must be behind it; `observeHistory` also filters
     `completed = 1`.
  4. **A mark ends the session**, and **continue resumes the pattern.** The bar holds for
     `MARK_HOLD_MS` (1.6 s) showing «ثبت شد» / "Saved", then leaves; `Routes.reader` carries
     `preset=…`, and `ReaderViewModel.resumePattern` starts it — playing for an automatic pattern, a
     session (and its bar) for a manual one. `onPlayPreset` now reads the preset from the repository
     instead of the UI projection, so a route-driven resume cannot race the list.
  Also fixed while capturing: the History screen printed Persian digits in the English UI
  (`durationLabel`/pages/streak were hard-coded to `toPersianDigits`); both locales now use their own
  digits. Captures re-inspected: `history-{light,dark}-{fa,en}` show pattern rows only, correct
  numerals, the rail and the summary card intact.
  **Verified:** `assembleDebug` green; `testDebugUnitTest` **805 tests, 0 failures, 0 errors, 0
  skipped** (807 − 4 removed tracker tests for `reopen`/`isEmptyTail` + 2 new mark-gate tests).
- **2026-12-09** — Round 14 (owner: the bar vanished **once** without a tap and filed no history;
  the box should close on choice and swap its trailing download for a leading close; decisions
  **D122**/**D123**).
  1. **The disappearing bar was a real race, not a one-off.** `onPlayElement` hands the engine over
     when a translation one-shot is armed, and that path called `onExitPreset()` — which still ended
     the manual session (round 12 fixed the *run* teardown but left this call in place). Worse, the
     teardown it launched was **unnamed**: `finish` closed "whatever is open", so a close decided
     for the old row could delete the row the reader had opened since. `finish` now *requires* the
     id, `onExitPreset` touches no manual state at all, and every teardown (`stopPlayback`,
     `onFinished`, `onCloseManualPreset`, `onCleared`, pattern replacement via `closeOpenSittings()`)
     names its row. `manualSittingId` is the manual counterpart of `runSittingId`.
  2. **The box closes on the answer** and leads with a close button; the download bubble is gone
     (it is a page task, and the player sheet still owns it). Captures inspected:
     `reader-shell-{light,dark}` and the new `reader-shell-selection-en` — the close sits at the
     start edge in both locales, the hairline separates it from the pills, nothing clips.
  3. **New tests.** `PresetSittingRepositoryTest` (5, against the real Room schema): a stale
     teardown cannot close the row that replaced it, an abandoned sitting is deleted not archived, a
     marked manual sitting is the only manual history (and is billed by wall clock), a mark behind
     the opening verse is refused, a completed automatic run is history. Plus 3 Compose tests on the
     box and 2 new captures (`reader-shell-selection-en` proves the close sits at the start edge in
     LTR too).
  **Verified:** `assembleDebug` green; `testDebugUnitTest` **814 tests, 0 failures, 0 errors, 0
  skipped** (805 + 5 repository + 3 box tests + 1 capture).
- **2026-12-09** — Round 15 (owner: *"it was a mistake to limit manual presets to just a name and
  description"*; decision **D124**).
  1. **A manual pattern is an arrangement + a voice, not a name.** Its arrangement is its ordered
     text steps — the field the code already had, read through one new predicate
     (`PresetStep.arrangesPage`) so the automatic recipe and the manual arrangement are literally the
     same list, projected by the same function. `Preset.arrangement` / `hasArrangement` /
     `layerCount` name it; `PageLayout.fromPreset` now reads `arrangement` instead of
     `playableSteps` (same result for a recipe, and the honest input for a manual pattern).
  2. **Editor.** The voice row is new for *both* modes — `Preset.reciterKey` existed but nothing ever
     set it, so an automatic pattern could only pin a voice per step. Manual mode swaps the recipe
     list for an arrangement list: panes only, with ↑/↓ and remove, chips for which translation, and
     **no** repeat, gap, silence or ayah control. A pattern switched from automatic keeps its recipe
     steps (D111) and the editor leaves them anchored while panes reorder around them.
  3. **Reader.** Opening a manual session applies the pinned voice to the reader's selected voice and
     the arrangement to the page layout, and records the voice on the sitting so "continue from here"
     restores it. The layout sheet now lists manual patterns that arrange something; history resume
     applies the arrangement for both modes.
  4. **Backend.** No code needed: `steps` + `reciterKey` + `mode` already round-trip. Written up as
     plan **06** + prompt 06 with the invariant (BD16–BD21) and an audit list, because the only way
     this breaks is a silent normalisation server-side.
  **Verified:** `assembleDebug` green; `testDebugUnitTest` **824 tests, 0 failures, 0 errors, 0
  skipped** (814 + 3 projection tests + 5 arrangement-editor tests + 2 editor captures). Captures
  inspected: `preset-editor-manual-fa`, `preset-editor-manual-en` — voice row, order arrows, pane
  chips and the add chips read as one form with the automatic editor.

**Done** pending the owner's on-device pass — the ruler under a real thumb, a manual session across
backgrounding, and the history rail with a real (non-seeded) database.

- **2026-12-09** — Round 16 (owner: the four install defaults + *"at least 2 default presets for
  Persian language"*; decision **D125**).
  1. **Three of the four defaults were already true**, so they are now **asserted** instead of
     assumed: `ThemeMode.DEFAULT = DARK`; `recitationSettings.reciterKey` is `null` on a fresh
     install so the catalogue's `defaultReciter` (`shakernejad`) answers; and the dual layout puts
     Ansarian first on the page. One test —
     `SettingsRepositoryTest.a_fresh_install_opens_on_the_owner_defaults` — pins all four together,
     so a future "sensible default" change has to argue with the owner's list.
  2. **The ambient bed was the one that was not.** It defaulted to the generated `room` tone, and its
     *level* defaulted to **0**, so even a chosen bed was silent until the reader dragged the slider.
     `DEFAULT_TONE_ID` is now `forest` — the bundled deciduous-forest recording, which the picker
     labels «جنگل» and credits (`2020-04-28 deciduous forest`, Strebo7, CC BY-SA 4.0), i.e. the
     "jungle" the owner asked for with no new asset — and a new `DEFAULT_TONE_LEVEL = 25` makes it
     audible without being louder than a deliberate pick (`TONE_PICK_LEVEL = 35`).
  3. **A manual preset now ships.** `BuiltInPresets` seeds `[dual, manual, single]`: the automatic
     Shakernejad → Ansarian → Maleki (still the default and still the default *layout*), the manual
     one with the **same** voice and the **same** two panes and nothing to play, and the existing
     single-translation pattern. Both Shakernejad presets pin `reciterKey`, so the presets and the
     catalogue default cannot drift.
  4. **Verification.** `assembleDebug` green, zero warnings; `testDebugUnitTest` **829 tests, 0
     failures, 0 errors, 0 skipped** (824 + a manual-preset assertion in `BuiltInPresetsTest`, the
     manual-preset projection test, the pinned-default-voice test, the fresh-install defaults test,
     and the shipped-defaults capture). Captures inspected: `presets-defaults-fa` — the three rows
     read as one list, the longer Persian names do not clip, and the two modes are told apart by
     their marks (`presetAuto` vs `recite`).
  5. **Round 17 folded in.** The owner then asked to delete every "Shakernejad is juz-only" claim
     from the project. The false premise lived in five places (the `RecitationRepository` header, two
     `ReaderViewModel` doc comments, `RecitationModels`' granularity doc, `DownloadSizing`'s
     calibration note) plus three test fixtures that used **him** as the juz example
     (`PresetVoiceTest`, `DownloadDomainTest`, `NowPlayingScreenshotTest`). The fixtures now use a
     synthetic `juz-only` / `minshawi` voice, and `PresetVoiceTest` gained the positive case — a
     pinned per-ayah default **is** honoured. The backend docs (`plan 01` D14 + the probe
     paragraph, `AGENTS.md`'s mirror ledger and command example) and its code comments were corrected
     in the same pass; no backend logic changed.

## Open questions for the owner

1. **The tab's ink.** The label is `glass.text` (white) on the frosted tab, which is what the header,
   the dock and the selection box do — but over the light page the pane is a light sage, so the
   contrast is low (~1.7:1). Switching the tab to `quran.letter` would fix it and make the control
   read as a page annotation; it would also make it the only chrome element that does not use the
   chrome ink. Owner's call.
2. **Does "one full verse" mean the verse under the line, or the one above it?** D121 reads the rule
   as a *boundary*: the verse above the line is read, the one at the line is next, so the row ends at
   the previous verse and a mark with the line still on the opening verse is refused. If the owner
   meant "the line marks the last verse read, but at least one verse must have passed", the change is
   one line in `onMarkReadUpTo` (hand `surah`/`ayah` straight through instead of the previous verse)
   plus the gate in `PresetSittingTracker.mark`.
3. **A history delete is local-only until the backend catches up.** `presetSession/delete` is planned
   (plan 05, BD8) and not implemented, so removing a row that was already synced leaves the server's
   copy behind. That is harmless *today* only because nothing pulls preset history down yet
   (`HistoryViewModel` reads one local DAO; server-side history restore is still on the "not yet"
   list in `docs/summary.md`). When that restore lands, the delete act must land first — otherwise a
   deleted row comes back on the next fetch.
4. **The reading ledger is now invisible.** It still records a visit (one row, widening across pages)
   and still feeds the home card and "continue reading", but nothing in the UI shows it. If the owner
   wants a "reading time" figure somewhere later, that table is the source — it is no longer history
   and must not be merged back into the list.

- **2026-12-09** — Round 18 (owner: *"I uninstall and delete all data… but the ambiance default sound
  is still Ocean"*; decision **D126**).
  1. **The default was not the bug.** `DEFAULT_TONE_ID` is `forest` and the sheet's label mapping
     (`toneName`) is correct, so nothing in the code could select `ocean` spontaneously. The value on
     the phone was **restored**: `android:allowBackup="true"` with no `dataExtractionRules` means Auto
     Backup puts `files/datastore/hawraa_settings.preferences_pb` back on reinstall, and with it the
     old `ambient_tone_id`. "Uninstall and reinstall" is therefore *not* a clean install on a device
     that has backed the app up.
  2. **Fix: a one-shot migration**, not a louder default. `applyAmbientDefaultsMigration()` runs once
     per `AMBIENT_DEFAULTS_VERSION` (2), writes the new bed **and** its level when the reader has
     never touched the ambient controls (`ambientChosenKey`, set by `setAmbientTone`/`setAmbientLevel`),
     and does nothing at all otherwise. It is called from `AudioEffectsRepository.load()`, wrapped in
     `runCatching` so a migration failure cannot cost the settings read.
  3. **Why not exclude the key from backup.** Android's backup rules are file-level; excluding the
     DataStore would also throw away the reader's language, font size, theme and layout choice. A
     migration keeps the choice and moves only what was never chosen.
  4. **Verification.** `assembleDebug` green, zero warnings; `testDebugUnitTest` **832 tests, 0
     failures, 0 errors, 0 skipped** (829 + the three migration tests). The three seed the DataStore
     file directly — going through the setters would set the choice flag and test the wrong branch.
  5. **How to tell what the phone is actually playing.** The ambient sheet highlights the active bed
     and the player's control is labelled with its name, so the app can be checked without judging by
     ear — the forest recording is a deciduous forest with wind and birds in it, and it is easy to
     mistake for wind or ocean.
