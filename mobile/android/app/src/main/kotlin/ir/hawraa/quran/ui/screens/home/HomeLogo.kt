package ir.hawraa.quran.ui.screens.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.hawraa.quran.R
import ir.hawraa.quran.ui.quran.boteh
import ir.hawraa.quran.ui.quran.diamond
import ir.hawraa.quran.ui.quran.khatam
import ir.hawraa.quran.ui.screens.home.livebackground.TiltParallax
import ir.hawraa.quran.ui.screens.home.livebackground.rememberIsResumed
import ir.hawraa.quran.ui.screens.home.livebackground.rememberTiltParallax
import ir.hawraa.quran.ui.theme.Estedad
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalHawraaTokens
import ir.hawraa.quran.ui.theme.LocalQuranColors
import ir.hawraa.quran.ui.theme.useMotionEnabled
import kotlin.math.abs

/**
 * The app's mark, set into the page rather than into a header: headpiece, «حوراء», tagline.
 *
 * It lives **below** the header on purpose. A header names a destination and holds the actions
 * that belong to the whole screen; the mark is not an action and not a title, it is the face of the
 * app, and giving it the body — with air above and below it — is what lets it be looked at instead
 * of being read past. [HomeGeometry.logoSpaceAbove] and [logoSpaceBelow] are the breathing room, so
 * every placement of the mark keeps it.
 *
 * **The parallax is the sea's, and it is its own.** It reads the same gyroscope the fish do, with
 * the same low-pass damping, the same damping on the vertical axis and the **same direction** —
 * near objects travel further than far ones, and the mark is in front of the water, so it drifts
 * with the fish rather than receding with the plate behind them. What it does *not* share is the
 * switch: turning the live background off removes a decoration from behind the cards and must not
 * also flatten the app's face. Only the accessibility motion preference can still it.
 *
 * Three amplitudes are what make it read as depth: the headpiece is the farthest object of the
 * three and travels most, the wordmark less, the tagline least. Each is applied in a
 * `graphicsLayer`, so a tilting phone redraws the mark without recomposing it.
 */
@Composable
internal fun HomeLogo(modifier: Modifier = Modifier) {
    val tokens = LocalHawraaTokens.current
    val geometry = LocalHawraaGeometry.current
    val home = geometry.home
    val motion = useMotionEnabled()
    val resumed = rememberIsResumed()
    val tilt: TiltParallax = rememberTiltParallax(active = motion && resumed)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = home.logoSpaceAbove, bottom = home.logoSpaceBelow),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LogoHeadpiece(modifier = Modifier.parallax(tilt, home.ornamentParallaxDp, home.logoPitchScale))
        Spacer(Modifier.height(home.headpieceGap))
        Text(
            // The wordmark is the app's own name and stays in Persian script in every locale —
            // a logo is not a caption, and the same mark must read the same on an English phone.
            // Only the tagline beneath it follows the reader's language. Estedad Bold gives the
            // mark a clean, even weight that reads as a logotype rather than a verse.
            text = stringResource(R.string.home_wordmark),
            fontFamily = Estedad,
            fontWeight = FontWeight.Bold,
            fontSize = home.wordmarkSizeSp.sp,
            letterSpacing = 0.sp,
            color = tokens.accent,
            textAlign = TextAlign.Center,
            modifier = Modifier.parallax(tilt, home.wordmarkParallaxDp, home.logoPitchScale),
        )
        Spacer(Modifier.height(home.taglineGap))
        Text(
            text = stringResource(R.string.home_tagline),
            style = MaterialTheme.typography.labelSmall,
            color = tokens.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.parallax(tilt, home.taglineParallaxDp, home.logoPitchScale),
        )
    }
}

/** Reads the shared tilt inside the layer block, so the phone can move without a recomposition. */
private fun Modifier.parallax(
    tilt: TiltParallax,
    amplitudeDp: Float,
    pitchScale: Float,
): Modifier = this.graphicsLayer {
    val amplitude = amplitudeDp.dp.toPx()
    translationX = tilt.x.floatValue * amplitude
    translationY = tilt.y.floatValue * amplitude * pitchScale
}

/**
 * The tazhib headpiece: a khatam between two boteh-tipped rules.
 *
 * Every element is already in the page's vocabulary (`ui/quran/Ornament.kt`): the eight-point
 * khatam that marks a division, the boteh that ends a layer's rule, and the small filled diamond
 * that knots both. Drawing the front door from the same hand as the mushaf is the whole intent —
 * a borrowed stock ornament would be the only shape in the app with no counterpart on the page.
 *
 * It is **gold**, and gold is not an interactive colour: this is a printer's mark above a title,
 * not a control.
 */
@Composable
private fun LogoHeadpiece(modifier: Modifier = Modifier) {
    val home = LocalHawraaGeometry.current.home
    val ink = LocalQuranColors.current.mark

    Canvas(modifier.height(home.ornamentHeight).fillMaxWidth()) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val half = home.ornamentWidth.toPx() / 2f
        val khatamR = home.ornamentKhatam.toPx()
        val botehR = home.ornamentBoteh.toPx()
        val knot = home.ornamentKnot.toPx()
        val gap = home.ornamentRuleGap.toPx()
        val stroke = 1.dp.toPx()

        // The rules taper outward: strong at the khatam, faint where the boteh takes over, so the
        // headpiece has a centre and two ends instead of a bar with three lumps on it.
        val inner = khatamR + gap
        val knotX = half - botehR * 2f - gap
        val strong = ink.copy(alpha = 0.62f)
        val faint = ink.copy(alpha = 0.14f)
        for (side in intArrayOf(-1, 1)) {
            val from = cx + side * inner
            val to = cx + side * knotX
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = if (side < 0) listOf(faint, strong) else listOf(strong, faint),
                    startX = from,
                    endX = to,
                ),
                topLeft = Offset(minOf(from, to), cy - stroke / 2f),
                size = Size(abs(to - from), stroke),
            )
            diamond(cx + side * knotX, cy, knot, strong)
            boteh(cx + side * (half - botehR), cy, botehR, ink.copy(alpha = 0.85f))
        }

        khatam(cx, cy, khatamR, ink)
        diamond(cx, cy, knot, ink)
    }
}
