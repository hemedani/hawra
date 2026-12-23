# AGENTS.md — Hawraa Android (mobile/android)

Native **Kotlin + Jetpack Compose**, Android only. No Flutter, no React Native, no WebView-based UI. minSdk 29, targetSdk 36, **compileSdk 37** (the latest AndroidX/core-ktx and OkHttp require API 37). AGP 9.x with **built-in Kotlin** (do NOT apply `org.jetbrains.kotlin.android`), KSP for Room/Hilt.

## Build & run

```sh
./gradlew assembleDebug        # APK at app/build/outputs/apk/debug/app-debug.apk
./gradlew installDebug         # install on the connected device (owner tests frequently)
./build_release.sh             # signed with the release key, R8-minified → ./app_release.apk
./gradlew test                 # JVM unit tests
```

- **Releasing / store publishing:** read [`docs/RELEASE.md`](docs/RELEASE.md) first. The release
  keystore lives at `~/.hawraa/keys/hawraa-release.jks` (never in the repo); credentials come from
  `keystore.properties` (gitignored) or `HAWRAA_*` env vars. `build_release.sh` refuses an
  unsigned APK. Store assets and listing copy are under `store/` (`make_store_assets.py`,
  `publish_cafebazaar.py`).

- JDK: `/usr/local/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home` (set `JAVA_HOME` if the default java is 1.8).
- SDK: `~/Library/Android/sdk` (via `local.properties`, gitignored). Installed manually via the `redirector.gvt1.com` CDN (platforms android-36 & android-37.0, build-tools 36.0.0, platform-tools) because `dl.google.com` is blocked. `android.builder.sdkDownload=false` is set so a missing component fails fast instead of a doomed auto-download. If you add a platform by hand, it needs a `package.xml` or AGP/sdkmanager won't see it.
- **Repositories** (`settings.gradle.kts`): `dl.google.com` is unreachable here, so Google/AndroidX artifacts come from the Aliyun google mirror. **Order matters: `mavenCentral()` first, then the Aliyun mirror.** The mirror returns HTTP 502 (not 404) for artifacts it lacks, which aborts Gradle's fall-through — so it must sit after mavenCentral (which returns clean 404s). Kotlin/KSP/Hilt/Ktor resolve from mavenCentral; AGP/AndroidX fall through to the mirror. Do not reorder or add the Aliyun `public`/`gradle-plugin` mirrors (they 502).

## Package layout (`ir.hawraa.quran`)

```
app/src/main/kotlin/ir/hawraa/quran/
├── HawraaApp.kt            # @HiltAndroidApp
├── MainActivity.kt         # single activity, Compose entry
├── core/                   # cross-cutting helpers (result types, time, dispatchers)
├── data/
│   ├── local/              # Room: HawraaDatabase, entities, DAOs — source of truth
│   ├── download/           # DownloadManager (manifest → queue → filesDir), AudioAutoCache
│   ├── remote/             # LesanClient (Ktor): wire format { model, act, details:{set,get} }, token header
│   │                       #   + LesanException, AuthApi/LesanAuthApi (register, login, me)
│   ├── repository/         # single-owner repositories; screens never touch DB/network directly
│   │                       #   IdentityRepository (persisted session), AuthRepository (the gate)
│   ├── search/             # SearchRepository (owns the cached SearchIndex, rebuilds when content
│   │                       #   packs change), SearchHistoryStore (DataStore: recent + saved queries)
│   └── sync/               # WorkManager SyncWorker + sync engine (pending→syncing→synced|failed)
├── domain/                 # plain Kotlin models + pure logic (session tracking, recitation queue,
│                           #   download scopes, presets — no Android imports)
│   └── search/             # the pure search engine (no Android imports): ArabicNormalizer, SearchTokenizer,
│                           #   SearchParser/SearchAst, QuranReferenceParser, FuzzyMatcher, RegexMatcher (RE2/J),
│                           #   SearchIndex, SearchEngine, SearchModels — see DESIGN.md §10.14 + plan 29
├── di/                     # Hilt modules
└── ui/
    ├── theme/              # ALL design tokens: Color.kt, GlassColors, QuranColors, Geometry, Theme, Type
    ├── navigation/         # HawraaNavHost
    ├── components/         # shared composables — GlassSurface, GlassSheet, ScreenFrame, AppDock,
    │                       #   SelectionActionBox, EyeGlyph/PasswordReveal, *Icons.kt
    ├── quran/              # mushaf rendering: QuranText, AyahOrnament, MahiMark, MushafBanner, QuranFont,
    │                       #   MushafMarkers, Ornament, PageFrame, ReaderPlay (play seal; live wavy rim while sounding)
    └── screens/            # one package per screen (auth/, home/, reader/, history/, settings/,
                            #   guide/, downloads/, presets/, user/, onboarding/, search/); presets/ holds the list page + PresetEditorSheet;
                            #   reader/ holds MushafAtlas + QuickMoveSheet; onboarding/ holds the first-launch
                            #   tour + its Compose-drawn plates (OnboardingPlates.kt — no bitmaps);
                            #   search/ holds SearchScreen, SearchViewModel, SearchComponents, SearchSheets
                            #   (options + query builder + save), all over domain/search + SearchRepository
```

