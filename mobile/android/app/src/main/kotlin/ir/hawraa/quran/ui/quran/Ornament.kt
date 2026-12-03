package ir.hawraa.quran.ui.quran

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import ir.hawraa.quran.ui.components.wavePath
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

/**
 * A **page-turn arrow**: a hairline shaft and a soft chevron head.
 *
 * This is what stands between «صفحۀ ۱» and «صفحۀ ۲» where a `‖` used to (round 5, D52). The old
 * mark was a *break* — two rules saying "stop" — on the one line whose whole job is to say the
 * reader carries on into the next page. It also had to be a real character in the font, so it
 * could not know which way the reader reads.
 *
 * The head is two straight segments meeting at a rounded point, not a curve: a quadratic head at
 * the 15 dp the boundary rule gives it renders as a parenthesis, while a true corner still reads
 * as an arrow. [forward] flips the whole mark along the reading direction — the reader's furniture
 * is pinned RTL (D52), so its one caller always asks for a leftward point.
 */
internal fun DrawScope.pageTurn(
    cx: Float,
    cy: Float,
    half: Float,
    color: Color,
    forward: Boolean,
) {
    val stroke = (half * 0.30f).coerceAtLeast(1.dp.toPx())
    val dir = if (forward) 1f else -1f
    val tipX = cx + dir * half
    val tailX = cx - dir * half
    // The shaft stops short of the point so the head stays open and the two do not fuse into a
    // single blot at the 15 dp the boundary rule gives them.
    drawLine(
        color = color,
        start = Offset(tailX, cy),
        end = Offset(tipX - dir * half * 0.52f, cy),
        strokeWidth = stroke,
        cap = StrokeCap.Round,
    )
    val barb = half * 0.66f
    val back = half * 0.34f
    val head = Path().apply {
        moveTo(tipX - dir * back, cy - barb)
        lineTo(tipX, cy)
        lineTo(tipX - dir * back, cy + barb)
    }
    // A round join is what softens the point: a curved head was tried first and read as a
    // parenthesis beside the text, which is a shape that means nothing.
    drawPath(
        head,
        color,
        style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}

/**
 * The verse-number cradle for [MahiMark] (round 7, D56).
 *
 * A clear **rounded chamber** framed by a hairline, with **khatam corner ticks** — two overlaid
 * squares' essence distilled to one knot at each corner — and a single **sine-wave rim** across the
 * inner base: Iranian tilework meeting the app's wave vocabulary. The numeral (drawn separately by
 * the caller) always sits inside the chamber, whose width the caller widens for multi-digit
 * numbers, so nothing spills. [rimPhase] drifts the wave rim for the verse being recited; it is
 * `0f` everywhere else and under reduced motion. [ink] colours frame + ticks + rim.
 */
internal fun DrawScope.mahiCradle(
    rect: Rect,
    ink: Color,
    rimPhase: Float,
    waveAmplitude: Float,
    waveWavelength: Float,
) {
    val stroke = (rect.height * 0.045f).coerceAtLeast(0.8.dp.toPx())
    val radius = rect.height * 0.18f
    drawRoundRect(
        color = ink,
        topLeft = Offset(rect.left, rect.top),
        size = Size(rect.width, rect.height),
        cornerRadius = CornerRadius(radius),
        style = Stroke(width = stroke),
    )
    val knot = (rect.height * 0.055f).coerceAtLeast(0.9.dp.toPx())
    val inset = stroke * 1.5f + knot
    val knotX0 = rect.left + inset
    val knotX1 = rect.right - inset
    val knotY0 = rect.top + inset
    val knotY1 = rect.bottom - inset
    val knotInk = ink.copy(alpha = ink.alpha * 0.85f)
    diamond(knotX0, knotY0, knot, knotInk)
    diamond(knotX1, knotY0, knot, knotInk)
    diamond(knotX0, knotY1, knot, knotInk)
    diamond(knotX1, knotY1, knot, knotInk)

    // The wave rim: one hairline sine across the inner base, tapered at both ends so it never
    // starts or stops with a vertical jump (reuses the app's wave language).
    val pad = rect.height * 0.16f
    val rimY = rect.bottom - pad - waveAmplitude
    val from = rect.left + pad
    val to = rect.right - pad
    if (to > from) {
        drawPath(
            wavePath(
                from = from,
                to = to,
                cy = rimY,
                amplitude = waveAmplitude,
                wavelength = waveWavelength.coerceAtLeast(1f),
                phase = rimPhase,
                taper = (to - from) * 0.22f,
                variation = 0.18f,
            ),
            ink.copy(alpha = ink.alpha * 0.7f),
            style = Stroke(width = stroke * 0.85f, cap = StrokeCap.Round),
        )
    }
}

/** One hairline, drawn as a filled rect so it stays crisp at any density. */
internal fun DrawScope.hairline(x0: Float, x1: Float, y: Float, color: Color, thickness: Float) {
    drawRect(
        color = color,
        topLeft = Offset(x0, y - thickness / 2f),
        size = androidx.compose.ui.geometry.Size(x1 - x0, thickness),
    )
}
