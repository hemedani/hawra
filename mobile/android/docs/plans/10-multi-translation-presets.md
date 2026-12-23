# Plan 10 — Multiple translations by default (Ansarian + Maleki), built-in presets, downloads

> Roadmap **and** record. Tick the box, append a log entry, after every small task.
> Where this plan and the code disagree, **the code is a bug.**
>
> **Status (2026-12-03):** **implemented & verified on the JVM** — `assembleDebug testDebugUnitTest
> --no-build-cache` green, **660/660**, zero Kotlin warnings. Two owner steps remain: drop the licensed
> `tools/content/fa.maleki.txt` and rebuild (so Maleki is bundled on install — see MD1), and the
> on-device pass (8c).
>
> **Sector:** `mobile/android/` (plus `back/` static hosting + `tools/`) · **Brief:**
> [`../prompts/10-multi-translation-presets.md`](../prompts/10-multi-translation-presets.md)
> **Companions:** [`03-estedad-layout-presets.md`](03-estedad-layout-presets.md) (layout presets),
> [`09-full-quran-text-and-content-packs.md`](09-full-quran-text-and-content-packs.md) (content packs),
> [`../DESIGN.md`](../DESIGN.md) §10.5, [`../summary.md`](../summary.md)
>
> **Gate:** `./gradlew assembleDebug testDebugUnitTest --no-build-cache` — zero Kotlin warnings, all
> tests green; every visual change has a Robolectric capture in both themes (and both locales where
> directional). Backend: `deno check mod.ts && deno lint && deno fmt --check`.

---

## 1. Goal

Make the signature "verse + multiple translations together" layout real and the default:

1. Two translations **bundled** — **Ansarian** (`fa.ansarian`, already) and **Maleki**
   (`fa.maleki`, the ترجمهٔ خواندنی) — both present on a fresh install.
2. Two **built-in presets**: **تک‌ترجمه** (single: verse → Ansarian) and **دون‌ترجمه** (dual:
   verse → Ansarian → Maleki). The **dual** preset is the **default active layout**.
3. The **Presets page** arranges them, is editable, and the **reader stays synced** (one source of
   truth: the stored layout-preset id, already the mechanism from plan 03 D36).
4. On the **Presets page**, a translation whose **text** is not on the device can be **downloaded
   inline** (the content-pack path from plan 09), then it becomes selectable.
5. The **Downloads page** offers a translation's **text** and **audio** as **separate** actions.
6. Spoken-translation (**guya**) audio **auto-caches on playback** and plays from disk (closes the
   D27c gap), in addition to manual download.

## 2. Decisions (binding for this plan)

