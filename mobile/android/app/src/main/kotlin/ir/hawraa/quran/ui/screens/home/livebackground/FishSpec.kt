package ir.hawraa.quran.ui.screens.home.livebackground

import androidx.annotation.DrawableRes
import ir.hawraa.quran.R

/**
 * The plate's pixel size, straight from `ignore-scripts/live_background_assets/manifest.json`.
 * Every fish home position below is expressed as a fraction of these, so the scene scales with the
 * plate on any screen instead of living at fixed pixels.
 */
internal const val PLATE_WIDTH_PX = 1365f
internal const val PLATE_HEIGHT_PX = 2048f

/** How much of the drift amplitude a fish wanders sideways: a soft figure-eight, not a wobble. */
internal const val WANDER_RATIO = 0.4f

/**
 * Where the plate lands on screen. `left`/`top` can be negative: the plate is always scaled to
 * *cover* and then overscanned, so it deliberately spills past every edge and no parallax offset
 * can expose the field behind it.
 */
internal data class PlateRect(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
) {
    fun x(fraction: Float): Float = left + fraction * width
    fun y(fraction: Float): Float = top + fraction * height
}

/**
 * Cover-fit the plate, centred horizontally on the plate's own centre (so both the left fish and the
 * right fish stay as far inside the view as the portrait crop allows), with [overscan] extra scale.
 */
internal fun fitPlate(screenWidth: Float, screenHeight: Float, overscan: Float): PlateRect {
    if (screenWidth <= 0f || screenHeight <= 0f) return PlateRect(0f, 0f, 0f, 0f)
    val cover = maxOf(screenWidth / PLATE_WIDTH_PX, screenHeight / PLATE_HEIGHT_PX)
    val scale = cover * overscan
    val width = PLATE_WIDTH_PX * scale
    val height = PLATE_HEIGHT_PX * scale
    return PlateRect(
        left = (screenWidth - width) / 2f,
        top = (screenHeight - height) / 2f,
        width = width,
        height = height,
    )
}

/**
 * One fish in the scene.
 *
 * Positions and sizes are fractions of the plate (from the manifest, so they are not hand-typed
 * pixels). Motion is entirely continuous time: every offset is a sine, each fish has its own
 * unrelated periods, and nothing travels far enough to read as "swimming across".
 *
 * [headingDeg] is the nose direction in screen degrees (0° = right, 90° = down); it only orients the
 * drift axis — the painted fish already faces the right way. [parallaxDp] is signed: negative layers
 * move opposite the tilt (behind the plane), positive ones with it.
 */
internal data class FishSpec(
    @DrawableRes val drawable: Int,
    val homeX: Float,
    val homeY: Float,
    val widthFraction: Float,
    val alpha: Float,
    val headingDeg: Float,
    val driftAmplitude: Float,
    val driftPeriod: Float,
    val driftPhase: Float,
    val wanderPeriod: Float,
    val wanderPhase: Float,
    val bobFraction: Float,
    val bobPeriod: Float,
    val bobPhase: Float,
    val swayDeg: Float,
    val swayHz: Float,
    val swayPhase: Float,
    val parallaxDp: Float,
    val tailFlip: Boolean,
)

/**
 * Draw order is back to front: far fish (D, E, A) → mid (B) → near (C). C is the largest, moves most
 * and reads brightest; D and E are tiny and recede.
 */
internal val FISH_SPECS: List<FishSpec> = listOf(
    // fishD — tiny, far, right of centre.
    FishSpec(
        drawable = R.drawable.home_fish_d,
        homeX = 790f / PLATE_WIDTH_PX,
        homeY = 1388f / PLATE_HEIGHT_PX,
        widthFraction = 63f / PLATE_WIDTH_PX,
        alpha = 0.50f,
        headingDeg = 135f,
        driftAmplitude = 0.020f,
        driftPeriod = 55f,
        driftPhase = 5.0f,
        wanderPeriod = 70f,
        wanderPhase = 2.4f,
        bobFraction = 0.009f,
        bobPeriod = 9f,
        bobPhase = 2.2f,
        swayDeg = 1.0f,
        swayHz = 0.12f,
        swayPhase = 0.9f,
        parallaxDp = -16f,
        tailFlip = false,
    ),
    // fishE — the smallest speck, just under D.
    FishSpec(
        drawable = R.drawable.home_fish_e,
        homeX = 800f / PLATE_WIDTH_PX,
        homeY = 1475f / PLATE_HEIGHT_PX,
        widthFraction = 29f / PLATE_WIDTH_PX,
        alpha = 0.50f,
        headingDeg = 105f,
        driftAmplitude = 0.020f,
        driftPeriod = 70f,
        driftPhase = 0.9f,
        wanderPeriod = 110f,
        wanderPhase = 5.3f,
        bobFraction = 0.008f,
        bobPeriod = 10.5f,
        bobPhase = 3.6f,
        swayDeg = 0.9f,
        swayHz = 0.11f,
        swayPhase = 4.1f,
        parallaxDp = -16f,
        tailFlip = false,
    ),
    // fishA — small, upper left.
    FishSpec(
        drawable = R.drawable.home_fish_a,
        homeX = 309f / PLATE_WIDTH_PX,
        homeY = 804f / PLATE_HEIGHT_PX,
        widthFraction = 117f / PLATE_WIDTH_PX,
        alpha = 0.58f,
        headingDeg = 60f,
        driftAmplitude = 0.022f,
        driftPeriod = 62f,
        driftPhase = 0.4f,
        wanderPeriod = 84f,
        wanderPhase = 1.7f,
        bobFraction = 0.010f,
        bobPeriod = 11f,
        bobPhase = 0.2f,
        swayDeg = 1.1f,
        swayHz = 0.10f,
        swayPhase = 0.3f,
        parallaxDp = -16f,
        tailFlip = true,
    ),
    // fishB — large, lower left, mid depth.
    FishSpec(
        drawable = R.drawable.home_fish_b,
        homeX = 170f / PLATE_WIDTH_PX,
        homeY = 1318f / PLATE_HEIGHT_PX,
        widthFraction = 322f / PLATE_WIDTH_PX,
        alpha = 0.62f,
        headingDeg = 35f,
        driftAmplitude = 0.028f,
        driftPeriod = 78f,
        driftPhase = 2.1f,
        wanderPeriod = 96f,
        wanderPhase = 0.5f,
        bobFraction = 0.011f,
        bobPeriod = 12.5f,
        bobPhase = 1.1f,
        swayDeg = 1.2f,
        swayHz = 0.09f,
        swayPhase = 2.0f,
        parallaxDp = 12f,
        tailFlip = true,
    ),
    // fishC — near, the hero of the scene.
    FishSpec(
        drawable = R.drawable.home_fish_c,
        homeX = 860f / PLATE_WIDTH_PX,
        homeY = 1038f / PLATE_HEIGHT_PX,
        widthFraction = 296f / PLATE_WIDTH_PX,
        alpha = 0.66f,
        headingDeg = -60f,
        driftAmplitude = 0.035f,
        driftPeriod = 90f,
        driftPhase = 4.0f,
        wanderPeriod = 118f,
        wanderPhase = 3.1f,
        bobFraction = 0.013f,
        bobPeriod = 13f,
        bobPhase = 0.7f,
        swayDeg = 1.2f,
        swayHz = 0.12f,
        swayPhase = 1.2f,
        parallaxDp = 25.6f,
        tailFlip = true,
    ),
)
