# Prompt 20 — Two kinds of recitation pattern, and a history that remembers its sound

> Faithful record of the owner's instruction. Companion:
> [`../plans/20-preset-modes-and-history.md`](../plans/20-preset-modes-and-history.md).
> Backend half: [`back/docs/prompts/05-preset-modes-and-history.md`](../../../../back/docs/prompts/05-preset-modes-and-history.md).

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

Honoured: the backend half of this round is **documents only** (plan 05 + prompt 05 there). The
mobile half is implemented in this repository.

## What "anything else worth storing" was read to include

The owner left the list open, so these were added and are visible in the detail sheet:

| Stored | Why it earns its place |
|---|---|
| **Mode** of the pattern (`automatic` / `manual`) | A row's *kind* changes what the row means: a completed run versus a sealed session. The rail and the row both read it. |
| **Reciter's display name** (beside the key) | The catalogue renames voices; a row that says "the one you were listening to" must still be able to name them. |
| **Speed** | A 1.5× run covers far more verses per minute; without it the duration reads as slowness rather than as a choice. |
| **`completed`** and **`markedManually`** as separate facts | "The pattern finished its cycle" and "the reader said they got here" are different statements that one `status: finalized` conflates. |
| **The page span** | Already present, now shown: `pages` lets the summary count pages touched without re-deriving them. |
| **A capped event timeline** | Already present from Phase 5; kept, because it is the only record of *how* a sitting went rather than how it ended. |

Deliberately **not** stored: the device model, the app version, and the ink/theme in force — none of
them changes what the session sounded like, and each would be a field to keep true forever.

## Clarifications this brief left open, and how they were resolved

| Question | Resolution | Where |
|---|---|---|
| What does selecting a manual preset *do*? | Opens a **session**: the pattern is loaded at the selected verse and **nothing starts playing**. The reader is the clock | D112 |
| Which verse does the seal mark? | The sounding verse if anything is playing or prepared; otherwise the verse in view | D113 |
| What happens after a mark? | The row closes there and a **new** one opens at that verse, so continued recitation is still recorded | D114 |
| What if the reader marks nothing and leaves? | The untouched tail is **deleted** (manual, unmarked, < 3 s, no progress) rather than shown as a 0-second row | D119 |
| Do manual presets appear in the layout sheet? | No — a manual pattern has no layers, so listing it there would blank the translations. It is offered in the selection box | §10.6 |
| Is the history filter by mode or by pattern? | By **pattern** — the brief's word — and only patterns that actually have rows | D116 |
| Should resume create a new item or edit the old one? | A **new** sitting; the old row is history and is never mutated | D117 |
| Where does the seal sit in an RTL app? | **Superseded in round 12**: the control is a ruler at the **physical right** edge with a 1 px line running to the middle of the screen, and the mark is taken from the verse the line crosses | D120 |

## Round 12 addendum — what the first on-device look changed

Three findings, one decision (**D120**):

1. **The seal was not glass.** It was an opaque accent disc with a rim, which read as a piece of
   another app over scripture. The tab and its close button are now `FrostedSurface`s — the same
   real-blur pane as the header, the dock and the selection box.
2. **It was on the wrong side and marked the wrong verse.** It is now on the physical **right**, a
   rectangle rather than a circle, with a **close** button beside it and a thin rule pointing at the
   page; a tap marks the verse **the rule is crossing**, not the one that happens to be sounding.
3. **It disappeared when a verse's play seal was tapped.** This was the serious one, and it was
   architectural: a manual pattern was modelled as a *loaded run*, so `onPlayElement` had to call
   `onExitPreset()` to hand the engine over, which tore the session down. A manual pattern is now a
   **sitting plus a place** (`manualPreset`), never a run (`activePreset`), so playback cannot end it.
   Only the close button — or choosing another pattern — does.

## Round 13 addendum — history is only patterns (D121)

The owner's report: *"we are currently generating too many unnecessary history items! For instance, a
history item is currently created every time the Quran page is opened."* Plus two completion rules and
one interaction rule.

| Question | Answer | Decision |
| --- | --- | --- |
| Does opening a page create a history item? | **No.** History reads pattern sittings only; the reading ledger records one session per *visit* and feeds the home card, never the list | D121 |
| When does an automatic preset create an item? | Only when the **whole recipe** played to its end; a run stopped half way is deleted, not archived as "partial" | D121 |
| When does a manual preset create an item? | Only when the mark has **one full verse behind it** — the rule is a boundary, so the recorded verse is the one *above* the line, and a mark on the opening verse is refused | D121 |
| What happens to the bar after a successful mark? | It shows «ثبت شد» / "Saved" for the hold, then **leaves** — the session is over | D121 |
| What does "Continue from here" do? | Restores the sound, lands on the verse and **starts the pattern**: playing for an automatic one, a session plus its bar for a manual one | D121 |

## Round 14 addendum — named teardowns, and a box that closes on the answer (D122/D123)

Two notes from the owner's next on-device pass:

> "While I was navigating the Quran page using a manual preset—tapping the play button for verses and
> translations, listening, and reading—the 'Read up to here' button suddenly disappeared (without me
> tapping it), and it failed to record the entry in the history. This happened only once and didn't
> recur; please ensure there isn't a bug here and that this never happens."

> "I would like this window to close automatically once a preset is selected. Also, please remove the
> redundant button at the end of this window and add a 'Close' button at the beginning instead."

| Question | Answer | Decision |
| --- | --- | --- |
| Was the vanished bar a real bug or a one-off? | A real race, and it was reachable by exactly the path described: tapping a verse/translation's play button calls `onExitPreset()` to hand the engine over, and that call still ended the manual session | D122 |
| Why did the history go missing too? | Because an unfinished sitting is **deleted** (D121), and the teardown that ran was *unnamed*: it closed "whatever is open" at the moment it ran — possibly the row the reader had opened since | D122 |
| How is that prevented now? | `finish` **requires** the row's `clientId`; a mismatch is a no-op. `onExitPreset` touches no manual state, and every teardown names its own row (`runSittingId` / `manualSittingId`) | D122 |
| What happens to the selection box after choosing a preset? | It **closes** — the choice was the only question it asks | D123 |
| What controls does the box have? | A **close** button at the **beginning** of the row (start edge: right in RTL, left in LTR), a hairline, then the preset pills. The trailing **download** bubble is **removed** — downloading is a page task the player sheet owns | D123 |