## Design system — read `docs/DESIGN.md` before any UI work

`docs/DESIGN.md` is the **single source of truth for look, feel and layout rules** — colour, type,
geometry, the glass recipe, motion, every component, and the Do/Don't list. Read it before writing
or changing any composable; it is not optional background reading. If a change makes the code and
the document disagree, fix the document in the same commit — the design doc is part of the deliverable.

Non-negotiables it encodes:

- **No literal values in UI code.** Colours only from `ui/theme/` (`GlassColors` / `QuranColors` /
  `LocalHawraaTokens`), radii/spacing/control sizes only from `HawraaGeometry`. A raw `Color(0x…)`,
  `28.dp` corner or `56.dp` control size outside `ui/theme/` is a bug.
- **Two colour families that never mix.** Chrome (glass: translucent, floats) and the reading
  surface (opaque: scripture is read, not decorated). Never paint Quran text on a glass token.
- **Settings is the one tuning surface**, and it is **icon-led**: every `SettingsSection` carries a
  glyph from `ICON_GLYPHS` on an accent-soft tile, `LinkRow` = "go somewhere", `ActionRow` = "do
  something here". A font-size slider sits beside a live preview and a face gallery. There is **no
  letter-weight control**: all six bundled Quran faces are single-weight, so the letters-only stroke
  pass and its slider were removed — do not reintroduce one without a real multi-weight family.
  Presets get a **recent-presets container** in Settings (three, newest first) with an in-place add
  sheet and a link to a **dedicated presets page**; the editor is a keyboard-safe
  `PresetEditorSheet`, never a pushed screen. The retired `showTranslation` field never appears in
  UI.
- **Three app locales, one language per app.** Persian (`values/`, the default), English
  (`values-en`) and Arabic (`values-ar`) must stay **key-for-key identical** — `values/` is Persian,
  so a missing `values-ar` key silently renders Persian inside an Arabic screen. The Guide has **no
  switcher**: it reads `Configuration.appLocale()`. Never give a sub-surface its own language control
  again.
- **One accent = "this is the current thing"**; gold (`mark`) = "the reader put this here" and is
  never interactive. Don't invent a third emphasis colour.
- **The mushaf is one continuous scroll** — no pager, no page-turn chrome. It **is** demarcated
  (plan 03 D39, restyled by D45/D47/D48 and again by round 4 D49/D51): full-width boundary rules
  with the **Estedad** label centred ON a double hairline inside a pointed **cartouche**. A boundary
  takes a `BoundaryText(from, to, context)` and **draws** the crossing — a hairline shaft with a
  rounded chevron head pointing the way the reader reads (round 5 D52; the `‖` it replaced was a
  break symbol on a line about carrying on) — and the whole rule is pinned RTL in every locale.
  Above each layer's pane, a rule runs from a khatam at its start
  to a boteh at its end and **carries that layer's name horizontally at the end**, in the pane's own
  padding. A dynamic header names the visible page/juz/hizb. A marker is not a page plate; never
  emit a surah plate at page boundaries — the surah heading itself is a **tazhib cartouche**
  (`MushafBanner`), not a tinted band, and the page carries a fixed double **jadval frame**
  (`PageFrame`). Every motif lives in `ui/quran/Ornament.kt`.
