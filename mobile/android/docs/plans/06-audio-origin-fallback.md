# Plan 06 — Audio Origin Fallback (mobile)

> Roadmap **and** record. Tick the box, append a log entry, after every small task.
> Where this plan and the code disagree, **the code is right and this file is a bug.**

**Status:** complete and verified 2026-11-30. Backend half:
[`back/docs/plans/04-upstream-fallback.md`](../../../../back/docs/plans/04-upstream-fallback.md).

---

## 1. Goal

When this project's server cannot serve a verse — down, unreachable, not yet bootstrapped, or simply
missing the handful of files an archive lists as pending — the app plays and downloads that verse from
**Quran-e Noor (Inoor)** or **Ketab Mobin** instead, and says so quietly.

## 2. Decisions

| ID | Decision | Rationale | Status |
|---|---|---|---|
| FD6 | **Per-verse fail-over on load error**, not a session-wide health probe | The failure the owner described has two shapes — the server is gone, *and* the server is fine but lacks this ayah. A probe only catches the first, and a probe that is wrong at the moment of play is wrong for the whole page. | resolved 2026-11-30 |
| FD7 | Fail-over lives in the **engine**, not in each caller | Both playback paths (`RecitationQueue` for the reader, `PresetPlayer.playUrl` for presets and guya) go through `engine.setQueue`. One implementation, and a preset's translation step falls back for free. | resolved 2026-11-30 |
| FD8 | Only **`ERROR_CODE_IO*`** falls over | A decoder or live-window fault is not a missing file; re-fetching the same bytes from a different host fails identically and burns the queue's one chance. | resolved 2026-11-30 |
| FD9 | A fallback **restarts the verse at zero** | The alternate is a different recording with a different length. Seeking into it by an offset from a file that never loaded would start mid-word or past the end. | resolved 2026-11-30 |
| FD10 | The winning URL is remembered in `servedUrls`, cleared **only by `setQueue`** | A re-arm after `release()` or a Bluetooth drop must not rediscover the dead origin every time. But `RecitationTrack.key` is only `surah:ayah`, so keeping the map across a *voice* change would replay Husary's fallback as Minshawi's primary. | resolved 2026-11-30 |
| FD11 | `GuyaAudioSource.resolveUrl: String?` → `resolveOrigins: List<String>` | A single URL cannot express a chain, and an empty list is a better answer than `null`: it says "no audio, use TTS" without a nullable. The 8 SAM fakes in `PresetPlayerTest` became `emptyList()`. | resolved 2026-11-30 |
| FD12 | Downloads get their alternates from the **cached catalogue**, not a new Room column | The templates belong to the *edition*, and the row already stores `editionKey`. Adding `fallbackUrls` to `downloads` would have meant schema v4, a migration, and the `verify-room-migration.py` dance — for data that is derivable. | resolved 2026-11-30 |
| FD13 | A locally-built manifest sets `expectedBytes = null` | The byte count is what the server measured on its own disk; nothing offline can know it. The schema already means "the source never promised a length", so this is the honest value rather than a guess. | resolved 2026-11-30 |
| FD14 | The indicator is **the dock/player subtitle**, not a new widget | Three strings, zero layout risk, and it appears only when `AudioOrigin.isFallback`. A chip or badge would need geometry tokens, a placement decision and a redesign of a row that is already full. | resolved 2026-11-30 |
| FD15 | Origin is derived from the **URL that was actually handed to the player** | Not from which template was configured. A `file://` is disk, `/uploads/` is us, a host name is that archive — so the label cannot disagree with what was fetched. | resolved 2026-11-30 |
| FD16 | `AyahUrl.fillAll` rejects **any** leftover `{…}`, not just verse placeholders | Found by the new test: a `{juz}` template survived a verse-only filter and would have been passed to the engine as a literal, guaranteeing a 404 on the fallback that exists to prevent one. | resolved 2026-11-30 |

## 3. The chain, end to end

