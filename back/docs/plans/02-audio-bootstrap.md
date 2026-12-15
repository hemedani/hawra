# Plan 02 — Audio Bootstrap (KetabMobin verse-by-verse sources)

> **This file is both the roadmap and the record.** Work is done by taking the first unchecked box,
> doing it, ticking it, and appending one entry to the [Progress log](#progress-log).
>
> **⚠️ Update this plan after EVERY small task.** Not at the end of a phase, not at the end of a
> session — after each small task: tick the box, log what changed, note any decision.
>
> Where this plan and the code disagree, **the code is right and this file is a bug.**

**Status:** complete and verified 2026-11-30. Dev profile mirrored live (648 files, 18 editions,
0 failures), every file served from `/uploads/recitation/…`, Gradle and Deno gates green in both
sectors, docs updated. The production pull (`--profile=full`, ≈ 28 GB / 112,248 files) is the owner's,
on the VPS. Authored 2026-11-30.
**Sector:** `back/` · **Companion docs:** [`../summary.md`](../summary.md),
[`../prompts/02-audio-bootstrap.md`](../prompts/02-audio-bootstrap.md), [`../../AGENTS.md`](../../AGENTS.md)

---

## 1. Goal & scope

Take the audio that `ketabmobin.com` publishes verse by verse, put it in the catalogue, and make
**one command** on a freshly deployed server fetch all of it into this backend's own
`uploads/recitation/` tree — so the app gets its recitation and its spoken translations from our
origin rather than from a third party.

**In scope:** catalogue entries for 13 per-ayah sources, a resumable bootstrap command with a dev
and a production profile, retirement of the non-verse editions, the mobile side that consumes it.
**Out of scope:** juz/surah/any-other-granularity sources, tafsir audio (this source has none),
transcoding/re-encoding, and any change to the mirror engine's file contract.

## 2. The source, as verified 2026-11-30

Discovered by reading the site's own bundle (`/_nuxt/m.BM10Ty3m.js` → `getAudioUrl`,
`/_nuxt/m.D-KdF2O1.js` → the loudness source registry), then confirmed with live HTTP. Not guessed.

```
https://asset.nasimrezvan.com/data/<directory>/{surah3}{ayah3}.mp3
```

- `{surah3}`/`{ayah3}` are **zero-padded, in-surah** numbers: Baqarah 255 → `002255.mp3`. Al-Fatiha
  1:1 → `001001.mp3`, an-Nas 114:6 → `114006.mp3`.
- Response: `206` on a ranged GET, `content-type: audio/mpeg`, real `content-length`,
  `accept-ranges: bytes`, `access-control-allow-origin: *`. nginx over HTTP/2.
- Files carry `last-modified` years in the past (e.g. 2010) — a static archive, not a generated one.
- Probed at 1:1, 2:1, 2:255, 2:286, 3:200, 36:30, 55:60, 67:30, 112:4, 114:6 for every directory:
  **all 206**. Coverage 1…6236 confirmed end to end.
- Size sampled from 40 random ayahs per source (`content-length`), extrapolated to 6236.

| kind | directory | style | kbps | avg/ayah | full Quran |
|---|---|---|---|---|---|
| recitation | `Parhizgar` | murattal | 48 | 111 KB | 0.71 GB |
| recitation | `Ghamadi` | murattal | 40 | 84 KB | 0.54 GB |
| recitation | `Motaz` | murattal | 24 | 47 KB | 0.30 GB |
| recitation | `AlMuiqly` | murattal | 128 | 232 KB | 1.48 GB |
| recitation | `Minshawy_Murattal` | murattal | 128 | 308 KB | 1.97 GB |
| recitation | `JafarPour` | murattal | 128 | 314 KB | 2.00 GB |
| recitation | `Husary` | murattal | 128 | 451 KB | 2.88 GB |
| recitation | `Abdulbasit` | murattal | 128 | 980 KB | 6.26 GB |
| recitation | `Minshawy_Mujawwad` | mujawwad | 128 | 989 KB | 6.31 GB |
| translation | `ansarian` | — | 64 | 182 KB | 1.16 GB |
| translation | `maleki` | — | 90 | 189 KB | 1.21 GB |
| translation | `Makarem_Kabiri` | — | 16 | 43 KB | 0.27 GB |
| translation | `Fooladvand_Hedayatfar` | — | 40 | 86 KB | 0.55 GB |