| ID | Decision | Why | Cost if wrong |
|----|----------|-----|---------------|
| MD1 | **Maleki text ships via the drop-file contract**, not a scrape. `fa.maleki` is a second **bundled** translation; the builder reads it from `tools/content/fa.maleki.txt` (`sura\|aya\|text`). Absent file → the base bundles Ansarian only and logs a notice (exactly the `DROP_TAFSIRS` rule); nothing breaks. | Tanzil/Inoor/qurantr expose no licensed bulk text; the project never scrapes scripture and never edits it. The owner has the licensed file (it is their product). | Reversible: drop the file, rebuild. If the owner later prefers download-only, `fa.maleki` moves from `BUNDLED` to a pack with no app-code change. |
| MD2 | **Built-in presets have fixed `clientId`s** (`builtin.single`, `builtin.dual`) and are **seeded idempotently** (`ensureBuiltins`) from the reader and the presets screen. They are ordinary presets: editable, archivable, synced — a fixed id only makes the seed idempotent and the "default active" pointer stable across devices. | The dual preset must be the default layout on every device; a random id cannot be referenced from DataStore before it exists. | If seeding is wrong, a duplicate row would appear; the `byClientId == null` guard prevents that. |
| MD3 | **Dual is the default layout** through DataStore: `reader_layout_preset` **absent** → `builtin.dual`; a legacy plain sentinel `"default"` from older builds also resolves to `builtin.dual`. The layout sheet's bare «چیدمان پیش‌فرض» / "Default layout" row and the selection box's default pill were removed (round 27): the reader chooses among the saved presets only. | "Dual is the default active setting" must hold on first run without writing DataStore from the DB. A fresh install seeds the automatic + manual presets only. | Reversible: a stored legacy `"default"` resolves to the dual layout rather than a bare page. |
| MD4 | **The reader is unchanged in mechanism**: `PageLayout.fromPreset` already projects ordered layers and drops keys the bundle lacks. Seeding + the dual default are all that is needed for multi-translation to "work". | Plan 03 D36 already made a preset a page layout. Re-deriving it would be a second source of truth. | None — the projection is tested (`PageLayoutTest`) and pack-degradation is tested (`QuranPackRailTest`). |
| MD5 | **Presets editor lists every known translation** (bundled + every catalogue pack), marking each *available* (bundled/installed) or *downloadable*. A downloadable one shows an inline **⬇ متن** that installs the pack through `ContentPackRepository`, then the chip becomes selectable. A step is only ever created for an available key. | Brief: "download its text right there on the Presets page". Selecting a key with no text would make a dead pane. | The editor re-reads `content()` after an install so the new layer appears without leaving the screen. |
| MD6 | **Downloads MEDIA tab groups by translation**: one card per translation with a **text** row (built-in / installed / install / remove) and an **audio** row (open the guya span sheet / held / download). Ansarian and Maleki read "built-in" for text; their audio downloads. | Brief: "download the text and the audio for a translation separately". The old tab listed all text packs and all spoken editions as two unrelated lists. | Reuses the existing `WrittenPackRow`/`MediaSheetContent` pieces; no new download machinery. |
| MD7 | **Guya downloads-then-plays, exactly like a recited verse.** A new `MediaAutoCache` (dedupe per `editionKey\|scopeKey`, never throws) queues the spoken edition; a `MediaAudioProvisioner` (production `AutoCacheMediaProvisioner`) does disk-first → queue the exact **ayah** → await the index (bounded) → stream only on failure, and `PresetPlayer` asks it before every `Speak` cue. `MediaGuyaAudioSource` still resolves origins (disk first, then server/archive). A queued/kept narration is visible in the Downloads library and MEDIA tab under the media key as its own "reciter". | Brief: "download automatically when the Quran playback starts", and the owner's follow-up: a spoken layer must be kept after one play, so a replay is local. Async after-the-fact caching (the first cut) left every replay streaming while the page download drained. | `AudioAutoCache`/`AutoCacheVerseProvisioner` is the proven template; the media edition is its own "reciter" key in the downloads table (`reciterKey = media.key`). |
| MD8 | **Ansarian stays the first/bundled default**; adding Maleki does not change ink, font, or the bare arrangement — it only changes which preset is *active by default*. | Plan 09 AD44 (install ≠ choose). The dual preset is a choice the app makes for the reader, surfaced and editable. | Reversible: pick "Default layout" or the single preset. |

## 3. Tasks

### Task 1 — Builder bundles Maleki (drop-file) — `tools/build-quran-assets.py`
- [x] **1a** Add `fa.maleki` to `TRANSLATIONS` (names, license = owner drop-file, sourceUrl = qurantr);
  add it to `BUNDLED_TRANSLATIONS` as an **optional** bundle (`OPTIONAL_BUNDLED`): bundled only when
  `tools/content/fa.maleki.txt` exists.
- [x] **1b** Per-verse `bundled` includes Maleki when present; the base assertion allows exactly
  Ansarian (+ Maleki when present); registry `layers` lists Maleki after Ansarian.
- [x] **1c** `TranslationKeys.MALEKI`; document the drop-file in the script header and in
  `tools/content/` (a README naming the expected format — not sacred text).

### Task 2 — Domain: keys + built-in presets
- [x] **2a** `TranslationKeys.MALEKI = "fa.maleki"`.
- [x] **2b** `domain/preset/BuiltInPresets.kt`: `SINGLE_CLIENT_ID`, `DUAL_CLIENT_ID`,
  `single()`, `dual()`, `all`, `DEFAULT_LAYOUT_CLIENT_ID = DUAL_CLIENT_ID`. Pure.
- [x] **2c** `BuiltInPresetsTest`: ids stable, single = verse+Ansarian, dual = verse+Ansarian+Maleki,
  both playable.

### Task 3 — Data: seeding + default layout
- [x] **3a** `PresetRepository.ensureBuiltins()`: insert each built-in when absent; mark dual default
  only when no default exists. Idempotent, no sync spam when nothing changes.
- [x] **3b** `SettingsRepository`: `reader_layout_preset` absent → `DUAL_CLIENT_ID`; sentinel
  `"default"` → `null`; `setLayoutPreset(null)` writes the sentinel.
- [x] **3c** Tests: `PresetPersistenceTest` + seed idempotency; `SettingsRepositoryTest` layout default.

