# Plan 07 — Downloads as an Audio Asset Manager (mobile)

> Roadmap **and** record. Tick the box, append a log entry, after every small task.
> Where this plan and the code disagree, **the code is right and this file is a bug.**

**Status:** implemented 2026-11-30 — all gates green; on-device review is the owner's.
**Sector:** `mobile/android/` · **Brief:** [`../prompts/07-downloads-asset-manager.md`](../prompts/07-downloads-asset-manager.md)
**Companion docs:** [`../DESIGN.md`](../DESIGN.md) §10.5, [`../summary.md`](../summary.md),
[`../../../back/src/catalogue/sources.ts`](../../../../back/src/catalogue/sources.ts)

---

## 1. Goal & scope

Turn the Downloads screen from a **download form** into an **audio asset manager**: the reader sees
the voices that exist, what each one costs, what is already on this device, and can take any span of
the mushaf offline in a few taps.

The catalogue this has to represent (measured from `back/src/catalogue/sources.ts`, 2026-11-30):

| Fact | Value |
|---|---|
| Reciters | **31** |
| Recitation editions | **49**, all `granularity: "ayah"`, all `availability: "verified"` |
| Editions per reciter | 1…5 (Minshawi and Husary have 5) |
| Styles in use | murattal 13 · tartil 25 · tahqig 5 · tahdir 3 · muallim 2 · mujawwad 1 |
| Verse-tied media (guya) | 10 rows — 9 spoken translations, 1 unverified tafsir |

Two consequences drive the whole redesign:

- **There is no juz- or surah-granularity edition left.** The old screen carried a live branch for a
  case the catalogue cannot produce (`ScopeMode` collapsing to `JUZ`, the juz byte formula, the
  "هر جزء یک فایل" note). It is dead weight that also *lies* about the product.
- **49 editions over 31 people is not 49 choices.** Three reciters publish the *same style* from two
  archives (`minshawi-murattal-ayah-128` and `minshawi-murattal-ayah-mobin`). A reader choosing
  between those two chips is being asked a question they cannot answer — and plan 06's fallback chain
  already makes the answer for them.

**Out of scope:** any change to playback, the engine, the juz queue branch, `AudioAutoCache`, the
backend, and the Room schema version (no new columns — see AD23).

## 2. Decisions

| ID | Decision | Rationale | Status |
|---|---|---|---|
| AD17 | The screen manages **recitation voices only**. Spoken translation (ترجمه‌گویا) and spoken tafsir (تفسیرگویا) are not offered here. | This is an audio Quran: the asset list is the tilāwa. Guya stays wired for preset playback through `MediaGuyaAudioSource`; a media row is not a reciter and does not belong in the reciter list. | **superseded by plan 08 AD17** — a third **MEDIA** tab now offers verified spoken translations/tafsir; tilāwa still comes from the voices tab |
| AD18 | Two tabs — **کتابخانه** (what is on this device) and **قاری‌ها** (what exists to download) — chosen with `GlassSegments`. | "Manage the assets" and "acquire a new one" are different jobs. One scroll that mixes a 31-voice catalogue with a queue list makes neither readable. The opening tab follows the state: empty library opens on voices, a populated one opens on the library. | resolved 2026-11-30 |
| AD19 | The voice sheet picks a **style**, not an edition row. Style → edition resolves default-first, then highest bitrate, then key order. | A reader knows they want Minshawi *murattal*; they do not know which CDN publishes it. `AudioAutoCache.editionFor(reciterKey, style)` already treats style as the unit of identity, so the UI and the cache now agree. | resolved 2026-11-30 |
| AD20 | Every download is **verse by verse**. The unit the range is expressed in (surah, juz, page) is a *question about the mushaf*, not about the files. | All 49 verified editions are ayah-granularity, so a span of pages 3–7 and a span of surahs 2–5 both mean "these N ayahs, one file each". The wire scope stays `surah`/`juz` for a single-unit pick (so it dedupes against the batches already on disk) and `range` for anything wider. | resolved 2026-11-30 |
| AD21 | Range units are **کل قرآن · سوره · جزء · صفحه**. **Hizb is deferred.** | A hizb boundary is content, and there is no verified hizb table: `content/quranIndex.ts` ships surah + juz only, and the bundled `pages-v2.json` covers 5 pages. `AGENTS.md` forbids guessing sacred-table data, so hizb waits for a real index rather than an approximation. | **superseded by plan 08** — the Tanzil-derived `assets/quran/mushaf-index.json` supplies 60 hizb starts; `RangeUnit.HIZB` resolves client-side (wire has no hizb scope) |
| AD22 | The range is picked on a **numbered chip grid**: first tap sets the span, second tap extends it. | Two independent `Slider`s over 1…114 produced the screen the owner rejected: both thumbs at one edge, no visible span, and a value nobody could read without the label. A grid shows the whole mushaf's structure, is precise, and is RTL-safe by construction. | resolved 2026-11-30 |
| AD23 | Each chip carries its **coverage state**, computed from a done-verse set (`DownloadDao.observeDoneVerses`), not from a new Room column. | "Which surahs do I already have from this voice" is the question the screen exists to answer. Deriving it from rows that already exist avoids a schema bump; the set is read once per sheet as a live flow and is at most 6236 small rows. | resolved 2026-11-30 |
| AD24 | The storage card shows **device free space** from `File.getUsableSpace()` on the audio root. | A 6236-file, ~700 MB download is a disk decision before it is a data decision. `java.io.File` keeps it testable and needs no permission. | resolved 2026-11-30 |
| AD25 | The sheet body is its own composable (`VoiceSheetContent`), and `GlassSheet` wraps it at the call site. | No screenshot test in this repo renders a dialog window, and `captureToImage()` on the root would miss one. Composing the body directly keeps the visual gate honest about the thing that actually changed. | resolved 2026-11-30 |
| AD26 | Style labels are the **Arabic terms in the reader's language** (مرتل / مجوّد / ترتیل / تحقیق / تحذیر / آموزشی), not the edition's `labelFa`. | `labelFa` renders both `murattal` and `tartil` as «ترتیل», so two different recordings would ship as one identical chip. The style is the fact; the bitrate and archive are its sub-line. | resolved 2026-11-30 |
| AD27 | The span grid is **capped at `DownloadsGeometry.spanAreaMax` and scrolls on its own**; its bottom edge fades rather than being clipped. | 114 surahs is fifteen rows. Uncapped, the estimate and the one action sat ~600 dp below the fold, so the control that must never leave the screen did. A hard clip through a row reads as a rendering bug; a fade reads as "more below". | resolved 2026-11-30 |
| AD28 | Progress uses **`CoverageBar`**, not `LinearProgressIndicator`. | Material's bar fills from the left in every layout direction, so in Persian a 5%-held voice drew its fill at the *end* of the track — a divider with a stray tick. `fillMaxWidth(fraction)` inside a `Box` starts at the current direction's start edge. | resolved 2026-11-30 |
| AD29 | The storage card carries **no progress bar**; a running queue is one line with a `sync` glyph. | A bar under "Storage used" is read as "storage is 90% full", and the only number available for it (files done over files asked for) is *library completeness*, which the edition cards below already draw. Two differently-derived figures for one fact is worse than none. | resolved 2026-11-30 |
| AD30 | The empty library's way out is a **filled action**, not a `GlassChip`. | `DESIGN.md` §10.3 makes a chip a *filter*. The one thing an empty library must offer is the action that fills it, and a chip-shaped CTA reads as a control that is already off. | resolved 2026-11-30 |

