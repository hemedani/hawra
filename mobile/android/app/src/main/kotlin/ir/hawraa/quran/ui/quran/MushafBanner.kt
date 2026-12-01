package ir.hawraa.quran.ui.quran

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import ir.hawraa.quran.R
import ir.hawraa.quran.domain.quran.toPersianDigits
import ir.hawraa.quran.ui.theme.Estedad
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalQuranColors

/**
 * The surah plate that opens a surah — a **sar-lawh cartouche** (plan 03 D51), not the printed
 * green banner of the old design (`docs/DESIGN.md` §4.5, §10).
 *
 * The change is deliberate: a saturated gradient plate with a gold border is the single most
 * recognisable "Quran app" element there is, and it was the thing the owner asked to leave
 * behind. What stays is the *structure* — a plate, a double rule, and terminal marks at each
 * end — because that structure is what tells the reader "a surah starts here" rather than the
 * colour. Round 4 deepens the structure in the Iranian idiom: toranj medallions at both ends,
 * a girih band of small diamonds along the top and bottom rules, and diamond knots at the
 * corners.
 *
 * The tint is `QuranColors.bannerFill` (the accent at 12 %) with a `QuranColors.bannerEdge`
 * hairline, so the plate belongs to the accent system rather than fighting it. Ornament hues
 * only (`bannerEdge`, `mark`) — never a second emphasis colour.
 */
@Composable
fun MushafBanner(
    surahNumber: Int,
    surahName: String,
    juz: Int,
    modifier: Modifier = Modifier,
) {
    val colors = LocalQuranColors.current
    val geometry = LocalHawraaGeometry.current
    val reader = geometry.reader
    val shape = RoundedCornerShape(geometry.radius.sm)
    val surahLabel = stringResource(R.string.banner_surah, surahNumber.toPersianDigits())
    val juzLabel = stringResource(R.string.banner_juz, juz.toPersianDigits())

    // The plate is content, not chrome (plan 03 D34): its Persian/Arabic labels flow RTL even
    // when the app locale is English — "surah" reads on the right, "juz" on the left, as printed.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(
        modifier = modifier
            .fillMaxWidth()
            .height(reader.bannerHeight)
            .background(color = colors.bannerFill, shape = shape)
            .drawBehind {
                val stroke = 1.dp.toPx()
                val radius = geometry.radius.sm.toPx()
                drawRoundRect(
                    color = colors.bannerEdge,
                    topLeft = Offset(stroke / 2f, stroke / 2f),
                    size = Size(size.width - stroke, size.height - stroke),
                    cornerRadius = CornerRadius(radius),
                    style = Stroke(width = stroke),
                )
                val inset = reader.bannerInnerInset.toPx()
                drawRoundRect(
                    color = colors.bannerEdge.copy(alpha = 0.45f),
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - inset * 2, size.height - inset * 2),
                    cornerRadius = CornerRadius(radius * 0.6f),
                    style = Stroke(width = stroke * 0.8f),
                )
                val medallionR = reader.bannerMedallion.toPx() / 2f
                val bandR = reader.bannerBand.toPx()
                val cy = size.height / 2f
                // Toranj medallions at both ends of the plate — the terminal marks that survive
                // from the old design, in the warm marker hue so they read as decoration.
                toranj(inset + medallionR, cy, medallionR, colors.mark)
                toranj(size.width - inset - medallionR, cy, medallionR, colors.mark)
                // Girih band: small diamonds marching along the top and bottom inner rules,
                // between the medallions.
                val bandStart = inset + medallionR * 2f + bandR * 2f
                val bandEnd = size.width - bandStart
                val step = bandR * 4f
                var x = bandStart
                while (x <= bandEnd) {
                    diamond(x, inset + bandR * 1.6f, bandR, colors.mark.copy(alpha = 0.55f))
                    diamond(x, size.height - inset - bandR * 1.6f, bandR, colors.mark.copy(alpha = 0.55f))
                    x += step
                }
                // Diamond knots at the four corners of the outer rule.
                listOf(
                    Offset(inset, inset),
                    Offset(size.width - inset, inset),
                    Offset(inset, size.height - inset),
                    Offset(size.width - inset, size.height - inset),
                ).forEach { diamond(it.x, it.y, bandR * 0.9f, colors.mark) }
            }
            .padding(horizontal = reader.bannerPaddingH),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = surahLabel,
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = Estedad),
                color = colors.bannerSubText,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Start,
            )
            Text(
                text = surahName,
                style = MaterialTheme.typography.titleLarge,
                color = colors.bannerText,
            )
            Text(
                text = juzLabel,
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = Estedad),
                color = colors.bannerSubText,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.End,
            )
        }
        }
    }
}
