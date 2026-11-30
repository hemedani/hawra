# Plan 04 — Audio From Our Own Backend (mobile)

> **This file is both the roadmap and the record.** Take the first unchecked box, do it, tick it,
> append one entry to the [Progress log](#progress-log).
>
> Where this plan and the code disagree, **the code is right and this file is a bug.**

**Status:** complete and verified 2026-11-30. Companion sector:
[`back/docs/plans/02-audio-bootstrap.md`](../../../../back/docs/plans/02-audio-bootstrap.md).
**Sector:** `mobile/android/` · **Companion docs:** [`../summary.md`](../summary.md),
[`../prompts/04-audio-from-our-backend.md`](../prompts/04-audio-from-our-backend.md),
[`../../AGENTS.md`](../../../AGENTS.md)

---

## 1. Goal & scope

Point the app's audio at the project's own backend, for recitation **and** for spoken translation, and
make the URL template vocabulary single-sourced. No new UI, no schema change, no new scope.

**Out of scope:** guya download-then-play (still D27c), a page index in the backend's Quran reference
table, and any change to the juz playback branch.

## 2. Decisions

| ID | Decision | Rationale | Status |
|---|---|---|---|
| AD1 | Every bundled recitation template becomes server-relative (`/uploads/recitation/<editionKey>/ayah/{surah3}/{ayah3}.mp3`) | "Accessible via our own backend" is the ask. `RecitationRepository.absolute()` already resolves a leading `/` against the configured base, so no new mechanism | resolved 2026-11-30 |
| AD2 | One asset entry per **reciter**, not per edition | `AudioAutoCache.editionFor(reciterKey, style)` matches the server's `reciterKey`. A second entry for the same person (`minshawi-mujawwad`) would never resolve, so its downloads would silently stop | resolved 2026-11-30 |
| AD3 | `shakernejad-juz` deleted from the asset | Its edition was retired by the backend seed. A voice whose manifest cannot be built is a broken chip, not a graceful degradation | resolved 2026-11-30 |
| AD4 | `AyahUrl` becomes the single placeholder vocabulary; `Reciter` and the guya resolver both use it | The set was declared twice, and the second copy supported only `{ayah}` — so a translation archived as `002005.mp3` could not be addressed at all | resolved 2026-11-30 |
| AD5 | `mediaEdition.mirrorTemplate` (new backend field) is preferred by `MediaGuyaAudioSource`, falling back to `urlTemplate` | `urlTemplate` must stay upstream because that is what the mirror *fetches*. One field cannot be both, and without this the translations still streamed from a third party — the ask half-done | resolved 2026-11-30 |
| AD6 | The asset gate probes pages 1–5 for mirror templates unless `--full` | A development server that has not run `--profile=full` is not a dead voice; reporting it as one would train everyone to ignore the gate | resolved 2026-11-30 |
| AD7 | The gate accepts WAV/Ogg/FLAC, not only MP3 — matching the backend's container check | The mirror serves a WAV for AlMuiqly 2:1. Two components disagreeing about "is this audio?" means one of them is wrong, and the stricter one produces a false alarm | resolved 2026-11-30 |

## 3. Tasks

- [x] **1.** `assets/quran/recitations-v1.json` → schemaVersion 3: 10 voices, all server-relative,
  `shakernejad-juz` gone, `sources` block describing the mirror as the primary origin.
- [x] **2.** `domain/recitation/AyahUrl.kt` — the placeholder set, `fillForVerse`, `fillForJuz`,
  `isUnresolved`. `Reciter` delegates; its duplicated companion constants are deleted.
- [x] **3.** `MediaEdition` / `MediaEditionDto` carry `mirrorTemplate`; `MediaGuyaAudioSource`
  prefers it and falls back.
- [x] **4.** `tools/verify-recitation-audio.py` — fills the whole placeholder set, resolves
  server-relative templates against `hawraa.baseUrl`, scopes mirror probes to pages 1–5, accepts the
  same audio containers as the backend.
- [x] **5.** Tests: `AyahUrlTest` (7) + `MediaCatalogueTest` mirror round-trip (2).
- [x] **6.** Gates: `assembleDebug testDebugUnitTest --no-build-cache` → **zero Kotlin warnings,
  486/486**; `verify-recitation-audio.py` → **10/10 ok** against a live bootstrapped backend.
- [x] **7.** `../summary.md` status + pitfall notes; the stale "Shakernejad remains juz-granular"
  claim corrected; `../../AGENTS.md` audio-origin rule added.

## 4. Verification gates

```sh
export JAVA_HOME=/usr/local/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home
./gradlew assembleDebug testDebugUnitTest --no-build-cache   # zero warnings
python3 tools/verify-recitation-audio.py --base http://localhost:1407
```

On-device playback in both themes and both locales remains the owner's check.

## Progress log

- **2026-11-30** — All seven tasks landed with the backend's plan 02. Three findings worth keeping:
  (1) the app had **two** URL-building paths and only one of them consulted the mirror — recitation
  streamed from the bundled asset while guya streamed from `mediaEdition.urlTemplate`, so "our own
  backend" was true for one and false for the other; AD5 closes it with a field rather than a new
  mechanism. (2) `MediaGuyaAudioSource` carried a private `{ayah}`-only placeholder copy, which is why
  a padded archive could not be used for translations at all; `AyahUrl` is now the single source and is
  tested against the backend's own `buildManifest` + `publicPathOf` output. (3) The asset gate's
  `{ayah}`-only requirement had been quietly rejecting two **shipped** templates (`{surah3}{ayah3}`)
  since the Inoor edition landed — a gate that fails on the thing it guards is worse than no gate,
  because it teaches you to skip it.
  **Verified:** zero Kotlin warnings, **486/486** unit tests, `verify-recitation-audio.py` 10/10
  against a backend that had run `deno task bootstrap --profile=dev`; all four guya `mirrorTemplate`
  paths serve `200 audio/mpeg` from `/uploads/recitation/…`. Backend gates in the same pass:
  `deno check`/`lint`/`fmt --check` clean, **67/67** tests. No Room schema change, no migration.
