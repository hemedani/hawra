package ir.hawraa.quran.ui.screens.history

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import ir.hawraa.quran.R
import ir.hawraa.quran.domain.activity.ReadingVoyage
import ir.hawraa.quran.domain.activity.VoyageBead
import ir.hawraa.quran.domain.activity.VoyageDay
import ir.hawraa.quran.domain.activity.VoyageHour
import ir.hawraa.quran.domain.recitation.AyahNumbering
import ir.hawraa.quran.ui.theme.LocalGlassColors
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalHawraaTokens
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The Voyage's five instruments (DESIGN.md §10.3.1).
 *
 * Each is a single `Canvas` that reads only theme tokens and [ir.hawraa.quran.ui.theme.StatsGeometry],
 * so it re-themes, re-localises its labels and screenshots in both themes like every other surface.
 * The shapes are deliberately different from one another — a swell, a ring, a rose, a strand, a
 * streamgraph — because each answers a different question about the same sittings:
 * *when*, *where*, *at what hour*, *how long*, *with which pattern*.
 */

/** One pattern's band in the river chart: its share, and the aurora ramp that colours it. */
internal data class RiverBand(
    val key: String,
    val weight: Float,
    val start: Color,
    val end: Color,
)

/**
 * A smooth curve through [points] using the midpoint-cubic recipe: every segment enters and
 * leaves its point horizontally, so a day's crest never gets a sharp corner and the swell never
 * overshoots a value it does not have.
 */
internal fun smoothCurve(points: List<Offset>): Path {
    val path = Path()
    if (points.isEmpty()) return path
    path.moveTo(points[0].x, points[0].y)
    for (index in 1 until points.size) {
        val previous = points[index - 1]
        val current = points[index]
        val midX = (previous.x + current.x) / 2f
        path.cubicTo(midX, previous.y, midX, current.y, current.x, current.y)
    }
    return path
}

/**
 * Which day a horizontal touch at [x] picks on the tide chart.
 *
 * In RTL the oldest day sits at the physical right, so the fraction is mirrored; the result is
 * clamped to the window, which is what makes dragging past either edge stay on the first/last day
 * instead of throwing.
 */
internal fun tideIndexAt(x: Float, width: Float, count: Int, rtl: Boolean): Int {
    if (count <= 1 || width <= 0f) return 0
    val fraction = (if (rtl) 1f - x / width else x / width).coerceIn(0f, 1f)
    return (fraction * (count - 1)).roundToInt().coerceIn(0, count - 1)
}

/**
 * The tide: a twelve-week swell with one crest per day.
 *
 * The height is square-rooted so a five-minute day is still visible beside a two-hour one; a gold
 * bead marks a day the reader sealed a manual sitting, and the selected day gets a soft halo and a
 * hairline drop to the waterline. Tap or drag picks a day — the readout above the chart is the
 * accessible copy of what the finger is pointing at.
 */
