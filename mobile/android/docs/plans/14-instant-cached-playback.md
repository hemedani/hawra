# Plan 14 — Instant cached playback

**Status:** in progress. Round 14 (owner report: cached verses still show a loading phase; the
progress rail keeps the previous verse's position when a new verse is tapped mid-play).

## The report, and what it actually is

The owner hears the first five pages (Shakernejad) start with no delay, while later pages show a
brief loading indicator **even when the verse is already downloaded**; translations always load.
And when a verse is playing and another verse's seal is tapped, the new seal's progress rail stays
at the old verse's position until the new audio starts, instead of resetting to a loading state.

**It is not an indexing bug.** `LocalAudioIndex` answers a `done` row with its `file://` path on
every lookup, and both the queue build and the engine's open-time re-resolution prefer it. The
loading phase is manufactured by the play path itself:

1. **Every seal tap re-arms the player.** `onPlayElement` → `startExactQueue` → `startRun` →
   `engine.setQueue` builds a fresh one-item queue and `prepare()`s it. The first five pages felt
   instant because they were heard as a *continuous run*: once a queue is armed, ExoPlayer
   pre-buffers the next item and `onMediaItemTransition` fires with the player already READY — no
   buffering at all. A tap is a new queue, so it always pays the open phase.
2. **The open phase is reported as loading even for a local file.** `showLoading` claims
   `buffering = true` on every play gesture, and `arm()` keeps `buffering = playWhenReady` until the
   first `STATE_READY`; the listener also sets `buffering` on every `STATE_BUFFERING`. A `file://`
   item reaches READY in a few frames, but those frames are drawn as a spinner/sweep — a loading
   indicator for audio that is already on the device.
3. **Translations re-arm per cue.** `PresetPlayer.playUrl` hands each spoken cue to the engine as a
   new one-item queue, so every cue pays the same open phase; `AutoCacheMediaProvisioner` also
   resolves the catalogue edition *before* it checks the disk, so a pinned, already-downloaded
   narration waits on catalogue I/O it does not need.
4. **Nothing stops the previous verse when a new one is claimed.** `startRun` provisions (up to
   1.5 s) and builds tracks while the old item keeps sounding, and `progressFraction()` reads the
   engine's current position/duration — the *old* item's. The new seal's rail therefore draws the
   old verse's progress until `setQueue` lands. Engine emissions during that window can also
   overwrite the tap claim (the round-13 trap, reached through the collector instead of
   `onExitPreset`).

## Decisions

| # | Decision | Why | Where |
|---|---|---|---|
| D74 | **A local file has no loading phase.** `arm()` reports `buffering` only when the starting item resolves to a non-`file://` URL, and `STATE_BUFFERING` is not published for a `file://` item. Network loading, fail-over, repair and retry are unchanged. | A kept verse opens in a few frames; a spinner for it is noise, and it is the entire difference between "instant" and "loads every time". The round-13 tap claim (element + `isPlaying` on the tap frame) is what answers the gesture — the buffering flag is not needed for that. A genuinely broken local file still surfaces through `onPlayerError` → repair/fail-over, which report their own (network) buffering. | `Media3RecitationEngine.arm`, `onPlaybackStateChanged`. |
| D75 | **A new verse claim stops the previous sound and resets the rail.** `startRun` pauses the engine synchronously on the tap frame; while the arming job is active, `progressFraction()` returns −1 (sweep) and `onPlaybackChanged` does not mirror the engine's stale state over the claim. | The reader asked for a different verse: the old one must not keep sounding, and its position is not the new verse's progress. The claim owns the UI until the new queue is armed; the engine's paused/old-queue emissions during provisioning would otherwise erase it (round-13 trap #2 via the collector). | `ReaderViewModel.startRun`, `progressFraction`, `onPlaybackChanged`. |
| D76 | **The claim is disk-aware.** `showLoading` checks the index for the named verse (or juz) and claims `buffering = false` when it is already on disk. | With D74 the engine will not report buffering for a local file either; the claim must agree, or the dock shows a spinner for the frames between tap and arm. Cheap: two map hits, synchronous, on the tap frame. | `ReaderViewModel.showLoading`. |
| D77 | **A pinned media edition with a `done` row is answered from disk before any catalogue lookup.** | "Already on the device" must not wait on catalogue I/O. The row only exists because a verified edition downloaded it, so the pinned key + disk hit is already the answer. | `AutoCacheMediaProvisioner.provision`. |

## Tasks

- [x] Engine: `arm()` computes the start URL once; `buffering` only for a network start (D74).
- [x] Engine: `STATE_BUFFERING` suppressed for the current `file://` item (D74).
- [x] VM: `startRun` pauses the previous run on the tap frame (D75).
- [x] VM: `progressFraction()` sweeps while the arming job is active (D75).
- [x] VM: `onPlaybackChanged` skips mirroring while the arming job is active (D75).
- [x] VM: `showLoading` claims without buffering when the verse/juz is on disk (D76).
- [x] Media provisioner: pinned-key disk hit before `resolveEdition` (D77).
- [x] Tests: arming a local run reports no buffering; a network run still does.
- [ ] Gate: `assembleDebug testDebugUnitTest --no-build-cache`, zero Kotlin warnings.
- [ ] Docs synced: this plan, `summary.md`, `audio-pipeline.md` (§8, §11, traps).

## Progress log

- **2026-12-08** — Round opened from the owner's report. Diagnosis: the index is correct; the
  loading phase is the unconditional buffering claim + per-tap re-arm, and the stuck rail is the
  old item still sounding (and still being read for progress) while the new run arms. Plan and
  prompt written before code.
