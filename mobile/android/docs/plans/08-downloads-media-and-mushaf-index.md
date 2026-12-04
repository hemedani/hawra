# Plan 08 — Download media (translations / tafsir) and the full mushaf index

> Roadmap **and** record. Tick the box, append a log entry, after every small task.
> Where this plan and the code disagree, **the code is right and this file is a bug.**

**Status:** in progress, 2026-11-30.
**Sector:** `mobile/android/` (plus `back/` read-only research) · **Companions:**
[`07-downloads-asset-manager.md`](07-downloads-asset-manager.md), [`../DESIGN.md`](../DESIGN.md) §10.5,
[`../../../back/src/mediaEditions`](../../../../back/src/mediaEditions),
[`../../../back/src/catalogue/sources.ts`](../../../../back/src/catalogue/sources.ts)

---

## 1. Goal & scope

Four fixes to the downloads surface, in priority order:

1. **Spoken translations and tafsir get a dedicated section.** The backend already seeds ten
   `mediaEdition` rows — eight verified verse-by-verse spoken translations (four KetabMobin, four
   Inoor) and one **unverified** Qaraati tafsir — and already exposes
   `mediaEdition/gets` + `mediaEdition/getDownloadManifest`. The screen never showed them
   (plan 07 AD17), so this is an additive feature, not a backend rewrite.
2. **The voice sheet must follow the app language and layout direction.** It renders in a
   separate window (`ModalBottomSheet`) and does not inherit `LocalizedApp`'s overridden
   `LocalContext` / `LocalConfiguration` / `LocalLayoutDirection`, so a Persian app opens an
   English, device-direction sheet.
3. **The English sheet must be fully LTR.** Same root cause; the fix re-provides the app's
   layout direction inside the sheet.
4. **The span picker must describe the real mushaf.** It currently uses the bundled text asset,
   which holds **5 pages**, and has no hizb unit. Add a bundled, vetted **604-page / 60-hizb**
   index derived from Tanzil metadata (boundaries only, no sacred text).

**Tafsir decision (2026-11-30).** The three sources the owner named do not publish complete
verse-by-verse tafsir audio:

- `play.google.com/.../com.tafasirsouti.quranapp` (Alyawm, `tafasirsouti.com`) — a complete tafsir
  **by surah**, proprietary app, no public per-ayah URL scheme.
- `book.iranseda.ir/taglist` — tafsir **programs** (154 / 296 / 149-minute episodes).
- `ahlolbait.com/tag/14243` — Qaraati tafsir **by surah** (114 episodes across 12 pages).
- The Inoor Qaraati row (`1015`) that plan 03 found is per-ayah but answers `206` for `1:1`, `2:141`,
  `2:200` and `404` from `3:1` (re-probed 2026-11-30) — al-Fatiha + al-Baqarah only.

Per the owner's instruction, no tafsir source is invented. The section lists **verified** tafsir
if one is ever seeded; today it is translations only, and the existing placeholder stays
`unverified`. A surah-level tafsir is a real future feature but needs a new granularity branch
(AGENTS.md), so it is out of this plan.

## 2. Decisions

