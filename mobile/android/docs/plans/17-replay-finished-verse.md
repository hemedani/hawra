# Plan 17 — Replaying a finished verse

**Status:** done (2026-12-08). Owner report: on the reader page, a verse seal plays once; tapping
that same seal after the track finishes does nothing — another verse must be played first.

## Root cause

`ReaderScreen` routes a seal tap on **element identity**, not transport state:
`if (verseActive) onTogglePlayback() else onPlayElement(element)`. After a one-verse listen ends,
`Media3RecitationEngine` sets `ended = true, isPlaying = false` but leaves the queue armed at
`index = 0`; `ReaderViewModel.onPlaybackChanged` kept republishing that verse as `playingElement`.
The second tap therefore took the resume branch, `onPlayPause` → `engine.play()`, and ExoPlayer at
`STATE_ENDED` with `REPEAT_MODE_OFF` does nothing — no seek, no re-arm. A different verse is not
"active", so it reached `onPlayElement` and worked. Introduced with the per-element seals in
`f36eff1`, not by plans 14/16; plan 14's premise that every seal tap re-arms was already false for
an already-marked element.

## Decision

| ID | Decision | Why | Cost / risk |
|---|---|---|---|
| D89 | **A finished run releases its seal claim.** `onPlaybackChanged` passes `playingElement` through `orNullWhenEnded(playback.ended)`, so the seal becomes a play button again and the next tap starts a fresh one-verse queue. A pause keeps the claim and still resumes. | The claim's documented purpose is "kept while paused so its seal can resume it"; an ended run is not a pause. Fixing the stale UI state at its source leaves the engine's resume semantics untouched. | One pure helper in `domain/quran/VerseSelection.kt`, one call site, two tests. No change to `play()`, `retryIfFailed` or the transport. |

## Tasks

- [x] **1.** Trace the full tap chain from `VerseBlock.onClick` to `ExoPlayer.play()` and confirm `STATE_ENDED` is a no-op.
- [x] **2.** RED: `VerseElementClaimTest` — a pause keeps the claim, an end releases it.
- [x] **3.** GREEN: extension + `onPlaybackChanged` call site.
- [x] **4.** Full suite and `assembleDebug` green.

## Progress log

- 2026-12-08 — Reproduced by code trace, not guess: the seal's play glyph (`isPlaying = false`) and its click action (`verseActive = true`) disagreed after the run ended. `engine.play()` on a populated `STATE_ENDED` player is a documented no-op; only `setQueue`/`arm` seeks back to zero.
- 2026-12-08 — Tasks 2–3: test failed for the missing helper, then passed with the ended-aware claim.
- 2026-12-08 — Task 4: `./gradlew test assembleDebug` green (full suite); APK at
  `app/build/outputs/apk/debug/app-debug.apk` for the owner's device check.