```
Reciter.urlCandidates(surah, ayah, global)
  └─ [0] mirror   /uploads/recitation/<editionKey>/ayah/<surah3>/<ayah3>.mp3
  └─ [1] own archive      (urlTemplate)
  └─ [2..] cross-archive  (fallbackTemplates)
        ↓
RecitationTrack(url = resolveUrl(...) /* disk wins */, alternates = the rest)
        ↓
Media3RecitationEngine  ── onPlayerError(ERROR_CODE_IO*) ──▶ replaceMediaItem(next) + seekTo(0) + prepare()
        ↓                                                        ↓
PlaybackState.origin = AudioOrigin.of(url actually playing)   servedUrls[key] = winner
        ↓
PlayerUi.origin → NowPlaying.origin → subtitle names the archive only when isFallback
```

## 4. Tasks

- [x] **1.** `AudioOrigin` (domain, Android-free) + `labelRes()` (ui) — classify by URL, name only
  fallbacks.
- [x] **2.** `Reciter.editionKey` + `fallbackTemplates`, `urlCandidates()`; `AyahUrl.fillAll`.
- [x] **3.** `RecitationTrack.alternates`; `RecitationQueue.build` fills it, disk hits leave it empty.
- [x] **4.** Asset schemaVersion 5 — **regenerated from the backend's default edition per reciter**, so
  31 voices and their chains cannot drift from the catalogue.
- [x] **5.** Engine fail-over (FD7–FD10) + `PlaybackState.origin`.
- [x] **6.** Guya: `resolveOrigins`, `MediaEdition.fallbackTemplates`, `PresetPlayer` threading.
- [x] **7.** Downloads: `EditionInfo` templates, `LocalManifestFactory`, manifest fallback in
  `request()`, origin rotation in `fetchOne`.
- [x] **8.** Indicator strings (fa + en) in the dock and the full-screen player.
- [x] **9.** Tests: `LocalManifestFactoryTest` (8, against the generated vectors), `AudioOriginTest`
  (9). **`fillAll`'s placeholder filter was fixed because a test caught it, not the other way round.**
- [x] **10.** Captures: `player-origin-fallback-{fa,en}.png`, `player-origin-self-en.png`, verified by
  pixel diff.
- [x] **11.** Gates + docs.

## 5. Verification

```sh
export JAVA_HOME=/usr/local/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home
./gradlew assembleDebug testDebugUnitTest --no-build-cache     # zero warnings, 503/503
cd ../../back && deno task manifest-vectors > \
  ../mobile/android/app/src/test/resources/manifest-vectors.json   # regenerate after either side changes
```

**Live proof, 2026-11-30:** all **71 origin URLs** across the 31 bundled voices (mirror + every fallback)
answered `206 audio/mpeg` with real MP3/WAV magic; all 9 guya chains (2–3 origins each) verified the same
way, including `makarem-guya-ayah-inoor`'s three-step mirror → Inoor → KetabMobin path.

**Capture proof, by measurement not by eye:** `player-origin-fallback-en.png` vs
`player-origin-self-en.png` differ in **41 contiguous rows, y=898–938** — one text line, no gaps. The
label renders, in the right place, and nothing else on the page moved. (The first attempt differed across
1941 rows because the "en" capture was missing its `@Config` locale and rendered Persian; caught by the
diff, not by looking.)

## 6. What this deliberately does not do

- **No catalogue persistence for guya.** `MediaCatalogueRepository` is still in-memory-only. A cold
  start with the server unreachable therefore has no media editions at all, so a translation step falls
  back to TTS — which is the pre-existing documented behaviour, and the honest one. Persisting it was
  offered and not chosen.
- **No Room migration.** FD12 keeps `downloads` at schema v3.
- **No cross-style substitution.** A `tahqig` verse never falls back to a `tartil` recording; those
  editions simply have shorter chains (backend FD3).

## Progress log