| ID | Decision | Rationale | Status |
|---|---|---|---|
| AD31 | A **third tab** (`گویا` / "Spoken") holds verified `translation` + `tafsir` editions. | "Manage what is on the device", "acquire a recitation", and "acquire a spoken text" are three jobs. A section under the reciter list would make a 31-voice catalogue and a 10-narrator catalogue fight for one scroll. | resolved |
| AD32 | Media downloads reuse the **existing download engine** (`downloads` table, queue, worker) with `reciterKey = media.key`. | The file shape is identical (verse-addressed) and the mirror contract is shared (`filesWithMirrorInfo`), so a second queue would be a second set of bugs. The library resolves a media label by `editionKey`. | resolved |
| AD33 | The media catalogue gets a **persisted DataStore cache**, like the recitation catalogue. | The library must name a media holding in airplane mode; the reciter catalogue already persists for exactly this reason. | resolved |
| AD34 | Hizb is a **compact 60-row table in `AyahNumbering`** (like `JUZ_STARTS`), pages are a **604-row bundled asset**. | Hizb is 60 fixed boundaries and belongs with juz; 604 page spans are too large for a literal table and are already content-adjacent. Both are reference boundaries, never text. | resolved |
| AD35 | Page/hizb boundaries come from **Tanzil `quran-data.xml`** (pages: 604 starts; hizbs: every 4th of 240 quarters). | Same provenance as the bundled Uthmani text (CC BY 3.0), machine-readable, and it contains no text — only `sura`/`aya` coordinates. Counts and coverage are asserted by the generator. | resolved |
| AD36 | `GlassSheet` re-provides the **current** `LocalContext`, `LocalConfiguration` and `LocalLayoutDirection` around its dialog content. | The sheet is a sub-window; re-providing the app-localized values is the smallest fix that makes strings and direction correct regardless of how Material3 composes the dialog. | resolved |
| AD37 | Tafsir stays an **honest placeholder**; the tab shows tafsir only when a verified row exists. | AD21's rule ("never approximate sacred division data") applies to sources too. A complete verse-by-verse tafsir has not been found. | resolved |

## 3. Files

```
back/                                   (no code change; research recorded above)
mobile/android/
├── tools/build-mushaf-index.py                       new  (generator)
├── app/src/main/assets/quran/mushaf-index.json       new  (604 pages + 60 hizbs)
├── app/src/main/kotlin/ir/hawraa/quran/
│   ├── domain/recitation/AyahNumbering.kt            + HIZB_STARTS / hizbStart / hizbOf
│   ├── domain/download/VerseCoverage.kt              + hizb coverage
│   ├── domain/download/RangeUnit.kt                  + HIZB unit + resolution
│   ├── domain/quran/MushafIndex.kt                   new  (DivisionSpan, loader model)
│   ├── data/quran/MushafIndexRepository.kt           new  (asset loader, cached)
│   ├── domain/media/MediaEdition.kt                  + bitrateKbps
│   ├── data/media/MediaCatalogueDto.kt               + bitrateKbps
│   ├── data/media/MediaCatalogueClient.kt            + manifest()
│   ├── data/media/MediaCatalogueRepository.kt        + persistence
│   ├── data/download/DownloadManager.kt              + requestMedia()
│   ├── data/download/LocalManifestFactory.kt         + buildForMedia()
│   ├── ui/components/GlassSheet.kt                   locale/direction re-provider
│   ├── ui/screens/downloads/DownloadsViewModel.kt    media + full index
│   ├── ui/screens/downloads/DownloadsScreen.kt       third tab, media sheet, hizb
│   └── res/values*/strings.xml                       new labels
└── app/src/test/kotlin/ir/hawraa/quran/
    ├── AyahNumberingTest.kt / VerseCoverageTest.kt / DownloadRangeTest.kt
    ├── MushafIndexTest.kt                            new  (604/60, coverage)
    ├── MediaDownloadTest.kt                          new  (manifest wiring)
    └── DownloadsScreenshotTest.kt                    + media tab / real sheet
```

## 4. Tasks

### Task 1 — Full mushaf index (604 pages, 60 hizbs)
- [x] **1a.** `tools/build-mushaf-index.py`: read `ignore-scripts/cache/quran/quran-data.xml`
  (fetch from Tanzil if absent), compute page p = start(p)…before start(p+1); page 604 ends
  `114:6`. Compute hizb h = quarter `(h-1)*4+1` … before hizb h+1 start; hizb 60 ends `114:6`.
  Assert 604 pages, 60 hizbs, monotonic starts, and full 1…6236 coverage with no gap/overlap.
  Write `mushaf-index.json` with `schemaVersion`, `source`, `pageCount`, `hizbCount`, `pages`,
  `hizbs`.
