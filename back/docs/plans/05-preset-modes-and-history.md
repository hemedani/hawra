# Plan 05 — Preset modes & the sound of a history item (backend side)

> Roadmap **and** record. Tick the box, append a log entry, after every small task.
> Where this plan and the code disagree, **the code is right and this file is a bug.**

**Status:** **implemented** 2026-12-09 (tasks 1–10); `deno check mod.ts`, `deno lint`, `deno fmt
--check` green and the wire exercised end-to-end over HTTP. Authored 2026-12-09.
Mobile half landed the same day: [`mobile/android/docs/plans/20-preset-modes-and-history.md`](../../../mobile/android/docs/plans/20-preset-modes-and-history.md)
(decisions D111–D120 there; `BD*` here).

---

## 1. Goal

The device now records three things this server has never been told:

1. **A preset has a mode.** An *automatic* pattern runs an ordered recipe by itself; a *manual*
   pattern is a name, a description, and the reader reciting at their own pace, marking the verse
   the read-up-to rule crosses (round 12, D120).
2. **A sitting remembers the sound it was heard in.** Ambient bed and level, volume, the enhancer
   curve — plus the reciter's *display name* and the speed — as a **snapshot**, so a resume on
   another device reproduces the session instead of merely its position.
3. **A sitting says how it ended.** `completed` (the pattern reached its own end) and
   `markedManually` (the reader's mark closed it) are two different statements that today's
   `status: finalized` conflates.

Without this plan the client's own sync already degrades in a specific, silent way: `PresetSync`
sends `mode`, the seven sound fields and `completed`/`markedManually` in `presetSession/start` and
`/finalize`, and `preset/syncPresets` carries `mode`. If the validators do not know those keys the
push is rejected field-by-field (or stripped), the row stays `pending` locally and never lands —
history on a second device keeps the old shape forever, and a manual pattern arrives as an
automatic one with an empty step list, which is the one thing the client refuses to infer.

## 2. Decisions

| ID | Decision | Rationale | Status |
|---|---|---|---|
| BD1 | `preset.mode` is `enums(["automatic","manual"])`, `defaulted("automatic")` | A mode is a property of the pattern, and every existing row is automatic. The default makes an old document readable without a migration pass | pending |
| BD2 | The mode is **never** derived from `steps.length === 0` | A manual pattern legitimately has no steps, and a half-built automatic one may briefly have none too. Inferring it would turn "I haven't added a step yet" into "this is a manual session", and would silently rewrite a pattern's kind when its last step is deleted | pending |
| BD3 | `presetSession.mode` is a **snapshot** enum, `defaulted("automatic")` | Same rule as `presetName`: the sitting must still say what kind of pattern produced it after the preset is edited, archived or deleted | pending |
| BD4 | The sound is **seven flat fields**, not a nested object and not a JSON string | `PlaybackConditions` on the device is flat, `$max`/`$set` merge per field, and a nested document would need a second merge rule for zero benefit. A JSON string would make "which sessions were heard with rain" unqueryable | pending |
| BD5 | `ambientTone` is a string id with the sentinel `"none"`; `ambientLevel: 0` means **no bed** | The device's rule is that a level without a bed is silence pretending to be ambience, so level zero is the off switch and the tone id is not meaningful. The server **stores what it was sent** and does not "fix" the pair: normalising history is rewriting it | pending |
| BD6 | `completed` and `markedManually` are booleans merged with `$max` | `true` is terminal. `finalize` may arrive twice (the reader left; the process died), and a retried request must not flip a completed sitting back to partial | pending |
| BD7 | `reciterName` is stored beside `reciterKey` | The catalogue renames voices. History must keep the name the reader saw, exactly as `presetName` already does for patterns | pending |
| BD8 | `presetSession/delete` is a **hard delete** scoped to `user._id` + `clientId` | The row is minted and owned by one device and is never shared, so a tombstone would add a merge rule and a filter on every read for a row nobody else can see. Considered and rejected: soft delete with `deletedAt` — it earns its keep only when other clients can resurrect a row, which is not this system | pending |
| BD9 | `preset/syncPresets` and the preset writes accept `mode`, and a mode change **never touches `steps`** | Switching to manual to try it must not destroy the recipe the reader built; the device keeps the steps and so must the server | pending |
| BD10 | No "segments" or "patterns" endpoint | The history screen's segments are `group by presetClientId` over rows the client already has, named by the live preset or the snapshot. A dedicated act would be a second source of truth for a grouping the data already expresses | pending |
| BD11 | `getMyPresetHistory` gains **no** parameters and no shape change | It is projection-based (`selectStruct`), so the new fields are returned as soon as the model has them. Adding a `mode` filter would be a query the client can already answer locally | pending |
| BD12 | `presetSession/start` stays idempotent on `clientId` and **ignores** a repeat payload's changed sound | A retried start after a lost response must return the same row, not rewrite the conditions of a sitting already in progress. The sound of a row is what it was *opened* with | pending |
| BD13 | `activeSec` is **whatever the client bills**; for a manual row that is the wall-clock span from the row's start to the mark, not playback time | Nothing plays in a manual session, so a "time playing" counter is zero for every manual row and the reader's twenty-minute recitation would be filed as 0 seconds. The client bills the span at `mark` (round 12, D120); the server stores it and must **not** recompute it from `startedAt`/`endedAt` — the device knows what the reader was doing between the two, and a server-side subtraction would also count an abandoned app sitting in the background | pending |
| BD15 | **`presetSession` is the only source of history; `readingSession` is a statistics ledger.** The client no longer writes a `readingSession` per page — it writes one per *visit* and never shows it in history — and it now **deletes** a preset sitting that was closed unfinished instead of finalizing it with `completed = false`. So the server must expect: sittings that simply never arrive (a run abandoned before its cycle ended), and a `finalize` that is always `completed = true` for rows that do arrive | The owner's report was that the history was filling with items for merely opening a page. The rule is now "a history item is evidence that a recitation finished", enforced on the device by not writing the row at all — which is cheaper and more honest than writing it and filtering it out server-side. `completed` stays in the model because old rows and recovered (abandoned) sittings still carry it, and `getMyPresetHistory` must keep returning it | pending |
| BD16 | **A legacy row with no `completed` key is completed iff its `status` is `"finalized"`.** `getMyPresetHistory` normalizes that one missing case (`$ifNull`), and never rewrites an explicit `false`; the mobile pull also accepts the missing-key legacy shape | Documents written before plan 05 shipped (2026-11-15/16 in the owner's DB) have no `completed` field at all; Lesan's model default is applied on write, not read, so the field arrives missing and the client's non-null default decoded it as `false`, hiding the owner's whole existing history. Old `status: "finalized"` was the only history; `"abandoned"` stays excluded. No DB migration needed | implemented 2026-12-18 |
| BD14 | Every new `start`/`syncPresets` field is **optional in the validator**, defaulted server-side to the model's own default (`mode` ⇒ `automatic`, `ambientTone` ⇒ `none`, …) | An installed older build omits these keys. Rejecting its `start` would strand the sitting in `pending` forever, which is exactly the silent sync failure this plan exists to prevent. The defaults equal what an untouched device would send, so an absent field means "no bed / full volume / flat enhancer", never a server-side guess about the reader | pending |

## 3. The shape, exactly

```ts
// models/preset.ts — preset_pure gains one field
mode: defaulted(enums(["automatic", "manual"]), "automatic"),

// models/presetSession.ts — presetSession_pure gains eleven
mode: defaulted(enums(["automatic", "manual"]), "automatic"),
reciterName: optional(string()),
ambientTone: defaulted(string(), "none"),
ambientLevel: defaulted(number(), 0),
volume: defaulted(number(), 100),
enhancerEnabled: defaulted(boolean(), false),
enhancerBoostDb: defaulted(number(), 0),
enhancerBassDb: defaulted(number(), 0),
enhancerTrebleDb: defaulted(number(), 0),
completed: defaulted(boolean(), false),
markedManually: defaulted(boolean(), false),
```

That is **twelve** new fields across two models — one on `preset`, eleven on `presetSession`.
`reciterKey` and `speed` already exist on `presetSession`.

`volume` is 0…100 (the device's `VOLUME_MAX`); the enhancer gains are dB, negative for a cut.
`ambientLevel` is the device's `normalizeTone` range, 0…100 — the server does not re-validate the
band, only the type: a snapshot outlives the picker that produced it.

## 4. The wire the client already sends

`PresetSync.pushSitting` (mobile `data/sync/PresetSync.kt`) is the contract; this plan makes the
server agree with it rather than the other way round, because the client shipped first.

```jsonc
// presetSession/start
{ "clientId", "presetClientId?", "presetName", "startedAt", "surah", "ayah", "page?",
  "reciterKey?", "reciterName?", "speed",
  "mode",                                     // "automatic" | "manual"
  "ambientTone", "ambientLevel", "volume",
  "enhancerEnabled", "enhancerBoostDb", "enhancerBassDb", "enhancerTrebleDb" }

// presetSession/finalize
{ "clientId", "endedAt", "activeSec", "ayahsCompleted", "stepsCompleted",
  "completed", "markedManually", "status?": "finalized" | "abandoned" }

// presetSession/delete
{ "clientId" }
```

## 5. Tasks

- [x] **1.** `models/preset.ts`: add `mode` (BD1) with the doc that forbids inferring it from
  `steps.length` (BD2).
- [x] **2.** `models/presetSession.ts`: add the eleven fields (BD3–BD7), each with a one-line doc
  saying **snapshot**, and a note on `ambientTone`/`ambientLevel` that the server does not normalise.
- [x] **3.** `src/presetSessions/start/start.val.ts`: accept the new `set` keys **as optional**
  (BD14); `start.fn.ts` writes them, filling any absent value from the model default, and **keeps**
  the existing idempotency guard untouched (BD12).
- [x] **4.** `src/presetSessions/finalize/finalize.val.ts` + `.fn.ts`: accept `completed` /
  `markedManually` and merge them with `$max` (BD6); keep `status` as the lifecycle word.
- [x] **5.** `src/presetSessions/delete/` — new act (`delete.fn.ts`, `delete.val.ts`, `mod.ts`),
  `set: object({ clientId: string() })`, hard delete scoped to the user (BD8); register it in
  `src/presetSessions/mod.ts` and the barrel.
- [x] **6.** `src/presets/presetInput.ts` + `add`/`update`/`syncPresets`: accept and round-trip
  `mode`, never touching `steps` (BD9).
- [x] **7.** `getMyPresetHistory`: confirm the new fields survive `selectStruct`/`projectionOrPure`
  and that no default projection hides them (BD11) — no code change expected, so the task is a
  **test**, not an edit.
- [x] **8.** Tests (`src/presetSessions/*_test.ts`): a start→finalize round trip preserves the
  sound and the mode; a retried `start` with different conditions does **not** rewrite the row; a
  double `finalize` keeps `completed: true`; `delete` removes only the caller's row; an old row
  without `mode` reads as `automatic`.
- [x] **9.** `deno task dev` + playground: create a manual preset, start a sitting with a rain bed
  at level 40, mark it with the read-up-to bar, read it back via `getMyPresetHistory` — every field
  present.
- [x] **10.** `AGENTS.md` §5.3 (a sitting now records its sound and its mode), §6 (the merge row for
  the new booleans), `docs/summary.md` (the two model sections + the acts table).

## 6. Progress log

- **2026-12-09** — Plan authored from the shipped client, not from a guess: the field names and
  defaults in §3/§4 were read out of `mobile/android/.../PresetWire.kt`, `PresetSync.kt`,
  `PlaybackConditions.kt` and the Room migration `MIGRATION_3_4` (schema v4), so the two halves cannot
  disagree on spelling. No backend file has been touched yet. The mobile half is implemented, green
  (804 unit tests) and awaiting the owner's on-device pass.
- **2026-12-09** — Round 13 (mobile D121) checked against this plan. Nothing in the wire format
  changed, but two *behaviours* did, and both matter to the server: an unfinished sitting is now
  **deleted locally** rather than finalized (`finish(completed = false)` ⇒ `dao.delete`), and
  `reading_sessions` stopped being history. Added **BD15** so the backend does not build a
  `completed = false` path or a reading-session history view that no client will ever populate.
- **2026-12-09** — Verification pass against the now-shipped client, including round 12 (D120). Every
  one of the twelve fields still matches `PresetSittingDto`/`PresetSessionEntity` column-for-column
  (`ambientLevel`/`volume` `Int`, enhancer gains `Double`, `ambientTone` default `"none"`). Corrected
  the field counts (eleven on `presetSession`, twelve across both models), the mobile decision range
  (D111–D120), the manual-mark prose (the read-up-to rule, not a seal), and added **BD14** so the new
  `start` keys are optional — an older build's payload must not be rejected into a permanent
  `pending`. No backend code written, per the prompt's standing constraint.
- **2026-12-09** — **Implemented (tasks 1–10).** Models: `preset.mode` (BD1/BD2);
  `presetSession` gained the eleven snapshots (BD3–BD7) with `boolean` imported. Acts:
  `start` accepts the new keys as optional and fills defaults (BD14), keeping the idempotency guard
  (BD12); `finalize` accepts `completed`/`markedManually` and `$max`-merges them (BD6); new
  `presetSession/delete` (hard delete scoped to `user._id`, BD8) registered in
  `src/presetSessions/mod.ts`; `presetInput` + `add`/`update`/`syncPresets` round-trip `mode`
  (BD9). `getMyPresetHistory` needed no change — the pure projection already carries the fields
  (BD11). `deno check mod.ts`, `deno lint`, `deno fmt --check` all green (157 files).
- **2026-12-09** — **Task 8 Ruling:** the repo has no Mongo test harness (its `deno test` covers
  pure modules only, and booting `mod.ts` against an empty DB fails in `ensureIndexes`). Rather than
  bolt a non-hermetic DB test into `deno test`, the five cases were exercised end-to-end over HTTP
  against a throwaway DB (`ignore-scripts/plan05_drive.ts`, `ignore-scripts/plan05_extra.ts`,
  git-ignored). Result: start→finalize preserves mode + all seven sound fields + `reciterName`;
  a retried `start` with different conditions does **not** rewrite the row (BD12); a double
  `finalize` keeps `completed: true` (BD6); a legacy `start` with none of the new keys lands with the
  model defaults (BD14); `delete` removes only the caller's row and refuses another user's
  (BD8) — **15 + 8 assertions passed**. Cost if wrong: those checks are throwaway, not part of the
  permanent suite.

## 7. Done when

A manual preset and an automatic one both sync; a sitting opened with a rain bed at level 40, volume
80 and +3 dB of bass comes back from `getMyPresetHistory` on another device with exactly those
numbers, its mode, its reciter's name, and whether it was completed or marked manually — and the
device can delete that row and have it stay deleted.

> Continued by [plan 06](06-preset-arrangement-and-voice.md): a manual pattern is no longer only a
> name and a description — it now carries an **arrangement** (ordered translation/tafsir layers) and
> a **voice**, both inside the fields this plan already added (`mode`, `steps`, `reciterKey`). Read
> plan 06 before changing anything that reads `steps`.

- **2026-12-18** — **Legacy-history fix (BD16):** the owner's real VPS data exposed that rows
  written before plan 05 (2026-11-15/16) have **no `completed` key at all** — Lesan applies
  `defaulted(false)` on write, not read, so the client decoded the missing field as `false`
  and `pullHistory` skipped every existing history row (the preset itself pulled fine). Backend
  `getMyPresetHistory` now normalizes only the missing case with `$ifNull` before `$project`:
  missing `completed` ⇒ `status == "finalized"`; explicit `false` stays `false`. Verified over
  HTTP against the local copy of the owner's DB (2 finalized legacy rows ⇒ `true`, 2 abandoned
  ⇒ `false`) and a fresh explicit-`false` row stays `false`; `deno check/lint/fmt --check` green.
  Mobile `PresetSessionPullDto.completed` is nullable and `isHistory = completed ?: (status ==
  "finalized")`, with `PresetSyncPullTest.history_pull_adopts_legacy_finalized_rows_that_predate_the_completed_flag`
  pinning it, so the current APK also works before the backend is redeployed.