- **The reader is full-bleed** (plan 03 D35): the opaque page fills the screen and the mushaf
  scrolls **under** the floating frosted header; the rimmed floating pane is retired for the reader.
- **The reader header carries three actions: `search`, `quickMove` and `layout`** (plan 29, round 5 D54, round 2 D42) —
  no settings, player or download bubbles there. `search` opens the offline search screen
  (`Routes.SEARCH`, DESIGN.md §10.14); the same bubble leads the Home header's four actions.
  `quickMove` opens the **atlas** (`QuickMoveSheet`
  over `MushafAtlas`): a command line over the whole book as three true-scale bands
  (surahs / juz / hizb), a page ruler with a diamond-pinned needle, a scoped ayah ribbon and four
  live coordinates. It is a map, not a picker — never rebuild it as a wheel, a grid or a set of
  dropdowns. The field (round 6 D55) parses `115`, «نجم ۱۲», `53:12`, «کهف», «جزء ۵», «آیه ۵» and
  anything in between; a **bare number is a page that offers its other readings** as pills, never a
  silent guess. Field and map are one position seen twice (`QuickMoveState`): a keystroke moves the
  needle, a drag clears the text. Keep the parser pure and in `domain/quran/MoveQuery.kt`. The reading surface's one
  control is **drawn, not imported** (`ui/quran/ReaderPlay.kt`, round 8 D68: the per-element play seal),
  while it sounds **only its own rim** becomes the playback rail — a wavy ring with progress and a
  moving dot (D71) — the verse/layer frames stay quiet jadval;
  chrome stays Material Rounded. A layer's
  name is never rotated up a margin column and never repeats its kind word — «ترجمه انصاریان» is
  «انصاریان» on the page (D49).
- **A selection is single, and its floating box is a preset chooser** (round 8 follow-up). Tapping
  a verse (or one of its translations) selects **only that one**; tapping another replaces it, and
  tapping it again clears it. `SelectionActionBox` then lists every saved preset as a labelled pill
  (play triangle + name); tapping one starts **that preset's recipe from the selected verse**
  (`onPlayPreset(clientId, from)`), so presets are the action and there is no ad-hoc "play
  selection" run (D32 retired). Download stays icon-only. The box is a **`FrostedSurface`**
  (round 5 D53), mounted in `ScreenFrame`'s `overlay` slot — never inside the scrolling body: a
  frosted pane that descends from the backdrop source samples a copy of the page containing itself
  and shows a halo, not glass. Playback + navigation still live in the dock.
- **A preset has a mode, and it is stored, never inferred** (round 11, D111/D118). `PresetMode` is
  `AUTOMATIC` (an ordered recipe that runs itself) or `MANUAL` (an arrangement + voice the reader
  recites at their own pace); it is a column, a wire field and a `Preset` property — **never**
  `steps.isEmpty()`, because switching modes must not destroy the stored steps. Each mode has its own
  drawn mark (`presetAuto` / `recite`), and the selection box offers **both kinds together**: an
  automatic pill starts a run, a manual pill opens a **session** that owns no audio at all
  (D112/D120) so the reader keeps their own tempo.
- **Both modes carry the same components; only the behaviour differs** (round 15, D124). A pattern's
  page arrangement is its ordered `translation`/`tafsir` steps — the same list for both modes, read
  through `PresetStep.arrangesPage` (`Preset.arrangement` / `hasArrangement` / `layerCount`), and
  `PageLayout.fromPreset` is the single projection into panes. An automatic pattern **plays** those
  steps; a manual one only **shows** them, and `PresetSequenceBuilder` substitutes the plain one-ayah
  recipe for it. Never add a second `layers` field, and never infer a mode from the presence of steps
  — backend plan 06 (BD16–BD21) exists because that is the only way the two halves can disagree.
  `Preset.reciterKey` is the run's default voice for automatic and the **session's voice** for
  manual: opening a manual session applies it to the reader's selected voice (a juz-only voice is
  refused) and applies the arrangement as the page layout, skipping both when the pattern pins
  nothing / arranges nothing. A manual pattern with no panes stays out of the layout sheet; one with
  panes appears there.