9 recitation directories + 4 translation directories = **13 sources**. Recitation subtotal
23.3 GB, translation subtotal 2.4 GB, **total ≈ 25.6 GB across ≈ 81,000 files.**

**Known gaps the source itself declares** (from its registry, not from our probes):
`pendingPublicationFiles` — Parhizgar 1, Ghamadi 5, Abdulbasit 1, maleki 4. So a full run is expected
to report a handful of failures; the bootstrap must count them, not abort on them.

## 3. Decisions

| ID | Decision | Rationale | Status |
|---|---|---|---|
| BD1 | Bootstrap is an **explicit command** (`deno task bootstrap`), never a boot-time side effect | A 25 GB pull must not happen because a container restarted; boot stays fast and the operator chooses when | resolved 2026-11-30 (owner's choice) |
| BD2 | Two profiles: `dev` = mushaf pages 1–5 (`range:1:1-2:29`, 36 ayahs), `full` = the whole Quran | The owner asked for 5 pages locally and one function for the VPS. Pages 1–5 is the scope root `AGENTS.md` invariant 8 already pins | resolved 2026-11-30 |
| BD3 | `urlTemplate` in the **database** stays the upstream URL; the **mobile asset** templates become server-relative `/uploads/recitation/…` | The manifest needs upstream as a fallback for files we do not hold, and provenance for the licence note; the app's origin should be our backend once the bootstrap has run. Trade-off stated: streaming now depends on the mirror being populated — running the bootstrap is the fix | resolved 2026-11-30 |
| BD4 | Retire `shakernejad-tartil-juz-24` and `minshawi-murattal-surah-128`; keep `shakernejad-murattal-ayah-1014` | Owner: verse-by-verse only, keep Shakernejad. Deletion is done by the seed so a re-seed converges an existing database | resolved 2026-11-30 |
| BD5 | Retire the `tarjomeh-guya-ansarian-ayah` **placeholder** and seed the real Ansarian guya edition | The placeholder existed for a drop-file contract; a verified source now exists. Two `fa.ansarian` media editions would make `chooseMediaEdition` a coin flip | resolved 2026-11-30 |
| BD6 | Keep the `tafsir-guya-qaraati-ayah` placeholder untouched | This source publishes no tafsir audio; inventing one would be a dead catalogue row | resolved 2026-11-30 |
| BD7 | Guya templates use `{surah3}/{ayah3}`, so `MediaGuyaAudioSource` must learn those placeholders | `buildManifest` writes mirrored files to `<key>/ayah/<surah3>/<ayah3>.mp3`; a `{ayah}`-global template would not match the mirror layout on disk | resolved 2026-11-30 |
| BD8 | One `reciter` row per **person**, one `recitationEdition` per rendition | Minshawy murattal and Minshawy mujawwad are one reciter, two editions — the model already says so | resolved 2026-11-30 |

## 4. Phases

### Phase 0 — Source registry & catalogue  *(next)*

- [x] **0.1** `src/catalogue/sources.ts` — the data: reciters, recitation editions, media editions,
  retired keys. Every row carries `sourceName`, `licenseNote`, `verifiedAt`, and the directory it
  came from. **Done when:** `deno check` passes and the table matches §2 exactly.
- [x] **0.2** `src/catalogue/seed.ts` — `seedCatalogue(): Promise<CatalogueSeedReport>`, moved out of
  the root `seed.ts` so the bootstrap can call it; **retire = delete**, idempotent. Root `seed.ts`
  becomes the runner. **Done when:** `deno task seed` twice in a row reports the same counts and
  leaves no duplicate rows.
- [x] **0.3** Correct the stale header comment in the seed (it still claims Shakernejad has no
  per-ayah source, which the code contradicts). **Done when:** the comment matches the rows.

### Phase 1 — The bootstrap

- [x] **1.1** `src/recitationAudio/bootstrap.ts` — `bootstrapAudio(options)`: enumerate **verified,
  ayah-granularity** editions from *both* catalogues, expand each over the profile scope, run
  `mirrorFiles`, aggregate a per-edition + total report. **Done when:** one call populates every
  source for a profile, and a second call is all skips.
- [x] **1.2** `tools/bootstrap.ts` — the CLI: flags, progress lines, final table, non-zero exit on
  failures. **Done when:** `deno task bootstrap --profile=dev` works from `back/`.
- [x] **1.3** `deno.json` — add the `bootstrap` task. No colon in the name (Lesan rewrites `:` in
  strings; see `AGENTS.md` §4.9).
- [x] **1.4** Tests (`bootstrap_test.ts`) for the pure parts: profile→scope resolution, edition
  filtering (unverified and non-ayah excluded). **Done when:** `deno test` green.

### Phase 2 — Live proof

- [x] **2.1** Run `deno task bootstrap --profile=dev` against local Mongo. **Done when:** every
  source reports 36 stored files and the byte totals are plausible against §2's averages.
- [x] **2.2** Serve proof: `curl` a mirrored file over `/uploads/recitation/…` → `200 audio/mpeg`,
    and `recitationEdition/getDownloadManifest` for a page range → `mirrorPath` + `bytes` present.
- [x] **2.3** Record the numbers in `../summary.md` §10.

### Phase 3 — Mobile consumption

- [x] **3.1** `assets/quran/recitations-v1.json` → schemaVersion 3: add the new reciters with
  server-relative templates, drop the retired `shakernejad-juz` entry.
- [x] **3.2** `MediaGuyaAudioSource` — substitute `{surah3}`/`{ayah3}` as well as `{ayah}`.
- [x] **3.3** `tools/verify-recitation-audio.py` — accept the placeholder set the app actually
  supports (it currently demands `{ayah}` and so rejects every `{surah3}{ayah3}` template, including
  the shipped Shakernejad one). Point it at the mirror for server-relative templates.
- [x] **3.4** Gates: `./gradlew assembleDebug testDebugUnitTest` zero Kotlin warnings; screenshot
  captures re-rendered if any UI touched. On-device is the owner's.

### Phase 4 — Docs

- [x] **4.1** `back/AGENTS.md` §5.4 — the bootstrap command, the two profiles, BD3's origin rule.
- [x] **4.2** `back/docs/summary.md` — status row, file map, acts/commands table.
- [x] **4.3** `mobile/android/docs/summary.md` + plan tick — the new voices and the origin change.

## 5. Verification gates

```sh
cd back
deno check mod.ts && deno lint && deno fmt --check
deno test --allow-all content/ src/ utils/
deno task seed && deno task seed          # idempotent
deno task bootstrap --profile=dev --dry-run
```

Nothing is "done" until these pass. The full production run is the owner's, on the VPS.

## Progress log

- **2026-11-30 (Phase 0)** — Source found by reading the site's own bundle, not guessed:
  `/_nuxt/m.BM10Ty3m.js` `getAudioUrl()` builds
  `https://asset.nasimrezvan.com/data/<directory>/<surah3><ayah3>.mp3`, and
  `/_nuxt/m.D-KdF2O1.js` carries the registry (9 recitation + 4 translation directories, each
  declaring `measuredFiles: 6236`). Probed 10 verses spread over the mushaf × 13 directories: all
  `206 audio/mpeg` with real `content-length` and `accept-ranges: bytes`. Sizes sampled from 40
  random ayahs per source. `src/catalogue/sources.ts` now holds the table; the seed logic moved to
  `src/catalogue/seed.ts` as `seedCatalogue()` so the bootstrap can call it, and root `seed.ts` is a
  runner. Retirements are **deletes** (`hardCascade` through the model so the reciter's reverse
  array is unlinked) — `shakernejad-tartil-juz-24`, `minshawi-murattal-surah-128`,
  `tarjomeh-guya-ansarian-ayah`. Mirror rows left behind are **reported, not removed**: deleting
  gigabytes is not a side effect a metadata command should take.
  Also corrected the stale seed header that still claimed Shakernejad had no per-ayah source — the
  Inoor edition has been in the table since 2026-11-16.

- **2026-11-30 (Phase 1)** — `src/recitationAudio/profiles.ts` (pure: profile→scope, edition
  filter), `src/recitationAudio/bootstrap.ts` (`bootstrapAudio()` — enumerate, expand, fetch,
  aggregate), `tools/bootstrap.ts` (CLI) and the `bootstrap` task. `listEditionDescriptors()` added
  to `edition.ts` because the bootstrap must see *every* edition to explain the ones it skipped.
  A dry run deliberately does not consult the store: asking "is this here?" for 81,000 rows to
  answer "how big is this?" is minutes of database for no information. `--editions=` validates
  against the full list before filtering, so naming a juz edition reports "juz-granularity, skipped"
  instead of "unknown edition".

- **2026-11-30 (Phase 2, live)** — `deno task seed` twice: 10 reciters / 14 editions / 5 media
  editions both times, 0 duplicate keys, reverse arrays intact.
  `deno task bootstrap --profile=dev`: **648 files, 576 stored (138.6 MB), 72 already present, 0
  failed** across all 18 eligible editions; the immediate re-run reported **648 already present,
  0 stored** — the resumability claim is measured, not asserted. Served proof:
  `abdulbasit…/ayah/002/025.mp3` → `200 audio/mpeg 1780952`, and
  `recitationEdition/getDownloadManifest` over `range 1:1-2:29` →
  `ayahCount 36, fileCount 36, mirroredFileCount 36` with `bytes` + `mirrorPath` on every file.
  `mediaEdition/getDownloadManifest` for `ansarian-guya-ayah-mobin` → same, 36/36.

- **2026-11-30 (defect found by the mobile gate)** — `tools/verify-recitation-audio.py` rejected
  `almuiqly-murattal-ayah-mobin/ayah/002/001.mp3`: the archive serves that one file with
  `content-type: audio/mpeg` while its bytes are `RIFF….WAVE`. Two things were wrong.
  (1) The mirror's `looksLikeMp3` scanned **4096 bytes** for `0xFF` + three set bits, and raw PCM
  matches that by chance about every 30 bytes — so the check that exists to refuse "200 OK with
  garbage" accepted a WAV by accident, and would have accepted almost anything. (2) The gate and the
  mirror disagreed about what counts as audio.
  Fixed in `src/recitationAudio/mp3.ts`: the frame scan window is 16 bytes, the container is
  **named** (`mp3 | wav | ogg | flac | unknown`), and `audioFile.contentType` records what was found
  instead of a hardcoded `audio/mpeg`. A WAV is accepted (the device plays it) and labelled
  `audio/wave`; a RIFF that is not WAVE (WebP) is refused. Tests added for the PCM false positive,
  the WAV case and the non-audio RIFF. Re-mirroring 2:1 now records `contentType: "audio/wave"`.

- **2026-11-30 (translations were not actually coming from us)** — BD3 was incomplete. Recitation
  streams from the bundled asset (which I pointed at the mirror), but the app builds a **guya** URL
  from `mediaEdition.urlTemplate` — which had to stay the upstream URL, because that is what the
  mirror *fetches from*. So spoken translations would still have streamed from a third party.
  Fixed with one field: `mediaEdition.mirrorTemplate` (optional), the server-relative path the app
  streams from once the bootstrap has run, while `urlTemplate` keeps its meaning for the mirror and
  the fallback. `MediaEdition`/`MediaEditionDto` carry it and `MediaGuyaAudioSource` prefers it,
  falling back to upstream when it is absent or unfilled — so a server that has not been bootstrapped
  yet still plays. Verified live: all four guya editions return a `mirrorTemplate`, and the filled
  paths (`…/ayah/001/001.mp3`, `…/ayah/002/005.mp3`) serve `200 audio/mpeg` from this backend.
  `sources_test.ts` now derives the expected path from `buildManifest` + `publicPathOf` rather than
  restating the pattern, so the three cannot drift silently.

- **2026-11-30 (pre-existing failure surfaced, fixed additively)** — `buildManifest_test.ts` asserted
  the error message contains `"no {ayah} placeholder"`, but the message has said
  `"no {ayah} or {ayah3} placeholder"` since the `{ayah3}` support landed. It was already failing at
  HEAD, unrelated to this plan; the assertion was updated to the current message rather than the
  message narrowed to the stale expectation.

- **2026-11-30 (Phase 3)** — `recitations-v1.json` → schemaVersion 3: 10 voices, **one entry per
  reciter** (the download path resolves an edition by `reciterKey` + `style`, so a second entry for
  Minshawi's mujawwad would never match `editionFor()` and would silently lose auto-cache — the
  mujawwad stays catalogue-only and is reachable from the downloads screen). Every template is now
  server-relative. `shakernejad-juz` deleted with its retired edition.
  `AyahUrl.kt` is the single home of the placeholder vocabulary; `Reciter` and `MediaGuyaAudioSource`
  both use it, replacing a private `{ayah}`-only duplicate that could not address a padded archive at
  all. `verify-recitation-audio.py` fills the same set, resolves server-relative templates against
  `hawraa.baseUrl`, and probes pages 1–5 only for mirror templates unless `--full` is given — a
  development server that has not run `--profile=full` is not a dead voice.
  **Verified:** `assembleDebug testDebugUnitTest --no-build-cache` → zero Kotlin warnings,
  **484/484**; `python3 tools/verify-recitation-audio.py` → **10/10 reciters ok**.
  Backend gates: `deno check` / `deno lint` / `deno fmt --check` clean, **67/67 tests**.

- **2026-12-15 (lite bootstrap, run reports, per-file report, Ghost gate)** — Added a third
  profile, **`lite`**: the whole Quran (all 6236 ayahs) in four editions only —
  `shakernejad-murattal-ayah-1014`, `minshawi-murattal-ayah-128`, `maleki-guya-ayah-mobin`,
  `ansarian-guya-ayah-mobin` (`LITE_EDITIONS` in `profiles.ts`, `restrictToProfile()`; a lite key
  missing from the catalogue throws). **Runs are now recorded**: `models/bootstrapRun.ts` +
  `src/recitationAudio/runs.ts` wrap `bootstrapAudio()` with a persisted run row (method, status,
  per-edition results, totals, capped failures, progress heartbeat, `reusedFromLite`), used by both
  the CLI and the API. A run is refused while another is heart-beating; a run silent for 2 minutes
  is marked `interrupted` so the next call resumes it. Every stored `audioFile` row now carries
  `bootstrapMethod` (`lite`/`full`/`dev`) via `MirrorOptions.method` → `MirrorStore.recordStored`.
  **Three Ghost-gated acts** (`preAct: [setTokens, setUser, requireGhost]`):
  `audioFile/bootstrapAudio` (method `lite`|`full`, starts the run off-request and returns the run
  id; `dryRun` plans synchronously after seeding), `audioFile/getBootstrapReport` (run report:
  failures, `remaining` per edition from the mirror, `resume` command/act, `nextStep` — "run full"
  when lite is complete, `reusedFromLite` on full), and `audioFile/getDownloadedAudioReport`
  (per-file: edition, fileKey, `sourceUrl` + `sourceHost`, `bootstrapMethod`, bytes, status; plus
  `totals`/`byMethod`/`byEdition` over the whole filtered set). **Ghost credential**:
  `models/user.ts` gained `level: enums(["normal","Ghost"])` (separate from `role`), `tempUser` act
  (`src/users/tempUser/`, modelled on ziwound's `tempUser`: returns a session, refuses once a Ghost
  exists — ziwound's "no user at all" guard would be uncallable on a server that already has
  readers), and `utils/ghost.ts` (`isGhost`, `requireGhost`). `setUser` projects `level`.
  Fixed `ensureUniqueSparse` crashing boot on a fresh database (`listIndexes` throws
  NamespaceNotFound; now read as "no existing index"). **Verified live on a test DB**: `tempUser`
  → Ghost token; second call and non-Ghost call refused; lite dry run → 4 editions × 6236;
  `bootstrapAudio {method:lite, limit:1}` → 4 files stored (205,297 bytes) from
  `apiquran.inoor.ir`, `cdn.islamic.network`, `asset.nasimrezvan.com`; `getBootstrapReport` →
  completed, remaining 24,940, resume hint; `getDownloadedAudioReport` → 4 files with method
  `lite` + source hosts; `full` run on two lite editions with `limit:2` → 1 skipped + 1 stored
  each, `reusedFromLite: 4`; CLI `--profile=lite --dry-run` and `--limit=1` green. Backend gates:
  `deno check` / `deno lint` / `deno fmt --check` clean, **78/78 tests**.

- **2026-12-15 (validator `get`, hand-picked `bootstrapSelected`)** — Lesan rejected the
  playground's `get: {}` on `getBootstrapReport` with `At path: get -- Expected a value of type
  never`: a validator that declares only `set` treats `get` as an unknown key. All computed-result
  acts now declare `get: optional(object({ result: optional(enums([0, 1])) }))` (`bootstrapAudio`,
  `getBootstrapReport`, `getDownloadedAudioReport`, `getAudioMirrorStatus`, `prepareAudio`,
  `bootstrapSelected`); rule recorded in `back/AGENTS.md` §4.7. New **`audioFile/bootstrapSelected`**
  act (Ghost-only): pick editions from the playground with selector flags in `set`
  (`set: { fooladvand: 1 }`; reciter keys and guya text names derived from the catalogue in
  `src/recitationAudio/selection.ts`, plus `editions: [...]` for exact keys), optional
  `concurrency`/`limit`/`force`/`dryRun`, whole-Quran scope, runs off-request and records a
  `bootstrapRun` with `method: "selected"`, `selection`, `selectedEditions`; re-running the same
  call (or the report's `resume.act.set`) resumes — stored skipped, failed retried.
  `getBootstrapReport` reports `selection`/`selectedEditions` and a `bootstrapSelected` resume act;
  `getDownloadedAudioReport` accepts `method: "selected"`. **Verified live on a test DB:**
  `getBootstrapReport` with `get: {}` and `get: { result: 1 }` both succeed; `bootstrapSelected
  {fooladvand: 1, dryRun}` → `fooladvand-guya-ayah-mobin` × 6236; unknown selector rejected by the
  validator; non-Ghost rejected; `{fooladvand: 1, limit: 1}` → 1 stored; re-run with `limit: 2` →
  1 skipped + 1 stored (resume); per-file report shows method `selected`, host
  `asset.nasimrezvan.com`. Backend gates clean, **88/88 tests**.
- **2026-12-15 — lenient numeric validators.** The playground sends numbers as strings
  (`set: { ansarian: "1", limit: "2" }`) and `bootstrapSelected` rejected them with
  `At path: set.ansarian -- Expected one of 0, 1, but received: 1`. Added `utils/numeric.ts`
  (`numeric()`: `"5"` → `5`; `flag()` / `optionalFlag()`: `1`, `"1"`, `true`, `"true"` and the zero
  forms → `0`/`1`; empty or non-numeric text is left untouched so it still fails). Applied to
  `bootstrapAudio`, `bootstrapSelected`, `getBootstrapReport`, `getDownloadedAudioReport`,
  `prepareAudio`, `getAudioMirrorStatus` (validators import `utils/numeric.ts` directly, not
  `@lib`, to keep unit tests free of the `mod.ts` cycle). Works because Lesan validates
  `validationRunType: "create"` acts with superstruct's `create()`, which applies coercers.
  **Verified live (test DB, port 1409):** `bootstrapSelected {ansarian: "1", fooladvand: "1",
  dryRun}` → selection `["ansarian","fooladvand"]`, both × 6236; `{fooladvand: "true", ansarian:
  "false", limit: "1", concurrency: "2"}` → 1 stored; `getDownloadedAudioReport {surah: "1",
  limit: "5"}` and `getBootstrapReport {limit: "1"}` with `get: {result: "1"}` succeed;
  `getAudioMirrorStatus` with `get: {}` succeeds; `ansarian: "yes" | "2"` and `limit: "many" |
  "2.5.1"` still rejected. Rule recorded in `back/AGENTS.md` §4.7. Backend gates clean,
  **94/94 tests** (new `src/recitationAudio/lenientValidators_test.ts`).

## What to run, and where

| Where | Command | Result |
|---|---|---|
| This machine (development) | `cd back && deno task bootstrap` | pages 1–5 for all 18 editions, ≈ 650 files / 140 MB |
| The VPS, minimal set | `cd back && deno task bootstrap --profile=lite` | all 6236 ayahs × 4 core editions, **24,944 files** |
| The VPS, then upgrade | `cd back && deno task bootstrap --profile=full` | skips everything lite stored (`reusedFromLite`), adds the rest |
| The VPS (production, once) | `cd back && deno task bootstrap --profile=full` | all 6236 ayahs × 18 editions, **112,248 files ≈ 28 GB** |
| Before committing to that | `deno task bootstrap --profile=full --dry-run` | file count + expected GB, nothing written |
| After a dropped connection | the same command again | resumes from `.part`, skips what is stored |
| One source only | `deno task bootstrap --editions=<key>[,<key>…]` | narrowed run |

`--concurrency` defaults to 4 per edition. On a fast VPS link 8–12 is reasonable; the upstream is a
static nginx archive with `accept-ranges: bytes`, so it is polite to stay well below anything that
looks like an attack.

## Left open, deliberately

- **A page index in `content/quranIndex.ts`.** `dev` writes "pages 1–5" as `1:1–2:29` because the
  reference table has surah and juz structure only. When a page table lands, that constant is the one
  thing to replace — and it should be replaced, not duplicated.
- **Tafsir audio.** This source publishes none (9 recitations + 4 translations, checked 2026-11-30).
  `tafsir-guya-qaraati-ayah` stays an `unverified` drop-file placeholder, and the bootstrap skips it
  by name and says why.
- **`getAudioMirrorStatus` has no `mediaEdition` counterpart act** — it grew an `editionSource` field
  instead of a second endpoint. If the app ever shows mirror health per source, that is the seam.
- **`bootstrapRun` is capped at 100 stored failure entries per edition** (`MAX_STORED_FAILURES`);
  `failed` and `failuresTruncated` carry the true count. A dead source with 6236 failures therefore
  reports its first 100 reasons rather than a multi-megabyte document.
- **A background API run lives in the server process.** If the process restarts mid-run the row is
  left `running`; the next `bootstrapAudio` call marks it `interrupted` after 2 minutes without a
  heartbeat and resumes from the stored files. There is no automatic restart-on-boot (BD1).
