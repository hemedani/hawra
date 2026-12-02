package ir.hawraa.quran.ui.quran

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.hawraa.quran.R
import ir.hawraa.quran.ui.theme.Estedad
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalQuranColors

/**
 * The Iranian-Islamic furniture of the reader (plan 03 D45, restyled round 4 D49).
 *
 * - [VerseDivider] — the rule between a verse and one of its layers. It carries the **layer's own
 *   name at its end**, set horizontally, so the label sits exactly over the text it names instead
 *   of floating in a rotated strip beside it (round 4, D49). Kind and medium are drawn as marks
 *   from [LayerMarkGlyph], not borrowed icons.
 * - [BoundarySeparator] — the page/juz/hizb/rub' rule: the label centred **on** a double hairline
 *   inside a pointed **cartouche**, the form a Persian manuscript sets a heading in.
 *
 * Both draw only with `QuranColors` tokens (`hairline`, `mark`, `translation`, `page`): ornament
 * on the reading surface — gold and hairline, never the accent, never interactive.
 */

/**
 * The rule above a spoken layer.
 *
 * With a [label] the line runs from a khatam at the start to a boteh at the end, and the last
 * stretch carries the layer's marks and name — the label is the line's own caption, aligned with
 * the pane below it because the caller gives both the same padding. Without a label it is the
 * plain ornament: khatam · hairline · diamond cluster · hairline · boteh.
 *
 * [narrated] only picks the medium mark's hue and glyph: a voice can be heard, a nib is read.
 */
@Composable
fun VerseDivider(
    modifier: Modifier = Modifier,
    label: String? = null,
    kind: LayerMark = LayerMark.TRANSLATION,
    narrated: Boolean = false,
) {
    val colors = LocalQuranColors.current
    val reader = LocalHawraaGeometry.current.reader
    val line = colors.mark.copy(alpha = 0.45f)
    val motif = reader.dividerHeight

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(reader.dividerHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Start (right in RTL): the khatam.
        Canvas(Modifier.size(motif)) {
            khatam(size.width / 2f, size.height / 2f, size.width * 0.44f, colors.mark)
        }
        Canvas(Modifier.weight(1f).height(motif)) {
            hairline(0f, size.width, size.height / 2f, line, 1.dp.toPx())
        }
        if (label == null) {
            // Centre: a three-diamond cluster, the middle one hollow.
            Canvas(Modifier.size(motif * 2.2f, motif)) {
                val y = size.height / 2f
                val d = size.height * 0.30f
                diamond(size.width * 0.18f, y, d, colors.mark)
                diamond(size.width * 0.5f, y, d * 1.35f, colors.mark, filled = false)
                diamond(size.width * 0.82f, y, d, colors.mark)
            }
            Canvas(Modifier.weight(1f).height(motif)) {
                hairline(0f, size.width, size.height / 2f, line, 1.dp.toPx())
            }
        } else {
            Spacer(Modifier.width(reader.dividerLabelGap))
            LayerMarkGlyph(
                mark = kind,
                size = reader.markSize,
                tint = colors.mark.copy(alpha = 0.9f),
            )
            Spacer(Modifier.width(reader.markGap))
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = Estedad,
                    letterSpacing = 0.sp,
                ),
                color = colors.translation,
                maxLines = 1,
            )
            Spacer(Modifier.width(reader.markGap))
            LayerMarkGlyph(
                mark = if (narrated) LayerMark.NARRATED else LayerMark.WRITTEN,
                size = reader.markSize,
                tint = if (narrated) colors.mark else colors.translation.copy(alpha = 0.72f),
                // The one fact the label cannot state: whether this layer can be heard.
                contentDescription = stringResource(
                    if (narrated) R.string.reader_layer_audio else R.string.reader_layer_text,
                ),
            )
            Spacer(Modifier.width(reader.dividerLabelGap))
        }
        // End (left in RTL): the boteh.
        Canvas(Modifier.size(motif)) {
            boteh(size.width / 2f, size.height / 2f, size.width * 0.34f, colors.mark)
        }
    }
}

/**
 * The full-width boundary rule: a **double** hairline across the page with the label set on it
 * inside a pointed cartouche, the form a manuscript uses for a heading or a folio note. The
 * caller composes the full text (e.g. «صفحۀ ۱ ‖ صفحۀ ۲ · جزء ۱ · حزب ۱»).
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
                .height(reader.boundaryCartoucheHeight)
                .background(colors.page)
                .drawBehind {
                    val stroke = 1.dp.toPx()
                    cartouche(
                        rect = Rect(
                            left = stroke / 2f,
                            top = stroke / 2f,
                            right = size.width - stroke / 2f,
                            bottom = size.height - stroke / 2f,
                        ),
                        color = colors.mark,
                        inset = reader.boundaryCartoucheInset.toPx(),
                        stroke = stroke,
                        innerColor = colors.mark.copy(alpha = 0.5f),
                    )
                }
                .padding(horizontal = geometry.spacing.xxl),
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

/** One side of the boundary line: a double hairline tied by a diamond knot. */
@Composable
private fun BoundaryWing(
    line: Color,
    knot: Color,
    modifier: Modifier = Modifier,
    reversed: Boolean = false,
) {
    val reader = LocalHawraaGeometry.current.reader
    Canvas(modifier.height(reader.boundaryCartoucheHeight)) {
        val cy = size.height / 2f
        val gap = reader.boundaryRuleGap.toPx()
        val stroke = 1.dp.toPx()
        val ink = line.copy(alpha = 0.5f)
        hairline(0f, size.width, cy - gap, ink, stroke)
        hairline(0f, size.width, cy + gap, ink, stroke)
        val cx = if (reversed) size.width * 0.34f else size.width * 0.66f
        diamond(cx, cy, reader.boundaryDiamond.toPx(), knot)
    }
}
