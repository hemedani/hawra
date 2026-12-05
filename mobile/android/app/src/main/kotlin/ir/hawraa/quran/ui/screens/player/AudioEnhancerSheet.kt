package ir.hawraa.quran.ui.screens.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import ir.hawraa.quran.R
import ir.hawraa.quran.domain.audio.AudioEnhancerSettings
import ir.hawraa.quran.domain.audio.EnhancerRange
import ir.hawraa.quran.ui.components.GlassChip
import ir.hawraa.quran.ui.components.GlassSheet
import ir.hawraa.quran.ui.components.player.GainSliderRow
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalHawraaTokens

/**
 * The device tone curve (`docs/DESIGN.md` §10.13): loudness boost, bass and treble.
 *
 * It edits the player's own audio session through [ir.hawraa.quran.data.audio.NativeEnhancer];
 * a device that refuses the effect still plays, and the sheet says so rather than offering a
 * switch that cannot act.
 */
@Composable
fun AudioEnhancerSheet(
    settings: AudioEnhancerSettings,
    available: Boolean,
    unavailableReason: String?,
    onUpdate: (enabled: Boolean?, boostDb: Double?, bassDb: Double?, trebleDb: Double?) -> Unit,
    onDismiss: () -> Unit,
) {
    GlassSheet(
        onDismiss = onDismiss,
        title = stringResource(R.string.player_enhancer_title),
        icon = "enhancer",
    ) {
        AudioEnhancerBody(
            settings = settings,
            available = available,
            unavailableReason = unavailableReason,
            onUpdate = onUpdate,
        )
    }
}

/**
 * The sheet body, split out from the `ModalBottomSheet` wrapper so the screenshot gate can compose
 * it directly (a modal renders into its own window and never appears in `captureToImage()`).
 */
@Composable
fun AudioEnhancerBody(
    settings: AudioEnhancerSettings,
    available: Boolean,
    unavailableReason: String?,
    onUpdate: (enabled: Boolean?, boostDb: Double?, bassDb: Double?, trebleDb: Double?) -> Unit,
) {
    val tokens = LocalHawraaTokens.current
    val geometry = LocalHawraaGeometry.current
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.player_enhancer_enabled),
                    style = MaterialTheme.typography.bodyLarge,
                    color = tokens.text,
                )
                Text(
                    text = stringResource(R.string.player_enhancer_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary,
                )
            }
            Switch(
                checked = settings.enabled,
                onCheckedChange = { onUpdate(it, null, null, null) },
            )
        }
        Spacer(Modifier.size(geometry.spacing.md))
        GainSliderRow(
            label = stringResource(R.string.player_enhancer_boost),
            value = settings.boostDb,
            range = EnhancerRange.boostDb,
            onChange = { onUpdate(null, it, null, null) },
            icon = "equalizer",
        )
        GainSliderRow(
            label = stringResource(R.string.player_enhancer_bass),
            value = settings.bassDb,
            range = EnhancerRange.bassDb,
            onChange = { onUpdate(null, null, it, null) },
            icon = "volume",
        )
        GainSliderRow(
            label = stringResource(R.string.player_enhancer_treble),
            value = settings.trebleDb,
            range = EnhancerRange.trebleDb,
            onChange = { onUpdate(null, null, null, it) },
            icon = "music",
        )
        Spacer(Modifier.size(geometry.spacing.sm))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            GlassChip(
                label = stringResource(R.string.player_enhancer_reset),
                selected = false,
                onClick = { onUpdate(false, 0.0, 0.0, 0.0) },
                icon = "refresh",
            )
        }
        Spacer(Modifier.size(geometry.spacing.sm))
        Text(
            text = if (available) {
                stringResource(R.string.player_enhancer_hint)
            } else {
                stringResource(R.string.player_enhancer_unavailable)
            },
            style = MaterialTheme.typography.bodySmall,
            color = tokens.textTertiary,
        )
        if (!available && unavailableReason != null) {
            Text(
                text = unavailableReason,
                style = MaterialTheme.typography.labelSmall,
                color = tokens.textTertiary,
            )
        }
        Spacer(Modifier.size(geometry.spacing.xxl))
    }
}
