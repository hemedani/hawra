package ir.hawraa.quran.ui.screens.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ir.hawraa.quran.R
import ir.hawraa.quran.domain.audio.TONES
import ir.hawraa.quran.domain.audio.describeCredits
import ir.hawraa.quran.domain.audio.parseToneId
import ir.hawraa.quran.ui.components.Icon
import ir.hawraa.quran.ui.components.GlassSheet
import ir.hawraa.quran.ui.components.wavePath
import ir.hawraa.quran.ui.components.player.LevelSliderRow
import ir.hawraa.quran.ui.theme.LocalGlassColors
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalHawraaTokens

/**
 * The ambient picker (a Hawraa glass sheet in the Pejvak shape).
 *
 * Seven full-width rows — one drawn crest each, a name, a hint, and an accent check on
 * the one actually sounding — with the level slider above them. The recording credits
 * stay visible: six of these beds are other people's field recordings, not ours.
 */
@Composable
fun AmbientToneSheet(
    toneId: String,
    level: Int,
    onSelect: (String) -> Unit,
    onLevel: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    GlassSheet(
        onDismiss = onDismiss,
        title = stringResource(R.string.player_tone_title),
        subtitle = stringResource(R.string.player_tone_body),
        icon = "music",
    ) {
        AmbientToneBody(toneId, level, onSelect, onLevel)
    }
}

/**
 * The sheet body, split from the modal wrapper so the screenshot gate can compose it
 * directly (a modal renders into its own window, invisible to `captureToImage()`).
 */
@Composable
fun AmbientToneBody(
    toneId: String,
    level: Int,
    onSelect: (String) -> Unit,
    onLevel: (Int) -> Unit,
) {
    val geometry = LocalHawraaGeometry.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(geometry.spacing.md),
    ) {
        LevelSliderRow(
            label = stringResource(R.string.player_tone_level),
            value = level,
            onChange = onLevel,
            icon = "volume",
            valueLabel = if (level == 0) {
                stringResource(R.string.audio_off)
            } else {
                "$level%"
            },
        )
        TONES.forEachIndexed { index, tone ->
            val selected = parseToneId(toneId) == tone.id
            ToneRow(
                index = index,
                label = toneName(tone.id),
                hint = toneHint(tone.id),
                selected = selected,
                onClick = { onSelect(tone.id) },
                modifier = Modifier.testTag("player-tone-${tone.id}"),
            )
        }
        Text(
            text = stringResource(R.string.player_tone_credits, describeCredits()),
            style = MaterialTheme.typography.labelSmall,
            color = LocalGlassColors.current.textTertiary,
        )
        Spacer(Modifier.height(geometry.spacing.xxl))
    }
}

@Composable
private fun ToneRow(
    index: Int,
    label: String,
    hint: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalHawraaTokens.current
    val glass = LocalGlassColors.current
    val geometry = LocalHawraaGeometry.current
    val shape = RoundedCornerShape(geometry.radius.md)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) glass.glassFillStrong else Color.Transparent)
            .then(
                if (selected) {
                    Modifier.border(
                        geometry.glass.borderWidth,
                        tokens.accent.copy(alpha = geometry.wave.toneSelectedBorderAlpha),
                        shape,
                    )
                } else {
                    Modifier
                },
            )
            .clickable(onClick = onClick)
            .padding(horizontal = geometry.spacing.sm, vertical = geometry.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(geometry.spacing.md),
    ) {
        ToneWaveChip(index = index, selected = selected)
        Column(Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = glass.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = hint,
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (selected) {
            Box(
                Modifier
                    .size(geometry.controls.sm)
                    .clip(CircleShape)
                    .background(tokens.accent),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    name = "check",
                    contentDescription = null,
                    tint = glass.onAccent,
                    size = geometry.icons.xs,
                )
            }
        }
    }
}

/** Each bed gets its own crest rather than a radio dot: seven circles say nothing about the choice. */
@Composable
private fun ToneWaveChip(index: Int, selected: Boolean) {
    val tokens = LocalHawraaTokens.current
    val glass = LocalGlassColors.current
    val geometry = LocalHawraaGeometry.current
    val wave = geometry.wave
    val tint = if (selected) tokens.accent else glass.textTertiary
    Box(
        Modifier
            .size(geometry.tiles.md)
            .clip(RoundedCornerShape(geometry.radius.sm))
            .background(
                if (selected) {
                    tokens.accent.copy(alpha = wave.toneSelectedSoftAlpha)
                } else {
                    glass.glassFill
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxWidth().height(wave.toneChipHeight)) {
            val cy = size.height / 2f
            val wavelength = (wave.toneWavelengthBase + wave.toneWavelengthStep * (index % 4)).toPx()
            val phase = index * wave.tonePhaseStep
            val scale = 1f + (index % 3) * wave.toneScaleStep
            repeat(3) { strand ->
                drawPath(
                    path = wavePath(
                        from = 0f,
                        to = size.width,
                        cy = cy,
                        amplitude = (wave.toneCrestBase - strand * wave.toneCrestStep).dp.toPx() * scale,
                        wavelength = wavelength,
                        phase = strand * 0.9f + phase,
                        taper = wave.toneTaper.toPx(),
                        variation = wave.toneVariation,
                    ),
                    color = tint.copy(alpha = wave.toneAlphaBase + wave.toneAlphaStep * strand),
                    style = Stroke(width = wave.toneStroke.toPx(), cap = StrokeCap.Round),
                )
            }
        }
    }
}

@Composable
internal fun toneName(id: String): String = when (parseToneId(id)) {
    "rain" -> stringResource(R.string.tone_rain)
    "forest" -> stringResource(R.string.tone_forest)
    "river" -> stringResource(R.string.tone_river)
    "ocean" -> stringResource(R.string.tone_ocean)
    "wind" -> stringResource(R.string.tone_wind)
    "birds" -> stringResource(R.string.tone_birds)
    else -> stringResource(R.string.tone_room)
}

@Composable
internal fun toneHint(id: String): String = when (parseToneId(id)) {
    "rain" -> stringResource(R.string.tone_hint_rain)
    "forest" -> stringResource(R.string.tone_hint_forest)
    "river" -> stringResource(R.string.tone_hint_river)
    "ocean" -> stringResource(R.string.tone_hint_ocean)
    "wind" -> stringResource(R.string.tone_hint_wind)
    "birds" -> stringResource(R.string.tone_hint_birds)
    else -> stringResource(R.string.tone_hint_room)
}
