# Plan 22 — background auto-preset audio and history on pause

**Status:** design written and builder-reviewed, awaiting owner approval. Nothing implemented yet.

Two reports from the owner, one root cause each:

1. **The phone locks and the auto-preset recitation stops.** `ReaderScreen.kt:159` observes
   `Lifecycle.Event.ON_STOP` and calls `ReaderViewModel.onReaderStopped()` (`ReaderViewModel.kt:731-735`),
   which calls `engine.pause()`. A power-button press sends `ON_STOP`, so locking the screen kills the
   audio by explicit product decision, not by an ExoPlayer quirk. Hawraa has **no foreground service,
   no MediaSession and no wake lock** anywhere in its own sources; `androidx.media3:media3-session` is
   already a dependency but unused. The docs already record "background playback still needs a
   foreground service" as unfinished (`docs/plans/01-buildable-skeleton.md:657-658`,
   `docs/summary.md:1055-1063`). Pejvak's `PlaybackService` (`/Users/syd/work/Pejvak/android/.../playback/PlaybackService.kt`)
   is the reference: a `MediaSessionService` owns the player, posts a foreground placeholder
   notification immediately (reusing Media3's channel/id so it is replaced in place by the real media
   controls), and screen-off is simply never a stop signal.

2. **Pausing an auto preset files no history, even after a full cycle played.** `onPlayPause()`
   (`ReaderViewModel.kt:756-765`) and interruptions (audio focus / headphone unplug →
   `PresetPlayer.mirrorAudio` → `onPresetPlaybackChanged`) leave the sitting open. The only
   `finish(completed = true)` is `onFinished()` at `:1878`; every other teardown calls `finish(false)`,
   which **deletes** the row (`PresetSittingRepository.kt:188-209`). The "one cycle done" signal already
   exists: `presetListener.onCueFinished` computes `isLastOfAyah` at `ReaderViewModel.kt:1850` and
   records `PresetEventKind.AYAH`, incrementing `PresetSitting.ayahsCompleted`.

The owner chose: **full foreground MediaSessionService** for audio, and **any teardown after at least
one completed cycle files a history row** for history (not just explicit pause).

## Decisions