- **The install defaults are the owner's list, and a test holds them** (round 16, D125). A fresh
  install opens **dark** (`ThemeMode.DEFAULT`), on the **forest** bed — `tone_forest` is «جنگل», the
  jungle bed — at `DEFAULT_TONE_LEVEL` (25, deliberately non-zero: `shouldAmbientPlay` reads 0 as
  off, so a "default" bed at 0 is silence), with **Ansarian + Maleki** on the page (the dual layout is
  `DEFAULT_LAYOUT_CLIENT_ID`) and **no pinned reciter**, so the catalogue's `defaultReciter` answers.
  `BuiltInPresets` seeds three Persian patterns — automatic `dual` (default), `manual` with the same
  voice and panes, and `single` — and both Shakernejad ones **pin** `reciterKey`. Changing any of the
  four is a product decision: `SettingsRepositoryTest.a_fresh_install_opens_on_the_owner_defaults`
  must be updated with it, not around it.
- **Changing an install default is not enough — carry it forward** (round 18, D126). `allowBackup` is
  on, so a reinstall **restores** `files/datastore/hawraa_settings.preferences_pb` and the old value
  comes back: the owner reinstalled, still heard the previous bed, and reported the default as
  unfixed. Any change to `DEFAULT_TONE_ID`/`DEFAULT_TONE_LEVEL` must bump
  `SettingsRepository.AMBIENT_DEFAULTS_VERSION`, and the migration must keep writing **only** when the
  reader never touched the control (`ambientChosenKey`). Never "fix" this by excluding the *settings*
  DataStore from backup — that would also discard the reader's language, theme and layout. The
  account is different: `hawraa_identity.preferences_pb` is its own DataStore and **is** excluded from
  both backup rule sets, so a removed-and-reinstalled app always reaches the gate while settings
  still come back (plan 28). Release builds also need `networkSecurityConfig` to reach the plain-HTTP
  backend; debug's blanket cleartext does not ship.
- **No shipped voice is juz-granular, and Shakernejad is never the juz example** (round 17). He is
  published verse by verse (`shakernejad-murattal-ayah-1014`) and is the default voice, so using him
  as a "juz-only" fixture — as three tests once did — teaches the next reader something false. Test
  fixtures use a synthetic `juz-only` / `minshawi` key. `ReciterGranularity.JUZ` and
  `RecitationQueue.buildJuz` stay: they are the honest branch for a future whole-juz **source**, not
  a description of anyone who ships today.
