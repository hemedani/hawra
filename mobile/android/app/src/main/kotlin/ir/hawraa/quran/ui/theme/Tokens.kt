package ir.hawraa.quran.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Geometry tokens from DESIGN.md §4–5. One strictly-increasing radius ramp, a 4 dp
 * spacing rhythm, and named aliases (tile, segment, panel) so components never
 * hard-code a corner.
 */
@Immutable
data class Radius(
    val xs: Dp = 8.dp,
    val sm: Dp = 12.dp,
    val md: Dp = 16.dp,
    val lg: Dp = 20.dp,
    val card: Dp = 28.dp,
    val xl: Dp = 32.dp,
    val xxl: Dp = 40.dp,
    val pill: Dp = 999.dp,
) {
    val badge: Dp get() = sm
    val tile: Dp get() = sm
    val segment: Dp get() = lg
    val panel: Dp get() = card
}

@Immutable
data class Spacing(
    val none: Dp = 0.dp,
    val xxs: Dp = 2.dp,
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 12.dp,
    val lg: Dp = 16.dp,
    val xl: Dp = 20.dp,
    val xxl: Dp = 24.dp,
    val xxxl: Dp = 32.dp,
    val huge: Dp = 44.dp,
    val giant: Dp = 64.dp,
)

@Immutable
data class Tiles(
    val sm: Dp = 32.dp,
    val md: Dp = 40.dp,
    val lg: Dp = 48.dp,
    val xl: Dp = 56.dp,
    val hero: Dp = 76.dp,
    /** Size at which an identity tile switches to the hero numeral (twice [hero]). */
    val numeralHero: Dp = 152.dp,
)

@Immutable
data class Controls(
    val sm: Dp = 36.dp,
    val md: Dp = 40.dp,
    val lg: Dp = 44.dp,
    val xl: Dp = 52.dp,
    val play: Dp = 64.dp,
    val spinner: Dp = 20.dp,
    val spinnerStroke: Dp = 2.dp,
)

@Immutable
data class Bars(val thin: Dp = 4.dp, val thick: Dp = 6.dp, val seekerTrack: Dp = 2.dp, val seekerThumb: Dp = 12.dp)

@Immutable
data class IconSizes(val xs: Dp = 13.dp, val sm: Dp = 15.dp, val md: Dp = 18.dp, val lg: Dp = 22.dp, val xl: Dp = 26.dp, val hero: Dp = 44.dp)

@Immutable
data class DockGeometry(
    val playerHeight: Dp = 58.dp,
    val navHeight: Dp = 58.dp,
    val indicator: Dp = 40.dp,
    val icon: Dp = 22.dp,
    val iconActive: Dp = 20.dp,
    val touch: Dp = 44.dp,
    val margin: Dp = 10.dp,
    val inset: Dp = 12.dp,
) {
    /** Screens owe the dock this inset (sized for the dock at its tallest), never a literal. */
    val dockInset: Dp get() = playerHeight + navHeight + margin * 2 + inset

    /** Collapsed nav-only dock clearance. */
    val navInset: Dp get() = navHeight + margin * 2 + inset
}

/** Frost geometry (DESIGN.md §6 / plan 02). Shell chrome only. */
@Immutable
data class FrostGeometry(
    /**
     * Chrome-pane blur. 22 dp at 0.5x sample scale dissolves scrolling rows into
     * luminous colour washes without hitting Skia/HWUI kernel limits or muddying
     * the glass into a flat tint.
     */
    val blur: Dp = 22.dp,
    /**
     * The full-screen modal-backdrop blur (shell content hidden behind a sheet or the
     * player). Chrome panes — header, dock, mini-player — use [blur] instead.
     */
    val backdrop: Dp = 18.dp,
    /** Maximum height of the frosted pane's inner top catchlight. */
    val sheenCap: Dp = 28.dp,
    val noise: Float = 0.12f,
)

/** Floating header geometry. Height is a floor; a subtitle may grow it. */
@Immutable
data class HeaderGeometry(
    val margin: Dp = 10.dp,
    val minHeight: Dp = 72.dp,
    val contentPadding: Dp = 20.dp,
)

/** Glass pane anatomy (DESIGN.md §6): the top rim and contour hairline. */
@Immutable
data class GlassGeometry(
    val rimHeight: Dp = 3.dp,
    val borderWidth: Dp = 1.dp,
    val hairline: Dp = 1.dp,
)

/** The wave language (DESIGN.md §8). Shared by the dock seam, sheets and progress. */
@Immutable
data class WaveGeometry(
    val hairlineHeight: Dp = 6.dp,
    val hairlineAmplitude: Dp = 1.2.dp,
    val hairlineWavelength: Dp = 48.dp,
    val hairlineTaper: Dp = 12.dp,
    val hairlineStroke: Dp = 1.dp,
    val progressHeight: Dp = 16.dp,
    val progressWavelength: Dp = 40.dp,
    val progressAmplitude: Dp = 1.9.dp,
    val progressRestingAmplitudeScale: Float = 0.45f,
    val progressRestingWavelengthScale: Float = 1.7f,
    val progressRestingVariation: Float = 0.35f,
    val progressRestingTaper: Dp = 8.dp,
    val progressRestingStroke: Dp = 1.5.dp,
    val progressActiveVariation: Float = 0.2f,
    val progressActiveTaper: Dp = 5.dp,
    val progressActiveStroke: Dp = 2.dp,
    val progressHeadGlowRadius: Dp = 5.dp,
    val progressHeadRadius: Dp = 2.6.dp,
    val wakeLength: Dp = 54.dp,
    val wakeHeight: Dp = 10.dp,
    val wakeSpread: Dp = 2.2.dp,
    val wakeAmplitude: Dp = 1.6.dp,
    val wakeWavelength: Dp = 30.dp,
    val wakeDashLong: Dp = 9.dp,
    val wakeDashShort: Dp = 0.6.dp,
    val wakeGapTight: Dp = 2.6.dp,
    val wakeGapWide: Dp = 6.5.dp,
    val wakeThin: Dp = 1.dp,
    val wakeThick: Dp = 1.5.dp,
    val wakePhaseSpan: Float = 7f,
    /** The ambient picker's per-tone crest tiles: seven different waters, one recipe. */
    val toneChipHeight: Dp = 18.dp,
    val toneWavelengthBase: Dp = 14.dp,
    val toneWavelengthStep: Dp = 5.dp,
    val toneCrestBase: Float = 2.4f,
    val toneCrestStep: Float = 0.6f,
    val toneScaleStep: Float = 0.18f,
    val tonePhaseStep: Float = 0.85f,
    val toneTaper: Dp = 5.dp,
    val toneStroke: Dp = 1.dp,
    val toneVariation: Float = 0.5f,
    val toneAlphaBase: Float = 0.32f,
    val toneAlphaStep: Float = 0.2f,
    val toneSelectedSoftAlpha: Float = 0.14f,
    val toneSelectedBorderAlpha: Float = 0.45f,
)