| ID | Decision | Why | Cost / risk |
|---|---|---|---|
| D129 | **Add `RecitationPlaybackService : MediaSessionService` (`ui/recitation/` or `data/recitation/`, Hilt `@AndroidEntryPoint`). It owns the foreground notification and the MediaSession; `Media3RecitationEngine` remains the single owner of the ExoPlayer instance, and the service builds its session around the engine's player.** | Borrow Pejvak's platform-backed pattern (background continuity, lock-screen + headset controls, process priority) without rewriting the engine's disk-first/fail-over/effects logic, which is heavily coupled to its own player. The engine exposes `activePlayer(): ExoPlayer` (`ensurePlayer()`, public/internal); the service calls it in `onCreate` so the player exists before the session is built. | The service and the engine share one player instance. `engine.release()` must not run while the service/session is alive, or the session holds a released player. Covered by D131. |
| D130 | **Remove the `ON_STOP → engine.pause()` hook.** `onReaderStopped()` keeps only `sessions.finish(completed = false)` so the reading ledger still ends when the app is backgrounded. Audio is never paused by a lifecycle event. | Screen lock is the reported bug; navigation already deliberately keeps audio (`onScreenLeft()`). Reading time and audio are two different concerns and must not share a trigger. | No UI change; `keepScreenOn` stays as-is (it only prevents idle dimming). |
| D131 | **Service lifecycle: started on the first play of any recitation (plain or preset) via `ContextCompat.startForegroundService`; never stopped on pause or `ON_STOP`; stopped only on explicit stop (dock close / `engine.clear()`) and when the service is torn down.** In `onCreate`, `startForeground(...)` with a low-importance placeholder reusing `DefaultMediaNotificationProvider.DEFAULT_CHANNEL_ID` / `DEFAULT_NOTIFICATION_ID`, then `addSession(mediaSession)`. `onDestroy` releases the session and calls `engine.release()` there (the only release path while the service is up); `ReaderViewModel.onCleared()` must stop pausing/releasing audio while a run is active. | Pejvak's two-phase notification trick fixes `ForegroundServiceDidNotStartInTimeException`; `addSession` is mandatory or Media3 never generates the transport notification. Centralising release avoids the released-player-under-live-session hazard of D129. | Requires a deliberate review of `onCleared()`: it currently does `presetPlayer.stop(); engine.pause(); engine.release()`. Transport commands are still bound by the reader VM (dock works whenever the reader screen is alive, including lock); deep navigation with the reader VM cleared should stop playback cleanly rather than leave an unreachable service. |
| D132 | **Manifest: `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `POST_NOTIFICATIONS` (API 33+) permissions and a `<service android:foregroundServiceType="mediaPlayback">` with the `androidx.media3.session.MediaSessionService` intent filter.** Add `.setWakeMode(C.WAKE_MODE_LOCAL)` in `ensurePlayer()` so the CPU stays awake while sounding. | Required on target SDK 36. Pejvak relies on FGS + ExoPlayer's audio wake behaviour for the CPU; `WAKE_MODE_LOCAL` is an explicit belt-and-braces guarantee for the bicycle case. | `WAKE_LOCK` is already merged in via WorkManager; declaring it explicitly is harmless. No custom `OnAudioFocusChangeListener` — Media3 keeps handling focus with `handleAudioFocus = true`, and `setHandleAudioBecomingNoisy(true)` keeps the headphone-unplug policy. |
| D133 | **External media buttons (lock screen / headset) route through the same transport as the in-app dock, via a small singleton `RecitationTransport`:** play/pause → `PresetPlayer.toggle()` when a preset is active, else `engine.play()/pause()`; next/previous → `PresetPlayer.next()/previous()` when a preset is active, else the plain queue. Override `MediaSession.Callback` transport commands (`PLAY`/`PAUSE`/`NEXT`/`PREVIOUS`) rather than relying only on `onMediaButtonEvent`, because a preset's spoken (TTS) or gap cue has no ExoPlayer audio and a raw player pause would hit a stale/ended queue and never reach the history path. | Keeps one controller and makes lock-screen pause indistinguishable from in-app pause — required for D136. Builder review: Pejvak's "straight to the player" trick works there because its engine owns a single audio queue; Hawraa's preset alternates audio and speech, so transport must go through `PresetPlayer`. | The service injects the singleton transport; no new command bus. `MediaSession` still wraps the engine's player so Media3 builds the notification and reports state. |
| D134 | **"One cycle" = `isLastOfAyah` in `presetListener.onCueFinished` (`ReaderViewModel.kt:1850`). Set a VM flag `automaticCycleDone = true` there (never in `adHocRun`), reset to false in `startAutomaticPreset()`.** | That is the only honest per-ayah boundary: the recipe may end on a translation, not a recitation. `ayahsCompleted` is the persisted twin of this flag. | The flag lives in the VM, set on the same call that records `AYAH`, so a pause immediately afterwards sees it without waiting for the fire-and-forget `record()` coroutine. |
| D135 | **Every teardown of an automatic run (pause, stop, exit, pattern replacement, `onCleared`) closes its own row by name with `completed = automaticCycleDone` (true after ≥1 cycle → history; false → delete as today). Preserve D122's named-row discipline: capture `runSittingId` first, clear it, then the async `finish(...)`.** | The owner's rule: "if at least one cycle of auto preset is played and we pause the audio, we should create a history item"; the original brief's "read up to this point" wording covers stop/exit too. Rows without a cycle still vanish, so D121's anti-spam rule survives. | Manual sessions unchanged: only `markReadUpTo` produces history (D120/D121). `onFinished()` stays `completed = true` but must be idempotent with the new path (id already cleared → no-op). |
| D136 | **Add `onPaused()` to `PresetPlaybackListener` (default no-op so existing tests compile). `PresetPlayer.pause()` calls it once per playing→paused transition; `mirrorAudio()` calls it once when the engine goes not-sounding *sustainably*. The VM's `onPaused()` runs the D135 finalization.** A **sustained** pause is `!isPlaying && !buffering && !ducked`, where `ducked` is a new `PlaybackState` flag set by the engine's `onIsPlayingChanged(false)` only when `player.playWhenReady == true` — i.e. Media3's transient focus duck that resumes itself. Brief ducks never fire `onPaused`, so they cannot fragment history (owner decision). On a subsequent resume with `activePreset != null` but `runSittingId == null`, open a **new** sitting at the current cue (conditions recaptured) and call `presetPlayer.play()` **without `load()`**, so a mid-ayah position is preserved. | Both manual pause and interruption funnel through `presetPlayer.state`; a listener callback is a single, testable choke point that also covers lock-screen/media-button pause via D133. `playWhenReady` is the platform's own transient-vs-permanent verdict, so no custom `OnAudioFocusChangeListener` is needed. Segmenting on resume is honest: each sitting records the sound actually heard up to its own end. | `recordPresetEvent` after the row is closed becomes a no-op (`record` returns when no sitting is open), so the still-running coroutine is safe. Guard `onPaused` with a flag so `pause()` + `mirrorAudio` don't double-fire. Two rows for one listening session (pause then resume then finish) is intentional; document it in the plan/summary. |
| D137 | **Service start/stop, notification permission and teardown (builder calls).** Request `POST_NOTIFICATIONS` on first play (API 33+); a denial still plays audio, just without a media notification (no lock-screen controls). Stop the service when playback truly ends: `presetListener.onFinished()`, a plain queue reaching `STATE_ENDED`, explicit stop/`engine.clear()`, and reader-VM clear. Never stop it on pause or `ON_STOP`. `ReaderViewModel.onCleared()` becomes a D135 teardown (files a completed row if a cycle played) and stops the service rather than calling `engine.release()` directly — `onDestroy` owns that release. Extend `PresetSittingRepository.recoverOrphans()` so an automatic orphan with `ayahsCompleted > 0` is filed as completed history rather than an abandoned row. | Builder review found these undefined; each is a sensible default that does not change what is built. Process death must not silently lose a completed cycle, so orphan recovery follows the same rule. | A service restarted by the system with no live reader VM has no listener to file events into; treat it as a hard stop (no audio) rather than inventing a second owner of sitting state. |
| D138 | **Tests:** a `PresetPlayerTest` case for `onPaused()` firing on manual pause and on a sustained silent stop, and not on a transient duck; a `PresetSittingRepositoryTest` case that a sitting with an `AYAH` event closed with `completed = true` is history while one closed with `false` is deleted, plus orphan recovery of a completed cycle; a small pure helper test for the `automaticCycleDone` decision if it is extracted. No Robolectric screenshot work (no visual change). | Locks the two regressions at the lowest stable layers; there is no `ReaderViewModelTest`, so the pure/helper seam is where a JVM test can live. Transient-vs-sustained is pinned explicitly because the owner chose it. | Service wiring is verified on-device by the owner (`installDebug`), consistent with Pejvak's "runtime playback verified on-device" note. |

## Tasks

- [x] **0.** Baseline: current tree green (`clean assembleDebug testDebugUnitTest --no-build-cache`).
- [x] **1.** Manifest + permissions + service skeleton: `RecitationPlaybackService` with placeholder
      notification, player from `engine.activePlayer()`, `MediaSession`, `addSession`, `onGetSession`,
      `onDestroy` release, `start/stop` helpers. (D129/D131/D132)
- [x] **2.** Engine: expose `activePlayer()`, add `setWakeMode(C.WAKE_MODE_LOCAL)`. (D129/D132)
- [x] **3.** Start service on play (plain + preset), stop on explicit stop; remove the `ON_STOP` audio
      pause; reconcile `onCleared()` with the service-owned release. (D130/D131)
- [x] **4.** Media-button callback routing play/pause/next/previous through the existing transport. (D133)
- [x] **5.** History: `onPaused` listener + `ducked`/sustained detection + `automaticCycleDone`, apply
      D135 at every teardown call site, open a fresh sitting on resume. (D134/D135/D136)
- [x] **6.** Service start/stop at the true end of playback, notification-permission request, orphan
      recovery of completed cycles, and `onCleared()` teardown. (D137)
- [x] **7.** Tests (D138); `docs/DESIGN.md` + `docs/summary.md` + `docs/audio-pipeline.md` updated to
      match code (foreground service, background playback no longer "not yet"); update the older plan
      notes that say `ON_STOP` pauses audio.
- [x] **8.** Gate: `assembleDebug testDebugUnitTest --no-build-cache` green (**886/886**, zero Kotlin
      warnings); **awaiting the owner's on-device pass** (lock screen during auto preset, lock-screen
      pause → history, both locales/themes).

## Progress log

- 2026-12-11 — Design written after tracing both bugs with three parallel investigations and verifying
  the critical lines directly (`ReaderScreen.kt:154-178`, `ReaderViewModel.kt:731-765/1497-1596/1839-1970`,
  `PresetSittingRepository.kt:188-209`, `Media3RecitationEngine.kt:324-344`, Pejvak's `PlaybackService.kt`
  and `ExoPlayerCommand.kt`). Owner chose full FGS + MediaSession and "any teardown after ≥1 cycle".
  Awaiting builder review and approval before any code is written.
- 2026-12-11 — Builder review raised six gaps. Five settled as builder calls and written into
  D133/D136/D137: request POST_NOTIFICATIONS on first play (denial still plays), stop the service only
  at a true end, resume keeps the mid-ayah position with a fresh sitting, route all transport through
  `PresetPlayer` so TTS/gap cues and history work, and extend orphan recovery to file a completed cycle.
  The sixth was put to the owner: brief focus ducks must **not** fragment history (only sustained pauses
  file a row), recorded in D136 via a `ducked` flag derived from Media3's `playWhenReady`. Awaiting approval.
- 2026-12-11 — Owner approved the plan. Baseline `clean assembleDebug testDebugUnitTest --no-build-cache`
  green. Task 5 (first slice): wrote `PlaybackStateTest` (5 cases) RED — `sustainedPause` / `ducked`
  did not exist — then added both to `PlaybackState` and set `ducked` from `player.playWhenReady` in
  the engine's `onIsPlayingChanged`. Target test green. No commits, per AGENTS.md.
- 2026-12-11 — Task 5 (second slice): added `PresetPlaybackListener.onPaused()` (default no-op) and
  `PresetPlayer.announcePause` with a per-cue guard, called from both `pause()` and `mirrorAudio()`
  only on `PlaybackState.sustainedPause` (so a duck, a buffer and a cue end are silent). Three new
  `PresetPlayerTest` cases RED → GREEN. Two new   `PresetSittingRepositoryTest` cases: one-cycle pause →
  history (already green, pins the seam), and process-death orphan with a completed cycle RED →
  GREEN by filing `FINALIZED`/`completed = true` in `recoverOrphans`.
- 2026-12-11 — Tasks 1–6 implemented: `RecitationPlaybackService` (MediaSessionService + FGS
  placeholder notification + media-button/command routing through `RecitationTransport`),
  `NotificationPermissionBridge` (asked on first play, denial still plays), manifest permissions and
  service, `activePlayer()` + `WAKE_MODE_LOCAL`, `ON_STOP` no longer pauses, service started from every
  audio play path and stopped on true end/stop/VM-clear, `onPaused` + `automaticCycleDone` teardowns,
  resume without `load()`, orphan recovery. `Media3.Callback.onPlayerCommandRequest` is deprecated in
  1.11.1; the override is marked `@Deprecated` to keep the build warning-free. Task 7 docs synced.
- 2026-12-11 — **Ruling:** D131 said the service's `onDestroy` owns `engine.release()`. Removed that
  call: `stopService()` is asynchronous, so a reader who reopens the mushaf could arm the singleton's
  player before `onDestroy` runs, and the release would then silence the new sitting. The engine keeps
  one player for the process lifetime (its armed queue already survives a release), so nothing leaks
  beyond a single ExoPlayer; cost if wrong is a held player the process would have freed at teardown.
- 2026-12-11 — Gate: `assembleDebug testDebugUnitTest --no-build-cache` **BUILD SUCCESSFUL**, **886
  tests, 0 failures, 0 errors, 0 skipped**, zero Kotlin warnings. Left uncommitted for the owner's
  on-device pass, per AGENTS.md.
