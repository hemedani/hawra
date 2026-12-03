package ir.hawraa.quran.ui.quran

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ir.hawraa.quran.domain.quran.toPersianDigits
import ir.hawraa.quran.ui.components.rememberWavePhase
import ir.hawraa.quran.ui.theme.Estedad
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalQuranColors
import ir.hawraa.quran.ui.theme.useMotionEnabled

/**
 * Share of the chamber's height taken by the numeral's em. Smaller than the old rosette ratio
 * because the chamber also carries a wave rim at its base; the numeral always fits.
 */
private const val NUMBER_EM_RATIO = 0.44f

/** Numeral scale for a 1-digit label. */
private const val SCALE_ONE = 1f

/** Numeral scale for a 2-digit label. */
private const val SCALE_TWO = 0.92f

/** Numeral scale for a 3+-digit label (max ayah is 286); never below the floor. */
private const val SCALE_THREE = 0.78f

/** Lowest numeral scale, ever. */
private const val SCALE_FLOOR = 0.72f

/** Wave rim amplitude as a fraction of the chamber height. */
private const val RIM_AMPLITUDE = 0.05f

/** Wave rim wavelength as a fraction of the chamber width. */
private const val RIM_WAVELENGTH = 0.5f

/** Wave-rim drift period for the verse being recited (ms); only ever runs for that one verse. */
private const val RIM_PERIOD_MS = 4_200

/**
 * Numeral scale for a verse number so it can never spill out of the chamber. The label is the
 * already-formatted string (Persian digits on the reading surface; Latin digits accepted too);
 * scale falls as digit count rises and never below [SCALE_FLOOR].
 */
fun mahiNumberScale(label: String): Float = when {
    label.isEmpty() -> SCALE_ONE
    label.length <= 1 -> SCALE_ONE
    label.length == 2 -> SCALE_TWO
    label.length == 3 -> SCALE_THREE
    else -> SCALE_FLOOR
}

/**
 * **MahiMark** — the verse-number element (round 7, D56). A completely new, **drawn** marker
 * replacing the licensed Rub-el-Hizb shamsa on the reading surface; not an imported icon.
 *
 * Concept: a Persian numeral in a clear **rounded chamber** framed by **khatam corner ticks** with
 * one **hairline sine-wave rim** across its base — Iranian-Islamic tilework meeting the app's
 * wave/fish motion language. The chamber can never be smaller than the numeral and its **width
 * adapts to digit count** ([mahiNumberScale] + per-digit width), so a large verse number (up to
 * 286) never spills over the edges. Number is **Estedad, `tnum`, `toPersianDigits`**.
 *
 * State contract (unchanged from `AyahOrnament`): [highlight] `null` = unfilled `ornamentRing`,
 * reader selection = `mark`, playing = `accent`; **selection outranks playback** (the caller
 * resolves order). The pair sits at the block's end, physically left, in both locales.
 *
 * **Motion:** gated by [useMotionEnabled]; the static wave rim is always drawn; **only the verse
 * being recited** drifts its rim phase (`rememberWavePhase`, motion of water); no numeral
 * animation, no per-verse infinite animation, reduced-motion substitutes the resting rim. [playing]
 * is the verse-being-recited flag (independent of [highlight] precedence, which the caller applies).
 */
@Composable
fun MahiMark(
    modifier: Modifier = Modifier,
    size: Dp? = null,
    highlight: Color? = null,
    number: Int? = null,
    playing: Boolean = false,
) {
    val colors = LocalQuranColors.current
    val geometry = LocalHawraaGeometry.current
    val markerSize = size ?: geometry.reader.ornamentSize
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current

    val label = remember(number) { AnnotatedString(number?.toPersianDigits() ?: "") }
    val digits = label.text.length
    val scale = mahiNumberScale(label.text)

    val ink = highlight ?: colors.ornamentRing
    val numberInk = highlight ?: colors.ornamentNumber

    val sizePx = with(density) { markerSize.toPx() }
    val extraPx = with(density) { geometry.reader.ornamentDigitExtra.toPx() } * (digits - 1).coerceAtLeast(0)
    val widthPx = sizePx + extraPx
    val widthDp = with(density) { widthPx.toDp() }

    val emPx = sizePx * NUMBER_EM_RATIO * scale
    val numberStyle = remember(emPx, numberInk, density) {
        TextStyle(
            fontFamily = Estedad,
            fontSize = with(density) { emPx.toSp() },
            color = numberInk,
            textAlign = TextAlign.Center,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
            fontFeatureSettings = "tnum",
        )
    }
    val numberLayout = remember(label, numberStyle) {
        label.text.ifBlank { null }?.let { measurer.measure(it, numberStyle) }
    }

    val motion = useMotionEnabled()
    var rimPhase = 0f
    if (motion && playing) {
        rimPhase = rememberWavePhase(periodMillis = RIM_PERIOD_MS)
    }

    Canvas(modifier = modifier.width(widthDp).height(markerSize)) {
        val box = androidx.compose.ui.geometry.Size(widthPx, sizePx)
        val stroke = (sizePx * 0.045f).coerceAtLeast(0.8.dp.toPx())
        mahiCradle(
            rect = Rect(left = stroke / 2f, top = stroke / 2f, right = box.width - stroke / 2f, bottom = box.height - stroke / 2f),
            ink = ink,
            rimPhase = rimPhase,
            waveAmplitude = box.height * RIM_AMPLITUDE,
            waveWavelength = box.width * RIM_WAVELENGTH,
        )
        if (numberLayout != null) {
            // Centre by baseline; Persian digits hang from the baseline with ~half-em cap height,
            // so the visual middle sits a quarter em below it. Raise slightly for the wave rim.
            val baseline = numberLayout.getLineBaseline(0)
            val rimRoom = sizePx * 0.06f
            drawText(
                textLayoutResult = numberLayout,
                topLeft = Offset(
                    x = (box.width - numberLayout.size.width) / 2f,
                    y = box.height / 2f + emPx * 0.25f - baseline - rimRoom,
                ),
            )
        }
    }
}
