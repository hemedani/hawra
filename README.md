# Hawraa · حوراء

**An Android-only, offline-first Quran application built for exceptional readability and complete activity tracking.**

Hawraa is a native Kotlin + Jetpack Compose Quran app with a companion Deno + MongoDB backend (Lesan). It ships the whole mushaf — 604 pages, 6,236 verses, 114 surahs — with Uthmani text, separately colorable letters and diacritics, Persian translations, verse-by-verse recitation with 31 reciters, spoken translations, offline downloads, custom recitation patterns, and a reading/listening history that syncs in the background. On top of that it adds a fully offline **advanced Quran search engine** (Arabic-aware normalization with boolean, phrase, proximity, fuzzy, field and safe-regex queries) and **The Voyage**, a hand-drawn activity dashboard that turns your reading sittings into charts.

The app is free, has no ads and no in-app purchases, and is designed for Persian-first RTL use while supporting English and Arabic.

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)
[![Platform: Android](https://img.shields.io/badge/Platform-Android%2010%2B-brightgreen.svg)](#)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.4.21-blueviolet.svg)](#)
[![Deno](https://img.shields.io/badge/Backend-Deno%202%20%2B%20Lesan-black.svg)](#)

<p align="center">
  <img src="mobile/android/store/cafebazaar/screenshots/01-home.png" width="200" alt="Hawraa home screen" />
  <img src="mobile/android/store/cafebazaar/screenshots/02-reader.png" width="200" alt="Hawraa mushaf reader" />
  <img src="mobile/android/store/cafebazaar/screenshots/10-search.png" width="200" alt="Hawraa advanced search" />
  <img src="mobile/android/store/cafebazaar/screenshots/11-stats.png" width="200" alt="Hawraa Voyage activity charts" />
  <img src="mobile/android/store/cafebazaar/screenshots/03-recitation.png" width="200" alt="Hawraa recitation playback" />
</p>

---

## Table of contents

- [Why Hawraa](#why-hawraa)
- [Features](#features)
- [Screenshots](#screenshots)
- [Tech stack](#tech-stack)
- [Repository layout](#repository-layout)
- [Architecture](#architecture)
- [Data model and API](#data-model-and-api)
- [Getting started — developer guide](#getting-started--developer-guide)
  - [Prerequisites](#prerequisites)
  - [1. Clone and inspect](#1-clone-and-inspect)
  - [2. Run the backend](#2-run-the-backend)
  - [3. Build the Android app](#3-build-the-android-app)
  - [4. Test on a physical phone](#4-test-on-a-physical-phone)
  - [5. Run tests and quality gates](#5-run-tests-and-quality-gates)
  - [6. Content, fonts, and audio catalogues](#6-content-fonts-and-audio-catalogues)
  - [7. Release and store publishing](#7-release-and-store-publishing)
- [Development workflow and conventions](#development-workflow-and-conventions)
- [Troubleshooting](#troubleshooting)
- [Current status and roadmap](#current-status-and-roadmap)
- [License](#license)
- [Credits and third-party notices](#credits-and-third-party-notices)

---

## Why Hawraa

Most Quran apps treat the page as a fixed image or a simple text list. Hawraa starts from two product pillars:

1. **Exceptional readability.** A continuous mushaf scroll in Uthmani script, six selectable Quran faces, independent colors for letters, diacritics, and waqf (pause) signs, silent-letter muting, and an Iranian-inspired ornament system. Every `ayah` is shown together with its translations and commentary layers.
2. **Complete activity tracking.** Every reading session and listening sitting — which verses, when, with which reciter, preset, ambient sound, volume, and enhancer curve — is recorded locally first, then synced to the backend. Reading is never blocked by the network.

The project is developed incrementally over weeks, with frequent testing on a physical Android device. The current release is **v0.4.0** (`versionCode 4`), which adds the offline advanced search engine and The Voyage activity dashboard.

---

## Features

### Mushaf reading

- **The complete mushaf bundled offline**: 604 pages, 6,236 verses, 114 surahs in Uthmani script.
- **One continuous scroll** with no pager or page-turn chrome; the opaque reading surface runs full-bleed under a floating frosted header.
- **Three derived ink layers** — letters, phonetic marks, and waqf signs — rendered from the same shaping tables so they register exactly. Letters and diacritics are independently colorable.
- **Six Quran faces**: Scheherazade New, Noto Naskh Arabic, Lateef, Harmattan, Vazeh (واضح), and Vazeh 2 (واضح ۲). Each face is split at build time into `letters`, `marks`, and `waqf` layers.
- **Silent-letter muting** using a marker, sun-letter rule, and lexicon; muted letters preserve the chosen ink's alpha.
- **Waqf color semantics**: halt, carry-on, either-is-correct, and prohibited-stop signs have their own three-ink family.
- **Multiple translations simultaneously**: Ansarian and Maleki are wired as bundled Persian translations; Fooladvand, Khorramshahi, and Muyassar (Arabic tafsir) are downloadable, sha256-verified content packs. Spoken translation audio (guya) is also supported.
- **Single-verse selection** with a floating preset chooser: tapping a verse or one of its layers selects it; tapping a preset starts that preset's recipe from the selected verse.
- **Quick Move / Mushaf Atlas**: type `115`, `53:12`, «نجم ۱۲», «کهف», «جزء ۵», or «آیه ۵» — the field parses pages, surahs, juz, hizb, and ayat across Persian/Arabic/English input, with a true-scale map of surahs, juz, and hizb boundaries and a page ruler.
- **Guide and glossary**: a glyph-level reference for Quranic signs and symbols in Persian, English, and Arabic, with real split-font previews and examples.

### Advanced Quran search

A fully offline, pure-Kotlin search engine (`domain/search/`, no network, no Android imports) reached from a **search bubble in the Home and reader headers**.

- **Four modes** — simple, exact phrase, advanced query, and regex — with an options sheet for normalization profile, scope, sort, and fuzziness, plus a **visual query builder** with a live preview.
- **Arabic-aware normalization** in four profiles (`STRICT`, `DIACRITICS`, `ORTHOGRAPHIC` default, `EXTENDED`) that fold alef/hamza/ya/kaf/ta-marbuta and strip harakat and rasm marks, while keeping a per-character original-offset map so **highlights always land on the untouched Uthmani text**.
- **An expressive query language**: `AND` / `OR` / `NOT` / `!`, parentheses, implicit AND, `"exact phrases"`, `*` / `?` wildcards, `~N` fuzzy matching, `NEAR/N` proximity, fields `surah:` / `juz:` / `hizb:` / `page:` / `ayah:` (numbers, names, ranges, lists), and `/regex/`.
- **Reference parsing** for `2:255`, «البقرة ۲۵۵», `Baqarah 255` and similar forms.
- **Safe regex** through [RE2/J](https://github.com/google/re2j) — linear-time matching with a match cap, a time budget, and typed syntax errors, so a bad pattern can never hang the app.
- **Ranked results with cancellation**: an in-memory inverted index built once per process from the bundled content (cold build well under a second; warm word/phrase queries in ~0.3–2 ms), with a summary card showing a **114-bar surah distribution**, match-kind badges, the full verse highlighted behind the ink, and optional translation match blocks.
- **Scopes** across the Arabic text, surah names, and any installed translations; content-pack changes rebuild the index automatically.
- **Search history**: recent and saved named queries (with their full option snapshot) in a dedicated DataStore.
- **An in-screen manual** — a help bubble opens a full guide covering the modes, the query language, normalization, badges, the builder, limits, and tappable examples.

### Recitation and audio

- **31 reciters**, including Shakernejad (the default, verse-by-verse), Parhizgar, Jafarpour, Minshawi, Husary, Abdulbasit, AlMuiqly, and many more; plus spoken translations in Persian, English, and Turkish.
- **Verse-by-verse playback** with follow-along highlighting, speed controls, repeat-ayah, play-until boundaries, and background playback through a Media3 `MediaSessionService`.
- **Recitation presets**: automatic recipes such as *verse → Ansarian → Maleki → verse again*, or manual sessions that arrange the page and let the reader recite at their own pace.
- **Per-preset coverage ledger** showing exactly which ayat have been covered, with monotonic sync so two devices converge.
- **Offline downloads** from a server-built manifest, verse by verse, by surah, juz, hizb, page, or range; resumable `.part` downloads, size checks, integrity guards, and local-first playback from `filesDir`.
- **Audio origin chain**: our backend mirror first, then the edition's own archive, then a cross-archive partner. `ERROR_CODE_IO*` failures fall over per verse; the winner is remembered; the UI names the fallback origin when applicable.
- **Auto-cache on play** for recitation and spoken layers: anything you hear is kept on the device, and the second listen never touches the network.
- **Ambient sound and tone controls**: forest and other ambient beds, volume, and an enhancer curve, snapshotted into history rows.
- **Background playback** with lock-screen and headset controls.

### History, accounts, and sync

- **Reading ledger** for browsing: minutes, streaks, and "continue reading" on Home.
- **History is one row per sitting**, not one row per play/pause press. Automatic recipes file a row when a completed cycle finishes; manual sessions file when the reader marks a verse with the Read-Up-To ruler.
- **History detail** with start/end pages, reciter, pattern, sound snapshot, counters, and resume.
- **Offline-first sync**: every user action writes to Room first; WorkManager uploads in batches with idempotent `clientId`s.
- **Account gate and guest mode**: readers can enter without an account, keep local presets and history, then sync them on first sign-in/register. Only a server refusal may sign out a device — a network failure keeps the cached session.
- **Email/password accounts** with PBKDF2-HMAC-SHA256 (210,000 iterations), constant-time verification, and privacy-preserving credential errors.
- **Server-side history restore** and preset pull on launch/sign-in.

### Activity statistics — The Voyage

**The Voyage (سیاحت‌نامه / سجلّ الرحلة)** is a pushed page inside History, opened from the header's **insights** bubble or by tapping the summary card. A pure domain model (`domain/activity/ReadingVoyage.kt`) derives every figure from the **same completed pattern sittings** the History list draws — **nothing is stored**, "today" comes from an injected `Clock`, and the scope is footnoted on the page.

- **Five hand-drawn `Canvas` instruments**, each answering a different question, plus a hero card and an empty state. All read theme tokens and `StatsGeometry`, so they re-theme and re-localise, and the tide and strand mirror under RTL.
  - **Hero** — total time, a coverage ring, and fact tiles for days, streak, and best day.
  - **The tide** (`نبض روزها`) — a 12-week swell, one crest per day; tap or drag to scrub a day's readout.
  - **The mushaf ring** (`حلقهٔ مصحف`) — 114 surah rays true-scale by ayah count, session arcs, 30 juz ticks, and coverage of surahs/juz/pages.
  - **The clock rose** (`ساعت تلاوت`) — 24 hour petals with a glowing peak tip and day-part bars for *when* you read.
  - **The pearl strand** (`رشتهٔ نشست‌ها`) — one pearl per sitting, sized by duration, for sitting length and continuity.
  - **The rivers** (`رودها`) — a streamgraph of pattern shares, with favourite reciter, average speed, and ambience tiles.
- **Gold `mark` always means the reader's own seal** (a manual sitting), never an accent; coverage is a union so a repeated page never counts twice.
- Every chart carries a content description for accessibility.

### Design and accessibility

- **Glass design language**: an ambient canvas, floating frosted chrome, a single dock combining mini-player and navigation, and a dedicated reading surface that never mixes glass with scripture.
- **Persian, English, and Arabic locales** with per-app locales; scripture is always RTL regardless of app locale; chrome follows the locale.
- **Light, dark, and system themes**, with install defaults pinned by tests (dark theme, forest ambient bed at 25%, Ansarian + Maleki layout, Shakernejad voice).
- **Motion gated by `useMotionEnabled()`** (OS reduced motion × in-app preference), custom haptics, and no blur dependency on API 29–30.
- **No hardcoded colors, radii, or strings** in UI code; all tokens live in `ui/theme/` and all user-facing text in `values/`, `values-en/`, `values-ar/`.

---

## Screenshots

| | |
|---|---|
| ![Home](mobile/android/store/cafebazaar/screenshots/01-home.png) | ![Reader](mobile/android/store/cafebazaar/screenshots/02-reader.png) |
| Home — reading summary, verse of the day, live sea background | Reader — Uthmani text with dual translations |
| ![Recitation](mobile/android/store/cafebazaar/screenshots/03-recitation.png) | ![Guide](mobile/android/store/cafebazaar/screenshots/04-guide.png) |
| Recitation — live verse seal and preset chooser | Guide — Quranic signs and symbols |
| ![Settings](mobile/android/store/cafebazaar/screenshots/05-settings.png) | ![Fonts](mobile/android/store/cafebazaar/screenshots/06-fonts.png) |
| Settings — the single tuning surface | Font gallery — six Qran faces with live previews |
| ![Downloads](mobile/android/store/cafebazaar/screenshots/07-downloads.png) | ![History](mobile/android/store/cafebazaar/screenshots/08-history.png) |
| Downloads — library, recitation voices, and spoken media | History — sittings with pattern and sound snapshots |
| ![Quick Move](mobile/android/store/cafebazaar/screenshots/09-quick-move.png) | ![Search](mobile/android/store/cafebazaar/screenshots/10-search.png) |
| Quick Move — command line and Mushaf Atlas | Advanced Search — highlighted results and surah distribution |
| ![The Voyage](mobile/android/store/cafebazaar/screenshots/11-stats.png) | |
| The Voyage — hand-drawn reading and completion charts | |

All store screenshots live in [`mobile/android/store/cafebazaar/screenshots/`](mobile/android/store/cafebazaar/screenshots/). Raw JVM captures are generated by the screenshot tests into `mobile/android/app/build/screenshots/`.

---

## Tech stack

| Layer | Choice | Notes |
|---|---|---|
| Mobile language | **Kotlin 2.4.21** with AGP 9.5.1 built-in Kotlin | Do not apply `org.jetbrains.kotlin.android` |
| UI | **Jetpack Compose** + Material 3 (BOM 2026.09.00) | Native Android only; no Flutter, React Native, or WebView UI |
| Local store | **Room 2.8.5** | Source of truth; offline-first |
| DI | **Hilt 2.60.1** (KSP 2.3.13) | |
| Sync | **WorkManager 2.12.0** + Ktor client 3.6.1 | Batched, idempotent, never blocks UI |
| Audio | **Media3 / ExoPlayer 1.11.1** | Background `MediaSessionService` |
| Settings | **DataStore Preferences 1.3.0** | Account identity kept in a separate DataStore |
| Search regex | **RE2/J 1.7** (`com.google.re2j:re2j`) | Linear-time matching for the offline search engine (ReDoS-safe, ~150 KB) |
| Serialization | kotlinx-serialization 1.13.0 | |
| Android SDK | minSdk 29, targetSdk 36, compileSdk 37 | Android 10+ |
| Backend runtime | **Deno 2.8.x**, strict TypeScript, no `any` | |
| Backend framework | **Lesan** (`jsr:@hemedani/lesan@^0.2.3`) | The owner's own framework |
| Database | **MongoDB** | Default `mongodb://127.0.0.1:27017/`, database `hawraa` |
| Auth | JWT (HS512, 90-day expiry) in the `token` header | No `Bearer` prefix |
| Screenshot tests | **Robolectric 4.15.1** native graphics | Real Skia + HarfBuzz + bundled fonts on the JVM |

Version pins are in [`mobile/android/gradle/libs.versions.toml`](mobile/android/gradle/libs.versions.toml) and [`back/deno.json`](back/deno.json).

---

## Repository layout

```text
Hawraa/
├── AGENTS.md                    # product invariants and cross-cutting rules
├── LICENSE                      # MIT license for the source code
├── README.md                    # this file
├── docs/
│   └── ROADMAP.md               # phased, cross-sector plan
├── back/                        # Lesan backend (Deno + MongoDB)
│   ├── AGENTS.md                # backend conventions (authoritative)
│   ├── mod.ts                   # entry point: Lesan app, Mongo, models, acts, server
│   ├── deno.json                # tasks, aliases, fmt/lint config
│   ├── seed.ts                  # catalogue seed runner
│   ├── Dockerfile               # development and production stages
│   ├── content/                 # static Quran structure tables (no sacred text)
│   ├── models/                  # user, readingSession, reciter, edition, preset...
│   ├── src/                     # acts grouped by domain
│   ├── tools/                   # bootstrap, mirror, manifest vectors
│   ├── utils/                   # JWT, auth guards, indexes, projections, errors
│   ├── docs/                    # backend summary, plans, prompts
│   ├── declarations/            # generated types — never commit
│   └── uploads/                 # static uploads and mirrored audio (gitignored)
└── mobile/
    └── android/                 # native Android app
        ├── AGENTS.md            # mobile conventions (authoritative)
        ├── docs/
        │   ├── summary.md       # orientation and current status
        │   ├── DESIGN.md        # UI/UX contract — read before any UI work
        │   ├── RELEASE.md       # signing, release checklist, store publishing
        │   ├── local-testing.md # phone-to-Mac backend checklist
        │   ├── audio-pipeline.md# download, cache, playback brief
        │   ├── plans/           # numbered plans and progress logs
        │   └── prompts/         # original briefs
        ├── store/               # CafeBazaar listing, screenshots, store tools
        ├── tools/               # offline asset/font/content build tooling
        └── app/
            └── src/
                ├── main/
                │   ├── assets/quran/     # bundled mushaf and catalogues
                │   ├── assets/licenses/  # font and icon notices
                │   ├── kotlin/ir/hawraa/quran/
                │   └── res/              # fa/en/ar strings, fonts, themes
                ├── debug/                # debug manifest (cleartext HTTP)
                ├── release/              # release manifest + network security config
                └── test/                 # JVM unit tests and screenshot tests
```

---

## Architecture

### Android app

The app is a single-activity Compose application with a strict layered structure under `ir.hawraa.quran`:

```text
app/src/main/kotlin/ir/hawraa/quran/
├── HawraaApp.kt            # @HiltAndroidApp + WorkManager Configuration.Provider
├── MainActivity.kt         # edge-to-edge Compose entry point
├── core/                   # notices, haptics, text folding, audio tracing
├── data/
│   ├── local/              # Room database, entities, DAOs — source of truth
│   ├── download/           # manifest → queue → filesDir, auto-cache, repair
│   ├── remote/             # LesanClient (Ktor), auth API, wire DTOs
│   ├── repository/         # single-owner repositories; screens never touch DB/network
│   ├── recitation/         # Media3 engine, speech engine, source routing
│   ├── audio/              # ambient tone, enhancer, playback effects
│   ├── media/              # spoken translation catalogue and audio source
│   ├── preset/             # preset player and wire models
│   ├── quran/              # content, mushaf index, content packs
│   ├── search/             # SearchRepository (cached index, off-main, cancellable) + SearchHistoryStore
│   └── sync/               # WorkManager worker, sync engines, monitor
├── domain/                 # pure Kotlin models and logic — no Android imports
│   ├── search/             # the offline engine: ArabicNormalizer, tokenizer, parser/AST, reference
│   │                       #   parser, fuzzy + RE2/J matchers, SearchIndex, ranked SearchEngine
│   └── activity/           # ReadingVoyage / ReadingVoyageCalculator — derived stats, nothing stored
├── di/                     # Hilt modules
└── ui/
    ├── theme/              # all design tokens and typography
    ├── navigation/         # HawraaNavHost
    ├── components/         # glass surfaces, sheets, dock, notices, player parts
    ├── quran/              # QuranText (incl. behind-the-ink highlights), ornaments, page frame, play seal
    ├── recitation/         # now-playing store, playback service, transport
    └── screens/            # auth, home, reader, history (+ the Voyage stats page), settings, guide,
                            #   downloads, presets, user, onboarding, glossary, search
```

Key principles:

- **Screen state is ViewModel-driven**; screens never read the database or network directly.
- **Pure domain logic** (session tracking, recitation queues, download scopes, preset arrangement, quick-move parsing) lives in `domain/` with no Android imports and is unit-tested.
- **Offline-first writes**: Room is the source of truth; sync state moves `pending → syncing → synced | failed` and failures are swallowed from the UI.
- **Design tokens only**: no raw colors, dp values, or strings outside the theme and string resources.
- **Screenshots are the visual gate**: UI changes are not done until Robolectric renders them in both themes and both locales.

### Backend (Lesan)

The backend is a Lesan application on Deno 2 + MongoDB. `mod.ts` connects to Mongo, instantiates every model, ensures indexes, registers every domain's acts, and starts the HTTP server.

```text
back/
├── mod.ts              # entry point and single wiring point
├── models/             # one model file per collection
├── src/                # one folder per act: mod.ts + *.val.ts + *.fn.ts
├── content/            # immutable Quran structure tables (surahs, ayat, juz)
├── src/recitationAudio/# audio mirror engine, bootstrap, scope parser, container checks
├── tools/              # operational commands (not HTTP acts)
├── utils/              # context, JWT, auth preActs, indexes, projection, password
├── uploads/            # static files; mirrors are written here by explicit commands
└── declarations/       # generated types — never edit or commit
```

Hard backend rules:

- **The server never stores sacred Quran text or translation/commentary content.** It stores activity, references, and catalogue metadata. Text is referred to by a stable key such as `fa.ansarian` or `al-mizan`.
- **Every act** is registered under the real model it operates on, with a validator written before the implementation.
- **Ownership is part of every query filter**: `_id` or natural key plus `user._id`, derived from the authenticated context.
- **Idempotency is mandatory**: `clientId` (UUID) is the unique key for synced rows, and retries must never duplicate.
- **Timestamps are epoch milliseconds; durations are integer seconds.**
- **Audio mirror is an explicit cache, not the source of truth**: written only by `deno task bootstrap`, `deno task audio-mirror`, or the token-guarded `prepareAudio` act.

### Sync and offline flow

```text
User action
   │
   ▼
Room (local source of truth)
   │  pending row
   ▼
WorkManager SyncWorker
   │  POST /lesan { model, act, details: { set, get } }
   │  token header
   ▼
Lesan act → MongoDB
   │  idempotent merge on clientId / natural key
   ▼
Synced / failed → retry in background; UI never blocked
```

Reading sessions are append-only after finalization. Presets use last-write-wins on `updatedAtMs`. Preset progress merges monotonically (`$max` / `$min`). Preset sittings merge events by `clientId` and `$max` the terminal booleans.

### Typography and content pipeline

The mushaf text is never fetched or edited at runtime. It is built offline:

```sh
cd mobile/android
python3 tools/build-quran-assets.py   # Tanzil/QPC data → assets/quran/pages-v2.json
python3 tools/build-quran-fonts.py    # source faces → quran_<face>_{letters,marks,waqf}.ttf
```

- The QPC source is re-encoded at build time to the reference mushaf's open tanwin forms and the 68 prohibited-stop signs are attached from `tools/waqf_mamnu.py`.
- Each face is split into three ink layers using only feature-reachable GSUB lookups. Spans and mark stripping were measured and rejected because they break shaping or cannot color zero-width marks.
- Vazeh is a proprietary face bundled by the owner's request; its notice is at `mobile/android/app/src/main/assets/licenses/Vazeh-NOTICE.txt`.
- Maleki is wired as a second bundled translation through the drop-file contract at `mobile/android/tools/content/fa.maleki.txt`. If the file is absent, the build bundles Ansarian only and the dual layout degrades gracefully. The builder refuses partial layers: a dropped file must contain exactly 6,236 verses.

### Audio pipeline

The audio subsystem exists to satisfy one promise: **anything the reader hears is kept on the device, and the second listen never touches the network.**

- **Durable downloads** live in `filesDir/recitation/` and are owned by `DownloadManager` + the `downloads` table (primary key `(editionKey, fileKey)`).
- **Streaming cache** lives in `cacheDir/recitation-audio/` with a 200 MB LRU cap via Media3 `SimpleCache`.
- The server's manifest is the authority; a local manifest is built only when the server fails within a 1.2 s budget. A generated vector fixture pins the client and server path arithmetic together.
- Playback resolves disk first, then a remembered working origin, then the queue URL, then alternates. Only `ERROR_CODE_IO*` failures trigger fail-over; the verse restarts at zero; a dead host is skipped for 5 minutes.
- A corrupt or HTML-200 download is discarded and streamed instead of silencing a verse forever.
- Spoken translations (guya) use the same queue, cache, fallback, and retry rules through `MediaAutoCache`.

---

## Data model and API

### Backend collections

| Model | Purpose | Key fields |
|---|---|---|
| `user` | Reader account and owner of all user rows | `email` (unique sparse, normalized), password hash/salt/iterations, display name, `setting`, role, status |
| `readingSession` | One reading or listening session, append-only after finalization | `clientId`, started/ended times, surah/ayah and page ranges, duration seconds, mode, setting snapshot |
| `reciter` | A reciter | `key`, localized names, sort order, active flag |
| `recitationEdition` | One audio edition of a reciter | `key`, style, granularity (`ayah`/`surah`/`juz`), URL template, availability, source attribution |
| `mediaEdition` | Verse-tied non-tilāwa media (guya, future video/images) | `key`, content type, granularity, URL template, language, `textKey`, narrator, mirror template |
| `audioFile` | One mirrored audio file on this server | `(editionKey, fileKey)`, coordinates, relative path, measured bytes, sha256, status, attempts |
| `preset` | A user's recitation pattern | `clientId`, name, `mode` (`automatic`/`manual`), `steps[]`, `reciterKey`, auto-advance, default/archived flags, revision, `updatedAtMs` |
| `presetAyahProgress` | Coverage ledger per (user, preset, ayah) | coordinates, plays, listened seconds, first/last timestamps, last kind |
| `presetSession` | One history row per sitting | `clientId`, pattern snapshot, mode, range, active seconds, counters, sound snapshot, capped `events[]`, status |

### Wire format

All calls are `POST /lesan` — **not** `/` — with a JSON body:

```json
{
  "model": "readingSession",
  "act": "syncReadingSessions",
  "details": {
    "set": { "sessions": [] },
    "get": {}
  }
}
```

- The server responds with `{ "success": true|false, "body": ... }`.
- Authentication is a JWT in the **`token` header**, with no `Bearer` prefix.
- `get` is a constrained projection; omit it when empty rather than sending `null`.
- The account acts `user/register`, `user/login`, and `user/me` are the only acts whose error message text is read by the UI.

### Main act groups

| Group | Acts |
|---|---|
| Accounts | `user/register`, `user/login`, `user/me`, legacy `user/registerDevice`, bootstrap `user/tempUser` |
| Reading tracking | `readingSession/syncReadingSessions`, `readingSession/getMyReadingHistory` |
| Catalogue | `reciter/gets`, `reciter/get`, `recitationEdition/gets`, `recitationEdition/get`, `recitationEdition/getDownloadManifest`, `mediaEdition/gets`, `mediaEdition/get`, `mediaEdition/getDownloadManifest` |
| Presets | `preset/add`, `gets`, `get`, `update`, `remove`, `count`, `setDefault`, `syncPresets`, `getMyCoverage` |
| Preset history | `presetSession/start`, `logEvent`, `finalize`, `getMyPresetHistory`, `count`, `delete` |
| Coverage | `presetAyahProgress/syncProgress`, `getPresetParts` |
| Audio mirror | `audioFile/getAudioMirrorStatus`, `prepareAudio`, Ghost-only bootstrap/report acts |

> **Search and The Voyage add no new acts.** The search engine runs entirely offline against the bundled `QuranContent` (no server round-trip, no Room schema change), and the Voyage figures are derived on-device from the same `presetSession` sittings History already syncs — nothing new is stored or transmitted.

---

## Getting started — developer guide

### Prerequisites

- **Android:** Android Studio or command-line tools, Android SDK with platforms `android-36` and `android-37.0`, build-tools `36.0.0`, and platform-tools. A device or emulator running Android 10 (API 29) or newer.
- **JDK 17+** (the project targets Java 17; the owner uses Homebrew OpenJDK 21/22).
- **Deno 2.8.x** on `PATH`.
- **MongoDB** running locally on `127.0.0.1:27017` (or a configured `MONGO_URI`).
- **Python 3** with Pillow, fontTools, and uharfbuzz only if you regenerate content/fonts or store assets.
- **macOS note:** `dl.google.com` is blocked on the owner's machine. Gradle repositories are ordered `mavenCentral()` first, then the Aliyun Google mirror. Do not reorder them or "fix" them back to `google()` only; the backend/README instructions reflect the working configuration.

### 1. Clone and inspect

```sh
git clone https://github.com/hemedani/hawra.git
cd hawra
```

Read the sector guidance before making changes:

- [`AGENTS.md`](AGENTS.md) — product invariants and cross-cutting rules
- [`mobile/android/AGENTS.md`](mobile/android/AGENTS.md) — Android rules and UI non-negotiables
- [`mobile/android/docs/DESIGN.md`](mobile/android/docs/DESIGN.md) — the UI/UX contract
- [`back/AGENTS.md`](back/AGENTS.md) — Lesan conventions and backend rules
- [`mobile/android/docs/summary.md`](mobile/android/docs/summary.md) and [`back/docs/summary.md`](back/docs/summary.md) — orientation and current status

### 2. Run the backend

```sh
cd back
cp .env.example .env
# Edit .env if your MongoDB or port differs.
deno task dev
```

The playground is at `http://localhost:1407/playground`. `deno task start` prints both localhost and private LAN URLs so a physical phone can reach the Mac.

Environment variables (see `back/.env.example`):

| Variable | Default | Purpose |
|---|---|---|
| `MONGO_URI` | `mongodb://127.0.0.1:27017/` | MongoDB connection string |
| `DB_NAME` | `hawraa` | Database name |
| `APP_PORT` | `1407` | HTTP port (owner's other projects use 1370, 1404, 1405, 1406, 8080, 8090) |
| `ENV` | `development` | `development` enables the playground |
| `TOKEN_KEY` | dev value | JWT signing key — change in any non-local deployment |
| `ADMIN_TOKEN` | unset | Enables the `prepareAudio` act; unset means the act refuses |

Seed the recitation catalogue (idempotent):

```sh
deno task seed
```

Mirror audio for the first five mushaf pages (dev profile) or the full Quran:

```sh
deno task bootstrap                         # pages 1–5 (1:1–2:29), every category
deno task bootstrap --profile=full --dry-run# inspect file count and size first
deno task bootstrap --profile=full          # full production pull (~58 GB, 361,688 files)
```

> Bulk mirroring is an explicit command, never a boot hook. The full pull is large; provision disk, inodes, and egress accordingly. Re-running is resumable and skips already-stored files.

Useful backend commands:

```sh
deno task check                 # deno check mod.ts
deno task lint                  # deno lint
deno task fmt                   # deno fmt
deno task test                  # deno test --allow-all content/ src/ utils/
deno task manifest-vectors      # regenerate Android test vectors after layout changes
deno task audio-mirror --edition=<key> --scope=surah:1
```

Scope syntax for `audio-mirror`: `surah:N`, `juz:N`, `ayah:S:A`, `range:S:A-S:A`. `--dry-run`, `--limit=N`, and `--concurrency=N` are supported.

### 3. Build the Android app

```sh
cd mobile/android
export JAVA_HOME=/usr/local/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home
./gradlew assembleDebug
```

Output: `mobile/android/app/build/outputs/apk/debug/app-debug.apk`.

Install on a connected device:

```sh
./gradlew installDebug
```

The backend URL is compiled into `BuildConfig.SERVER_URL` from `mobile/android/local.properties` (untracked) or `-Phawraa.baseUrl=…`:

```properties
sdk.dir=/Users/<you>/Library/Android/sdk
hawraa.baseUrl=http://192.168.1.111:1407
```

- **The value is an origin, not an endpoint.** The client appends `/lesan`. Do not add `/lesan` to `hawraa.baseUrl`.
- Default is `http://10.0.2.2:1407` (the Android emulator's route to the host).
- Debug builds allow cleartext HTTP; release builds whitelist only the configured backend origins in `app/src/release/res/xml/network_security_config.xml`.

Build scripts:

```sh
./build_debug.sh      # debug APK convenience build
./build_release.sh    # signed, R8-minified, resource-shrunk → ./app_release.apk
```

`build_release.sh` refuses an unsigned APK. Signing credentials come from environment variables first, then a gitignored `keystore.properties`. See [`mobile/android/docs/RELEASE.md`](mobile/android/docs/RELEASE.md).

Useful Android commands:

```sh
./gradlew test                       # JVM unit tests + screenshots
./gradlew testDebugUnitTest          # same, debug variant
./gradlew assembleRelease            # release build
./gradlew bundleRelease              # AAB for Google Play
```

### 4. Test on a physical phone

Full checklist: [`mobile/android/docs/local-testing.md`](mobile/android/docs/local-testing.md).

1. Start MongoDB and the backend with `deno task start`. Note the private LAN URL printed by the banner.
2. Allow `deno` through the macOS firewall if needed.
3. Put the Mac's LAN origin in `mobile/android/local.properties`: `hawraa.baseUrl=http://192.168.x.x:1407`.
4. Build and install the debug APK.
5. Open the app and register a throwaway account — registration is the fastest end-to-end connectivity test. Guest mode also works for local-only use.
6. Optional: mirror audio to the Mac with `deno task audio-mirror --edition=parhizgar-murattal-ayah-48 --scope=surah:1` so downloads do not depend on upstream CDNs.

Troubleshooting order:

- "Cannot reach the server": wrong `hawraa.baseUrl`, macOS firewall, different Wi-Fi, or a release build against HTTP.
- "Email or password is incorrect": network is fine; the account is not. Register instead.
- Downloads show nothing: make sure you are signed in (catalogue reads require a token) and the catalogue is seeded.
- Playback is silent after downloading: mirror the scope first; upstream may be blocked.
- Server restarts while mirroring: ensure `--watch-exclude=uploads` is present in the start task.

### 5. Run tests and quality gates

Backend — a backend change is done when all of these pass:

```sh
cd back
deno check mod.ts
deno lint
deno fmt --check
deno test --allow-all content/ src/ utils/
```

Android — a change is done when:

```sh
cd mobile/android
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

For UI changes, inspect the Robolectric captures in `app/build/screenshots/` in both themes and both locales, and run the specific screenshot tests when iterating:

```sh
./gradlew testDebugUnitTest --tests "*ScreenshotTest"
```

The test suite covers domain logic, session tracking, recitation queues, download scopes, local manifests, preset sync/pull, auth, request-body redaction, backup rules, the search engine (normalization/offsets, parser, regex safety, fuzzy, reference, real-corpus accuracy, benchmarks) and the Voyage arithmetic, and screen rendering. Generated captures include Home, Reader, Recitation, Selection, History, The Voyage (stats), Settings, Downloads, Presets, Auth, Onboarding, Guide, Glossary, Quick Move, Search, and notices.

### 6. Content, fonts, and audio catalogues

Only needed when changing source content, fonts, or catalogue layout.

```sh
cd mobile/android
python3 tools/build-quran-assets.py      # mushaf + content packs + catalogue
python3 tools/build-quran-fonts.py       # derive letters/marks/waqf font faces
python3 tools/build-mushaf-index.py      # regenerate mushaf index
python3 tools/verify-recitation-audio.py  # probe recitation URL templates
python3 tools/verify-room-migration.py    # diff hand-written migration SQL vs Room schema
swift tools/render-font-layers.swift     # visual proof of the layer split
```

- **Maleki drop file:** place the licensed text at `mobile/android/tools/content/fa.maleki.txt` as `surah|ayah|text` per line, exactly 6,236 verses, then rebuild the assets.
- **Manifest vectors:** after changing file layout on either backend or client, run `cd back && deno task manifest-vectors` and commit the regenerated `mobile/android/app/src/test/resources/manifest-vectors.json`.
- **Fonts:** do not bundle KFGQPC/QCF fonts; their EULA forbids modification and their word-ligature design cannot color individual marks. Vazeh is proprietary; its redistribution/modification is the owner's responsibility.

### 7. Release and store publishing

The full contract is in [`mobile/android/docs/RELEASE.md`](mobile/android/docs/RELEASE.md). Summary:

1. Bump `versionCode` (always) and `versionName` (semver) in `mobile/android/app/build.gradle.kts`.
2. Update store release notes under `mobile/android/store/cafebazaar/listing/`.
3. Run `./gradlew test`.
4. Run `./build_release.sh` and verify the signer certificate is unchanged.
5. Install `app_release.apk` on a device and smoke-test guest entry, reader, recitation, downloads, settings, and sign-in.
6. Publish with `store/tools/publish_cafebazaar.py` or the store panel.
7. Tag the commit `vX.Y.Z`.

Store assets:

```sh
cd mobile/android
./gradlew testDebugUnitTest
python3 store/tools/make_store_assets.py   # rebuild icon + 1080x1920 screenshots
python3 store/tools/publish_cafebazaar.py status
```

Important:

- The release keystore lives at `~/.hawraa/keys/hawraa-release.jks`, outside the repo. Back it up; losing it prevents updates under `ir.hawraa.quran`.
- Never commit `keystore.properties`, `*.jks`, `*.keystore`, `.env`, `local.properties`, `back/declarations/`, or `back/uploads/`.
- The current CafeBazaar listing is `ir.hawraa.quran`, version `0.2.0`, category Religion (مذهبی).
- Before Google Play: move the backend behind a domain with HTTPS, publish a privacy policy, and add an account-deletion path.

---

## Development workflow and conventions

### Plan discipline

Each sector keeps a living plan and progress record:

- `docs/ROADMAP.md` — cross-sector phases
- `back/docs/summary.md`, `back/docs/plans/NN-*.md`, `back/docs/prompts/NN-*.md`
- `mobile/android/docs/summary.md`, `mobile/android/docs/plans/NN-*.md`, `mobile/android/docs/prompts/NN-*.md`

**Update the plan file after every small task** — tick the box and append a progress-log entry. Precedence is **code > plan > AGENTS.md > docs**; where a document and the code disagree, the code is right and the document is a bug. Fix the document in the same change.

### Code conventions

- **Android:** Kotlin + Compose only; no Flutter, React Native, or WebView UI. AGP 9 built-in Kotlin; do not apply the Kotlin Android plugin. Design tokens only; no literal colors, radii, or spacing outside `ui/theme/`. All user-facing strings in `values/` (Persian, default), `values-en/`, and `values-ar/`, key-for-key identical.
- **Quran integrity:** never modify, reorder, or "correct" Quran text in code. Verse boundaries and markers come from vetted source data. Rendering may style, never alter, the text.
- **Backend:** strict TypeScript, no `any`, `camelCase.ts` filenames. Validator before implementation for every act. Register models in `models/mod.ts` and instantiate them in `mod.ts`. Import model mixins from their own file, not via `@lib`, to avoid cycles. Keep `typeGeneration: true`; never commit generated `declarations/`.
- **Security:** ownership filters always include `user._id`; never trust a client-supplied filter for ownership. Do not log credentials or raw request bodies; debug request tracing redacts `token`, `password`, and `email`.
- **Throwing scripts:** put throwaway scripts in `ignore-scripts/` (gitignored), never in product folders.
- **Commits:** do not commit unless explicitly asked. When asked, follow the repository's Conventional Commits + Gitmoji workflow; never commit secrets or generated files.

### Where to read more

| Document | Contents |
|---|---|
| [`AGENTS.md`](AGENTS.md) | Product invariants, tech stack, offline/sync rules |
| [`mobile/android/AGENTS.md`](mobile/android/AGENTS.md) | Android build quirks, package layout, design non-negotiables |
| [`mobile/android/docs/DESIGN.md`](mobile/android/docs/DESIGN.md) | Visual language, tokens, components, motion, iconography |
| [`mobile/android/docs/summary.md`](mobile/android/docs/summary.md) | Current Android status, feature history, file map |
| [`mobile/android/docs/local-testing.md`](mobile/android/docs/local-testing.md) | Phone-to-Mac setup and troubleshooting |
| [`mobile/android/docs/audio-pipeline.md`](mobile/android/docs/audio-pipeline.md) | Download, cache, playback, fail-over, and known traps |
| [`mobile/android/docs/RELEASE.md`](mobile/android/docs/RELEASE.md) | Signing key, release checklist, CafeBazaar/Play publishing |
| [`back/AGENTS.md`](back/AGENTS.md) | Lesan framework reference, models, acts, auth, audio mirror |
| [`back/docs/summary.md`](back/docs/summary.md) | Backend status, data model, API surface, run commands |
| [`docs/ROADMAP.md`](docs/ROADMAP.md) | Phased roadmap |

---

## Troubleshooting

| Symptom | Likely cause / fix |
|---|---|
| Gradle cannot find AGP/AndroidX | Repository order in `settings.gradle.kts` must be `mavenCentral()` first, then the Aliyun Google mirror; never add Aliyun `public`/`gradle-plugin` mirrors. |
| Gradle refuses to start on Java 8 | Set `JAVA_HOME` to JDK 17+ (`/usr/local/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home` on the owner's Mac). |
| Android SDK component missing | Install platform `android-36`/`android-37.0` and build-tools `36.0.0`; hand-added platforms need `package.xml`. `sdkDownload=false` makes missing components fail fast. |
| App says server unreachable | Check `hawraa.baseUrl` origin (no `/lesan`), firewall, same Wi-Fi, and that you are on a debug build for HTTP. |
| Backend exits at boot | MongoDB is not running or `MONGO_URI` is wrong. |
| Server restarts endlessly while mirroring | Missing `--watch-exclude=uploads` in the start task. |
| Audio downloads but is silent | Mirror the scope first or check upstream connectivity; the client falls back to other origins and names the fallback in the dock. |
| Robolectric tests OOM | The tests raise the fork heap (`2048m`/`1536m`) because the bundled mushaf is ~6.6 MB and screenshots use native graphics. Run with the Gradle wrapper. |
| Release build cannot reach backend | Add the release host to `app/src/release/res/xml/network_security_config.xml`, or move the backend to HTTPS and remove the cleartext exception. |
| UI test screenshot changed unexpectedly | Inspect PNGs in `app/build/screenshots/` in both themes and locales; update the capture test only when the visual change is intentional. |

---

## Current status and roadmap

### Shipped

- Full mushaf reading with six Quran faces, independent letter/diacritic/waqf colors, silent-letter muting, continuous scroll, page/hizb/juz demarcation, and dynamic page header.
- Ansarian + Maleki dual-translation layout; Fooladvand, Khorramshahi, and Arabic Muyassar content packs; spoken translations.
- Verse-by-verse recitation with 31 reciters, background playback, follow-along highlighting, origin fallback, offline downloads, auto-cache, and file repair.
- Presets: automatic recipes and manual sessions, editor, coverage ledger, one history row per sitting, server sync, and history detail/resume.
- Guest mode, account gate, offline-first session cache, and server-side history/preset restore.
- Quick Move command line and Mushaf Atlas; Guide/glossary; Home live sea background; Settings as the single tuning surface; support banner and persistent support card.
- **Offline advanced Quran search**: pure-Kotlin engine (four normalization profiles, boolean/phrase/proximity/fuzzy/field/RE2-regex queries, reference parsing, ranked results with behind-the-ink highlights, surah distribution, recent + saved history, an in-screen manual); search bubbles in the Home and reader headers.
- **The Voyage activity dashboard**: five hand-drawn charts (tide, mushaf ring, clock rose, pearl strand, rivers) plus a hero card, derived on demand from the same completed sittings History lists.
- CafeBazaar v0.2.0 was signed and submitted (in review as of 2026-12-22); the current **v0.4.0** build (search + Voyage) is in development and not yet published.

### Known gaps / next steps

- A verified Persian **verse-by-verse tafsir** bundle is not yet available; the editor and downloads UI state this honestly.
- The Maleki **bundled text** requires the owner-supplied drop file at `mobile/android/tools/content/fa.maleki.txt`; until then the base bundle ships Ansarian and the dual preset degrades to it. Maleki guya audio works regardless.
- A committed backend HTTP/e2e test suite is still pending; current coverage is unit tests plus manual/scripted HTTP smoke tests.
- A cold start with no server has no media catalogue in memory, so spoken translation steps fall back to TTS.
- Settings LWW sync is planned for a later phase. (The Voyage activity dashboard now ships, derived locally from synced sittings; it is not itself a synced aggregate.)
- Google Play readiness: HTTPS backend domain, privacy policy, account deletion path.
- No durable-download eviction ceiling yet; storage is freed when the reader deletes batches.

See [`docs/ROADMAP.md`](docs/ROADMAP.md) and the current summaries for the full plan.

---

## License

The **source code** in this repository is licensed under the **MIT License** — see [`LICENSE`](LICENSE).

Bundled third-party assets are **not** relicensed by MIT and remain under their own terms:

- **Quran text and translations**: Quran text is never modified by code; source data is built offline from vetted sources. Translation texts retain their original rights; Maleki is bundled only from an owner-supplied licensed drop file. Redistributors are responsible for verifying translation and tafsir redistribution rights.
- **Fonts**: Estedad, Scheherazade New, Noto Naskh Arabic, Lateef, and Harmattan are under the SIL Open Font License 1.1 (notices in `mobile/android/app/src/main/assets/licenses/`). **Vazeh / واضح** is proprietary, bundled at the owner's request; see `Vazeh-NOTICE.txt`. The owner is responsible for securing the right to redistribute and modify it. KFGQPC/QCF fonts are deliberately not bundled.
- **Ayah marker icon**: "Rub el Hizb" by Delapouite, from game-icons.net, licensed CC BY 3.0; attribution appears in the app's Settings credits and in `ayah-marker-game-icons.txt`.
- **Recitation and spoken audio**: audio is served from our backend mirror or upstream archives; rights remain with the respective reciters, narrators, publishers, and archives. The catalogue records source names and licence notes per edition.
- **Icons**: Material Rounded icons through `material-icons-extended`; custom drawn glyphs are original to the project.

If you redistribute the app or a derivative, keep these notices and verify the rights for any content pack or font you ship.

---

## Credits and third-party notices

- **App and backend author**: Syd Amir (`hemedani@gmail.com`)
- **Backend framework**: [Lesan](https://jsr.io/@hemedani/lesan) — the owner's own framework
- **Quran text sources**: Tanzil.net and Quran.com / QPC data, used through offline vetted build scripts
- **Translations**: Ansarian (انصاریان), Maleki (ترجمهٔ خواندنی ملکی — drop-file contract), Fooladvand, Khorramshahi, and Arabic Muyassar
- **Recitation archives**: KetabMobin (`asset.nasimrezvan.com`) and Inoor / CRCIS (`apiquran.inoor.ir`)
- **Fonts**: Estedad Project Authors; SIL Global (Scheherazade New, Lateef, Harmattan); Noto Project Authors (Noto Naskh Arabic); Bakh (Vazeh)
- **Ayah marker**: Delapouite / game-icons.net (CC BY 3.0)
- **Support and website**: [lamahat.ir](https://lamahat.ir) · [lamahat.ir/support](https://lamahat.ir/support)

<p align="center">
  <strong>حوراء — قرآن کریم؛ آرام، خوانا و با تلاوت دلخواه شما</strong>
</p>