### Task 4 — Reader default-active dual
- [x] **4a** `ReaderViewModel` calls `ensureBuiltins()` and reads the (now dual-defaulted) layout id.
- [x] **4b** Capture: dual layout renders verse + Ansarian + Maleki (or Ansarian-only while the Maleki
  text is not yet bundled), both themes.

### Task 5 — Presets page: inline text download
- [x] **5a** `PresetEditorViewModel`: inject `ContentPackRepository`; `translations` = bundled layers
  + catalogue packs with an `available` flag; `downloadPack(key)`/`removePack(key)` + busy/notice;
  re-read `content()` after an install.
- [x] **5b** `PresetEditorScreen`: a "available translations" row set where a not-installed pack shows
  an inline download action; chips only for available keys.
- [x] **5c** `PresetsViewModel` seeds built-ins on init; the list names each preset's translations.
- [x] **5d** Strings + captures (editor with a downloadable pack, fa/en).

### Task 6 — Downloads page: per-translation text + audio
- [x] **6a** `DownloadsViewModel`: a `TranslationAsset` grouping (key, names, text status, audio
  edition) from bundled layers + packs + media editions.
- [x] **6b** `DownloadsScreen` MEDIA tab: one card per translation with separate text/audio actions.
- [x] **6c** Strings + captures (fa/en × light/dark).

### Task 7 — Guya auto-cache (close D27c)
- [x] **7a** `data/download/MediaAutoCache.kt` (mirror `AudioAutoCache`, `requestMedia`, dedupe).
- [x] **7b** `ReaderViewModel`: when a preset run starts, cache the spoken editions over the run's
  verse range (per page), fire-and-forget.
- [x] **7c** `MediaAutoCacheTest` (pure outcome/dedupe with a fake manager); no player regression.

### Task 8 — Docs & final gate
- [x] **8a** `summary.md`, root + mobile `AGENTS.md` content-scope (two bundled translations),
  `DESIGN.md` §10.5 (per-translation card), this plan's boxes + log.
- [x] **8b** `./gradlew assembleDebug testDebugUnitTest --no-build-cache` green; report APK path.
- [ ] **8c** Owner on-device: dual by default, edit presets, download a pack inline, play a preset and
  watch guya cache to disk.

## 4. Verification gates

```sh
export JAVA_HOME=/usr/local/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home
./gradlew assembleDebug testDebugUnitTest --no-build-cache
# Only once the owner drops tools/content/fa.maleki.txt:
python3 tools/build-quran-assets.py --offline   # asserts 604/6236/114, Ansarian(+Maleki) bundled
```

## 5. Progress log

> Append one entry per small task. Newest at the bottom.

- **2026-12-03 — recon & decisions.** Confirmed the reader already renders N layers from the active
  layout preset (`VerseBlock`/`PageLayout`); the "one translation" symptom is the absence of seeded
  presets + the bare default showing only the first layer. Confirmed Maleki = **ترجمهٔ خواندنی قرآن
  (علی ملکی)**; its guya audio (`maleki-guya-ayah-mobin`, `textKey=fa.maleki`) is already verified in
  the backend, its **text** is not. Probed sources: **Tanzil has no `fa.maleki`** ("File not found");
  Inoor exposes no bulk-translation endpoint; qurantr.com is a WooCommerce site with no verse API.
  Owner decisions recorded (bundle both, auto-cache guya, source via Inoor/CRCIS-or-recommendation).

- **2026-12-03 — Tasks 1–3 (content + domain + data).** Builder (`tools/build-quran-assets.py`):
  `fa.maleki` added to `TRANSLATIONS` as an **optional bundled** translation read from a drop file
  (`"drop": "fa.maleki.txt"`); the fetch loop reads drop files from `tools/content/` and skips a
  missing one with a notice; the per-verse `bundled` list, the `layers` registry and the base
  assertion now allow Ansarian (+ Maleki when present). `tools/content/README.md` documents the
  contract. Ran `python3 tools/build-quran-assets.py --offline` against the warm cache: prints
  `fa.maleki: … not present — skipped`, regenerates `pages-v2.json` (604/6236/114, 1 layer) and the
  unchanged 3-pack catalogue. Domain: `TranslationKeys.MALEKI`; `BuiltInPresets` (stable ids
  `builtin.single`/`builtin.dual`, single = verse+Ansarian, dual = verse+Ansarian+Maleki, dual default).
  Data: `PresetRepository.ensureBuiltins()` (seeds only when the device has no live preset, dual
  default, idempotent); `PresetDao.countActive()`; `SettingsRepository.layoutPresetId` sentinel —
  absent → `builtin.dual`, `"default"` → null, `setLayoutPreset(null)` writes the sentinel.