/** The player identity tile (DESIGN.md §10.5): hero tile shadow, inner inset and size. */
@Immutable
data class PlayerGeometry(
    val heroShadow: Dp = 24.dp,
    val heroPadding: Dp = 5.dp,
    /** The full-screen player's identity tile: artwork scale, but a numeral instead of artwork. */
    val heroSize: Dp = 180.dp,
)

/**
 * The wave scrubber (DESIGN.md §10.6). Every number is Pejvak's: the same track is
 * drawn at `scale = 1f` in the player and [miniScale] in the dock, so the two can
 * never drift apart.
 */
@Immutable
data class ScrubberGeometry(
    val waveWavelength: Dp = 64.dp,
    val waveAmplitude: Dp = 3.dp,
    val waveStroke: Dp = 3.dp,
    val headDot: Dp = 5.5.dp,
    val headHalo: Dp = 9.dp,
    val headHaloAlpha: Float = 0.14f,
    val miniScale: Float = 0.55f,
    val miniHeight: Dp = 14.dp,
    val barWidth: Dp = 1.8.dp,
    val barPitch: Dp = 4.4.dp,
    val barHeight: Dp = 9.dp,
    val playedAlpha: Float = 0.92f,
    val restingAlpha: Float = 0.17f,
    val waitingAlpha: Float = 0.55f,
    val waitingTaper: Dp = 24.dp,
    val waitingVariation: Float = 0.25f,
    val activeTaper: Dp = 12.dp,
    val playedVariation: Float = 0.2f,
    val wakeLength: Dp = 190.dp,
    val wakeSpread: Dp = 10.5.dp,
    val wakePhase: Float = 1.5f,
    val wakeAlpha: Float = 0.62f,
    val wakeAmplitudeScale: Float = 0.35f,
    val wakeSecondScale: Float = 0.8f,
    val wakeSecondPhaseScale: Float = 1.45f,
    val markerDot: Dp = 3.dp,
    val markerHitSlop: Dp = 14.dp,
)

/** The transport bubbles and status line (DESIGN.md §10.6). */
@Immutable
data class TransportGeometry(
    val secondarySize: Dp = 48.dp,
    val playSize: Dp = Controls().play,
    val spinnerStroke: Dp = 2.dp,
    val spinnerScale: Float = 0.34f,
    val statusSpinnerSize: Dp = 14.dp,
    val statusSpinnerStroke: Dp = 1.5.dp,
    val statusSpacing: Dp = 8.dp,
    val statusLongWaitMs: Long = 8_000L,
)

/** The glass sheet's entry/exit motion and drag handle. */
@Immutable
data class SheetGeometry(
    val enterRise: Dp = 12.dp,
    val enterSway: Dp = 7.dp,
    val enterScale: Float = 0.018f,
    val handleWidth: Dp = 36.dp,
    val handleHeight: Dp = 4.dp,
    val crestTravel: Float = 5.2f,
    /** How far the full player must be pulled down before it dismisses. */
    val pullDismiss: Dp = 105.dp,
    /**
     * The pull is normalised over at least this much travel, so a short screen does not
     * fling the player away on what is really a small nudge.
     */
    val pullFloor: Dp = 420.dp,
    /** Downward release speed that completes a pull dismiss. */
    val pullFling: Dp = 520.dp,
    /** Progress span over which the floating card's rim fades as the sheet opens. */
    val rimFade: Float = 0.22f,
    /** Maximum frost scrim where the backdrop cannot blur (API 29–30). */
    val scrimMax: Float = 0.30f,
    /** Opaque reading canvas opacity at full screen. */
    val canvasFade: Float = 0.68f,
    /** Collapsed card shadow scale, relative to `spacing.sm`. */
    val shadowScale: Float = 1.15f,
    /** Ambient/spot shadow opacity while the card floats. */
    val shadowAmbient: Float = 0.22f,
    val shadowSpot: Float = 0.28f,
    /** The content's transform origin (fraction of the viewport) while it scales in. */
    val contentOriginX: Float = 0.5f,
    val contentOriginY: Float = 0.14f,
)

/**
 * Navigation motion (DESIGN.md §9 / plan 02 Task 7): the page-transition channels, the
 * ambient-canvas surge and the WaveSweep crest. Durations and amplitudes live here so no
 * navigation composable carries a raw number.
 */