@Composable
internal fun TideChart(
    days: List<VoyageDay>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val geo = LocalHawraaGeometry.current.stats
    val tokens = LocalHawraaTokens.current
    val glass = LocalGlassColors.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val accent = tokens.accent
    val mark = glass.mark
    val maxSeconds = remember(days) { days.maxOfOrNull { it.seconds }?.coerceAtLeast(1) ?: 1 }
    val a11y = stringResource(R.string.stats_tide_a11y)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(geo.tideHeight)
            .testTag("stats_tide_chart")
            .semantics { contentDescription = a11y }
            .pointerInput(days.size, rtl) {
                detectTapGestures { offset ->
                    if (days.isNotEmpty()) {
                        onSelect(tideIndexAt(offset.x, size.width.toFloat(), days.size, rtl))
                    }
                }
            }
            .pointerInput(days.size, rtl) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        if (days.isNotEmpty()) {
                            onSelect(tideIndexAt(offset.x, size.width.toFloat(), days.size, rtl))
                        }
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        if (days.isNotEmpty()) {
                            onSelect(tideIndexAt(change.position.x, size.width.toFloat(), days.size, rtl))
                        }
                    },
                )
            },
    ) {
        if (days.isEmpty()) return@Canvas
        val w = size.width
        val h = size.height
        val pad = geo.tideEdgePad.toPx()
        val top = pad
        val bottom = h - pad
        val span = (w - pad * 2).coerceAtLeast(1f)
        val stroke = geo.tideStroke.toPx()

        fun xAt(index: Int): Float {
            val t = if (days.size <= 1) 0f else index.toFloat() / days.lastIndex
            return if (rtl) w - pad - t * span else pad + t * span
        }

        fun yAt(seconds: Int): Float {
            val factor = sqrt(seconds.toFloat() / maxSeconds)
            return bottom - factor * (bottom - top)
        }

        // The waterline, and a tick where each week begins.
        drawLine(
            color = accent.copy(alpha = 0.18f),
            start = Offset(pad, bottom),
            end = Offset(w - pad, bottom),
            strokeWidth = stroke * 0.5f,
        )
        val weeks = (days.size / 7).coerceAtLeast(1)
        for (week in 0..weeks) {
            val x = xAt((week * 7).coerceAtMost(days.lastIndex))
            drawLine(
                color = accent.copy(alpha = 0.16f),
                start = Offset(x, bottom),
                end = Offset(x, bottom + geo.tideWeekTick.toPx()),
                strokeWidth = stroke * 0.5f,
            )
        }

        val points = days.mapIndexed { index, day -> Offset(xAt(index), yAt(day.seconds)) }
        val line = smoothCurve(points)
        val fill = Path().apply {
            addPath(line)
            lineTo(xAt(days.lastIndex), bottom)
            lineTo(xAt(0), bottom)
            close()
        }
        drawPath(
            path = fill,
            brush = Brush.verticalGradient(
                colors = listOf(accent.copy(alpha = 0.36f), accent.copy(alpha = 0.02f)),
                startY = top,
                endY = bottom,
            ),
        )
        drawPath(
            path = line,
            color = accent.copy(alpha = 0.95f),
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        // Gold beads: days the reader sealed a manual sitting.
        val markRadius = geo.tideDotMarked.toPx()
        days.forEachIndexed { index, day ->
            if (day.marked) {
                val y = yAt(day.seconds).coerceAtMost(bottom - markRadius)
                drawCircle(color = mark, radius = markRadius, center = Offset(xAt(index), y))
            }
        }

        val current = selected.coerceIn(0, days.lastIndex)
        val sx = xAt(current)
        val sy = yAt(days[current].seconds)
        drawLine(
            color = accent.copy(alpha = 0.35f),
            start = Offset(sx, sy),
            end = Offset(sx, bottom),
            strokeWidth = stroke * 0.5f,
        )
        drawCircle(color = accent.copy(alpha = 0.16f), radius = geo.tideHalo.toPx(), center = Offset(sx, sy))
        drawCircle(color = accent, radius = geo.tideDot.toPx(), center = Offset(sx, sy))
    }
}

/**
 * The mushaf ring: the whole book as one circle.
 *
 * Each surah owns an arc proportional to its **ayah count**, so al-Baqarah is as wide as it is long
 * and al-Ikhlas is a sliver — the ring is the mushaf's own scale, not a list of equal petals. Inside
 * the ring a ray grows from the surah's time (square-rooted), and a gold dot marks a surah that has
 * at least one sealed manual sitting. Outside it every sitting is drawn as an arc from its first to
 * its last verse, so repeated passages glow brighter and the untouched parts stay dark. The juz
 * boundaries are the short ticks inside the ray band.
 */