- **A manual session is a sitting, not a run, and the reader's ruler is the only way it becomes
  history** (round 12, D120; round 13, D121). `manualPreset` is a field of its own; `activePreset` is
  **strictly** an automatic run, so play, pause, stop, a verse's play seal and the end of a run cannot
  end a manual session — only a **successful mark**, `onCloseManualPreset` (the bar's close button) or
  choosing another pattern does. `ReadUpToBar` draws a 1 px page-ink rule at the vertical middle and a
  glass tab at the physical right edge; the rule is a **boundary**, so a tap marks the verse **above**
  it (never the sounding one), and it is refused unless that verse is at or after the one the session
  opened on — one full verse must be behind the reader. After a mark the tab reads «ثبت شد» / "Saved"
  for the hold and the bar leaves with the session. An automatic run needs no bar: its own completed
  cycle is the statement.
- **History is written by a finished pattern, and by nothing else** (round 11 D115–D117, round 13
  D121). Opening the mushaf and turning pages is **browsing**: it feeds the reading ledger (home's
  minutes, streak, "continue reading") and never the history list. A row exists only when an automatic
  recipe played to its end (`finish(completed = false)` **deletes** the sitting) or a manual session
  was marked with a verse behind it; `observeHistory` filters `completed = 1` as well. Each row stores
  the pattern (name + mode), reciter, speed, and the `PlaybackConditions` it was heard in — ambient bed
  and level, volume, enhancer curve. History is **segmented by pattern** (only patterns that have
  history), and "continue" restores that sound, lands on the **verse** and **starts the pattern**
  (`reader?…&preset=`), as a new sitting; the old row is never mutated. A manual row's duration is
  **wall clock** (nothing plays, so `activeSec` is billed from the mark).
- **Every sitting teardown names its own row** (round 14, D122). `PresetSittingRepository.finish`
  takes a **required** `clientId`; a mismatch is a no-op, and there is deliberately no
  "close whatever is open" overload. Every teardown is asynchronous (a translation one-shot ending, a
  stop, a pattern change, the screen being popped), so an unnamed close can run *after* the reader
  opened a different pattern and delete it — that was a real defect: the manual bar vanished once
  without a tap and filed no history. `ReaderViewModel` owns `runSittingId`/`manualSittingId`; a
  pattern replacement closes the old row by name inside the same suspend sequence that `start`s the
  new one (`closeOpenSittings()`), and `forgetManualSession` keeps the id so the caller can name it.
  **Never** add a `finish(completed)` call without an id.
- **The selection box asks one question and closes on the answer** (round 14, D123). Any preset tap
  dismisses it; the first control is a **close** bubble at the start edge (right in RTL, left in
  LTR) behind a hairline; there is **no download bubble** in it — downloading is a page task the
  player sheet owns. `SelectionActionBox(presets, onClose)` has no action list any more.
- **The dock is one glass panel with two halves** (mini-player + nav), owned by the app shell
  (`ui/HawraaShell.kt`). Screens owe it `LocalShellInsets.current.bottom` of bottom padding and
  nothing else; no screen draws its own bottom bar.
- **The first-launch tour comes before the gate, once** (`SettingsRepository.onboardingSeen`,
  tri-state in `HawraaShell`: `null` = canvas only, `false` = `OnboardingScreen`, `true` = the app).
  It has no dock and no `GlassHeader`, and its language pills switch the tour's **own** language
  through a nested `LocalizedApp` while reporting the pick as the app language. Its seven plates are
  drawn in Compose from the real components and tokens — never shipped as bitmaps — so they
  re-theme and re-localise (`docs/DESIGN.md` §10.13).
- **Icons**: use the semantic `ICON_GLYPHS` catalog (`ui/components/Icon.kt`), drawn from Material
  **Rounded** in `material-icons-extended`. This is the accepted exception to the old "core only"
  rule (D3): Pejvak's catalog needs exact Rounded glyphs, and the ~10 MB APK cost is a stated,
  deliberate trade for visual fidelity. Only `Icon.kt` imports an icon set; screens name a semantic
  glyph, and a missing glyph is added to the catalog — never hand-drawn per screen.
- **A chip is a filter, `GlassSegments` is a choice.** Anything selecting one-of-N uses
  `GlassSegments` (glass palette, filled `accent` selection); chips toggle. Mixing them makes the app
  feel imprecise, and `SegmentedPill`'s Material palette is one shade off every glass pane around it.
- **Motion is gated by `useMotionEnabled()`** (OS reduced-motion × the in-app preference). Any
  component that animates checks it and substitutes the final value when false. Haptics go through
  `rememberHaptics()` + `Haptics.trigger(HapticIntent)` (`core/Haptics.kt`), gated by a master switch
  (`LocalHapticsEnabled`).
- **Blur is the custom `Backdrop` draw-node** (`ui/components/Backdrop.kt`) for panes and glass —
  sources record into graphics layers and panes sample a downscaled `BackdropBlur` on API 31+;
  API 29–30 falls back to the `FrostedSurface` scrim (`frostFallback`). `Modifier.blur` (and Haze)
  is forbidden for glass panes, but the modal/player backdrop scrim deliberately uses
  `Modifier.blur(backdropRadius)` (`ui/HawraaShell.kt`).
- **Playback UI is shell-owned.** The shell store (`ui/recitation/NowPlayingStore.kt`, `PlayerUi`)
  and the shell (`ui/HawraaShell.kt`, `NowPlayingSheet` / `PlayerContent`) own the player; the reader
  keeps its own engine and session (`ReaderViewModel`) and publishes into the store. Screens never
  mount the player. An **ad-hoc seal** listen is one-shot, so the reader publishes nothing and the
  dock mini-player stays closed; a preset (including one started from the selection box) or a
  normal surah queue brings it back.
- **A UI change is not done until a screenshot proves it.** `ReaderScreenshotTest` renders the real
  composables through Robolectric native graphics into `app/build/screenshots/`; add or update a
  capture for anything visual, in both themes.

## Product rules (see root AGENTS.md for the full list)

- **Offline-first**: write local first; sync is background, batched (≤50), idempotent on `clientId`, never blocks or errors the UI.
- **The account gate**: nothing runs until someone is signed in (`AuthState` from `AuthRepository`, drawn by `HawraaShell`); a fresh install meets the one-time tour first (§10.13). After that the app is offline-first again — the cached session opens it with no connection, and **only a server answer may sign a reader out** (`LesanException`, i.e. "the server replied and refused"; a network failure is not a refusal). Never call `IdentityRepository.token()` directly for a request: use `AuthRepository.token()`, which returns null unless the state is `SignedIn`, so a signed-out device cannot push rows under a stale credential. The gate's server messages are the only ones the UI reads — see the mapping note in the backend's `AGENTS.md` §4.9 before rewording one.
- **Recitation granularity is a property of the edition** (`ReciterGranularity.AYAH | JUZ`). A juz
  edition gets `RecitationQueue.buildJuz` — **one track per distinct juz the page touches** — never a
  silent substitution into the per-ayah queue: a 70-minute file cannot start at verse 17, so it
  publishes `playingJuz` instead of `playingVerse`, draws no verse highlight, writes **no**
  `sessions.progress`, and the dock row says `جزء N` (tile included). Adding a `SURAH` edition means
  a third branch here, not a fudge.
- **Our backend is the audio origin, and it is not the only one** (plan 04 AD1/AD5, revised by plan 06).
  Every bundled recitation template and the media catalogue's `mirrorTemplate` are server-relative
  (`/uploads/recitation/<editionKey>/ayah/{surah3}/{ayah3}.mp3`), resolved against `BuildConfig.SERVER_URL`.
  Each voice also carries an ordered **fallback chain** — its own archive, then cross-archive partners —
  so a verse the server cannot serve falls over per verse in `Media3RecitationEngine` instead of failing.
  Rules: only `ERROR_CODE_IO*` falls over; a fallback restarts the verse at zero; the winning URL is
  remembered until the *queue* changes (never across a voice switch, because `RecitationTrack.key` is
  only `surah:ayah`); and the dock names the archive **only** when `AudioOrigin.isFallback`.
- **Downloads may be planned offline, and only as a fallback.** `LocalManifestFactory` runs when
  `getDownloadManifest` fails. It duplicates the backend's `buildManifest.ts`, which the old "the app
  never builds a URL" rule forbade; that rule is now scoped, and the duplication is held together by
  `app/src/test/resources/manifest-vectors.json`, generated with `cd back && deno task manifest-vectors`.
  **If you change the file layout on either side, regenerate the vectors** — otherwise the Room key
  `(editionKey, fileKey)` forks and the app appears to forget a reader's downloaded library. Templates are filled by `domain/recitation/AyahUrl.kt`, the single home of the placeholder set
  (`{ayah}` global, `{surah3}`/`{ayah3}` padded pair, `{surah}`/`{juz}`/`{juz2}`) which must stay aligned
  with the backend's `buildManifest.ts`.
- **The bundled voice list is generated from the backend's default edition per reciter** (plan 05,
  AD8), not hand-written — 31 voices and 49 editions drift the moment either is typed. New recitation
  styles cost a backend enum entry and a seed row; `Reciter.style` is a compared string on the client.
