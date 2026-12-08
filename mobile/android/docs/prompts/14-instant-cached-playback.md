# Prompt 14 — Instant cached playback

## Owner brief (2026-12-08)

> Please read this file carefully: `docs/audio-pipeline.md`.
>
> I've run into a lot of trouble with audio playback in this project! Anyway, I'm currently facing
> two issues.
>
> **First**, I don't quite understand this: the first five pages of the Quran, recited by Hamed
> Shakernejad, play without any delay — meaning as soon as I press the "play" button for a verse,
> it starts playing immediately without any loading. However, for subsequent pages — even when the
> verse has been played before and the audio file has already been downloaded, saved, and cached —
> a loading indicator still appears briefly before playback begins. Why is there a difference? Why
> do the first five pages play instantly, while the others require a loading phase? I want
> everything that has already been downloaded to play immediately, just like those first five
> pages; this applies to translations as well, where the same issue occurs (they always trigger a
> load). If this is an indexing issue, please look into fixing it.
>
> **Second**, a bit trickier to explain: when a verse is currently playing (this only happens with
> the Quranic verses, not with translations), if I select a different verse and press "play" before
> the first one has finished, the progress bar indicator doesn't switch to a "loading" state.
> Instead, it stays stuck at the position where the previous verse was playing, waiting for the new
> verse to download and begin playback before the progress bar resumes. When a new verse is
> selected — effectively stopping the previous playback — the loading state and the progress bar
> should logically reset.
>
> One last thing: there's still some occasional lag, freezing, or similar issues when triggering
> audio playback (i.e., when clicking the play button). Please review the entire playback process
> and fix any parts that seem buggy or unoptimized, so that the user experience is smooth, fluid,
> and fast.

## Agent findings that shaped the plan

- The disk index is **not** at fault: `LocalAudioIndex.find` answers every `done` row, and both
  `buildTracks` and the engine's open-time `urlFor` prefer it. The loading phase is the play path's
  own unconditional buffering reporting (`showLoading` + `arm()` + `STATE_BUFFERING`) on top of a
  per-tap re-arm. The first five pages were heard as a continuous run — ExoPlayer pre-buffers the
  next item, so auto-advance never re-arms and never buffers.
- The stuck rail is the old item: nothing pauses it when a new verse is claimed, and
  `progressFraction()` reads the engine's current position/duration — the old item's — until the
  new queue is armed.
- Translations re-arm per cue (`PresetPlayer.playUrl`), and `AutoCacheMediaProvisioner` resolves
  the catalogue edition before checking the disk even for a pinned, already-downloaded narration.