- **2026-12-03 — Tasks 4–7 (reader default + presets + downloads + guya cache).** Reader:
  `ReaderViewModel` seeds built-ins on init (the layout flow defaults to the dual, so a fresh reader
  opens on both translations once the row lands). Presets: `PresetEditorViewModel` injects
  `ContentPackRepository`; `translations`/`tafsirs` now list bundled+installed (available) and
  catalogue packs (unavailable, inline `⬇ متن` via `downloadPack`/`removePack`, content re-read after);
  `addStep` picks the first *available* key; `PresetEditorScreen` renders the download chip + a
  localized failure line; `PresetsViewModel` seeds on init. Downloads: `DownloadsUiState` gained
  `translationLayers`/`tafsirLayers` + a pure `translationAssets()`/`tafsirAssets()` grouping; the
  MEDIA tab is now **one card per translation with separate text and audio rows** (`TranslationCard`,
  replacing the two unrelated lists); `loadLayers()` runs on entry and after an install/remove. Guya
  auto-cache (closes D27c): new `MediaAutoCache` (mirrors `AudioAutoCache`, `requestMedia`, dedupes,
  never throws); `ReaderViewModel.onPresetPlaybackChanged` queues the spoken cue's verse as the run
  reaches it; `MediaGuyaAudioSource` already prefers the disk file.

- **2026-12-03 — Task 8 (tests + gate + docs).** New/updated tests: `BuiltInPresetsTest` (4),
  `DownloadsGroupingTest` (5, pure grouping), `PresetSeedTest` (4, real Room + WorkManager test init),
  `SettingsRepositoryTest` +layout-sentinel case, `PageLayoutTest` +dual/single/missing-Maleki cases.
  `DownloadsScreenshotTest` fixtures + assertions moved to the per-translation cards (new tags
  `download_translation_*`, `download_text_*`, `download_audio_open_*`); captures re-rendered and
  inspected. Added `androidx.work:work-testing` (test-only, to drive `SyncScheduler` in `PresetSeedTest`).
  **Gate:** `./gradlew assembleDebug testDebugUnitTest --no-build-cache` → **BUILD SUCCESSFUL,
  660/660, zero Kotlin warnings.** APK: `app/build/outputs/apk/debug/app-debug.apk`. summary.md +
  root/mobile `AGENTS.md` content-scope synced. **Outstanding (owner):** drop `tools/content/fa.maleki.txt`
  + rebuild (8c bundle), on-device pass.

- **2026-12-04 — Follow-up: every played item is kept, and a spoken layer is local on replay.** The
  owner reported the same translation streaming on the 2nd/3rd/4th play. Root causes: (1) `MediaGuyaAudioSource`
  only *preferred* a disk file but never fetched one before playing; `MediaAutoCache` ran only after a cue
  started and was fire-and-forget. (2) The reader's plain/exact queue cached the whole **page range** asynchronously,
  so the heard verse could still be behind its neighbours when replayed. Fixes: new
  `MediaAudioProvisioner` (+ `AutoCacheMediaProvisioner`) mirrors `AutoCacheVerseProvisioner` for guya and is
  called from `PresetPlayer.playSpeak` before every spoken cue (disk → queue exact ayah → wait → stream/TTS);
  `ReaderViewModel.cacheVerse` now queues the **exact ayah the player reaches** (or its covering juz) instead of the
  page, so the heard item lands first and appears in Downloads. `cachePage` remains for the explicit
  "download this page" action. `PresetPlayerTest` +1 (a translation not on disk is provisioned and played from
  the file); full suite 704 tests, only the 2 known `QuranContentPacksTest` Maleki failures.


- **2026-12-23 — Round 27: remove «چیدمان پیش‌فرض» / "Default layout" completely.** Removed the hardcoded
  Default layout row from the reader's layout sheet and the leading Default pill from
  `SelectionActionBox`; the layout sheet now lists only saved presets that arrange the page (plus
  create new), matching the two shipped presets (خودکار + دستی). Deleted `BuiltInPresets.PLAIN_LAYOUT`,
  made `SettingsRepository.layoutPresetId: Flow<String>` and `setLayoutPreset(String)` non-null (legacy
  stored `"default"` resolves to `builtin.dual`), narrowed `onSetLayout`/`setLayoutPreset` to `String`,
  and removed `reader_layout_default` from fa/en/ar strings. Updated `SettingsRepositoryTest` (legacy
  sentinel case) and `ReaderScreenshotTest` (box offers no default pill). Gate: targeted unit tests +
  `ReaderScreenshotTest` green; screenshots re-rendered.
