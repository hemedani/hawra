package ir.hawraa.quran.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import ir.hawraa.quran.core.HapticIntent
import ir.hawraa.quran.core.rememberHaptics
import ir.hawraa.quran.ui.theme.LocalHawraaTokens
import ir.hawraa.quran.ui.theme.useMotionEnabled
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The app's slider (`docs/DESIGN.md` §10.7).
 *
 * Material's slider is a rule with a knob on it, which reads as a form control; this
 * app's language is water. So the track is the same wave the scrubber draws, the set
 * value is the part of it that has been played through, and the thumb is a body riding
 * the crest — when you drag, the wave starts moving and the thumb leaves a wake.
 *
 * Used for volume, the ambient bed and the enhancer gains — anything with a value along
 * a range.
 */
@Composable
fun WaveSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    range: ClosedFloatingPointRange<Float> = 0f..1f,
    step: Float = 0f,
    enabled: Boolean = true,
    contentDescription: String? = null,
    onValueChangeFinished: () -> Unit = {},
) {
    val tokens = LocalHawraaTokens.current
    val motion = useMotionEnabled()
    val haptics = rememberHaptics()
    var dragging by remember { mutableStateOf(false) }

    // The gesture coroutine is keyed on the range, not on the value, so it must read the live
    // value and callbacks through updated-state holders. Capturing the composition's `value`
    // here made the "did it change?" guard compare against a stale number: once the thumb had
    // left its starting value the slider could never be dragged back to it (volume stuck below
    // 100 %, ambient stuck above 0 %, gains unable to return to 0 dB).
    val currentValue by rememberUpdatedState(value)
    val currentOnChange by rememberUpdatedState(onValueChange)
    val currentOnFinished by rememberUpdatedState(onValueChangeFinished)

    val span = (range.endInclusive - range.start).takeIf { it > 0f } ?: 1f
    val fraction = ((value - range.start) / span).coerceIn(0f, 1f)
    // The track stops half a thumb short of each edge so the handle at 0 % or 100 %
    // is a whole dot rather than a half one clipped by the layout.
    val thumbInset = with(LocalDensity.current) { 5.dp.toPx() }

    // Always started, never conditionally composed: the wave only *drifts* while the
    // finger is down, but the composition structure stays identical either way.
    val livePhase = rememberWavePhase(periodMillis = 3_200)
    val phase = if (dragging && motion) livePhase else 0f
    val liveliness by animateFloatAsState(
        targetValue = if (dragging && motion) 1f else 0.72f,
        animationSpec = tween(260),
        label = "sliderLiveliness",
    )

    fun snap(x: Float, width: Float): Float? {
        val inset = thumbInset
        val usable = width - inset * 2f
        if (usable <= 0f) return null
        val raw = range.start + ((x - inset) / usable).coerceIn(0f, 1f) * span
        return if (step > 0f) {
            val ticks = ((raw - range.start) / step).roundToInt()
            (range.start + ticks * step).coerceIn(range.start, range.endInclusive)
        } else {
            raw
        }
    }

    val a11y = contentDescription.orEmpty()
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp)
            .semantics {
                this.contentDescription = a11y
                progressBarRangeInfo = ProgressBarRangeInfo(value, range)
                setProgress { target ->
                    onValueChange(target.coerceIn(range.start, range.endInclusive))
                    true
                }
            }
            .pointerInput(enabled, range, step) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val width = size.width.toFloat()
                    var dragged = false
                    var cancelled = false
                    // The gesture's own last value, not the composed one: several moves can be
                    // processed before recomposition delivers the previous emit, and comparing
                    // against the stale composed value would swallow a return to it.
                    var last = currentValue
                    fun emit(x: Float) {
                        val snapped = snap(x, width) ?: return
                        if (snapped != last) {
                            last = snapped
                            haptics.trigger(HapticIntent.Scrub)
                            currentOnChange(snapped)
                        }
                    }
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        val dx = change.position.x - down.position.x
                        val dy = change.position.y - down.position.y
                        if (!dragged) {
                            // Vertical intent belongs to the scrolling body, not the slider.
                            if (abs(dy) > viewConfiguration.touchSlop && abs(dy) > abs(dx)) {
                                cancelled = true
                                break
                            }
                            if (abs(dx) > viewConfiguration.touchSlop && abs(dx) > abs(dy)) {
                                dragged = true
                                dragging = true
                                haptics.trigger(HapticIntent.Press)
                                emit(change.position.x)
                                change.consume()
                            }
                        } else {
                            emit(change.position.x)
                            change.consume()
                        }
                    }
                    if (!cancelled) {
                        if (dragged) {
                            dragging = false
                            currentOnFinished()
                        } else {
                            // A plain tap places the value at the touched point.
                            haptics.trigger(HapticIntent.Press)
                            emit(down.position.x)
                        }
                    }
                }
            },
    ) {
        val cy = size.height / 2f
        // Fewer crests than the scrubber's 64 dp: the slider sits under a label, not
        // under a timeline, so a longer swell reads calmer rather than busier.
        val wavelength = WAVE_WAVELENGTH_DP.dp.toPx() * 1.5f
        val amplitude = 6.dp.toPx() * liveliness
        val variation = 0.22f
        val left = thumbInset
        val right = size.width - thumbInset
        val usable = (right - left).coerceAtLeast(1f)
        // A wide fade at each end leaves the line flat where it emerges and where it
        // runs out, with the swell living in the middle.
        val taper = (usable * 0.22f).coerceAtLeast(20.dp.toPx())
        val headX = left + usable * fraction

        // One continuous wave from end to end, so the played part is not a second
        // shape glued on: it is the same water, lit up.
        val track = wavePath(
            from = left,
            to = right,
            cy = cy,
            amplitude = amplitude,
            wavelength = wavelength,
            phase = phase,
            taper = taper,
            variation = variation,
        )
        drawPath(
            path = track,
            color = tokens.glassBorder,
            style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round),
        )

        if (dragging && motion) {
            drawWaveWake(
                headX = headX, cy = cy, spread = -6.dp.toPx(),
                phaseShift = 1.2f, amplitude = amplitude, phase = phase,
                color = tokens.accent, scale = 1f,
                lengthDp = 64f, wavelength = wavelength, alphaBase = 0.5f,
            )
            drawWaveWake(
                headX = headX, cy = cy, spread = 4.6.dp.toPx(),
                phaseShift = -1.7f, amplitude = amplitude, phase = phase,
                color = tokens.accent, scale = 1f,
                lengthDp = 52f, wavelength = wavelength, alphaBase = 0.42f,
            )
        }
        if (fraction > 0f) {
            // Clip the *same* full-range path rather than building a shorter one: the
            // played stretch then follows the end taper too, so the two colours are one
            // curve meeting exactly at the thumb.
            clipRect(left = left, top = 0f, right = headX, bottom = size.height) {
                drawPath(
                    path = track,
                    color = tokens.accent,
                    style = Stroke(width = 3.8.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }
        // The thumb sits on the curve, not on the axis — same evaluation the path used,
        // including the end fade, so it never floats off a flattened edge.
        val edgeFade = ramp(headX - left, taper) * ramp(right - headX, taper)
        val headY = cy + edgeFade * waveOffsetAt(headX, amplitude, wavelength, phase, variation)
        drawCircle(tokens.accent.copy(alpha = 0.16f), 9.5.dp.toPx(), Offset(headX, headY))
        drawCircle(tokens.accent, 5.dp.toPx(), Offset(headX, headY))
    }
}
