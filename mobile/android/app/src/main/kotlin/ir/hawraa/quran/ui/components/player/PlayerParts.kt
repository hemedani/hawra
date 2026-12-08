package ir.hawraa.quran.ui.components.player

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Dp
import ir.hawraa.quran.domain.audio.GainRange
import ir.hawraa.quran.domain.audio.describeGainDb
import ir.hawraa.quran.domain.paletteIndexFor
import ir.hawraa.quran.ui.components.Icon
import ir.hawraa.quran.ui.components.PaletteTile
import ir.hawraa.quran.ui.components.WaveSlider
import ir.hawraa.quran.ui.theme.AuroraRamps
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalHawraaTokens
import kotlin.math.roundToInt

/**
 * The player's hero identity tile (`docs/DESIGN.md` §10.5 / D5).
 *
 * Pejvak hands the artwork image between the dock and the player; Hawraa has no
 * artwork, so the hand-off is the same deterministic aurora tile at hero size. The
 * glow is the ramp's own mid stop, so the lift belongs to the content's colour.
 */
@Composable
fun HeroArtwork(
    size: Dp,
    seedKey: String,
    number: String,
    modifier: Modifier = Modifier,
    tileAlpha: Float = 1f,
    onTilePositioned: ((LayoutCoordinates) -> Unit)? = null,
) {
    val tokens = LocalHawraaTokens.current
    val geometry = LocalHawraaGeometry.current
    val player = geometry.player
    val ramp = AuroraRamps[paletteIndexFor(seedKey)]
    val shape = RoundedCornerShape(geometry.radius.lg)
    Box(
        modifier = modifier
            .size(size)
            .shadow(
                player.heroShadow,
                shape,
                clip = false,
                ambientColor = ramp.second,
                spotColor = ramp.second,
            )
            .border(geometry.glass.borderWidth, tokens.glassBorder, shape)
            .padding(player.heroPadding),
    ) {
        PaletteTile(
            seedKey = seedKey,
            number = number,
            size = size - player.heroPadding * 2,
            radius = geometry.radius.lg - geometry.spacing.xs,
            modifier = Modifier
                .then(if (tileAlpha < 1f) Modifier.graphicsLayer { alpha = tileAlpha } else Modifier)
                .then(if (onTilePositioned != null) Modifier.onGloballyPositioned(onTilePositioned) else Modifier),
        )
    }
}

/** A flowing row of player chips — speed, repeat, reciter, download, preset. */
@Composable
fun PlayerChipRow(
    modifier: Modifier = Modifier,
    content: @Composable FlowRowScope.() -> Unit,
) {
    val geometry = LocalHawraaGeometry.current
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
        content = content,
    )
}

/**
 * A labelled 0…[max] slider: recitation volume, the ambient bed.
 *
 * The value reads out on the header row, and the track is the same wave the scrubber
 * draws ([WaveSlider]), so the player's controls belong to the reading surface.
 */
@Composable
fun LevelSliderRow(
    label: String,
    value: Int,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    icon: String? = null,
    max: Int = 100,
    valueLabel: String = "$value%",
    /** When the row opens a picker, the whole header is the target — a word alone is a thin strip. */
    onLabelClick: (() -> Unit)? = null,
) {
    val tokens = LocalHawraaTokens.current
    val geometry = LocalHawraaGeometry.current
    Column(modifier.fillMaxWidth()) {
        Row(
            modifier = if (onLabelClick != null) {
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(geometry.radius.sm))
                    .clickable(onClick = onLabelClick)
            } else {
                Modifier.fillMaxWidth()
            },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(
                    name = icon,
                    contentDescription = null,
                    tint = tokens.textSecondary,
                    size = geometry.icons.sm,
                )
                Spacer(Modifier.width(geometry.spacing.xs))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = tokens.text,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelSmall,
                color = tokens.textSecondary,
            )
            if (onLabelClick != null) {
                Spacer(Modifier.width(geometry.spacing.xs))
                Icon(
                    name = "chevronRight",
                    contentDescription = null,
                    tint = tokens.textSecondary,
                    size = geometry.icons.xs,
                )
            }
        }
        WaveSlider(
            value = value.coerceIn(0, max).toFloat(),
            onValueChange = { onChange(it.roundToInt()) },
            range = 0f..max.toFloat(),
            contentDescription = label,
        )
    }
}

/** A labelled decibel slider: the enhancer's boost, bass and treble bands. */
@Composable
fun GainSliderRow(
    label: String,
    value: Double,
    range: GainRange,
    onChange: (Double) -> Unit,
    modifier: Modifier = Modifier,
    icon: String? = null,
) {
    val tokens = LocalHawraaTokens.current
    val geometry = LocalHawraaGeometry.current
    Column(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(
                    name = icon,
                    contentDescription = null,
                    tint = tokens.textSecondary,
                    size = geometry.icons.sm,
                )
                Spacer(Modifier.width(geometry.spacing.xs))
            }
            Text(label, style = MaterialTheme.typography.labelLarge, color = tokens.text)
            Spacer(Modifier.weight(1f))
            Text(
                // LTR isolate: a signed measurement ("+4.0 dB") in an RTL row would otherwise
                // render its unit first and its sign last ("dB 4.0+").
                text = "\u2066${describeGainDb(value)}\u2069",
                style = MaterialTheme.typography.labelSmall,
                color = tokens.textSecondary,
            )
        }
        WaveSlider(
            value = value.coerceIn(range.min, range.max).toFloat(),
            onValueChange = { onChange(it.toDouble()) },
            range = range.min.toFloat()..range.max.toFloat(),
            step = range.step.toFloat(),
            contentDescription = label,
        )
    }
}
