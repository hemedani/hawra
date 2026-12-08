# Plan 16 — Zen mode, a breathing card, and an ambience that ends with the run

**Status:** done (2026-12-08). Owner's correction to plan 15: the bed must stop when the recitation
is paused or finishes, but must not cut during loading, verse changes or a spoken translation.
Also: the featured card's box should breathe when its content changes, and the player should offer a
zen mode that leaves only the verse, its sounding translation, the progress bar and a close button.

## Decisions

| ID | Decision | Why | Cost / risk |
|---|---|---|---|
| D85 | **The ambient bed follows the recitation run, not every silent frame inside it.** Pause and natural end stop it; buffering, verse changes and a TTS translation step keep it. A 400 ms grace absorbs the gap between cues, and a spoken step holds the bed explicitly across its `engine.clear()`. | The owner heard the previous "never stops" rule as wrong once a run ended. They still want zero dropout during loading and switching. | Two new `PlaybackEffects` signals (`setAmbientActive`, `setAmbientHeld`) and explicit engine sites instead of `sounding` alone; TTS hold lives in `PresetPlayer` with `try/finally`. The second ExoPlayer, `asset:///` loading and dB volume path are untouched. |
| D86 | **The featured card animates its own size** when the verse or translation changes: `animateContentSize` on the frame plus an `AnimatedContent`/`SizeTransform` crossfade of the text. | A verse swap that jumps height reads as a glitch on a reading surface. | Reduced motion substitutes the final value; no new colour or font. |
| D87 | **Zen mode is a state of the full player.** A drawn mark inside the featured card expands that card to fill the space the chrome gives back; header, status, origin, transport, volume/bed rows and options fade and slide away. Progress bar and a close button remain — that button returns to the normal player with the reverse motion. | The owner wants to read the verse and the one translation sounding, undisturbed, without losing playback position or a way back. | One local boolean in `PlayerContent`; no route, no store state. Reduced motion snaps every transition. |
| D88 | **`zen` is a drawn glyph** — a sun resting on a still horizon — added to `ICON_GLYPHS` and `ICONS.md`. | No stock glyph says "settle into this verse"; a fullscreen bracket says expand, not why. | Two strokes in the existing 24 dp / 1.7 round family, checked at 13 dp via the draw-icons sheet. |

## Tasks

- [x] **1.** RED: `shouldAmbientPlay` gains run/held inputs; `PresetPlayerTest` pins the hold across a TTS cue.
- [x] **2.** GREEN: interface signals, controller grace + hold, engine sites, preset hold.
- [x] **3.** Draw `zen`, render it at 13 dp, add it to the catalog and `ICONS.md`.
- [x] **4.** Animate the featured card's size and text swap.
- [x] **5.** Zen mode: chrome transitions, growing card, close-to-player.
- [x] **6.** Screenshots: zen light/dark × fa/en; full suite and `assembleDebug` green.

## Progress log

- 2026-12-08 — Owner corrected the ambient rule: stop at pause/finish, keep through load/switch/TTS. Recon found `syncPlayback` carries `sounding = isPlaying || buffering`, which cannot distinguish a pause from loading, and that a TTS step clears the engine. Chose explicit run/held signals over overloading `sounding`.
- 2026-12-08 — Tasks 1–2: new tests failed for the missing API, then passed with the grace and hold in place. A TTS cue holds the bed until the utterance finishes, errors or is cancelled.
- 2026-12-08 — Tasks 3–5: zen mark drawn and checked; card breathes, chrome fades/slides, close returns to the player.
- 2026-12-08 — Task 6: four zen captures added and inspected; `DESIGN.md` updated; plan 15 marked superseded where it disagrees.
