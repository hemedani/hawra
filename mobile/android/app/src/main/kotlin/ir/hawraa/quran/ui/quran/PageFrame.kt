package ir.hawraa.quran.ui.quran

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalQuranColors

/**
 * The page's margin rule (round 4, D51): a **double jadval** framing the reading surface, the way
 * a Persian manuscript frames its text block.
 *
 * It is drawn behind the scroll and fixed to the viewport, so the text moves inside a frame that
 * does not — the frame is the page, the text is the writing on it. The rules fade out at both ends
 * of the screen instead of meeting the floating header and the dock at a hard corner: a border
 * that runs *under* glass chrome would look like a mistake, and a border that dissolves looks
 * like the page continuing past the edge.
 *
 * Gold only, at hairline weight — the reading surface's ornament never uses the accent.
 */
@Composable
fun PageFrame(modifier: Modifier = Modifier) {
    val colors = LocalQuranColors.current
    val reader = LocalHawraaGeometry.current.reader
    Canvas(modifier) {
        val inset = reader.frameInset.toPx()
        val gap = reader.frameGap.toPx()
        val fade = reader.frameFade
        val stroke = 1.dp.toPx()
        val boxW = size.width - inset * 2f
        val boxH = size.height - inset * 2f
        if (boxW <= 0f || boxH <= 0f) return@Canvas

        fun rule(alpha: Float) = Brush.verticalGradient(
            0f to Color.Transparent,
            fade to colors.mark.copy(alpha = alpha),
            1f - fade to colors.mark.copy(alpha = alpha),
            1f to Color.Transparent,
        )

        drawRect(
            brush = rule(0.40f),
            topLeft = Offset(inset, inset),
            size = Size(boxW, boxH),
            style = Stroke(width = stroke),
        )
        drawRect(
            brush = rule(0.22f),
            topLeft = Offset(inset + gap, inset + gap),
            size = Size(boxW - gap * 2f, boxH - gap * 2f),
            style = Stroke(width = stroke),
        )
    }
}
