package ir.hawraa.quran.ui.quran

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.hawraa.quran.domain.preset.PageLayerKind
import ir.hawraa.quran.ui.theme.Estedad
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalQuranColors
import kotlin.math.cos
import kotlin.math.sin

/**
 * The Iranian-Islamic separators of the reader (plan 03 D45, restyled round 3, deepened round 4):
 *
 * - [VerseDivider] — **wide**, spanning the block: a khatam star at the start, a toranj medallion
 *   at the centre, a boteh (paisley) at the end, all on one hairline — and, since round 4, the
 *   layer's **short name set horizontally at the end of the line** with its custom kind/medium
 *   glyphs (D49/D50), replacing the vertical gutter rail.
 * - [BoundarySeparator] — the page/juz/hizb/rub' furniture: the label (Estedad, round 3) centred
 *   **on** the full-width hairline inside a simple Iranian cartouche — a double rounded rule with
 *   a diamond knot at each corner and khatam medallions on the line.
 * - [MushafPageFrame] — the static double-rule frame the whole reading viewport sits inside,
 *   with khatam knots at the corners and toranj knots at the mid-edges (D51).
 *
 * Both draw only with `QuranColors` tokens (`hairline`, `mark`, `translation`, `page`): ornament
 * on the reading surface — gold and hairline, never the accent, never interactive.
 */

/** Eight-point khatam: two overlaid squares, one turned 45°. */
internal fun DrawScope.khatam(cx: Float, cy: Float, r: Float, color: Color) {
    fun square(rotation: Float): Path = Path().apply {
        val pts = (0..3).map { i ->
            val a = Math.toRadians(45.0 + i * 90.0 + rotation)
            cx + r * cos(a).toFloat() to cy + r * sin(a).toFloat()
        }
        moveTo(pts[0].first, pts[0].second)
        pts.drop(1).forEach { lineTo(it.first, it.second) }
        close()
    }
    val stroke = (r * 0.24f).coerceAtLeast(0.8.dp.toPx())
    drawPath(square(0f), color, style = Stroke(width = stroke))
    drawPath(square(45f), color, style = Stroke(width = stroke))
}

/** A plain diamond knot. */
internal fun DrawScope.diamond(cx: Float, cy: Float, r: Float, color: Color, filled: Boolean = true) {
    val p = Path().apply {
        moveTo(cx, cy - r)
        lineTo(cx + r, cy)
        lineTo(cx, cy + r)
        lineTo(cx - r, cy)
        close()
    }
    if (filled) drawPath(p, color) else drawPath(p, color, style = Stroke(width = r * 0.3f))
}

/** A toranj medallion: the khatam star with a diamond heart and a point centre. */
internal fun DrawScope.toranj(cx: Float, cy: Float, r: Float, color: Color) {
    khatam(cx, cy, r, color)
    diamond(cx, cy, r * 0.34f, color)
    drawCircle(color, radius = r * 0.12f, center = Offset(cx, cy))
}

/** Boteh (botehe-jegheh / paisley): the teardrop-with-a-curl that is the most Iranian of motifs. */
internal fun DrawScope.boteh(cx: Float, cy: Float, r: Float, color: Color) {
    val stroke = (r * 0.26f).coerceAtLeast(0.8.dp.toPx())
    val body = Path().apply {
        moveTo(cx, cy + r)
        cubicTo(cx - r * 1.05f, cy + r * 0.55f, cx - r * 0.85f, cy - r * 0.85f, cx - r * 0.05f, cy - r)
        cubicTo(cx + r * 0.75f, cy - r * 1.05f, cx + r * 0.95f, cy - r * 0.35f, cx + r * 0.45f, cy - r * 0.1f)
        cubicTo(cx + r * 0.15f, cy + 0.05f * r, cx + r * 0.1f, cy - r * 0.35f, cx + r * 0.3f, cy - r * 0.45f)
    }
    drawPath(body, color, style = Stroke(width = stroke))
    drawCircle(color, radius = r * 0.16f, center = Offset(cx, cy + r * 0.15f))
}