- **2026-11-30** — Landed as described. Three things worth keeping:
  (1) The two manifest implementations are pinned by a **generated** fixture
  (`deno task manifest-vectors` → `app/src/test/resources/manifest-vectors.json`), because the cost of
  drift is the app silently forgetting a user's downloaded library.
  (2) `AyahUrl.fillAll` originally filtered on verse placeholders only, so a `{juz}` template passed
  through as a literal and would have made a fallback 404 by construction. `AudioOriginTest` caught it;
  the filter became "no leftover `{` at all" (FD16).
  (3) The first screenshot pair was 1941 rows apart, which was not a subtle label but a missing locale
  qualifier on the test. Pixel-diffing captures caught a broken test that visual inspection would have
  waved through — the same lesson the RTL work recorded, applied here.
  **Verified:** `assembleDebug testDebugUnitTest --no-build-cache` → **zero Kotlin warnings, 503/503**;
  71/71 origin URLs live; backend `deno check`/`lint`/`fmt --check` clean, **74/74** tests.

- **2026-12-04** — Fixed "playback streams from the mirrors every time and never saves." The
  app-side chain was sound, but **nothing was ever queued when the backend was unreachable**, so
  every play streamed. Three linked causes, all on the download path:
  (1) `RecitationCatalogueRepository.write` re-encoded the catalogue by hand and silently dropped
  `urlTemplate`/`fallbackTemplates`, so after a restart the app knew an edition existed but not
  where its bytes lived (`LocalManifestFactory.build` returned `null`).
  (2) `DownloadManager.originChain` started at `row.url` — which the offline factory sets to the
  **mirror** — and added upstream templates only when the **recitation** catalogue knew the key;
  a media/guya row (its key is not a reciter edition) therefore had a one-URL chain that 404s on a
  non-bootstrapped server.
  (3) `AudioAutoCache.editionFor` returned `null` whenever the server catalogue was empty, so a
  cold start with no backend queued nothing at all.
  Fix: `DownloadCodec.dtoOf` is now the single inverse of `reciterOf` (templates included);
  `originChain` always tries the derived mirror first, then `row.url`, then upstream from the
  server catalogue, the **bundled** catalogue, or the media catalogue; `AudioAutoCache` falls back
  to the bundled voice as an edition and enriches a cached edition whose templates were dropped.
  A new `DownloadCatalogueCodecTest` pins the round-trip. **Note:** the "first five pages play
  instantly" observation is the backend's `deno task bootstrap --profile=dev` mirror (36 files per
  edition), not app code; the full book needs `--profile=full`. **Verified:** `assembleDebug` green;
  `testDebugUnitTest` → 705 tests, only the 2 known pre-existing Maleki-bundling failures.

- **2026-12-15** — Diagnosed the friend's-phone report ("Shakernejad downloads and plays, no
  translation downloads or plays"): recitation works on a cold start because its catalogue is
  bundled (`recitations-v1.json`) and its mirror is Inoor/CDN; **guya has no bundled catalogue**.
  `MediaCatalogueRepository.editionFor`/`editionByKey` read only the persisted cache, and the
  cache is filled only by a Downloads-tab refresh or a Reader cold-cache refresh. When that first
  look hit a server whose catalogue was still empty (unbootstrapped VPS), the cache stayed empty
  and every later guya lookup answered "no edition" — `MediaGuyaAudioSource` returned no origins,
  `AutoCacheMediaProvisioner`/`MediaAutoCache` found nothing to queue, so the reader fell back to
  TTS and no translation file was ever downloaded. Fix: `MediaCatalogueRepository.loaded()` —
  cached, else one throttled refresh (30 s cooldown) then cached again — used by `editionFor`,
  `editionByKey`, and `PresetEditorViewModel.loadContent`; `refresh()` now awaits `write()` and is
  serialised by its own mutex so two taps cannot race the cache. Server side: the VPS needs the
  new backend deployed and `bootstrapAudio {method:"lite"}` (or `deno task bootstrap
  --profile=lite`) so `mediaEdition/gets` returns the guya editions and `/uploads/recitation/…`
  serves them; verified over HTTP that `mediaEdition/gets` lists `ansarian-guya-ayah-mobin`
  (textKey `fa.ansarian`, default, mirrorTemplate) and `maleki-guya-ayah-mobin`, and both mirror
  URLs return `200 audio/mpeg`. **Verified:** `testDebugUnitTest` → 948 tests, 0 failures;
  `assembleDebug` green.