- **The bundled voice list has one entry per reciter, not per rendition.** `AudioAutoCache.editionFor(reciterKey, style)`
  resolves a voice against the server's `reciterKey` + `style`; a second asset entry for the same person is
  an unresolvable key and silently loses auto-cache. Extra renditions belong to the server catalogue and the
  downloads screen.
- **Audio downloads are a side effect of playing** (`AudioAutoCache.ensure`), and they never throw:
  they return `Queued | NothingToDo | NoEdition | Failed`, dedupe on `editionKey|scopeKey` per
  process, and drop the token on failure so a retry is possible. Playback streams whether or not the
  cache succeeds — caching must never be able to break play.
- **The wire has four download scopes** (`ayah | surah | juz | range`) and **no page scope**. A page
  belongs to the mushaf text the client ships, so `DownloadRange.resolve(PageIndex)`
  (`domain/download/RangeUnit.kt`) converts a page span into a verse span. Do not teach the backend
  about pages.
- **Downloads are verse-by-verse, and the picker's unit is not a file shape.** All verified editions
  are `ayah` granularity, so `کل قرآن · سوره · جزء · حزب · صفحه` are ways of *naming a run of verses*
  (plan 07 AD20, plan 08 AD35/AD36). The retired rule that a juz-granularity edition collapses the
  control to `جزء` alone is gone with the last such edition — do not reintroduce a granularity branch
  in the downloads UI. **Hizb is present again** (plan 08, superseding AD21): the 60 hizb starts come
  from the Tanzil-derived `assets/quran/mushaf-index.json` (OT1: 87:1), mirrored into `AyahNumbering.HIZB_STARTS` — never an approximation. However, the wire has **no hizb scope**; `RangeUnit.HIZB` resolves to a verse `Range` client-side (AD36).
