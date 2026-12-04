package ir.hawraa.quran.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ir.hawraa.quran.ui.theme.Estedad
import ir.hawraa.quran.ui.theme.LocalGlassColors
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry

/**
 * One thing the reader can do with the current selection besides playing it — today, download
 * the page's audio. Rendered icon-only; the box is small and the label lives on the node.
 */
data class SelectionAction(
    val key: String,
    val label: String,
    val icon: ImageVector,
    val onClick: () -> Unit,
)

/**
 * One preset the floating box can start for the selected verse.
 *
 * Tapping plays **immediately** from the selected verse: the box only exists while something is
 * selected, so the reader has already named the verse and does not need a second confirmation.
 * The label is the preset's own name, so the pill says exactly which recipe will sound.
 */
data class SelectionPreset(
    val key: String,
    val label: String,
    val onClick: () -> Unit,
)

/**
 * The floating action box over the current selection (`docs/DESIGN.md` §9.5).
 *
 * Round 8 follow-up: the box no longer offers a bespoke "play this selection" run. A selection
 * is a single verse (or one of its layers), and playing it means choosing a **preset** — so the
 * presets themselves are the action row. Any saved preset can be started from here, and the
 * preset's own recipe decides what sounds (recitation, translations, tafsir).
 *
 * It is a **[FrostedSurface]**, not a [GlassSurface] (round 5, D53): the header and the dock are
 * frosted, and a box that appears *over the page* while looking like flat plastic read as a piece
 * of another app. The caller must therefore draw it outside the screen body's backdrop source —
 * see [ir.hawraa.quran.ui.components.ScreenFrame]'s `overlay` slot — or the pane would sample a
 * copy of the page that already contains it.
 *
 * Positioning is the caller's job: the box only draws, so the reader can anchor it above the
 * selected verse, flip it below when there is no room, and keep it clear of the dock.
 */
@Composable
fun SelectionActionBox(
    presets: List<SelectionPreset>,
    actions: List<SelectionAction>,
    modifier: Modifier = Modifier,
) {
    if (presets.isEmpty() && actions.isEmpty()) return
    val geometry = LocalHawraaGeometry.current
    val shape = RoundedCornerShape(geometry.radius.panel)
    val scroll = rememberScrollState()

    FrostedSurface(
        // Float clear of the page edges and never wider than a comfortable reading measure; on a
        // phone the preset row scrolls instead of overflowing.
        modifier = modifier
            .padding(horizontal = geometry.spacing.md)
            .widthIn(max = geometry.maxContentWidth)
            .testTag("selection-actions"),
        shape = shape,
        softElevation = geometry.spacing.sm,
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(scroll)
                .padding(horizontal = geometry.spacing.sm, vertical = geometry.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(geometry.spacing.xs),
        ) {
            presets.forEach { preset ->
                PresetPlayPill(
                    label = preset.label,
                    onClick = preset.onClick,
                    modifier = Modifier.testTag("selection-preset-${preset.key}"),
                )
            }
            actions.forEach { action ->
                BubbleButton(
                    icon = action.icon,
                    contentDescription = action.label,
                    onClick = action.onClick,
                    size = geometry.controls.md,
                    iconSize = 17.dp,
                    modifier = Modifier.testTag("selection-${action.key}"),
                )
            }
        }
    }
}

/**
 * A preset as a tappable pill: a play triangle, then the preset's name.
 *
 * Deliberately *not* a [GlassChip] — a chip is a filter, and this is an action ("play now with
 * this recipe"). The play glyph and the label together say what a tap will do.
 */
@Composable
private fun PresetPlayPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = LocalGlassColors.current
    val geometry = LocalHawraaGeometry.current
    val shape = RoundedCornerShape(geometry.radius.pill)

    Row(
        modifier = modifier
            .height(geometry.controls.sm)
            .clip(shape)
            .background(glass.glassFill)
            .border(geometry.glass.borderWidth, glass.glassBorder, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = geometry.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(geometry.spacing.xs),
    ) {
        Icon(
            imageVector = TransportIcons.Play,
            contentDescription = null,
            tint = glass.accent,
            modifier = Modifier.size(geometry.icons.xs),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontFamily = Estedad),
            color = glass.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