/**
 * The wide divider between a verse and its layers (round 3, labelled round 4): a khatam star at
 * the **start**, a toranj medallion at the centre, a boteh (paisley) at the end, all on one
 * hairline — and the layer's short name **horizontally at the end of the line** (physically left
 * in the always-RTL block), with its custom kind/medium glyphs between the boteh and the name
 * (D49/D50). The motifs are separate row members — not pixels inside the wings — so the RTL
 * mirror moves them with the wings (a motif drawn at a canvas's local origin would otherwise
 * land in the wrong half of the line).
 *
 * [label] is the layer's [ir.hawraa.quran.domain.preset.PageLayer.shortName]; null draws the
 * bare ornament line (the furniture capture uses it).
 */
@Composable
fun VerseDivider(
    label: String? = null,
    kind: PageLayerKind? = null,
    hasAudio: Boolean = false,
    mediumLabel: String? = null,
    modifier: Modifier = Modifier,
) {
    val colors = LocalQuranColors.current
    val geometry = LocalHawraaGeometry.current
    val reader = geometry.reader
    val line = colors.mark.copy(alpha = 0.45f)
    val labelled = label != null
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(if (labelled) reader.dividerLabelHeight else reader.dividerHeight)
            .padding(vertical = reader.dividerGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Start (right in RTL): the khatam.
        Canvas(Modifier.size(reader.dividerHeight)) {
            khatam(size.width / 2f, size.height / 2f, size.width * 0.44f, colors.mark)
        }
        Canvas(Modifier.weight(1f).height(reader.dividerHeight)) {
            val y = size.height / 2f
            drawLine(line, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
        }
        // Centre: the toranj medallion, flanked by two small diamonds.
        Canvas(Modifier.size(reader.dividerHeight * 2.2f, reader.dividerHeight)) {
            val y = size.height / 2f
            toranj(size.width / 2f, y, size.height * 0.44f, colors.mark)
            diamond(size.width * 0.14f, y, size.height * 0.16f, colors.mark)
            diamond(size.width * 0.86f, y, size.height * 0.16f, colors.mark)
        }
        Canvas(Modifier.weight(1f).height(reader.dividerHeight)) {
            val y = size.height / 2f
            drawLine(line, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
        }
        // End (left in RTL): the boteh, then the layer's glyphs and short name.
        Canvas(
            Modifier
                .size(reader.dividerHeight)
                .padding(end = if (labelled) geometry.spacing.xs else geometry.spacing.none),
        ) {
            boteh(size.width / 2f, size.height / 2f, size.width * 0.46f, colors.mark)
        }
        if (label != null) {
            if (kind != null) {
                LayerKindGlyph(
                    kind = kind,
                    tint = colors.translation,
                    boxSize = reader.dividerGlyph,
                    modifier = Modifier.padding(end = geometry.spacing.xs),
                )
            }
            LayerMediumGlyph(
                hasAudio = hasAudio,
                tint = if (hasAudio) colors.mark else colors.translation,
                boxSize = reader.dividerGlyph,
                modifier = Modifier.padding(end = geometry.spacing.xs),
                contentDescription = mediumLabel,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = Estedad,
                    letterSpacing = 0.sp,
                ),
                color = colors.translation,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * The full-width boundary separator (round 3): a hairline across the page with the label set
 * **on** it, inside a simple Iranian border — double rounded rule, a diamond knot at each of the
 * four corners, khatam medallions on the line itself. The label is Estedad; the caller composes
 * the full text (e.g. «صفحۀ ۱ ‖ صفحۀ ۲ · جزء ۱ · حزب ۱»).
 */
@Composable
fun BoundarySeparator(
    label: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalQuranColors.current
    val geometry = LocalHawraaGeometry.current
    val reader = geometry.reader

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(reader.boundaryHeight)
            .padding(vertical = reader.dividerGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BoundaryWing(
            colors.hairline,
            colors.mark,
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .height(reader.boundaryFrameHeight)
                .background(colors.page)
                .drawBehind {
                    val outer = 1.dp.toPx()
                    val radius = reader.boundaryFrameRadius.toPx()
                    drawRoundRect(
                        color = colors.mark,
                        topLeft = Offset(outer, outer),
                        size = Size(size.width - outer * 2, size.height - outer * 2),
                        cornerRadius = CornerRadius(radius),
                        style = Stroke(width = 1.dp.toPx()),
                    )
                    val inner = outer * 3f
                    drawRoundRect(
                        color = colors.mark.copy(alpha = 0.55f),
                        topLeft = Offset(inner, inner),
                        size = Size(size.width - inner * 2, size.height - inner * 2),
                        cornerRadius = CornerRadius(radius * 0.6f),
                        style = Stroke(width = 1.dp.toPx()),
                    )
                    // A diamond knot at each corner of the outer rule.
                    val d = reader.boundaryDiamond.toPx()
                    val inset = outer + d * 0.9f
                    listOf(
                        Offset(inset, inset),
                        Offset(size.width - inset, inset),
                        Offset(inset, size.height - inset),
                        Offset(size.width - inset, size.height - inset),
                    ).forEach { diamond(it.x, it.y, d * 0.62f, colors.mark) }
                }
                .padding(horizontal = geometry.spacing.xl, vertical = geometry.spacing.xs),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = Estedad,
                    letterSpacing = 0.2.sp,
                ),
                color = colors.translation,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
        BoundaryWing(
            colors.hairline,
            colors.mark,
            reversed = true,
            modifier = Modifier.weight(1f),
        )
    }
}

/** One side of the boundary line: a hairline with a khatam medallion at its mid-point. */
@Composable
private fun BoundaryWing(
    line: Color,
    knot: Color,
    modifier: Modifier = Modifier,
    reversed: Boolean = false,
) {
    val reader = LocalHawraaGeometry.current.reader
    Canvas(
        modifier.height(reader.boundaryDiamond * 3f),
    ) {
        val y = size.height / 2f
        drawLine(line.copy(alpha = 0.45f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
        val cx = if (reversed) size.width * 0.72f else size.width * 0.28f
        khatam(cx, y, reader.boundaryDiamond.toPx() * 1.4f, knot)
    }
}

/**
 * The static page frame (plan 03 D51): the double rule every reading viewport sits inside.
 *
 * Two hairline rules — outer at `ReaderGeometry.frameInset`, inner at
 * `ReaderGeometry.frameInnerInset` — with khatam knots at the four corners and toranj knots at
 * the mid-edges. It is drawn **behind** the scroll (a sibling before the list), so it never
 * intercepts a tap and never moves: the mushaf's border is furniture, not content. Ornament hues
 * only (`hairline` rules, `mark` knots) — never the accent.
 */
@Composable
fun MushafPageFrame(modifier: Modifier = Modifier) {
    val colors = LocalQuranColors.current
    val reader = LocalHawraaGeometry.current.reader
    Canvas(modifier = modifier.fillMaxSize()) {
        val outer = reader.frameInset.toPx()
        val inner = reader.frameInnerInset.toPx()
        val rule = 1.dp.toPx()
        drawRect(
            color = colors.hairline,
            topLeft = Offset(outer, outer),
            size = Size(size.width - outer * 2, size.height - outer * 2),
            style = Stroke(width = rule),
        )
        drawRect(
            color = colors.hairline.copy(alpha = 0.6f),
            topLeft = Offset(inner, inner),
            size = Size(size.width - inner * 2, size.height - inner * 2),
            style = Stroke(width = rule),
        )
        val knotR = reader.frameKnot.toPx()
        listOf(
            Offset(outer, outer),
            Offset(size.width - outer, outer),
            Offset(outer, size.height - outer),
            Offset(size.width - outer, size.height - outer),
        ).forEach { khatam(it.x, it.y, knotR, colors.mark) }
        toranj(size.width / 2f, outer, knotR, colors.mark)
        toranj(size.width / 2f, size.height - outer, knotR, colors.mark)
        toranj(outer, size.height / 2f, knotR, colors.mark)
        toranj(size.width - outer, size.height / 2f, knotR, colors.mark)
    }
}