- **The downloads screen is three tabs: library, recitation voices, and spoken media** (plan 08 AD17,
  superseding plan 07 AD17). The **MEDIA** tab offers verified verse-by-verse **spoken translations**
  (ترجمه‌گویا) and **spoken tafsir** (تفسیرگویا); recitation still comes from the voices tab, and guya
  stays wired for preset playback through `MediaGuyaAudioSource`. No verified verse-by-verse tafsir
  exists yet, so its section states the honest "not yet" rather than hiding (AD37). Both the voices
  and media tabs open the **same** sheet range picker (`SheetSpanSection`); a voice's sheet may also
  pick a **style** (not an edition row, AD19) — three reciters publish one style from two archives,
  and `ReciterInfo.editionForStyle` resolves it. A media batch is **not** a reciter: its rows carry
  `reciterKey = media.key`, so the library resolves its title through `mediaEditions`.
- **The downloads sheet's span grid is capped and scrolls on its own** (`DownloadsGeometry.spanAreaMax`).
  The estimate and the one action must never leave the screen while a span is being picked. When the
  whole span is already downloaded the action says so and is disabled, so a finished pick is never
  offered again. Progress bars use `CoverageBar`, not `LinearProgressIndicator`, because Material's
  bar fills from the left in every layout direction and reads as a divider in Persian.
- **Coverage is derived, never stored** (AD23): `DownloadDao.observeDoneVerses` + `VerseCoverage`
  answer "which surahs of this voice do I have" from `done` rows, so the grid cannot disagree with
  the queue and the schema stays at its current version.
- **Session tracking**: pure state machine in `domain/` (no Android imports), driven by real UI/player events — never `Timer`/polling. Checkpoint every 10 s; recover orphaned sessions on launch as `interrupted`. Sessions append-only after finalize. Integer seconds for durations, epoch millis for timestamps.
- **i18n/RTL**: every user-facing string in `res/values/strings.xml` (fa default) + `res/values-en/`. No hardcoded direction — use `LocalLayoutDirection`/start-end. **The whole verse block is always RTL** (plan 03 D34, amended by D44): Quran text and the Persian translation/commentary panes flow right-to-left even when the app locale is English; the ayah number sits **inside the verse-number marker** (`MahiMark`, round 7 D56; a drawn chamber that never spills), and the number + its play seal sit **horizontally at the end of an `AyahRule` under the Arabic** (round 19 D127 — superseding the vertical end-gutter column of D44/D68), so the pair still lives at the **end edge, physically left, in both locales**; each layer's name + play seal ride the horizontal rule above their own pane (round 4 D49). Surah names follow the app language (`SurahInfo.displayName`, round 7 D59). Only chrome follows the locale. Per-app locales via `localeConfig` (fa, en).
- **Persian face = Estedad** (plan 03 D33, OFL): chrome, Persian content and the ayah numerals set in `Estedad` (`ui/theme/Fonts.kt`). Scripture never uses it — the mushaf face is one of the six selectable faces, always drawn as three derived ink layers.
- **Theming**: no color literals outside `ui/theme/`. Light + dark from day one; theme mode (light/dark/system) is a setting. The full token contract — palette, glass recipe, geometry, typography — is `docs/DESIGN.md`.

