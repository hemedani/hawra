package ir.hawraa.quran.ui.quran

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import ir.hawraa.quran.R
import ir.hawraa.quran.domain.preset.PageLayer
import ir.hawraa.quran.domain.preset.PageLayerKind
import ir.hawraa.quran.ui.theme.Estedad
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalQuranColors

/**
 * The narrow strip of the left gutter (plan 03 round 2, item 4): the layer's **Phosphor duotone
 * icon** with its name set **vertically** beneath it (rotated, never letter-stacked — Persian
 * needs joining). It sits under the verse number, physically left, in both locales.
 *
 * Two icons per strip: the kind (translate / book) and the medium — speaker for a layer with
 * verified narrated audio, letterforms for text-only (TTS). The ink is the quiet `translation`
 * colour: a rail labels what is reading, it is not an action.
 */
@Composable
fun LayerRail(
    layer: PageLayer,
    persian: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = LocalQuranColors.current
    val geometry = LocalHawraaGeometry.current
    val reader = geometry.reader
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    Column(
        modifier = modifier.width(reader.railWidth),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Phosphor duotone vectors (plan 03 D43): kind first, medium second.
        Icon(
            painter = painterResource(
                when (layer.kind) {
                    PageLayerKind.TAFSIR -> R.drawable.ph_book_open_text
                    else -> R.drawable.ph_translate
                },
            ),
            contentDescription = null,
            tint = colors.translation,
            modifier = Modifier.size(reader.railIcon),
        )
        Icon(
            painter = painterResource(
                if (layer.hasAudio) R.drawable.ph_speaker_high else R.drawable.ph_text_aa,
            ),
            contentDescription = stringResource(
                if (layer.hasAudio) R.string.reader_layer_audio else R.string.reader_layer_text,
            ),
            tint = if (layer.hasAudio) colors.mark else colors.translation,
            modifier = Modifier
                .size(reader.railIcon)
                .padding(top = reader.railGap / 2),
        )
        // The rotated name: laid out along the strip's height, then turned. RTL reads the column
        // top-to-bottom on the left; the rotation mirrors with the direction.
        BoxWithConstraints(
            modifier = Modifier
                .width(reader.railWidth)
                .height(reader.railNameHeight)
                .padding(top = reader.railGap / 2),
            contentAlignment = Alignment.Center,
        ) {
            val trackHeight = maxHeight
            Text(
                text = layer.displayName(persian),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = Estedad,
                    letterSpacing = 0.sp,
                ),
                color = colors.translation,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                // requiredSize, not size: the slot is railWidth wide, and a plain size() would
                // be clamped to it — the label would ellipsis to a sliver before rotating.
                // requiredSize lays the text along the strip's height; the rotation then brings
                // its visual box back inside the slot.
                modifier = Modifier
                    .rotate(if (rtl) 90f else -90f)
                    .requiredSize(width = trackHeight, height = reader.railWidth),
            )
        }
    }
}
