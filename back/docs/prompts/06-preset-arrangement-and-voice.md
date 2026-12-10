# Prompt 06 — A manual pattern's arrangement and voice

> Faithful record of the user's instruction. Companion:
> [`../plans/06-preset-arrangement-and-voice.md`](../plans/06-preset-arrangement-and-voice.md).
> Mobile half: [`mobile/android/docs/plans/20-preset-modes-and-history.md`](../../../mobile/android/docs/plans/20-preset-modes-and-history.md) (decision **D124**).

## Original brief (2026-12-09, verbatim)

> A very important point:
>
> Currently, manual presets only contain a name and a description! We might want to allow manual
> presets to also control the arrangement of translations and the choice of reciter. It was a
> mistake to limit manual presets to just a name and description; let's include the reciter and
> translation settings as well. (Note: the "silence" option isn't needed here, since it's a manual
> setup.)
>
> Please draft a plan and prompts for the backend, and also update the mobile app accordingly.
>
> In short, presets can be either automatic or manual; while they share most of the same
> components, their playback behavior differs.

## Standing constraint (same session, about backend work)

> If we need to do anything in the backend, please just create a proper plan and prompt `.md` files
> here `/Users/syd/work/Hawraa/back/docs`.

So this repository gets **documents, not code**, for its half of the round. The mobile app is
implemented in the same turn.

## What the brief actually changes, read strictly

| The sentence | What it forbids | What it requires |
|---|---|---|
| "manual presets **only contain a name and a description**" | Treating that as the intended design — it is named as a mistake | A manual pattern gains content: an arrangement and a voice |
| "control the **arrangement of translations**" | Inventing a new "layout" concept for manual patterns only | The *same* ordered text layers an automatic pattern's page is projected from |
| "and the **choice of reciter**" | Leaving a manual session in whatever voice the reader happened to have | A pinned voice on the pattern, applied to the session |
| "the **'silence' option isn't needed** here" | Offering silence, repeats or gaps in a manual pattern's editor | An arrangement of panes only — nothing that describes timing |
| "they **share most of the same components**, while their **playback behavior differs**" | Two parallel models, two editors, two wire shapes | One model where `mode` alone decides what the components *do* |

## The one decision the backend has to make

**Is an arrangement a new field, or the existing `steps`?**

The device already answers this: `PageLayout.fromPreset` projects **one** ordered text-step list into
panes, for both modes, and `PresetSequenceBuilder` ignores a manual pattern's steps entirely
(substituting the plain one-ayah recipe). A manual pattern's arrangement therefore **is** its
`translation`/`tafsir` steps. Adding a `layers` field would give the server two representations of
the same fact — and one of them would be redundant for every automatic pattern, whose arrangement is
exactly its recipe.

So: **no new field, no migration, no endpoint** (plan 06 BD16–BD21). The work is the invariant, an
audit that nothing breaks it, and the tests that pin it.

## Instructions for the backend agent

1. **Read plan 05 first.** BD1/BD2 (the mode is stored, never inferred from `steps.length`) and BD9
   (a mode change never touches `steps`) are the foundation this plan stands on. Do not restate them.
2. **Do not add a field.** If you find yourself writing `layers`, `layout` or `arrangement` into
   `preset_pure`, stop and re-read plan 06 §2 (BD17).
3. **Do not normalise.** A manual pattern with an `ayah` step, or with a `reciterKey` that names a
   juz-only voice, is stored exactly as sent (BD21). The device degrades at play time, where the
   catalogue is known.
4. **Do not reject steps in manual mode** in the validator (BD18). The pattern may be carrying the
   recipe the reader built before switching — that is the point of BD9.
5. **Audit before editing.** `add`, `update`, `syncPresets`, `gets`, `setDefault`: confirm none of
   them filters or rewrites `steps` by `mode`. If the answer is "nothing to change", say so in the
   progress log — that is a real result, not a missing one.
6. **Prove the echo.** `syncPresets` must return the kept row with `steps` and `reciterKey` intact;
   a second device adopts the response verbatim (`PresetSync.adopt` on the client). Exercise it over
   HTTP with a throwaway script (`ignore-scripts/`, git-ignored), the way plan 05 task 8 did — the
   repo has no Mongo test harness, and bolting a non-hermetic DB test into `deno test` was rejected
   there for the same reason.
7. **Keep the docs honest.** `AGENTS.md` §5.3 and `docs/summary.md` must say what `steps` means per
   mode, because the next agent will read the model and assume "steps ⇒ recipe" unless told
   otherwise.
8. **`deno check mod.ts`, `deno lint`, `deno fmt --check` green** before you call it done, and append
   a dated log entry to plan 06 — including the audit's result.

## What "done" looks like

A manual pattern created on one device — two translation layers in a chosen order plus a pinned
reciter — is stored exactly as sent, comes back with the layers in order and the voice intact,
survives `automatic → manual → automatic` without losing a single step, and arrives on a second
device through `preset/syncPresets` unchanged. And nothing server-side ever decides what a manual
pattern *does* from its `steps`.
