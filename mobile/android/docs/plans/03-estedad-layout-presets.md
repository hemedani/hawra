# Plan 03 — Estedad, RTL fidelity, full-bleed mushaf, layout presets, preset v2, demarcation

> **Status:** implemented and verified on the JVM (2026-11-28) — awaiting the owner's on-device pass (G3). This file is both the roadmap and the work record.
> **Sector:** `mobile/android/` · **Brief:** [`../prompts/03-estedad-layout-presets.md`](../prompts/03-estedad-layout-presets.md)
> **Look contract:** [`../DESIGN.md`](../DESIGN.md) (amended in the same pass as the code).
>
> **Discipline:** tick a box and append a progress entry after each small task. A task is not done
> until `./gradlew assembleDebug` passes with zero Kotlin warnings, the touched tests pass, and a
> Robolectric screenshot has been rendered and inspected in both themes (and both locales where the
> change is directional).

---

## 1. Goal

Seven things the owner asked for (prompt 03 items 1–7), each ending up implemented or explicitly
retired:

| Brief | Outcome |
|---|---|
| 1 RTL fidelity under English | reading surface stays RTL; chrome follows the locale |
| 2 Estedad face | Persian UI/content face + ayah numerals; symbol placement fixed |
| 3 Full-bleed mushaf | the page fills the screen and scrolls under the header |
| 4 Layout preset + vertical rail | one preset arranges verse + N translations + tafsir, each layer labelled vertically with audio/text icons |
| 5 Play follows the layout | tapping a verse + play runs the active layout's recipe, including spoken audio |
| 6 Audio preset v2 | per-step reciter / spoken-audio edition / repeats / verse-length pauses |
| 7 Demarcation + dynamic header | page badge (Uthmani numerals), hizb/rub'/juz start-end bands, header updates on scroll |

## 2. Decisions (binding for this plan)

