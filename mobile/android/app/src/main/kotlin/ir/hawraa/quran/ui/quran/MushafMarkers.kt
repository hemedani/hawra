package ir.hawraa.quran.ui.quran

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.hawraa.quran.R
import ir.hawraa.quran.core.HapticIntent
import ir.hawraa.quran.core.rememberHaptics
import ir.hawraa.quran.ui.theme.Estedad
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalQuranColors

/**
 * The Iranian-Islamic furniture of the reader (plan 03 D45, restyled round 4 D49).
 *
 * - [VerseDivider] — the rule between a verse and one of its layers. It carries the **layer's own
 *   name at its end**, set horizontally, so the label sits exactly over the text it names instead
 *   of floating in a rotated strip beside it (round 4, D49), followed by that layer's play seal
 *   (round 8, D68). The old kind/medium marks are retired: the name says what it is, and the seal
 *   is the action.
 * - [BoundarySeparator] — the page/juz/hizb/rub' rule: the label centred **on** a double hairline
 *   inside a pointed **cartouche**, the form a Persian manuscript sets a heading in.
 *
 * Both draw only with `QuranColors` tokens (`hairline`, `mark`, `translation`, `page`): ornament
 * on the reading surface — gold and hairline, never the accent. The page boundary is the one
 * tap target: tapping the separator opens quick-move on its pages tab (it names the page being
 * entered); juz/hizb/rub' boundaries stay ornament.
 */

/**
 * The rule above a spoken layer.
 *
 * With a [label] the line runs from a khatam at the start to a boteh at the end, and the last
 * stretch carries the layer's name and its [play] seal — the label is the line's own caption,
 * aligned with the pane below it because the caller gives both the same padding. Without a label
 * it is the plain ornament: khatam · hairline · diamond cluster · hairline · boteh.
 *
 * The layer's play seal replaces the two medium glyphs that used to close this rule (round 8,
 * D68): the name already says what the layer is, so the space is better spent on the one action
 * the reader can take here — hearing **that layer alone**. A labelled rule grows to
 * [ReaderGeometry.layerRuleHeight] so the seal keeps its full touch target; a plain rule keeps
 * the slim [ReaderGeometry.dividerHeight].
 */
@Composable
fun VerseDivider(
    modifier: Modifier = Modifier,
    label: String? = null,
    onPlay: (() -> Unit)? = null,
    playing: Boolean = false,
    progress: () -> Float = { -1f },
) {
    val colors = LocalQuranColors.current
    val reader = LocalHawraaGeometry.current.reader
    val line = colors.mark.copy(alpha = 0.45f)
    val motif = reader.dividerMotif

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(if (label == null) reader.dividerHeight else reader.layerRuleHeight),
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
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = Estedad,
                    fontSize = reader.dividerLabelSp.sp,
                    lineHeight = (reader.dividerLabelSp * 1.4f).sp,
                    letterSpacing = 0.sp,
                ),
                color = colors.translation,
                maxLines = 1,
            )
            if (onPlay != null) {
                Spacer(Modifier.width(reader.markGap))
                ReaderPlayControl(
                    contentDescription = stringResource(
                        if (playing) R.string.reader_pause_layer else R.string.reader_play_layer,
                        label,
                    ),
                    onClick = onPlay,
                    playing = playing,
                    progress = progress,
                )
            }
            Spacer(Modifier.width(reader.dividerLabelGap))
        }
        // End (left in RTL): the boteh.
        Canvas(Modifier.size(motif)) {
            boteh(size.width / 2f, size.height / 2f, size.width * 0.34f, colors.mark)
        }
    }
}

/**
 * The verse's own rule (round 19, **D127**): the ayah number marker and its play seal set
 * **horizontally at the end of the line**, exactly as a layer's name and seal sit at the end of
 * [VerseDivider]. It closes the Arabic pane **inside** the verse frame, so the frame still wraps the
 * scripture and its number as one unit (D58-rev) and the number still sits at the block's end edge
 * (physically left) in both locales (D44) — only the axis changed, from a vertical gutter column to
 * this horizontal rule, so a long ayah gets the full page width instead of a reserved marker band.
 *
 * The frame is the layer rule's, drawn from one hand: a **khatam** at the start, a **hairline**, then
 * at the end the [MahiMark] number and — when [canPlay] — the ayah's [ReaderPlayControl] seal, closed
 * by a **boteh**. The ornament is gold and hairline only; the single accent on the line is the play
 * seal, the page's one control (D68). The band is [ReaderGeometry.layerRuleHeight] so the seal keeps
 * its full touch target, like a labelled layer rule; the number always rides the line, the seal only
 * when the ayah can be played.
 *
 * The caller gives this the **same horizontal padding as the Arabic text above it**, so the number and
 * the seal line up with the verse they name — the same contract [VerseDivider] keeps with its pane.
 */