## 3. Screen

```
┌─────────────────────────────────────────┐  GlassHeader "دانلودها" / overline
│  ←   دانلودها                🔍          │  search lives in the header, voices tab only
│  ╭───────────────────────────────────╮  │
│  │  کتابخانه  │  قاری‌ها              │  │  GlassSegments
│  ╰───────────────────────────────────╯  │
│  ── کتابخانه ──────────────────────────  │
│  ╭ ۲۵ مگابایت          ۴۸ گیگابایت ╮     │  storage: used · free (AD24)
│  ╰ ↻ ۳۶ فایل در صف ─────────────────╯    │  queue line, deliberately no bar
│  ۳۶ فایل در صف دانلود · ۲۵۰ از قبل…      │  notice, in place, directly below
│  ── روی این دستگاه ───────────────────   │
│  ╭ card: پرهیزگار · مرتل ۴۸ ═══════ 100%│  one card per edition
│  │  ۱۲ مگابایت · ۲۸۶ از ۲۸۶     حذف همه │
│  │  ▸ سورۀ ۲ · ۲۸۶ از ۲۸۶          حذف │  one row per requested scope
│  ╰──────────────────────────────────────╯
│  ── قاری‌ها ────────────────────────────  │
│  [همه] [ایران] [مصر] [عربستان] …         │  region chips, "همه" always present
│  ╭ ▢ محمد صدیق منشاوی              (⤓) ╮ │  tap → voice sheet
│  │    ۲ نسخه · ۱۹۲ کیلوبیت            │ │
│  │    ۷۴ آیه روی دستگاه · ۹ مگابایت     │ │  only when something is held
│  │    ▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬  │ │  CoverageBar, fills from the start edge
│  ╰──────────────────────────────────────╯
└─────────────────────────────────────────┘

Voice sheet (GlassSheet, body = VoiceSheetContent):
  ▢  منشاوی            ۲ نسخه
  ── نسخه ──  [مرتل][مجوّد]                     GlassSegments, style labels (AD26)
             ۱۲۸ کیلوبیت · آیه‌به‌آیه            the resolved edition, in prose
  ── محدوده ──  [کل قرآن][سوره][جزء][صفحه]       GlassSegments, RangeUnit
  ① ② ③ ④ ⑤ …  (grid, coverage-tinted)          tap = start, tap = end; capped at
  ░░░ fade ░░░                                   spanAreaMax, own scroll, bottom fade
  سورۀ ۲ تا ۵                            پاک کردن
  ۷۸۲ آیه
  ۲۸۶ آیه از قبل روی این دستگاه است              honest about a no-op
  [دانلود · حدود ۸۴ مگابایت]                    one filled action, never scrolls away
```

