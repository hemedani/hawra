# Plan 06 — What a manual pattern arranges, and who recites it (backend side)

> Roadmap **and** record. Tick the box, append a log entry, after every small task.
> Where this plan and the code disagree, **the code is right and this file is a bug.**

**Status:** **audited & documented** 2026-12-09 — **no functional code change was needed**, which is
the plan's own conclusion (§1). The model/echo docs were updated and the invariant verified end-to-end
over HTTP (25 assertions). Authored 2026-12-09 from the shipped mobile client (round 15). Mobile half:
[`mobile/android/docs/plans/20-preset-modes-and-history.md`](../../../mobile/android/docs/plans/20-preset-modes-and-history.md)
(decision **D124** there; `BD*` here). Read [plan 05](05-preset-modes-and-history.md) first: this
plan assumes its invariants (BD1/BD2/BD9) and does not restate them.

---

## 1. Goal

A manual pattern used to be a **name and a description**. The owner's correction:

> "It was a mistake to limit manual presets to just a name and description; let's include the reciter
> and translation settings as well. (Note: the 'silence' option isn't needed here, since it's a
> manual setup.) … In short, presets can be either automatic or manual; while they share most of the
> same components, their playback behavior differs."

So a manual pattern now also carries:

1. **An arrangement** — which translations/tafsirs the page shows under the verse, in what order.
2. **A voice** — the reciter whose audio the reader's own play taps use during that session.

What it must **not** carry is a *recipe*: nothing plays by itself, so repeats, gaps and silences
have no meaning there, and the device's manual editor never creates them.

**The finding this plan is built on:** the server already stores everything needed. `preset_pure`
has `mode`, `steps` and `reciterKey`, `presetInput`/`presetPatch`/`presetSyncFields` accept all three
for any mode, and `syncPresets` copies them verbatim in both the insert and the LWW-update branch. A
manual pattern's arrangement **is** its ordered text steps — the same `presetStep_pure` rows an
automatic recipe uses — because the device projects both through one function
(`PageLayout.fromPreset`), and the player deliberately ignores a manual pattern's steps
(`PresetSequenceBuilder` substitutes the plain one-ayah recipe).

Therefore this plan adds **no field, no column, no endpoint and no migration**. What it adds is the
**invariant** that makes the reuse safe, a small audit so nothing quietly breaks it, and the tests
that pin it.

## 2. Decisions

| ID | Decision | Rationale | Status |
|---|---|---|---|
| BD16 | **For `mode = "manual"`, `steps` are the page *arrangement*, not a recipe.** The server stores them verbatim and never derives behaviour from them without checking `mode` first: not "is this playable", not "this pattern has no recipe", not coverage intent. | One representation, two meanings, decided by the mode that already travels with the row (BD1). The alternative — a second `layers` field — would be a second source of truth that the device would have to keep in sync with `steps`, and it would *disagree* for every automatic pattern, whose arrangement is exactly its recipe. | resolved 2026-12-09 |
| BD17 | **No `layers` / `layout` / `arrangement` field is added.** A manual pattern's panes are its `translation`/`tafsir` steps, in order. | `PageLayout.fromPreset` on the device is already "the ordered text steps, deduped by key, verse first". A parallel field would need its own validation, its own merge rule and its own migration, and would immediately be redundant for automatic rows. Adding it "for clarity" would create the ambiguity it claims to remove. | resolved 2026-12-09 |
| BD18 | **A manual pattern may legally carry `ayah` and `silence` steps, and the server never strips them.** | They are what makes a mode switch lossless (BD9): a reader who tries manual and comes back must find their recipe intact. They arrange nothing (a silence has no `textKey`; the verse is always on the page), so they are inert in manual mode. Stripping them would silently destroy work at the moment the reader is *experimenting*, which is the worst possible moment. | resolved 2026-12-09 |
| BD19 | **`preset.reciterKey` on a manual pattern means "the voice of the session".** On an automatic pattern it is the run's default voice (a step's own `reciterKey` still wins). Same field, mode-dependent meaning, documented in the model. | A manual pattern plays nothing, so it cannot hand a voice to a player — the device applies the pinned key to the reader's *selected* voice instead, and the dock then says whose voice is sounding. A second field for the same string would be a distinction without a difference. | resolved 2026-12-09 |
| BD20 | **No new act and no new endpoint.** The existing `preset/syncPresets` round trip is the whole wire, and `preset/gets` is projection-driven (`selectStruct("preset", 2)`), so a client that asks for `steps` receives them. | The risk here is not a missing capability, it is a **silent normalisation**: a validator that drops `steps` when `mode` is manual, a projection that omits them, or an update branch that writes `steps: []` on a mode change. Those are the only ways this feature can break, and each is one grep away. | resolved 2026-12-09 |
| BD21 | **The device ships first and the server must not "fix" what it sends.** If a payload looks odd (a manual pattern with an `ayah` step, an arrangement with two steps for the same key, a pinned voice that is juz-only), the server stores it and says nothing. | Same rule as BD5 (the server does not normalise a history snapshot): a manual pattern is the reader's own arrangement, and "correcting" it would rewrite their intent on the next pull. The client degrades an unusable pinned voice locally, at play time, where the catalogue is known. | resolved 2026-12-09 |

