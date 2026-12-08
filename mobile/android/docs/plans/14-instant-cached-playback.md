# Plan 14 — Instant cached playback

**Status:** in progress. Round 14 (owner report: cached verses still show a loading phase; the
progress rail keeps the previous verse's position when a new verse is tapped mid-play), with a
**round-15 correction**: after D74–D77 shipped the owner still heard the delay, and the real cause
was the indexing bug the earlier diagnosis ruled out.

## The report, and what it actually is

The owner hears the first five pages (Shakernejad) start with no delay, while later pages show a
brief loading indicator **even when the verse is already downloaded**; translations always load.
And when a verse is playing and another verse's seal is tapped, the new seal's progress rail stays
at the old verse's position until the new audio starts, instead of resetting to a loading state.

**Round-14 reading (superseded by round 15 below): "it is not an indexing bug".**
`LocalAudioIndex` answers a `done` row with its `file://` path on every lookup, *provided the row
reached `entries`* — which the offline manifest prevented. The loading phase is also manufactured
by the play path itself:

1. **Every seal tap re-arms the player.** *(Superseded for an already-marked element by plan 17
   D89: after a run ends the seal keeps its claim and routes to resume, so it does not re-arm.)*
   `onPlayElement` → `startExactQueue` → `startRun` →
   `engine.setQueue` builds a fresh one-item queue and `prepare()`s it. The first five pages felt
   instant because they were heard as a _continuous run_: once a queue is armed, ExoPlayer
   pre-buffers the next item and `onMediaItemTransition` fires with the player already READY — no
   buffering at all. A tap is a new queue, so it always pays the open phase.
2. **The open phase is reported as loading even for a local file.** `showLoading` claims
   `buffering = true` on every play gesture, and `arm()` keeps `buffering = playWhenReady` until the
   first `STATE_READY`; the listener also sets `buffering` on every `STATE_BUFFERING`. A `file://`
   item reaches READY in a few frames, but those frames are drawn as a spinner/sweep — a loading
   indicator for audio that is already on the device.
3. **Translations re-arm per cue.** `PresetPlayer.playUrl` hands each spoken cue to the engine as a
   new one-item queue, so every cue pays the same open phase; `AutoCacheMediaProvisioner` also
   resolves the catalogue edition _before_ it checks the disk, so a pinned, already-downloaded
   narration waits on catalogue I/O it does not need.
4. **Nothing stops the previous verse when a new one is claimed.** `startRun` provisions (up to
   1.5 s) and builds tracks while the old item keeps sounding, and `progressFraction()` reads the
   engine's current position/duration — the _old_ item's. The new seal's rail therefore draws the
   old verse's progress until `setQueue` lands. Engine emissions during that window can also
   overwrite the tap claim (the round-13 trap, reached through the collector instead of
   `onExitPreset`).

## Round 15 — the actual root cause: the offline manifest poisoned the index

D74–D77 were correct about the UI, but did not fix the report. Tracing the data backwards from
`LocalAudioIndex.find` to the row that fed it found the real defect:

1. `DownloadManager.manifestFor` gives the server **1 200 ms**. Any failure or slow answer falls back
   to `LocalManifestFactory` — which is how most downloads of verses the mirror does not hold are planned.
2. `LocalManifestFactory.buildFor` stamped `juz = AyahNumbering.juzOf(surah, ayah)` on **every**
   per-ayah `ManifestFile`, for every scope, for recitation **and** media (`buildForMedia` delegates
   to it). The backend's `buildManifest.ts` leaves `juz` unset for ayah files; the generated
   `manifest-vectors.json` records `null`, and `LocalManifestFactoryTest` compared only keys, paths
   and global ayah numbers — so the divergence was invisible to the test.
3. `downloadRowsFor` copied that `juz` into the row. `refreshIndex` checked `juz != null` **first**,
   so a per-ayah file that also carried a juz became a `LocalJuzFile` and never entered `entries`.
   `find` could not answer it, `urlFor` handed the engine a network URL, and every later tap streamed
   the file the reader already had — with a spinner, for recitation and for translations alike.
4. Pages 1–5 were instant because they are the only Shakernejad verses our own mirror actually holds
   (`back/uploads/recitation/shakernejad-murattal-ayah-1014/`: 1:1–1:7 and 2:1–2:29). Those downloads
   were planned from the server manifest, whose files have no `juz`. Later verses were planned offline
   and got the bad stamp — so the "first five pages" boundary was a property of **which manifest
   planned the row**, not of the page itself.

## Decisions

| #   | Decision                                                                                                                                                                                                                                                                                  | Why                                                                                                                                                                                                                                                                                                                                                                                                                    | Where                                                                |
| --- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | -------------------------------------------------------------------- |
| D78 | **The offline manifest never stamps `juz` on a per-ayah file.** `LocalManifestFactory.buildFor` writes `juz = null`, matching the backend's ayah branch and the generated vectors.                                                                                                    | A juz number describes a whole-juz file, not the juz a verse happens to fall in. This stops new downloads from being indexed as unplayable whole-juz files; the vector test now asserts the field so the two implementations cannot drift again.                                                                                                                                                                       | `LocalManifestFactory.buildFor`, `LocalManifestFactoryTest`.         |
| D79 | **A row is a juz file only when it has a juz and no verse coordinates.** `refreshIndex` tests `surah != null && ayah != null` first, then `juz`, then a surah-wide file.                                                                                                             | Repairs the rows already in readers' databases on the next index rebuild — no migration and no re-download. An exact verse file stays addressable even if an older offline manifest stamped a juz on it; a genuine whole-juz file (`juz` set, no `surah`/`ayah`) still goes to `juzFiles` and is never offered for a verse.                                                                                                 | `DownloadManager.refreshIndex`, `InstantPlaybackTest`.              |
| D74 | **A local file has no loading phase.** `arm()` reports `buffering` only when the starting item resolves to a non-`file://` URL, and `STATE_BUFFERING` is not published for a `file://` item. Network loading, fail-over, repair and retry are unchanged.                                  | A kept verse opens in a few frames; a spinner for it is noise, and it is the entire difference between "instant" and "loads every time". The round-13 tap claim (element + `isPlaying` on the tap frame) is what answers the gesture — the buffering flag is not needed for that. A genuinely broken local file still surfaces through `onPlayerError` → repair/fail-over, which report their own (network) buffering. | `Media3RecitationEngine.arm`, `onPlaybackStateChanged`.              |
| D75 | **A new verse claim stops the previous sound and resets the rail.** `startRun` pauses the engine synchronously on the tap frame; while the arming job is active, `progressFraction()` returns −1 (sweep) and `onPlaybackChanged` does not mirror the engine's stale state over the claim. | The reader asked for a different verse: the old one must not keep sounding, and its position is not the new verse's progress. The claim owns the UI until the new queue is armed; the engine's paused/old-queue emissions during provisioning would otherwise erase it (round-13 trap #2 via the collector).                                                                                                           | `ReaderViewModel.startRun`, `progressFraction`, `onPlaybackChanged`. |
| D76 | **The claim is disk-aware.** `showLoading` checks the index for the named verse (or juz) and claims `buffering = false` when it is already on disk.                                                                                                                                       | With D74 the engine will not report buffering for a local file either; the claim must agree, or the dock shows a spinner for the frames between tap and arm. Cheap: two map hits, synchronous, on the tap frame.                                                                                                                                                                                                       | `ReaderViewModel.showLoading`.                                       |
| D77 | **A pinned media edition with a `done` row is answered from disk before any catalogue lookup.**                                                                                                                                                                                           | "Already on the device" must not wait on catalogue I/O. The row only exists because a verified edition downloaded it, so the pinned key + disk hit is already the answer.                                                                                                                                                                                                                                              | `AutoCacheMediaProvisioner.provision`.                               |

## Tasks

- [x] Engine: `arm()` computes URLs once; `buffering` only for a network start (D74).
- [x] Engine: `STATE_BUFFERING` / transition / seek suppress buffering for `file://` items (D74).
- [x] VM: `startRun` & translation `onPlayElement` pause previous run synchronously and guard the tap window with `armingPending` / `speakArmPending` + monotonic tokens (D75).
- [x] VM: `progressFraction()` & `nowPlaying.bindPositionProvider` reset stale positions during tap arming and distinguish `0f` local opening vs `-1f` network/TTS sweep (D75).
- [x] VM: `onPlaybackChanged` skips stale engine emissions while `armingPending` / `speakArmPending` is active (D75).
- [x] VM: `showLoading` and translation tap claim check disk index (`isVerseOnDisk` / `cachedEditionFor`) so cached plays never flash `buffering = true` (D76).
- [x] VM: pre-index `pageByNumber` / `verseByKey` / `versesBySurah` / `allVerseItems` once on load, build small runs (<= 4 tracks) inline, and dedupe `mediaAutoCache.ensure` per cue.
- [x] Media provisioner, `MediaGuyaAudioSource`, & `PresetPlayer`: pinned-key disk hit before `resolveEdition`, `LOCAL_RESOLVE_GRACE_MS` (40 ms) before setting `buffering = true`, and explicit `audioPrepared` / `speakingTts` / `buffering` state on `PresetPlaybackState` (D77).
- [x] Tests: `RecitationEngineTest`, `PresetPlayerTest`, and `InstantPlaybackTest` covering local vs network buffering, pinned/cached translations, TTS progress distinction, and synchronous `cachedEditionFor`.
- [x] Gate: `assembleDebug testDebugUnitTest --no-build-cache` — first executed in round 15 on the owner's Android machine (JDK 22), see the entry below.
- [x] Docs synced: this plan and `audio-pipeline.md` (§8, §10, §11, traps).
- [x] Index: offline ayah manifests no longer stamp `juz`; `refreshIndex` classifies verse rows before juz rows, repairing existing databases (D78/D79).
- [x] Tests: `LocalManifestFactoryTest` asserts the `juz` field against the backend vectors; `InstantPlaybackTest` covers a `done` ayah row carrying an offline juz stamp. Fixed the D77 test doubles that had never compiled (regular interface/class cannot use SAM syntax) and the pinned-test fixture's wrong text key.
- [x] Gate: `assembleDebug testDebugUnitTest --no-build-cache` — build passes (`app/build/outputs/apk/debug/app-debug.apk`); 765 tests, 2 failures, both the documented pre-existing `QuranContentPacksTest` content decisions.

## Progress log

- **2026-12-08** — Round opened from the owner's report. Diagnosis: the index is correct; the
  loading phase is the unconditional buffering claim + per-tap re-arm, and the stuck rail is the
  old item still sounding (and still being read for progress) while the new run arms. Plan and
  prompt written before code.
- **2026-12-08** — Implemented D74–D77 across `Media3RecitationEngine`,
  `AutoCacheMediaProvisioner`, `MediaGuyaAudioSource`, `MediaCatalogueRepository`, `PresetPlayer`,
  and `ReaderViewModel`, plus O(1) page/verse index lookup tables, inline track building for short
  queues, `nowPlaying` position reset during pending taps, and `InstantPlaybackTest`. Build/test
  verification deferred to the owner's Android environment (container has no JDK/Android SDK).
- **2026-12-08 (round 15)** — Owner still hears the delay after D74–D77. Traced it back to the rows:
  the offline manifest stamped `juz` on every per-ayah file, and the index's juz-first branch hid
  those files from verse lookup. That is why the first five pages (the only Shakernejad verses our
  mirror holds, planned from the server manifest) were instant and everything later streamed;
  translations took the same fallback path. Added D78/D79, two failing tests first, then the fix.
- **2026-12-08 (round 15)** — Ran the gate locally with JDK 22. Fixed two D77 test-fixture defects
  that had never been compiled: SAM syntax on `FileFetcher`/`DownloadScheduler`, and a pinned
  translation fixture whose text key did not match the step's. Remaining `QuranContentPacksTest`
  failures are the pre-existing content decision recorded in `audio-pipeline.md` §15.
