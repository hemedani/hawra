# Plan 09 — Preset recitation statistics: ledger pull + whole-Quran aggregate

> Roadmap **and** record. Tick the box, append a log entry, after every small task.
> Where this plan and the code disagree, **the code is right and this file is a bug.**

**Status:** implemented 2026-12-26 — both acts live, verified by unit tests and an HTTP smoke run. Companion prompt:
[`../prompts/09-preset-statistics.md`](../prompts/09-preset-statistics.md).
This plan adds **two token-gated read acts** (`presetAyahProgress/pullProgress`,
`presetAyahProgress/getMyStatistics`). It adds **no model, no field, no index, no migration** and
changes **no existing act**.

---

## 1. Problem

The Android app now has a **preset recitation statistics page** (DESIGN.md §10.6.1): a pushed
route `presets/stats` opened from the presets page's **Statistics** pill. It draws the whole Quran
as a 6,236-tick ring whose tick height/brightness is the ayah's repeat tier, plus repeat buckets,
a thirty-juz grid and per-preset shares. It is computed **on the device** from the Room ledger
`preset_ayah_progress` by `domain/preset/PresetStatistics.kt`
(`PresetStatisticsCalculator.of(presets, entries)`), and **nothing is stored for it on the
server**.

Two backend gaps follow:

1. **The ledger is push-only.** `PresetSync.syncCoverage` sends the local ledger to
   `presetAyahProgress/syncProgress`; no code path ever pulls rows back. A new phone, a reinstall
   or a second device therefore has an empty `preset_ayah_progress` until it recites again — the
   statistics page and the presets page's coverage bars under-report what the account has already
   covered elsewhere.
2. **No act computes whole-Quran repeat statistics.** `presets/getMyCoverage` groups per preset
   (`ayahsCovered`, `plays`, `listenedSec`, `firstAt`, `lastAt`, optional per-surah `ayahs`), so it
   cannot say how many ayahs were completed **twice or more across presets** — the exact question
   the ring answers. `presetAyahProgress/getPresetParts` returns one preset's rows (skip-paged,
   default 100) and coalesced ranges, recomputed over the whole ledger on every call: a detail
   read, not a pull feed and not an aggregate.

The ledger's sync contract makes both additions safe: client values are **absolute** and the
server merges them with `$max` / `$min` (`syncProgress`), and the Android merge
(`PresetCoverage.merge`) is the same high-water rule. Pulling any subset of rows any number of
times converges to the same ledger.

## 2. Decisions

