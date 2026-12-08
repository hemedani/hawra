# Plan 15 — Player ambience, a cleaner player, and the translation name

> D81 (ambience as a track that never follows the transport) is **superseded by plan 16 D85**: the
> owner clarified that the bed must stop when the recitation pauses or finishes, while still running
> through loading, verse changes and spoken-translation steps.

**Status:** done (2026-12-08). Owner report: the player's reciter list and repeat-verse button are
meaningless; the ambient selector deserves the Pejvak treatment; jungle and bird beds are missing;
the bed must keep sounding through recitation pauses; and the featured translation must be named.

## Decisions

| ID | Decision | Why | Cost / risk |
|---|---|---|---|
| D80 | **Remove the reciter list and the repeat-verse chip from the full player.** Engine repeat and the reciter setting stay; the player simply stops offering them. | Both were inert or confusing where they sat. The voice is named in the dock subtitle already; repeat belongs to presets, where a step's repeat count has meaning. | UI-only deletion; store/VM plumbing left intact for future screens. |
| D81 | **The ambient bed is its own track, not a transport follower.** `syncPlayback` no longer pauses it, `unbind`/`releaseTransport` no longer release it, and a TTS step's `engine.clear()` cannot touch it. Only level zero, an explicit stop, or teardown ends it. | The owner asked for uninterrupted sound while verses/translations pause, buffer or load. | One new pure policy (`shouldAmbientPlay`) plus a `stopAmbient()` call at the explicit stop. The second ExoPlayer keeps `handleAudioFocus = false`, `REPEAT_MODE_ONE`, no re-prepare on volume — the low-overhead path is unchanged. |
| D82 | **Port all seven Pejvak beds: generated `room` plus six recorded MP3s in `assets/tones/`.** Local `asset:///` playback, no network, no cache copy. | The owner asked that every Pejvak ambience be available; `forest` answers jungle and `birds` answers bird. Recordings are better than synthesised approximations. | ~2.5 MB APK. Credits shown in the picker from `TONE_CREDITS`; no licence file needed beyond that attribution. |
| D83 | **The picker is a Hawraa glass sheet, not a chip row.** One full-width row per bed: a per-tone drawn crest, the bed's own name + hint, and an accent check for the one sounding; level slider and recording credits in the same sheet. The inline player row names the *selected* bed and the whole header opens the sheet. | Seven chips no longer fit and said nothing about the choice; Pejvak's wave chip gives each bed a face. | New `AmbientToneSheet.kt` + a clickable `LevelSliderRow` header; geometry tokens added to `WaveGeometry`, no literal dp in UI. |
| D84 | **The featured translation is named in Estedad beside a new drawn mark** (`translationName`, an open book over a nameplate) in `ICON_GLYPHS`. | The card shows a translation but never said which one; the mark carries the "kind" so the label itself can drop it, per D49's `shortName` rule. | New `ImageVector` in `Icon.kt`; shared `shortLayerName` between `PageLayer` and `ContentLayer`; both scripts tested. |

## Tasks

- [x] **1.** RED: catalogue/credits/asset-name and `shouldAmbientPlay` tests in `AudioEffectsTest`.
- [x] **2.** RED: `TranslationNameTest` for `ContentLayer.shortName` in both scripts.
- [x] **3.** RED: `IconCatalogTest` pins `translationName`.
- [x] **4.** GREEN: seven-tone catalogue, credits, asset-name helper and the pure stop policy.
- [x] **5.** GREEN: `shortLayerName` shared by the reader's `PageLayer` and the player's label.
- [x] **6.** GREEN: `translationName` drawn in `Icon.kt`, rendered and checked at 13 dp; `ICONS.md` written.
- [x] **7.** Copy the six recordings; `TonePlayer` loads them from `asset:///tones/*.mp3` with no new player, no network and no re-prepare on level changes.
- [x] **8.** Decouple `AudioEffectsController` from transport; explicit stop from `ReaderViewModel.stopPlayback`.
- [x] **9.** `AmbientToneSheet` + clickable inline bed row; remove reciter list and repeat chip; translation name in `FeaturedVerseCard`; fa/en strings.
- [x] **10.** Screenshot fixtures: four tone-picker captures (light/dark × fa/en) and named translations in the player captures.
- [x] **11.** `DESIGN.md` §7, §9.6, §10.7 and §14 updated; `assembleDebug` and the full JVM suite green.

## Progress log

- 2026-12-08 — Recon: Pejvak's "Room tone" is a second looping ExoPlayer over six CC-licensed field recordings plus a generated room WAV. Hawraa had ported only four synthesised beds and slaved the second player to recitation transport (`syncPlayback(false)` → pause, `engine.clear()` → release). Owner confirmed the desired behaviour: continuous ambience until an explicit stop, with no regression to the low-overhead/zero-latency path.
- 2026-12-08 — Tasks 1–3: watched the new tests fail for the missing symbols, as expected for a new API.
- 2026-12-08 — Tasks 4–6: `AudioEffectsTest`, `TranslationNameTest` and `IconCatalogTest` green. The new mark was rendered through the draw-icons sheet at 13 dp on a dark surface before being added.
- 2026-12-08 — Tasks 7–9: all seven beds bundled and selectable; the bed no longer follows transport; player simplified; translation name rendered with the new mark.
- 2026-12-08 — Tasks 10–11: screenshot captures added and design contract updated. The full suite
  also exposed two pre-existing stale assertions in `QuranContentPacksTest` (they still expected an
  Ansarian-only base after Maleki was bundled by plan 10); updated to the shipped layer list.
- 2026-12-08 — Verified: `./gradlew test assembleDebug` green (774 tests), all six recordings present
  in `app-debug.apk`, and `asset:///` confirmed as a Media3 1.11.1 `DefaultDataSource` scheme.