@Immutable
data class NavMotionGeometry(
    val ambientSurgeMs: Int = 760,
    val ambientShiftX: Float = 0.06f,
    val ambientShiftY: Float = 0.055f,
    /** Ambient-canvas drift while crossing tabs; mirrored by the shell in RTL. */
    val canvasTabShift: Float = 1f,
    val canvasTabY: Float = -0.25f,
    val canvasPushX: Float = 0.25f,
    val canvasPushY: Float = -1f,
    val canvasPopX: Float = -0.25f,
    val canvasPopY: Float = 1f,
    /** Tab switch: lateral glide + buoyant crest. */
    val tabFadeInMs: Int = 240,
    val tabEnterMs: Int = 380,
    val tabEnterHorizontalDivisor: Int = 8,
    val tabEnterVerticalDivisor: Int = 48,
    val tabEnterScale: Float = 0.978f,
    val tabFadeOutMs: Int = 200,
    val tabExitMs: Int = 320,
    val tabExitHorizontalDivisor: Int = 10,
    val tabExitScale: Float = 0.975f,
    /** Push: rise into clarity while the parent recedes. */
    val pushFadeInMs: Int = 260,
    val pushEnterMs: Int = 420,
    val pushEnterVerticalDivisor: Int = 10,
    val pushEnterScale: Float = 0.945f,
    val pushFadeOutMs: Int = 210,
    val pushExitMs: Int = 360,
    val pushExitVerticalDivisor: Int = 22,
    val pushExitScale: Float = 0.96f,
    /** Pop: mirror the dive on the way back. */
    val popFadeInMs: Int = 260,
    val popEnterMs: Int = 380,
    val popEnterVerticalDivisor: Int = 22,
    val popEnterScale: Float = 0.96f,
    val popFadeOutMs: Int = 210,
    val popExitMs: Int = 360,
    val popExitVerticalDivisor: Int = 9,
    val popExitScale: Float = 0.95f,
)

/** The WaveSweep crest (DESIGN.md §9): aqua band, dual crests, swimmer and wake. */
@Immutable
data class WaveSweepGeometry(
    val durationMs: Int = 660,
    val wavelength: Dp = 88.dp,
    val bandHalf: Dp = 58.dp,
    val bandCyanAlpha: Float = 0.065f,
    val bandTealAlpha: Float = 0.045f,
    /** Tab drift: lateral swim at mid-height. */
    val tabCenterFraction: Float = 0.48f,
    val tabCenterOffset: Dp = 18.dp,
    val tabAmplitude: Dp = 8.dp,
    val tabPhaseSpan: Float = 4.2f,
    val tabEchoLag: Dp = 22.dp,
    /** Push: swim up from the bottom. */
    val pushStartX: Float = 0.12f,
    val pushSpanX: Float = 0.76f,
    val pushStartY: Float = 0.88f,
    val pushSpanY: Float = 0.76f,
    val pushAmplitude: Dp = 7.dp,
    val pushPhaseSpan: Float = 3.6f,
    val pushEchoLag: Dp = 24.dp,
    /** Pop: swim down from the top. */
    val popStartX: Float = 0.88f,
    val popSpanX: Float = 0.76f,
    val popStartY: Float = 0.14f,
    val popSpanY: Float = 0.74f,
    val popAmplitude: Dp = 6.5.dp,
    val popPhaseSpan: Float = 3.4f,
    val popEchoLag: Dp = 24.dp,
    val crestAlpha: Float = 0.28f,
    val echoCrestAlpha: Float = 0.22f,
    val crestStroke: Dp = 1.6.dp,
    val echoCrestStroke: Dp = 1.1.dp,
    val crestTaper: Dp = 28.dp,
    val crestVariation: Float = 0.35f,
    val echoAmplitudeScale: Float = 0.62f,
    val wakeSpread: Dp = 8.5.dp,
    val wakePhaseShift: Float = 0.85f,
    val wakeLength: Float = 128f,
    val wakeEchoLength: Float = 112f,
    val wakeAlpha: Float = 0.34f,
    val wakeEchoAlpha: Float = 0.28f,
    val wakeAmplitudeScale: Float = 0.42f,
    val haloRadius: Dp = 8.dp,
    val haloAlpha: Float = 0.18f,
    val tailLength: Dp = 11.dp,
    val tailStroke: Dp = 2.4.dp,
    val tailAlpha: Float = 0.55f,
    val headRadius: Dp = 2.8.dp,
    val headAlpha: Float = 0.86f,
)

/** The player body's own motion (DESIGN.md §10.12): hero entrance and the playing pulse. */
@Immutable
data class PlayerMorph(
    /** Scale the identity tile enters at on a track change, settling to 1. */
    val heroEntranceScale: Float = 0.96f,
    /** Bar count of the header's playing equaliser. */
    val pulseBars: Int = 4,
    /** Phase the equaliser holds under reduced motion. */
    val pulseStaticPhase: Float = 0.5f,
    /** Minimum bar height as a fraction of the control. */
    val pulseMin: Float = 0.3f,
    /** Resting bar height while nothing is playing. */
    val pulseIdle: Float = 0.28f,
)

/**
 * The player loader (DESIGN.md §9.6, plan 19 D99): a glider with a twin wake circling a
 * rippling current, knocked out of the accent disc. Every number lives here so the loader
 * draws no dp literal in UI code (§11).
 */
@Immutable
data class LoaderGeometry(
    /** The current's radius as a fraction of the disc, and the stroke that draws it. */
    val ringRadiusScale: Float = 0.30f,
    val ringStroke: Dp = 1.6.dp,
    val ringAlpha: Float = 0.30f,
    /** The ring is a *wavy* circle: this many crests around it, and how tall they ride. */
    val ringCrests: Int = 7,
    val ringAmplitude: Dp = 1.4.dp,
    /** The glider's head, its soft halo, and the tail that streams behind it. */
    val headRadius: Dp = 3.0.dp,
    val haloRadius: Dp = 7.5.dp,
    val haloAlpha: Float = 0.26f,
    val tailLength: Dp = 11.dp,
    val tailStroke: Dp = 2.2.dp,
    /** The wake: dots falling off the head along the ring, thinning and fading behind it. */
    val wakeArcDeg: Float = 74f,
    val wakeDots: Int = 9,
    val wakeAlpha: Float = 0.5f,
    val wakeDot: Dp = 1.7.dp,
    /** One full lap, and one wobble of the current. */
    val orbitMs: Int = 1_500,
    val wobbleMs: Int = 2_600,
    /** The angle the glider holds, and the current its phase holds, under reduced motion. */
    val staticAngleDeg: Float = -55f,
    val staticWobbleDeg: Float = 0f,
)