| ID | Decision | Why |
|---|---|---|
| PS1 | Add **`presetAyahProgress/pullProgress`** (token-gated): one preset's ledger rows for the caller, ordered by `globalAyah`, keyset-paged by `afterGlobalAyah` (`limit` default 500, max 1000). Response `{ presetClientId, rows, nextAfterGlobalAyah }`. | A device must be able to rebuild its local ledger after sign-in/reinstall. Keyset paging on `globalAyah` is stable while the ledger is being written; skip paging (`getPresetParts`) can skip or duplicate rows mid-pull. The client merge is idempotent, so re-pulling is harmless. |
| PS2 | Do **not** overload `presetAyahProgress/getPresetParts`. Leave it exactly as it is. | It recomputes coalesced ranges over the whole ledger on every call and returns a detail shape. The page's detail view still uses it; a pull feed is a different job. |
| PS3 | Add **`presetAyahProgress/getMyStatistics`** (token-gated, no arguments): the whole-Quran aggregate the Android page shows. | One call, no 6,236×N rows over the wire, and the same numbers can be shown by any client. The formulas in §3 are the contract. |
| PS4 | Compute the aggregate with **two small Mongo aggregations**, then fold in TypeScript with `content/quranIndex.ts` (`SURAHS`, `JUZ`, `ayahAt`, `surah`): (a) `$match { user._id }` → `$group` by `$globalAyah` → at most 6,236 docs; (b) `$match { user._id }` → `$group` by `$preset._id` → one doc per preset. | Never load raw ledger rows into Deno memory. The per-ayah group is bounded by the mushaf (6,236), the per-preset group by the user's preset count, and the surah/juz slices are the same arithmetic as `AyahNumbering` on the client. |
| PS5 | Mirror the client's **legacy-row rule** in the aggregation: a row's contribution is `max(plays, 1)` (`$max: ["$plays", 1]` inside the `$sum`). Rows with `globalAyah` outside 1…6,236 are ignored; rows with `plays <= 0` count as one pass, not zero. | Matches `PresetStatisticsCalculator` (`progress.plays.coerceAtLeast(1)`) and the presets page's coverage, so the two never disagree on old data. |
| PS6 | **Auth and scope:** both acts use `preAct: [setTokens, setUser]`, every query is filtered by `user._id`, and `pullProgress` resolves the preset through `requirePreset(userId, presetClientId)` (`src/presets/shared.ts`) — the same failure as `getPresetParts` when the preset is not the caller's. Archived presets stay pullable (coverage survives archive). | User-owned data stays gated (plan 08 GD4); archived coverage is still the reader's coverage. |
| PS7 | **No schema, index or migration change.** The existing compound unique index on `presetAyahProgress` `{ user._id, preset._id, globalAyah }` serves both the keyset pull (equality on user+preset, range on `globalAyah`) and the aggregates. Verify the index field order in `models/` before relying on it; if it differs, add a task to confirm the plan rather than adding a new index. | The access patterns are exactly the ones the ledger was designed for. |
| PS8 | The Android client is **not** wired to either act in this plan. The acts are additive and unused by shipped builds; the Android follow-up (§5) calls `pullProgress` from `PresetSync` after the push step. | No release gate, no client migration; old and new builds both work. |

## 3. The contract (must equal `PresetStatisticsCalculator`)

Source of truth: `mobile/android/app/src/main/kotlin/ir/hawraa/quran/domain/preset/PresetStatistics.kt`.
For a user with presets `P` and ledger rows `E` (one row per `(preset, globalAyah)`):

Let, for each global ayah `g ∈ 1…6236`:

- `plays(g) = Σ over rows with globalAyah = g of max(row.plays, 1)` (sum across **all** presets)
- `listened(g) = Σ over those rows of row.listenedSec`

Then:

| Field | Definition |
|---|---|
| `totalAyahs` | `6236` (`TOTAL_AYAHS`) |
| `coveredAyahs` | count of `g` with `plays(g) > 0` |
| `repeatedAyahs` | count of `g` with `plays(g) ≥ 2` |
| `totalPlays` | `Σ plays(g)` |
| `listenedSec` | `Σ listened(g)` |
| `maxPlays` | `max plays(g)` (0 when empty) |
| `khatms` | `min plays(g)` over all 6,236 when `coveredAyahs = 6236`, else `0` |
| `extraPlays` | `max(0, totalPlays − coveredAyahs)` |
| `buckets` | `[{ tier: "once", ayahs }, { tier: "twice", … }, { tier: "thrice", … }, { tier: "many", … }]` where once = `plays = 1`, twice = 2, thrice = 3, many = `≥ 4` (all four always present, zeros included) |
| `surahs` | all 114, in order: `{ surah, ayahCount, coveredAyahs, repeatedAyahs, totalPlays, maxPlays, listenedSec }` sliced over that surah's global range (`SURAHS[i].startGlobalAyah … +ayahCount`) |
| `juz` | all 30, in order: `{ juz, ayahCount, coveredAyahs, repeatedAyahs, totalPlays }` sliced over `JUZ[i].startGlobalAyah … +ayahCount` |
| `topRepeated` | up to 8 rows `{ globalAyah, surah, ayah, plays }` for ayahs with `plays(g) ≥ 2`, sorted `plays desc`, then `globalAyah asc` (client: `PresetStatistics.TOP_REPEATED = 8`) |
| `presets` | one row per preset **that has at least one ledger row**: `{ clientId, name, mode, archived, coveredAyahs, repeatedAyahs, totalPlays, listenedSec, firstAt, lastAt }`; sorted `coveredAyahs desc`, then `totalPlays desc`, then `name asc`. `repeatedAyahs` counts rows of that preset with `row.plays ≥ 2`; `firstAt = min(firstAt > 0)`, `lastAt = max(lastAt > 0)` (0 when none). Presets with no rows are absent. A row whose preset document is missing keeps its coverage with `name: ""`, `mode: "automatic"`, `archived: false`. |
| `firstAt` / `lastAt` | `min` / `max` over rows with a stamp `> 0`, or `null` when there is none |

