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
import ir.hawraa.quran.domain.preset.PageLayerKind

/**
 * The reader's own layer glyphs (plan 03 D50) — a small custom set drawn in code, not an icon
 * pack. The Phosphor duotone vectors they replace (D43) rendered as heavy blobs at rail size:
 * their two-tone fills collapse into one another and the tinted alpha reads as a smudge, which
 * is why the owner saw icons that "do not display correctly". These are single-stroke shapes on
 * one 24-unit grid — round caps, round joins, cubic curves only — so they stay legible at the
 * 16 dp the divider carries and share one smooth hand.
 *
 * Four glyphs, two pairs:
 *
 * - **Kind** — [LayerKindGlyph]: a *bridge* for a translation (two points joined by one arch,
 * a diamond at the crossing) and an *open book with a boteh* for a tafsir (two page curves, the
 * paisley rising from the spine).
 * - **Medium** — [LayerMediumGlyph]: *voice arcs* for a layer with narrated audio (a point and
 * two opening curves, no speaker box) and *verse lines* for text-only (three ruled lines ending
 * in the verse diamond).
 *
 * Chrome keeps Material Rounded (`ICON_GLYPHS`); only the mushaf's own labels use this set —
 * the same split as the drawn password eye (`EyeGlyph`), which exists because a glyph that is
 * two shapes in a `Canvas` should be two shapes in a `Canvas` (DESIGN.md §7).
 */

/** Stroke weight as a share of the 24-unit grid, so every glyph scales as one hand. */
private const val GLYPH_STROKE = 2.2f

private fun DrawScope.diamondPath(cx: Float, cy: Float, r: Float): Path = Path().apply {
    moveTo(cx, cy - r)
    lineTo(cx + r, cy)
    lineTo(cx, cy + r)
    lineTo(cx - r, cy)
    close()
}

/** The kind glyph: bridge (translation) or open book with boteh (tafsir). */
@Composable
fun LayerKindGlyph(
    kind: PageLayerKind,
    tint: Color,
    boxSize: Dp,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    val description = contentDescription
    val semanticsModifier = if (description != null) {
        Modifier.semantics { this.contentDescription = description }
    } else {
        Modifier
    }
    Canvas(modifier = modifier.size(boxSize).then(semanticsModifier)) {
        val u = size.width / 24f
        val stroke = Stroke(width = GLYPH_STROKE * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (kind) {
            PageLayerKind.TAFSIR -> {
                // Open book: two page curves meeting at the spine, boteh rising between them.
                val left = Path().apply {
                    moveTo(12f * u, 19f * u)
                    cubicTo(9.5f * u, 16.5f * u, 6f * u, 15.5f * u, 3.5f * u, 16.5f * u)
                    lineTo(3.5f * u, 7.5f * u)
                    cubicTo(6f * u, 6.5f * u, 9.5f * u, 7.5f * u, 12f * u, 10f * u)
                }
                val right = Path().apply {
                    moveTo(12f * u, 19f * u)
                    cubicTo(14.5f * u, 16.5f * u, 18f * u, 15.5f * u, 20.5f * u, 16.5f * u)
                    lineTo(20.5f * u, 7.5f * u)
                    cubicTo(18f * u, 6.5f * u, 14.5f * u, 7.5f * u, 12f * u, 10f * u)
                }
                drawPath(left, tint, style = stroke)
                drawPath(right, tint, style = stroke)
                val boteh = Path().apply {
                    moveTo(12f * u, 3.5f * u)
                    cubicTo(13.8f * u, 5.2f * u, 13.8f * u, 7.8f * u, 12f * u, 9.2f * u)
                    cubicTo(10.2f * u, 7.8f * u, 10.2f * u, 5.2f * u, 12f * u, 3.5f * u)
                }
                drawPath(boteh, tint, style = stroke)
                drawCircle(tint, radius = 1.1f * u, center = Offset(12f * u, 13f * u))
            }
            else -> {
                // Bridge: two points joined by one arch, a diamond at the crossing.
                val arch = Path().apply {
                    moveTo(5.5f * u, 17.5f * u)
                    cubicTo(5.5f * u, 9.5f * u, 18.5f * u, 9.5f * u, 18.5f * u, 17.5f * u)
                }
                drawPath(arch, tint, style = stroke)
                drawCircle(tint, radius = 2f * u, center = Offset(5.5f * u, 17.5f * u))
                drawCircle(tint, radius = 2f * u, center = Offset(18.5f * u, 17.5f * u))
                drawPath(diamondPath(12f * u, 11f * u, 1.8f * u), tint)
            }
        }
    }
}

/** The medium glyph: voice arcs (narrated audio) or verse lines (text only). */
@Composable
fun LayerMediumGlyph(
    hasAudio: Boolean,
    tint: Color,
    boxSize: Dp,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    val description = contentDescription
    val semanticsModifier = if (description != null) {
        Modifier.semantics { this.contentDescription = description }
    } else {
        Modifier
    }
    Canvas(modifier = modifier.size(boxSize).then(semanticsModifier)) {
        val u = size.width / 24f
        val stroke = Stroke(width = GLYPH_STROKE * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        if (hasAudio) {
            // Voice: a point and two curves opening from it — sound without a speaker box.
            drawCircle(tint, radius = 1.9f * u, center = Offset(5f * u, 12f * u))
            val inner = Path().apply {
                moveTo(8.5f * u, 8.5f * u)
                cubicTo(10.5f * u, 10.2f * u, 10.5f * u, 13.8f * u, 8.5f * u, 15.5f * u)
            }
            val outer = Path().apply {
                moveTo(11.5f * u, 5.8f * u)
                cubicTo(14.8f * u, 9f * u, 14.8f * u, 15f * u, 11.5f * u, 18.2f * u)
            }
            drawPath(inner, tint, style = stroke)
            drawPath(outer, tint, style = stroke)
        } else {
            // Written verse: three ruled lines, the last ending in the verse diamond.
            drawLine(tint, Offset(5f * u, 7f * u), Offset(19f * u, 7f * u), strokeWidth = GLYPH_STROKE * u, cap = StrokeCap.Round)
            drawLine(tint, Offset(5f * u, 12f * u), Offset(19f * u, 12f * u), strokeWidth = GLYPH_STROKE * u, cap = StrokeCap.Round)
            drawLine(tint, Offset(5f * u, 17f * u), Offset(13.5f * u, 17f * u), strokeWidth = GLYPH_STROKE * u, cap = StrokeCap.Round)
            drawPath(diamondPath(17.5f * u, 17f * u, 1.7f * u), tint)
        }
    }
}
