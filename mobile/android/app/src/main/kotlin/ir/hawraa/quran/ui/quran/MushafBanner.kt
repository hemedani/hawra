package ir.hawraa.quran.ui.quran

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.hawraa.quran.R
import ir.hawraa.quran.domain.quran.toPersianDigits
import ir.hawraa.quran.ui.theme.Estedad
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalQuranColors

/**
 * The surah heading — a **tazhib cartouche**, not a tinted banner (round 4, D51).
 *
 * A saturated band with a gold border is the single most recognisable "Quran app" element there
 * is, and it is the thing the owner asked to leave behind. What a Persian manuscript actually does
 * at a surah's head is *illuminate a cartouche*: the name sits inside a pointed tablet, the two
 * facts that place it (surah number, juz) sit in smaller tablets on the same axis, and a double
 * rule ties the three together and runs out to a terminal knot at each margin.
 *
 * So the band is retired and the structure is kept — a plate, a double rule, a terminal mark —
 * with the tint moved *inside* the name's cartouche, where it marks the title rather than the
 * whole width of the page.
 */
@Composable
fun MushafBanner(
    surahNumber: Int,
    surahName: String,
    juz: Int,
    modifier: Modifier = Modifier,
) {
    val colors = LocalQuranColors.current
    val reader = LocalHawraaGeometry.current.reader
    val surahLabel = stringResource(R.string.banner_surah, surahNumber.toPersianDigits())
    val juzLabel = stringResource(R.string.banner_juz, juz.toPersianDigits())

    // The plate is content, not chrome (plan 03 D34): its Persian/Arabic labels flow RTL even
    // when the app locale is English — "surah" reads on the right, "juz" on the left, as printed.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .height(reader.bannerHeight),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BannerTip(colors.mark, reversed = false)
            SideCartouche(surahLabel, colors.bannerSubText, colors.mark.copy(alpha = 0.55f))
            BannerRule(colors.mark, colors.hairline)
            NameCartouche(surahName, colors)
            BannerRule(colors.mark, colors.hairline)
            SideCartouche(juzLabel, colors.bannerSubText, colors.mark.copy(alpha = 0.55f))
            BannerTip(colors.mark, reversed = true)
        }
    }
}

/** The title tablet: pointed, tinted, double-ruled — the one filled shape on the page. */
@Composable
private fun NameCartouche(name: String, colors: ir.hawraa.quran.ui.theme.QuranColors) {
    val geometry = LocalHawraaGeometry.current
    val reader = geometry.reader
    Box(
        modifier = Modifier
            .height(reader.bannerNameHeight)
            .drawBehind {
                val stroke = 1.dp.toPx()
                val outer = Rect(
                    left = stroke / 2f,
                    top = stroke / 2f,
                    right = size.width - stroke / 2f,
                    bottom = size.height - stroke / 2f,
                )
                // The tint follows the cartouche's own outline — a rectangular fill behind a
                // pointed tablet is the one thing that would give the whole plate away.
                drawPath(cartouchePath(outer), colors.bannerFill)
                cartouche(
                    rect = outer,
                    color = colors.bannerEdge,
                    inset = reader.bannerCartoucheInset.toPx(),
                    stroke = stroke,
                    innerColor = colors.bannerEdge.copy(alpha = 0.5f),
                )
            }
            .padding(horizontal = geometry.spacing.xxl),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = Estedad,
                fontWeight = FontWeight.Bold,
                fontSize = reader.bannerNameSp.sp,
                lineHeight = (reader.bannerNameSp * 1.35f).sp,
                letterSpacing = 0.sp,
            ),
            color = colors.bannerText,
            maxLines = 1,
            textAlign = TextAlign.Center,
        )
    }
}

/** A small tablet for a placing fact — «سورۀ ۲», «جزء ۱». */
@Composable
private fun SideCartouche(label: String, ink: Color, rule: Color) {
    val geometry = LocalHawraaGeometry.current
    val reader = geometry.reader
    Box(
        modifier = Modifier
            .height(reader.bannerSideHeight)
            .drawBehind {
                val stroke = 1.dp.toPx()
                cartouche(
                    rect = Rect(
                        left = stroke / 2f,
                        top = stroke / 2f,
                        right = size.width - stroke / 2f,
                        bottom = size.height - stroke / 2f,
                    ),
                    color = rule,
                    inset = 0f,
                    stroke = stroke,
                )
            }
            .padding(horizontal = geometry.spacing.md),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = Estedad,
                fontSize = reader.bannerSideSp.sp,
                letterSpacing = 0.sp,
            ),
            color = ink,
            maxLines = 1,
        )
    }
}

/** The double rule between the tablets, tied by a diamond at its middle. */
@Composable
private fun RowScope.BannerRule(knot: Color, line: Color) {
    val geometry = LocalHawraaGeometry.current
    val reader = geometry.reader
    Canvas(
        Modifier
            .weight(1f)
            .height(reader.bannerSideHeight)
            .padding(horizontal = geometry.spacing.xxs),
    ) {
        val cy = size.height / 2f
        val gap = reader.bannerRuleGap.toPx()
        val stroke = 1.dp.toPx()
        val ink = line.copy(alpha = 0.5f)
        hairline(0f, size.width, cy - gap, ink, stroke)
        hairline(0f, size.width, cy + gap, ink, stroke)
        diamond(size.width / 2f, cy, reader.bannerDiamond.toPx(), knot)
    }
}

/** The plate's terminal: the rule runs out to a knot at the margin. */
@Composable
private fun BannerTip(knot: Color, reversed: Boolean) {
    val reader = LocalHawraaGeometry.current.reader
    Canvas(
        Modifier
            .height(reader.bannerSideHeight)
            .width(reader.bannerTip),
    ) {
        val cy = size.height / 2f
        val stroke = 1.dp.toPx()
        val d = reader.bannerDiamond.toPx()
        val knotX = if (reversed) d else size.width - d
        val start = if (reversed) d * 2f else 0f
        val end = if (reversed) size.width else size.width - d * 2f
        hairline(start, end, cy, knot.copy(alpha = 0.5f), stroke)
        diamond(knotX, cy, d, knot)
    }
}