Notes:

- `topRepeated` feeds the single-preset page's "most returned verses" list (the client's
  `PresetStatistics.topRepeated`); it is the same list on the all-presets response, computed from
  the summed `plays(g)`.
- `presets[].coveredAyahs` is each preset's own union, so the sum over presets can exceed
  `coveredAyahs` when two presets cover the same ayah; `totalPlays` and `listenedSec` always add up.
- `mode` comes from the preset document (`"automatic"` / `"manual"`, plan 05); manual presets never
  write ledger rows, but an old row is not dropped.
- Empty user (no rows): `coveredAyahs: 0, repeatedAyahs: 0, totalPlays: 0, listenedSec: 0,
  maxPlays: 0, khatms: 0, extraPlays: 0`, `buckets` all zero, `topRepeated: []`, `surahs` 114 zero
  rows, `juz` 30 zero rows, `presets: []`, `firstAt: null`, `lastAt: null`.

### Reference fixture (same as `statsFixturePresetStatistics` in the Android tests)

Presets: `tahajjud` (تهجد, automatic, default), `review` (مرور), `old` (عادت کهنه, archived),
`hifz` (حفظ صفحه, manual — no rows). Rows: surah 1 ayahs 1–7 ×2 under `tahajjud` and ×3 under
`review`; surah 2 ayahs 1–141 ×1 under `tahajjud` plus ayahs 1–10 ×1 under `review`; surah 36 ayahs
1–20 ×3 under `review`; surah 55 ayahs 1–13 ×1 under `review`; surah 67 ayahs 1–5 ×4 under `old`.

Expected `getMyStatistics`: `coveredAyahs: 186`, `repeatedAyahs: 42`, `totalPlays: 279`,
`extraPlays: 93`, `maxPlays: 5`, `khatms: 0`; buckets once 144 / twice 10 / thrice 20 / many 12;
surah 1 (al-Fatihah) is the only completed surah (1 of 114 — surah 55 has 78 ayahs and only 13 are
covered); juz 1 complete (1 of 30); `topRepeated` has 8 rows — the seven Fatihah verses at 5 passes
then surah 67 ayah 1 at 4 passes; `presets` order `tahajjud` (148 covered), `review` (50), `old`
(5, archived), with `hifz` absent.

### `pullProgress` shape

```jsonc
// set
{ "presetClientId": "tahajjud", "afterGlobalAyah": 0, "limit": 500 }
// get
{
  "presetClientId": "tahajjud",
  "rows": [
    {
      "surah": 1, "ayah": 1, "globalAyah": 1, "page": 1,
      "plays": 2, "listenedSec": 80,
      "firstAt": 1700000001000, "lastAt": 1700500001000,
      "lastKind": "ayah", "updatedAt": 1700500002000
    }
  ],
  "nextAfterGlobalAyah": 148   // null when the caller has reached the end
}
```

`rows` are the caller's rows for that preset with `globalAyah > afterGlobalAyah`, ascending; at
most `limit` (default 500, clamped to 1…1000); `nextAfterGlobalAyah` is the last returned
`globalAyah` when at least one more row exists, else `null`. Implementation: fetch `limit + 1`
rows; if the extra row is present, drop it and return `rows[limit − 1].globalAyah`.

## 4. Tasks

- [x] **1.** Create `docs/prompts/09-preset-statistics.md` and this plan; add both to
      `docs/summary.md` (Progress table + acts list).
- [x] **2.** Add `src/presetProgress/pullProgress/` (`mod.ts`, `pullProgress.val.ts`,
      `pullProgress.fn.ts`) and register it in `src/presetProgress/mod.ts`. Use `requirePreset`
      for ownership, `pagination`-style `limit` default 500 clamped 1…1000, keyset on `globalAyah`.
