package ir.hawraa.quran.ui.quran

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import ir.hawraa.quran.ui.theme.LocalHawraaDarkTheme
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalQuranColors
import ir.hawraa.quran.ui.theme.useMotionEnabled
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay

/**
 * The page's **play seal** (round 8, D68): one circular control that starts exactly the element
 * it sits on and nothing else.
 *
 * It is drawn on the reading surface's hand, not imported: a soft accent wash, a fine accent rim
 * and one rounded play triangle. The rim is what makes it read as a control at a glance — the
 * page is otherwise all ornament, so a bare triangle would look like another mark rather than
 * something a finger is meant to hit. The drawn disc is [ReaderGeometry.playSealSize]; the
 * invisible touch square is [ReaderGeometry.playSealTouch], so the seal is comfortable even
 * beside a 15 dp layer rule.
 *
 * [playing] is the element's own transport state: the disc's fill follows the live wavy edge, the
 * triangle becomes two rounded **pause** bars, and the whole seal sits a hair under full opacity
 * (0.92) so a sounding row is quieter than the page. Tapping it pauses; the caller swaps the
 * callback, not the seal.
 *
 * While it sounds, the seal's **own border** is the player (round 8, D71): the rim becomes a slow
 * sine wave, the played portion of that ring is drawn in the light live ink, and a small dot rides
 * the head. The fill is the same wavy shape, so the background never spills past the border.
 * [progress] is read every frame — 0…1 is a true fraction, **negative** means the source
 * has no duration (TTS) and the head **sweeps** instead of claiming a percentage. Motion is gated
 * by `useMotionEnabled()`; with it off the ring is flat and the dot stands still at the true
 * fraction. The verse and layer frames themselves stay quiet jadval — never live rails.
 */