/** Skeleton loading rows. */
@Immutable
data class SkeletonGeometry(
    val lineHeight: Dp = 12.dp,
    val lineHeightSmall: Dp = 10.dp,
    val lineWidth: Float = 0.6f,
    val lineWidthSmall: Float = 0.4f,
)

/** The reader page (DESIGN.md §10.2): gutter, banner rhythm and pane metrics. */
@Immutable
data class ReaderGeometry(
    /** Wide enough to clear the page frame's inner rule (round 4, D51) with air to spare. */
    val pageGutter: Dp = 18.dp,
    /** Bleed above/below Quran text so stacked marks are never clipped (was a 6 dp literal). */
    val quranTextBleed: Dp = 6.dp,
    val bannerGap: Dp = 12.dp,
    val basmalaTop: Dp = 12.dp,
    val basmalaBottom: Dp = 8.dp,
    val afterBanner: Dp = 8.dp,
    /** Between complete verse units: half above + half below each block (round 3, D64). */
    val unitGap: Dp = 12.dp,
    /** The verse-number marker box (physically left; round 7 D56, formerly the Rub el Hizb shamsa). */
    val ornamentSize: Dp = 36.dp,
    /** Extra chamber width per additional digit in a verse number, so a large number never spills (round 7 D56). */
    val ornamentDigitExtra: Dp = 5.dp,
    /** The frame around the Arabic pane + verse number: inner air and stroke (round 3, D64). */
    val verseFramePaddingH: Dp = 8.dp,
    val verseFramePaddingV: Dp = 4.dp,
    val frameStroke: Dp = 1.dp,
    /** A pane's own inset, one step inside the verse frame (round 3, D64). */
    val panePaddingH: Dp = 8.dp,
    val panePaddingV: Dp = 6.dp,
    /** Layers share the verse frame's outer margins (round 3, D67 Option A). */
    val layerInset: Dp = 4.dp,
    /** Explicit air between a layer's rule and its pane (round 3, D64). */
    val ruleToPane: Dp = 4.dp,
    val selectionBar: Dp = 3.dp,
    /** The verse↔layer rule, now carrying the layer's name at its end (round 4, D49). */
    val dividerHeight: Dp = 22.dp,
    /** The rule's own motif size, decoupled from the band height (round 3, D64). */
    val dividerMotif: Dp = 15.dp,
    /** Gap between stacked translation/commentary layers (round 7, D58). */
    val layerSpacing: Dp = 8.dp,
    val dividerGap: Dp = 6.dp,
    /** Between the rule's hairline and the label's marks. */
    val dividerLabelGap: Dp = 8.dp,
    /** The translation/commentary layer-name label on the rule, in sp (round 7, D57; smaller than `bodySmall`). */
    val dividerLabelSp: Float = 11f,
    /** The custom layer marks (round 4, D50). */
    val markSize: Dp = 15.dp,
    val markGap: Dp = 5.dp,
    /**
     * The per-element play seal (round 8, D68): its drawn disc, its rim, and the invisible
     * square that makes every seal a real touch target.
     */
    val playSealSize: Dp = 30.dp,
    val playSealRing: Dp = 1.dp,
    val playSealTouch: Dp = 44.dp,
    /**
     * The sounding seal's live border (round 8, D71): a wavy ring drawn just inside the disc,
     * the progress arc and the moving dot. The wave is a slow sine around the circumference.
     */
    val playSealLiveRing: Dp = 1.4.dp,
    val playSealWaveAmplitude: Dp = 0.6.dp,
    val playSealWaveLength: Dp = 9.dp,
    val playSealDot: Dp = 2.4.dp,
    /**
     * A labelled layer rule grows to hold the play seal's touch target (round 8, D68). The seal
     * is why the band is taller; an unlabelled rule keeps [dividerHeight] and stays slim.
     */
    val layerRuleHeight: Dp = 44.dp,
    /** External air around a boundary rule, so it reads as its own event (round 3, D64). */
    val boundarySpacing: Dp = 8.dp,
    /** The full-width boundary separator: band, cartouche and its double rule. */
    val boundaryHeight: Dp = 44.dp,
    val boundaryCartoucheHeight: Dp = 30.dp,
    val boundaryCartoucheInset: Dp = 3.dp,
    val boundaryRuleGap: Dp = 3.dp,
    val boundaryDiamond: Dp = 3.dp,
    /**
     * The page-turn arrow that stands where a `‖` used to (round 5, D52).
     *
     * Drawn, not typed: a glyph would have to exist in the font, would point the wrong way in one
     * of the two locales, and would say "break" where the page says "cross over".
     */
    val boundaryArrow: Dp = 15.dp,
    val boundaryArrowGap: Dp = 6.dp,
    /** The page frame's double jadval (round 4, D51). */
    val frameInset: Dp = 6.dp,
    val frameGap: Dp = 3.dp,
    /** Fraction of the height over which the frame fades into the header and the dock. */
    val frameFade: Float = 0.11f,
    /** The surah heading's tazhib plate (round 4, D51). */
    val bannerHeight: Dp = 64.dp,
    val bannerNameHeight: Dp = 48.dp,
    val bannerSideHeight: Dp = 26.dp,
    val bannerNameSp: Float = 21f,
    val bannerSideSp: Float = 12f,
    val bannerRuleGap: Dp = 3.dp,
    val bannerCartoucheInset: Dp = 3.dp,
    val bannerDiamond: Dp = 3.dp,
    val bannerTip: Dp = 16.dp,
)

