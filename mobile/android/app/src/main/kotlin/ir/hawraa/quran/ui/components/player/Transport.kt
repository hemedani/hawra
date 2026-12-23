package ir.hawraa.quran.ui.components.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import ir.hawraa.quran.R
import ir.hawraa.quran.core.HapticIntent
import ir.hawraa.quran.core.rememberHaptics
import ir.hawraa.quran.ui.components.BubbleButton
import ir.hawraa.quran.ui.components.ICON_GLYPHS
import ir.hawraa.quran.ui.components.rememberWavePhase
import ir.hawraa.quran.ui.components.wavePath
import ir.hawraa.quran.ui.theme.HawraaDuration
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalHawraaTokens
import ir.hawraa.quran.ui.theme.OceanSwellEasing
import ir.hawraa.quran.ui.theme.useMotionEnabled
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * The transport row (`docs/DESIGN.md` §10.6, D9).
 *
 * Hawraa has no ±30 s skip, no queue and no sleep timer, so the row is prev /
 * play-pause / next. The ±30 bubbles are still expressible — [onRewind] and
 * [onForward] render them only when non-null — but the player passes null.
 * Waiting swaps the play bubble for a pressable [SpinnerRing] through an
 * [AnimatedContent], so the loader fades in rather than appearing in one frame (plan 19 D100).
 */
@Composable
fun TransportControls(
    isPlaying: Boolean,
    waiting: Boolean,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    modifier: Modifier = Modifier,
    onRewind: (() -> Unit)? = null,
    onForward: (() -> Unit)? = null,
) {
    val geometry = LocalHawraaGeometry.current
    val transport = geometry.transport
    val motion = useMotionEnabled()
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BubbleButton(
            icon = ICON_GLYPHS.getValue("previous"),
            contentDescription = stringResource(R.string.recitation_previous_ayah),
            onClick = onPrevious,
            size = transport.secondarySize,
            mirrorInRtl = true,
            modifier = Modifier.testTag("player-prev"),
        )
        if (onRewind != null) {
            BubbleButton(
                icon = ICON_GLYPHS.getValue("replay30"),
                contentDescription = stringResource(R.string.player_back_30),
                onClick = onRewind,
                size = transport.secondarySize,
            )
        }
        // Both children are the same 64 dp footprint, so the centre slot never reflows — the swap
        // is purely the play triangle dissolving into the loader and back (D100).
        AnimatedContent(
            targetState = waiting,
            contentAlignment = Alignment.Center,
            transitionSpec = {
                if (!motion) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    val enter = fadeIn(tween(HawraaDuration.QUICK)) +
                        scaleIn(
                            initialScale = 0.9f,
                            animationSpec = tween(HawraaDuration.QUICK, easing = OceanSwellEasing),
                        )
                    val exit = fadeOut(tween(HawraaDuration.EXIT)) +
                        scaleOut(
                            targetScale = 0.9f,
                            animationSpec = tween(HawraaDuration.EXIT, easing = OceanSwellEasing),
                        )
                    enter togetherWith exit
                }
            },
            label = "transportPlayLoader",
        ) { isLoading ->
            if (isLoading) {
                SpinnerRing(
                    onClick = onToggle,
                    size = transport.playSize,
                    modifier = Modifier.testTag("player-toggle"),
                )
            } else {
                BubbleButton(
                    icon = ICON_GLYPHS.getValue(if (isPlaying) "pause" else "play"),
                    contentDescription = stringResource(
                        if (isPlaying) R.string.recitation_pause else R.string.recitation_play,
                    ),
                    onClick = onToggle,
                    size = transport.playSize,
                    filled = true,
                    modifier = Modifier.testTag("player-toggle"),
                )
            }
        }
        if (onForward != null) {
            BubbleButton(
                icon = ICON_GLYPHS.getValue("forward30"),
                contentDescription = stringResource(R.string.player_forward_30),
                onClick = onForward,
                size = transport.secondarySize,
            )
        }
        BubbleButton(
            icon = ICON_GLYPHS.getValue("next"),
            contentDescription = stringResource(R.string.recitation_next_ayah),
            onClick = onNext,
            size = transport.secondarySize,
            mirrorInRtl = true,
            modifier = Modifier.testTag("player-next"),
        )
    }
}

/**
 * The filled play bubble while a source is being resolved: same accent disc, same press, but a
 * [SwimmerLoader] inside instead of a Material arc (plan 19 D99). The disc and the tap ("stop
 * waiting") are kept so the affordance and the contrast contract survive.
 */
@Composable
fun SpinnerRing(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = LocalHawraaGeometry.current.transport.playSize,
) {
    val tokens = LocalHawraaTokens.current
    val geometry = LocalHawraaGeometry.current
    val haptics = rememberHaptics()
    val label = stringResource(R.string.player_stop_waiting)
    Box(
        modifier = modifier
            .size(maxOf(size, geometry.controls.lg))
            .clip(CircleShape)
            .clickable(role = Role.Button, onClickLabel = label) {
                haptics.trigger(HapticIntent.Tap)
                onClick()
            }
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(tokens.accent),
            contentAlignment = Alignment.Center,
        ) {
            SwimmerLoader(
                ink = tokens.onAccent,
                modifier = Modifier.size(size),
            )
        }
    }
}

/**
 * A glider with a twin wake circling a rippling current — the `WaveSweep` swimmer folded into a
 * circle, knocked out of the accent disc in `ink` (plan 19 D99).
 *
 * The current is a wavy circle (a body of water seen from above, not a clock face); the swimmer
 * rides it with a head, a tail that hugs the curve and a dotted wake falling off behind it, exactly
 * the fish language the scrubber and the page transitions already speak. Under reduced motion the
 * orbit and the wobble hold their static values, so the mark is a still fish on a still ring — a
 * loader that never spins on its own when motion is off.
 */
