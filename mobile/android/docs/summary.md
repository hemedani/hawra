# Hawraa Android — Summary

> **Sector:** `mobile/android/` · **App:** Hawraa (حوراء), package `ir.hawraa.quran`
> **Read this first** when picking up mobile work with any agent. Then read
> [`../AGENTS.md`](../AGENTS.md) (rules), [`DESIGN.md`](DESIGN.md) (**the UI/UX contract — before any
> UI work**), [`plans/01-buildable-skeleton.md`](plans/01-buildable-skeleton.md) (what to do next), and
> [`prompts/01-initial-scaffold.md`](prompts/01-initial-scaffold.md) (why).
>
> **Plan discipline:** the plan file is a living record. **Update it after every small task** —
> tick the box, append a progress-log entry.

---

## 1. What this app is

An **Android-only, native Kotlin + Jetpack Compose** Quran app. No Flutter, no React Native, no
WebView UI. Two pillars: **exceptional readability** and **complete per-user activity tracking**.
Offline-first: the Quran text/translation/audio live on the device; reading activity is recorded
locally and synced to the Lesan backend in the background.

Development is **incremental over weeks**, with frequent testing on the owner's physical device.
Cross-cutting infrastructure (i18n fa-RTL/en-LTR, light/dark theming, offline-first sync) is wired
from the first scaffold, not retrofitted.

## 2. Current status (Phases 1–9 + plans 04–10 + Settings redesign complete)

**The whole mushaf (604 pages / 6236 verses / 114 surahs) is readable, recitable, tracked and synced.** Uthmani text with
independently colorable letters and diacritics, **silent letters muted**, Ansarian translation,
**one continuous scroll (no pagination)**, licensed ayah markers, **per-pane selection** (the verse and
each translation hold independent state), **verse-by-verse recitation with follow-along highlighting
and listening sessions**, a pure reading-session state machine feeding Room and the Lesan backend,
real History with streaks, a designed landing page, and an in-app language switcher.

The UI was rebuilt on a **glass design language** (`docs/DESIGN.md`): an ambient canvas, floating
translucent panes, one **dock** that is a mini-player + navigation in a single panel (it collapses to
nav-only when nothing is playing), and a **floating action box over the selection** instead of the old
full-width transport bar.

**Phase 5 added the recitation recipe language and offline audio.** Presets are recipes applied to
any range ("verse twice → translation → verse"), stored in the backend so they follow the reader
across devices, with a per-preset coverage ledger and one history row per sitting rather than per
button press. Recitation can now be **downloaded** — verse by verse, surah by surah or juz by juz —
from a server-built manifest, kept in `filesDir`, resumed after an interruption, and played from disk
whenever the reader chooses a reciter they have downloaded.

**Phase 6, part 1 added the account gate.** The app no longer runs anonymously: on first launch it
asks for an email and a password, and nothing is written until someone is signed in — history
recorded before sign-in belongs to nobody. Everything *after* the gate stays offline-first: the
session is cached, the app opens with no connection, and only an answer from the server can sign a
reader out. `DeviceRegistrar` (anonymous device registration) is gone.

**Phase 6, part 2 rebuilt the gate and made juz-granular recitation real.** The gate is now a
designed screen — a drawn eight-point khatam, the wordmark, and one glass pane of hand-built fields
whose labels sit *above* the box, with **two password fields each carrying its own eye** and a local
mismatch check before anything reaches the wire. Juz-granular recitation became real: the backend
mirrors such an edition (`/uploads/recitation/…`) and the app **auto-downloads on play** — a juz
reciter queues one file per juz rather than pretending a 70-minute track is a verse queue, and the
dock says `جزء N` instead of an ayah number. (That edition was Shakernejad's until 2026-11-16, when
his verse-by-verse source was found; the branch stayed, the voice did not.) Downloads became a
**management** screen: four scopes
(page / surah / juz / ayah), two page sliders with a "first five pages" chip, a live ayah count and
size estimate, and holdings grouped per edition with a coverage bar, per-scope retry and delete.

Verified: `assembleDebug` green, **296/296 unit tests**, plus JVM screenshots of Home, Reader
(incl. recitation, both selection cases, the shell with the dock in light/dark/idle), History,
Settings, Downloads (incl. a juz-granularity edition), Presets, the auth gate in both themes and both
locales, and the dock for a juz track (`app/build/screenshots/`).

**Plan 10 (2026-12-03) made multiple translations the default.** Two **built-in presets** — **تک‌ترجمه**
(verse → Ansarian) and **دون‌ترجمه** (verse → Ansarian → Maleki) — are seeded with stable ids
(`builtin.single`/`builtin.dual`) and the **dual is the default active layout**, so a fresh reader sees
two translations at once; the reader, the layout sheet and the presets screen are all driven by the one
stored layout-preset id (plan 03 D36), so they cannot drift. **Round 16** widened the seed to **three**
— `dual` (automatic, Shakernejad → Ansarian → Maleki), `manual` (the same voice and the same two panes,
recited by the reader) and `single` — and both Shakernejad presets now pin `reciterKey`, so the shipped
presets and the catalogue default cannot drift either. **Maleki** (ترجمهٔ خواندنی ملکی) is wired
as a second **bundled** translation via the **drop-file contract** (`tools/content/fa.maleki.txt`) — it
is not on Tanzil and the project never scrapes scripture, so the licensed text arrives by hand and the
builder bakes it in; until then the base bundles Ansarian and the dual degrades to it (never an empty
pane). The **Presets editor** now lists every translation (bundled, installed, and downloadable packs)
and lets the reader **fetch a translation's text inline**. The **Downloads MEDIA tab** is regrouped into
**one card per translation with separate text and audio actions**. Spoken-translation (**guya**) audio
now **auto-caches on playback** (new `MediaAutoCache`, mirroring `AudioAutoCache`) and plays from disk,
closing the D27c gap; manual download stays. Verified: `assembleDebug testDebugUnitTest --no-build-cache`
green, **660/660**, zero Kotlin warnings; new `BuiltInPresetsTest`/`DownloadsGroupingTest`/`PresetSeedTest`
and the re-rendered `downloads-media-*` captures. **Outstanding (owner):** drop `tools/content/fa.maleki.txt`
+ rebuild so Maleki is bundled on install, then the on-device pass.

**The Settings redesign made Settings the single tuning surface.** The redundant translation switch
is gone: a preset arrangement decides which panes print, and an «Automatic» default-translation
chip is the fallback when an arrangement does not name one. Reading has a font-size slider, a live
mushaf preview and a horizontal face gallery that shows all six faces with real Quran samples. Theme
and language share one card; default translation and default reciter share another; every section
is icon-led. Presets get their own container showing the three most recent (mode mark, name,
default badge, description) plus an in-place **add** action and a link to a **dedicated presets
page**, which owns the full list and opens the editor as a `GlassSheet`. A **Guide** entry leads the
page: its first
topic is a complete Arabic/English/Persian reference to Quranic symbols, with real split-font glyph
previews, surah:ayah examples, the colour key and practice steps; the other topics open honest
*Coming Soon* pages. The guide has **no** switcher: it reads the app locale (`fa`/`en`/`ar`), so
one language controls the whole surface. Arabic is a first-class locale with a complete
`values-ar/strings.xml`. Verified: `assembleDebug testDebugUnitTest --no-daemon` green, **875/875**
tests, zero failures/errors/skips, including the gate that pins the *absence* of a letter-weight
control.

Not yet: a **Persian tafsir** bundle (the editor offers tafsir steps only once a tafsir layer exists).
Server-side history restore is done — `PresetSync.pullHistory` calls `getMyPresetHistory` on every
immediate sync, including each History open. Background playback is done (plan 22):
a `mediaPlayback` foreground `MediaSessionService` keeps the auto preset sounding with the screen off
and supplies lock-screen/headset controls.

**Plan 04 (2026-11-30) moved all audio behind our own origin.** Ten verse-by-verse voices in the
bundled catalogue (Shakernejad default, Parhizgar, Jafarpour, Motaz, Minshawi, Husary, Abdulbasit,
AlMuiqly, Al-Ghamidi, Al-Afasy), four spoken translations (Ansarian, Fooladvand, Maleki, Makarem)
resolved from `mediaEdition.mirrorTemplate`, and one placeholder-free `AyahUrl` filling the URL
templates on both paths. Shakernejad is **per-ayah** — the old juz-only caveat is gone, and the
`shakernejad-juz` entry was deleted with its retired edition. `ReciterGranularity.JUZ` and
`RecitationQueue.buildJuz` remain: they are the honest branch for any future whole-juz source.

**Plan 05 (same day) grew the voice list to 31** from the Inoor / CRCIS archive: Sudais, Shuraym,
Al-Hudhayfi, Al-Misbahi, Al-Ossi, Faqih Al-Yemeni, Dabbagh, Shatiri, Shahhat, Ayyoub, Matroud, Jibreel,
Emam Jomeh, Saeidian, Dosari, Al-Banna, Raziei, Mustafa Ismail, Mansouri, Sweid, Foroughi — on top of
plan 04's ten. The asset is **generated from the backend's default edition per reciter** rather than
typed, and two new recitation styles (`tahqig`, `tahdir`) flow through with **no Kotlin change**:
`Reciter.style` is a string the client only compares. Five more spoken translations (Haddad Adel,
Riaei/Razavi, Pickthall EN, Turkish Chilik, and Qaderpanah's Makarem) arrive through
`mediaEdition.mirrorTemplate`, also with no client change.

**Plan 06 (same day) made the backend optional rather than mandatory.** Every voice now carries an
ordered origin chain — our mirror, then its own archive (Inoor or KetabMobin), then its cross-archive
partner — and `Media3RecitationEngine` falls through it per verse when a load fails (`ERROR_CODE_IO*`
only, restarting the verse at zero, remembering the winner until the queue or the voice changes).
Downloads plan themselves offline through `LocalManifestFactory` when the server's manifest call fails,
pinned to the backend by a generated vector fixture. The dock and player name the backup archive in the
subtitle **only** when a fallback actually served audio — verified by a 41-row pixel diff, not by eye.
Still not covered: a cold start with no server has no *media* catalogue at all (in-memory only), so a
translation step falls back to TTS.

**Plan 07 (2026-11-30) turned Downloads into an audio asset manager.** The screen no longer offers
`ترجمه`/`تفسیر` at all (AD17) — this is an audio Quran, and guya stays wired only for preset playback.
It is now two tabs chosen with `GlassSegments`: **کتابخانه** (a storage card, then one card per edition
with a coverage bar, per-span rows, per-span delete and delete-all) and **قاری‌ها** (searchable,
region-filtered reciter rows with a stable ordinal and an RTL-correct coverage bar). A voice opens a
sheet that picks a **style**, not an edition row (AD19), and a **span** on a numbered chip grid —
first tap sets, second extends, each cell carrying its own coverage. The unit
(`کل قرآن · سوره · جزء · صفحه`) only *describes* a run of verses; every verified edition is `ayah`
granularity, so the old juz-collapse branch was unreachable code that also described the product
wrongly (AD20). Hizb is deferred with a reason, not dropped: there is no verified hizb table (AD21).
The grid is capped (`DownloadsGeometry.spanAreaMax`) and scrolls on its own so the estimate and the
action never leave the sheet, and its bottom edge fades instead of slicing a row. Coverage is derived
from `done` rows (`DownloadDao.observeDoneVerses` + `VerseCoverage`), so no Room column was added.
Two controls were replaced rather than restyled: the storage card's fake 100% bar (it read as
"storage full" and its only honest number was library completeness, already drawn below) and
`LinearProgressIndicator` (fills from the left in every direction, which in Persian reads as a divider
with a stray tick) for `CoverageBar`.

**Phase 9 round 6 (owner review)** put a **command line on top of the atlas** (D55). The field
understands what a reader already knows: `115` is page 115, «نجم ۱۲» / `najm 12` / `An-Najm 12` /
`53:12` / `53 12` is an-Najm 12, «کهف» is the surah, «صفحه ۴۰» · «جزء ۵» · «حزب ۳۰» name their own
scale, and a bare «آیه ۵» belongs to the surah under the needle. A **bare number is a page that
offers its other readings** — «صفحۀ ۵» · «جزء ۵» · «حزب ۵» · «سورۀ مائده», only those in range — so
«۵» never gets guessed at silently; the pills are the menu, and the previewed one is marked. Names
match across languages, articles, hyphens, ZWNJ, digit systems and one typo (fold, then exact →
prefix → containment → edit distance, ties to the earlier surah). Field and map are **one position
seen twice**: a keystroke moves the needle and the ayah ribbon, a drag clears the text, and an
unreadable query leaves the needle where it was and dims the action. Under the field, one line that
never lies — the rule plus three tappable examples when empty, «کهف ۱۲ · صفحۀ ۲۹۳» when understood,
the question when ambiguous, «کهف فقط ۱۱۰ آیه دارد» when impossible. Verified:
`assembleDebug testDebugUnitTest` green, including `MoveQueryTest` (29 cases: parsing + state sync)
and four new captures (ambiguous, resolved in fa, resolved in en/dark, and the error state).

**Phase 9 round 5 (owner review)** closed four items. (1) The `‖` between pages is gone: a boundary
is now a **`BoundaryText(from, to, context)`** and the crossing is **drawn** — `pageTurn()`, a
hairline shaft with a rounded chevron head, pointing the way the reader reads — with the whole rule
pinned RTL so the arrow can never point backwards in the `en` locale (D52). (2) The **Home-dock bug**
was a saved-state handshake, not a navigation bug: `popUpTo(start){saveState}` files the popped stack
under the `popUpTo` *destination*, so the next Home tap restored the reader on top of Home — hence
"sometimes". `navigateTopLevel` now pops unsaved and pushes once; six Robolectric tests assert the
whole back stack, not just the top route. (3) The selection action box is a real **`FrostedSurface`**
and the reader mounts it in `ScreenFrame`'s new `overlay` slot, outside the body, because a frosted
pane descending from the backdrop source samples a copy of the page containing itself (D53).
(4) **Quick move** (D54): a `quickMove` header bubble opens the **atlas** — 114 surahs, 30 juz and
60 hizb drawn at their true boundary proportions from a new `MushafAtlas` index, a page ruler with a
diamond-pinned needle, a scoped ayah ribbon, four live coordinates and a button naming the
destination page. Verified: `assembleDebug testDebugUnitTest` green (including `MushafAtlasTest`,
`DockNavigationTest` and the quick-move captures in fa/light, en/dark and start-of-book).

**Phase 9 round 4 (owner review)** removed the rail altogether: a layer's name now sits **on the
rule above its own pane**, horizontal, at the rule's end, in the pane's own padding — so it lines up
with the text it names — and loses its kind word («ترجمه انصاریان» → «انصاریان»). The Phosphor pack
was deleted for four **drawn** marks (`ReaderMarks.kt`: book, book-and-lamp, voice, qalam; retired in round 8 with the glyphs, D68), and the
page's ornament was recast in the Iranian idiom: the surah heading is a **tazhib cartouche** with
the tint filling the cartouche path (not a band), the boundary rule a **pointed cartouche** on a
double hairline, and a fixed double **jadval** `PageFrame` frames the scroll, fading into the header
and the dock. All motifs now live in `ui/quran/Ornament.kt` (D49–D51). Verified:
`testDebugUnitTest` green, captures inspected in both themes and the `en` locale.

**Phase 9 round 3 (owner review)** made the rails visible everywhere: the shown translation gets
its Phosphor strip in the **default** arrangement too (`defaultRail`), icons grew to 20 dp, and
the rotated label was fixed (`requiredSize` — the narrow slot had been clipping it to a sliver).
Boundary separators were rebuilt around **full Estedad labels centred on the line** inside a
simple double-rule Iranian cartouche («صفحۀ ۱ ‖ صفحۀ ۲ · جزء ۱ · حزب ۱»; juz/hizb carry
end ◆ start in one separator), and the verse divider became wide with a **khatam at the start and
a boteh (paisley) at the end** — motifs as Row members so RTL mirrors them. The Uthmani-numeral
rosette (`toArabicIndicDigits`) was retired with its last use (D46–D48). Verified: `clean
assembleDebug testDebugUnitTest` zero warnings, **477/477**, furniture captures light + dark.

**Phase 9 round 2 (owner review)** trimmed the reader header to the single `layout` bubble (D42),
moved the ayah number **inside the shamsa with the pair on the left in both locales** (D44),
replaced the Material rail glyphs with **Phosphor duotone** (MIT, D43) and gathered the rails into
the left gutter **under the number**, and recast all demarcation as **Iranian-style separators**
(D45): slim centred khatam dividers between verse/translation/commentary, and full-width framed
boundary separators (page numeral in Uthmani script inside the cartouche; a juz/hizb boundary is
one separator carrying end ◆ start).