@Composable
internal fun MushafRing(
    voyage: ReadingVoyage,
    modifier: Modifier = Modifier,
) {
    val geom = LocalHawraaGeometry.current
    val geo = geom.stats
    val tokens = LocalHawraaTokens.current
    val glass = LocalGlassColors.current
    val accent = tokens.accent
    val mark = glass.mark
    val a11y = stringResource(R.string.stats_ring_a11y)

    Canvas(
        modifier = modifier
            .size(geo.ringSize)
            .testTag("stats_ring_chart")
            .semantics { contentDescription = a11y },
    ) {
        val hairline = geom.glass.hairline.toPx()
        val cx = size.width / 2f
        val cy = size.height / 2f
        val total = AyahNumbering.TOTAL_AYAHS.toFloat()
        val rBase = geo.ringRayBase.toPx()
        val rRayMax = geo.ringRayMax.toPx()
        val rArcInner = geo.ringArcInner.toPx()
        val rArcOuter = geo.ringArcOuter.toPx()
        val rArcMid = (rArcInner + rArcOuter) / 2f
        val arcWidth = (rArcOuter - rArcInner).coerceAtLeast(1f)
        val rayWidth = geo.ringRayWidth.toPx()
        val dotRadius = geo.ringRayDot.toPx()
        val dotOffset = geo.ringRayDotOffset.toPx()
        val juzInner = geo.ringJuzInner.toPx()
        val juzOuter = geo.ringJuzOuter.toPx()

        fun angleOf(globalAyah: Int): Float = -90f + 360f * (globalAyah - 1) / total
        fun point(angle: Float, radius: Float): Offset {
            val radians = Math.toRadians(angle.toDouble())
            return Offset(cx + cos(radians).toFloat() * radius, cy + sin(radians).toFloat() * radius)
        }

        // Juz ticks inside the ray band: 30 quiet dividers around the book.
        for (juz in 1..AyahNumbering.JUZ_COUNT) {
            val start = AyahNumbering.juzStart(juz)?.let { AyahNumbering.globalAyah(it.first, it.second) } ?: continue
            val angle = angleOf(start)
            drawLine(
                color = accent.copy(alpha = 0.20f),
                start = point(angle, juzInner),
                end = point(angle, juzOuter),
                strokeWidth = hairline,
            )
        }

        // Surah rays, true-scale by ayah count.
        val maxSurahSeconds = voyage.surahs.maxOfOrNull { it.seconds }?.coerceAtLeast(1) ?: 1
        var cumulative = 0
        voyage.surahs.forEach { surah ->
            val ayahs = AyahNumbering.ayahCount(surah.number).coerceAtLeast(1)
            val slotStart = -90f + 360f * cumulative / total
            val sweep = 360f * ayahs / total
            cumulative += ayahs
            val angle = slotStart + sweep / 2f
            if (surah.seconds > 0) {
                val intensity = sqrt(surah.seconds.toFloat() / maxSurahSeconds)
                val length = rRayMax * (0.18f + 0.82f * intensity)
                drawLine(
                    color = accent.copy(alpha = 0.40f + 0.55f * intensity),
                    start = point(angle, rBase),
                    end = point(angle, rBase + length),
                    strokeWidth = rayWidth,
                    cap = StrokeCap.Round,
                )
                if (surah.manualSessions > 0) {
                    drawCircle(
                        color = mark,
                        radius = dotRadius,
                        center = point(angle, rBase + length + dotOffset),
                    )
                }
            } else {
                // Untouched: a faint tick so the whole mushaf still reads as a ring.
                drawLine(
                    color = accent.copy(alpha = 0.16f),
                    start = point(angle, rBase - rayWidth),
                    end = point(angle, rBase + rayWidth),
                    strokeWidth = rayWidth * 0.5f,
                    cap = StrokeCap.Round,
                )
            }
        }

        // Session arcs: each sitting from its first to its last verse.
        val arcTopLeft = Offset(cx - rArcMid, cy - rArcMid)
        val arcSize = Size(rArcMid * 2f, rArcMid * 2f)
        voyage.spans.forEach { span ->
            val startAngle = angleOf(span.fromAyah)
            val sweep = (360f * (span.toAyah - span.fromAyah + 1) / total)
                .coerceAtLeast(geo.ringMinSweepDeg)
            drawArc(
                color = if (span.manual) {
                    mark.copy(alpha = geo.ringManualAlpha)
                } else {
                    accent.copy(alpha = geo.ringAutoAlpha)
                },
                startAngle = startAngle,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = arcWidth, cap = StrokeCap.Round),
            )
        }
    }
}

