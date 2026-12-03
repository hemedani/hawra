# Reader refinements — verse-number element, translation headings, verse framing, surah names

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this
> plan task-by-task. Steps use checkbox (`- [x]`) syntax for tracking.

**Goal:** Four minor reader refinements on the signature screen, changing no content and no
structure: (1) a **completely new verse-number element** that never spills on large numbers, in the
app's Iranian-Islamic + wave/fish-motion aesthetic; (2) **smaller translation headings**; (3)
**cleaner, more distinct verse framing**, especially with two translations shown at once; (4) a
**bug fix — surah names always render in English** even when the app language is Persian (page
header + surah separators).

**Architecture:** Kotlin + Jetpack Compose (native Android), reading-surface tokens in
`QuranColors`, geometry in `ReaderGeometry`. The new verse-number element is **drawn in code**
(`Canvas`, `Ornament.kt` vocabulary), not an imported icon; pure sizing logic is a separate
testable function. The surah-name bug is fixed at the root cause (read app-localized
`LocalConfiguration`, not JVM `Locale.getDefault()`). Every visual change gets a Robolectric
screenshot in **both themes and both locales**; every new pure function gets a unit test written
**first** (TDD); `docs/DESIGN.md` is updated in the same change.

**Tech Stack:** Kotlin 2.4.21, Compose (BOM 2026.09.00), Material 3, Robolectric screenshots
(`ReaderScreenshotTest`), JUnit4. No new dependency, no new font asset (no "Ansariyan/Maleki" font
is bundled — see D57; reduce size + keep **Estedad**, the project's Persian face).

**Spec:** this document.

## Global Constraints

- **No literal values in UI code.** Colours only from `ui/theme/` (`QuranColors` / `LocalQuranColors`);
  radii/spacing/sizes only from `HawraaGeometry` / `ReaderGeometry`. A raw `Color(0x…)`, `28.dp`, or
  `19.sp` outside `ui/theme/` is a bug.
- **Two colour families never mix.** Reading surface uses `QuranColors`, never glass tokens.
- **One accent = "current".** Playing verse → `accent`; selection is warm `mark`; ornament is
  `mark`/`hairline`, **never `accent`**; gold `mark` is "the reader put this here" + ornament, never
  interactive. **Selection outranks playback.** (Verse-number states keep the existing contract:
  unfilled `ornamentRing`, selected `mark`, playing `accent`.)
- **Ayah numbers in Estedad, `tnum`, `toPersianDigits()`** at the display layer only. Persian digits
  always on the reading surface (unchanged).
- **i18n/RTL:** every user-facing string in `res/values` (fa) + `res/values-en`; no hardcoded
  direction; the whole verse block is always RTL; chrome follows locale. `appLocale()` is the locale
  source, not `Locale.getDefault()`.
- **Motion:** any animation checks `useMotionEnabled()` and substitutes the final value when false;
  **no animation on Quran text size**; ornament on the reading surface stays calm; unbounded motion
  is limited to the app's existing exceptions.
- **Sacred text integrity:** Quran text untouched; markers style, never alter.
- **A UI change is not done until a screenshot proves it** (`ReaderScreenshotTest`, both themes;
  both locales for anything language-sensitive).
- **Update DESIGN.md in the same change**; precedence code > plan > AGENTS.md > docs.
- **Update this plan after every small task** (tick box + progress-log entry). **Never commit**
  unless explicitly asked.

## Review Focus

1. **Three-digit ayah numbers** (max 286 in Al-Baqarah) — the reported spill; must fit, never
   truncate, never overlap neighbours. *(Task 2 test `MahiMarkScaleTest` + screenshot at 1/2/3-digit.)*
2. **App language = Persian while device/system locale is English** — the reported bug; both header
   and separator show Persian names. *(Task 5 test under `LocalizedApp(ENGLISH→PERSIAN…)`.)*
3. **Reduced-motion (`useMotionEnabled()=false`)** — any new motion substitutes final value; no
   infinite transition starts. *(Task 2 gating + screenshot.)*
4. **English app locale** — surah names English, verse block stays RTL, framing identical; headings
   reduced in both locales. *(existing `reader-*-en` captures + Task 4.)*
5. **Dual translation (Ansarian + Maleki)** — two framed panes, distinct, no crowding; each layer
   keeps independent selection + name on its rule. *(existing `reader-dual` + Task 4 capture.)*
6. **Surah with no Persian name / blank** — fall back to `nameEn`, never empty. *(Task 5 test.)*

---

## Files

**Create**
- `app/src/main/kotlin/ir/hawraa/quran/ui/quran/MahiMark.kt` — new `@Composable MahiMark` + pure
  `mahiNumberScale(label): Float`.
- `app/src/test/kotlin/ir/hawraa/quran/MahiMarkScaleTest.kt` — unit test for `mahiNumberScale`.
- `app/src/test/kotlin/ir/hawraa/quran/SurahNameTest.kt` — pure + Robolectric test for surah names.
- `docs/plans/11-reader-refinements.md` — this plan.

**Modify**
- `app/src/main/kotlin/ir/hawraa/quran/ui/quran/Ornament.kt` — add `mahiCradle` drawing (khatam
  corner ticks + adaptive rounded chamber + sine-wave rim) reusing `khatam`/`diamond`.
- `app/src/main/kotlin/ir/hawraa/quran/ui/theme/Tokens.kt` — `ReaderGeometry`: `ornamentDigitExtra`,
  `dividerLabelSp`, `layerSpacing`.
- `app/src/main/kotlin/ir/hawraa/quran/ui/screens/reader/ReaderScreen.kt` — `VerseBlock` uses
  `MahiMark`; reduced `VerseDivider` label via token; inset framed translation `Pane`s; spacing.
- `app/src/main/kotlin/ir/hawraa/quran/ui/quran/MushafMarkers.kt` — `VerseDivider` label size token.
- `app/src/main/kotlin/ir/hawraa/quran/ui/quran/SurahName.kt` — `@Composable displayName()` reading
  `LocalConfiguration.current.appLocale()`; keep pure `displayName(languageTag)`; blank fallback.
- `app/src/main/kotlin/ir/hawraa/quran/ui/screens/reader/ReaderScreen.kt` — call sites unchanged
  (`displayName()`), now resolving app locale. *(surah header + separator already route through it.)*
- `app/src/test/kotlin/ir/hawraa/quran/ReaderScreenshotTest.kt` — new captures.
- `docs/DESIGN.md` — D56–D59 + §9.5/§3.7/§4.2 sync. *(see plan 03 D-table reference)*

**Reference, unchanged:** `ui/quran/AyahOrnament.kt` (licensed Rub el Hizb; still used by the
player's featured-verse card — not the reading surface), `res/drawable/ayah_marker.xml`,
`assets/licenses/ayah-marker-game-icons.txt`, `ui/components/Wave.kt`, `ui/theme/Motion.kt`.

---

## Design decisions (locked; recorded as plan-03 D56–D59)

- **D56 — new verse-number element `MahiMark`.** *Name:* "māhī-mark". *Concept:* a numeral in a
  clear **rounded chamber** framed by **khatam corner ticks** with one **hairline sine-wave rim**
  across the inner base — Iranian tilework + the app's wave vocabulary; the chamber can never be
  smaller than the numeral, and its **width adapts to digit count** so a large number never spills.
  *Replaces* `AyahOrnament` on the reading surface only. *Keeps the contract:* Estedad `tnum`
  Persian numerals; `ornamentSize`; physically-left, both locales; unfilled `ornamentRing` /
  selected `mark` / playing `accent`; selection outranks playback. *Motion (reused, not invented):*
  reduced-motion-safe; the wave rim is static at rest and **drifts with `rememberWavePhase` only
  for the verse being recited** (motion of water; the app's broader wave/fish motion language is
  unchanged); no animation of the numeral, no per-verse infinite animation. *Pure logic:*
  `mahiNumberScale(label)` shrinks the numeral for 2-/3-digit labels; `ReaderGeometry.ornamentDigitExtra`
  grows the chamber. **No new colour, no new font.**
- **D57 — translation headings smaller.** `VerseDivider` label `bodySmall` → token
  `ReaderGeometry.dividerLabelSp` (≈11 sp, Estedad, `letterSpacing=0`); heading keeps kind + medium
  marks. *Font note:* the user asked to "perhaps use a font like Ansariyan or Maleki"; **no such
  font is bundled** (only Estedad + split Scheherazade scripture layers; "Ansarian"/"Maleki" are
  *translation* names, not typefaces) and no font can be fetched offline, so the reduction keeps
  **Estedad**. Adding a new licensed face is a separate, explicitly-approved change.
- **D58 — cleaner, more distinct verse framing.** Each translation/commentary **pane becomes an
  inset framed pane**: `pageVariant` fill + 1 dp `hairline` border + `radius.lg`, so with two
  translations the two are clearly separate from each other and from the Arabic; the named
  `VerseDivider` rule stays on top; `ReaderGeometry.layerSpacing` separates stacked layers;
  selection/playing wash + edge bar still draw **over** the inset; `translationIndent` retained.
  The verse's top-level rhythm is unchanged; Arabic pane unchanged.
- **D59 — surah names follow the app language (bug).** *Root cause:* `SurahInfo.displayName`
  read `Locale.getDefault().language`, but `LocalizedApp` applies per-app language to
  `LocalContext`/`LocalConfiguration` and **deliberately never mutates the JVM default**
  (`LocalizedApp.kt`), so an app-language=Persian device on a non-Persian system returned
  `nameEn`. *Fix:* `@Composable displayName()` reads `LocalConfiguration.current.appLocale()`
  (same source as `ReaderScreen.persian`); `language == fa → nameFa`, else `nameEn`; **blank
  fallback** to the other; pure `displayName(languageTag)` kept for tests. Both call sites
  (reader header `ReaderScreen.kt`, `MushafBanner` separator) already route through it.

---

## Tasks

### Task 1: Reproduce the surah-name bug + pin root cause (TDD red)

**Files:** Create `app/src/test/kotlin/ir/hawraa/quran/SurahNameTest.kt`

- [x] Write failing test `persian_app_language_uses_persian_name_when_system_is_english`:
  `LocalizedApp(AppLanguage.PERSIAN)` on `@Config(qualifiers="en-rUS-…")` renders
  `surah.displayName()`, assert nameFa. **Verify RED** (compiles against current pure signature,
  returns nameEn / fails).
- [x] Write failing test `pure_displayName_honors_tag_and_falls_back_on_blank` for
  `displayName("fa")` / `displayName("en")` / blank nameFa. **Verify RED.**
- [x] Write failing test `english_app_language_uses_english_name`. **Verify RED.**

**Interfaces:** Produces test targeting `ir.hawraa.quran.ui.quran.displayName`.

### Task 2: New verse-number element `MahiMark` (TDD)

**Files:** Create `MahiMark.kt`, `MahiMarkScaleTest.kt`; modify `Ornament.kt`, `Tokens.kt`.

- [x] **RED:** `MahiMarkScaleTest`: `mahiNumberScale("۱")=1f`, 1-char; `("۱۲")=0.92f`; `("۱۲۸")=0.78f`;
  `("۲۸۶")=0.78f`; `("۱۲۸۶")≤0.78f` (never below floor); empty→1f. (Also Latin digits.) **Verify RED.**
- [x] **GREEN:** implement `mahiNumberScale`. **Verify GREEN.**
- [x] Add `ReaderGeometry.ornamentDigitExtra` (dp), `ReaderGeometry.dividerLabelSp`,
  `ReaderGeometry.layerSpacing`. **(no literal in UI; defaults in `ui/theme`.)**
- [x] Implement `Ornament.mahiCradle(...)` + `@Composable MahiMark(number, size, highlight,
  playing)`. Reuse `khatam`, `diamond`, sine rim; `Estedad`, `tnum`, `toPersianDigits`;
  `useMotionEnabled()`; `rememberWavePhase` only when `playing`; `LocalQuranColors`. No comments
  per repo style; KDoc allowed. **Build.**
- [x] Screenshot `mahi-mark-sheet` (numbers 1/9/12/99/286 + states; light+dark). **Verify output.**

**Interfaces:** Produces `MahiMark`, `mahiNumberScale`, `Ornament.mahiCradle`.

### Task 3: Use `MahiMark` in `VerseBlock` (replace `AyahOrnament` on reading surface)

**Files:** Modify `ReaderScreen.kt` (line ~683), `AyahOrnament` untouched.

- [x] Swap `AyahOrnament(number=…, size=reader.ornamentSize, highlight=…)` → `MahiMark(...)`,
  same `highlight` logic + `playing`. Keep `reader.ornamentGap`. **Build.**
- [x] Existing reader screenshots regenerate; inspect. **Verify.**

### Task 4: Smaller translation headings + distinct verse framing (D57, D58)

**Files:** `MushafMarkers.kt`, `ReaderScreen.kt`, `Tokens.kt`.

- [x] `VerseDivider` label `bodySmall`→`dividerLabelSp` token. **Build.**
- [x] Translation `Pane`: inset `pageVariant` + `hairline` border + `radius.lg`; `layerSpacing`.
  Keep `translationIndent`, `Pane` wash/edge over inset. **Build.**
- [x] Screenshot dual (`reader-dual*`) + `reader-layout-labels*` + `reader-*-en`. **Verify both
  themes + locales.** **RED→GREEN note:** add pure assertion where feasible; visual verified via PNG.

### Task 5: Fix surah-name i18n (D59) (TDD green)

**Files:** `SurahName.kt`.

- [x] **GREEN:** make `@Composable displayName()` read `LocalConfiguration.current.appLocale()`;
  `fa→nameFa`, else `nameEn`, blank fallback; keep pure `displayName(languageTag)`. **Verify Task-1
  tests GREEN + full suite.**
- [x] Confirm header + separator + `en` + `fa` screenshots. **Verify.**

### Task 6: Full verification + docs

**Files:** `docs/DESIGN.md`, this plan, (`docs/summary.md` if it lists tokens).

- [x] `./gradlew assembleDebug` green. `./gradlew test` (testDebugUnitTest) green; full suite, no
  red. Report any pre-existing failure by name. APK path.
- [x] New/updated `ReaderScreenshotTest` captures in both themes (+ locales); PNGs inspected.
- [x] Update **DESIGN.md** (§3.7, §4.2, §9.5 AyahOrnament→MahiMark, VerseDivider, Pane; new
  **D56–D59**) + plan-03 D-table + this plan progress log. Keep code==doc.

---

## Progress log

- 2026-12-03 — **Tasks 1–5 + docs complete; verified green.** Plan created. **Task 1 (D59, TDD):**
  `SurahNameTest` 4 tests; 3 RED → root cause (`Locale.getDefault()` vs `LocalizedApp`) → GREEN; fixed
  `SurahName.kt`. **Task 2 (D56, TDD):** `MahiMarkScaleTest` 9 tests RED→GREEN; `mahiNumberScale`;
  `Ornament.mahiCradle`; `MahiMark`; `ReaderGeometry.ornamentDigitExtra`. **Task 3:** `VerseBlock`
  `AyahOrnament`→`MahiMark`. **Task 4 (D57+D58):** `reader.dividerLabelSp`; `VerseDivider` label;
  `Pane.framed` inset `pageVariant`+`hairline`; `reader.layerSpacing`. **Task 5:** call sites
  unchanged; both locales/device screenshots. **Screenshots:** `reader-mahi-mark-sheet(-dark)`,
  `reader-mahi-286-isolated`, `reader-dual(-dark)`, `reader-surah-names-*`, regenerated `reader-*`;
  **no-spill verified** (numeral `۲۸۶` fully inside chamber); valid 1233×2673 PNGs. **Note:** this
  environment cannot view images (no image input); PNGs rendered + structurally/pixel checked +
  generated for human inspection at `app/build/screenshots/`. **Build:** `assembleDebug` green;
  `testDebugUnitTest` **687 tests, 2 pre-existing failures NOT caused by this change** —
  `QuranContentPacksTest.without_a_pack_the_base_is_the_whole_mushaf_with_ansarian_only` +
  `QuranContentPacksTest.installed_packs_follow_catalogue_order_not_alphabetical`, because bundled
  `pages-v2.json` now contains `fa.maleki` (`tools/content/fa.maleki.txt` dropped, plan 10) while the
  test still expects ansarian-only; **fails identically on clean `main`.** **Lint:** `./gradlew lint` — 23 pre-existing errors in `HawraaShell`/`RecitationModule`/`SchemeRoutingDataSourceFactory` (none in changed files); repo does not wire lint as a gate; `assembleDebug`+tests are the checks. **Docs:** DESIGN.md
  (D56–D59 + §9.5), plan-03 D56–D59, plan-11, summary, sector AGENTS synced.
- 2026-12-03 — Plan created. Root cause for D59 confirmed by reading `SurahName.kt`,
  `LocalizedApp.kt`, `ReaderScreen.kt`, asset `pages-v2.json`. Design locked D56–D59. No code yet.

- 2026-12-03 (round 2, this request) — **Revised D58 + new D60–D63; assembleDebug + full tests green
  (687; only 2 pre-existing `QuranContentPacksTest`).** **D58 rev:** removed translation `framed`;
  verse frame (hairline + radius.lg) wraps Arabic **and** `MahiMark`, vertically centred; translations
  unframed; `Pane.framed` removed. **D60:** `PresetEditorBody` extracted; `PresetEditorViewModel.createdClientId`;
  reader "create new layout" sheet (all editor options; activates on save). **D61:** `MoveTab` +
  `PageJumpPanel` page tab. **D62:** `PageLight #FDFDFE→#F3EEE0`. **D63:** `HawraaTypographyPersian`
  Estedad-on-all + `HawraaTheme` fa switch + header overline/subtitle + `GlassChip`. **Screenshots**
  regenerated + `quick-move-page-tab`. **Docs** synced. (Round-1 verification caveat stands: can't
  view images here.)
