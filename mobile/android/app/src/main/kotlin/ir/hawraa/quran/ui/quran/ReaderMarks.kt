package ir.hawraa.quran.ui.quran

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The reader's own mark set (round 4, D50) — **drawn here, not imported**.
 *
 * The page used to borrow a third-party duotone pack for its two layer icons. At the 20 dp the
 * rail gave them, a duotone pair collapses into a smudge, and a "text-aa" glyph is literally two
 * letters — which is what the owner saw. These four marks are instead drawn on the same hand as
 * the page's ornament: round-capped strokes, generous counters, one filled accent each, so they
 * stay readable at 15 dp and read as illumination rather than as UI chrome.
 *
 * The vocabulary is deliberately small, because it is the whole vocabulary the reading surface
 * needs:
 *
 * - [LayerMark.TRANSLATION] — an open book: the same scripture, in another tongue.
 * - [LayerMark.TAFSIR] — the book with a lamp above it: the same verse, explained.
 * - [LayerMark.NARRATED] — a voice leaving a dot: this layer can be **heard**.
 * - [LayerMark.WRITTEN] — a qalam nib: this layer is **read**.
 *
 * Chrome keeps Material Rounded (DESIGN.md §7). This set is the reading surface's, and only the
 * reading surface uses it.
 */
enum class LayerMark { TRANSLATION, TAFSIR, NARRATED, WRITTEN }

/**
 * One mark, drawn at [size] in [tint].
 *
 * [contentDescription] is only for marks that carry information on their own — the medium
 * (narrated vs written) is not spelled out by the label beside it, so it speaks; the kind mark
 * repeats what the layer's name already says, so it stays silent and null is passed.
 */
@Composable
fun LayerMarkGlyph(
    mark: LayerMark,
    size: Dp,
    tint: Color,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    Canvas(
        modifier = modifier
            .size(size)
            .then(
                if (contentDescription != null) {
                    Modifier.semantics { this.contentDescription = contentDescription }
                } else {
                    Modifier
                },
            ),
    ) {
        val u = this.size.minDimension
        val stroke = (u * 0.105f).coerceAtLeast(0.8.dp.toPx())
        when (mark) {
            LayerMark.TRANSLATION -> book(tint, stroke, top = u * 0.16f, bottom = u * 0.86f, half = u * 0.38f)
            LayerMark.TAFSIR -> {
                book(tint, stroke, top = u * 0.40f, bottom = u * 0.92f, half = u * 0.34f)
                flame(tint, cx = u * 0.5f, cy = u * 0.24f, r = u * 0.16f)
            }
            LayerMark.NARRATED -> voice(tint, stroke, u)
            LayerMark.WRITTEN -> qalam(tint, stroke, u)
        }
    }
}

/** An open book: two leaves meeting at a spine, drawn as one closed outline plus the gutter. */
private fun DrawScope.book(
    color: Color,
    stroke: Float,
    top: Float,
    bottom: Float,
    half: Float,
) {
    val cx = size.width / 2f
    val h = bottom - top
    val path = Path().apply {
        moveTo(cx, top + h * 0.10f)
        cubicTo(
            cx - half * 0.45f, top + h * 0.02f,
            cx - half * 0.78f, top + h * 0.04f,
            cx - half, top + h * 0.16f,
        )
        lineTo(cx - half, bottom - h * 0.10f)
        cubicTo(
            cx - half * 0.72f, bottom - h * 0.20f,
            cx - half * 0.34f, bottom - h * 0.14f,
            cx, bottom,
        )
        cubicTo(
            cx + half * 0.34f, bottom - h * 0.14f,
            cx + half * 0.72f, bottom - h * 0.20f,
            cx + half, bottom - h * 0.10f,
        )
        lineTo(cx + half, top + h * 0.16f)
        cubicTo(
            cx + half * 0.78f, top + h * 0.04f,
            cx + half * 0.45f, top + h * 0.02f,
            cx, top + h * 0.10f,
        )
        close()
    }
    drawPath(path, color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawLine(
        color = color,
        start = Offset(cx, top + h * 0.12f),
        end = Offset(cx, bottom),
        strokeWidth = stroke * 0.85f,
        cap = StrokeCap.Round,
    )
}

/** A lamp flame — the teardrop of a boteh, closed and filled so it survives at 15 dp. */
private fun DrawScope.flame(color: Color, cx: Float, cy: Float, r: Float) {
    val path = Path().apply {
        moveTo(cx, cy - r)
        cubicTo(cx + r * 0.85f, cy - r * 0.10f, cx + r * 0.62f, cy + r * 0.72f, cx, cy + r * 0.82f)
        cubicTo(cx - r * 0.62f, cy + r * 0.72f, cx - r * 0.85f, cy - r * 0.10f, cx, cy - r)
        close()
    }
    drawPath(path, color)
}

/** A voice: a filled dot with two nested arcs opening away from it. */
private fun DrawScope.voice(color: Color, stroke: Float, u: Float) {
    drawCircle(color, radius = u * 0.10f, center = Offset(u * 0.19f, u * 0.5f))
    listOf(Triple(0.36f, 0.30f, 0.54f), Triple(0.50f, 0.22f, 0.82f)).forEach { (x, top, reach) ->
        val path = Path().apply {
            moveTo(u * x, u * top)
            cubicTo(u * reach, u * (top + 0.10f), u * reach, u * (1f - top - 0.10f), u * x, u * (1f - top))
        }
        drawPath(path, color, style = Stroke(stroke, cap = StrokeCap.Round))
    }
}

/** A qalam: the reed pen's shaft, a filled nib and the slit that splits it. */
private fun DrawScope.qalam(color: Color, stroke: Float, u: Float) {
    // Shaft — the reed, angled the way a Persian hand holds it.
    drawLine(
        color = color,
        start = Offset(u * 0.44f, u * 0.56f),
        end = Offset(u * 0.82f, u * 0.14f),
        strokeWidth = stroke * 1.5f,
        cap = StrokeCap.Round,
    )
    // Nib — a filled point, so the mark still says "pen" at 13 dp.
    val nib = Path().apply {
        moveTo(u * 0.20f, u * 0.86f)
        lineTo(u * 0.46f, u * 0.60f)
        lineTo(u * 0.32f, u * 0.50f)
        close()
    }
    drawPath(nib, color)
}
