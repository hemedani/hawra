package ir.hawraa.quran.ui.quran

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/**
 * The drawing vocabulary of the reading surface (round 4, D49/D50/D51).
 *
 * Every Iranian-Islamic motif the page uses lives here once — [khatam], [diamond], [boteh],
 * [cartouchePath] — so the surah plate, the separators and the page frame are drawn from one
 * hand and cannot drift into three dialects of "Persian ornament". They are plain `DrawScope`
 * extensions, not composables: a composable decides *where*, this file decides *what*.
 *
 * All of them take an explicit `color`; callers pass `QuranColors` tokens (`mark`, `hairline`,
 * `translation`). Nothing here knows the theme.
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
internal fun DrawScope.diamond(
    cx: Float,
    cy: Float,
    r: Float,
    color: Color,
    filled: Boolean = true,
) {
    val p = Path().apply {
        moveTo(cx, cy - r)
        lineTo(cx + r, cy)
        lineTo(cx, cy + r)
        lineTo(cx - r, cy)
        close()
    }
    if (filled) drawPath(p, color) else drawPath(p, color, style = Stroke(width = r * 0.3f))
}

/**
 * Boteh (botehe-jegheh / paisley): the teardrop-with-a-hook that is the most Iranian of motifs.
 *
 * Drawn as **one contour plus a seed dot**, not as a spiral inside a leaf: at the 14–16 dp the
 * reader's rules give it, an inner curl collapses into a squiggle that reads as a stray digit.
 * The hook is in the outline itself, where it survives.
 */
internal fun DrawScope.boteh(cx: Float, cy: Float, r: Float, color: Color) {
    val stroke = (r * 0.24f).coerceAtLeast(0.8.dp.toPx())
    val body = Path().apply {
        moveTo(cx, cy + r)
        cubicTo(cx - r * 1.05f, cy + r * 0.45f, cx - r * 0.80f, cy - r * 0.92f, cx + r * 0.10f, cy - r * 0.98f)
        cubicTo(cx + r * 0.82f, cy - r * 1.02f, cx + r * 0.92f, cy - r * 0.18f, cx + r * 0.34f, cy - r * 0.10f)
    }
    drawPath(body, color, style = Stroke(width = stroke, cap = StrokeCap.Round))
    drawCircle(color, radius = r * 0.15f, center = Offset(cx - r * 0.16f, cy + r * 0.18f))
}

/**
 * A **cartouche** — the pointed tablet Persian illumination sets a title or a caption inside.
 *
 * Straight top and bottom edges with soft shoulders and a sharp point at each end: a lens would
 * eat the ends of a long label, a rounded rectangle reads as an app chip, and this reads as a
 * printed heading. [point] is the half-width of one point; it is clamped so a short label still
 * has a body left between the two points.
 */
internal fun cartouchePath(rect: Rect, point: Float = rect.height * 0.95f): Path {
    val p = point.coerceIn(0f, rect.width * 0.46f)
    val l = rect.left
    val r = rect.right
    val t = rect.top
    val b = rect.bottom
    val cy = rect.center.y
    return Path().apply {
        moveTo(l, cy)
        cubicTo(l + p * 0.42f, t, l + p * 0.72f, t, l + p, t)
        lineTo(r - p, t)
        cubicTo(r - p * 0.72f, t, r - p * 0.42f, t, r, cy)
        cubicTo(r - p * 0.42f, b, r - p * 0.72f, b, r - p, b)
        lineTo(l + p, b)
        cubicTo(l + p * 0.72f, b, l + p * 0.42f, b, l, cy)
        close()
    }
}

/**
 * The cartouche drawn as a **double rule** (outer at [rect], inner inset by [inset]).
 *
 * Two rules rather than one is the whole point: a single outline is a border, a pair is the
 * *jadval* of a manuscript page.
 */
internal fun DrawScope.cartouche(
    rect: Rect,
    color: Color,
    inset: Float,
    stroke: Float,
    innerColor: Color = color,
) {
    drawPath(cartouchePath(rect), color, style = Stroke(width = stroke))
    if (inset <= 0f) return
    val inner = Rect(
        left = rect.left + inset * 1.6f,
        top = rect.top + inset,
        right = rect.right - inset * 1.6f,
        bottom = rect.bottom - inset,
    )
    if (inner.width <= 0f || inner.height <= 0f) return
    drawPath(
        cartouchePath(inner, point = inner.height * 0.9f),
        innerColor,
        style = Stroke(width = stroke * 0.8f),
    )
}

/** One hairline, drawn as a filled rect so it stays crisp at any density. */
internal fun DrawScope.hairline(x0: Float, x1: Float, y: Float, color: Color, thickness: Float) {
    drawRect(
        color = color,
        topLeft = Offset(x0, y - thickness / 2f),
        size = androidx.compose.ui.geometry.Size(x1 - x0, thickness),
    )
}