@Composable
fun AyahRule(
    number: Int,
    modifier: Modifier = Modifier,
    highlight: Color? = null,
    playing: Boolean = false,
    canPlay: Boolean = false,
    onPlay: (() -> Unit)? = null,
    progress: () -> Float = { -1f },
    ayahLabel: String = number.toString(),
) {
    val colors = LocalQuranColors.current
    val reader = LocalHawraaGeometry.current.reader
    val line = colors.mark.copy(alpha = 0.45f)
    val motif = reader.dividerMotif

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(reader.layerRuleHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Start (right in RTL): the khatam.
        Canvas(Modifier.size(motif)) {
            khatam(size.width / 2f, size.height / 2f, size.width * 0.44f, colors.mark)
        }
        Canvas(Modifier.weight(1f).height(motif)) {
            hairline(0f, size.width, size.height / 2f, line, 1.dp.toPx())
        }
        Spacer(Modifier.width(reader.dividerLabelGap))
        MahiMark(
            number = number,
            size = reader.ornamentSize,
            highlight = highlight,
            playing = playing,
        )
        if (canPlay && onPlay != null) {
            Spacer(Modifier.width(reader.markGap))
            ReaderPlayControl(
                contentDescription = stringResource(
                    if (playing) R.string.reader_pause_ayah else R.string.selection_play_ayah,
                    ayahLabel,
                ),
                onClick = onPlay,
                playing = playing,
                progress = progress,
            )
        }
        Spacer(Modifier.width(reader.dividerLabelGap))
        // End (left in RTL): the boteh.
        Canvas(Modifier.size(motif)) {
            boteh(size.width / 2f, size.height / 2f, size.width * 0.34f, colors.mark)
        }
    }
}

/**
 * What a boundary separator says, split at the point the reader crosses it.
 *
 * A boundary is a **transition**, not a string with a symbol in the middle (round 5, D52). Keeping
 * the two ends apart is what lets the separator draw the crossing instead of typing it: the arrow
 * between them is a mark from [pageTurn], it points the way the reader reads, and it is not a
 * character that has to exist in a font.
 */
data class BoundaryText(
    /** The page being left, e.g. «صفحۀ ۱». Null when there is nothing behind it. */
    val from: String?,
    /** The page being entered, e.g. «صفحۀ ۲». */
    val to: String,
    /** Where in the mushaf that is, e.g. «جزء ۱ · حزب ۱». Null for a rub' or a hizb edge. */
    val context: String? = null,
)

/**
 * The full-width boundary rule: a **double** hairline across the page with the transition set on
 * it inside a pointed cartouche, the form a manuscript uses for a heading or a folio note.
 *
 * The label is «صفحۀ ۱ ⟨arrow⟩ صفحۀ ۲ · جزء ۱ · حزب ۱» — the arrow drawn, the rest set.
 *
 * **The line is always RTL**, like the verses above and below it, even when the app is in English
 * (round 5, D52). The boundary is furniture of the *page*, not of the chrome: its words are
 * Persian, its order is right-to-left, and its arrow points the way the reader reads. Letting it
 * follow the locale would flip the two ends of the transition and point the arrow backwards for
 * the only people who can read the label.
 *
 * When [onClick] is given the whole rule is a button (`Role.Button`, `Select` haptic) — the page
 * boundary uses it to open quick-move on the pages tab, because the label is the page the reader
 * is about to cross. Without it the separator is pure ornament with no click action.
 */
@Composable
fun BoundarySeparator(
    text: BoundaryText,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val colors = LocalQuranColors.current
    val geometry = LocalHawraaGeometry.current
    val reader = geometry.reader
    val haptics = rememberHaptics()
    val clickLabel = stringResource(R.string.reader_move_tab_pages)

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .height(reader.boundaryHeight)
                .then(
                    if (onClick != null) {
                        Modifier.clickable(
                            role = Role.Button,
                            onClickLabel = clickLabel,
                        ) {
                            haptics.trigger(HapticIntent.Select)
                            onClick()
                        }
                    } else {
                        Modifier
                    },
                )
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(reader.boundaryArrowGap),
                ) {
                    text.from?.let { from ->
                        BoundaryWord(from, colors.translation)
                        PageTurnMark(Modifier.size(reader.boundaryArrow))
                    }
                    BoundaryWord(text.to, colors.translation)
                    text.context?.let { context ->
                        BoundaryWord("·", colors.mark.copy(alpha = 0.6f))
                        BoundaryWord(context, colors.translation.copy(alpha = 0.8f))
                    }
                }
            }
            BoundaryWing(
                colors.hairline,
                colors.mark,
                reversed = true,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** One word of the boundary label. Kept in one place so both ends of the arrow match exactly. */
@Composable
private fun BoundaryWord(text: String, color: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium.copy(
            fontFamily = Estedad,
            letterSpacing = 0.2.sp,
        ),
        color = color,
        textAlign = TextAlign.Center,
        maxLines = 1,
    )
}

/**
 * The crossing mark. [BoundarySeparator] is pinned RTL, so the mark always points leftward — the
 * way the label is read, and therefore the way the page turns.
 */
@Composable
private fun PageTurnMark(modifier: Modifier = Modifier) {
    val colors = LocalQuranColors.current
    Canvas(modifier) {
        pageTurn(
            cx = size.width / 2f,
            cy = size.height / 2f,
            half = size.width * 0.42f,
            color = colors.mark,
            forward = false,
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
