package ir.hawraa.quran.ui.screens.reader

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import ir.hawraa.quran.R
import ir.hawraa.quran.ui.components.FrostedSurface
import ir.hawraa.quran.ui.components.ICON_GLYPHS
import ir.hawraa.quran.ui.theme.Estedad
import ir.hawraa.quran.ui.theme.HawraaDuration
import ir.hawraa.quran.ui.theme.LocalGlassColors
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalQuranColors

/**
 * The manual pattern's ruler (round 12, D120 — supersedes the round-11 seal).
 *
 * A manual pattern has no recipe, so the only thing it needs from the page is **a place**: a
 * hairline held at the middle of the screen, a glass tab at the physical right edge, and a close
 * button beside it. The reader scrolls the mushaf until the verse they finished sits on the line,
 * then taps the tab. That is the whole interaction, and it is deliberately a *position* rather than
 * a playback fact: what was last heard is irrelevant to "I recited up to here".
 *
 * Three rules shape it:
 *
 *  - **It is glass.** The tab and the close button are [FrostedSurface]s, the same real-blur pane
 *    the header, the dock and the selection box are made of. The round-11 seal was an opaque disc
 *    with an accent rim, and it read as a piece of another app floating over scripture.
 *  - **It does not leave on its own — except after a mark.** A play tap, a pause, a stop and the
 *    end of a run all leave it alone: a control that vanishes when the reader listens to a verse
 *    cannot be used to say where they got to. But a successful mark **is** the end of the session
 *    (D121), so the bar goes with it, once its "saved" stamp has been read.
 *  - **The line is page ink, not chrome.** It fades from `quran.hairline` at the middle to
 *    `quran.accent` under the tab, so it reads on parchment and on the night page alike — a white
 *    chrome hairline would be invisible on the light page.
 *
 * The caller draws this in [ir.hawraa.quran.ui.components.ScreenFrame]'s overlay (outside the
 * body's backdrop source, or the blur would sample itself) and centres it vertically, which is
 * where the rule sits.
 */
@Composable
fun ReadUpToBar(
    marked: Boolean,
    onMark: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val quran = LocalQuranColors.current
    val geometry = LocalHawraaGeometry.current
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    // The rule stops where the tab begins. Measured rather than guessed: the label is two words in
    // one language and three in the other, so a fixed width would either clip the text or leave the
    // line hanging short of it.
    var controlsWidth by remember { mutableStateOf(0.dp) }
    val lineAtTab = quran.accent.copy(alpha = 0.55f)
    val lineAtMiddle = quran.hairline

    Box(
        modifier = modifier
            .fillMaxWidth()
            // Drawn on the bar itself so the rule's y is the tab's own vertical centre: the caller
            // only has to centre the bar, and the line lands on the middle of the screen.
            .drawBehind {
                val controls = controlsWidth.toPx()
                if (controls <= 0f) return@drawBehind
                val y = size.height / 2f
                val stroke = 1.dp.toPx().coerceAtLeast(1f)
                val middle = size.width / 2f
                // The tab and its close button hug the physical right edge, so the rule runs from
                // their inner edge back toward the middle of the page.
                val tabEdge = size.width - controls
                // A rule that stops dead at the middle can be shorter than the tab is wide, and a
                // 30 dp dash reads as a stray underline. It therefore reaches the middle on a wide
                // screen and runs a comfortable length past it on a phone — the row it names is
                // the same either way, because a horizontal line crosses one row wherever it ends.
                val from = minOf(middle, tabEdge - MIN_RULE.toPx()).coerceAtLeast(0f)
                val to = tabEdge
                if (to - from < 1f) return@drawBehind
                drawRect(
                    brush = Brush.horizontalGradient(
                        // Page ink at the far end, the page's accent under the tab: a white chrome
                        // hairline would disappear on parchment.
                        colors = listOf(lineAtMiddle, lineAtTab),
                        startX = from,
                        endX = to,
                    ),
                    topLeft = Offset(from, y - stroke / 2f),
                    size = Size(to - from, stroke),
                )
            },
    ) {
        Row(
            modifier = Modifier
                .align(if (rtl) Alignment.CenterStart else Alignment.CenterEnd)
                // Breathing room from the bezel, on the **physical** right in both locales. Written
                // as two edges rather than `end =`: `end` flips with the direction, and a gap that
                // moves to the inner side would leave the close button flush against the glass edge
                // and push the rule away from the tab.
                .padding(
                    start = if (rtl) geometry.spacing.sm else 0.dp,
                    end = if (rtl) 0.dp else geometry.spacing.sm,
                )
                .onGloballyPositioned { coords ->
                    val width = with(density) { coords.size.width.toDp() }
                    if (width != controlsWidth) controlsWidth = width
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
        ) {
            // The rule must meet the **tab**, so the close button sits on the outer side of it in
            // both directions: a row is laid out from the start, so RTL lists the children in the
            // opposite order to LTR to put the same two controls on the same two edges.
            if (rtl) {
                CloseTab(onClick = onClose)
                MarkTab(marked = marked, onClick = onMark)
            } else {
                MarkTab(marked = marked, onClick = onMark)
                CloseTab(onClick = onClose)
            }
        }
    }
}

/** The shortest the rule may be drawn — below this it reads as an underline, not a rule. */
private val MIN_RULE = 64.dp

/** The tab that says "I recited up to here" — a glass pill carrying the pattern's own mark. */
@Composable
private fun MarkTab(
    marked: Boolean,
    onClick: () -> Unit,
) {
    val glass = LocalGlassColors.current
    val geometry = LocalHawraaGeometry.current
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = tween(HawraaDuration.QUICK),
        label = "readUpToPress",
    )
    val shape = RoundedCornerShape(geometry.radius.pill)

    FrostedSurface(
        modifier = Modifier.height(geometry.controls.lg),
        shape = shape,
        softElevation = geometry.spacing.xs,
    ) {
        Row(
            modifier = Modifier
                .fillMaxHeight()
                .scale(scale)
                .clickable(interactionSource = interaction, indication = null) {
                    // The reader's eyes are on the page, not on the tab: the phone answers the tap
                    // so a mark that lands feels like a stamp rather than a button.
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onClick()
                }
                .testTag("reader_mark_tab")
                .padding(horizontal = geometry.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(geometry.spacing.xs),
        ) {
            Icon(
                imageVector = ICON_GLYPHS.getValue(if (marked) "check" else "recite"),
                contentDescription = null,
                tint = glass.accent,
                modifier = Modifier.size(geometry.icons.md),
            )
            Text(
                text = stringResource(if (marked) R.string.reader_mark_done else R.string.reader_mark_action),
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = Estedad),
                color = glass.accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The one thing that ends a manual session. Small, quiet, and always there. */
@Composable
private fun CloseTab(onClick: () -> Unit) {
    val glass = LocalGlassColors.current
    val geometry = LocalHawraaGeometry.current
    val haptics = LocalHapticFeedback.current

    FrostedSurface(
        modifier = Modifier.size(geometry.controls.md),
        shape = CircleShape,
        softElevation = geometry.spacing.xs,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onClick()
                }
                .testTag("reader_mark_close"),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = ICON_GLYPHS.getValue("close"),
                contentDescription = stringResource(R.string.reader_mark_close),
                // Full-strength chrome ink, not `textSecondary`: this is the only way out of a
                // manual session, so it must be findable at a glance on a busy page.
                tint = glass.text,
                modifier = Modifier.size(geometry.icons.sm),
            )
        }
    }
}