## 3. What the wire already carries

No shape change. Reproduced here so the audit in §4 has a checklist:

```jsonc
// preset/syncPresets — one row (the client's PresetSync.pushPresets)
{
  "clientId": "…", "name": "تلاوت با پرهیزگار", "description": "با تأنی، دو ترجمه",
  "mode": "manual",                       // BD1 — stored, never inferred
  "steps": [                              // BD16 — the ARRANGEMENT when mode is manual
    { "kind": "translation", "textKey": "fa.ansarian" },
    { "kind": "tafsir",      "textKey": "almizan" }
  ],
  "reciterKey": "parhizgar",              // BD19 — the voice of the session
  "autoAdvance": true, "ayahGapMs": 0,    // inert in manual mode; kept for a lossless switch (BD18)
  "isDefault": false, "isArchived": false, "updatedAtMs": 1765300000000
}
```

`repeat`, `gapMs`, `speed`, `languageCode`, `audioEditionKey`, `pauseFromVerse` are **not sent** for
an arrangement (the device creates panes with their defaults), but the server must keep accepting
them: a pattern switched from automatic still has whatever its recipe had (BD18).

## 4. Tasks

- [x] **1.** `models/preset.ts`: rewrite the `mode` doc to state BD16 in one paragraph, and add a
  line to `steps` ("when `mode` is `manual` this is the page arrangement — see BD16/BD18") and to
  `reciterKey` ("the session's voice in manual mode — BD19"). No field changes.
- [x] **2.** Audit `src/presets/**` for anything that reads or writes `steps` for behaviour:
  `add`, `update`, `syncPresets`, `gets`, `setDefault`, `count`. Confirm that (a) nothing filters
  `steps` by `mode`, (b) nothing writes `steps: []` on a mode change, (c) `syncPresets` copies
  `steps` in **both** branches (insert and `updatedAtMs`-wins update). Record the result in the log;
  expect zero code changes and say so explicitly if that is the outcome.
- [x] **3.** `src/presets/presetInput.ts`: confirm `presetFields`/`presetPatchFields`/`presetSyncFields`
  accept `steps` alongside `mode: "manual"` (they share one definition, so this should already hold).
  Do **not** add a cross-field rule that rejects steps in manual mode — BD18 forbids it.
- [x] **4.** Verify the **echo**: `syncPresets` returns the kept row including `steps` and
  `reciterKey`, so a second device adopting the response receives the arrangement. If the response
  projection ever grows a `selectStruct`, `steps` must stay in it — add a comment saying why.
- [x] **5.** End-to-end over HTTP (the pattern plan 05 used, `ignore-scripts/plan06_drive.ts`,
  git-ignored), asserting at least:
  - a manual preset with two layers and a pinned voice is created and read back **field for field**;
  - `update` switching `automatic → manual` leaves `steps` **unchanged** (BD9/BD18);
  - `syncPresets` from a second device with a newer `updatedAtMs` replaces the row and the
    arrangement survives;
  - an older client's payload with `mode: "manual"` and `steps: []` is accepted and lands as sent;
  - `getMyPresetHistory` is unaffected (no shape change) — one row read back to prove it.
- [x] **6.** `AGENTS.md` §5.3 (a pattern is a mode + arrangement + voice; a manual one is not a
  recipe) and `docs/summary.md` (the `preset` model section: what `steps` means per mode, and that
  nothing server-side infers from them).
- [x] **7.** Add one line to plan 05's §7 ("Done when") pointing here, so the two plans read as one
  story about presets.

## 5. What this plan deliberately does **not** do

- **No `preset/play`-style validation** ("refuse a manual pattern with steps"): BD18.
- **No server-side projection of the arrangement** (a `layers` array in the response): the device
  computes panes from `steps` + the content it has bundled, and a server-side projection would need
  the device's registry to be authoritative on the server, which it is not (back/AGENTS.md D2).
- **No coverage change.** A manual pattern's coverage still comes from the ayahs a marked sitting
  completed (BD13/plan 05), never from its steps.
- **No web-client behaviour.** If a web client ever plays patterns, it must read `mode` first: a
  manual pattern's `steps` must never be played (BD16). That is a note for that client, not code
  here.

## 6. Progress log

