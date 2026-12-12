# Plan 23 — Live “aquarium” background on Home

> Owner request (2026-12-12): replace Home's static backdrop with a calm deep-sea scene of separate
> layers — a luminous plate, five slowly drifting koi, and a gyroscope parallax that shifts each layer
> by a different amount. Home only; no other screen changes.

**Sector:** `mobile/android/` · **Contract:** `docs/DESIGN.md` · **Predecessors:** Plan 02 (glass
shell), Plan 01 (Home)

---

## 1. Scope

- A single `LiveSeaBackground(modifier, enabled)` composable mounted **behind Home content only**.
- Assets copied from `ignore-scripts/live_background_assets/` into `res/drawable-nodpi/`.
- Fish motion is continuous, slow, sine-only: drift along each fish's heading, perpendicular wander,
  vertical bob, body sway, and (API 33+) a tail-bend shader.
- Gyroscope parallax via `TYPE_GAME_ROTATION_VECTOR` → `TYPE_ROTATION_VECTOR` → `TYPE_ACCELEROMETER`,
  with a slowly recentring baseline and a low-pass filter.
- Reduce-motion and battery saver show a still scene and register no sensor.
- A Settings toggle (default ON), persisted in `SettingsRepository`, localised fa/en/ar.

Non-goals: no WebView/Lottie/new libraries; no colour literals outside `ui/theme/`; no change to any
other screen; nothing committed.

## 2. Assets (copied, snake_case, `res/drawable-nodpi/`)

| source | resource | size |
|---|---|---|
| `background/bg_plate_portrait.webp` | `home_bg_plate.webp` | 1365 × 2048 opaque |
| `fish/fishC.webp` | `home_fish_c.webp` | 296 × 368 |
| `fish/fishB.webp` | `home_fish_b.webp` | 322 × 261 |
| `fish/fishA.webp` | `home_fish_a.webp` | 117 × 168 |
| `fish/fishD.webp` | `home_fish_d.webp` | 63 × 74 |
| `fish/fishE.webp` | `home_fish_e.webp` | 29 × 46 |

Decoded footprint ≈ 12.5 MB (< 25 MB). PNG originals stay out of `res/`.

## 3. Architecture

```
ui/screens/home/livebackground/
├── FishSpec.kt          # plate fit + the five fish table (fractions of 1365×2048, from manifest.json)
├── TiltParallax.kt      # sensor selection, display-rotation remap, recentring baseline, low-pass
├── FishBend.kt          # AGSL RuntimeShader warp (API 33+), optional behind a boolean
└── LiveSeaBackground.kt # layers + scrim + one frame loop; previews
```

- Draw order: plate → far fish (D, E, A) → mid (B) → near (C) → theme scrim.
- Plate is cover-fitted, **overscanned 1.14×**, centred on the plate's centre; parallax can never
  expose an edge.
- Per-frame reads happen only inside `graphicsLayer {}` / `draw` lambdas; one
  `withInfiniteAnimationFrameNanos` loop drives all fish. No per-frame recomposition.
- Sensors and the frame loop are torn down on `ON_PAUSE`/`ON_STOP`; they never run under reduced
  motion or battery saver.
- Tuning constants live in `LiveSeaGeometry` (`ui/theme/Tokens.kt`), including the parallax
  amplitudes, the ±17° full-tilt, the scrim stops and the bend switch.

## 4. Acceptance checklist

- [x] Assets copied under `res/drawable-nodpi/` with snake_case names.
- [x] `LiveSeaBackground` mounted behind Home content only.
- [x] Fish table derived from `manifest.json`; motion is sine-only with per-fish unrelated periods.
- [x] Gyroscope parallax (game → rotation vector → accelerometer), recentring baseline, low-pass.
- [x] Reduce-motion / battery saver → still scene, no sensors.
- [x] Theme scrim drawn over the scene from theme colours.
- [x] Settings toggle persisted (default ON) with fa/en/ar strings.
- [x] `@Preview` light + dark.
- [x] Home screenshot captures kept idle-safe (reduced motion) and now show the scene.
- [x] `./gradlew assembleDebug` green; full JVM suite green; APK at
  `app/build/outputs/apk/debug/app-debug.apk`.
- [x] Screenshots inspected in both themes (scene-only + on Home), Persian and English.

## 5. Progress log

- **2026-12-12 — initial implementation.** Copied the six WebP assets; added `LiveSeaGeometry` to
  the token file; added `liveBackgroundEnabled` to `SettingsRepository` (default true), its
  `SettingsViewModel` flow and a token-coloured `ToggleRow` in the Appearance & language section.
  Built `ui/screens/home/livebackground/`: a manifest-derived `FishSpec` table, a sensor-backed
  `TiltParallax` with display-rotation remapping and a 7 s recentring baseline, an optional AGSL
  `FishBend` (API 33+, disabled below), and the `LiveSeaBackground` composable (single frame loop,
  layer-only transforms, theme scrim, light/dark previews). Mounted it behind Home inside a
  `Box`, and fed the setting through `HomeViewModel`/`HomeUiState`. Updated `HomeScreenshotTest`
  (reduced motion so the infinite loop never blocks the capture) and `PersianLaunchTest` (scene off
  to keep the launch assertion focused).
- **2026-12-12 — RTL placement defect fixed.** The first scene captures showed only two fish, both
  near the right edge. Cause: a sized `Image` under `Box`'s `TopStart` is placed at the **start**
  edge, which is the **right** edge in the Persian/Arabic RTL context, and the layer then added a
  physical left-based `translationX` on top — so every fish was shifted right by its own width and
  most left the screen. The scene is pure decoration, so `LiveSeaBackground` now provides
  `LocalLayoutDirection = Ltr` for its own subtree only; "left" means left in every locale, and all
  five fish land on their manifest positions. Added `LiveSeaScreenshotTest` (light/dark scene-only
  captures) to make the placement visible, and battery saver is now tracked **live** via
  `ACTION_POWER_SAVE_MODE_CHANGED` rather than sampled once on resume. **Verified:** `assembleDebug`
  + full JVM suite **BUILD SUCCESSFUL**; scene captures show A, B, C, D and E in both themes; Home
  captures show the scene behind the floating cards in fa/en, light/dark. **Not device-tested:**
  the real gyroscope response, the AGSL tail-bend on API 33+, and how the drift reads in motion — those
  need the owner's phone. The plan's `@Preview`s cover the static frame only.
- **2026-12-12 — rotation-safe tilt.** `MainActivity` declares
  `configChanges=orientation|screenSize|…`, so it is **not** recreated on rotation; the first version
  captured `display.rotation` once at sensor registration and would have remapped for the old
  orientation afterwards. `TiltListener` now reads the current display rotation per sample. Also tried
  absolute `BiasAlignment(-1,-1)` to avoid the LTR pin, but in this Compose version it still anchored
  to the right under RTL, so the verified fix remains `CompositionLocalProvider(LocalLayoutDirection
  provides Ltr)` around the scene subtree only.