/**
 * The clock rose: the 24 hours as petals around a dial.
 *
 * Hour 0 sits at the top and the day runs clockwise, so the shape is a clock face the reader
 * already knows how to read. A petal's length is the square root of the time that started in that
 * hour; the peak hour carries a glowing tip, and the centre names its two-hour span.
 */
@Composable
internal fun ClockRose(
    hours: List<VoyageHour>,
    peakHour: Int?,
    hourLabels: List<String>,
    modifier: Modifier = Modifier,
) {
    val geom = LocalHawraaGeometry.current
    val geo = geom.stats
    val tokens = LocalHawraaTokens.current
    val accent = tokens.accent
    val a11y = stringResource(R.string.stats_clock_a11y)
    val labelStyle = MaterialTheme.typography.labelSmall.copy(
        fontSize = geo.clockLabelSp.sp,
        color = tokens.textTertiary,
    )
    val measurer = rememberTextMeasurer()

    Canvas(
        modifier = modifier
            .size(geo.clockSize)
            .testTag("stats_clock_chart")
            .semantics { contentDescription = a11y },
    ) {
        val hairline = geom.glass.hairline.toPx()
        if (hours.size < 24) return@Canvas
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r0 = geo.clockInner.toPx()
        val rMax = geo.clockPetalMax.toPx()
        val petalWidth = geo.clockPetalWidth.toPx()
        val maxSeconds = hours.maxOfOrNull { it.seconds }?.coerceAtLeast(1) ?: 1

        fun angleOf(hour: Int): Float = -90f + (hour + 0.5f) * 15f
        fun point(angle: Float, radius: Float): Offset {
            val radians = Math.toRadians(angle.toDouble())
            return Offset(cx + cos(radians).toFloat() * radius, cy + sin(radians).toFloat() * radius)
        }

        drawCircle(
            color = accent.copy(alpha = geo.clockGuideAlpha),
            radius = r0,
            center = Offset(cx, cy),
            style = Stroke(width = hairline),
        )
        drawCircle(
            color = accent.copy(alpha = geo.clockGuideAlpha * 0.7f),
            radius = r0 + rMax,
            center = Offset(cx, cy),
            style = Stroke(width = hairline),
        )

        hours.forEach { hour ->
            val angle = angleOf(hour.hour)
            if (hour.seconds > 0) {
                val intensity = sqrt(hour.seconds.toFloat() / maxSeconds)
                val length = rMax * (0.16f + 0.84f * intensity)
                drawLine(
                    color = accent.copy(alpha = 0.42f + 0.58f * intensity),
                    start = point(angle, r0),
                    end = point(angle, r0 + length),
                    strokeWidth = petalWidth,
                    cap = StrokeCap.Round,
                )
                if (hour.hour == peakHour) {
                    val tip = point(angle, r0 + length)
                    drawCircle(color = accent.copy(alpha = 0.16f), radius = geo.clockTipHalo.toPx(), center = tip)
                    drawCircle(color = accent, radius = geo.clockTipDot.toPx(), center = tip)
                }
            } else {
                drawCircle(color = accent.copy(alpha = 0.20f), radius = petalWidth / 2f, center = point(angle, r0))
            }
        }

        val labelRadius = r0 + rMax + geo.clockLabelGap.toPx()
        listOf(0, 6, 12, 18).forEachIndexed { index, hour ->
            val text = hourLabels.getOrNull(index) ?: return@forEachIndexed
            val layout = measurer.measure(AnnotatedString(text), labelStyle)
            val anchor = point(-90f + hour * 15f, labelRadius)
            drawText(
                textLayoutResult = layout,
                topLeft = Offset(
                    anchor.x - layout.size.width / 2f,
                    anchor.y - layout.size.height / 2f,
                ),
            )
        }
    }
}