- **2026-12-09** — Plan authored from the shipped client. The claim that "the wire already carries
  it" was checked, not assumed: `models/preset.ts` (`mode`, `steps`, `reciterKey`),
  `src/presets/presetInput.ts` (one shared field set for `add`/`update`/`syncPresets`) and
  `src/presets/syncPresets/syncPresets.fn.ts` (both branches copy `steps` + `reciterKey`) were read
  before writing §1. The mobile half is implemented and green; no backend file has been touched.
- **2026-12-09** — **Audited + documented (tasks 1–7); zero functional code changes — the plan's
  own expected outcome.** Model docs (`models/preset.ts`): `mode`, `steps` and `reciterKey` now state
  BD16/BD18/BD19 in their comments; **no field was added**. Audit of `src/presets/**`:
  `add` writes `set.steps`/`reciterKey` verbatim; `update` iterates the updatable keys and only
  writes the ones present, so a mode-only update never touches `steps` (BD9); `syncPresets` copies
  `mode`+`steps`+`reciterKey` in **both** branches (insert and the `updatedAtMs`-wins update);
  `gets`/`get` are projection-driven; `setDefault`/`count`/`remove` never read `steps`. Confirmed
  explicitly: **(a)** nothing filters `steps` by `mode`, **(b)** nothing writes `steps: []` on a mode
  change, **(c)** both sync branches copy them. `presetInput.ts` keeps one shared field set, so
  `steps` already coexists with `mode: "manual"`; no cross-field rejection was added (BD18). Echo
  (task 4): added a comment above the `syncPresets` "Pure" projection saying `steps`/`reciterKey`
  must stay if it is ever narrowed to a `selectStruct`. Docs: `AGENTS.md` §5.1 gained the per-mode
  paragraph (the pattern language lives in §5.1, not §5.3 which is the session row); the
  `docs/summary.md` preset section already states the per-mode meaning. Task 7's pointer in plan 05
  §7 is present.
- **2026-12-09** — **Verified end-to-end over HTTP (task 5).** Throwaway
  `ignore-scripts/plan06_drive.ts` against a fresh `hawraa_plan06` on `:1499`; **25 assertions, all
  green**: a manual preset with two layers + a pinned voice round-trips field for field through
  `add`→`gets` (arrangement order preserved); `automatic → manual → automatic` leaves `steps`
  byte-identical; a second device's newer `syncPresets` replaces the arrangement in order, keeps the
  new voice and name, and the **echo** carries `steps`+`reciterKey` (BD20); an older payload with
  `mode: "manual", steps: []` lands exactly as sent (BD14/BD21, not repaired or rejected); and
  `getMyPresetHistory` still returns a sitting (no shape change). `deno check mod.ts`, `deno lint`,
  `deno fmt --check` green.

## 7. Done when

A manual pattern created on one device — two translation layers in a chosen order, a pinned reciter
— is stored exactly as sent, comes back from `preset/gets` with the layers in order and the voice
intact, survives a mode switch to automatic and back without losing a single step, and arrives on a
second device through `preset/syncPresets` unchanged. And nothing in the server ever decides what a
manual pattern *does* from its `steps`.

## 8. The seeded pair is the first real payload (round 16)

The client now seeds **three** presets on a fresh install, two of which exercise exactly this plan.
They are ordinary rows — no new field, no new act — but they are the first data the server will
receive in this shape, so they double as the fixture for §7's "done when":

| `clientId` | `mode` | `steps` (order matters) | `reciterKey` |
| --- | --- | --- | --- |
| `builtin.dual` | `automatic` | `ayah` → `translation fa.ansarian` → `translation fa.maleki` | `shakernejad` |
| `builtin.manual` | `manual` | `translation fa.ansarian` → `translation fa.maleki` | `shakernejad` |
| `builtin.single` | `automatic` | `ayah` → `translation fa.ansarian` | `null` |

Two things to notice, because a "helpful" server-side tidy-up would break both:

1. **`builtin.manual` has no `ayah` step.** That is not a truncated recipe — a manual pattern's steps
   are its *arrangement* (BD16), and nothing in them is ever played. Do not "repair" it by inserting
   an ayah step, and do not reject it for having no playable cue.
2. **`reciterKey` is pinned on both Shakernejad rows.** It is the run's default voice for the
   automatic one and the session's voice for the manual one — the same field, two behaviours. Do not
   null it when `mode` is `manual`, and do not copy it onto the `translation` steps.

Verification on the server is the same round trip as §7: seed a fresh device, let `preset/syncPresets`
push, then `preset/gets` and compare `mode`, the step order and `reciterKey` byte for byte. A response
that reorders the layers, drops the manual row's `reciterKey`, or injects an `ayah` step fails this
plan even though nothing threw.