- [x] **1b.** Generate and commit `assets/quran/mushaf-index.json`.
- [x] **1c.** `domain/quran/MushafIndex.kt`: `DivisionSpan(index, fromSurah, fromAyah, toSurah,
  toAyah, ayahCount)` + `MushafIndex(pageCount, pages, hizbCount, hizbs)` with `pageSpan(page)`
  and `hizbSpan(hizb)`.
- [x] **1d.** `data/quran/MushafIndexRepository.kt`: `suspend fun index(): MushafIndex` (asset
  `quran/mushaf-index.json`, cached, failure → empty index).
- [x] **1e.** Test: `MushafIndexTest` loads the asset and asserts 604/60, first/last spans,
  contiguity.

### Task 2 — Hizb in the pure domain
- [x] **2a.** `AyahNumbering`: `HIZB_COUNT = 60`, generated `HIZB_STARTS: Array<Pair<Int,Int>>`,
  `hizbStart(hizb)`, `hizbOf(surah, ayah)`. Tests: 60 entries, first `1:1`, last `87:1`, monotonic.
- [x] **2b.** `VerseCoverage`: `doneInHizb`, `sizeOfHizb`, `isHizbComplete`. Tests.
- [x] **2c.** `RangeUnit.HIZB` + `last(pageCount)` returns 60 + `resolve` branch using
  `hizbStart` + `scopeFor` → `Range`. Tests in `DownloadRangeTest`.

### Task 3 — Wire the full index into downloads
- [x] **3a.** `DownloadsViewModel`: inject `MushafIndexRepository`; `pageIndex` reads the 604-span
  index (fallback to bundled content pages); `pageCount`, `pageSpans` from it; keep reading text
  from `QuranContentRepository`.
- [x] **3b.** `DownloadsScreen`: `downloads_unit_hizb` label; `SpanGrid` page/hizb coverage from
  the real spans (`coverage.doneIn(span)`), not `coverage.fraction`.
- [x] **3c.** Strings fa/en for hizb.

### Task 4 — Media catalogue on the client
- [x] **4a.** `MediaEdition` + `MediaEditionDto`: add `bitrateKbps` (default 64); request it in
  `MediaCatalogueClient.editions()` via a `get` projection.
- [x] **4b.** `MediaCatalogueClient.manifest(media, scope)` → `mediaEdition/getDownloadManifest`,
  reuse `ManifestDto` + `DownloadCodec.manifestOf`.
- [x] **4c.** `MediaCatalogueRepository`: persist `media_catalogue_v1` in the same DataStore; expose
  `verifiedMedia()` (translation + tafsir only).
- [x] **4d.** `LocalManifestFactory.buildForMedia(media, scope, serverUrl)` (extract the shared
  core).

### Task 5 — Media download queue + state
- [x] **5a.** `DownloadManager`: inject `MediaCatalogueClient`; `requestMedia(media, scope)` mirrors
  `request()` with `reciterKey = media.key` and the media manifest/local fallback.
- [x] **5b.** `DownloadsViewModel`: `mediaEditions`, `openMediaKey`, `openMedia`, `openMedia()`,
  `closeVoice()` clears both, `loadMedia()` (cache first, then refresh), `download()` branches,
  `estimatedBytes`/`canDownload` cover media, `mediaEditionFor(editionKey)`.
- [x] **5c.** Tests: a media manifest request is recorded under `editionKey`/`media.key`; the state
  opens and resolves a media span.

### Task 6 — Media UI
- [x] **6a.** `DownloadsTab.MEDIA` + tab label (`downloads_tab_media`).
- [x] **6b.** `MediaTab` list: section per content type, `MediaCardRow` (label, narrator,
  language, bitrate).
- [x] **6c.** `MediaSheetContent`: range units + grid + summary + estimate + action (reuse the
  shared sheet parts).
