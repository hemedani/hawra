# Plan 26 — Verse-of-the-day selection, new-preset modal, history detail and sync pull

> Owner request (2026-12-17):
> 1. Tapping «آیهٔ روز» on Home must open the Quran page with that verse **selected** and the
>    floating preset box above it.
> 2. The floating preset box gets a fixed **`+`** at its end that opens the new-preset modal.
> 3. The new-preset modal: an about/description note (collapsible), keyboard-safe form, **Save
>    pinned at the bottom**, the **reciter section removed completely**, and a bottom collapsible
>    note explaining how a history item is saved for automatic vs manual presets.
> 4. Presets and history must **sync with the backend**: push when online and **pull the user's
>    presets and history back** successfully.
> 5. History detail modal: show the **start and end page**, and pin the **Resume** button at the
>    bottom with the rest of the content scrolling.

**Sector:** `mobile/android/` · **Contract:** `docs/DESIGN.md` · **Predecessors:** Plan 20/22
(preset modes, history), Plan 25 (install defaults)

---

## 1. What changed

### 1.1 Verse of the day → selected verse
- `HawraaNavHost`: `Routes.READER` gains `select={0|1}`; `Routes.reader(..., select = true)` builds
  it. Home's `onOpenSelectedVerse` navigates with `select = true`.
- `ReaderViewModel`: reads `select` from `SavedStateHandle`, publishes `ReaderUiState.selectVerse`
  only when a landing verse exists.
- `ReaderScreen`: a one-shot `LaunchedEffect(items, state.selectVerse, state.focusVerse)` selects
  `VerseElement.verse(surah, ayah)` once per content load, which raises the existing
  `SelectionActionBox` anchored above the focused verse. Closing the box is never undone by
  recomposition.

### 1.2 Selection box `+`
- `SelectionActionBox` takes `onNewPreset`; the preset pills scroll inside a weighted row and a
  **fixed** trailing hairline + `+` `BubbleButton` (`selection-new-preset`) sits outside the scroll.
- Reader opens `PresetEditorSheet(presetId = null)` over the page; the selection stays put, so a
  saved preset appears in the box after dismiss.

### 1.3 New-preset modal
- New `ui/components/NoteDisclosure.kt` — collapsible glass note (title + `info` glyph + chevron;
  motion-gated expand). `Icon.kt` gains `chevronDown` / `chevronUp`.
- `PresetEditorBody` now opens with the about note (`editor_about`) and ends with the history note
  (`editor_history_note`) whose text follows `state.mode.isManual`; `showSave` lets the host move
  Save out of the scroll.
- The preset-level voice row is gone and `PresetEditorViewModel` no longer exposes `reciterKey` /
  `onReciter` (new presets pin none at preset level; old presets keep their stored key). Follow-up
  (round 27): the per-step reciter list on verse steps is restored — see the progress log.
- `PresetEditorSheetBody` pins `SaveAction` as a footer under a weighted scroll column with
  `imePadding` on the container, so the keyboard lifts the footer and the focused field scrolls
  into the remaining space.
- Strings added in `values/`, `values-en/`, `values-ar/`: `selection_new_preset`,
  `editor_about_title/body`, `editor_history_note_title/auto/manual`; removed `editor_voice`,
  `editor_voice_current` (`editor_step_reciter` was removed in round 26 and restored in round 27).

### 1.4 Backend sync — pull + tombstones
- `LesanCaller` interface extracted from `LesanClient` (DI provides it) so `PresetSync` is testable
  with scripted wire answers.
- `PresetSync.syncPending()` now runs push → **delete tombstones** → coverage → **pull presets** →
  **pull history**:
  - `preset/gets` (`includeArchived = true`, paged) → LWW merge: unknown rows inserted as synced,
    newer server rows adopted, older server copies leave the newer local row queued as pending, a
    pulled default demotes any other local default.
  - `presetSession/getMyPresetHistory` with an explicit projection (all pure fields + nested
    `preset: { clientId: 1 }`) → completed rows inserted only when absent locally; abandoned rows
    skipped; existing local rows never overwritten.
  - `presetSession/delete` for each local tombstone; "not found" counts as confirmed; network
    failure keeps the tombstone for retry.
- `SyncStatus.DELETED` + `PresetSessionDao.markDeleted/pendingDeletes/insertIfAbsent`; history,
  recent, count queries exclude tombstones.
- `PresetRepository.remove` always archives (sync status now set to pending in `PresetDao.archive`)
  so a deleted preset is hidden locally and does not resurrect on pull.