- [x] **3.** Add `src/presetProgress/getMyStatistics/` (`mod.ts`, `getMyStatistics.val.ts`,
      `getMyStatistics.fn.ts`) and register it. Two aggregations (per-ayah, per-preset), then a
      pure fold over `content/quranIndex.ts` implementing §3.
- [x] **4.** Extract the fold into a pure, exported function (e.g. `foldStatistics(perAyah,
      perPreset, presets)`) so it can be unit-tested without Mongo.
- [x] **5.** Add `src/presetProgress/statistics_test.ts`: the §3 reference fixture (186 / 42 / 279 /
      93 / max 5 / 0 khatms, buckets 144/10/20/12, only surah 1 complete, juz 1 complete, `topRepeated`
      (8 rows, 5-pass Fatihah first, 67:1 last), preset
      order), an empty ledger, a full-Quran once ledger (`khatms: 1`), a full ledger with one ayah
      read 5× (still `khatms: 1`), a legacy `plays: 0` row (counts once), out-of-range rows ignored,
      and a preset-less row (name `""`).
- [x] **6.** Verify: `deno check mod.ts`, `deno lint`, `deno fmt --check`,
      `deno test --allow-all content/ src/ utils/`. Boot the server against a local Mongo, exercise
      `pullProgress` (paging to the end, archived preset, wrong user's preset) and
      `getMyStatistics` over HTTP with a token; confirm a second user sees none of the first user's
      rows and gets the empty shape.
- [x] **7.** Update `docs/summary.md` (Progress table, `presetAyahProgress` section) and close the
      plan with a progress-log entry.

## 5. Client half (Android — recorded here, not part of this plan)

Once the acts are live, `PresetSync` (`data/sync/PresetSync.kt`) should, after `syncCoverage`:

1. list the user's presets (`PresetRepository.presets()` / server list) and, for each automatic
   preset, page `pullProgress` until `nextAfterGlobalAyah == null`;
2. merge every returned row into `preset_ayah_progress` with the existing high-water
   `PresetCoverage.merge` and mark it synced (`markSynced`), so re-pulling is a no-op and the
   statistics page, the presets page's coverage bars and the reader's "already heard" markers all
   agree across devices;
3. optionally swap `PresetStatsViewModel` to `getMyStatistics` for the aggregate when online — not
   required, because the local ledger now equals the server's after a pull.

This is a separate Android change with its own tests (`PresetSyncPullTest` already exists for the
presets pull; extend it for the ledger).

## 6. Progress log

- 2026-12-26 — Plan drafted from the owner's request and the Android page as shipped. Inspected
  `models/presetAyahProgress.ts`, `src/presetProgress/syncProgress/*`,
  `src/presetProgress/getPresetParts/*`, `src/presets/getMyCoverage/*`,
  `content/quranIndex.ts` (`TOTAL_AYAHS`, `SURAHS`, `JUZ`, `ayahAt`, `juzOf`) and the Android
  `PresetStatistics.kt` / `PresetSync.kt`. No task started.

- 2026-12-26 — Implemented both acts. Added `src/presetProgress/pullProgress/` (keyset pull,
  `limit` default 500 clamped 1…1000, `requirePreset` ownership, archived presets pullable) and
  `src/presetProgress/getMyStatistics/` (two aggregations + pure `foldStatistics` in
  `src/presetProgress/statistics.ts`). Added `src/presetProgress/statistics_test.ts` covering the
  reference fixture (186 / 42 / 279 / 93 / max 5 / 0 khatms, buckets 144/10/20/12, surah 1 and juz 1
  complete, `topRepeated`, preset order), empty ledger, full Quran once, full Quran with one ayah
  read 5×, legacy `plays: 0`, out-of-range rows and a missing preset document. `deno check mod.ts`,
  `deno lint`, `deno fmt --check` and `deno test --allow-all content/ src/ utils/` pass (101 tests).
  HTTP smoke on a spare port: paging to the end, archived preset pull, wrong-user refusal, second
  user's empty statistics. Updated `docs/summary.md`.