/**
 * The strand: a tasbih of pearls, one per sitting.
 *
 * The newest sitting is at the start edge and the strand winds gently from there. A pearl's
 * diameter grows with the square root of the sitting's time, so a long recitation is visibly a
 * larger pearl; automatic pearls are cool white-to-teal, and a sealed manual sitting is gold —
 * the same meaning `mark` carries everywhere. The longest pearl wears a thin ring so the eye has
 * one anchor on a long strand.
 */
@Composable
internal fun PearlStrand(
    beads: List<VoyageBead>,
    modifier: Modifier = Modifier,
) {
    val geo = LocalHawraaGeometry.current.stats
    val tokens = LocalHawraaTokens.current
    val glass = LocalGlassColors.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val accent = tokens.accent
    val mark = glass.mark
    val a11y = stringResource(R.string.stats_strand_a11y)

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("stats_strand_chart")
            .semantics { contentDescription = a11y },
    ) {
        if (beads.isEmpty()) return@Canvas
        val w = size.width
        val h = size.height
        val maxRadius = geo.strandBeadMax.toPx()
        val minRadius = geo.strandBeadMin.toPx()
        val ringGap = geo.strandRingGap.toPx()
        val pad = maxRadius + ringGap
        val span = (w - pad * 2).coerceAtLeast(1f)
        val cy = h / 2f
        val amplitude = geo.strandAmplitude.toPx()
        val maxSeconds = beads.maxOfOrNull { it.seconds }?.coerceAtLeast(1) ?: 1
        val longestId = beads.maxByOrNull { it.seconds }?.clientId

        fun xAt(index: Int): Float {
            val t = if (beads.size <= 1) 0f else index.toFloat() / beads.lastIndex
            return if (rtl) w - pad - t * span else pad + t * span
        }

        fun yAt(index: Int): Float {
            val t = if (beads.size <= 1) 0.5f else index.toFloat() / beads.lastIndex
            return cy + sin(t * Math.PI.toFloat() * 2f * geo.strandCycles) * amplitude
        }

        val points = beads.indices.map { Offset(xAt(it), yAt(it)) }
        drawPath(
            path = smoothCurve(points),
            color = accent.copy(alpha = 0.22f),
            style = Stroke(width = geo.strandThread.toPx(), cap = StrokeCap.Round),
        )

        beads.forEachIndexed { index, bead ->
            val center = points[index]
            val radius = minRadius + (maxRadius - minRadius) * sqrt(bead.seconds.toFloat() / maxSeconds)
            val base = if (bead.manual) mark else accent
            val shadow = if (bead.manual) mark else glass.accentTeal
            if (radius > minRadius * 2f) {
                drawCircle(
                    color = base.copy(alpha = 0.10f),
                    radius = radius * geo.strandHaloScale,
                    center = center,
                )
            }
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        tokens.text.copy(alpha = if (bead.manual) 0.90f else 0.98f),
                        shadow.copy(alpha = if (bead.manual) 0.86f else 0.62f),
                    ),
                    center = Offset(
                        center.x - radius * geo.strandSheenScale,
                        center.y - radius * geo.strandSheenScale,
                    ),
                    radius = radius * 1.6f,
                ),
                radius = radius,
                center = center,
            )
            if (bead.clientId == longestId) {
                drawCircle(
                    color = accent.copy(alpha = 0.55f),
                    radius = radius + ringGap,
                    center = center,
                    style = Stroke(width = geo.strandThread.toPx() * 1.2f),
                )
            }
        }
    }
}

