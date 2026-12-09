# Prompt 05 — Two kinds of recitation pattern, and a history that remembers its sound

> Faithful record of the user's instruction. Companion:
> [`../plans/05-preset-modes-and-history.md`](../plans/05-preset-modes-and-history.md).
> Mobile half: [`mobile/android/docs/plans/20-preset-modes-and-history.md`](../../../mobile/android/docs/plans/20-preset-modes-and-history.md).

## Original brief (2026-12-09, verbatim intent)

> Currently, when creating a preset for recitation, there is only an "automatic" playback mode. This
> mode follows a set sequence — reciting a verse, then the translation, then a pause — continuing
> until a specified point. I would like to introduce two types of presets by adding a "manual" mode.
> In this manual mode, you simply define a name and a description.
>
> When you go to the main Quran screen and select a verse, these manual presets should appear in the
> recitation floating window. Each preset — whether automatic or manual — should have its own
> distinct icon so they can be easily differentiated.
>
> When a manual preset is selected, a button with an attractive icon will appear on the left side of
> the screen. Tapping this button indicates that you have manually completed the recitation up to
> that point; the currently active verse (or the one whose audio just played) will then be marked as
> "read up to this point" — essentially, a "history item" is created for it.
>
> For automatic presets, we will track progress as follows: the point where a full cycle of the
> preset was last completed will be marked as "read up to this point." In this context, being
> "completed up to this point" also means that a history item has been generated.
>
> The second point concerns "history items." Each history item can include the following attributes
> (which we will use to resume the session or create a new history item based on the previous one):
>
> - The ambient sound (background audio) used during playback.
> - The volume level at which it was played.
> - Which audio enhancement settings were used.
> - And most importantly, which recitation pattern the history item is based on.
> - If there is anything else you think we could store within the history item, please go ahead.
>
> The history display screen should also be segmented based on the available recitation patterns.
> Please look at this project's history item management to get some inspiration:
> `/Users/syd/work/Pejvak/android`.

## Standing constraint (same session, about backend work)

> If we need to do anything in the backend, please just create a proper plan and prompt `.md` files
> here `/Users/syd/work/Hawraa/back/docs`.

So this repository gets **documents, not code**, for its half of the round.

## What the brief actually changes, read strictly

| The sentence | What it forbids | What it requires |
|---|---|---|
| "only an automatic playback mode … add a manual mode" | A mode inferred from an empty step list. A manual pattern *has* no steps | A stored mode on the preset, and on every history row it produces |
| "you simply define a name and a description" | Reusing the step editor with its validation | The manual editor is a name, a description and nothing else; save is valid on the name alone |
| "these manual presets should appear in the recitation floating window" | A separate "manual" surface or a mode switch on the box | Both kinds in the one selection box, chosen the way the reader already chooses |
| "each preset … its own distinct icon" | Telling the two apart by a text badge or by reading the name | Two drawn marks that differ at 13 dp |
| "a button … on the left side of the screen" | A centre overlay, a dock action, a menu item | A physical-left control that exists only while a manual pattern is open |
| "the currently active verse (or the one whose audio just played)" | Guessing a verse from scroll position alone | Prefer the sounding verse; fall back to the verse in view (round 12 superseded this with "the verse the rule crosses" — see the note at the end) |
| "essentially, a history item is created for it" | A "mark" that is a flag on the verse rather than a row | The mark closes a real sitting row at that verse |
| "the point where a full cycle of the preset was last completed … is marked as read up to" | A separate progress mechanism for automatic patterns | The existing sitting lifecycle: a completed run *is* the history item |
| "the ambient sound … the volume … which audio enhancement settings" | A single "settings" blob, or a reference to current preferences | A per-row **snapshot** of the bed, its level, the volume and the enhancer curve |
| "most importantly, which recitation pattern" | A row that only knows the preset's *id* | The pattern's name and mode, kept even after the preset is deleted |
| "segmented based on the available recitation patterns" | Segments for patterns with no history, or a mode filter | One segment per pattern that has rows, plus the unfiltered view |

## Where the inspiration was taken (Pejvak)

Read at `/Users/syd/work/Pejvak/android`, and adopted rather than copied:

- **A conditions snapshot travels with the record.** Pejvak stores the ambient tone/level, volume and
  enhancer settings alongside a listening session so "resume" restores the *sound*, not just the
  position. Same here, as `PlaybackConditions` (seven flat fields).
- **A level with no bed is not a bed.** Pejvak's `capturedAmbientTone` treats level zero as "none"
  rather than recording the last-chosen id, because the picker keeps the id while the slider sits at
  zero. Adopted verbatim: level 0 ⇒ `ambientTone: "none"`.
- **History grouped by what produced it, then by day.** Pejvak groups by track/pattern with section
  headers; here the grouping is the segment rail plus the existing day sections.
- **A detail sheet of icon-labelled facts.** Pejvak's session detail lists labelled rows rather than
  a paragraph; the history detail sheet is the same idea (`Fact(icon, label, value)`).

Deliberately **not** taken: Pejvak's tombstone-based delete (this backend's rows are device-owned and
never shared — see BD8), and its per-track playback queues (out of scope for this round).

## Round 12 note (2026-12-09, after the owner's first on-device look)

The mobile plan records decision **D120**, which reworked the manual affordance the brief describes as
"a button … on the left side": it is now a *read-up-to bar* at the physical right edge, and the verse
marked is the one the 1 px rule **crosses**, not the sounding one. That is a client-side choice and
changes **nothing** the backend stores — the client still sends the mark's verse and bills the
wall-clock span into `activeSec` (BD13). It only means that, if this half ever needs to describe the
mark, it should say "the crossed verse", not "the sounding verse".