| ID | Decision | Why | Cost if wrong |
|----|----------|-----|---------------|
| D33 | **Estedad replaces Vazirmatn as the Persian face** (chrome + reader content + ayah numerals). Bundle Regular/Medium/SemiBold/Bold TTFs (OFL 1.1, `assets/licenses/Estedad-OFL.txt`); `ui/theme/Fonts.kt` exports `Estedad`; Vazirmatn is removed from `res/font`. | Owner named the face explicitly; one Persian face keeps the type system honest. | Reversible: restore the four files + one `val`. |
| D34 | **The verse block is always RTL.** The whole block — ayah number, Arabic pane, every translation/commentary pane — is composed under `LayoutDirection.Rtl` regardless of the app locale; only chrome (header, dock, action box) follows the locale. The **ayah number sits at start (physically right)** and the **ayah symbol (Rub el Hizb) at end (physically left)** in both locales. | Brief 1 + 2. Persian/Arabic content direction is a property of the content, not of the app language (root invariant 6). | None — the placement is a constant, not a locale branch. |
| D35 | **Full-bleed reader.** The opaque `page` surface fills the screen edge-to-edge; the mushaf scrolls **under** the floating frosted header (top `contentPadding` = measured header inset); the glass rim + side margins around the pane are retired. Dock clearance unchanged. | Brief 3 overrides "the page floats" for the reader only. | Reversible by restoring the rim Box; header already samples the body backdrop, so frost keeps working. |
| D36 | **A preset *is* a page layout.** Its ordered steps define both display (distinct layers in order: verse, each translation key, each tafsir key — `silence` displays nothing) and playback (full recipe with repeats/voices/pauses). The reader picks an *active layout preset* (header action → glass sheet, incl. "Default"); the choice persists in DataStore. | Brief 4 + 5 "sync with audio preset" — one source of truth cannot drift from itself. | If the owner later wants display≠audio, add a per-step `onPage` flag; the model is additive. |
| D37 | **PresetStep gains three optional fields**: `reciterKey` (which voice recites this AYAH step), `audioEditionKey` (which spoken media edition narrates this TRANSLATION/TAFSIR step), `pauseFromVerse` (a SILENCE step whose length ≈ the tartil of the verse — resolved at play time from the last recitation's real duration, falling back to `gapMs`). Backend `presetStep_pure` + `presetInput.ts` extended in the same pass (Lesan validates strictly — an unlisted field 501s the whole call). | Brief 6. The example recipe (Shakernejad ×2 → Ansarian → pause → Al-Mizan → pause → Parhizgar → Maleki) must be expressible and survive sync. | Extra fields are optional everywhere; old rows keep working. |
| D38 | **Content v2 registry.** The asset grows a `layers` array (key, kind, nameFa/En, audio hint) and per-verse `commentaries`. Bundled for pages 1–5: translations `fa.ansarian` (existing), `fa.fooladvand`, `fa.khorramshahi` (Tanzil), tafsir `ar.muyassar` (Quran.com / King Fahd Complex). A Persian tafsir (e.g. Al-Mizan tr.) arrives later via the **drop-file contract** (`tools/content/tafsir-<key>.txt`, same shape as the guya audio contract) — no unlicensed text is scraped. | Brief 4/6 need ≥2 translations + a tafsir *now*; licensing discipline says the tafsir the owner named is not openly licensed. | Adding `fa.mizan` later is a builder run + registry entry, no code change. |
| D39 | **Inline demarcation, continuous scroll kept.** `ReaderItems` emits `PageMarkerItem` (page number in Uthmani-script Arabic-Indic digits, set in the mushaf face), `JuzMarkerItem` (start/end), `HizbMarkerItem` (start; rub' quarters noted), derived from the per-verse juz/hizb/rubElHizb data already in the asset. The header overline becomes dynamic: surah · page · juz · hizb, updated from the first visible item. | Brief 7 overrides "no page furniture"; the no-surah-plate-at-page-breaks rule stays (a marker is not a plate). | `ReaderItemsTest` + launch assertions updated to pin the new chrome. |
| D40 | **Vertical layer rail.** Each translation/commentary pane gets a narrow gutter on its **end side** (physically left in the always-RTL block) with the layer name rotated 90° plus small icons: kind (translation/tafsir) and audio-vs-text (verified media edition for this key ⇒ audio, else TTS-only text). | Brief 4. The rail is how a dense multi-layer page stays readable. | Rail width/visibility is one geometry token; can be switched off in reading settings later. |
| D42 | **Round 2 — the reader header carries only the `layout` bubble** (plus back). Settings, the player-expand bubble (the "blurs the whole page" icon) and the page-download bubble are removed from the header: settings live on the dock's Settings tab, downloads on the Downloads screen, and the player opens from the dock row. | Owner brief item 1 (round 2): two of the three were unidentifiable or inert from the reader. | Reversible: the callbacks stay bound in the ViewModel. |
| D43 | **Round 2 — rail icons are Phosphor duotone** (MIT, © 2023 Phosphor Icons; vendored as `ui/components/RailIcons.kt`, licence in `assets/licenses/Phosphor-MIT.txt`): translate / book-open-text for the kind, speaker-high / text-aa for audio-vs-text. Chrome keeps Material Rounded; the rails use the softer two-tone family. | Owner brief item 4 (round 2): "find an icon pack with a soft, appealing design". Phosphor is MIT (safest licence found; Majesticons is free but CC BY 4.0 with attribution, Solar is paid for commercial). | One file to swap; `IconCatalogTest` untouched. |
| D44 | **Round 2 — the number returns inside the shamsa, and the pair sits at the LEFT in both locales.** The standalone start-edge numeral (D34) is retired; `AyahOrnament(number)` is the block's end-edge (physically left) unit, numeral set in Estedad. | Owner brief item 2 (round 2) supersedes round-1's right placement. | `AyahNumber.kt` deleted; restoring the old look is one Row reorder. |
| D45 | **Round 2 — Iranian-Islamic separators, two scales.** `VerseDivider`: slim, centred, ~40 % width — a khatam diamond between hairline wings — between the verse and each spoken layer. `BoundarySeparator`: full-width hairline with the label in a **double-hairline frame** (corner ticks + flanking diamonds) for page/juz/hizb/rub'; page numerals stay Uthmani-script in the mushaf face. A juz or hizb boundary is **one** separator carrying end+start (`MarkerItem.endValue`), not two stacked. | Owner brief items 3 + 5 (round 2). | Rendering-only change; marker data/tests keep their shape. |
| D46 | **Round 3 — the rails show in the default arrangement too.** Under the shamsa, the strip of the *shown* translation (first registry layer) renders even with no layout preset; rail icons are 20 dp (was 15). The rotated name lays out with `requiredSize` — a plain `size` is clamped to the railWidth slot and ellipses the label to a sliver before rotation. | Round-3 item 1: "new icons is not shown" — they only existed inside an active layout, at a size that vanished on device. | Reversible: one state field + one size token. |
| D47 | **Round 3 — boundary separators carry full Estedad labels centred ON the line.** Page: «صفحۀ N-1 ‖ صفحۀ N · جزء J · حزب H» (first page has no ‖ head); juz/hizb: end ◆ start; rub': quarter name. All Estedad (`labelMedium`), vertically centred on the full-width hairline, inside a simple Iranian cartouche: double rounded rule + a diamond knot at each corner + flanking diamonds on the line. The Uthmani-script numeral (`toArabicIndicDigits`) is retired with the rosette it served. | Round-3 item 2, verbatim. | The helper stays in git history; restoring the printed idiom is one label swap. |
| D48 | **Round 3 — the verse divider is wide, with different motifs at its two ends.** Full block width: khatam star at the start, boteh (paisley) at the end, three-diamond cluster at the centre, one 45 %-alpha `mark` hairline tying them. The motifs are separate Row members, not pixels inside the wings — an RTL row mirrors its children, and a motif drawn at a canvas's local origin would otherwise land in the wrong half. | Round-3 item 3. | Drawing-only; the composable boundary is unchanged. |
| D49 | **Round 4 — a layer's name rides the rule above its own pane, horizontally, and loses its kind word.** The 26 dp rotated gutter strip is retired (`LayerRail.kt` deleted). `VerseDivider` gains `label`/`kind`/`narrated`: khatam at the start, hairline, then at the **end** the kind mark, the name in Estedad (`bodySmall`, 13 sp) and the medium mark, closed by a boteh. The rule takes the **same horizontal padding as the pane** (`translationIndent` / `spacing.xs`), which is what actually fixes the owner's complaint — the old label could never align with the text because it lived in a column of its own. `PageLayer.shortName()` strips the leading kind word and a language parenthetical: «ترجمه انصاریان» → «انصاریان», «Tafsir Muyassar (Arabic)» → «Muyassar». | Round-4 items 1 + 2, verbatim ("not properly aligned … remove it from the left … change 'Ansarian Translation' to 'Ansarian'"). | Reversible: one composable parameter set; the rail file is in git history. |
| D50 | **Round 4 — the reading surface draws its own mark set; the Phosphor pack is deleted.** *(Superseded by round 8 D68: the kind/medium glyphs were retired with the rule's play seal; `ReaderMarks.kt` is gone.)* `ui/quran/ReaderMarks.kt` defines `TRANSLATION` (open book), `TAFSIR` (book under a lamp), `NARRATED` (voice leaving a dot), `WRITTEN` (qalam) — round-capped strokes, `reader.markSize` 15 dp, gold for the kind and for narrated, quiet `translation` ink for written. `res/drawable/ph_*.xml` and `assets/licenses/Phosphor-MIT.txt` removed with D43's licence. | Round-4 item 3: "the icons are not displaying correctly … design a unique, custom set … smooth, appealing". A duotone pair collapses at 15 dp, and "text-aa" is literally two letters. | Chrome keeps `ICON_GLYPHS`; restoring a pack means re-adding one file and one licence. |
| D51 | **Round 4 — Iranian-Islamic restyle of the page itself.** (a) `MushafBanner` becomes a **tazhib cartouche**: the name in a pointed, tinted, double-ruled tablet, «سورۀ N» / «جزء N» in smaller tablets on the same axis, a double rule with a diamond knot between them, a terminal knot at each margin — the full-width tinted band is retired and the tint fills the cartouche's own outline (a rectangular fill behind a pointed tablet gives the whole plate away). (b) `BoundarySeparator`'s rounded double rule becomes a pointed cartouche on a double hairline. (c) `PageFrame`: a double gold jadval fixed to the viewport, drawn behind the scroll and fading at both ends so it never meets the header or the dock at a hard corner. All motifs move to `ui/quran/Ornament.kt`. | Round-4 item 4: "shift the overall vibe … Iranian-Islamic art — surah names, separator lines, page borders". | Rendering-only; the old band is one composable away. |
| D52 | **Round 5 — a boundary is a crossing, not a string.** `BoundarySeparator(label: String)` becomes `BoundarySeparator(text: BoundaryText)`: `BoundaryText(from, to, context)` keeps the two ends of the transition apart so the separator can *draw* the crossing instead of typing it. The `‖` is retired — it was a break symbol on the one line whose job is to say the reader carries on — and replaced by `Ornament.pageTurn()`, a hairline shaft with a two-segment rounded chevron head (a quadratic head rendered as a parenthesis at 15 dp). The whole row is wrapped in `LocalLayoutDirection provides Rtl`: the furniture's words are Persian, its order is RTL and its arrow points the way the reader reads, so letting it follow the locale would flip the ends and point the arrow backwards for the only people who can read it. `ReaderGeometry` gains `boundaryArrow` 15 dp + `boundaryArrowGap` 6 dp. | Round-5 item 1, verbatim ("This symbol is not good `‖` … something like `->`"). | Reversible: the arrow is one composable and the old label was one string. |
| D53 | **Round 5 — the selection action box is real glass, and it lives outside the body.** `SelectionActionBox` moves from `GlassSurface(strong = true)` to `FrostedSurface(softElevation = spacing.sm)`, matching the header and the dock. `ScreenFrame` gains an `overlay` slot invoked after the header/subHeader, and the reader puts the action box and the layout sheet there instead of inside the body — a `backdropSource` descendant would composite a copy of the page that *contains itself*, which is why a frosted pane nested in the scroll content can never look like the header. | Round-5 item 3, verbatim ("the floating windows above it is not glassmorphism like the page header or app dock"). | Additive: the slot defaults to null; the other four screens are untouched. |
| D54 | **Round 5 — the quick-move atlas: one thumb on a map of the book.** A `quickMove` header bubble opens a sheet built on `MushafAtlas`, an immutable index derived from the bundled pages: `stops` (page, juz, hizb, surah, ayah per page), `SurahSpan`s, and `juzStartIndex`/`hizbStartIndex` ladders, all built once and remembered. The body is a **three-band atlas** — 114 surahs, 30 juz, 60 hizb, each band drawn at its *true* boundary proportions from the real index, not evenly divided — under a page ruler with a diamond-pinned needle and a halo at the current page; below it a scoped **ayah ribbon** for the surah the needle is over, four live coordinates (page · surah/ayah · juz · hizb) and one button naming the destination page. Drag anywhere on a band to scrub (`awaitEachGesture` + `awaitFirstDown`, RTL-aware fraction). Every ink comes from `LocalHawraaTokens`, not `LocalQuranColors`: the sheet is shell, not paper, and `hairline` is a dark ink meant for a light page. `GlassSheet` also learned to capture and re-provide seven design locals (`tokens`, `glassColors`, `quranColors`, geometry, dark theme, motion, haptics) because a dialog window inherits **none** of them. | Round-5 item 4, verbatim ("move between Surah, Aye, Hezb, Juz, Page … entirely innovative … no help documentation"). | New files only (`MushafAtlas.kt`, `QuickMoveSheet.kt`) + `AtlasGeometry`; the sheet closes to nothing and the header bubble is one call site. |
| D55 | **Round 6 — the atlas gets a command line.** `domain/quran/MoveQuery.kt` is a pure parser over `MoveBook` (114 surahs, 604 pages, 30 juz, 60 hizb): `115`→page, «نجم ۱۲»/`53:12`/`53 12`→verse, «کهف»→surah, «صفحه/جزء/حزب/آیه N»→that scale (a bare «آیه ۵» means the surah under the needle), and a **bare number is a page that offers its other readings** — page, juz, hizb and surah, only those in range, as pills. Names fold first (diacritics, tatweel, ZWNJ, hamza forms, Arabic yeh/kaf, Persian/Arabic-Indic digits, the transliteration article) and then score exact → prefix → containment → edit distance, ties to the earlier surah. `QuickMoveState` holds the query, the page and the verse so the field and the map are one position seen twice: a keystroke moves the needle and the ribbon, a drag **clears the text**, and an unreadable query leaves the needle alone and dims the action. `MoveNote` states the rule live — hint + three tappable examples when empty, the resolved destination when understood, the question when ambiguous, the reason when impossible. `MushafAtlas` gains `indexOfPage` and a lazy `book`; `AtlasGeometry` gains `searchHeight` 46 and `optionHeight` 32; the sheet header loses its subtitle because the field now says more. | Round-6 owner brief, verbatim ("if a user types 115 … if they type Najm 12 … if a number less than 60 is entered, an attractive selection menu … synchronized with the sliders … an engaging hint and a brief explanation"). | New files + two tokens; the map, the bands and the button are untouched, and an empty field behaves exactly as round 5 did. |
| D56 | **Round 7 — a completely new verse-number element, `MahiMark`.** `ui/quran/MahiMark.kt` replaces `AyahOrnament` **on the reading surface**: a drawn Persian numeral (Estedad, `tnum`, `toPersianDigits`) in a clear **rounded chamber** with **khatam corner ticks** + one **hairline sine-wave rim** (`Ornament.mahiCradle`, reusing `khatam`/`diamond`/`wavePath`) — Iranian-Islamic art + the app's wave/fish motion language. **Large numbers no longer spill:** `mahiNumberScale(label)` shrinks the numeral (1→1.0, 2→0.92, 3→0.78, floor 0.72) and `reader.ornamentDigitExtra` widens the chamber per extra digit (max ayah 286). State contract kept: unfilled `ornamentRing` / selected `mark` / playing `accent`, selection outranks playback, `reader.ornamentSize`, physically-left both locales. **Motion:** `useMotionEnabled`; static rim; only the reciting verse drifts rim phase (`rememberWavePhase`); no numeral animation. No new colour/font. `AyahOrnament` retained for the player card. | User round-7: "design a completely new element … large number spills … Iranian-Islamic art … waves and fish." | New file + `mahiCradle` + 2 tokens; one call-site swap; `AyahOrnament` untouched. |
| D57 | **Round 7 — translation headings smaller.** `VerseDivider` layer-name label `bodySmall` → `reader.dividerLabelSp` (**11 sp**, Estedad, `letterSpacing=0`); marks/structure unchanged. **Font note:** user suggested "Ansariyan/Maleki"; no such *font* is bundled (only **Estedad** + split Scheherazade scripture; "Ansarian"/"Maleki" are translation names) and none can be fetched offline → reduce size + keep Estedad. | User round-7: "headings for translations are too large; reduce (perhaps Ansariyan/Maleki)." | One token + style; no new asset. |
| D58 | **Round 7 — cleaner, more distinct verse framing (revised).** The **verse frame wraps the Arabic pane AND the verse-number marker** as one unit: 1 dp `hairline` + `radius.lg`, **verse number vertically centred**; `MahiMark` inside the frame. Translations are **unframed** (the named `VerseDivider` rule separates layers); `reader.layerSpacing` between stacked layers; `VerseDivider` + `translationIndent` unchanged; selection/playing wash + edge bar drawn over. | User round-7: "remove border on translations, apply to Arabic; vertically center verse number; border encompasses verse number." | `Pane` `framed` removed; verse `Row` framed; `layerSpacing`. no new colour. |
| D59 | **Round 7 — surah names follow the app language (bug fix).** `SurahInfo.displayName` read JVM `Locale.getDefault().language`, but `LocalizedApp` applies per-app language to `LocalConfiguration`/`LocalContext` and **never mutates `Locale.getDefault()`** → Persian app showed English names in the **page header** and **surah separators**. Fix: `@Composable displayName()` reads `LocalConfiguration.current.appLocale()` (same source as `stringResource` + `ReaderScreen.persian`); `fa→nameFa`, else `nameEn`, **blank falls back** to the other; pure `displayName(languageTag)` kept. | User round-7: "surah names always English in Persian app (header + separators)." | `SurahName.kt`; both call sites unchanged. |
| D60 | **Round 7 — create a new playback preset from the Quran page.** Reader layout sheet adds **"create new layout"**; opens `GlassSheet` hosting `PresetEditorBody` (extracted from `PresetEditorScreen`) + `PresetEditorViewModel`, **all** editor options; on save **activates** it (`createdClientId`→`onSetLayout`). | User round-7. | `PresetEditorBody`; `PresetEditorViewModel.createdClientId`; reader mount. |
| D61 | **Round 7 — Quick Move page-navigation tab.** `GlassSegments` `MoveTab{MAP,PAGES}`; **`PageJumpPanel`**: large page, prev/next stepper, numeric field, clamp 1…N, jump→`atlas.stop(atlas.indexOfPage(p))`. | User round-7. | new `MoveTab` + `PageJumpPanel`. |
| D62 | **Round 7 — light mushaf page = straw/parchment.** `PageLight` `#FDFDFE`→`#F3EEE0`. | User round-7. | `ui/theme/Color.kt`. |
| D63 | **Round 7 — Persian app uses Estedad on every text slot.** `HawraaTypographyPersian`; `HawraaTheme` picks it when `appLocale==fa`; header overline+subtitle + `GlassChip` + sheets also Estedad. | User round-7. | `Type.kt`, `Theme.kt`, `ScreenHeader`, `GlassChip`. |
| D58 rev | **Round 7 — verse frame wraps Arabic + verse number; translations unframed; verse number vertically centred.** | User round-7. | see D58. |
| D64 | **Round 3 — reader framing & rhythm contract.** One `ReaderGeometry` set: verse frame inner **8 dp H / 4 dp V**, 1 dp `frameEdge`, `radius.lg`; layer panes `pageVariant` + 1 dp `frameEdge` + **`radius.xs`**, inner **8/6**; `layerInset` 4; `ruleToPane` 4; `layerSpacing` 8; `unitGap` 12; basmala bottom 8; divider band **22** / motif **15** (separate tokens); translation line height **1.55 × body** via a pure helper; `quranTextBleed` 6 and `boundarySpacing` 8 tokens. | Round-3 brief: frame the verse unit and its layers, one grid, calm rhythm. | Measured screenshots; contrast unchanged. |
| D65 | **Round 3 — translation/commentary panes are quiet framed insets again.** Supersedes **D58-rev's** "translations are unframed" clause only; the verse frame still wraps Arabic + `MahiMark` and centres the number. The selection/playing wash and 3 dp bar draw over the inset. | Round-3 brief. | `Pane(framed = true)`; one call-site change per layer. |
| D66 | **Round 3 — warm inset + a reading-surface frame edge.** `pageVariant` light `#F4F7F9`→**`#EDE5D2`** (parchment family); `QuranColors.frameEdge` = `#41505A` @ 30 % / `#B4C4CB` @ 30 % for frames and inset borders; `hairline` keeps the finer rules. Contrast re-verified at 6.64 / 13.14 / 14.22, never lowered. | Round-3 brief: cool inset on warm paper was the remaining dissonance. | Two palette rows. |
| D67 | **Round 3 — alignment is Option A (full grid).** Rules and layer panes share the verse frame's **4 dp / 4 dp** outer margins, so their outer edges coincide (measured x 67–1165); hierarchy comes from fill and type, not an indent. `translationIndent` (30 dp) retired in favour of `layerInset` 4. | Round-3 brief. | Screenshots; `translationIndent` grep-clean. |
| D68 | **Round 8 — per-element play seals.** Drawn `ReaderPlayControl` (30 dp accent wash + 1 dp rim + rounded triangle) in a 44 dp touch square; verse seal under `MahiMark`, one seal at the end of each layer rule, replacing the two medium glyphs. Labelled rule → `layerRuleHeight` 44; plain rule stays 22. Playing fills the disc with `accent`. | Round-8 brief: make every verse/translation/commentary playable on its own, and give the rule one clearly tappable control. | `ReaderPlay.kt`, `MushafMarkers.kt`, `ReaderScreen.kt`, `Tokens.kt`, plan 13. |
| D69 | **Round 8 — a seal plays exactly its element.** *(Refined by plan 13 D73: the seal now calls `ReaderViewModel.onPlayElement`; its exact scope is unchanged.)* Originally `VerseElement.playbackPlan()`: verse → that ayah's recitation only; translation/tafsir → that layer only (guya audio when verified, TTS otherwise). No widening to the selection or layout run. Verse seal only when the recitation catalogue is available; layer seals always. | The control's scope is its promise. | `ReaderViewModel`; two interaction captures. |
| D70 | **Round 8 — the seal is drawn, not imported.** Extends D50: soft `accentSoft`, `accent` rim/triangle, `onAccent` glyph when playing; no Material play glyph on the reading surface. | The page is ornament; a bare triangle would read as a mark. | `ui/quran/ReaderPlay.kt`. |
| D41 | **Play-from-verse honours the active layout.** With a layout preset active, the action-box/dock play runs the *preset sequence* (per-step voices, repeats, verse-length pauses) starting at the tapped verse and extending to the end of its surah (D31 scope kept). With no layout preset, today's behaviour is untouched. Spoken layers play guya audio when the edition is verified/available, else TTS (existing `PresetPlayer` policy). | Brief 5. | Selection runs (D32) keep working; the layout run is the preset path, which is already the tested one. |
| D74 | **Round 8 second pass — a page navigator for readers who already know the page.** In the QuickMove `PAGES` tab, `PageJumpPanel` drops the prev/next stepper for a numeric field over a **capped, scrolling grid of every page as a button**; it opens on the current page (filled with the accent) and a tap or an entry jumps to that page's first verse via `MushafAtlas.indexOfPage`. `AtlasGeometry` gains `pagesGridMax` 300 and `pageCellMin` 52. The atlas itself is **still a map**: the grid is the one honest shortcut for a known number, not a replacement. | Owner round 8: "page navigation tabs are not good enough; give me the list of all pages as proper buttons and a page input." | `QuickMoveSheet.kt`; `Tokens.kt`; capture `quick-move-page-tab.png`. |
| D75 | **Round 8 second pass — modals leave the way they enter, and the layout picker morphs into the editor.** `GlassSheet.requestDismiss` ebbs and then calls `sheetState.hide()` so the whole dialog slides down instead of vanishing in one frame. The reader's layout sheet keeps **one** `GlassSheet` mounted and swaps list ⇄ `PresetEditorBody` with `AnimatedContent` (fade + short vertical glide, motion-gated), so "create new" no longer closes one sheet to open another. | Owner round 8: "make the page transitions smooth … appearance and disappearing … transition from one modal to another." | `GlassSheet.kt`; `ReaderScreen.kt` (`layoutMorphTransition`). |
| D76 | **Round 8 second pass — the mushaf keeps the screen awake.** `ReaderScreen` sets `View.keepScreenOn = true` for its lifetime and restores it on dispose, so the reading page never dims or locks while every other screen behaves normally. | Owner round 8: "on the Quran page the screen should not turn off." | `ReaderScreen.kt` (`LocalView` + `DisposableEffect`). |

## 3. Tasks

### Phase A — face, direction, placement (brief 1 + 2)

- [x] **A1** Bundle Estedad: 4 TTFs → `res/font/estedad_*.ttf` (+ sources in `tools/fonts/`,
  license in `assets/licenses/`); `Fonts.kt` exports `Estedad`; remove Vazirmatn res files;
  update every `Vazirmatn` usage; rename `VazirmatnFontTest` → `EstedadFontTest`.
- [x] **A2** Verse block RTL fidelity (D34): wrap the block in `LayoutDirection.Rtl`; ayah number
  (Estedad, Persian digits) at start; Quran + translation/commentary panes RTL; symbol at end.
- [x] **A3** `AyahOrnament` gains a number-less mode (symbol only, left); selection/playing fill
  semantics unchanged; number ink follows selection/playback hues.
- [x] **A4** Screenshots: reader in `en` proves RTL content + LTR chrome; `fa` unchanged.

### Phase B — full-bleed mushaf (brief 3)

- [x] **B1** Retire the rim: opaque `page` fills the screen; `contentPadding top = topInset`,
  bottom = shell inset; header keeps sampling the body backdrop.
- [x] **B2** Update `ReaderScreenshotTest` captures (both themes) + DESIGN.md §10.1.

### Phase C — content v2 (brief 4 + 6 enablers)

- [x] **C1** Builder: fetch `fa.fooladvand` + `fa.khorramshahi` (Tanzil) + `ar.muyassar`
  (Quran.com tafsir by_page), emit `translations[]`, `commentaries[]`, top-level `layers`
  registry; keep the drop-file hook for a future Persian tafsir.
- [x] **C2** DTO + domain: `QuranVerse.commentaries`, `ContentLayer` model, registry on
  `QuranContent`; provenance/checksums recorded; `QuranContentRepository` maps it.
- [x] **C3** Domain tests: registry round-trip, verse mapping, basmala assertions still hold.

### Phase D — preset v2 (brief 6)

- [x] **D1** `PresetStep` + codec + Room JSON + wire: `reciterKey`, `audioEditionKey`,
  `pauseFromVerse`; `Preset.sanitized` clamps them.
- [x] **D2** Backend: `presetStep_pure` + `presetStepFields` extended; `deno check/lint/fmt`;
  regenerate `declarations/`; note in `back/docs` per its conventions.
- [x] **D3** `PresetSequenceBuilder`: cues carry `reciterKey`/`audioEditionKey`; SILENCE with
  `pauseFromVerse` emits a `Gap(mode = VERSE)` cue.
- [x] **D4** `PresetPlayer`: per-cue reciter resolution (catalogue seam), explicit media-edition
    guya lookup (falls back to the current key-based selection, then TTS), verse-length pause
    measured from the last recitation's real duration.
- [x] **D5** Tests: `PresetSequenceTest`/`PresetPlayerTest` cover the owner's example recipe
    verbatim (Shakernejad ×2 → Ansarian → pause → tafsir → pause → Parhizgar → Fooladvand).

### Phase E — layout presets on the page (brief 4 + 5)

- [x] **E1** `PageLayout` pure projection: preset steps → ordered display layers (dedupe, silence
    skipped) + audio-capability flags per layer (guya verified? reciter per-ayah?).
- [x] **E2** Reader: layout sheet (presets; the Default row was later removed in round 27), DataStore persistence, `ReaderUiState`
    wiring; `VerseBlock` renders the projected layers in order.
- [x] **E3** Vertical rail (D40): rotated label + kind/audio icons, geometry token in
    `ReaderGeometry`.
- [x] **E4** Play follows the layout (D41): action-box/dock play runs the active preset from the
    tapped verse; no layout ⇒ today's behaviour.
- [x] **E5** Editor: tafsir steps now offered (registry-driven), per-step reciter picker (per-ayah
    voices only), per-step spoken-audio picker, pause mode (fixed / ≈ verse), repeat unchanged.
- [x] **E6** Screenshots: layout with 2 translations + tafsir + rails, both themes; en + fa.

### Phase F — demarcation + dynamic header (brief 7)

- [x] **F1** `toArabicIndicDigits()` (Uthmani-script numerals ٠–٩) in `QuranNumbers`.
- [x] **F2** `ReaderItems`: page/juz/hizb marker items at boundaries (never at surah-plate spots
    where they'd duplicate); sajdah marker kept honest.
- [x] **F3** Rendering: page badge (mushaf face, ornament ring), juz/hizb bands (Quran tokens),
    end-of-juz marker.
- [x] **F4** Header: dynamic surah · page · juz · hizb overline from the first visible item.
- [x] **F5** Update `ReaderItemsTest` + launch assertions; screenshots both themes.

### Phase H — round 2 (owner review of the round-1 build)

- [x] **H1** Header: layout bubble only (D42) — drop settings/player/download bubbles.
- [x] **H2** Number+shamsa unit at the left in both locales (D44); delete `AyahNumber`;
  ornament numeral in Estedad.
- [x] **H3** Phosphor duotone rail icons vendored + licence (D43); rail = icon + vertical name
  in the left gutter under the number (brief item 4).
- [x] **H4** `VerseDivider` (centred, slim) + `BoundarySeparator` (full-width, framed label,
  merged end+start) in the Iranian idiom (D45); `ReaderItems` gains `endValue`.
- [x] **H5** Screenshots re-rendered (rails, dividers, header, en + fa, light + dark);
  DESIGN.md + AGENTS.md synced with D42–D45.

### Phase I — round 3 (icons visible, separator redesign)

- [x] **I1** Rails in the default arrangement (`defaultRail` in `ReaderUiState`, VM + fixture),
  icons 20 dp, rotated label laid out with `requiredSize` (D46).
- [x] **I2** Boundary separators: full Estedad labels («صفحۀ ۱ ‖ صفحۀ ۲ · جزء ۱ · حزب ۱»),
  centred on the line, simple cartouche with corner diamonds (D47); `toArabicIndicDigits` +
  rosette numeral retired.
- [x] **I3** Verse divider: wide, khatam at start, boteh at end, diamond cluster centre, motifs
  as row members so RTL mirrors them (D48).
- [x] **I4** Furniture capture tests (light + dark); all captures re-rendered and inspected.
- [x] **I5** Docs synced (DESIGN.md, AGENTS.md, summary.md); root `app_debug.apk` refreshed.

### Phase J — round 4 (label alignment, custom marks, Iranian-Islamic restyle)

- [x] **J1** `PageLayer.shortName()` + `PageLayerNameTest` (D49): kind word and language tag
  stripped, never blank.
- [x] **J2** `VerseDivider` carries the layer's name horizontally at its end, with the pane's own
  padding; `LayerRail.kt` + the 4 Phosphor drawables + their licence deleted; `defaultRail` →
  `defaultLayer` (D49).
- [x] **J3** `ui/quran/ReaderMarks.kt` — the four custom marks, drawn (D50; retired by D68); `LayerMarkGlyph` used
  by the rules; medium mark speaks for TalkBack.
- [x] **J4** `ui/quran/Ornament.kt` — khatam / diamond / boteh / cartouche in one place; boteh
  redrawn as one contour + seed (the inner spiral read as a stray digit at 15 dp) (D51).
- [x] **J5** `MushafBanner` as a tazhib cartouche, `BoundarySeparator` as a pointed cartouche,
  `PageFrame` double jadval (D51); banner literals (52/5/4/26 dp) moved into `ReaderGeometry`.
- [x] **J6** Screenshots: `reader-layout-labels(-dark)`, `reader-layer-marks`, furniture rows with
  labelled rules; every capture re-rendered and inspected in both themes.
- [x] **J7** DESIGN.md / AGENTS.md / summary.md synced with D49–D51.

### Phase G — closeout

- [x] **G1** `clean assembleDebug` zero warnings + full `testDebugUnitTest` green.
- [x] **G2** DESIGN.md + AGENTS.md + summary.md fully synced (already amended incrementally).
- [x] **G3** Owner on-device checklist (both themes × both locales, layout play, pauses).

## 4. Progress log

> Append one entry per small task. Newest at the bottom. Format: date — what changed — verification.

- **2026-11-28 (A1–A4)** — Estedad bundled (4 TTFs, OFL 1.1 licence recorded, sources in
  `tools/fonts/`); `Fonts.kt` exports `Estedad`; every Vazirmatn usage swapped (Buttons,
  GlassSheet, ScreenHeader, PaletteTile, States, Type); Vazirmatn res files + licence moved to
  Trash; `VazirmatnFontTest` → `EstedadFontTest`. Verse block rewritten (D34): whole block
  composed under `LayoutDirection.Rtl` regardless of locale; new `AyahNumber` (Estedad numeral,
  physically right) at start; `AyahOrnament` now number-less in the reader (symbol only,
  physically left; `number`/`label` params kept for the player card and page rosettes);
  translation panes set in Estedad; `MushafBanner` flows RTL.
  **Verified:** `assembleDebug` green; `EstedadFontTest` loads all four weights; screenshots
  `reader-en-rtl-content.png` (chrome LTR, number right, symbol left, content RTL) and
  `reader-light/dark.png` inspected.

- **2026-11-28 (B1–B2)** — Full-bleed reader (D35): the glass rim + side/top margins retired; the
  opaque `quran.page` fills the screen; the `LazyColumn`'s top content padding is the measured
  header inset, so the mushaf scrolls under the frosted capsule (header keeps sampling the body
  backdrop via `ScreenFrame`). Existing reader captures re-rendered in both themes.
  **Verified:** `ReaderScreenshotTest` green; captures inspected.

- **2026-11-28 (C1–C3)** — Content v2. `tools/build-quran-assets.py` now fetches Tanzil
  `fa.fooladvand` + `fa.khorramshahi` (6 236 verses each) and Quran.com
  `ar-tafsir-muyassar` by page (HTML tags stripped, recorded under `transformations`), emits
  per-verse `translations[]` + `commentaries[]` and a top-level `layers` registry, plus a
  `DROP_TAFSIRS` hook for an owner-supplied Persian tafsir (drop-file contract — nothing
  scraped). Asset regenerated: `pages-v2.json` (5 pages, 36 verses, 4 layers, 68 KB, checksums
  recorded); `pages-v1.json` moved to Trash. DTO/domain/repo mapped: `ContentLayer`,
  `LayerKind`, `QuranVerse.commentaries`, `layerText()`, `TranslationKeys` now Tanzil keys with
  the legacy `ansarian` fallback preserved.
  **Verified:** asset regenerated and read by `QuranContentRepository`; `AyahNumberingTest` +
  `RecitationQueueTest` cross-check against v2; suite green.

- **2026-11-28 (D1–D5)** — Preset v2 (D37). `PresetStep` + wire DTO + codec + `sanitized`:
  `reciterKey`, `audioEditionKey`, `pauseFromVerse` (blank keys normalised to null; the pause
  flag is silence-only). Backend `models/preset.ts`, `src/presets/presetInput.ts` and
  `syncPresets.fn.ts` carry the same fields — `deno check/lint/fmt` green.
  `PresetSequenceBuilder`: cues carry the pinned voice / pinned audio edition; a
  `pauseFromVerse` silence flags the next sounding cue (`gapBeforeFromVerse`). `PresetPlayer`:
  per-cue voice via a `voiceResolver` passed at load (the VM resolves against the catalogue,
  per-ayah voices only — D22 honoured); `GuyaAudioSource.resolveUrl` takes the pinned
  `editionKey` (verified + content-type + ayah-granularity enforced, else fallback); verse-sized
  pauses measured from the actual recitation (`lastVerseMs`, floor = declared gap).
  **Verified:** `PresetSequenceTest` (the brief's example recipe, verbatim), `PresetPlayerTest`
  (pinned-voice URL order + a 4 000 ms measured pause gating the spoken cue),
  `PresetPersistenceTest` (v2 fields round-trip the JSON column; sanitiser). No Room bump.

- **2026-11-28 (E1–E6)** — Layout presets (D36/D40/D41). `PageLayout.fromPreset` (pure
  projection: verse first, repeats collapsed, silence invisible, unbundled keys dropped) +
  `PageLayoutTest` (6 cases). DataStore `reader_layout_preset`; `ReaderViewModel` collects it,
  resolves it against the live preset list (a deleted preset degrades to default), loads the
  verified-guya key set from `MediaCatalogueRepository` for the rail's audio/text flag, and
  exposes `layoutLayers/layoutPresetId/layoutPresetName`. Reader: `layout` header bubble →
  `GlassSheet` picker (Default + presets); `VerseBlock` renders the projected layers in order,
  each spoken layer with its `LayerRail` (rotated Estedad name + kind + audio/text icons,
  physically left); play with a layout active runs the preset from the tapped verse (action box
  says "پخش با چیدمان"). Editor (E5): tafsir steps offered from the registry, per-step reciter
  chips (per-ayah voices), per-step audio-edition chips when verified guya exists, silence gets
  a duration stepper + "pause ≈ verse recitation" chip.
  **Verified:** `assembleDebug` + full `testDebugUnitTest` green; captures
  `reader-layout-rails.png` (fa, light) + `reader-layout-rails-dark.png` inspected — rails on the
  left, layers in preset order.

- **2026-11-28 (F1–F5)** — Demarcation (D39). `toArabicIndicDigits()` (Uthmani-script numerals,
  tested). `ReaderItems` emits `MarkerItem`s: page rosette at every page start, juz end+start,
  hizb start, rub' start — derived purely from the asset's per-verse columns (pages 1–5 contain
  the 2:26 rub' boundary; the test pins exactly that and asserts no phantom juz/hizb bands).
  Rendering: `PageRosette` (mushaf-face numeral inside the licensed octagram) and `BoundaryBand`
  (hairline + centred Estedad label on the page field). Header overline is dynamic:
  page · juz · hizb from the first visible verse. `ReaderItemsTest` rewritten to the new
  contract (plates still only at surah starts; markers are furniture, not pagination).
  **Verified:** `ReaderItemsTest` + `QuranDomainTest` green; captures show the rosette and band.

- **2026-11-28 (G1–G2)** — Gate: `clean assembleDebug testDebugUnitTest --no-build-cache`
  **BUILD SUCCESSFUL, zero Kotlin warnings, 474/474 tests**. (Three pre-existing
  `ExperimentalCoroutinesApi` opt-in warnings in `AuthViewModelTest` surfaced by the clean
  recompile were fixed with one `@OptIn` — behaviour-preserving; the new `ViewQuilt` glyph uses
  the AutoMirrored version per the deprecation.) DESIGN.md + AGENTS.md + this plan synced in the
  same pass; summary.md updated. **Next:** owner on-device pass (G3).

- **2026-11-29 (H1–H5, round 2)** — Owner review pass. Header: layout bubble only (D42) — the
  settings, player-expand and download bubbles are gone (`onSettings`/`onOpenPlayer` removed from
  `ReaderScreen`/`ReaderContent` and their call sites; the download action remains in the selection
  box where it has verse context). Verse identity moved (D44): the number is back **inside the
  shamsa**, the unit sits at the block's **end — physically left — in both locales**, numeral in
  Estedad; `AyahNumber.kt` deleted. Rails (D43 + item 4): Phosphor **duotone** vectors vendored as
  `res/drawable/ph_*.xml` (MIT licence recorded; the ImageVector route fought the graphics API —
  pitfall noted), the strips now live in a **left gutter under the shamsa** (kind + audio/text
  icons, rotated Estedad name beneath). Separators (D45): `VerseDivider` (slim, centred, khatam
  between hairline wings) between verse/translation/commentary panes; `BoundarySeparator`
  (full-width hairline, double-hairline cartouche with corner diamonds; page numeral Uthmani-script
  in the mushaf face; juz/hizb boundaries merged into ONE separator carrying end ◆ start via
  `MarkerItem.endValue`, `JUZ_END` kind retired). Fixed a bad merge that emitted hizb markers for
  rub' changes. DESIGN.md + AGENTS.md + summary.md synced in this pass.
  **Verified:** `testDebugUnitTest` **475/475**; screenshots re-rendered and inspected
  (`reader-light/dark`, `reader-en-rtl-content` — one bubble, shamsa+number left;
  `reader-layout-rails(-dark)` — gutter strips under the number, centred dividers).

- **2026-11-29 (I1–I5, round 3)** — "New icons not shown" diagnosed two ways: the rails only
  existed under an active layout preset, and their Material glyphs were 15 dp. Now the shown
  translation gets its Phosphor strip in the **default** arrangement too (`defaultRail`, computed
  in `refreshLayout`, mirrored in the screenshot fixture), icons are 20 dp, and the rotated label
  is laid out with `requiredSize` (plain `size` was clamped to the 26 dp slot and ellipsed to an
  invisible sliver — pixel forensics over the PNG, not the vision read, caught it). Boundary
  separators rebuilt (D47): Estedad full-detail labels («صفحۀ ۱ ‖ صفحۀ ۲ · جزء ۱ · حزب ۱»,
  juz/hizb end ◆ start), centred ON the hairline inside a double-rule cartouche with diamond
  corner knots; `toArabicIndicDigits`/`PageNumeral` retired (dead code deleted). Verse divider
  rebuilt (D48): full-width, khatam at the start, boteh at the end, diamond cluster in the
  middle — motifs as Row members because an RTL row mirrors its children (the first cut drew them
  at canvas-local origins and they landed in the wrong half — caught by the pixel scan). Furniture
  capture tests added (light + dark).
  **Verified:** `clean assembleDebug testDebugUnitTest --no-build-cache` zero warnings,
  **477/477**; gutter zooms confirm «ترجمه انصاریان» renders vertically under the icons in both
  themes; `reader-furniture(-dark).png` inspected; root `app_debug.apk` refreshed (10:19).

- **2026-12-02 (J1–J7, round 4)** — The owner's three complaints, one pass. **Label:** the rotated
  gutter strip is gone; each layer's name now sits **on** the rule above its own pane, horizontal,
  at the rule's end, and the rule carries the pane's own padding — that padding is the actual fix,
  since a column beside the text can never align with it. The kind word is stripped
  («ترجمه انصاریان» → «انصاریان»). **Icons:** Phosphor deleted; four marks drawn in
  `ReaderMarks.kt` (book / book-and-lamp / voice / qalam), legible at 15 dp, reviewed on their own
  capture at 44 dp. **Vibe:** surah heading rebuilt as a tazhib cartouche (tint fills the cartouche
  path, not a band), boundary rule in a pointed cartouche, and a double jadval `PageFrame` fixed
  behind the scroll and faded into the header and the dock. Two defects found by looking at the
  pixels rather than the code: the labelled divider rendered **nothing** because
  `dividerHeight − 2 × dividerGap` left 4 dp of content height (the Row clipped the label and both
  marks away), and the boteh's inner spiral collapsed into a stray "2" at 15 dp — both fixed.
  **Verified:** `testDebugUnitTest` green (ReaderScreenshotTest, PageLayerNameTest, full suite),
  captures inspected in light and dark and in the `en` locale.

- **2026-12-03 (round 8, D68–D70)** — Per-element play seals. The reader is an audio Quran but the
  only play affordance was the selection box and the dock; this round puts a seal on every element.
  `onPlayElement` gives each seal an exact one-element scope (originally `VerseElement.playbackPlan()`, refined by plan 13 D73); the drawn
  `ReaderPlayControl` (soft accent disc, 1 dp rim, rounded triangle, 44 dp touch, filled while
  sounding) sits under `MahiMark` and at the end of every layer rule, replacing the retired medium
  glyphs. Labelled rules grow to 44 dp; plain rules stay 22. Wiring is `onPlayElement` with the
  element plan, so verse → that ayah's recitation, layer → that layer only (guya when verified,
  TTS otherwise). **Verified:** `assembleDebug` green; full `test` 703 tests with only the two
  pre-existing `QuranContentPacksTest` Maleki-bundled failures; screenshots inspected light/dark/
  fa/en (`reader-play-seals*`, `reader-light`, `reader-dark`, `reader-light-en`).

- **2026-12-04 (round 8, second pass, D74–D76)** — Owner's seven-item review. This plan carries the
  reader-facing half: the QuickMove **Pages** tab is now a field over a full page grid (opens on the
  current page), every `GlassSheet` slides down on dismiss and the layout sheet **morphs** into the
  preset editor, and the reader keeps the screen awake. (The seal-progress and floating-box changes
  are in plan 13; the Khorramshahi audio fix is in plan 08.) `assembleDebug` green; targeted
  `ReaderScreenshotTest`/`QuickMoveScreenshotTest`/`MediaCatalogueTest` green; `quick-move-page-tab`
  and the selection captures inspected.