## 4. Tasks

- [x] **1.** `domain/download/RangeUnit.kt` — the four units, and `resolve()` into a
  `DownloadScope` + ayah count. Page bounds arrive as a parameter so `domain/` stays Android-free
  and the mushaf table never gets copied.
- [x] **2.** `domain/download/VerseCoverage.kt` — a done-verse set that answers per-surah, per-juz
  and per-page completeness.
- [x] **3.** `ReciterInfo.styles()` + `editionForStyle()` (AD19) in `domain/download/DownloadModels.kt`.
- [x] **4.** `DownloadDao.observeDoneVerses(editionKey)` + `observeEditionHoldings()` +
  `DownloadManager.doneVerses()` / `observeHoldings()` / `freeBytes()` (AD23, AD24).
- [x] **5.** `DownloadsViewModel` — tabs, query, region filter, open voice, style, unit, span,
  resolved scope, coverage, holdings per reciter.
- [x] **6.** `DownloadsScreen` — header search, `GlassSegments` tabs, storage card, library cards,
  voice list with region chips, `VoiceSheetContent`.
- [x] **7.** Strings: `values/strings.xml` (fa) + `values-en/strings.xml` for every new label,
  including the six style names and the three plural counts.
- [x] **8.** Tests: `DownloadRangeTest`, `VerseCoverageTest`, and the `styles()`/`editionForStyle()`
  rules in `DownloadDomainTest`.
- [x] **9.** Rewrite `DownloadsScreenshotTest` for the new state; capture library and voices in
  both themes and both locales, plus the open voice sheet with a partial span (fa/light and
  en/dark).
- [x] **10.** Docs: `../DESIGN.md` §10.5 rewritten (+ §5.5 for `DownloadsGeometry`), `../../AGENTS.md`
  download rules updated (the juz-collapse rule is retired), `../summary.md` status + pitfalls.
- [x] **11.** Gates: `./gradlew assembleDebug testDebugUnitTest --no-build-cache` → **zero Kotlin
  warnings**, 531/531 tests green.

## 5. Verification gates

```sh
export JAVA_HOME=/usr/local/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home
./gradlew assembleDebug testDebugUnitTest --no-build-cache   # zero Kotlin warnings
```

On-device use in both themes and both locales is the owner's check — this repo has no device, and a
green build is not a visual sign-off.

## 6. Progress log

- **2026-11-30** — Plan opened. The two catalogue facts that set the design were measured rather than
  assumed: all 49 verified editions are ayah-granularity (so the screen's juz branch is unreachable
  code that also misrepresents the product), and three reciters publish one style from two archives
  (so an edition-per-chip picker offers a choice no reader can make). Hizb is deferred at AD21 with
  the reason recorded, not dropped.
- **2026-11-30** — Implemented. `RangeUnit`/`VerseCoverage` are pure and carry the whole span
  arithmetic, so the screen has no juz conditional and the view model owns only the mushaf adapter.
  The DAO grew two projections (`EditionHolding`, `DoneVerseRow`) and no table: coverage is derived
  from `done` rows, so the schema did not move.
- **2026-11-30** — Screenshot review found five things the code review could not: (1) the list rows
  were invisible in every capture because `oceanEntrance` starts at `alpha = 0` and the shutter fired
  before the stagger settled — the test now advances the main clock past it, which is a defect in the
  *gate*, not the screen; (2) the storage card drew a full bar under "Storage used" for a queue, which
  reads as "storage full" — the bar is gone and the queue is one line with a `sync` glyph; (3) the
  empty library's only way out was a `GlassChip`, which the design system defines as a *filter* — it
  is now the filled action; (4) the region row had no "همه" until a filter was already active, so a
  reader on a filtered list had no visible way back; (5) `LinearProgressIndicator` fills from the left
  in RTL, so a 5%-held voice drew its fill at the end of the track — `CoverageBar` fills from the
  start edge.
- **2026-11-30** — Two layout decisions changed while looking at the captures. The sheet's span grid
  is capped at `DownloadsGeometry.spanAreaMax` and scrolls on its own: with 114 surahs the estimate
  and the download button were 600 dp below the fold, so the one control that must never leave the
  screen did. Its bottom edge fades (`DstOut`) instead of slicing a row in half, which read as a
  clipping bug. Both are tokens, not literals (`DESIGN.md` §5.5).
- **2026-11-30** — Gates: `assembleDebug` + `testDebugUnitTest --no-build-cache` green with **zero
  Kotlin warnings**, **531/531** tests. Captures in `app/build/screenshots/`: library and voices in
  both themes and both locales, the empty library, a search-narrowed list, and the voice sheet with a
  partial span in fa/light and en/dark. On-device use in both themes and both locales is still the
  owner's check — a green build is not a visual sign-off.