## Quran typography (the hard part — Phase 1/2)

Goal: Uthman Taha mushaf look with **independently colorable letters and diacritics**, plus markers (verse numbers, hizb, sajdah…) in mushaf positions.

- **Solved:** `QuranText` (`ui/quran/`) draws **three derived ink layers** of one face — letters, phonetic marks, waqf signs — with identical shaping tables, so registration is exact. Spans cannot colour marks (zero-width clusters) and stripping marks reshapes the word under HarfBuzz; both approaches were measured and rejected. Only the waqf layer is nudged clear of its word; never move a vowel mark. See `docs/DESIGN.md` §4.4.
- **Faces:** Scheherazade New, Noto Naskh Arabic, Lateef, Harmattan (all SIL OFL), plus واضح / واضح ۲ (Vazeh — proprietary, bundled at the owner's request; notice in `assets/licenses/Vazeh-NOTICE.txt`), selectable via `QuranFace`. `tools/build-quran-fonts.py` derives `quran_<face>_{letters,marks,waqf}.ttf`; do **not** bundle KFGQPC/QCF — their EULA forbids modification and word-ligature faces cannot colour individual marks. Classification follows only feature-reachable GSUB lookups: context-only substitutions can turn a waqf sign into a letter-shaped ligature part and must never decide a mark's layer. The QPC text source is re-encoded to the reference app's open tanwin (U+08F0/U+08F1/U+08F2) and the 68 prohibited-stop signs (لا, U+06D9) from `tools/waqf_mamnu.py` are attached at asset-build time. Vazeh's spacing marks need `waqfGapEm = 0`; never nudge them like the zero-advance OFL signs. Never fetch sacred text at runtime.
- Content: the **whole mushaf** (604 pages / 6236 verses / 114 surahs) with **Ansarian** and
  **Maleki** (ترجمهٔ خواندنی ملکی) on every verse, bundled in `assets/quran/pages-v2.json`. (Plan 10:
  Maleki is a second bundled translation sourced via the **drop-file contract** — `tools/content/fa.maleki.txt`
  — because it is not on Tanzil; until that file is dropped the base bundles Ansarian only and the
  dual preset degrades to it.) Fooladvand, Khorramshahi and Muyassar are **downloaded, sha256-verified
  content packs** installed from the Downloads MEDIA tab (plan 09) — never fetched as text at runtime,
  never edited. Recitation: Shakernejad + the server catalogue.

## Version pins (verified stable, Nov 2026)

AGP 9.5.1 · Gradle 9.6.0 · Kotlin 2.4.21 (built-in) · KSP 2.3.13 · Hilt 2.60.1 · Compose BOM 2026.09.00 · Room 2.8.5 · Media3 1.11.1 · WorkManager 2.12.0 · Navigation 2.10.2 · Lifecycle 2.11.0 · Activity 1.13.0 · DataStore 1.3.0 · Ktor 3.6.1 · kotlinx-serialization 1.13.0 · coroutines 1.11.0. Bump only with a stated reason; check AGP compatibility first (KSP ≥ 2.3.6, Hilt ≥ 2.59.2 for AGP 9).

## Documentation & plan discipline

Sector docs live in `docs/`: `summary.md` (orientation, stack, build quirks), **`DESIGN.md` (the UI/UX
contract — read before any UI work)**, `plans/01-*.md` (roadmap **and** progress record),
`prompts/01-*.md` (the original user brief — the "why"). Read `docs/summary.md` first when picking up
work, then `docs/DESIGN.md` before touching the UI.

**⚠️ Update the plan file after EVERY small task** — tick the box and append a progress-log entry. Not
at the end of a phase or session; after each small task. Precedence: **code > plan > AGENTS.md > docs**;
where a doc and the code disagree, the code is right and the doc is a bug.

## Done criteria

A change is done when `./gradlew assembleDebug` passes, unit tests for touched pure logic pass, and (for UI) it has been looked at on a device/emulator in both themes and both locales.