/**
 * Home's mark, its section rule and its verse cards (DESIGN.md §10.2).
 *
 * The three parallax amplitudes are **depth**, not decoration: the headpiece is the farthest
 * object and travels most, the wordmark a little, the tagline least. One shared tilt then reads as
 * a shallow box instead of three things sliding together. They are calibrated against the sea's
 * fish (whose nearest layer travels 25.6 dp) so the mark moves with the water rather than past it.
 */
@Immutable
data class HomeGeometry(
    /** The wordmark — the largest type in the app outside the reader's own. */
    val wordmarkSizeSp: Float = 38f,
    /** The tazhib headpiece above the wordmark: a khatam between two boteh-tipped rules. */
    val ornamentWidth: Dp = 124.dp,
    val ornamentHeight: Dp = 26.dp,
    val ornamentKhatam: Dp = 7.dp,
    val ornamentBoteh: Dp = 4.5.dp,
    /** The small filled diamond riding each flanking rule. */
    val ornamentKnot: Dp = 1.6.dp,
    /** Air between the khatam and the rule that leaves it. */
    val ornamentRuleGap: Dp = 6.dp,
    /** Air between the headpiece and the wordmark below it. */
    val headpieceGap: Dp = 10.dp,
    /**
     * The logo's tilt amplitudes, in dp at full tilt. The mark rides the water the way the fish do
     * (same signal, same direction), so it is calibrated against them: the nearest fish travels
     * 25.6 dp, and the mark stays under that while still being plainly visible. Three amplitudes
     * are what make it read as depth rather than as one plate sliding around.
     */
    val ornamentParallaxDp: Float = 16f,
    val wordmarkParallaxDp: Float = 10f,
    val taglineParallaxDp: Float = 5.5f,
    /** Vertical travel is damped exactly like the sea's, so the mark shares the tank's depth. */
    val logoPitchScale: Float = 0.6f,
    /** Breathing room above and below the logo: it is a mark on a wall, not a header. */
    val logoSpaceAbove: Dp = 40.dp,
    val logoSpaceBelow: Dp = 32.dp,
    /** Air between the wordmark and the line under it, so the tagline is not a descender. */
    val taglineGap: Dp = 8.dp,
    /** The section rule that opens the presets: khatam, hairline, label, boteh. */
    val ruleHeight: Dp = 30.dp,
    val ruleMotif: Dp = 9.dp,
    val ruleLabelSp: Float = 12f,
    val ruleLabelGap: Dp = 8.dp,
    /** A card's verse: reading size, not reader size — it is a quotation, not the page. */
    val recentVerseSizeSp: Float = 19f,
    val dailyVerseSizeSp: Float = 23f,
    /** Lines printed before a card's verse is cut; the reader opens the page to read on. */
    val recentVerseLines: Int = 2,
    val dailyVerseLines: Int = 3,
)

/**
 * The app guide's page (DESIGN.md §10.10).
 *
 * A screenshot is documentation, not a thumbnail: it has to be big enough to read the chrome in it,
 * which is why [shotAspect] is a tall plate rather than a square tile. The ratio is width ÷ height,
 * so `0.72` is a phone-ish portrait crop that still fits three cards on one screen.
 */
@Immutable
data class GuideGeometry(
    /** Width ÷ height of a screenshot plate. */
    val shotAspect: Float = 0.72f,
    /** Air between a plate and the line that names it. */
    val shotCaptionGap: Dp = 8.dp,
    /** Air above a chapter's first card, so the chapters do not run together. */
    val chapterGap: Dp = 28.dp,
    /** The chapter index chips: height and the gap between them. */
    val chipHeight: Dp = 34.dp,
    val chipGap: Dp = 8.dp,
    /** The numbered medallion in front of a chapter's title. */
    val chapterMark: Dp = 30.dp,
    /** Bullet glyph size inside an item card. */
    val bulletMark: Dp = 6.dp,
)

/**
 * The live deep-sea scene behind Home (plan 23).
 *
 * These are tuning constants, not chrome tokens: every number here was chosen by feel and is meant
 * to be adjusted on a device. They live here rather than inline in the composable so the "no literal
 * values in UI code" rule keeps holding for the background too.
 */
@Immutable
data class LiveSeaGeometry(
    /** Cover scale is multiplied by this so no parallax offset can ever expose an edge. */
    val overscan: Float = 1.14f,
    /** The plate's parallax amplitude, in dp of translation at full tilt; it moves opposite the tilt. */
    val plateParallaxDp: Float = 10f,
    /** Pitch (vertical) deliberately moves less than roll (horizontal), so the tank feels deep. */
    val pitchScale: Float = 0.6f,
    /** Normalised tilt (in -1..1) that produces the full effect: about ±17°. */
    val fullTiltRad: Float = 0.30f,
    /** Low-pass coefficient at ~30 Hz; small enough that the scene never jitters. */
    val tiltSmoothing: Float = 0.07f,
    /** Seconds for the neutral point to follow the reader's resting posture. */
    val recenterSeconds: Float = 7f,
    /** Sits on top of the fish so text keeps its contrast; background ink, three stops. */
    val scrimTop: Float = 0.16f,
    val scrimMidStop: Float = 0.42f,
    val scrimMid: Float = 0.10f,
    val scrimBottom: Float = 0.34f,
    /** Body-bend shader (API 33+): amplitude as a fraction of the fish's long axis, and its speed. */
    val bendAmplitude: Float = 0.035f,
    val bendFlutterHz: Float = 0.45f,
    val bendCycles: Float = 0.85f,
    /** A hard switch so the shader can be dropped if it ever costs frames. */
    val bendShaderEnabled: Boolean = true,
)