- [x] **6d.** Library `EditionGroupCard` resolves a media label when the group is not a reciter.
- [x] **6e.** Strings fa/en; screenshot captures for the media tab and sheet.

### Task 7 — Locale + RTL in the sheet
- [x] **7a.** `GlassSheet`: capture current context/configuration/direction; wrap dialog content in
  a `CompositionLocalProvider`.
- [x] **7b.** Screenshot/test: real `GlassSheet` under `LocalizedApp(PERSIAN)` shows Persian text
  and RTL; under `ENGLISH` shows LTR (device qualifier deliberately RTL in one case).

### Task 8 — Docs + gates
- [x] **8a.** Update `07-...md` AD17/AD21 (superseded), `AGENTS.md` download rules, `DESIGN.md`
  §10.5.
- [x] **8b.** `./gradlew assembleDebug testDebugUnitTest --no-build-cache` green, zero warnings.

## 5. Verification gates

```sh
export JAVA_HOME=/usr/local/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home
./gradlew assembleDebug testDebugUnitTest --no-build-cache
cd back && deno check mod.ts && deno lint && deno fmt --check   # only if back/ changed
```

On-device use in both themes and both locales remains the owner's check.

## 6. Progress log

- **2026-11-30** — Plan opened. Recon: the backend already exposes `mediaEdition/gets` and
  `mediaEdition/getDownloadManifest`, seeds eight verified spoken translations, and shares
  `filesWithMirrorInfo`; no backend change is needed for translations. No complete verse-by-verse
  tafsir exists on the three supplied sources (see §1), so tafsir stays a documented placeholder.
  The page/hizb mismatch is the 5-page bundled text asset (used as the picker) and the absent hizb
  unit; Tanzil metadata supplies both boundaries without text.
- **2026-11-30** — Task 1 done. `tools/build-mushaf-index.py` fetched Tanzil
  `quran-data.xml` into the cache and generated `assets/quran/mushaf-index.json`: 604 pages and 60
  hizbs (every 4th of 240 quarters), each tiling 1…6236 with no gap/overlap. Page 1 `1:1–1:7`,
  page 604 `112:1–114:6`, hizb 1 `1:1–2:74`, hizb 60 `87:1–114:6` (quarter 237; the plan's earlier
  `112:1` note was wrong and is corrected in Task 2a). `MushafIndex`/`DivisionSpan` +
  `MushafIndexCodec` + `MushafIndexRepository` added; `MushafIndexTest` green (watched red against
  an empty stub first).