**Phase 9 answered prompt 03.** The app in English no longer drags the mushaf into LTR: the whole
verse block composes RTL (D34) — ayah number at the right in **Estedad** (D33, which superseded
Vazirmatn as the Persian face), the Rub el Hizb symbol at the left, Persian panes right-to-left —
while chrome follows the locale. The reader is **full-bleed** (D35): the opaque page fills the
screen and scrolls under the frosted header. The content asset is **v2** (D38): three Tanzil
Persian translations (`fa.ansarian`, `fa.fooladvand`, `fa.khorramshahi`) plus `ar.muyassar` tafsir
and a `layers` registry, with a drop-file hook for an owner-supplied Persian tafsir. A preset is
now also a **page layout** (D36): its ordered steps arrange the verse block (each spoken layer
with a vertical name rail + audio/text icons, D40) and *are* the play recipe — tapping a verse and
pressing play runs that layout (D41). Preset steps carry explicit voices (D37): per-step reciter,
per-step guya edition, and pauses sized to the verse's own tartil (measured at play time). The
scroll is **demarcated** (D39): page rosettes in Uthmani-script numerals, hizb/rub'/juz bands, and
a dynamic page · juz · hizb header. Verified: `clean assembleDebug` zero warnings, **474/474
unit tests**, new captures `reader-en-rtl-content`, `reader-layout-rails(-dark)`; backend
`presetStep` extension passes `deno check/lint/fmt`.