- Sync triggers: signed-in app launch (`HawraaApp`), after sign-in (`AuthViewModel`), plus the
  existing mutation/periodic triggers.

### 1.5 History detail sheet
- `HistoryDetailSheet`: start-page and end-page `Fact` rows (`history_detail_from_page/to_page`,
  tagged `history_detail_from_page/to_page`); facts scroll in a weighted column
  (`history_detail_body`) above a pinned action footer (`history_detail_footer`: Resume + delete +
  replay).

## 2. Tests / gates
- `PresetSyncPullTest` (new): insert unknown preset, local-newer wins, server-newer adopts and
  demotes default, history insert with preset link, skip abandoned/duplicate, delete tombstone push,
  not-found confirm, offline keeps tombstone, pagination, signed-out no-op.
- `ReaderScreenshotTest`: auto-selected focus verse raises the box; selection box ends with
  `selection-new-preset`.
- `HistoryScreenshotTest`: page facts exist and footer sits below the scrolling body.
- `PresetsScreenshotTest` / `PresetManagerScreenshotTest`: reciter fixtures removed; about/history
  notes asserted.
- `AuthViewModelTest`: `SyncScheduler` injected with a test WorkManager.
- Gate: `./gradlew assembleDebug testDebugUnitTest`, zero Kotlin warnings.

## 3. Notes / non-goals
- No Room schema migration: tombstones reuse the `syncStatus` column; new queries filter `'deleted'`.
- Preset deletion uses the archive flag (`syncPresets`) rather than `preset/remove`; archived rows
  are hidden from `observePresets` and kept locally so pull cannot resurrect them.
- `docs/DESIGN.md` updated: §9.5 (selection box `+`), §10.2 (daily verse selects), §10.3 (detail
  sheet pages/footer + sync paragraph), §10.6 (round 26 editor changes).

## 4. Progress log
- 2026-12-17 — Implemented all five items, added `PresetSyncPullTest`, updated screenshot tests and
  design doc.
- 2026-12-17 — Gate green: `./gradlew assembleDebug` and `./gradlew testDebugUnitTest` both pass
  (990 tests, 0 failures). The 5 failures from the first full run were stale copy assertions left
  over from the uncommitted Persian copy rewrite: `LocalizedAppTest` / `AuthGateLaunchTest` /
  `PersianLaunchTest` still looked for «تاریخ» (now «تاریخچه»), and `OnboardingScreenshotTest`
  still looked for the old onboarding page titles («پیش‌تنظیم‌ها و چیدمان» → «الگوها و چیدمان»,
  «صفحه‌ای که با شما همراه است» → «صفحه‌ای که با شما هماهنگ می‌شود», «یافتن هر جای قرآن» →
  «رسیدن به هر جای قرآن»). Tests updated to the current strings; no production code change needed.

- 2026-12-17 — **Round 27 follow-up (owner clarification):** "Add verse" must offer the reciter list
  inside the verse step, the way a translation step offers its translations; only the preset-level
  voice list was unwanted. Restored `PresetEditorUiState.reciters` (per-ayah reciters loaded from
  `RecitationRepository.catalog()`), `PresetEditorViewModel.changeStepReciter`, the `onChangeReciter`
  callbacks through `PresetEditorContent` / `PresetEditorBody` / `PresetEditorSheet` / `StepRow`,
  the `editor_step_reciter` string in all three locales, and the AYAH branch chips with
  `editor_reciter_<key>` tags. Playback already honours `PresetCue.Recite.reciterKey` through
  `PresetPlayer.awaitAudio` → `voiceResolver` (`ReaderViewModel.resolvePinnedVoice`), so the run
  sounds in the step's chosen reciter. Tests: `PresetsScreenshotTest` (new
  `a_verse_step_lists_reciters_and_picking_one_chooses_that_step_voice`, reciters in the step
  fixture) and `PresetManagerScreenshotTest` (reciter chip in the sheet body).

- 2026-12-20 — **Onboarding copy rewrite (round 25 follow-up, owner's new Persian text):** replaced
  the seven pages' titles/bodies/bullets in `values/`, `values-en/`, `values-ar/` with the owner's
  casual, first-person copy, translated naturally into English and Arabic. Added
  `onboarding_player_bullet_4` (the player page now has four bullets) and the closing
  `onboarding_dedication` on the settings page, rendered centred under the bullets (`OnboardingPage`
  gained an optional `dedication`; `OnboardingScreen` draws it). DESIGN.md §10.13 updated for the
  variable bullet count and the dedication. `./gradlew testDebugUnitTest` re-rendered the tour
  screenshots and passed (full suite green); all three locale files stay key-for-key identical
  (544 keys).