@Composable
private fun SwimmerLoader(
    ink: Color,
    modifier: Modifier = Modifier,
) {
    val loader = LocalHawraaGeometry.current.loader
    val motion = useMotionEnabled()
    val orbitRad = loader.staticAngleDeg * PI.toFloat() / 180f
    val wobbleRad = loader.staticWobbleDeg * PI.toFloat() / 180f
    val angle: Float
    val wobble: Float
    if (motion) {
        val transition = rememberInfiniteTransition(label = "swimmerLoader")
        val orbit by transition.animateFloat(
            initialValue = 0f,
            targetValue = 2f * PI.toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(loader.orbitMs, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "loaderOrbit",
        )
        val ripple by transition.animateFloat(
            initialValue = 0f,
            targetValue = 2f * PI.toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(loader.wobbleMs, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "loaderWobble",
        )
        angle = orbit
        wobble = ripple
    } else {
        angle = orbitRad
        wobble = wobbleRad
    }
    Canvas(modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val baseR = min(size.width, size.height) * loader.ringRadiusScale
        val amp = loader.ringAmplitude.toPx()
        val crests = loader.ringCrests.toFloat()

        fun ringRadius(theta: Float): Float = baseR + amp * sin(crests * theta + wobble)
        fun ringPoint(theta: Float): Offset {
            val r = ringRadius(theta)
            return Offset(cx + r * cos(theta), cy + r * sin(theta))
        }

        // The current: a wavy circle, so the water is visibly moving even where the fish is not.
        val ring = Path()
        val steps = 96
        for (i in 0..steps) {
            val theta = (i.toFloat() / steps) * 2f * PI.toFloat()
            val p = ringPoint(theta)
            if (i == 0) ring.moveTo(p.x, p.y) else ring.lineTo(p.x, p.y)
        }
        ring.close()
        drawPath(
            path = ring,
            color = ink.copy(alpha = loader.ringAlpha),
            style = Stroke(width = loader.ringStroke.toPx(), cap = StrokeCap.Round),
        )

        val head = ringPoint(angle)

        // The wake trails behind the head along the ring, thinning and fading into the current.
        val wakeArcRad = loader.wakeArcDeg * PI.toFloat() / 180f
        val wakeDotPx = loader.wakeDot.toPx()
        for (i in 1..loader.wakeDots) {
            val frac = i.toFloat() / loader.wakeDots.toFloat()
            val p = ringPoint(angle - wakeArcRad * frac)
            drawCircle(
                color = ink.copy(alpha = loader.wakeAlpha * (1f - frac)),
                radius = wakeDotPx * (1f - 0.55f * frac),
                center = p,
            )
        }

        // The tail hugs the curve behind the head; the halo is the soft light around the body.
        val tailArcRad = loader.tailLength.toPx() / baseR
        val tail = ringPoint(angle - tailArcRad)
        drawLine(
            color = ink.copy(alpha = 0.72f),
            start = tail,
            end = head,
            strokeWidth = loader.tailStroke.toPx(),
            cap = StrokeCap.Round,
        )
        drawCircle(
            color = ink.copy(alpha = loader.haloAlpha),
            radius = loader.haloRadius.toPx(),
            center = head,
        )
        drawCircle(
            color = ink,
            radius = loader.headRadius.toPx(),
            center = head,
        )
    }
}

/**
 * The line under the transport. Hawraa has no Pejvak `PlaybackPhase`, so it takes the
 * two facts the player actually has: whether it is waiting and an optional error.
 */
@Composable
fun PlaybackStatusLine(
    waiting: Boolean,
    error: String?,
    modifier: Modifier = Modifier,
    waitingSince: Long? = null,
) {
    if (!waiting && error == null) return
    val tokens = LocalHawraaTokens.current
    val transport = LocalHawraaGeometry.current.transport
    val start = waitingSince ?: remember(waiting) {
        if (waiting) System.currentTimeMillis() else null
    }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(waiting, start) {
        while (waiting) {
            now = System.currentTimeMillis()
            delay(HawraaDuration.PLAYBACK_TICK.toLong())
        }
    }
    val waitedLong = waiting && start != null && now - start > transport.statusLongWaitMs
    val color = if (error != null) tokens.danger else tokens.textSecondary
    val label = when {
        error != null -> error.ifBlank { stringResource(R.string.player_failed) }
        waitedLong -> stringResource(R.string.player_connecting_long)
        else -> stringResource(R.string.player_connecting)
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (waiting && error == null) {
            // A swaying wave, not a Material arc, so the player speaks one water language (D101).
            WaveStatusMark(
                color = color,
                size = transport.statusSpinnerSize,
                stroke = transport.statusSpinnerStroke,
            )
            Spacer(Modifier.width(transport.statusSpacing))
        }
        Text(label, style = MaterialTheme.typography.bodySmall, color = color)
    }
}

/** The status line's waiting mark: a short wave drawn with the shared [wavePath] primitive. */
@Composable
private fun WaveStatusMark(
    color: Color,
    size: Dp,
    stroke: Dp,
    modifier: Modifier = Modifier,
) {
    val phase = rememberWavePhase()
    Canvas(modifier.size(size)) {
        val mid = this.size.height / 2f
        val amplitude = this.size.height * 0.26f
        val wavelength = this.size.width * 0.62f
        drawPath(
            path = wavePath(
                from = 0f,
                to = this.size.width,
                cy = mid,
                amplitude = amplitude,
                wavelength = wavelength,
                phase = phase,
                taper = this.size.width * 0.2f,
                variation = 0.25f,
            ),
            color = color,
            style = Stroke(width = stroke.toPx(), cap = StrokeCap.Round),
        )
    }
}
