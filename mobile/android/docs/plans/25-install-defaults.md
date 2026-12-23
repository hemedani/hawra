# Plan 25 — Install defaults (owner's list)

> Owner request (2026-12-13): make these the app's defaults — ambient = jungle (forest) sound; recitation
> = Hamed Shakernejad; default Persian translation = Ansarian; theme = dark; font = واضح (Vazeh), shown
> **first** in the Settings face section. And ship at least two Persian presets: an **automatic** and a
> **manual**, both `Shakernejad → Ansarian → Maleki`.
>
> **Updated 2026-12-23:** the shipped flows are now **automatic** `Shakernejad → Maleki → Ansarian`
> and **manual** `Shakernejad → Ansarian → Maleki`; both presets still pin Shakernejad and seed on a
> fresh install, with the automatic one active by default.

**Sector:** `mobile/android/` · **Contract:** `docs/DESIGN.md` · **Predecessors:** Plan 03 (faces),
Plan 10/round 16 (built-in presets + the owner-default test)

---

## 1. What was already true (round 16) vs. what changed

| Default | Where it lives | Before | Action |
|---|---|---|---|
| Theme = dark | `ThemeMode.DEFAULT` | DARK | already ✓ |
| Ambient = forest («جنگل») @ 25 | `DEFAULT_TONE_ID` / `DEFAULT_TONE_LEVEL` | forest / 25 | already ✓ |
| Recitation = Shakernejad | `BuiltInPresets.DEFAULT_RECITER_KEY` + catalogue `defaultReciter`; install pins **no** reciter so the catalogue answers | shakernejad | already ✓ |
| Persian default translation = Ansarian | `ReadingSettings.defaultTranslationKey = null` → first bundled = Ansarian; default layout = dual (Ansarian + Maleki) | Ansarian | already ✓ |
| Presets: auto + manual (Shakernejad → Maleki → Ansarian; Shakernejad → Ansarian → Maleki) | `BuiltInPresets.dual` (AUTOMATIC, default) and `.manual` (MANUAL) | both exist | flows aligned |
| **Font = Vazeh, listed first** | `QuranFace.DEFAULT` + `QuranFace.entries` order | **Scheherazade, listed last** | **changed** |

## 2. The change

- `domain/settings/QuranFace.kt`: `DEFAULT = VAZEH`, and the enum is reordered so `VAZEH` (then `VAZEH2`)
  come first. The Settings face gallery iterates `QuranFace.entries`, so Vazeh now leads. Keys are
  unchanged (`fromKey` is key-based), so a reader's saved face still round-trips.
- `SettingsRepositoryTest.a_fresh_install_opens_on_the_owner_defaults`: pinned the new default —
  `readingSettings.quranFace == VAZEH` and `QuranFace.entries.first() == VAZEH`.

## 3. Notes / non-goals

- Defaults apply to a **fresh install** (absent DataStore keys). A returning device keeps what it chose
  (and Auto Backup restores it) — that is correct, not a bug to migrate around. To see the new default on
  the owner's phone, clear app data (or set the stored `reader_quran_face` aside).
- No new presets: the two the owner asked for already ship as `dual` (auto) and `manual`.
- Gate: `./gradlew assembleDebug testDebugUnitTest --no-build-cache`, zero Kotlin warnings.

## 4. Progress log

- 2026-12-13 — Opened and done in one pass. Only the font default/order was actually missing; the rest of
  the owner's list was already the round-16 install default and is now re-confirmed here and pinned by the
  guard test. `settings-font-gallery-fa.png` re-rendered (Vazeh first). Gate green.