- **2026-11-30** — Task 2 done. `AyahNumbering` gained the 60-row `HIZB_STARTS` table (from the
  same Tanzil-derived asset), `hizbOf`/`hizbStart`; `VerseCoverage` gained
  `doneInHizb`/`sizeOfHizb`/`isHizbComplete`; `RangeUnit.HIZB` resolves to a verse range (the wire
  has no hizb scope) and reports 60 as its last index. `downloads_unit_hizb` (fa «حزب» / en "Hizb")
  added, and the screen's two exhaustive `when`s branched. All four touched test classes green
  (watched red first: unresolved references, then the screens' non-exhaustive `when`).
- **2026-11-30** — Task 3 done. `DownloadsViewModel` injects `MushafIndexRepository`; the page unit
  now resolves 604 spans (5-page text bundle only as fallback), and the page grid paints each cell
  from its real span's coverage instead of the whole-mushaf fraction. `assembleDebug` + the
  download/index/screenshot tests green.
- **2026-11-30** — Task 4 done. `bitrateKbps` added end-to-end (domain, DTO, `get` projection,
  persistence); `MediaCatalogueClient.manifest` calls `mediaEdition/getDownloadManifest` and reuses
  `DownloadCodec.manifestOf` with `reciterKey = media.key`; the repository persists
  `media_catalogue_v1` and exposes `verifiedMedia()`; `LocalManifestFactory` extracted a shared
  `buildFor` core, with `buildForMedia` honouring the edition's extension and refusing non-ayah
  editions. `MediaCatalogueTest` + new `MediaDownloadTest` green (watched red first), and
  `assembleDebug` passes.
- **2026-11-30** — Task 5 done. `DownloadManager.requestMedia` reuses one extracted `enqueue`
  (and a pure `downloadRowsFor`) so both manifests write `(editionKey, fileKey)` rows with the
  media key as `reciterKey`; the view model loads the verified media list (cache first), opens a
  spoken edition exclusively of a reciter, sizes the pick from its bitrate, and branches
  `download()`. `MediaDownloadTest` pins the row shape and the state accessors; `assembleDebug`
  and the media/range tests green.

- **2026-11-30** — Task 6 done. Third tab `MEDIA` («ترجمه و تفسیر» / en «Spoken») lists
  verified spoken translations and a tafsir section that states the honest "not yet" (AD37).
  `MediaCardRow` shows label · verse-by-verse · bitrate with the same held/coverage treatment as a
  voice; `MediaSheetContent` reuses the shared `SheetSpanSection` (range units incl. hizb, grid,
  summary, estimate, one action) with no style picker. `EditionGroupCard` now resolves a spoken
  batch's title through `mediaEditions` instead of printing the raw key (6d). Screenshot gate gained
  media light-fa / dark-en, a media sheet capture, and a library-media-group capture; en tab label
  shortened to "Spoken" so three segments fit 411dp. `assembleDebug` + full `testDebugUnitTest` green.

- **2026-11-30** — Task 7 done. `GlassSheet` now captures the caller's `LocalContext` /
  `LocalConfiguration` / `LocalLayoutDirection` and re-provides them inside `ModalBottomSheet`'s
  separate window. New `GlassSheetLocaleTest` renders the real sheet and queries its dialog nodes:
  a Persian UI on an English (LTR) device shows «کتابخانه» and `LayoutDirection.Rtl`, and an English
  UI shows "Library" / `Ltr`. (The dialog's nodes *are* reachable by `onNode`; only `captureToImage`
  on the root misses the window, which is why AD25 still composes sheet bodies directly.) Green.

- **2026-11-30** — Task 8 done. Docs reconciled to the code: plan 07 AD17/AD21 marked
  superseded (media tab; hizb), `mobile/android/AGENTS.md` download rules rewritten (three tabs,
  hizb present via the Tanzil index, media batches resolve their title through `mediaEditions`),
  and `DESIGN.md` §10.5 updated (three tabs, spoken media section, hizb unit, sheet locale
  re-provision). Final gate `./gradlew assembleDebug testDebugUnitTest --no-build-cache` is green.

- **2026-12-03** — Task 9 (follow-up). The span sheet now admits a finished pick: when every verse in
  the span is already `done`, the one action reads «دریافت شد · نیازی به دانلود دوباره نیست» / en
  "Downloaded · no need to download again" and is disabled, instead of offering a download that
  would queue nothing. Playback caching was already in place (`AudioAutoCache` for recitation,
  `MediaAutoCache` for guya), so a played verse/translation lands in the same `done` rows the
  Downloads coverage reads. `assembleDebug` + `DownloadsScreenshotTest` + `DownloadDomainTest`
  green.

- **2026-12-04** — Task 10 (follow-up, D27b refinement). A named spoken layer must never play a
  *different* text's audio: `chooseMediaEdition(verified, textKey)` now returns an edition only when
  the named `textKey` matches (its own verified guya, else `null` → TTS reads the right text);
  falling back to the content-type default happens **only** for an unnamed request. The owner hit the
  old behaviour as "Khorramshahi plays Ansarian" — the backend ships no `fa.khorramshahi` guya, so
  the old fallback substituted Ansarian. `MediaCatalogueTest` rewritten (named-no-match → null,
  unnamed → default, unnamed-no-default → any verified, empty → null); `assembleDebug` + the test
  green. No wire/catalogue change: the fix is client-side selection.
