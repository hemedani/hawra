package ir.hawraa.quran.ui.screens.presets

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import ir.hawraa.quran.R
import ir.hawraa.quran.domain.preset.RepeatTier
import ir.hawraa.quran.domain.preset.SurahRecitation
import ir.hawraa.quran.domain.recitation.AyahNumbering
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalHawraaTokens
import ir.hawraa.quran.ui.theme.PresetStatsGeometry
import kotlin.math.cos
import kotlin.math.sin

/**
 * The preset statistics instruments (DESIGN.md §10.6.1).
 *
 * One centrepiece — [RecitationRing] — draws the whole Quran as 6,236 radial ticks around a
 * circle: a tick's height and brightness are the ayah's repeat tier, so an untouched stretch
 * stays a faint stubble on the base circle while a verse read twice or more rises above it.
 * Every colour comes from the theme tokens and every length from
 * [ir.hawraa.quran.ui.theme.PresetStatsGeometry], so the charts re-theme like the rest of the app.
 */

/**
 * The recitation ring: the entire Quran, one tick per ayah, height = how many times it was
 * recited across every preset.
 *
 * The ring starts at 12 o'clock with `1:1` and runs clockwise, so the order on screen is the
 * order of the mushaf. The 30 juz boundaries are the quiet inner ticks; the two guide circles
 * mark the untouched baseline and the tallest tier. A tick is never shorter than the baseline:
 * even an untouched ayah keeps a faint stub so the circle always reads as the whole book.
 */
@Composable
internal fun RecitationRing(
    playsByAyah: List<Int>,
    modifier: Modifier = Modifier,
) {
    val geom = LocalHawraaGeometry.current
    val geo = geom.presetStats
    val tokens = LocalHawraaTokens.current
    val accent = tokens.accent
    val a11y = stringResource(R.string.preset_stats_ring_a11y)

    Canvas(
        modifier = modifier
            .size(geo.ringSize)
            .testTag("preset_stats_ring_chart")
            .semantics { contentDescription = a11y },
    ) {
        val hairline = geom.glass.hairline.toPx()
        val cx = size.width / 2f
        val cy = size.height / 2f
        val total = AyahNumbering.TOTAL_AYAHS
        val rBase = geo.ringBase.toPx()
        val heights = floatArrayOf(
            geo.ringOnce.toPx(),
            geo.ringTwice.toPx(),
            geo.ringThrice.toPx(),
            geo.ringMany.toPx(),
        )
        val alphas = floatArrayOf(
            geo.ringOnceAlpha,
            geo.ringTwiceAlpha,
            geo.ringThriceAlpha,
            geo.ringManyAlpha,
        )
        val tickWidth = geo.ringTickWidth.toPx()
        val untouchedLength = geo.ringUntouchedLength.toPx()

        fun point(angle: Float, radius: Float): Offset {
            val radians = Math.toRadians(angle.toDouble())
            return Offset(cx + cos(radians).toFloat() * radius, cy + sin(radians).toFloat() * radius)
        }

        // Guides: the baseline every ayah grows from, and the ceiling of the tallest tier.
        drawCircle(
            color = accent.copy(alpha = geo.ringGuideAlpha),
            radius = rBase,
            center = Offset(cx, cy),
            style = Stroke(width = hairline),
        )
        drawCircle(
            color = accent.copy(alpha = geo.ringGuideAlpha * 0.7f),
            radius = rBase + heights.last(),
            center = Offset(cx, cy),
            style = Stroke(width = hairline),
        )

        // Juz ticks inside the baseline: thirty quiet landmarks around the book.
        val juzInner = geo.ringJuzInner.toPx()
        val juzOuter = geo.ringJuzOuter.toPx()
        for (juz in 1..AyahNumbering.JUZ_COUNT) {
            val (surah, ayah) = AyahNumbering.juzStart(juz) ?: continue
            val start = AyahNumbering.globalAyah(surah, ayah) ?: continue
            val angle = -90f + 360f * (start - 1) / total
            drawLine(
                color = accent.copy(alpha = geo.ringJuzAlpha),
                start = point(angle, juzInner),
                end = point(angle, juzOuter),
                strokeWidth = hairline,
            )
        }

        // One tick per ayah: untouched = faint stub, recited = a ray whose height is its tier.
        val step = 360f / total
        for (index in 0 until total) {
            val plays = playsByAyah.getOrElse(index) { 0 }
            val angle = -90f + (index + 0.5f) * step
            if (plays <= 0) {
                drawLine(
                    color = accent.copy(alpha = geo.ringUntouchedAlpha),
                    start = point(angle, rBase),
                    end = point(angle, rBase + untouchedLength),
                    strokeWidth = tickWidth * 0.6f,
                    cap = StrokeCap.Butt,
                )
                continue
            }
            val tier = RepeatTier.of(plays) ?: continue
            val slot = tier.index - 1
            drawLine(
                color = accent.copy(alpha = alphas[slot]),
                start = point(angle, rBase),
                end = point(angle, rBase + heights[slot]),
                strokeWidth = tickWidth,
                cap = StrokeCap.Butt,
            )
        }
    }
}

