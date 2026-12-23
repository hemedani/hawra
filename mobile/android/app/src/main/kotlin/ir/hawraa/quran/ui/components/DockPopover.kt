package ir.hawraa.quran.ui.components

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import ir.hawraa.quran.R
import ir.hawraa.quran.domain.quran.PlayUntilScope
import ir.hawraa.quran.ui.theme.Estedad
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalHawraaTokens
import ir.hawraa.quran.ui.theme.useMotionEnabled

/** Which small chooser the dock is showing above its mini-player. */
enum class DockPopoverKind { UNTIL, PRESET }

/**
 * The dock's floating chooser (DESIGN.md §9.4): a frosted card that rises just above the
 * mini-player, never a modal sheet.
 *
 * The card is a sibling of the blurred shell and of the dock, so it samples the same backdrop
 * the dock does and can sit over the page without reflowing it. A full-bleed, transparent scrim
 * catches an outside tap and dismisses it; the card itself swallows its own taps.
 *
 * [bottomInset] is the measured height of the dock, so the card clears the panel exactly.
 */
@Composable
fun DockPopoverLayer(
    kind: DockPopoverKind?,
    nowPlaying: NowPlayingUi?,
    bottomInset: Dp,
    onDismiss: () -> Unit,
    onPlayUntil: (PlayUntilScope) -> Unit,
    onPlayPreset: (String) -> Unit,
    onExitPreset: () -> Unit,
) {
    val geometry = LocalHawraaGeometry.current
    val motion = useMotionEnabled()
    // Keep the last kind while the card ebbs away, so the exit never draws an empty card.
    var shown by remember { mutableStateOf(kind) }
    LaunchedEffect(kind) {
        if (kind != null) shown = kind
    }
    AnimatedVisibility(
        visible = kind != null,
        enter = if (motion) {
            fadeIn(tween(160)) +
                slideInVertically(tween(240)) { it / 3 } +
                scaleIn(tween(240), initialScale = 0.94f)
        } else {
            fadeIn(tween(0))
        },
        exit = if (motion) {
            fadeOut(tween(140)) +
                slideOutVertically(tween(180)) { it / 4 } +
                scaleOut(tween(180), targetScale = 0.96f)
        } else {
            fadeOut(tween(0))
        },
    ) {
        val content = kind ?: shown ?: return@AnimatedVisibility
        val scrimInteraction = remember { MutableInteractionSource() }
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = scrimInteraction,
                        indication = null,
                        onClick = onDismiss,
                    )
                    .testTag("dock-popover-scrim"),
            )
            DockPopoverCard(
                kind = content,
                nowPlaying = nowPlaying,
                onDismiss = onDismiss,
                onPlayUntil = onPlayUntil,
                onPlayPreset = onPlayPreset,
                onExitPreset = onExitPreset,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = geometry.dock.margin)
                    .padding(bottom = bottomInset + geometry.spacing.sm),
            )
        }
    }
}

@Composable
private fun DockPopoverCard(
    kind: DockPopoverKind,
    nowPlaying: NowPlayingUi?,
    onDismiss: () -> Unit,
    onPlayUntil: (PlayUntilScope) -> Unit,
    onPlayPreset: (String) -> Unit,
    onExitPreset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalHawraaTokens.current
    val geometry = LocalHawraaGeometry.current
    val shape = RoundedCornerShape(geometry.radius.lg)
    val swallow = remember { MutableInteractionSource() }
    FrostedSurface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(interactionSource = swallow, indication = null) {}
            .testTag("dock-popover"),
        shape = shape,
        softElevation = dockElevation(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = geometry.spacing.lg, vertical = geometry.spacing.md),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(geometry.controls.sm)
                        .clip(CircleShape)
                        .background(tokens.accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        name = if (kind == DockPopoverKind.UNTIL) "playUntil" else "preset",
                        contentDescription = null,
                        tint = tokens.accent,
                        size = geometry.icons.sm,
                    )
                }
                Spacer(Modifier.width(geometry.spacing.sm))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(
                            if (kind == DockPopoverKind.UNTIL) {
                                R.string.dock_play_until_title
                            } else {
                                R.string.dock_preset_title
                            },
                        ),
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = Estedad),
                        color = tokens.text,
                    )
                    if (kind == DockPopoverKind.UNTIL) {
                        Text(
                            text = stringResource(R.string.dock_play_until_subtitle),
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = Estedad),
                            color = tokens.textSecondary,
                        )
                    }
                }
                BubbleButton(
                    icon = ICON_GLYPHS.getValue("close"),
                    contentDescription = stringResource(R.string.action_close),
                    onClick = onDismiss,
                    size = geometry.controls.sm,
                )
            }
            Spacer(Modifier.height(geometry.spacing.md))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
                verticalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
            ) {
                if (kind == DockPopoverKind.UNTIL) {
                    PlayUntilScope.entries.forEach { scope ->
                        GlassChip(
                            label = stringResource(scope.labelRes()),
                            selected = nowPlaying?.playUntilScope == scope,
                            onClick = { onPlayUntil(scope) },
                            modifier = Modifier.testTag("dock-until-${scope.name.lowercase()}"),
                        )
                    }
                } else {
                    GlassChip(
                        label = stringResource(R.string.preset_plain),
                        selected = nowPlaying?.activePresetId == null,
                        onClick = onExitPreset,
                        modifier = Modifier.testTag("dock-preset-plain"),
                    )
                    nowPlaying?.presets?.forEach { preset ->
                        GlassChip(
                            label = preset.name,
                            selected = preset.clientId == nowPlaying.activePresetId,
                            onClick = { onPlayPreset(preset.clientId) },
                            modifier = Modifier.testTag("dock-preset-${preset.clientId}"),
                        )
                    }
                }
            }
        }
    }
}

@StringRes
internal fun PlayUntilScope.labelRes(): Int = when (this) {
    PlayUntilScope.PAGE -> R.string.dock_play_until_page
    PlayUntilScope.SURAH -> R.string.dock_play_until_surah
    PlayUntilScope.RUB -> R.string.dock_play_until_rub
    PlayUntilScope.HIZB -> R.string.dock_play_until_hizb
    PlayUntilScope.JUZ -> R.string.dock_play_until_juz
}