@Composable
fun ReaderPlayControl(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    playing: Boolean = false,
    progress: () -> Float = { -1f },
) {
    val colors = LocalQuranColors.current
    val theme = LocalHawraaGeometry.current
    val reader = theme.reader
    val dark = LocalHawraaDarkTheme.current
    val motion = useMotionEnabled()
    // While sounding, the fill and the live ink are chosen so the ink is always the **lighter**
    // of the pair: teal fill + white wave in light, dark fill + mint wave in dark. The wave then
    // reads clearly in both themes (round 8, D71-rev).
    val liveFill = if (dark) colors.onAccent else colors.accent
    val liveInk = if (dark) colors.accent else colors.onAccent
    val rim = colors.accent.copy(alpha = 0.6f)

    val phase = if (playing && motion) {
        val transition = rememberInfiniteTransition(label = "playSealWave")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "phase",
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    var fraction by remember { mutableFloatStateOf(-1f) }
    LaunchedEffect(playing) {
        if (!playing) {
            fraction = -1f
            return@LaunchedEffect
        }
        // The engine's clock is sampled often, but it can itself step. Ease the drawn fraction
        // toward each sample at ~60 fps so the dot glides instead of stepping (D71-rev); snap on a
        // backward jump so a repeat/seek does not play the dot in reverse. A plain `delay` keeps
        // Compose's idle detection working (a `withFrameNanos` loop never lets the tests go idle).
        while (true) {
            val target = progress()
            fraction = when {
                target < 0f -> -1f
                fraction < 0f -> target
                target + 0.04f < fraction -> target
                else -> fraction + (target - fraction) * 0.2f
            }
            delay(16L)
        }
    }

    Box(
        modifier = modifier
            .size(reader.playSealTouch)
            .alpha(if (playing) 0.92f else 1f)
            .clip(CircleShape)
            .clickable(
                onClickLabel = contentDescription,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val discRadius = reader.playSealSize.toPx() / 2f
            val glyphBox = reader.playSealSize.toPx()
            if (playing) {
                val stroke = reader.playSealLiveRing.toPx()
                // The fill is drawn from the *same wavy path* as the border, so no background can
                // ever spill past the animated edge.
                drawLiveSeal(
                    radius = discRadius - stroke / 2f,
                    fill = liveFill,
                    ink = liveInk,
                    phase = phase.value,
                    animate = motion,
                    fraction = fraction,
                    amplitude = reader.playSealWaveAmplitude.toPx(),
                    wavelength = reader.playSealWaveLength.toPx(),
                    stroke = stroke,
                    dot = reader.playSealDot.toPx(),
                )
                pauseBars(liveInk, glyphBox)
            } else {
                drawCircle(color = colors.accentSoft, radius = discRadius)
                drawCircle(
                    color = rim,
                    radius = discRadius - reader.playSealRing.toPx() / 2f,
                    style = Stroke(width = reader.playSealRing.toPx()),
                )
                playTriangle(colors.accent, glyphBox)
            }
        }
    }
}

/**
 * The sounding seal's border. A wavy ring sits just inside the disc's edge; the already-played
 * portion is stroked solid and a dot marks the head. `fraction < 0` sweeps the head instead of
 * faking a percentage (a TTS cue has no duration to divide by).
 */
private fun DrawScope.drawLiveSeal(
    radius: Float,
    fill: Color,
    ink: Color,
    phase: Float,
    animate: Boolean,
    fraction: Float,
    amplitude: Float,
    wavelength: Float,
    stroke: Float,
    dot: Float,
) {
    val circumference = 2f * PI.toFloat() * radius
    val waves = (circumference / wavelength).roundToInt().coerceAtLeast(1)
    val steps = (circumference / (wavelength / 7f)).roundToInt().coerceIn(48, 240)
    val amp = if (animate) amplitude else 0f
    val center = Offset(size.width / 2f, size.height / 2f)
    val start = -PI.toFloat() / 2f

    val head = when {
        fraction >= 0f -> fraction.coerceIn(0f, 1f)
        animate -> 0.5f - 0.5f * cos(phase)
        else -> 0.5f
    }

    fun pointAt(t: Float): Offset {
        val theta = start + t * 2f * PI.toFloat()
        val r = radius + sin(theta * waves - phase) * amp
        return Offset(center.x + cos(theta) * r, center.y + sin(theta) * r)
    }

    val base = Path()
    for (i in 0..steps) {
        val p = pointAt(i / steps.toFloat())
        if (i == 0) base.moveTo(p.x, p.y) else base.lineTo(p.x, p.y)
    }
    base.close()
    drawPath(path = base, color = fill)
    drawPath(
        path = base,
        color = ink.copy(alpha = 0.35f),
        style = Stroke(stroke, cap = StrokeCap.Round),
    )

    val playedSteps = (steps * head).roundToInt().coerceAtLeast(1)
    val played = Path()
    for (i in 0..playedSteps) {
        val p = pointAt(head * i / playedSteps.toFloat())
        if (i == 0) played.moveTo(p.x, p.y) else played.lineTo(p.x, p.y)
    }
    drawPath(
        path = played,
        color = ink,
        style = Stroke(stroke, cap = StrokeCap.Round),
    )

    val headPoint = pointAt(head)
    drawCircle(ink, radius = dot, center = headPoint)
}

/**
 * The rounded triangle from the seal's 30-unit drawing, scaled to whatever box it lands in.
 *
 * Geometry, not type: the triangle is a filled path with rounded keyshape corners, so it keeps
 * the page's drawn, rounded hand instead of borrowing the chrome's Material glyph.
 */
private fun DrawScope.pauseBars(color: Color, box: Float) {
    val u = box
    val bar = u * 0.15f
    val tall = u * 0.40f
    val gap = u * 0.12f
    val top = (size.height - tall) / 2f
    val radius = CornerRadius(bar / 2f)
    val leftX = size.width / 2f - gap / 2f - bar
    val rightX = size.width / 2f + gap / 2f
    drawRoundRect(color, Offset(leftX, top), Size(bar, tall), radius)
    drawRoundRect(color, Offset(rightX, top), Size(bar, tall), radius)
}

private fun DrawScope.playTriangle(color: Color, box: Float) {
    val s = box / 30f
    val cx = size.width / 2f
    val cy = size.height / 2f
    val path = Path().apply {
        moveTo(cx + (11.40f - 15f) * s, cy + (11.50f - 15f) * s)
        quadraticTo(
            cx + (11.40f - 15f) * s,
            cy + (8.90f - 15f) * s,
            cx + (13.63f - 15f) * s,
            cy + (10.23f - 15f) * s,
        )
        lineTo(cx + (19.37f - 15f) * s, cy + (13.67f - 15f) * s)
        quadraticTo(
            cx + (21.60f - 15f) * s,
            cy + (15.00f - 15f) * s,
            cx + (19.37f - 15f) * s,
            cy + (16.33f - 15f) * s,
        )
        lineTo(cx + (13.63f - 15f) * s, cy + (19.77f - 15f) * s)
        quadraticTo(
            cx + (11.40f - 15f) * s,
            cy + (21.10f - 15f) * s,
            cx + (11.40f - 15f) * s,
            cy + (18.50f - 15f) * s,
        )
        close()
    }
    drawPath(path, color)
}