@Immutable
data class DownloadsGeometry(
    /**
     * Touch target of one cell in the span grid.
     *
     * `DESIGN.md` §11 asks for a 44 dp *target*, not a 44 dp mark, so the disc inside this box is
     * smaller — eleven columns of solid 44 dp discs would push the mushaf map and the download
     * action off the sheet.
     */
    val spanCell: Dp = 40.dp,
    val spanDisc: Dp = 30.dp,
    /** A one-verse span is drawn a touch larger, so "this is the start" survives a glance. */
    val spanDiscAnchor: Dp = 34.dp,
    /**
     * How tall the grid may grow before it scrolls on its own.
     *
     * 114 surahs at [spanCell] is fifteen rows; without a cap the reader has to scroll past all of
     * them to reach the estimate and the download button, which is the one control that must never
     * leave the screen while a span is being picked.
     */
    val spanAreaMax: Dp = 236.dp,
)

/**
 * The quick-move atlas (round 5, D54).
 *
 * The three bands are deliberately **different heights**: surah, juz and hizb are nested divisions
 * of unequal size, and a map that drew them as three equal stripes would say they are peers. The
 * surah band is the tallest because it is the one a reader thinks in.
 */
@Immutable
data class AtlasGeometry(
    /** Bands + the page ruler beneath them. */
    val height: Dp = 62.dp,
    val surahBand: Dp = 18.dp,
    val juzBand: Dp = 13.dp,
    val hizbBand: Dp = 10.dp,
    val bandGap: Dp = 4.dp,
    val ruler: Dp = 7.dp,
    /** The needle that crosses all three bands. */
    val needle: Dp = 2.dp,
    /** The khatam riding the needle's head — the thing the finger holds. */
    val knot: Dp = 9.dp,
    /** The soft light the needle casts on the map. */
    val halo: Dp = 14.dp,
    /** The ayah ribbon, scoped to one surah. */
    val ayahHeight: Dp = 26.dp,
    val ayahTick: Dp = 5.dp,
    val ayahTickActive: Dp = 14.dp,
    /** The row of four coordinates under the map. */
    val readoutGap: Dp = 18.dp,
    /** The single primary action that closes the sheet. */
    val goHeight: Dp = 50.dp,
    /** The command line above the map (round 6, D55). */
    val searchHeight: Dp = 46.dp,
    /** One interpretation pill — «صفحۀ ۵» · «جزء ۵» · «حزب ۵» · «سورۀ مائده». */
    val optionHeight: Dp = 32.dp,
    /** The all-pages grid in the page navigator: its own scroll area, capped so the input stays put. */
    val pagesGridMax: Dp = 300.dp,
    /** Smallest width one page button may take; the grid picks as many columns as fit. */
    val pageCellMin: Dp = 52.dp,
    /** Smallest width one surah button may take in the surahs tab. */
    val surahCellMin: Dp = 132.dp,
)

/**
 * The first-launch tutorial (DESIGN.md §10.13).
 *
 * The tutorial is a six-page pager: a drawn plate per page, a title, a body and a short bullet
 * list, with language pills at the top and a step row at the foot. Every number below is the
 * tutorial's own so the six pages share one rhythm; the plates' miniatures reuse the app's ordinary
 * geometry (spacing, radius, tiles, atlas) wherever they draw a piece of the real UI.
 */
@Immutable
data class OnboardingGeometry(
    /** Horizontal air between the screen edge and the pager. */
    val gutter: Dp = 20.dp,
    /** Padding inside a plate's glass card. */
    val platePadding: Dp = 14.dp,
    /** The plate's minimum height, so a sparse drawing still fills its card. */
    val plateMinHeight: Dp = 232.dp,
    /** Air between the plate and the title. */
    val plateToTitle: Dp = 22.dp,
    /** Air between the title and the body. */
    val titleToBody: Dp = 10.dp,
    /** Air between the body and the bullet list. */
    val bodyToBullets: Dp = 16.dp,
    /** Air between bullets. */
    val bulletGap: Dp = 8.dp,
    /** The gold diamond in front of a bullet. */
    val bulletDot: Dp = 5.dp,
    /** The page dots: a resting dot and the current pill. */
    val dot: Dp = 7.dp,
    val dotActiveWidth: Dp = 22.dp,
    val dotGap: Dp = 6.dp,
    /** Air between the pager and the foot controls. */
    val pagerToFoot: Dp = 12.dp,
    /** Air between the step row and the buttons. */
    val stepToButtons: Dp = 12.dp,
    /** Verse size inside the light/dark miniature pages of the script plate. */
    val miniVerseSp: Float = 14f,
    /** The miniature mushaf page's inner air. */
    val miniPagePadding: Dp = 10.dp,
    /** The miniature play seal on a preset step and a verse pane. */
    val miniSeal: Dp = 26.dp,
    /** The miniature tile in a preset header, history row or settings row. */
    val miniTile: Dp = 30.dp,
    /** The miniature row's vertical padding. */
    val miniRowPadding: Dp = 10.dp,
    /** Gap inside a miniature stack. */
    val miniGap: Dp = 8.dp,
    /** Height of the illustrative atlas in the move plate. */
    val miniAtlasHeight: Dp = 62.dp,
    /** Height of the miniature quick-move field and go pill. */
    val miniFieldHeight: Dp = 38.dp,
    val miniGoHeight: Dp = 42.dp,
    /** The arrow that links one preset step to the next, and its vertical run. */
    val stepLink: Dp = 14.dp,
    /** Width of the illustrative bands' gaps in the move plate's atlas. */
    val atlasBandGap: Dp = 4.dp,
    /** The needle's khatam knot in the illustrative atlas. */
    val atlasKnot: Dp = 8.dp,
    /** The history row's accent bar. */
    val rowBar: Dp = 3.dp,
    /** Height of the miniature twelve-week tide in the history plate. */
    val historyTideHeight: Dp = 44.dp,
    /** The settings plate's trailing value column width. */
    val settingsValueMax: Dp = 96.dp,
    /** The player plate's full-player shot: inner air around the miniature player. */
    val playerShotPadding: Dp = 8.dp,
    /** The small round transport/action bubbles in the player plate. */
    val playerBubble: Dp = 28.dp,
    /** The filled play/pause bubble in the player plate. */
    val playerPlay: Dp = 34.dp,
    /** Verse size inside the player plate's parchment card. */
    val playerVerseSp: Float = 14f,
)

