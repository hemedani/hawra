# Prompts 18 — the verse frame takes the top of the player

## Owner's brief (2026-12-08, verbatim)

> There are also some issues regarding icon placement:
> In the main player, the "close" icon should be integrated into the frame containing the verse and its
> translation. The Surah name should also appear within this frame, positioned next to the verse number on
> the left. Other icons—such as the "Zen Mode" and "close" icons—should be aligned on the right side. The
> frame itself should extend to the top of the screen to ensure a better, more aesthetically pleasing
> layout and spacing.
> In Zen Mode, the icons should similarly be contained within the frame to save space. It would also be
> good to display the Surah name next to the verse number.
> In both the main player and Zen Mode, it would be better if the name of the active translation—along
> with its corresponding icon—were displayed, perhaps using a distinct color.
> In Zen Mode, the frame containing the verse and translation must be scrollable, as some verses may
> exceed the height of a mobile screen.
> It might also be useful to include some additional contextual markers within the verse frame in both Zen
> Mode and the main player; for instance, if we reach the final verse on page 25, we could display a note
> indicating "End of page 25"—though I want to be careful not to make the interface look cluttered.

## Owner's answers to the open choices (same day)

- Frame geometry: **flush to the top, side margins kept** — the frame stays a frame, not a full-bleed page.
- Icon side: **start/end, mirroring with the locale** — so in English the actions move left and the name
  right. Chosen over "always physically right".
- Translator name emphasis: **the teal accent**, and the ayah marker in this card gives the accent up.
- Whole-juz runs (no verse card): **keep the header row for those only**.
- Contextual markers: **"End of page N" only, and only on the verse that closes a page.**

## Agent findings that shaped the plan

- The translation's name and its `translationName` mark are **already** rendered in the featured card —
  centred, above the translation, in `quran.translation`, the same ink as the translation itself. That is
  why it reads as absent: it says nothing the text under it does not. The gap is emphasis, not presence.
- `PlayerHeader` is not only a title: it is the player's **pull-to-dismiss handle** (`headerDragState`,
  `PlayerContent.kt:151`). Deleting it must not delete the gesture. It does not have to: the body already
  forwards a downward scroll at offset 0 to the same `pullDown` through `pullConnection.onPostScroll`.
- A **juz-granularity run has no featured verse at all** (`PlayerUi.featuredVerse` is documented null for
  a juz track, `PlayerContent.kt:274`), so "remove the header" would leave that player with no title and
  no way out. Hence the juz exception.
- Page boundaries exist in exactly one place: `MushafIndex.pageSpan/pageContaining` from
  `assets/quran/mushaf-index.json`, behind a **suspend** `MushafIndexRepository.index()`.
  `AyahNumbering` carries juz and hizb tables but no page table, and duplicating 604 page starts there
  would be a second source of truth — the thing `AGENTS.md` forbids. `publishNowPlaying` is not a
  coroutine, so the snapshot needs the partition already warm.
- `DESIGN.md` allows one accent ("this is the current thing") and reserves gold for the reader's own
  marks. The featured card currently spends the accent on the ayah marker's highlight, so the translator
  name can only take the accent if the marker hands it over.