/**
 * The surah skyline (single-preset page): the 114 surahs as one bar each, in mushaf order.
 *
 * A bar's height is the share of that surah the preset has covered (a completed surah reaches the
 * full height) and its brightness is the surah's highest repeat tier, so the skyline shows both
 * breadth and returns at a glance. Untouched surahs keep a faint stub on the baseline so the row
 * always reads as all 114. In RTL the skyline starts at the right edge (surah 1 on the right),
 * the way a list does; the ring, being circular, is never mirrored.
 */
@Composable
internal fun SurahConstellation(
    surahs: List<SurahRecitation>,
    modifier: Modifier = Modifier,
) {
    val geom = LocalHawraaGeometry.current
    val geo = geom.presetStats
    val accent = LocalHawraaTokens.current.accent
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val a11y = stringResource(R.string.preset_stats_surahs_a11y)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(geo.skylineHeight)
            .testTag("preset_stats_surahs_chart")
            .semantics { contentDescription = a11y },
    ) {
        val count = AyahNumbering.SURAH_COUNT
        val slot = size.width / count
        val gap = geo.skylineBarGap.toPx()
        val barWidth = (slot - gap).coerceAtLeast(1f)
        val corner = CornerRadius(barWidth / 2f)
        val baseline = size.height
        val untouched = geo.skylineUntouchedHeight.toPx()
        val minBar = geo.skylineBarMin.toPx()

        drawLine(
            color = accent.copy(alpha = geo.skylineGuideAlpha),
            start = Offset(0f, baseline),
            end = Offset(size.width, baseline),
            strokeWidth = geom.glass.hairline.toPx(),
        )

        for (index in 0 until count) {
            val surah = surahs.getOrNull(index) ?: continue
            val slotIndex = if (rtl) count - 1 - index else index
            val x = slotIndex * slot + gap / 2f
            if (surah.coveredAyahs <= 0) {
                drawRoundRect(
                    color = accent.copy(alpha = geo.skylineUntouchedAlpha),
                    topLeft = Offset(x, baseline - untouched),
                    size = Size(barWidth, untouched),
                    cornerRadius = corner,
                )
                continue
            }
            val height = (baseline * surah.fraction.coerceIn(0f, 1f)).coerceAtLeast(minBar)
            val tier = RepeatTier.of(surah.maxPlays) ?: RepeatTier.ONCE
            drawRoundRect(
                color = accent.copy(alpha = tierAlpha(tier, geo)),
                topLeft = Offset(x, baseline - height),
                size = Size(barWidth, height),
                cornerRadius = corner,
            )
        }
    }
}

/** The same brightness ladder the ring uses, so a bar's tone means the same tier as a tick's. */
internal fun tierAlpha(tier: RepeatTier, geo: PresetStatsGeometry): Float = when (tier) {
    RepeatTier.ONCE -> geo.ringOnceAlpha
    RepeatTier.TWICE -> geo.ringTwiceAlpha
    RepeatTier.THRICE -> geo.ringThriceAlpha
    RepeatTier.MANY -> geo.ringManyAlpha
}

/** The small ring on the hero card: how much of the whole Quran the ledger covers. */
@Composable
internal fun PresetCoverageRing(
    fraction: Float,
    centerText: String,
    modifier: Modifier = Modifier,
) {
    val geo = LocalHawraaGeometry.current.presetStats
    val tokens = LocalHawraaTokens.current
    Box(
        modifier = modifier
            .size(geo.coverageRing)
            .testTag("preset_stats_coverage_ring"),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = geo.coverageStroke.toPx()
            val radius = (minOf(size.width, size.height) - stroke) / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                color = tokens.accent.copy(alpha = geo.coverageTrackAlpha),
                radius = radius,
                center = center,
                style = Stroke(width = stroke),
            )
            val sweep = 360f * fraction.coerceIn(0f, 1f)
            if (sweep > 0f) {
                drawArc(
                    color = tokens.accent,
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = Size(radius * 2f, radius * 2f),
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
        }
        Text(
            text = centerText,
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = tokens.accent,
            maxLines = 1,
        )
    }
}