/**
 * The Voyage page inside History (DESIGN.md §10.3.1).
 *
 * Five hand-drawn instruments over the same sittings the History list draws: a twelve-week tide,
 * the mushaf ring, a 24-hour clock rose, a pearl strand of sittings and a streamgraph of pattern
 * shares. Every number is a tuning constant, kept here so the charts draw no dp literal in UI code.
 */
@Immutable
data class StatsGeometry(
    /** The tide: one crest per day, a gold bead on days the reader sealed a manual sitting. */
    val tideHeight: Dp = 128.dp,
    val tideStroke: Dp = 2.dp,
    val tideDot: Dp = 3.6.dp,
    val tideDotMarked: Dp = 3.dp,
    val tideHalo: Dp = 9.dp,
    val tideEdgePad: Dp = 8.dp,
    val tideWeekTick: Dp = 4.dp,
    /** The mushaf ring: 114 true-scale surah rays, session arcs outside them, juz ticks inside. */
    val ringSize: Dp = 248.dp,
    val ringRayBase: Dp = 72.dp,
    val ringRayMax: Dp = 28.dp,
    val ringRayWidth: Dp = 2.2.dp,
    val ringArcInner: Dp = 106.dp,
    val ringArcOuter: Dp = 116.dp,
    val ringRayDot: Dp = 2.4.dp,
    val ringRayDotOffset: Dp = 5.dp,
    val ringJuzInner: Dp = 60.dp,
    val ringJuzOuter: Dp = 67.dp,
    val ringAutoAlpha: Float = 0.22f,
    val ringManualAlpha: Float = 0.55f,
    val ringMinSweepDeg: Float = 0.6f,
    val ringCenterWidth: Dp = 124.dp,
    /** The clock rose: 24 hour petals around a dial, with four hour labels. */
    val clockSize: Dp = 248.dp,
    val clockInner: Dp = 46.dp,
    val clockPetalMax: Dp = 60.dp,
    val clockPetalWidth: Dp = 5.dp,
    val clockTipHalo: Dp = 9.dp,
    val clockTipDot: Dp = 3.2.dp,
    val clockGuideAlpha: Float = 0.10f,
    val clockLabelGap: Dp = 10.dp,
    val clockLabelSp: Float = 10f,
    val clockCenterWidth: Dp = 92.dp,
    /** The strand: a tasbih of pearls, one per sitting, sized by duration. */
    val strandHeight: Dp = 92.dp,
    val strandBeadMin: Dp = 2.8.dp,
    val strandBeadMax: Dp = 11.dp,
    val strandThread: Dp = 1.dp,
    val strandAmplitude: Dp = 13.dp,
    val strandCycles: Float = 1.35f,
    val strandHaloScale: Float = 1.8f,
    val strandSheenScale: Float = 0.28f,
    val strandRingGap: Dp = 4.dp,
    /** The rivers: a stacked streamgraph of pattern shares with a wavy inner boundary. */
    val riverHeight: Dp = 104.dp,
    val riverWavelength: Dp = 150.dp,
    val riverAmplitude: Dp = 5.5.dp,
    val riverMinBand: Dp = 7.dp,
    val riverSampleStep: Dp = 6.dp,
    val riverEdgeAlpha: Float = 0.24f,
    /** Shared readouts: legend dots, the coverage ring, mini bars, the hero numeral. */
    val legendDot: Dp = 8.dp,
    val coverageRing: Dp = 78.dp,
    val coverageStroke: Dp = 5.dp,
    val coverageTrackAlpha: Float = 0.16f,
    val miniBarHeight: Dp = 5.dp,
    val heroNumeralSp: Float = 54f,
    val factTile: Dp = 30.dp,
)

/**
 * The preset statistics page (DESIGN.md §10.6.1).
 *
 * The recitation ring is the centrepiece: 6,236 ayah ticks around a circle whose height is the
 * repeat tier. Every number here is a tuning constant, so the screen composes no dp/sp literal.
 */
@Immutable
data class PresetStatsGeometry(
    /** The recitation ring: base radius, four tier heights, tick width, juz ticks and guides. */
    val ringSize: Dp = 248.dp,
    val ringBase: Dp = 70.dp,
    val ringOnce: Dp = 12.dp,
    val ringTwice: Dp = 24.dp,
    val ringThrice: Dp = 36.dp,
    val ringMany: Dp = 48.dp,
    val ringTickWidth: Dp = 1.2.dp,
    val ringUntouchedLength: Dp = 2.5.dp,
    val ringUntouchedAlpha: Float = 0.14f,
    val ringGuideAlpha: Float = 0.10f,
    val ringJuzInner: Dp = 56.dp,
    val ringJuzOuter: Dp = 64.dp,
    val ringJuzAlpha: Float = 0.18f,
    val ringOnceAlpha: Float = 0.38f,
    val ringTwiceAlpha: Float = 0.58f,
    val ringThriceAlpha: Float = 0.78f,
    val ringManyAlpha: Float = 1f,
    val ringCenterWidth: Dp = 112.dp,
    /** The compact hero coverage ring. */
    val coverageRing: Dp = 78.dp,
    val coverageStroke: Dp = 5.dp,
    val coverageTrackAlpha: Float = 0.16f,
    /** The repeat distribution bars. */
    val bucketBarHeight: Dp = 8.dp,
    val bucketTrackAlpha: Float = 0.12f,
    val bucketLabelWidth: Dp = 76.dp,
    val bucketCountWidth: Dp = 44.dp,
    /** Fill alphas shared by the repeat, juz and preset bars. */
    val barFillAlpha: Float = 0.85f,
    val barTrackAlpha: Float = 0.12f,
    /** The thirty-juz tile grid. */
    val juzColumns: Int = 5,
    val juzTileHeight: Dp = 44.dp,
    val juzTileGap: Dp = 6.dp,
    val juzTileTrackAlpha: Float = 0.07f,
    val juzTileFillAlpha: Float = 0.30f,
    val juzTileBorderAlpha: Float = 0.65f,
    val juzDot: Dp = 4.dp,
    val juzDotInset: Dp = 5.dp,
    /** The most-returned-verses beads: one dot per completed pass, capped at echoMaxBeads. */
    val echoBead: Dp = 6.dp,
    val echoBeadGap: Dp = 3.dp,
    val echoMaxBeads: Int = 8,
    /** The surah skyline: 114 bars, one per surah (single-preset page). */
    val skylineHeight: Dp = 84.dp,
    val skylineBarMin: Dp = 1.5.dp,
    val skylineUntouchedHeight: Dp = 2.dp,
    val skylineUntouchedAlpha: Float = 0.16f,
    val skylineBarGap: Dp = 1.dp,
    val skylineGuideAlpha: Float = 0.10f,
    /** The per-preset rows. */
    val presetBarHeight: Dp = 6.dp,
    val presetBarTrackAlpha: Float = 0.12f,
    /** Shared readouts: legend swatches, mini bars, the hero numeral. */
    val legendSwatch: Dp = 8.dp,
    val legendRingAlpha: Float = 0.85f,
    val miniBarHeight: Dp = 5.dp,
    val heroNumeralSp: Float = 54f,
)

