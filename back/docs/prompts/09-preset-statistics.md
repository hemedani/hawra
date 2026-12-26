# Prompt 09 — Preset recitation statistics: ledger pull + whole-Quran aggregate

> Faithful record of the user's instruction. Companion:
> [`../plans/09-preset-statistics.md`](../plans/09-preset-statistics.md).

## Original brief (2026-12-26, verbatim)

> I want to track how much of the Quran has been recited using these presets. Specifically, I'd like to add a "Statistics" button to the modal. This should display a visualization—perhaps a circular chart representing the entire Quran—highlighting the portions that have already been recited. It should also indicate if certain sections have been recited multiple times. Feel free to include any creative statistics or charts you can think of. When the user clicks the "Statistics" button, it should navigate to a separate page. If any backend changes are required, you don't need to write the code yourself; I will handle the backend updates using a dedicated agent. Just provide the prompt and the plan for those changes here: `/Users/syd/work/Hawraa/back/docs`

## Context at the time of the request

- The **Android page already exists** (DESIGN.md §10.6.1): a pushed route `presets/stats`
  (`PresetStatsScreen`, `PresetStatsViewModel`) opened from a labelled **Statistics** pill on the
  presets page. It draws the whole Quran as a 6,236-tick **recitation ring** (tick height and
  brightness = how many times that ayah was completed), a repeat-tier distribution ("returns"),
  the thirty-juz grid, per-preset shares, and a hero card.
- **The page is computed entirely on the device** from the Room ledger `preset_ayah_progress`
  (`(presetClientId, globalAyah)` → `plays`, `listenedSec`, `firstAt`, `lastAt`, `lastKind`,
  `page`) by the pure `domain/preset/PresetStatistics.kt`
  (`PresetStatisticsCalculator.of(presets, entries)`). Nothing is stored for it on the server.
- **The device only pushes the ledger.** `PresetSync.syncCoverage` calls
  `presetAyahProgress/syncProgress` (monotonic `$max`/`$min` merge per preset). It never pulls
  coverage rows back. A new device, a reinstall, or a second phone therefore starts with an empty
  local ledger until it recites again — so the statistics page (and the presets page's coverage
  bars) under-report what the account has already covered elsewhere.
- **Existing backend reads are not enough for this page:**
  - `presets/getMyCoverage` returns per-preset `ayahsCovered`, `percent`, `plays`,
    `listenedSec`, `firstAt`, `lastAt` and an optional per-surah `ayahs` count. It cannot say how
    many ayahs were completed **twice or more across presets**, because `plays` is per preset and
    per-ayah rows are never summed across presets.
  - `presetAyahProgress/getPresetParts` returns one preset's ledger rows (skip-paged, default 100)
    and coalesced ranges, recomputing the ranges over the whole ledger on every call. It is a
    detail read, not a pull feed: it is per preset, skip-paged (unstable while the ledger is being
    written) and does not expose the other presets' rows in one stream.
- **The ledger's merge contract makes a pull safe:** client values are absolute, the server merges
  with `$max` / `$min`, and the Android ledger merge (`PresetCoverage.merge`) is the same
  high-water rule. Re-pulling any subset of rows any number of times converges to the same ledger.

## Requirement

Two **additive** token-gated acts, so the statistics page can tell the same story on every device
and the same numbers can be computed server-side without shipping thousands of rows:

1. **A pull feed for the coverage ledger** — `presetAyahProgress/pullProgress`: the caller's rows
   for one preset, ordered by `globalAyah`, keyset-paged by `afterGlobalAyah`, so a device can
   rebuild `preset_ayah_progress` after sign-in / reinstall and the statistics page matches the
   account. It must never return another user's rows.
2. **A whole-Quran statistics read** — `presetAyahProgress/getMyStatistics`: the aggregate the
   Android page shows (covered / repeated / total plays / listened seconds / most repeated /
   khatms / repeat buckets / per-surah / per-juz / per-preset rows / first and last stamps),
   computed with the **same definitions** as `PresetStatisticsCalculator` — the plan restates every
   formula and the Android unit test fixture (186 covered, 42 repeated, 279 passes, 93 extra
   passes, 2 completed surahs, 1 completed juz, 0 khatms, max 5) is the reference case.

No existing act name, validator, response shape, model, field, index or migration may change;
`getMyCoverage` and `getPresetParts` stay as they are.

## Done when

- `presetAyahProgress/pullProgress` and `presetAyahProgress/getMyStatistics` are registered with
  `preAct: [setTokens, setUser]`, have validators and functions under
  `src/presetProgress/<actName>/`, and are wired into `src/presetProgress/mod.ts`.
- `pullProgress({ presetClientId, afterGlobalAyah?, limit? })` returns
  `{ presetClientId, rows: [...], nextAfterGlobalAyah: number | null }` where `rows` are that
  user's ledger rows for that preset with `globalAyah > afterGlobalAyah`, ascending, at most
  `limit` (default 500, max 1000), and `nextAfterGlobalAyah` is the last returned `globalAyah` when
  another row exists and `null` when the caller has reached the end. Archived presets remain
  pullable. A preset that is not the caller's fails the same way `getPresetParts` does (through
  `requirePreset`).
- `getMyStatistics({})` returns `{ totalAyahs, coveredAyahs, repeatedAyahs, totalPlays,
  listenedSec, maxPlays, khatms, extraPlays, buckets, surahs, juz, presets, firstAt, lastAt }` with
  the field meanings and formulas in the plan; `surahs` has all 114 entries and `juz` all 30, in
  order; `buckets` has the four tiers once/twice/thrice/many.
- For the fixture ledger in the plan (and any ledger), `getMyStatistics` equals
  `PresetStatisticsCalculator.of(presets, entries)` field for field; a user with no rows gets the
  empty shape (`coveredAyahs: 0`, `khatms: 0`, all surah/juz entries zero, `presets: []`,
  `firstAt: null`, `lastAt: null`).
- `deno check mod.ts`, `deno lint`, `deno fmt --check` and `deno test --allow-all content/ src/`
  pass; an HTTP smoke call with a token shows both acts, and a second user cannot see the first
  user's rows through either act.
- `docs/summary.md` lists the two acts under **Progress** and this plan/prompt pair.