/**
 * The rivers: a stacked streamgraph of pattern shares.
 *
 * Bands are stacked largest-first, thickness proportional to each pattern's share of the time
 * (with a floor so a rare pattern is still a visible thread), and the inner boundaries undulate at
 * different phases so the stack reads as currents rather than a stacked bar. The whole canvas is
 * clipped to the card's radius, so the currents run edge to edge inside the plate.
 */
@Composable
internal fun RiverBands(
    bands: List<RiverBand>,
    modifier: Modifier = Modifier,
) {
    val geom = LocalHawraaGeometry.current
    val geo = geom.stats
    val tokens = LocalHawraaTokens.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val a11y = stringResource(R.string.stats_rivers_a11y)
    val shape = RoundedCornerShape(geom.radius.md)

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .clip(shape)
            .testTag("stats_rivers_chart")
            .semantics { contentDescription = a11y },
    ) {
        val hairline = geom.glass.hairline.toPx()
        if (bands.isEmpty()) return@Canvas
        val w = size.width
        val h = size.height
        val totalWeight = bands.sumOf { it.weight.coerceAtLeast(0f).toDouble() }.toFloat()
        if (totalWeight <= 0f) return@Canvas

        val minBand = geo.riverMinBand.toPx()
        val raw = bands.map { it.weight.coerceAtLeast(0f) / totalWeight * h }
        val floored = raw.map { maxOf(it, minBand) }
        val scale = h / floored.sum()
        val heights = floored.map { it * scale }
        val amplitude = minOf(geo.riverAmplitude.toPx(), (heights.minOrNull() ?: 0f) / 3f)
        val cycles = w / geo.riverWavelength.toPx()
        val step = geo.riverSampleStep.toPx().coerceAtLeast(1f)
        val samples = maxOf(2, (w / step).toInt() + 1)
        val direction = if (rtl) -1f else 1f

        fun boundaryY(boundary: Int, x: Float): Float {
            if (boundary <= 0) return 0f
            if (boundary >= bands.size) return h
            val base = heights.take(boundary).sum()
            val phase = boundary * 1.9f * direction
            return base + amplitude * sin(x / w * Math.PI.toFloat() * 2f * cycles + phase)
        }

        var base = 0f
        bands.forEachIndexed { index, band ->
            val bottomBase = base + heights[index]
            base = bottomBase
            val topYs = FloatArray(samples) { sample ->
                val x = w * sample / (samples - 1)
                if (index == 0) 0f else boundaryY(index, x)
            }
            val bottomYs = FloatArray(samples) { sample ->
                val x = w * sample / (samples - 1)
                if (index == bands.lastIndex) h else boundaryY(index + 1, x)
            }
            val path = Path()
            path.moveTo(0f, topYs[0])
            for (sample in 1 until samples) {
                path.lineTo(w * sample / (samples - 1), topYs[sample])
            }
            for (sample in samples - 1 downTo 0) {
                path.lineTo(w * sample / (samples - 1), bottomYs[sample])
            }
            path.close()
            drawPath(
                path = path,
                brush = Brush.linearGradient(
                    colors = listOf(band.start, band.end),
                    start = Offset(0f, 0f),
                    end = Offset(w, 0f),
                ),
            )
            if (index > 0) {
                val edge = Path()
                edge.moveTo(0f, topYs[0])
                for (sample in 1 until samples) {
                    edge.lineTo(w * sample / (samples - 1), topYs[sample])
                }
                drawPath(
                    path = edge,
                    color = tokens.text.copy(alpha = geo.riverEdgeAlpha),
                    style = Stroke(width = hairline),
                )
            }
        }
    }
}

/** The small ring on the hero card: how much of the whole Quran the reader's sittings cover. */
@Composable
internal fun CoverageRing(
    fraction: Float,
    centerText: String,
    modifier: Modifier = Modifier,
) {
    val geo = LocalHawraaGeometry.current.stats
    val tokens = LocalHawraaTokens.current
    Box(
        modifier = modifier
            .size(geo.coverageRing)
            .testTag("stats_coverage_ring"),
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