/**
 * The search screen (plan 29, DESIGN.md §10.14).
 *
 * Every measurement the screen needs beyond the shared scale: the input field, the match cards,
 * the distribution strip and the builder/save sheets. Kept here so the screen composes no literal
 * dp/sp of its own.
 */
@Immutable
data class SearchGeometry(
    /** The query field's touch height and inner air. */
    val fieldHeight: Dp = 52.dp,
    val fieldPadding: Dp = 14.dp,
    /** The Uthmani quotation inside a result card: a quotation, not the reader page. */
    val verseSizeSp: Float = 21f,
    val verseMaxLines: Int = 4,
    /** A translation match under the verse. */
    val translationSizeSp: Float = 14f,
    val translationMaxLines: Int = 3,
    /** The distribution strip: 114 narrow bars, scaled to the busiest surah. */
    val distributionHeight: Dp = 36.dp,
    val distributionBarMin: Dp = 1.dp,
    val distributionBarGap: Dp = 1.dp,
    /** Gap between result cards. */
    val resultGap: Dp = 12.dp,
    /** Corner radius of the small match-kind badge. */
    val badgeRadius: Dp = 8.dp,
    val badgePaddingH: Dp = 8.dp,
    val badgePaddingV: Dp = 3.dp,
    /** Highlight alpha over chrome (the mushaf uses its own accentSoft token). */
    val highlightAlpha: Float = 0.22f,
    /** Tint behind a match-kind badge. */
    val badgeAlpha: Float = 0.14f,
    /** Width of a modal sheet's field / the builder's compact controls. */
    val sheetFieldHeight: Dp = 48.dp,
    val builderFieldHeight: Dp = 44.dp,
    /** Maximum height of the query builder's clause list before it scrolls. */
    val builderListMax: Dp = 240.dp,
    /** The example/history/saved row's trailing glyph. */
    val rowGlyph: Dp = 16.dp,
    /** How many suggestion chips are offered at most. */
    val maxSuggestions: Int = 8,
    /** How many examples are offered on the initial screen. */
    val maxExamples: Int = 6,
)

@Immutable
data class HawraaGeometry(
    val radius: Radius = Radius(),
    val spacing: Spacing = Spacing(),
    val tiles: Tiles = Tiles(),
    val controls: Controls = Controls(),
    val bars: Bars = Bars(),
    val icons: IconSizes = IconSizes(),
    val dock: DockGeometry = DockGeometry(),
    val frost: FrostGeometry = FrostGeometry(),
    val header: HeaderGeometry = HeaderGeometry(),
    val glass: GlassGeometry = GlassGeometry(),
    val wave: WaveGeometry = WaveGeometry(),
    val player: PlayerGeometry = PlayerGeometry(),
    val scrubber: ScrubberGeometry = ScrubberGeometry(),
    val transport: TransportGeometry = TransportGeometry(),
    val sheet: SheetGeometry = SheetGeometry(),
    val downloads: DownloadsGeometry = DownloadsGeometry(),
    val playerMorph: PlayerMorph = PlayerMorph(),
    val loader: LoaderGeometry = LoaderGeometry(),
    val skeleton: SkeletonGeometry = SkeletonGeometry(),
    val reader: ReaderGeometry = ReaderGeometry(),
    val atlas: AtlasGeometry = AtlasGeometry(),
    val home: HomeGeometry = HomeGeometry(),
    val guide: GuideGeometry = GuideGeometry(),
    val onboarding: OnboardingGeometry = OnboardingGeometry(),
    val stats: StatsGeometry = StatsGeometry(),
    val presetStats: PresetStatsGeometry = PresetStatsGeometry(),
    val search: SearchGeometry = SearchGeometry(),
    val liveSea: LiveSeaGeometry = LiveSeaGeometry(),
    val navMotion: NavMotionGeometry = NavMotionGeometry(),
    val waveSweep: WaveSweepGeometry = WaveSweepGeometry(),
    val maxContentWidth: Dp = 760.dp,
) {
    val touchTarget: Dp get() = dock.touch
    val screenPadding: Dp get() = header.contentPadding
}

val LocalHawraaGeometry = staticCompositionLocalOf { HawraaGeometry() }

/** Corner scales with tile size (DESIGN.md §5). */
fun tileRadius(size: Dp): Dp = when {
    size <= 32.dp -> 8.dp
    size <= 40.dp -> 12.dp
    size <= 48.dp -> 12.dp
    size <= 56.dp -> 16.dp
    else -> 20.dp
}