**Phase 7 made recitation actually play, and Phase 8 shaped its range.** Three defects had made
every verse silent — `setQueue` never called `prepare()` (Media3 1.11.1 reports BUFFERING then stalls),
the downloads catalogue asked `reciter/gets` with no `get` projection so the server returned reciters
**without their editions** (dead pickers), and downloaded `file://` verses were fed to the HTTP loader
(`ERROR_CODE_IO_UNSPECIFIED`) until a `SchemeRoutingDataSourceFactory` sent them to `FileDataSource`.
With playback real, **D31** made a plain play a *run* — the starting ayah through the **end of its
surah**, across pages; the scroll no longer re-queues the audio and the auto-cache extends a page at a
time as the run crosses into it. **D32** made a selection mean something — but the owner retired that
multi-select model in round 8 (**D73**): a selection is now **single** (one verse or one layer), and
the floating box lists every saved **preset**; tapping one plays *that preset's recipe from the
selected verse* (recitation and/or spoken layers, with the preset's own sitting/coverage rules). The
ad-hoc "Play selection" recipe, `SelectionPlan` and its actions are gone.
Verified: `clean assembleDebug` zero warnings, **322/322 unit tests**, and on the API-35 emulator —
36 ayahs downloaded and `file://`-played, plain play crossing the page-3/4 boundary, and a two-verse
selection playing exactly those two then stopping. (The spoken-layer selection path is unit-tested;
its on-device sound needs guya audio or a Persian TTS voice.)

| Area | State |
|---|---|
| Gradle (KTS + version catalog + wrapper), AGP 9 built-in Kotlin | ✅ done |
| Compose + Material 3, light/dark theme (working switcher) | ✅ done |
| Design system: glass tokens, geometry ramp, `DESIGN.md` contract | ✅ done |
| App shell: ambient canvas + nav host + dock (mini-player + nav, one panel) | ✅ done |
| i18n fa (default, RTL) + en (LTR), per-app locales | ✅ done |
| Room DB + `ReadingSessionEntity` + DAO + sync state machine | ✅ done |
| Hilt DI, WorkManager sync (account token → batched syncReadingSessions) | ✅ done |
| Navigation: Home / Reader (with start page) / History / Settings | ✅ done |
| Content: pages 1–5 bundled as a versioned asset + builder script | ✅ done |
| Typography: six faces (4 OFL + واضح/واضح ۲), each split into letter/mark/waqf ink layers, three-pass renderer | ✅ done |
| Reader: continuous scroll, surah plates, rosettes, translation, reading settings | ✅ done |
| Per-pane selection: verse and each translation keep independent state (`VerseSelection`) | ✅ done |
| Selection actions: floating box anchored to the selection (`SelectionActionBox`) | ✅ done |
| Dock: now-playing row + nav, collapses when idle, app-scoped `NowPlayingStore` | ✅ done |
| Session tracking: pure state machine, idle clamping, checkpoints, orphan recovery | ✅ done |
| History: totals, day buckets, streaks, per-session rows | ✅ done |
| Home: wordmark, "continue reading", today + streak | ✅ done |
| In-app language switcher (system / فارسی / English, RTL-aware) | ✅ done |
| Recitation: per-ayah streaming + disk cache, recitation sheet, follow-along highlight | ✅ done |
| Listening sessions (`mode="listen"`, reciter + playbackSpeed in the snapshot) | ✅ done |
| Reciter picker (4 verified reciters), speed presets, repeat-ayah | ✅ done |
| Presets: recipe model, per-preset coverage ledger, one row per sitting, LWW sync | ✅ done |
| Preset playback: reciter audio + TTS translation, gaps as real waits, per-cue history | ✅ done |
| Preset manager in Settings: one modal list/editor sheet, keyboard-safe, no pushed preset screens | ✅ done |
| Redesigned Settings: guide entry, theme/language, size + letters-only weight, face gallery, default translation, reciter, downloads | ✅ done |
| Guide: complete Arabic/English/Persian symbols reference with glyph previews and mushaf examples; other topics Coming Soon | ✅ done |
| Offline downloads: manifest-driven queue, resumable fetch, storage accounting, local playback | ✅ done |
| Downloads screen: 4 scopes (page/surah/juz/ayah), page sliders, estimate, grouped holdings | ✅ done |
| Auto-download on play (`AudioAutoCache`), per-scope dedupe, juz reciter → whole-juz scope | ✅ done |
| **Disk-first playback (round 10):** a track carries its voice, the engine re-asks the disk index when it arms and for the verses ahead, a run downloads its first verse before it sounds and prefetches the next three, verse-sized rows jump the download queue, and a provisioner that is waiting may retry a failed fetch | ✅ done |
| **Bounded wait + origin health + file repair (round 11):** the download wait is the caller's budget (1.5 s for the first verse, 0 for prefetch) instead of a fixed 10 s, a host that just failed is skipped for 5 minutes instead of retried per verse, and a `file://` item that fails to parse is deleted and streamed rather than silencing the verse forever; the fetcher refuses HTML bodies so such a file is never created | ✅ done |
| **Instant loading + retry on play (round 12):** the spinner is published on the tap's own frame (before the provision, the queue build or the player), a failed run is `prepare()`d again and its origin verdicts forgotten when the reader presses play, and a download pass starts in-process instead of waiting for WorkManager — with a failed-row check so "already asked" no longer means "never again", and a notice when the verse could not be saved | ✅ done |
| **Verse seal = translation seal (round 13):** the pause before the spinner was that `buffering` had nowhere to render — `publishNowPlaying` publishes nothing without `playingVerse` and a seal is only "active" when `playingElement` matches, so `showLoading` now claims the element synchronously on the tap frame; a claim is withdrawn when the run has nothing to play (no voice, empty queue); the `sounding` guard now only applies to gestures that name no verse. The `Toast` is replaced by `AudioNoticeBanner` / `AudioNoticeHost` — a frosted card at the **top** of the screen, Estedad, accent disc, 4 s drain (§9.8 of `DESIGN.md`) | ✅ done |
| Juz-granular playback: `buildJuz`, `playingJuz`, juz dock row, no verse progress writes | ✅ done |
| Playback fix: explicit `prepare()`, `get` projection on `reciter/gets`, `file://` scheme routing | ✅ done |
| Surah-wide plain play (D31): queue to end of surah across pages, no scroll re-queue, cache-on-cross | ✅ done |
| Single selection + preset chooser (D73): one verse/layer, floating box plays a saved preset from it | ✅ done |
| Dead-transport fix: engine re-arms after `release()`, preset `isPlaying` follows the real player | ✅ done |
| Accounts: register / sign in screen, forced gate, offline-first session cache | ✅ done |
| Gate UI: drawn khatam, `GlassField`, confirm password + eye reveal, tinted error strip | ✅ done |
| Auth wire + repository: `AuthApi`/`LesanAuthApi`, `AuthRepository`, `AuthState` | ✅ done |
| **Phase 9 (plan 03):** Estedad face, always-RTL verse block, full-bleed reader under the header, content v2 (3 translations + tafsir registry), layout presets with vertical rails, preset v2 (per-step voices, pinned audio, verse-sized pauses), page/hizb/juz demarcation + dynamic header | ✅ done |
| **Phase 9 round 2:** header = layout bubble only; number inside the shamsa, both left; Phosphor duotone rails in a left gutter under the number; Iranian separators (centred khatam divider + full-width framed boundary) | ✅ done |
| **Phase 9 round 3:** rails (20 dp, un-clipped vertical names) in the default arrangement too; Estedad full-detail boundary labels centred on the line in a diamond-knot cartouche; wide khatam↔boteh verse dividers | ✅ done |
| **Phase 9 round 4:** rail retired — layer names horizontal on the rule above their pane (aligned, kind word stripped); custom drawn mark set replaces Phosphor; tazhib surah cartouche, pointed boundary cartouche, fixed double-jadval page frame | ✅ done |
| **Plan 10:** two built-in presets (single/dual, stable ids) with the **dual default-active**; Maleki bundled via the drop-file contract; presets editor downloads a translation's text inline; Downloads MEDIA = one card per translation (text + audio separate); guya auto-cache on playback (closes D27c) | ✅ done (owner: drop `fa.maleki.txt` + on-device) |
| **Plan 18 — the verse frame takes the top of the player:** no chrome header on a verse run, the frame's own bar carries `zen` + `close` at start and the surah beside its ayah marker at end, zen mode's way back lives inside that bar as the collapse chevron and scrolls its own verse, the sounding layer's name is in the accent, and one quiet line says «پایان صفحۀ N» where the page ends | ✅ done |
| **Plan 19 — the player's motion, made seamless:** the loader is a `SwimmerLoader` (a glider with a twin wake circling a current, the `WaveSweep` fish at 64 dp) that fades in through an `AnimatedContent` instead of a Material arc appearing in one frame; the verse/translation glitch is fixed by giving the card **one** height owner (`animateContentSize`) and reducing the text swap to a pure crossfade (supersedes D86); the status spinner becomes an inline wave; the **Zen-open is re-architected** (D105) so the card height is one explicit animated value with `weight` reserving the slot (scrubber pinned, never pushed off-screen) and the chrome/card fades matched to one 420 ms swell | ✅ done (owner: on-device) |
| **Plan 16 D90 — `zen` redrawn:** the sun is 230° of a true circle sunk into the horizon with one ripple under it; the first mark was a bare `quadTo`, which is a parabola and read as a hill | ✅ done |
| **Plan 20 — two kinds of pattern, and a history that remembers its sound:** a preset has a **stored** mode (automatic recipe / manual session — never inferred from an empty step list), the manual pattern is a name + description, and every history row keeps a **snapshot** of the pattern, mode, reciter, speed and the sound it was heard in (bed + level, volume, enhancer curve) so a resume restores the session and lands on the **verse**; history is **segmented by pattern** (only patterns with rows), with a fact-labelled detail sheet and a drawn `recite` mark beside `presetAuto` | ✅ done (owner: on-device; backend: plan 05 only) |
| **Plan 20 round 12 — the ruler (D120):** the manual session owns a sitting, not a run, so a play tap no longer tears it down; the round seal became a **glass tab** (`FrostedSurface`) at the physical right edge with a **close** button beside it and a **1 px rule** in page ink running to the middle of the screen — the verse the rule crosses is what a tap marks | ✅ done |
| **Plan 20 round 13 — history is only patterns (D121):** browsing no longer writes history at all (the reading ledger is one session per visit and feeds home's stats only), an automatic row needs its **whole cycle** (`finish(completed = false)` deletes the sitting), a manual row needs **one full verse behind the rule** (the mark is refused otherwise and the bar stays), a successful mark **ends the session** so the bar leaves after its "saved" stamp, and "continue" carries the **pattern** in the route so it starts playing (automatic) or opens the bar (manual) | ✅ done (owner: on-device) |
| **Plan 20 round 14 — named teardowns, and a box that closes on the answer (D122/D123):** `PresetSittingRepository.finish` now **requires** the row's `clientId` (no "close whatever is open"), which removes the race behind the bar vanishing once without a tap and filing no history; `onExitPreset` no longer touches a manual session at all, and `closeOpenSittings()` replaces a pattern by name. The selection box **dismisses itself** on any preset tap and leads with a **close** bubble instead of trailing a **download** one | ✅ done (owner: on-device) |
| **Plan 20 round 15 — a manual pattern is an arrangement + a voice (D124):** both modes now share the same components — an ordered set of translation/tafsir panes and a pinned reciter — and differ only in behaviour. The manual editor edits the panes (order arrows, layer chips, no repeat/gap/silence/ayah); the voice row is new for **both** modes. Opening a manual session applies its arrangement as the page layout and its voice as the selected voice, and records it on the sitting; the layout sheet lists manual patterns that arrange something | ✅ done (owner: on-device; backend: plan 06 only) |
| **Plan 20 round 16 — the install defaults (D125):** a fresh install opens **dark**, on the **jungle** bed (`forest`, «جنگل») at **25 %** — previously the generated `room` tone at level **0**, i.e. a default nobody could hear — with **Ansarian + Maleki** on the page and **Shakernejad** as the voice. The seed set is three Persian presets: an automatic Shakernejad → Ansarian → Maleki (the default and the default layout), a **manual** one with the same voice and panes, and the single-translation one. Three of the four defaults were already true and are now **pinned by a test** (`a_fresh_install_opens_on_the_owner_defaults`) | ✅ done (owner: on-device) |
| **Round 17 — "Shakernejad is juz-only" is gone from the project:** the claim had been stale since 2026-11-16 (Inoor publishes him verse by verse as `shakernejad-murattal-ayah-1014`), but it survived in five code comments and three test fixtures that used *him* as the juz example. Those now use a synthetic `juz-only`/`minshawi` voice, `PresetVoiceTest` gained the positive case (a pinned per-ayah default **is** honoured), and the backend docs (`plan 01` D14 + the probe paragraph, `AGENTS.md`'s mirror ledger and command example) were corrected. **No shipped voice is juz-granular**; the juz *format* stays supported for future sources | ✅ done |
| **Plan 21 — the ayah opens on a rule (D127, placement set above by D128):** the verse-number marker and its play seal left the vertical end-gutter column (which stole width from a long ayah and floated at the text's mid-height) and now sit **horizontally at the end of a new `AyahRule` above the Arabic** — khatam · hairline · `MahiMark` · play seal · boteh, the same furniture a translation's `VerseDivider` carries above its pane, so the Arabic pane spans the **full frame width** and every ayah opens with a rule exactly like each layer does. The rule lives inside the verse frame (the frame still wraps scripture + number as one unit, D58-rev), reuses `layerRuleHeight` for the seal's touch target, keeps the number at the block's end edge (physically left) in both locales, and mints no new colour/font/motif; the dead `ornamentGap`/`playSealGap` tokens were removed and the stale gutter text in `AGENTS.md` (which also predated D49's layer rails) corrected. Verified: `clean assembleDebug testDebugUnitTest --no-build-cache` green, **848/848**, zero Kotlin warnings; new `reader-ayah-rule(-dark)` captures | ✅ done (owner: on-device) |
| **Plan 22 — background auto-preset audio and history on pause:** `ON_STOP` no longer pauses the recitation; a foreground `MediaSessionService` owns the notification and lock-screen/headset controls while the engine keeps the player and its disk-first/fail-over logic. A sustained pause (manual, unplug, permanent focus loss) after at least one completed ayah recipe files a history row; brief focus ducks do not. A resumed run opens a new sitting without restarting the paused verse, and orphan recovery files a completed cycle after process death | ✅ done (owner: on-device) |
| **Plan 24 — the support ask:** a periodic banner shown **once every three days**, hung **directly below the header** by `ScreenFrame` so it is visible on **every** screen, themed to match the header (`FrostedSurface`, the header's margin/radius) the way the mini-player hangs off the dock. One persisted epoch stamp (`support_toast_last_shown`) is the whole cadence — stamped on *appearance*, not dismiss (D1). Close bubble dismisses for the process; tapping the card opens `http://lamahat.ir/support`. Enter/exit animate (expand + slide from behind the header on `OceanSwellEasing`), gated by `useMotionEnabled()`. Text localised fa/en/ar key-for-key. Shell owns the decision once via `SupportToastStore` (@Singleton); `ScreenFrame` only observes. **Owner follow-ups (same day):** the card now **slides out from beneath the header** (`clipToBounds` at the capsule bottom) with **square top corners**; the URL renders as a **distinct clickable link** (`LinkAnnotation.Clickable` + `TextLinkStyles` accent/underline/semi-bold) via shared `SupportMessageText`, and the card is no longer broadly clickable; a **persistent `SupportCard`** (same link + a filled `PrimaryButton`) sits at the end of Settings; and a **debug-only 5-minute cadence** (`BuildConfig.DEBUG`) made the ask easy to trigger while developing — **later reverted (D12): the cadence is three days in every build again**. **Then:** the header is now drawn **in front of** the ask (`ScreenFrame` mounts it before the header) with the ask **tucked under** it — reveal line raised by `radius.xl`, banner top padding `radius.xl` so its flat corners hide behind the capsule while the first text line clears it — copy updated to «این اپ با کمک شما زنده میمونه، کمکمون کنید:» / "This app stays alive thanks to you—please help us:", and a `SupportToastScreenshotTest` (light/dark × fa/en) proves it. Verified: `assembleDebug testDebugUnitTest --no-build-cache` green, zero **new** Kotlin warnings (the lone `Icon.kt` `HelpOutline` deprecation predates this change and has no `AutoMirrored` variant to switch to) | ✅ done (owner: on-device) |
| **Plan 25 — install defaults:** the owner's list — dark theme, forest («جنگل») ambient bed at 25, Shakernejad as the recitation (no pinned reciter → catalogue `defaultReciter`), Ansarian as the default Persian translation (dual default layout), and the auto `dual` + `manual` presets (`Shakernejad → Ansarian → Maleki`) — was **already** the round-16 default; the only change is the **mushaf face**: `QuranFace.DEFAULT = VAZEH` and the enum reordered so واضح leads the Settings gallery (keys unchanged). The `a_fresh_install_opens_on_the_owner_defaults` test now pins the face too | ✅ done (owner: on-device; clear app data to see the new default) |
| **Player & mini-player audit:** tapping the **surah name** in the reader header opens quick move straight on the `SURAHS` tab (`GlassHeader.onTitleClick` + `QuickMoveSheet(initialTab)`, the bubble still opens `MAP`); the full-screen player's controls were audited and fixed — `WaveSlider` reads the live value/callbacks and compares against its own last emit, so taps and drags (volume, ambient, enhancer gains) always land and can return to the starting value, while a vertical swipe is left to the scrolling body; preset exit clears the stale cue/playing flags and the next plain play starts a fresh queue; next/previous keep the paused state; speed and repeat read/write the reader's state (`PresetPlayer.updateSpeed` follows); seeking works inside a preset cue; play-until records `playUntilScope` so the active chip is marked in the player and the dock chooser; the download chip targets the playing verse's page; the enhancer chip probes before its sheet opens; the stray pointer-lift that ended a pull on every tap is gone; mini-player callbacks are gated while the row collapses and play-until is disabled for juz runs. `PlayerControlsTest`, `WaveSliderTest`, `QuickMoveTabTest`, `HeaderTitleClickTest` and new dock assertions pin every button | ✅ done (owner: on-device) |
| **Guest support ask + page-boundary quick move:** the support ask is now evaluated for **every reader who enters the shell** — the old `if (authState is AuthState.SignedIn)` guard in `HawraaShell` kept guests from ever evaluating the cadence; it is gone and the store's once-per-process flag still makes navigation a no-op. D1's single stamp is unchanged: written when the ask appears, dismissing hides it for the process, and the next launch ≥3 days after that appearance shows it again (`SupportToastStoreTest`; `AuthGateLaunchTest.a_guest_entering_the_app_sees_the_support_ask_under_the_header`). Tapping a **page boundary** separator in the reader opens quick-move straight on the `PAGES` tab (`BoundarySeparator(onClick)` + `ReaderContent`'s `MarkerItem` branch; juz/hizb/rub' boundaries stay ornament; `ReaderPageBoundaryTest`) | ✅ done (owner: on-device) |
| **User bubble on History & Settings headers + user-first preset order:** the **person** bubble that opens the user page (`Routes.USER`) is now in the History and Settings headers too, matching Home (`HistoryContent`/`SettingsContent` gained `onUser`, wired in `HawraaNavHost`; `UserHeaderActionTest`). Every preset list now shows the **reader's own presets first, then the shipped built-ins** (`خودکار`, `دستی`): the rule lives once in `PresetOrder.userFirst` (user-created before built-ins; default first, then newest edit within each group) and is applied at `PresetRepository`, so the presets page, Home's pattern cards, Settings' recent rows and every reader/player picker (selection box, layout sheet, player chips, dock chooser) share one order. `PresetOrderTest` + `PresetSeedTest.the_presets_flow_lists_the_readers_own_preset_before_the_built_ins` pin it | ✅ done (owner: on-device) |
| **The Voyage (سیاحت‌نامه) — activity statistics inside History (DESIGN.md §10.3.1):** a pushed page (`Routes.HISTORY_STATS`) opened from the History header's **insights** bubble or by tapping the summary card. `HistoryStatsViewModel` derives a pure `ReadingVoyage` (`domain/activity/ReadingVoyage.kt`, `ReadingVoyageCalculator`) from the same pattern sittings the History list draws — nothing stored, "today" from the injected `Clock`, history sittings only (footnoted). Five hand-drawn `Canvas` instruments over `StatsGeometry` tokens: the 12-week **tide** (tap/drag selects a day; readout with date/time/seal), the **mushaf ring** (114 true-scale surah rays, session arcs, juz ticks, gold dot for manual surahs), the 24-hour **clock rose** (petals + peak tip + day-part bars), the **pearl strand** (one pearl per sitting, sqrt-sized, gold for manual), and the **rivers** streamgraph of pattern shares + reciter/speed/ambience tiles; hero card with coverage ring, facts and empty-state card. Gold `mark` always means the reader's seal; coverage is a union; RTL mirrors the tide and strand. `ReadingVoyageTest` (12), `HistoryStatsTest` (6) and `HistoryStatsScreenshotTest` (14 captures: fa/en/ar light, fa/en dark, per-plate, empty) pin it | ✅ done (owner: on-device) |
| **Presets' statistics page — «آمار تلاوت» (DESIGN.md §10.6.1):** a labelled soft-accent **Statistics** pill (`presets_stats_open`) beside the "new preset" pill on the presets page opens a pushed page (`Routes.PRESET_STATS = "presets/stats"`). `PresetStatsViewModel` combines every preset (archived included), the whole per-ayah ledger (`PresetProgressDao.observeAll` / `PresetProgressRepository.observeLedger`) and the bundled content, and runs the pure `domain/preset/PresetStatistics.kt` (`PresetStatisticsCalculator`) — nothing stored; the whole-Quran total is a union while passes sum across presets. Five plates over `PresetStatsGeometry`: hero (covered-verses numeral + coverage ring + surah/juz/time tiles), the **recitation ring** (`RecitationRing`: 6,236 radial ticks, 1:1 at 12 o'clock clockwise, height + alpha = repeat tier once/twice/3×/4×+, 30 juz ticks inside, legend, covered/repeated/most-repeated facts, five most-recited surahs), **returns** (four repeat-tier bars, extra passes, khatms), the **thirty-juz grid** (fill = coverage, border = complete, dot = repeated), and **preset shares** (bar + percent · verses, archived badge). Empty/loading states, a11y descriptions on every chart and tile, fa/en/ar strings key-for-key. **Two scopes:** the same route also serves the **single-preset** page opened from a History record (`Routes.presetStats(id)` = `presets/stats?preset=<id>`, `PresetStatsViewModel` reads `SavedStateHandle`): `HistoryDetailSheet` shows a full-width `StatsPill` (`history_detail_stats`, shared with the presets page's `presets_stats_open`) above its resume row on **every** record — automatic, manual, and preset-less (a null id opens the all-presets page). Manual presets never write the ledger, so a scoped preset with no ledger rows is folded from its completed sittings (`PresetStatisticsCalculator.fromSittings`: each sitting is one pass over its `from…to` range, `activeSec` spread over the range, merged into one row per ayah; abandoned/backwards ignored; deleted preset named from the newest sitting snapshot, archived), with `preset_stats_manual_note` under the last plate and `preset_stats_empty_manual_body` for an empty manual scope. Scoped, the fold is `PresetStatisticsCalculator.forPreset`, the overline becomes «آمار این الگو» / "Preset statistics", the hero adds the preset's name/archived badge and its journey span (`preset_stats_journey`), the presets' share plate is dropped, and two personal instruments take its place: **most returned verses** (`preset_stats_echoes`: up to 8 `topRepeated` verses, a bead per recitation capped at 8 with a `+n` tail, tier brightness, count in accent) and the **surah skyline** (`SurahConstellation`: 114 bars in mushaf order, height = coverage, brightness = highest tier, mirrored in RTL; completed-surah count below). `PresetStatisticsTest` (22 pure cases), `PresetStatsTest` (14 UI cases incl. the scoped and manual pages and the History pill) and `PresetStatsScreenshotTest` (25 captures) pin it | ✅ done (owner: on-device) |
| **Plan 29 — offline Quran search engine (DESIGN.md §10.14):** a pure-Kotlin engine under `domain/search/` (Arabic normalizer with four profiles and original-offset spans; tokenizer; query parser/AST for AND/OR/NOT/parentheses/phrases/wildcards/proximity `NEAR/N`/fields `surah:`/`ayah:`/`juz:`/`hizb:`/`page:`; Quran reference parser `2:255`, «البقرة ۲۵۵», `Baqarah 255`; Damerau-Levenshtein fuzzy matcher; RE2/J regex with a match cap, a time budget and typed syntax errors; an in-memory `SearchIndex` with per-profile Arabic and per-layer translation indexes; a ranked `SearchEngine` with cancellation) behind `SearchRepository` (cached index keyed to content identity, rebuilt when content packs change, runs on `Dispatchers.Default`) and `SearchHistoryStore` (DataStore: recent + saved named queries with scope/sort/fuzzy). A pushed `Routes.SEARCH` screen with four modes (simple / phrase / advanced / regex), options sheet (profile, scope over Arabic + surah names + installed translations, sort, fuzzy), visual query builder with live preview, save sheet, suggestions, summary card with a 114-bar surah distribution, result cards with the full Uthmani verse highlighted **behind the ink** (`QuranText(highlights = …)`), optional translation match blocks, match-kind badges, and all states (idle / searching / results / empty / invalid regex / syntax error / cancelled). Search bubbles added to the **Home and reader headers**; the search header carries a **help** bubble opening a full in-screen manual (`SearchHelpSheet`: modes, query language, normalization, match badges, builder, limits, 13 tappable examples). The initial state groups six everyday and six advanced examples. Strings fa/en/ar key-for-key; geometry in `SearchGeometry`. `ArabicNormalizerTest`, `SearchParserTest`, `QuranReferenceTest`, `FuzzyRegexTest`, `SearchEngineTest`, `SearchHistoryStoreTest`, `SearchRepositoryTest`, `SearchQueryBuilderTest`, `SearchExamplesTest`, `SearchBenchmarkTest`, `SearchScreenTest`, `SearchScreenshotTest` | ✅ done (owner: on-device) |
| Shakernejad per-ayah audio (no public source — see D13), Persian tafsir drop-file | ⬜ next |

## 3. Tech stack (pinned, verified stable Nov 2026)

| Piece | Version |
|---|---|
| AGP | **9.5.1** (built-in Kotlin — do NOT apply `org.jetbrains.kotlin.android`) |
| Gradle | 9.6.0 |
| Kotlin | 2.4.21 |
| KSP | 2.3.13 |
| Hilt | 2.60.1 |
| Compose BOM | 2026.09.00 |
| Room | 2.8.5 |
| Media3 | 1.11.1 |
| WorkManager | 2.12.0 |
| Navigation Compose | 2.10.2 |
| Lifecycle | 2.11.0 |
| Activity | 1.13.0 |
| DataStore | 1.3.0 |
| Ktor | 3.6.1 |
| kotlinx-serialization | 1.13.0 |
| coroutines | 1.11.0 |
| androidx.hilt | 1.4.0 |
| Robolectric (JVM screenshots) | 4.15.1 |
| androidx.test:core (JVM tests) | 1.7.0 |
| fontTools / uharfbuzz (offline tooling only, not in the APK) | 4.68 / latest |

**SDK levels:** `minSdk 29` (Android 10, the owner's choice), `targetSdk 36`, **`compileSdk 37`**
(latest core-ktx 1.19+ and OkHttp 5.5+ require API 37; keep targetSdk lower for stable behavior).

## 4. Build environment (this machine) — READ BEFORE BUILDING

These are non-obvious and will break a naive build. Full detail in [`../AGENTS.md`](../AGENTS.md).

- **JDK:** the default `java` is 1.8. Use Homebrew OpenJDK 22:
  `export JAVA_HOME=/usr/local/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home`.
- **Android SDK:** `~/Library/Android/sdk` (set in `local.properties`, gitignored). Installed
  **manually** via the `redirector.gvt1.com` CDN because `dl.google.com` is blocked. Present:
  platforms android-36 & android-37.0, build-tools 36.0.0, platform-tools.
  `android.builder.sdkDownload=false` is set so a missing component fails fast instead of hanging.
  A hand-added platform needs a `package.xml` or AGP/sdkmanager won't see it.
- **Gradle repositories:** `dl.google.com`/Google Maven are unreachable. Order is
  **`mavenCentral()` first, then the Aliyun google mirror.** The mirror returns **HTTP 502 (not 404)**
  for artifacts it lacks, which aborts Gradle's fall-through — so it must come after mavenCentral.
  Kotlin/KSP/Hilt/Ktor resolve from Central; AGP/AndroidX fall through to the mirror. **Do not reorder**
  and do not add the Aliyun `public`/`gradle-plugin` mirrors (they 502).
- **Gradle HTTP timeouts:** the mirrors stall variably on this route (a tiny POM takes 0.8–4s; a
  483KB jar once stalled >25s, later 1.5s), so Gradle's 10s connect / 30s socket defaults turn a
  stall into a fatal "plugin not found" (AGP 9.5.1, 2026-12-14: a 1m53s timeout build, then a 2s
  retry off the cached miss, with the artifact serving 200 throughout). `gradle.properties` sets
  60s/120s (`org.gradle.internal.http.connectionTimeout`/`socketTimeout`); if a not-found error
  recurs right after a failed cold build, rerun with `--refresh-dependencies`.
- **Gradle wrapper distribution** downloads crawl (~5KB/s) here. The cache is pre-seeded at
  `~/.gradle/wrapper/dists/gradle-9.6.0-bin/<hash>/`. If it ever re-downloads, pre-seed the zip +
  extracted dir + `.ok` marker, or build with an already-extracted Gradle.

## 5. Build / run / test

```sh
cd mobile/android
export JAVA_HOME=/usr/local/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home
./gradlew assembleDebug      # APK: app/build/outputs/apk/debug/app-debug.apk
./gradlew installDebug       # install on a connected device (owner tests frequently)
./build_release.sh           # signed, R8-minified release APK: ./app_release.apk
./gradlew test               # JVM unit tests + screenshots
```

The release build is the size story: R8 + resource shrinking turn the ~93 MB unminified debug
APK into a ~14 MB release APK. `androidResources.localeFilters` keeps only `fa`/`en`/`ar` (dropping
the dozens of library locales), and `build_release.sh` signs the unsigned output with the local
`~/.android/debug.keystore` so it installs for testing. A Play upload needs a real keystore.

**Screenshots without a device:** `./gradlew testDebugUnitTest` renders every screen on the JVM
(Robolectric native graphics — real Skia + HarfBuzz + the bundled fonts) into
`app/build/screenshots/`: 9 × `reader-*` plus 3 × `reader-shell-*`, 2 × `home-*`, 2 × `history-*`,
14 × `stats-*` (the Voyage: top, each instrument, empty),
25 × `preset-stats-*` (the presets' statistics page: top, ring, returns, juz, presets, empty; plus the
single-preset page's top in fa light/en dark/ar light and its echoes and surah-skyline plates; plus the
manual preset's page from its sittings: top fa light/en dark and its echoes plate),
2 × `history-detail-auto-*` (an automatic History record with the statistics pill),
4 × `settings-*`, 3 × `presets-*`/`preset-editor-*`, 4 × `downloads-*`, 4 × `auth_*`, and
`dock-juz-fa.png` (the dock's player row for a juz track).
This is the visual gate on this machine: there is no emulator installed and `dl.google.com` is blocked,
so a system image cannot be fetched. Look at the PNGs before reporting a UI change as done.
Screen captures go through the shared `TestShell` (ambient canvas + screen + dock), because **every
screen is transparent by design** — a capture of a bare screen photographs a white window the app
never shows.

**Regenerating content / fonts** (only needed when the source data or the face changes):

```sh
python3 tools/build-quran-assets.py   # writes assets/quran/pages-v2.json + content-catalogue.json; packs to ../back/uploads/content/
│   ├── verify-recitation-audio.py  # probes every reciter URL template (ranged GET + mp3 check)
│   ├── verify-room-migration.py    # diffs hand-written migration SQL against Room's schema JSON
python3 tools/build-quran-fonts.py    # derives res/font/quran_<face>_{letters,marks,waqf}.ttf from tools/fonts/*.ttf
swift tools/render-font-layers.swift  # visual proof of the layer split (writes to ignore-scripts/font-lab)
```

**Backend URL:** `BuildConfig.SERVER_URL`, built from `hawraa.baseUrl` in `local.properties`
(untracked, so each machine keeps its own) or `-Phawraa.baseUrl=…`. Default `http://10.0.2.2:1407`,
which is the emulator's route to the host.

Two things about it are load-bearing:

- **The value is an origin, not an endpoint.** `LesanClient` appends `/lesan`; the server answers
  anything else with `501 {"message":"Invalid request: Expected POST to /lesan, got POST to /"}`.
  That exact mistake shipped in the base URL until 2026-11-15, and because every call is wrapped in
  `runCatching` it failed **silently** — the app looked offline, not misconfigured.
- **Cleartext HTTP:** debug has a blanket exemption (`app/src/debug/AndroidManifest.xml`); the
  release build carries `res/xml/network_security_config.xml` (via `src/release/AndroidManifest.xml`)
  whitelisting the three backend origins only. Since Android 9 a plain-HTTP request is refused by
  default, and the exception reads exactly like the server being down — which is why the release APK
  used to say «سرور در دسترس نیست» against a working VPS. A different release host needs its domain
  added to that whitelist. The account is likewise in its own `hawraa_identity` DataStore, excluded
  from backup, so reinstall means a fresh login while settings still return (plan 28).

For a phone on the same Wi-Fi: put the Mac's LAN address in `local.properties` (the backend prints
it at boot), rebuild, install.

## 6. File map

```
mobile/android/
├── AGENTS.md                       # sector rules (authoritative)
├── settings.gradle.kts             # repo ordering (mavenCentral → Aliyun), include :app
├── build.gradle.kts                # buildscript pins KGP/KSP; plugins apply false
├── gradle.properties               # androidx, sdkDownload=false, jvmargs
├── local.properties                # sdk.dir (gitignored)
├── gradle/libs.versions.toml       # version catalog (all pins)
├── gradle/wrapper/…                # wrapper (Gradle 9.6.0)
├── gradlew, gradlew.bat
├── docs/                           # this summary + plans/ + prompts/
├── tools/                          # offline build-time tooling (never shipped as code)
│   ├── build-quran-assets.py       # Tanzil + Quran.com → base pages-v2.json + content packs/catalogue
│   ├── verify-recitation-audio.py  # probes every reciter URL template (ranged GET + mp3 check)
│   ├── verify-room-migration.py    # diffs hand-written migration SQL against Room's schema JSON
│   ├── build-quran-fonts.py        # one face → quran_<face>_{letters,marks,waqf}.ttf
│   ├── render-font-layers.swift    # renders the layer split for visual inspection
│   └── fonts/scheherazade-new-regular.ttf   # unmodified source face (OFL)
└── app/
    ├── build.gradle.kts            # android{} + dependencies; SERVER_URL buildConfigField (from local.properties)
    ├── proguard-rules.pro
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml # permissions, localeConfig, Hilt WorkManager init override
        │   ├── assets/
        │   │   ├── quran/pages-v2.json          # full mushaf: 604 pages / 6236 verses / 114 surahs, Ansarian
        │   │   ├── quran/content-catalogue.json # downloadable written packs: bytes + sha256 + /uploads path
        │   │   ├── quran/recitations-v1.json    # reciter catalogue (schemaVersion 2): URL templates,
        │   │   │                                 #   granularity (ayah|juz), mirror block, default
        │   │   └── licenses/
        │   │       ├── ScheherazadeNew-OFL.txt
        │   │       └── ayah-marker-game-icons.txt   # CC BY 3.0 attribution
        │   ├── kotlin/ir/hawraa/quran/
        │   │   ├── HawraaApp.kt            # @HiltAndroidApp + WorkManager Configuration.Provider
        │   │   ├── MainActivity.kt         # @AndroidEntryPoint, edge-to-edge, Compose entry
        │   │   ├── MainViewModel.kt        # exposes themeMode + appLanguage StateFlows
        │   │   ├── data/
        │   │   │   ├── local/              # HawraaDatabase, ReadingSessionEntity, ReadingSessionDao, SyncStatus,
        │   │   │   │                       #   DownloadBatch/Dao (the offline download queue)
        │   │   │   ├── quran/              # QuranContentDto + QuranContentRepository (reads the asset)
        │   │   │   │                       #   RecitationCatalogDto + RecitationRepository (reciter catalogue)
        │   │   │   ├── download/           # DownloadManager (manifest → queue → filesDir), AudioAutoCache
        │   │   │   │                       #   (auto-download on play, deduped per edition+scope),
        │   │   │   │                       #   MediaAutoCache (guya auto-cache, plan 10 MD7)
        │   │   │   │                       #   (auto-download on play, deduped per edition+scope)
        │   │   │   ├── recitation/         # RecitationEngine (interface + PlaybackState), Media3RecitationEngine
        │   │   │   ├── remote/             # LesanClient (Ktor), LesanModels (wire DTOs), LesanException,
        │   │   │   │                       #   AuthApi/LesanAuthApi + AuthWire (account acts)
        │   │   │   ├── repository/         # SettingsRepository (DataStore: theme + reading settings),
        │   │   │   │                       #   IdentityRepository (token + cached account),
        │   │   │   │                       #   AuthRepository (the gate's state machine)
        │   │   │   └── sync/               # SyncWorker/SyncScheduler, ReadingSessionSync, WireModels
        │   │   ├── domain/
        │   │   │   ├── ThemeMode.kt
        │   │   │   ├── quran/              # QuranContent/Page/Verse/SurahInfo, QuranNumbers (Persian digits),
        │   │   │   │                       #   SilentLetters (muted letters: markers + sun-letter rule + lexicon),
        │   │   │   │                       #   VerseSelection (layer-keyed selection set + active element),
        │   │   │   │                       #   ReaderItems (pages flattened into the continuous scroll),
        │   │   │   │                       #   MoveQuery (the quick-move command line: pure parser)
        │   │   │   ├── recitation/         # AyahNumbering (global ayah 1…6236 + the 30 juz starts),
        │   │   │   │                       #   RecitationModels: Reciter / ReciterGranularity /
        │   │   │   │                       #   RecitationTrack / PlaybackSpeed / RecitationQueue (pure,
        │   │   │   │                       #   build() per verse, buildJuz() one track per juz)
        │   │   │   ├── download/           # DownloadScope (ayah|surah|juz|range), DownloadSizing,
        │   │   │   │                       #   LocalAudioIndex (verse + juz rows, disk before stream)
        │   │   │   ├── auth/               # Account, AuthState (Restoring|SignedOut|SignedIn), AuthRules
        │   │   │   ├── session/            # SessionModels (+ SessionMode read|listen), ReadingSessionTracker,
        │   │   │   │                       #   SessionStats
        │   │   │   ├── preset/             # Preset/PresetStep (+ PresetMode), PageLayout, PresetSequence, PresetCoverage,
        │   │   │   │                       #   PresetSitting (sitting + tracker: mark/reopen/isEmptyTail),
        │   │   │   │                       #   BuiltInPresets (single/dual, stable ids — plan 10)
        │   │   │   ├── audio/              # AmbientTone, Enhancer, AudioEffectsState,
        │   │   │   │                       #   PlaybackConditions (the sound a history row was heard in)
        │   │   │   ├── settings/           # ReadingSettings + LetterInk/DiacriticInk, RecitationSettings
        │   │   │   └── search/             # the pure offline search engine (no Android imports):
        │   │   │                           #   ArabicNormalizer (4 profiles + CharSpan offsets), SearchTokenizer,
        │   │   │                           #   SearchAst/SearchParser, QuranReferenceParser, FuzzyMatcher,
        │   │   │                           #   RegexMatcher (RE2/J), SearchIndex, SearchEngine, SearchModels
        │   │   ├── data/search/            # SearchRepository (cached index, off-main-thread, cancellable),
        │   │   │                           #   SearchHistoryStore (DataStore "hawraa_search": recent + saved)
        │   │   ├── di/                     # AppModule (DataStore, HttpClient, LesanClient, Room, DAO)
        │   │   │   #   RecitationModule (SimpleCache + engine binding)
        │   │   └── ui/
        │   │       ├── screens/auth/       # AuthScreen (the gate: sign in / register), AuthViewModel
        │   │       ├── LocalizedApp.kt     # per-app language (ContextThemeWrapper + override config)
        │   │       ├── HawraaShell.kt      # AmbientCanvas + the gate + HawraaNavHost + AppDock
        │   │       │                       #   + NowPlayingSheet (the shell owns the player)
        │   │       ├── ShellViewModel.kt   # bridges the store (snapshot, transport, mini rect)
        │   │       ├── theme/              # ALL tokens: Color.kt (raw palette), GlassColors.kt (chrome),
        │   │       │                       #   QuranColors.kt (reading surface), Geometry.kt (radius,
        │   │       │                       #   spacing, controls, DockGeometry), Motion.kt, Theme.kt, Type.kt
        │   │       ├── navigation/         # HawraaNavHost + Routes
        │   │       ├── components/         # GlassSurface/FrostedSurface, Backdrop (draw-node blur),
        │   │       │                       #   AmbientCanvas, Icon.kt (semantic ICON_GLYPHS catalog),
        │   │       │                       #   GlassChip, GlassSegments (one-of-N), GlassSheet, ScreenFrame,
        │   │       │                       #   EyeGlyph/PasswordReveal, AppDock (four-peer nav + mini-player),
        │   │       │                       #   SelectionActionBox, SegmentedPill, ChevronIcon/DiamondBullet, StatsPill
        │   │       │                       #   player/ (Transport, Scrubber, PlayerParts)
        │   │       ├── quran/              # QuranFont, QuranText (three ink layers + clipped silent mute),
        │   │       │                       #   QuranTypeScale, AyahOrnament (licensed icon, player card), MahiMark (verse number, drawn),
        │   │       │                       #   MushafBanner, SurahName, MushafMarkers (dividers +
        │   │       │                       #   BoundarySeparator/BoundaryText), Ornament (every motif,
        │   │       │                       #   incl. pageTurn), PageFrame (jadval), ReaderPlay (play seal; live wavy rim while sounding)
        │   │       ├── recitation/         # NowPlayingStore (app-scoped PlayerUi + transport binding)
        │   │       └── screens/            # home/, reader/ (+ReaderViewModel, MushafAtlas,
        │   │                               #   QuickMoveSheet, ReadUpToBar = the manual pattern's ruler),
        │   │                               #   history/ (pattern rail + fact-labelled detail sheet;
        │   │                               #   patterns only — the reading ledger is not history),
        │   │                               #   settings/, guide/ (locale-driven symbols reference),
        │   │                               #   downloads/ (4 scopes, grouped holdings),
        │   │                               #   presets/ (list page, editor sheet, statistics page — all presets and one — §10.6.1),
        │   │                               #   search/ (SearchScreen, SearchViewModel, SearchComponents,
        │   │                               #   SearchSheets — options + query builder + save; DESIGN.md §10.14),
        │   │                               #   player/ (NowPlayingSheet, PlayerContent, mini player)
        │   └── res/
        │       ├── values/strings.xml      # fa (default)
        │       ├── values-en/strings.xml   # en
        │       ├── values-ar/strings.xml   # ar (complete, never a partial fallback)
        │       ├── values/{themes,colors}.xml
        │       ├── font/quran_<face>_letters.ttf  # generated: letters only (×6 faces)
        │       ├── font/quran_<face>_marks.ttf    # generated: diacritics only
        │       ├── font/quran_<face>_waqf.ttf     # generated: waqf signs by meaning (incl. legacy ط)
        │       ├── font/estedad_*.ttf      # Persian UI/content face (plan 03 D33)
        │       ├── xml/locales_config.xml  # fa, en
        │       ├── drawable/ayah_marker.xml            # Rub el Hizb by Delapouite (CC BY 3.0)
        │       ├── drawable-*dpi/ic_launcher_foreground.png   # Hawraa ribbon mark (108dp layer)
        │       ├── drawable-*dpi/ic_launcher_monochrome.png   # themed-icon silhouette
        │       └── mipmap-anydpi-v26/ic_launcher.xml           # adaptive icon, bg #0C1324
        └── test/kotlin/ir/hawraa/quran/
            ├── CoreLogicTest.kt                    # ThemeMode + SyncStatus round-trip
            ├── QuranDomainTest.kt                  # Persian digits + basmala rule
            ├── VerseSelectionTest.kt               # 10 cases: verse/translation/commentary independence
            ├── ReaderItemsTest.kt                  # 8 cases: one item per verse, a plate per surah start
            ├── SilentLettersTest.kt                # 11 cases incl. a sweep of all 36 verses
            ├── AyahNumberingTest.kt                # 6236 total, inverse round trip, asset cross-check
            ├── RecitationQueueTest.kt              # 14 cases: playlist order/URLs, surah straddle, juz queue
            ├── RecitationEngineTest.kt             # the real Media3 engine on the JVM
            ├── ReadingSessionTrackerTest.kt        # 25 cases, the pure state machine
            ├── SessionStatsTest.kt                 # 11 cases, totals + streaks
            ├── SettingsRepositoryTest.kt           # app-language round trip
            ├── LocalizedAppTest.kt                 # locale override + RTL + runtime switch
            ├── PersianLaunchTest.kt                # every screen composes in Persian
            ├── MainActivityLaunchTest.kt           # real activity, fa persisted, no uncaught throw
            ├── AuthWireTest.kt                     # 13 cases: the account acts' envelope + errors
            ├── AuthRepositoryTest.kt               # the gate's state machine against a fake API
            ├── AuthViewModelTest.kt                # 16 cases: validation, mismatch, submit gating
            ├── AuthGateLaunchTest.kt               # the real app opens on the gate, not the reader
            ├── DockNowPlayingTest.kt               # a juz track: title and identity tile name the same juz
            ├── ReaderScreenshotTest.kt             # 12 PNGs: mushaf in both themes/inks, both selection
            │                                       #   cases, page boundary, recitation (light/dark),
            │                                       #   and the shell (dock light / dark / idle)
            ├── PresetSequenceTest.kt               # 18 cases: the recipe language, both brief recipes
            │                                       #   + the plan-03 voices/pauses recipe verbatim
            ├── PageLayoutTest.kt                   # 6 cases: the preset→page projection
            ├── PresetSittingTest.kt                # 10 cases: one row per sitting, idle clamping
            ├── PresetCoverageTest.kt               # 13 cases: high-water merge, ranges, percent
            ├── PresetPlayerTest.kt                 # 10 cases: order, repeats, gaps, pause, seek
            ├── PresetPersistenceTest.kt            # 11 cases against real SQLite (one row/6 presses)
            ├── DownloadDomainTest.kt               # 26 cases: scopes, sizing, local index precedence
            ├── DownloadPersistenceTest.kt          # 8 cases against real SQLite (queue semantics)
            ├── ManifestSourceTest.kt               # 9 cases: mirror-vs-CDN URL, declared size
            ├── DownloadsScreenshotTest.kt          # 4 downloads PNGs (fa light, en dark, scope, juz-only)
            ├── AuthScreenshotTest.kt               # 4 gate PNGs: sign in, register, mismatch, en
            ├── PresetsScreenshotTest.kt            # 3 preset PNGs (list fa/en, editor)
            ├── PresetManagerScreenshotTest.kt      # 3 sheet PNGs (list, editor fa, editor en dark)
            ├── SettingsScreenshotTest.kt           # settings PNGs: waqf legend, redesign controls, gallery
            ├── GuideScreenshotTest.kt              # 6 guide PNGs (topics + symbols ar/en/fa, prohibited, coming soon)
            ├── HistoryScreenshotTest.kt            # history PNGs (list, detail, automatic detail)
            ├── HistoryStatsTest.kt                 # Voyage: doors, plates, tide tap, RTL hit-test
            ├── HistoryStatsScreenshotTest.kt       # 14 stats PNGs (top/plates/empty, fa/en/ar)
            ├── PresetStatisticsTest.kt             # 22 cases: the statistics fold (tiers, slices, khatm,
            │                                       #   topRepeated, forPreset, fromSittings) + fixtures
            ├── PresetStatsTest.kt                  # presets stats: Statistics door, plates, empty, back;
            │                                       #   scoped + manual pages, History pill on every record
            ├── PresetStatsScreenshotTest.kt        # 25 preset-stats PNGs (all-presets, scoped, manual)
            ├── HomeScreenshotTest.kt               # 2 home PNGs
            ├── MushafAtlasTest.kt                  # 6 cases on the bundled mushaf: 604/114/30/60 counts,
            │                                       #   page-of-verse, surah spans, juz/hizb ladders
            ├── DockNavigationTest.kt               # 6 cases: Home always reachable, whole stack asserted
            ├── MoveQueryTest.kt                    # 29 cases: the command line grammar + field/map sync
            ├── QuickMoveScreenshotTest.kt          # 7 quick-move PNGs (empty, ambiguous, resolved x2, error)
            ├── BuiltInPresetsTest.kt               # plan 10: stable ids, single/dual step shape
            ├── DownloadsGroupingTest.kt            # plan 10: per-translation text+audio grouping (pure)
            ├── PresetSeedTest.kt                   # plan 10: ensureBuiltins against real Room (idempotent, guard)
            └── ../resources/robolectric.properties # sdk=34, graphicsMode=NATIVE
```

## 7. Architecture

- **Offline-first data flow:** UI → ViewModel → Repository → Room (source of truth). Sync runs in the
  background via WorkManager; it never blocks or errors the UI.
- **Sync state machine:** `pending → syncing → synced | failed`; failed rows stay queued. Idempotent on
  `clientId`. Sessions are **append-only after finalize**. Integer seconds for durations, epoch millis
  for timestamps. (The pure tracking state machine will live in `domain/`, driven by real UI/player
  events — never `Timer`/polling; checkpoint every 10s; recover orphaned sessions on launch.)
- **Recitation data flow:** `RecitationRepository` (catalogue asset) → `RecitationQueue.build(page)`
  → `RecitationEngine.setQueue` → Media3 → `PlaybackState(index)` → `ReaderViewModel` → highlight.
  The ViewModel owns the queue; the engine owns only the player. Listening time is billed by feeding
  each ayah transition to the same `ReadingSessionTracker` the reader uses for scrolls, and the open
  session is upgraded to `mode="listen"` with `reciterKey`/`playbackSpeed` frozen into its snapshot
  (`ReadingSessionRepository.markListening`). Audio follows the page on screen: scrolling into another
  page while playing re-queues that page rather than playing a page nobody sees.
- **Recitation granularity (D22):** an edition is `AYAH | SURAH | JUZ`. `RecitationQueue.build(page)`
  serves per-ayah editions; `buildJuz(page)` returns **one track per distinct juz the page touches**,
  so a page straddling a boundary yields two. A juz track sets `RecitationTrack.juz` and
  `servesOneVerse = false`: `ReaderViewModel` publishes `playingJuz` instead of `playingVerse`, draws
  no verse highlight, and **skips `sessions.progress`** — billing "progress at 1:1" while a whole juz
  plays would rewind the session. The dock row reads `جزء N`, and its identity tile carries the same
  number. Granularity is never silently substituted: a 70-minute track cannot start at verse 17, so
  pretending it can would make the highlight lie.
- **Auto-download on play (`AudioAutoCache`):** pressing play calls `ensure(reciter, style, scope)` for
  the page's verse range (per-ayah editions) or for each juz it touches (juz editions). It never
  throws — it returns `Queued | NothingToDo | NoEdition | Failed` — dedupes on `editionKey|scopeKey`
  per process under a `Mutex`, and drops the token on failure so a retry is possible. Caching is an
  optimisation: playback streams whether or not it succeeds.
- **The wait for a file is a budget, not a constant (round 11).** `VerseAudioProvisioner.provision`
  takes `budgetMs`, so the caller decides how long the *first sound* may be delayed for a download:
  the verse a run starts on gets `DEFAULT_BUDGET_MS` (1.5 s), the verses prefetched behind it get
  `0` (queue it, answer immediately), and a preset cue gets the same 1.5 s. A `null` answer never
  cancels the fetch — the request is written on the application scope before the wait begins — so
  giving up patience costs the first listen a stream and the second listen nothing. The previous
  shape (4 s to queue + 6 s to fetch, paid on every uncached verse) is what made a dead backend look
  like a player that does nothing: ten seconds of silence *per verse*, before arming.
- **A dead origin is remembered, not re-tested (round 11).** `Media3RecitationEngine` keeps the hosts
  that just failed (`DEAD_ORIGIN_TTL_MS`, 5 min) and resolves each track past them, so "the backend
  is down" costs one refused connection for the session instead of one per verse. `urlFor` order:
  file on disk → the origin that last worked → the track's own URL → the first alternate on a live
  host.
- **A file that will not decode is repaired, not obeyed (round 11).** `failOverCurrentItem` only ever
  fell over on `ERROR_CODE_IO*`, so a *parsing* failure on a `file://` item was terminal — and because
  the index prefers a `done` row over the network, that verse stayed silent across restarts. The
  engine now discards the file (`LocalAudioRepair`, implemented by `DownloadManager`: file + row +
  index refresh) and streams the verse instead. The fetcher stops such a file being created at all:
  a `text/*` or HTML response, or a body beginning with `<`, is refused rather than stored, which is
  what the Inoor archive returns (a 1245-byte `<!DOCTYPE html>` page with a matching `Content-Length`)
  when it is asked for too much too fast.
- **The first frame of a play is the loading state (round 12).** `ReaderViewModel.startRun` publishes
  `buffering` **synchronously**, on the tap's own frame, before the provision, the queue build or the
  player; `buildTracks` then runs on `Dispatchers.Default` and `Media3RecitationEngine.arm` reports
  `buffering = playWhenReady` until the first `STATE_READY`. Before this, a *disk hit* made
  `provision` return without ever suspending, so the tap handler went from "set the spinner" straight
  into building 286 tracks and opening the player on the main thread — the frame never drew, and a
  recited verse looked like a dead button while a translated one (which always suspends) showed its
  spinner at once.
- **Pressing play is the retry (round 12).** A player that failed a load sits in `STATE_IDLE`, where
  `play()` is a documented no-op — so the tap after a failure produced no sound, no spinner and no
  error, and the reader pressed it again. `play()` now calls `prepare()` and clears the session's
  origin verdicts (`deadHosts`, `servedUrls`, `fallbackCursors`), because the reader pressing play is
  exactly the moment they may have just turned the connection back on.
- **A download pass starts now, not when the system gets to it (round 12).** `DownloadManager.pump()`
  runs a small pass (`PUMP_FILES`) in-process on every request, serialised with the worker's pass by a
  mutex; WorkManager stays as the durable half. A pass also **stops after two failures in a chunk that
  fetched nothing**, because a dead network used to mean 240 rows × three origins × two timeouts of a
  worker that looked alive and fetched nothing — and every later request queued behind it. The server
  manifest is bounded (`MANIFEST_BUDGET_MS`, 1.2 s) so the local one is used promptly instead of the
  row appearing ten seconds after the tap.
- **"Already asked" no longer means "never again" (round 12).** `AudioAutoCache`/`MediaAutoCache`
  dedupe per `editionKey|scopeKey` for the process, which silently swallowed every retry: a scope
  whose files had failed was answered with `NothingToDo` forever, and `nextQueued` only claims
  `queued` rows, so nothing put them back. `ensure` now asks `DownloadManager.hasFailed` and treats a
  failed scope as a retry — one manifest call, and only the failures are re-queued. When a verse
  still could not be saved, `AudioNotices` posts one event and the reader screen shows a toast
  (`audio_not_saved`): playback continues from the network, and the reader knows why the next listen
  will be slow.
- **Download scopes:** the wire speaks `ayah | surah | juz | range` and has **no page scope**.
  span, so the backend never learns what a page is — page boundaries belong to the text the client
  ships. The unit a reader picks (surah, juz, page) only *names* a run of verses; every verified
  edition is `ayah` granularity, so the files are always one per ayah (plan 07 AD20). A single surah
  or juz is still sent as `surah`/`juz` so it dedupes against batches already on disk; anything wider
  goes as `range`. There is no hizb unit: no verified table exists (AD21).
- **Reader layout (continuous scroll, D15):** `ReaderItems.build(pages, surahs)` flattens the content
  into `SurahHeaderItem` / `BasmalaItem` / `VerseItem`, each carrying its `page`, and one `LazyColumn`
  renders them. A surah plate is emitted **where a surah changes, not at page breaks** — a plate per
  page would be pagination in disguise. "Which page is visible" is `items[firstVisibleItemIndex].page`
  through `derivedStateOf`, so scrolling does not recompose the screen and no pager side effect exists;
  that page number is what `onPageVisible` / `onReadingActivity` / the recitation queue take.
- **Selection (D14):** `VerseSelection` holds a **set** of `VerseElement(surah, ayah, layer, key)`
  (`layer ∈ VERSE | TRANSLATION | COMMENTARY`, `key` naming the translation) plus one `active` element
  = the last tap. Each pane in `VerseBlock` reads only its own membership, so the Arabic and every
  translation highlight independently; `active` answers the two genuinely singular questions — which
  verse to peek at, and where playback starts. Selection outranks playback for colour, so a tapped
  verse keeps its gold while the recitation moves past it.
- **App shell, dock & player (D16, D17; Plan 02 D2/D4):** `HawraaShell` is `AmbientCanvas` +
  `HawraaNavHost` + `AppDock` + `NowPlayingSheet`, drawn **once** for the whole app — the dock is not a
  screen's chrome, so no screen may draw its own bottom bar. The dock is one glass panel with a
  mini-player half over a **four-peer** nav half (Home, Read, History, Settings). Playback UI is
  **shell-owned**: the `@Singleton NowPlayingStore` holds the `PlayerUi` snapshot, the bound transport
  commands, the expanded flag and the dock's measured mini-player rect, and the shell renders the dock
  plus the full-screen `NowPlayingSheet`/`PlayerContent` (morphed from that rect). The reader keeps its
  own Media3 engine and session (`ReaderViewModel`) and only **publishes** into the store, so the engine
  stays owned by the reader while the player UI never leaves the shell. `openControls` is a
  `SharedFlow` (one-shot), not state — otherwise recomposition would reopen the sheet. Screens owe the
  dock `LocalShellInsets.current.bottom` of bottom padding and nothing else.
- **Selection actions (D17, revised by D73):** tapping a pane selects **one** element (tap another to
  replace it, tap it again to clear) and `SelectionActionBox` appears **over the selection**, anchored
  by the selected verse's `boundsInRoot()`: above it when there is room, below it otherwise, pinned
  above the dock as a last resort, and hidden entirely when the verse scrolls out of the viewport.
  The box lists every saved preset as a labelled pill (play triangle + name); tapping one starts that
  preset from the selected verse. Download is icon-only and only added when `recitation.available` —
  no dead buttons.
- **Design tokens:** five `CompositionLocal`s, provided by `HawraaTheme`: `LocalHawraaDarkTheme`
  (dark/light flag), `LocalHawraaTokens` (raw palette), `LocalGlassColors` (chrome),
  `LocalQuranColors` (the reading surface, with the reader's ink presets applied via
  `withReadingSettings`) and `LocalHawraaGeometry` (radius/spacing/controls/dock). The Material
  `ColorScheme` is *derived* from the glass tokens, so `MaterialTheme.colorScheme` never disagrees with
  the design system. See `docs/DESIGN.md` §4–§7.
- **DI:** Hilt. `AppModule` provides DataStore, Ktor `HttpClient`, `LesanClient`, Room DB, DAO;
  `RecitationModule` provides the `SimpleCache` and binds the engine.
  `SyncWorker` is `@HiltWorker`; the default WorkManager initializer is disabled in the manifest so
  `HawraaApp`'s `Configuration.Provider` is used.
- **Theming:** `HawraaTheme(themeMode)`; light + dark `ColorScheme`; all colors in `ui/theme/`.
  Theme mode persisted via DataStore (`SettingsRepository`), observed in `MainActivity`. The mushaf
  surface reads `LocalQuranColors` (paper, letter, diacritic, ornament, banner); the reader overlays
  the user's ink presets with `withReadingSettings(settings, dark)`.
- **Content:** `QuranContentRepository` is the only reader of `assets/quran/pages-v2.json`; it maps the
  DTO to immutable domain models and caches them for the process. It then overlays any installed
  written packs (`ContentPackStore`, verified by sha256) via `QuranContent.mergedWith`, so the reader
  and rail see the same `QuranContent` whether a layer was bundled or downloaded. Nothing else touches
  the asset.
- **Reading settings:** font size (22–44 sp, 2 sp steps), default translation key, letter ink
  (ink/green/navy) and diacritic ink (gold/green/grey/burgundy) — stored as primitive/preset keys in
  `SettingsRepository`, resolved to per-theme colours in `ui/theme/QuranColors.kt`. `showTranslation`
  survives only as a retired compatibility field; visibility comes from the active preset's
  arrangement. There is **no letter-weight field**: all six bundled Quran faces are single-weight, so
  the letters-only stroke pass was removed along with its slider.
- **i18n/RTL:** all strings in resources (fa default + en + **ar**). `values-ar` is complete, not
  partial, because `values/` is Persian and a missing Arabic key would silently read Persian. No
  hardcoded direction; Quran text is always RTL regardless of app locale. Digits follow the language
  (`toPersianDigits` ۰–۹, `toArabicDigits` ٠–٩). Per-app locales via `localeConfig`; the **guide**
  derives its language from `Configuration.appLocale()` and has no switcher of its own.
- **Lesan wire format:** `LesanClient.callAct(model, act, set, get, token)` POSTs
  `{ model, act, details:{set,get} }` to the server root; JWT in the `token` header (no Bearer);
  response `{ success, body }`; returns `Result` so sync failures never throw into the UI. A
  `success: false` body becomes a `LesanException` carrying the server's own sentence — the only
  place a failure is allowed to be *read* rather than classified.
- **The account gate (D21):** the app refuses to run until someone is signed in, because history
  written before sign-in belongs to nobody. `AuthRepository` publishes an `AuthState`
  (`Restoring → SignedOut | SignedIn`) that `HawraaShell` collects: `Restoring` draws the canvas
  alone (so a returning reader never sees the form flash), `SignedOut` draws `AuthScreen` **without
  the dock**, `SignedIn` draws the app. The cache is authoritative for drawing and the server only
  for invalidating — `restore()` publishes the cached account *first*, then asks `user/me`, and
  signs out only when the answer is a `LesanException`. Everything else (no route, DNS, timeout) is
  "we could not ask" and keeps the session, which is what makes the gate compatible with
  offline-first. `AuthRepository.token()` returns null unless the state is `SignedIn`, so a
  signed-out device can never push rows under a stale credential.

## 8. Data model (local)

**Schema version 4.** `MIGRATION_1_2` creates the four Phase-5 tables; `MIGRATION_2_3` adds
`downloads.expectedBytes`; `MIGRATION_3_4` gives a preset its `mode` and gives a history row its
**sound** (plan 20): `presets.mode`, and on `preset_sessions` — `mode`, `reciterName`, `ambientTone`,
`ambientLevel`, `volume`, `enhancerEnabled`, `enhancerBoostDb`, `enhancerBassDb`, `enhancerTrebleDb`,
`completed`, `markedManually`. All eleven are additive `ALTER TABLE … DEFAULT` with the old-row
defaults spelled out (`'automatic'`, `'none'`, `0`, `100`, `0`), so an existing row reads as an
automatic pattern heard in silence at full volume rather than as `NULL` in a non-null column. All
three are verified against Room's generated schema by `tools/verify-room-migration.py` — 8 CREATE
statements and 12 ALTERs, exact match. (The verifier grew an ALTER branch for v3: it compares
`(table, column, affinity, notNull, default)` tuples rather than SQL text, because Room validates the
resulting column, not the statement that produced it.)

`expectedBytes` is the size the *server* measured for a mirrored file. It exists because a chunked
response declares no length, so "the stream ended" is the only signal a download finished — and a
dropped connection produces the same signal. `null` means the source never said, which is the normal
case for a CDN file and is not a failure.

The download table deliberately keeps **no** style column: the local audio index reads each edition's
style from the cached catalogue instead, which avoided a schema bump for a field the UI cannot vary.

- `presets` — `clientId` (PK), `serverId?`, `name`, `description?`, `mode` (`automatic`/`manual`),
  `stepsJson`, `reciterKey?`, `autoAdvance`, `ayahGapMs`, `isDefault`, `isArchived`, `revision`,
  `updatedAtMs` (the LWW token), `syncStatus`, timestamps. Steps are a JSON column, not a child table:
  a preset is always read, written and played as a whole, and the same DTOs serve the JSON column
  *and* the Lesan payload. `mode` is **stored**, never derived from `stepsJson` being `[]` (plan 20
  D111): a manual pattern may have no steps, and switching modes keeps the steps.
  **`stepsJson` means two things** (round 15, D124): for `automatic` it is the recipe the player
  runs; for `manual` it is the **page arrangement** — which translations/tafsirs the page shows, in
  order. Both are read through `PresetStep.arrangesPage` (`Preset.arrangement`), and both are
  projected into panes by the one `PageLayout.fromPreset`. A manual pattern may therefore keep
  `ayah`/`silence` steps from a recipe it was switched from (D111) — they arrange nothing and are
  never played (`PresetSequenceBuilder` substitutes the plain one-ayah recipe for manual mode).
  `reciterKey` is the run's default voice for automatic and the **session's voice** for manual
  (applied to the reader's selected voice when the session opens).
- `preset_sessions` — one row per **sitting**; `playCount`/`pauseCount`/`seekCount` are incremented
  in SQL on the open row (`WHERE endedAt IS NULL`), which is what makes "no new history entry on
  every play/pause" a property of the database rather than of a caller. Since v4 a row also carries
  the **snapshot** a history item needs (plan 20 D115): `mode`, `reciterName`, `ambientTone` +
  `ambientLevel`, `volume`, the enhancer curve, `completed` and `markedManually`. `reciterName` sits
  beside `reciterKey` for the same reason `presetName` sits beside the preset relation — history must
  survive a rename in the catalogue. Since D121 this table is the **only** source of history: a
  sitting closed unfinished is deleted rather than archived, and `observeHistory` filters
  `completed = 1`, so the row set is exactly "patterns that finished".
- `reading_sessions` — the **reading ledger**, not history (D121). It records one row per *visit*
  (opening the mushaf and turning pages no longer closes and reopens it per page) and feeds the home
  card's minutes, the streak and "continue reading". Nothing in the history screen reads it.
- `preset_ayah_progress` — composite PK `(presetClientId, globalAyah)`; a high-water-mark ledger
  (`plays`, `listenedSec`, `firstAt`, `lastAt`), so a retried sync cannot double-count.
- `downloads` — composite PK `(editionKey, fileKey)`; `scope`/`scopeKey` (batch identity), `surah`/
  `ayah`/`juz`, `url`, `relativePath`, `bytes`, `expectedBytes?`, `state` (queued → downloading →
  done | failed), `error`. Rows are written before any bytes move, so an interrupted download resumes.

`ReadingSessionEntity` (`reading_sessions` table): `clientId` (PK, UUID), `serverId?`, `startedAt`,
`endedAt?`, `surah`, `fromAyah`, `toAyah`, `fromPage?`, `toPage?`, `durationReadSec`, `completed`,
`interrupted`, `mode` ("read"/"listen"), `deviceInfo?`, `settingsJson?`, `syncStatus`, `createdAt`,
`updatedAt`. Mirrors the backend `readingSession` model. `mode` and the snapshot may be rewritten
**while the row is still open** (pressing play upgrades a read session to a listen session, adding
`reciterKey` + `playbackSpeed`); everything else stays append-only after finalize. DAO: upsert, byClientId, pendingForSync(limit),
setSyncStatus, markSynced, finalize, observeHistory(Flow), openSessions (orphan recovery).

## 9. Quran typography — how it actually works (decided 2026-11-14, D5; superseded by D76–D78)

Goal: the **Madinah mushaf** look with **independently colorable letters (حروف), diacritics (اعراب) and
waqf signs (علامات الوقف)**, plus markers (verse numbers, hizb, sajdah…) in mushaf positions.

**The text is the reference apps' text.** `tools/build-quran-assets.py` now reads
`quran.com/api/v4/quran/verses/qpc_hafs` — the KFGQPC Hafs payload with the **Madinah rasm** — instead
of Tanzil Uthmani, which is why `8:72` reads `وَلَٰيَتِهِم` (the owner's own example) and `2:2` carries
its two ۛ signs. The ayah-number suffix the API appends is stripped, and the basmala is only removed
when the surah opening actually contains it. The API's QPC-shaped dammatan/kasratan/inverted-damma
fathatan (U+065E/U+0656/U+0657) are re-encoded to the open forms U+08F1/U+08F2/U+08F0 the reference
app prints — `51:6` `لَوَٰقِعࣱ`, `51:8` `قَوۡلࣲ مُّخۡتَلِفࣲ`, `2:262` `أَذࣰى`. The payload also
drops all 68 prohibited stops (لا, U+06D9) that Tanzil carries; `tools/waqf_mamnu.py` holds their
word anchors and the builder attaches them, so `2:262` ends `أَذࣰىۙ`. All edits are recorded under
`transformations` and gated by `QuranTextEncodingTest`; plain fathatan (U+064B) and U+06E8 are
deliberately left alone. Regenerate the asset whenever the source changes; the Kotlin never edits
scripture.

**The naive approach does not work.** Drawing the full verse in the diacritic colour and then redrawing
the same verse with the marks stripped in the letter colour looks perfect under CoreText but breaks
under **HarfBuzz**, which is what Android uses: dropping the marks changes glyph selection and advances
("لِلَّهِ" ligates to one glyph *with* the shadda, and to a different "llah" glyph without it), so the
layers drift apart and the page shows coloured ghosts. Verified for Scheherazade New, Amiri, Amiri
Quran and KFGQPC Hafs — no face survives it.

**The implemented approach: split the font, not the text.** `tools/build-quran-fonts.py` derives **three**
layers from one source, leaving GSUB/GPOS/cmap/hmtx untouched so they shape any string to the identical
glyph run at the identical positions:

| File | Contents |
|---|---|
| `res/font/quran_<face>_letters.ttf` | every mark glyph's outline emptied → letters only |
| `res/font/quran_<face>_marks.ttf` | every base glyph's outline emptied → marks only |
| `res/font/quran_<face>_waqf.ttf` | everything emptied except the seven signs U+06D6…U+06DC |

`QuranText` measures the same string once per layer and draws them stacked — marks (diacritic colour),
letters (letter colour), then the waqf layer once per meaning it carries, each pass clipped to the
words that carry it. Registration is exact — confirmed on Android's own stack by `ReaderScreenshotTest`
and `QuranInkScreenshotTest`. Classification rules live in the script: GDEF class 3 plus any glyph
reachable from a combining-mark codepoint, plus `ORTHOGRAPHIC` — U+0670/U+06E5/U+06E6 are
**rasm**, so they print in ink with the letters. The shadda of `ٱللَّهِ` is a standalone GSUB
ligature of two marks (`uni0651064E`), not a contour of `uni0647.fina.allah`; that glyph is the
heh and stays wholly in the letters layer. Composite marks keep their whole component tree
in the same layer: Scheherazade's damma and open dammatan are composites of a private `_damma`, and
blanking it erased every O-shaped mark until the splitter was fixed. The builder now fails on a
used component with no outline. Propagation follows only feature-reachable GSUB lookups — a
context-only `rlig` chain in Vazeh turns the sign `ssin` into `bsin`, a Bismillah swoosh, and
following it painted swooshes and letters with the waqf ink.

**Why the waqf signs need their own file.** They are marks, but they are not decoration: **ج** means
"either way", **لا** "do not stop", **صلى** "carry on", **قلى** "better to stop". A `SpanStyle` cannot
colour them — a zero-advance mark belongs to its base letter's cluster, so styling it would split the
run and re-shape the word (measured, not assumed: it silently does nothing). A layer that inks nothing
*but* those seven glyphs can be drawn per meaning. `WaqfSigns` maps each sign to one of four hints and
groups signs by word; a word box is the clip rectangle, because a sign has no width of its own. The
whole Quran has 4345 such words; two carry signs of different meaning — `مَّرۡقَدِنَاۜۗ` (36:52)
resolves to STOP and `مَلَٰٓئِكَةࣰۖۙ` (74:31) to PROHIBITED, by hint rank, which is also the paint
order. The legacy **ط** (U+0615, وقف مطلق) is understood too, but the Madinah edition replaced it
with م, so the bundled text has none. Because the glyph sits on the last letter, `QuranText` slides
the whole waqf layer `0.22 em` past the word's trailing edge — otherwise `51:50`'s صلى lands on the
shadda of `ٱللَّهِ` and the two inks read as one mark. Vazeh's signs are spacing marks with their
own advance, so its `waqfGapEm` is zero: the same nudge pushed `2:24`'s صلى off its word. Only this
layer moves; a vowel's spacing is still the face's own. The prohibited stop (لا, U+06D9) gets its
**own red** (`WaqfProhibited*`) in both themes: "carry on" and "do not stop" are different recitations,
so confusing صلى with لا must not be possible. It occurs 68 times.

- **UI face: Estedad** (OFL 1.1) — chrome, Persian content, translation panes and ayah numerals
  (plan 03 D33). Vazirmatn is retired.
- **Faces: Scheherazade New, Noto Naskh Arabic, Lateef, Harmattan** (all SIL OFL), plus **واضح** and
  **واضح ۲** (Vazeh — the two Ketab Mobien settings, proprietary, bundled at the owner's request),
  selectable in Settings (`QuranFace`, `LocalQuranFace`). Each is a normal OpenType Naskh — one glyph
  per letter, marks placed by GPOS — covers the full Uthmani repertoire, and is a close visual match
  to the owner's Ketab Mobien reference. The two Vazeh variants share one outline: the builder prunes
  `jalt`, `dlig` and `kern` from واضح ۲ before splitting, reproducing that setting's
  `font-feature-settings`. Vazeh is not OFL — see `assets/licenses/Vazeh-NOTICE.txt`; the owner must
  secure redistribution rights for the split. The word-ligature mushaf faces (KFGQPC Uthmanic Hafs, QCF) bake marks into
  the word glyph, so they **cannot** colour them at all, and their EULA forbids the modification the
  split requires — that is why they are not bundled.
- `QuranText` is the single render entry point (`ui/quran/`), so the face, sizes and colours can change
  in one place. Line height comes from `quranLineHeight()` — deliberately loose, because shadda+haraka
  and dagger alef stack above the letters.
- **Content scope: the whole mushaf is bundled** (Madani 604 pages, 6236 verses, 114 surahs).
  Translation: **Ansarian** (`fa.ansarian`) on every verse. Fooladvand, Khorramshahi and Muyassar are
  **downloaded, sha256-verified content packs** installed from the Downloads MEDIA tab (plan 09), never
  fetched as text at runtime. Recitation: verse-by-verse, see below.
- **Silent letters are muted, never removed.** `domain/quran/SilentLetters.kt` finds them from three
  sources: the Uthmani U+06DF/U+06E0 marker that follows a letter (`أُو۟لَٰٓئِكَ`, `قَالُوا۟`), the
  `ٱل` + sun-letter rule (`ٱلشَّمْس` = ash-shams — *not* marked in the text, so it must be a rule,
  and the article may sit behind a proclitic), and a small lexicon for `مِائَة`/`عَمْرٌو`. The ranges
  are **clipped second passes** of the same unsplit layout, never `SpanStyle`s: a span ends the
  shaping run, and `ٱللَّهِ` shaped as `ٱل` + `لَّهُ` puts the lām roughly a quarter em into its own
  shadda while the unspanned marks layer keeps the ligature's position. That is the §9 trap again,
  measured on Android's own text stack and gated by
  `QuranInkScreenshotTest.muting_a_silent_letter_does_not_move_the_allah_shadda`.
- Readability reference: **Ketab Mobin** (cafebazaar.ir/app/com.ketabmobin.app).
- **Verse-number marker** (round 7, D56) = `ui/quran/MahiMark.kt`, **drawn in code** — a Persian
  numeral in a rounded chamber with khatam corner ticks + sine-wave rim; adaptive width + `mahiNumberScale`
  so a large number never spills. **`AyahOrnament`** = Delapouite's "Rub el Hizb" (game-icons.net, CC BY 3.0)
  `res/drawable/ayah_marker.xml` (central ring dropped) retained for the **player's featured-verse card**;
  attribution shown in Settings + `assets/licenses/ayah-marker-game-icons.txt`.
- **Recitation is per ayah, streamed, and disk-cached.** `assets/quran/recitations-v1.json` is the
  catalogue; each reciter carries a URL template filled by `domain/recitation/AyahUrl.kt` —
  `{ayah}` for the **global** ayah number (1…6236, Hafs order) and `{surah3}{ayah3}` for the padded
  in-surah pair that Inoor and the KetabMobin archive name their files by. One mushaf
  page is one queue of single-item media sources, so "which ayah is playing" *is* the media item
  index: the follow-along highlight moves on `onMediaItemTransition`, never on a position poll. Every
  template is verified by `tools/verify-recitation-audio.py` (ranged GET + audio-container check)
  before it ships, because a dead URL is invisible until someone presses play.
- **Since plan 04 the app streams from this project's own backend.** Every bundled template is
  server-relative (`/uploads/recitation/<editionKey>/ayah/{surah3}/{ayah3}.mp3`) and resolves against
  `BuildConfig.SERVER_URL`; the spoken-translation editions do the same through
  `mediaEdition.mirrorTemplate`. The trade is explicit: a verse the server has not mirrored will not
  stream, and `deno task bootstrap` (backend) is what puts the files there. Locally the `dev` profile
  covers the shipped content scope (mushaf pages 1–5 = 1:1–2:29).
- ~~Shakernejad has no public per-ayah source~~ — **corrected twice.** The 2026-11-15 negative probe
  (islamic.network, verses.quran.com, everyayah, Quran.com v4, mp3quran, quranicaudio) was right about
  those hosts and wrong as a conclusion: **Inoor** (`apiquran.inoor.ir`, recitor 1014) publishes him
  verse by verse, which is `shakernejad-murattal-ayah-1014` and the app's default voice. The
  juz-by-juz edition that stood in for him until then was **retired** by plan 02, and its asset entry
  (`shakernejad-juz`) was deleted with it.
- Signature layout: verse + multiple translations + commentaries visible together, each independently
  scrollable, regardless of total scroll length. *(Not built yet — today the reader shows one
  translation under each verse.)*

## 10. Known pitfalls (already hit — don't repeat)

- **A rotated label inside a narrow slot must be laid out with `requiredSize`**, not `size`:
  the parent's constraints clamp `size` to the slot width, so the text ellipses to an invisible
  sliver *before* the rotation ever happens (the rail name, round 3).
- **Motifs drawn at a canvas's local origin do not mirror with RTL** — in an always-RTL row,
  put the end ornaments in their own Row members; a canvas `weight(1f)` reverses position but not
  internal geometry (the verse divider, round 3).
- **A small glyph set is cheaper drawn than imported.** The page's play seal is `Path` geometry in
  `ui/quran/ReaderPlay.kt`; the imported duotone pack it replaces on that surface smudged at 15 dp and
  cost a licence file (rounds 4/8, D50/D68). The exception is a glyph that must match an OS idiom
  (chrome) — that stays in `ICON_GLYPHS`.
- **A fixed-height Row clips its children**: `height(16.dp) + padding(vertical = 6.dp)` leaves
  4 dp of content, and a label inside it renders *nothing* — the divider looked broken and the
  code looked right. Size the band from the content, not the other way round (round 4).
- **A `fun interface` cannot declare default parameter values** — Kotlin rejects it at compile
  time. `GuyaAudioSource.resolveUrl(…, editionKey)` therefore has no default at the interface;
  callers pass it explicitly and the SAM fakes in tests take all five parameters.
- **`Icons.Rounded.ViewQuilt` is deprecated** — the AutoMirrored variant is the one to import
  (the zero-warning gate catches this at `clean` time, not on incremental builds).
- **`advanceUntilIdle` after ending a cue runs declared pauses out entirely** — to assert a
  pause is *gating* something, advance with `advanceTimeBy(len − 1)` + `runCurrent()`, then cross
  the boundary with `advanceTimeBy(1)` + `runCurrent()`.
- **A layout preset that names an unbundled key must drop the pane, not show it empty** —
  `PageLayout.fromPreset` filters against the registry; playback reports the miss separately
  (`missingTextKeys`). An empty rail-labelled pane reads as a content bug.

- **The "strip the marks and redraw" colour trick fails under HarfBuzz** (see §9). Do not reintroduce it.
- **Tanzil embeds the basmala inside the first ayah** of every surah that has one. The content script
  asserts and strips that exact prefix; never strip sacred text by hand.
- Recent **Material3 no longer pulls `Icons` transitively** → add `material-icons-core` explicitly.
- **`hiltViewModel` moved** to `androidx.hilt.lifecycle.viewmodel.compose` (add
  `hilt-lifecycle-viewmodel-compose`); the old `androidx.hilt.navigation.compose.hiltViewModel` is deprecated.
- **Aliyun mirrors 502** on missing artifacts → mavenCentral must come first (see §4).
- **New platforms extract to minor-version dirs** (`android-37.0`) and need a hand-written `package.xml`.
- **core-ktx 1.19+/OkHttp 5.5+ force compileSdk 37** — keep targetSdk lower.
- **Media3 1.11.1 does NOT auto-prepare on `setMediaItems` + `playWhenReady = true`.** It reports
  `STATE_BUFFERING` synchronously, then the playback thread idles and the source never loads — silent,
  no error, no timeout. Always call `prepare()` explicitly after setting items.
- **`DefaultMediaSourceFactory` takes ONE data-source factory**, so a `file://` URI (a downloaded verse)
  gets fed to the HTTP loader and dies with `ERROR_CODE_IO_UNSPECIFIED`. Route by scheme
  (`SchemeRoutingDataSourceFactory`: `file`→`FileDataSource`, else cache-then-network). The 1.11.1
  factory has **no `setDataSourceFactory(Map)`** overload — only the single-factory one.
- **`reciter/gets` returns pure fields only when the client sends no `get` projection** (Lesan
  `projectionOrPure`), i.e. reciters with **no `editions`** → empty download pickers. Request the
  `editions` sub-projection explicitly; note the reverse relation is named `editions`, not
  `recitationEditions`.
- **JVM unit tests with a fake `RecitationEngine` cannot catch any of the three above** — they all
  need the real Media3/ExoPlayer on a device/emulator. A probe Activity in `src/debug/` (now removed)
  was what isolated the `prepare()` stall from the app's own state wiring.
- Default `java` is 1.8 → set `JAVA_HOME` to the Homebrew OpenJDK 22 path.
- **`res/font` file names must be `[a-z0-9_]`** — `ScheherazadeNew-Regular.ttf` will not compile there;
  the unmodified source face therefore lives in `tools/fonts/`.
- **Robolectric screenshots need four things**: `testOptions.unitTests.isIncludeAndroidResources = true`,
  `graphicsMode=NATIVE` (`src/test/resources/robolectric.properties`), `@Config(application =
  Application::class)` so Hilt's `HawraaApp` is not instantiated, and the Compose test rule from
  `androidx.compose.ui.test.junit4.v2` (the non-v2 `createComposeRule` is deprecated and would break
  the zero-warning rule).
- **`sips` crop offsets are `--cropOffset Y X`** and are absolute in pixels — screenshots here are
  1233×2673, so preview coordinates need ×2.47. It is also unreliable (see the last pitfall above).
- **A `SimpleCache` may only be opened once per process for a given directory** — it takes a file
  lock and throws if a second instance appears. That is why it is a Hilt `@Singleton` and never built
  per screen or per player.
- **`material-icons-core` ships only `PlayArrow`**; `Pause`, `SkipNext` and `SkipPrevious` live in the
  10 MB `material-icons-extended`. `ui/components/TransportIcons.kt` builds those four glyphs from
  Material's own 24 dp outlines instead of pulling the artifact.
- **Never replace `LocalContext` with `createConfigurationContext` in a per-app-language wrapper.**
  It returns a bare `ContextImpl`, and `hiltViewModel()` walks the `baseContext` chain looking for an
  Activity — it throws `IllegalStateException: Expected an activity context…` and the app dies on
  every launch once the language is persisted. Use `ContextThemeWrapper(base, 0)` +
  `applyOverrideConfiguration(config)` (D9). The failure happens inside the recomposer coroutine, so
  a plain `Robolectric.buildActivity().setup()` looks fine — you must capture
  `Thread.setDefaultUncaughtExceptionHandler` to see it.
- **Never call `Locale.setDefault` from composition.** It makes unrelated formatting follow the app
  language: `"%013d".format(...)` produced Persian digits inside `reading_sessions.clientId`. Use
  `String.format(Locale.ROOT, …)` for identifiers, and `LocalConfiguration.current.appLocale()` for
  display dates.
- **`BringIntoViewRequester` fights `LazyColumn.animateScrollToItem`.** It was used for recitation
  follow-along; inside a lazy list two scroll owners compete and the list can jitter. The reader now
  scrolls explicitly and only when the reciting verse is **not** in
  `layoutInfo.visibleItemsInfo`, so a reader who is scrolling is never yanked back on every ayah.
- **Do not emit a surah plate at page boundaries.** With a continuous scroll that is pagination in
  disguise, and it was the exact thing being removed. A plate belongs where a surah *starts*
  (`ReaderItemsTest` pins this: al-Baqarah gets one plate across pages 2–5, not four).
- **Selection must be a set keyed by layer, not a boolean.** A single "selected ayah" cannot express
  "these two translations are selected but not the verse", which the planned three-translation +
  commentary layout requires. See D14.
- **Don't loosen the content DTO to make a test pass.** Defaulting `juz`/`hizb`/`rubElHizb`/`sajdah`
  turns a corrupt asset into a silently valid one (everything becomes juz 1). Only `translations` has a
  default, and only because the asset still emits the legacy `translationFa`.
- **Changing a layout invalidates assertions, not just screenshots.** Removing the page chrome broke
  `LocalizedAppTest` ("Page 1 of 5") and `PersianLaunchTest` ("صفحه"). Fix the assertion to pin the
  chrome that actually remains — never delete the test.
- **A translucent dock over scrolling text needs ≥ 98 % opacity, and "glass" does not come from the
  transparency.** At 92–96 % the page's Persian translation stayed **4 % legible** through the dock —
  measurable, and enough to read whole words under the nav icons, which looks like a rendering fault.
  Dark needed the same number (94 % left an 8-lum lift). The border, the 2 dp sheen and the shadow are
  what make it read as glass; the fill only has to occlude. **Measure the PNG, don't eyeball it** — a
  column/region histogram over `captureToImage()` output is the honest test.
- **A screenshot fixture that passes the same icon twice hides a glyph nobody ever sees.** The dock
  capture used `Icons.Filled.Settings` for both *History* and *Settings*, so the hand-drawn
  hand-drawn History clock was never rendered by any screenshot. Fixtures must mirror what the real
  screen passes — that is the whole point of a visual gate.
- **Persian «۱» is a single thin slanted stroke in every Arabic-derived face** (Scheherazade *and* the
  system face). In a 38 dp tile at 14 sp it reads as a smudge, not a numeral. The identity tile
  therefore uses the **UI face at 18 sp semibold**: the mushaf face is for scripture, chrome gets the
  UI face, and a lone numeral needs weight more than it needs calligraphy.
- **`sips --cropOffset` silently no-ops** for some crop sizes (it returns the full image). For
  inspecting a screenshot region, a 20-line Java `ImageIO` crop/upscale (or a per-region luminance
  histogram) is reliable and needs no dependency.
- **The manifest merger's `WorkManagerInitializer … no other declaration present` warning is spurious
  and the node is load-bearing.** `tools:node="remove"` on that meta-data *does* apply — check
  `app/build/intermediates/merged_manifest/debug/…/AndroidManifest.xml` and the
  `manifest-merger-debug-report.txt` (`REJECTED from work-runtime`) — and without it WorkManager
  initialises with the default configuration and silently ignores `HawraaApp`'s
  `Configuration.Provider`. Do not "fix" the warning by deleting the node.
- **A mirrored audio file can be perfectly good while its host's TLS certificate is expired.**
  `dl.meshkatsound.com` answered `invalid peer certificate: certificate expired: verification time
  … but certificate is not valid after …` while serving a genuine 12,651,123-byte `audio/mpeg`.
  Check the payload on its own (`curl -I` → `content-type`, `content-length`) before concluding the
  mirror is broken, then scope the bypass to that host
  (`--unsafely-ignore-certificate-errors=<host>`), never globally. The upstream certificate still
  needs renewing.
- **A juz file is not a verse file, and the difference is not cosmetic.** Substituting a whole-juz
  MP3 into a per-ayah queue makes the follow-along highlight point at a verse that is not sounding
  and makes the session recorder rewind to the juz's first verse. Either the edition is per-ayah or
  the UI says juz — there is no third option that is honest.
- **Calibrate a size estimate against a real file, not against a plausible bitrate.** `bitrate ×
  seconds` with an assumed juz length came out **40 % low** (77 MB against a real 12.65 MB per juz)
  because the assumed duration was 45 min and the file is ~70. A number printed on a download button
  that is 40 % wrong is worse than no number, because it is trusted.
- **`IntArray` has no `zipWithNext`.** The juz-table check ("strictly increasing") needs an explicit
  `for (index in 1 until size)` loop; the extension exists for `Iterable`, not for arrays.
- **A singleton that describes playback outlives the player it describes.** `Media3RecitationEngine`
  is `@Singleton`; its `ExoPlayer` is released with the screen that owned it. `play()` on a released
  engine built a *fresh, empty* player — no sound, no error, no state change — and `seekToIndex()` was
  `player ?: return`. Same shape in `PresetPlayer`: its `isPlaying` was set when a cue *asked* for
  audio and never re-read, so a Bluetooth drop, a focus loss or the old `ON_STOP` pause left the dock
  showing a pause icon over silent speakers and the first tap only corrected the flag. Both read as
  "the play/pause button is dead, I have to kill the app". Keep the facts needed to **rebuild** the
  player from the state (here: the armed queue, index and position), and derive "is it sounding" from
  the player — never from the request. Buffering counts as sounding; a cached `Boolean` does not.
- **A gate that rejects shipped code is worse than no gate.** `tools/verify-recitation-audio.py`
  required a literal `{ayah}` in every template, so it had been failing the Inoor Shakernejad entry
  (`{surah3}{ayah3}`) since 2026-11-16 and nobody ran it. It now fills the whole `AyahUrl` set. If a
  check's first output is "the thing it guards looks wrong", fix the check before you fix the data —
  and run the gate in the same session you change what it reads.
- **The mirror's audio check must not hunt for a frame sync across the whole header.** Scanning 4 KB
  for `0xFF` + three set bits accepts raw PCM by chance (about every 30 bytes), so "is this audio?"
  answered yes to almost anything — including a WAV that the archive mislabels `audio/mpeg`. The
  window is 16 bytes and the container is *named* (`mp3|wav|ogg|flac`), and the mobile gate accepts
  the same set. Two components disagreeing about what counts as audio means one is producing a false
  alarm, and false alarms get a gate ignored.
- **Two URL paths, only one of them consulted the mirror.** Recitation streamed from the bundled
  asset while guya streamed from `mediaEdition.urlTemplate` — and that field had to stay the upstream
  URL because it is what the backend *fetches from*. So pointing the media template at the mirror
  would have broken the mirror. `mirrorTemplate` exists because one field cannot answer "where do I
  get this?" and "where do I serve this from?" at once.
- **One asset entry per reciter, not per rendition.** `AudioAutoCache.editionFor(reciterKey, style)`
  resolves against the server's `reciterKey`, so an asset entry keyed `minshawi-mujawwad` matches no
  reciter and silently loses auto-cache. Minshawi's mujawwad is therefore catalogue-only — reachable
  from the downloads screen, not from the reader's voice chips.
- **A saved navigation state is filed under the `popUpTo` destination, not the one you leave.** The
  Home dock tab did `popUpTo(HOME){saveState = true}` + `restoreState = true`, so leaving the reader
  for Home filed the reader's stack *under Home* — and the next Home tap restored it, landing on the
  reader again. It was intermittent for the obvious reason: a saved stack is consumed by its first
  restore, so it broke on every *second* round trip. The fix is `popBackStack(HOME, inclusive =
  false)` + `launchSingleTop`, no save/restore at all (a dock tab is a floor, not a tab bar). Test the
  **whole** `currentBackStack`, not `currentDestination`: a stack of `[home, home, reader]` has the
  right top route for exactly one frame and the bug is invisible in a top-route assertion.
- **A dialog window inherits no `CompositionLocal`.** `GlassSheet` renders in its own composition, so
  a sheet built from `LocalHawraaTokens` fell back to the *default* palette — dark canvas, wrong
  accent — while every value at the call site looked right, and `captureToImage()` could not see it
  (it is another window). Any `CompositionLocal`-provided token a sheet reads must be captured at the
  call site and re-provided inside the dialog; and a sheet's body must be extracted into a plain
  composable so it can be staged directly in a screenshot test.
- **A frosted pane must not descend from its own backdrop source.** Frost samples the layer behind the
  pane; if the pane is inside that layer it samples a copy of itself one frame old, and the result is
  a halo no fill or blur radius can hide. This is why `SelectionActionBox` looked like flat grey glass
  in the body while the header looked like glass. Give the frame an `overlay` slot and mount floating
  chrome as a sibling of the scrolling content.
- **A page-furniture label cannot follow the locale.** The boundary rule's words are Persian and its
  arrow means "the reader carries on"; in `en` an LTR row flipped the two ends of the transition and
  pointed the arrow backwards — for the only readers who can read the label. Pin the furniture RTL
  (`CompositionLocalProvider(LocalLayoutDirection provides Rtl)`) and let the chrome follow the locale.
  Corollary: a `forward = direction != Rtl` flag computed *inside* a pinned subtree is dead logic —
  pass the direction the design actually wants and say so.
- **A quadratic arrow head renders as a parenthesis at 15 dp.** `quadraticTo` at the size a separator
  gives it produced `⊃`, not `>`. Two straight segments with `StrokeJoin.Round` read as an arrow at the
  same size. Check drawn marks at 4× before believing a screenshot at 1×: the `‖` replacement was
  "verified" once at 1× and was wrong.
- **A state flag with nowhere to render looks exactly like a missing state.** Two rounds went into
  "the verse spinner appears late" while `buffering` was being set correctly the whole time: the dock
  draws its row from `playingVerse` and a seal is only "active" when `playingElement` matches, so the
  flag was true and invisible. `publishNowPlaying` publishes nothing without a surah. Before tuning
  *when* a flag is set, check that something on screen actually reads it — and that the surface it
  needs (`playingVerse`, `playingElement`) is set in the same breath. The claim must also be
  **withdrawn** when the run turns out to be empty, or the spinner outlives the run.
- **A frosted pane over the mushaf paper is not the same pane as over the canvas.** `ScreenFrame`
  keeps the header and `overlay` outside the body's backdrop source, so frost there samples the
  **page** — cream in light mode. Frost tints alone leave white text on a pale sage field (~2:1); the
  notice card therefore adds `scrim` *under* its content. `GlassSurface` has no scrim to fall back on
  and would have been wrong for a card that must be read in four seconds.
- **`animateContentSize` + `weight` + `fillMaxSize` do not compose into a smooth resize.** The featured
  verse card stacked all three (plan 16 D86, then plan 19 D98/D103): the card held small, then **snapped**
  to full, the content **collapsed toward zero**, and the card's growth **pushed its scrubber sibling off
  the bottom edge** (the owner's two hypotheses, both real). `animateContentSize` lays content out at the
  *final* size and only reveals the box at the animating size, so a centred verse snapped and clipped; and
  a `weight`'d node that also animates its own size fights itself. The fix (plan 19 D105) is **one explicit
  `animateFloatAsState` height** on the glass (`contentHeightPx → slotHeightPx`), with `weight` used **only
  to reserve the slot** (so the scrubber is pinned and rides the card's bottom), the content measured with
  `wrapContentHeight(unbounded)` (so it never collapses to the clamped height), and the verse read from the
  **top** (D103). Match the chrome fade to the same duration so the whole open is one motion.
- **A `weight` slot only opens smoothly if the sibling it displaces collapses its HEIGHT.** Two residual
  Zen-open glitches, both caught by sampling frames (plan 19 D106): (1) on the first zen frame the
  `weight`'d box is measured *after* the flip, so `slotHeightPx` is still `0` and the card animates
  `content → 0` — a sudden shrink; fixed by a `slotHeightPx > 0f` guard that holds the natural height until
  the slot is known. (2) `AnimatedVisibility` with `fadeOut + slideOutVertically` fades the chrome but
  leaves its **layout height** until it is removed, so the card's `weight` slot stays fixed, then snaps —
  the card crawls then jumps. Fixed by adding `shrinkVertically`/`expandVertically` so the chrome's height
  animates and the slot opens smoothly, with the card tracking it (`animateFloatAsState` toward the slot).
  After this the card interpolates 740→772→1152→1944→2320→2412 — monotonic, no shrink, no flat hold.
- **To debug a Compose transition, drive it on the JVM and sample frames** — `mainClock.autoAdvance = false`,
  `advanceTimeBy(n)`, `captureToImage()` per step, then read the frames. Reasoning about modifiers missed
  what three captured frames showed in seconds (the hold-then-snap and the vanishing scrubber). A static
  reduced-motion capture proves the *resting* layout only; it cannot show a mid-animation glitch.
- A loader that "appears abruptly" is the same class of bug in time rather than space — an `if (waiting)`
  cutting one frame from a play triangle to a spinner; wrap the swap in `AnimatedContent` so it fades (D100).
- **Room's string defaults are quoted; a hand-written `ALTER` is not — and the migration verifier
  compared them verbatim.** `4.json` records `defaultValue: "'automatic'"` (quotes included, because
  that is what `CREATE TABLE` says) while the migration says `DEFAULT 'automatic'`, so v3→v4 reported
  every TEXT column as both MISSING and EXTRA. The migration was right; the verifier's
  `(table, column, affinity, notNull, default)` tuple needed the quotes stripped on **both** sides
  (`default_of`). First string default in the schema, so it had never been exercised.
- **A data-class default cannot reference a companion of a class defined later in the same file.**
  `HistoryUiState(selected = ALL_SEGMENT)` failed with `Unresolved reference` while `ALL_SEGMENT` lived
  in `HistoryViewModel.Companion`; the constant moved to a top-level `const val` in the same package.
  Cheap to hit, and the error points at the *use*, not the declaration.
- **A manual session must not "helpfully" autoplay.** A manual pattern owns no run at all: it owns a
  **sitting** and a place on the page. Loading a run "paused" looked equivalent and was not — it gave
  the preset a player, so every play tap had to tear the session down to hand the engine over, which
  is exactly why the seal vanished the moment the reader listened to a verse. The session is now a
  separate `manualPreset` field, and `activePreset` stays strictly "an automatic run".
- **A mark is a *close*, not a widening.** Every other event widens the range (that is what makes
  "how far did I get" monotonic), but the mark is a statement that an interval ended — so it sets the
  end and finalizes, and the session ends with it. Reusing the widening rule would have kept growing a
  row the reader had already declared finished.
- **A manual row's duration is wall clock, not playback time.** Nothing ever plays in a manual
  session, so `finalize`'s running-gap billing is zero and a twenty-minute recitation would be filed
  as «۰ ثانیه». `mark` bills the span between the row's start and the mark instead.
- **The manual mark's target is a position, not a playback fact.** The rule is fixed and the page
  moves under it, so the view model takes the verse the screen says the line is crossing. Preferring
  the sounding verse (round 11) made the control contradict itself: the reader could line up a verse
  and have a different one recorded because audio happened to be running.
- **The rule is a boundary: mark the verse *above* it.** Handing `mark` the verse under the line
  records one verse too many, and — worse — makes "select the pattern and tap" look like a recitation.
  The screen passes the previous verse (`previousVerseItem`, indexed off the flat verse list so it
  crosses surah and page edges correctly), and `mark` returns `null` when that verse is before the
  session's start. One full verse behind the reader is the whole gate (D121).
- **Only a finished pattern is a history row.** Two leaks made the list unusable: a page turn opened a
  *reading session* row, and a preset run that was stopped half way was archived as "partial". Now the
  reader's ledger is one session per visit and never reaches history, and `finish(completed = false)`
  **deletes** the sitting. `observeHistory` filters `completed = 1` as a second line of defence —
  older rows and recovered (abandoned) sittings are evidence for a crash report, not recitations.
- **"Continue" must resume the *pattern*, not the page.** A route carrying only `page`/`surah`/`ayah`
  lands the reader on the right verse with nothing playing, which is not continuing anything. The
  route carries `preset=…` and `ReaderViewModel.resumePattern` starts it — and it reads the preset
  from the repository, because a route-driven resume can run before the UI's preset list is collected.
- **Deleting a synced history row locally does not delete it on the server.** `preset_sessions` rows
  are pushed by `PresetSync`, and `presetSession/delete` is still only a plan (backend plan 05 BD8).
  This is invisible today because nothing pulls preset history *down* — History reads one local DAO —
  but the moment a history-restore read lands, a locally deleted row reappears. Ship the delete act
  before the restore act.
- **"Close the open sitting" is not a safe operation — close the *named* one.** Every teardown is
  asynchronous: a translation one-shot finishing, a stop, a pattern change, the screen being popped.
  A `finish` that acts on "whatever is open" reaches the row that is open *when it runs*, not the one
  the caller meant, so a late close from a session the reader already replaced deletes the newer row —
  and, because an unfinished sitting is deleted rather than archived, the history with it. That was
  the real cause of the manual bar vanishing once without a tap. `finish` now **requires** the
  `clientId`; the reader keeps `runSittingId`/`manualSittingId` and replaces a pattern by closing the
  old row *by name* in the same suspend sequence as the new `start` (`closeOpenSittings()`).
- **A "hand the engine over" path must not end the *other* kind of session.** `onPlayElement` calls
  `onExitPreset()` when it arms a translation one-shot; while that call also ended the manual session,
  tapping a translation's play button could silently conclude the reader's manual recitation. Leaving
  a *run* says nothing about a *session*: they are separate fields with separate lifetimes.
- **The selection box is a question, not a toolbar.** It closes on the answer (any preset tap) and its
  only other control is a close button at the start edge. Adding a second kind of action to it (the
  old trailing download bubble) made a verse-scoped question look like a page-scoped toolbar, and the
  row stayed on screen over the verse the reader had just chosen.
- **A manual pattern's arrangement is its *text steps*, not a second field.** The temptation is a
  `layers` list "because a manual pattern has no recipe" — but a preset's panes have only ever been
  its ordered `translation`/`tafsir` steps, and `PresetSequenceBuilder` already ignores a manual
  pattern's steps on purpose. Adding the field would create two representations that disagree for
  every automatic pattern (whose arrangement *is* its recipe) and a second thing to keep in sync on
  every save. The honest fix is a predicate (`PresetStep.arrangesPage`) and one projection
  (`PageLayout.fromPreset`), which is what D124 did. Backend plan 06 (BD16–BD21) exists because the
  same reasoning has to hold on the server.
- **A mode switch must leave the recipe where it is, even when the manual editor can't show it.**
  Switching automatic → manual keeps `ayah`/`silence` steps in the list (D111), so the manual editor's
  rows are a *filtered view* of `steps` — and reordering has to swap a pane with its nearest **pane**,
  not with whatever step happens to sit next to it. `PresetEditorUiState.movedLayer` does that, and
  `PresetArrangementEditorTest` pins it with an interleaved recipe.
- **A manual session's voice is the reader's *selected* voice.** An automatic run hands its voice to
  the player; a manual pattern has no player, so the only way "this pattern recites in X's voice" can
  be true is to apply the pin to the settings when the session opens (and skip it for a juz-only
  voice, which cannot start at an arbitrary verse). That is also why the sitting records the resolved
  voice: "continue from here" restores what was heard, not what the preset still says.
- **A default ambient bed at level 0 is not a default — it is silence.** `shouldAmbientPlay` treats
  level 0 as *off*, so choosing `DEFAULT_TONE_ID` without also choosing a `DEFAULT_TONE_LEVEL` makes
  the "default bed" inaudible and the bug look like "the tone does not play". `audioEffects` maps an
  absent level to `DEFAULT_TONE_LEVEL` (25) and `AudioEffectsState`'s own default follows it, so the
  pre-load state cannot contradict what is stored. `normalizeTone(null) == 0` stays true — the
  install default lives in the repository, not in the pure parser.
- **A "juz-only" claim about a shipped voice is a bug with a long tail.** "Shakernejad has no per-ayah
  source" was true for one day in November and survived for three weeks in five comments and three
  test fixtures, which taught the *next* reader that the default voice is juz-granular — while the
  catalogue had already moved him to `shakernejad-murattal-ayah-1014`. Test fixtures for the juz
  branch use a synthetic key (`juz-only`, `minshawi`), never a real shipped reciter, and the branch
  itself stays: it describes a source *format*, not anyone in the catalogue.
- **The four install defaults are one decision, so they are one test.** Dark theme, forest bed at 25 %,
  Ansarian + Maleki (the dual layout) and no pinned reciter (the catalogue default answers) are the
  owner's list; `a_fresh_install_opens_on_the_owner_defaults` fails if any of them drifts. Three of the
  four were already correct and nobody had noticed they were unguarded.
- **"Uninstall and reinstall" is not a clean install — `allowBackup` restores the DataStore.** The
  owner changed the default bed, reinstalled, and still heard the old one: `hawraa_settings` (with
  `ambient_tone_id` in it) is restored from Auto Backup, so a changed default reaches a *new* device
  and never a phone that has backed the app up. A changed default needs a one-shot migration
  (`AMBIENT_DEFAULTS_VERSION` + `ambientChosenKey`), not just a new constant — and the migration must
  skip any reader who has actually chosen (`applyAmbientDefaultsMigration`). Do not solve this by
  turning backup off: the same file holds the reader's language, theme and layout.
- **Judge the active bed by its label, not by ear.** The forest recording is a deciduous forest with
  wind and birds in it, so it reads as wind or ocean to a listener expecting jungle; the ambient sheet
  highlights the active row and the player labels it, which is the only trustworthy answer.
- **A full recompile (`--no-build-cache` / `--rerun-tasks`) surfaces pre-existing warnings that an
  incremental build hides.** The support-ask gate run showed one `Icon.kt:403` `HelpOutline` deprecation
  that has nothing to do with the feature — it only re-appears because the whole module is recompiled.
  Classify with `git diff`/`git blame` before touching it. Here the recommended
  `Icons.AutoMirrored.Rounded.HelpOutline` **does not exist** in this icon set (the switch fails to
  compile), so the warning cannot be cleaned without changing the glyph — leave it, and say so, rather
  than silently bundling an out-of-scope edit into the feature diff.
- **The support ask's cadence is one stamp, not two.** Stamped when the banner *appears*, not when it is
  dismissed (D1). A separate "dismissed at" clock can drift against a "shown at" clock and re-nag inside
  the window; one timestamp cannot disagree with itself. The shell must evaluate it for **every** reader
  in the app shell (signed-in *and* guest) — gating `evaluate()` behind `AuthState.SignedIn` silently hid
  the ask from guest installs.
- **Clickable links in Compose 1.12.1 are `TextLinkStyles` + `linkInteractionListener`, not the old
  names.** The stable API is `LinkAnnotation.Clickable(tag, styles: TextLinkStyles?, linkInteractionListener)`
  with `TextLinkStyles(style = SpanStyle(...))`, rendered in a plain `Text` (which handles the tap — no
  `ClickableText`, which is deprecated and would break the zero-warning gate). Guessing `LinkStyle` or an
  `onClick` param does **not** compile here; the type is `androidx.compose.ui.text.TextLinkStyles`.

## 11. Conventions (condensed — full rules in `../AGENTS.md`)

Offline-first local write; record every session; append-only after finalize; `clientId` idempotency;
integer seconds / epoch millis; no color literals outside `ui/theme/`; no user-facing string outside
resources; no hardcoded layout direction; pure logic in `domain/` (no Android imports); single-owner
repositories/services (screens never touch DB/network directly).

## 12. Doc map & precedence

| File | Role |
|---|---|
| `../AGENTS.md` | sector rules / conventions |
| `docs/summary.md` | this file — orientation & ground truth |
| **`docs/DESIGN.md`** | **the UI/UX contract — read before any UI work** (colour, type, geometry, glass recipe, motion, every component, Do/Don't, enforcement) |
| `docs/plans/NN-*.md` | roadmap **and** progress record — update after every small task (04 = audio from our backend, 05 = Inoor voices, 06 = origin fallback, 20 = preset modes & history, 24 = support ask, 25 = install defaults) |
| `docs/prompts/01-*.md` | the original user brief(s) — the "why" |
| `../../AGENTS.md` | root product invariants |
| `../../docs/ROADMAP.md` | cross-sector phased plan |

Precedence: **code > plan > AGENTS.md > docs.** Where this summary and the code disagree, the code is
right and this file is a bug — fix the file.
## Release & store publishing (2026-12-21)

First public release prepared for CafeBazaar (and the same build for Myket / Google Play):
`versionCode 1`, `versionName 0.1.0`, package `ir.hawraa.quran`. The release is signed with a
dedicated RSA-4096 keystore at `~/.hawraa/keys/hawraa-release.jks` (alias `hawraa`, SHA-256
`DB:65:7F:…:D8`); Gradle reads `keystore.properties` (gitignored) or `HAWRAA_*` env vars and
`build_release.sh` now fails on an unsigned APK instead of falling back to the debug key. The
release-only `network_security_config.xml` was narrowed to the single production backend host.
Store listing copy (fa/en, within CafeBazaar's 60/800-char limits), 512 icon, eight 1080×1920
screenshots with Persian Estedad captions, and the Pishkhan API client live under `store/`.
Full process and cross-store rules: `docs/RELEASE.md`. The Pishkhan publisher API answered
`403 Access is Denied` from the preparation network (non-Iranian egress), so app creation must
run from an Iranian connection or in the Pishkhan panel.

### Submitted to CafeBazaar (2026-12-22)

A freshly issued publisher token worked: `POST /v1/apps/` answered `201` and created
`ir.hawraa.quran` with **v0.2.0 (versionCode 2)** — narrowed built-in presets, crimson default
diacritics, the quickMove compass redesign and the new launcher icon — submitted for review
with `auto_publish: true` (public page goes live on approval; it 404s while in review). The
call also issued the app token, saved to `~/.hawraa/cafebazaar-app.token`, used by
`publish_cafebazaar.py status/release` for later versions. Confirmed API schema: required
multipart fields are `apk`, `category_id` (مذهبی = 42), `name_fa`, `description_fa`,
`short_description_fa`, `email`, `icon`, `screenshots`; every screenshot must be ≤ 1 MB, so
`make_store_assets.py` now writes dithered 256-colour PNGs (140–300 KB) and screenshots were
re-captured from the 0.2.0 build before composing. First-release `changelog_fa` is null — the
create endpoint takes no changelog; later releases set it via `commit`.

### Listing copy refresh (2026-12-22, evening)

Owner-supplied copy replaced the store texts: names «قرآن حوراء» / «Hawraa Quran», new
short/full descriptions in both languages (`store/cafebazaar/listing/`). CafeBazaar caps the
Persian full description at 800 characters, so `description-fa.txt` is a 794-char cut of the
owner's 1,746-char text (verbatim in `description-fa-full.txt`, for stores without the cap);
the English text (2,021 chars) is kept as written. Current per-slide screenshot captions and
file paths are listed in `store/cafebazaar/listing/screenshot-captions.md`. Applying the new
copy on CafeBazaar needs a panel edit (`PUT /api/apps/{package}/basic-info/`), which needs a
fresh Pishkhan login — the panel session token had expired by the evening.

### Store screenshot set v2 (2026-12-22, night)

Owner-supplied nine-slide captions replaced the store screenshot set (`SLIDES` in
`store/tools/make_store_assets.py`, now 01-home … 09-quick-move; `09-quick-move.png` added to
`listing.json`). Three raw captures were added/updated:

- `reader-live-seal-dark.png` (`ReaderScreenshotTest.reader_live_seal_verse_dark`) now shows the
  sounding verse's live seal with the floating preset window open over it.
- `settings-dark-reading-box-fa.png` (`SettingsScreenshotTest.settings_dark_reading_box_fa`):
  dark settings scrolled to the live reading box and the six-face gallery.
- `quick-move-modal-fa.png` (`QuickMoveScreenshotTest.quick_move_modal_fa`): the quick-move sheet
  as a modal over the reader — scrim + real `GlassSheetSurface` + `QuickMoveSheetContent` tabs +
  atlas. `GlassSheetSurface` and `QuickMoveSheetContent` were extracted from `GlassSheet` /
  `QuickMoveSheet` so the modal capture is the real surface (a `ModalBottomSheet` window is not
  visible to `captureToImage()`).

All slides are 1080×1920, ≤ 1 MB (112–300 KB), and the caption table lives in
`store/cafebazaar/listing/screenshot-captions.md`.

### Applied on CafeBazaar (2026-12-22, night)

Panel login (`POST /api/sessions/` + SMS code) succeeded. `PUT /api/apps/ir.hawraa.quran/basic-info/`
now carries the owner's copy: names «قرآن حوراء» / «Hawraa Quran», short descriptions 50 / 78
chars, Persian description 780 visible chars (794 with line breaks), English 1,998 visible chars
(2,021 with line breaks). Descriptions must be sent as HTML `<p>` paragraphs — the panel's editor
is contenteditable and the server flattens raw newlines to spaces. The nine new screenshots
(upload → `PUT /apps/ir.hawraa.quran/screenshots/` with `type: "new"`) replaced the old eight;
the app remains «در صف انتظار» (in review queue). Panel API details are in `docs/RELEASE.md`
§5.4.

### Release 0.3.0 prepared (2026-12-23)

Version bumped to **0.3.0 / versionCode 3** (`app/build.gradle.kts`, `listing.json`). Release notes
in Persian and English (`release-notes-fa.txt` / `release-notes-en.txt`, `changelog_fa/en` in
`listing.json`) cover guest listening without an account, the retuned built-in presets
(automatic Shakernejad → Maleki → Ansarian; manual with page arranged Ansarian → Maleki), and the
retired bare Default layout row. Ready to build and submit with
`publish_cafebazaar.py release --auto-publish --rollout 100`.
