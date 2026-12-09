# Prompts 19 — the player's motion, made seamless

> Append-only. New decisions are added as numbered entries; existing entries are never rewritten —
> a superseded choice gets a new entry that names the old one.

## Owner's brief (2026-12-09, verbatim)

> I have some issues with the animations on the Main Player and Zen Mode screens.
> Some elements lack animations entirely—for instance, the loader appears abruptly, and its design is
> quite unappealing. (It should be redesigned to align with the project's aesthetic—a fusion of modern
> Iranian-Islamic art, inspired by the movement of ocean waves and fish.)
> Other animations suffer from glitches; for example, the transitions between verses and their
> translations happen suddenly and glitchily.
> I want all the animations to be smooth, aesthetically pleasing, and production-ready. Please review and
> refine them all, ensuring everything is fluid, seamless, and free of any lag or glitches.
> Use proper skills for create and edit animations please.

## Decisions (why, in order)

- **D98 — one size owner.** The verse/translation glitch was diagnosed from the code, not from taste:
  `FeaturedVerseCard` runs `Modifier.animateContentSize` on the `GlassSurface` *and* an `AnimatedContent`
  with its own `SizeTransform(clip = false)` on the text inside it (PlayerContent.kt:469 and :539). Both
  animate the same vertical dimension of overlapping boxes on different clocks. The fix is to give each
  property exactly one owner: `animateContentSize` animates the card's height (and is the only thing that
  can, because it also covers the zen grow — a zen toggle changes the card's `weight`, not `contentKey`),
  and the inner `AnimatedContent` is reduced to a pure crossfade. This supersedes plan 16 D86, which is
  where the two were first combined.
- **D99 — swimmer on a circular current.** There is no installed animation skill; the project's own motion
  language (`ui/theme/Motion.kt`, `ui/components/Wave.kt`, `ui/components/WaveSweep.kt`) is the reference.
  `WaveSweep` already draws "a gliding swimmer trailing a twin wake" — the fish the owner described — so the
  loader is rebuilt from that recipe rather than a new primitive. The Material `CircularProgressIndicator`
  is off-brand and reads as a generic web spinner. The filled accent disc and the press-to-stop are kept so
  the affordance and the contrast contract survive.
- **D100 — the swap is animated.** "The loader appears abruptly" is the `if (waiting)` branch in
  `TransportControls` cutting from a play triangle to a ring in one frame. An `AnimatedContent` over that one
  slot fades and scales the loader in.
- **D101 — one water language.** The status line's Material spinner is replaced by an inline wave so the
  player is not two bespoke waves plus a Material arc.
- **D102 — re-time, don't reinvent.** The chrome and zen fades move onto `OceanSwellEasing` with matched
  durations so enter and exit read as one gesture reversed. The dock→player morph is the player's real
  entrance, so it is read for correctness and only changed if a pop is actually seen.

## Scope the owner set

- Screens: **Main Player + Zen mode** (the player sheet), including its loader, the play↔loader swap, the
  verse/translation transitions, chrome/zen fades and the dock→player morph entrance.
- Out of scope this round: the Reader screen's verse transitions and the navigation `WaveSweep` (the owner
  picked the player-only scope from the offered options).
- On-device light/dark/gesture checks remain the owner's, per the standing gate.
