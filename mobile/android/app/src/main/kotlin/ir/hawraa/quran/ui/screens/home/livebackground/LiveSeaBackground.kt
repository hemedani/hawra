package ir.hawraa.quran.ui.screens.home.livebackground

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import ir.hawraa.quran.R
import ir.hawraa.quran.ui.theme.LiveSeaGeometry
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalHawraaTokens
import ir.hawraa.quran.ui.theme.useMotionEnabled
import androidx.compose.material3.MaterialTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The calm deep-sea scene behind **Home only** (plan 23).
 *
 * Layers, back to front: the plate, the far fish (D, E, A), the mid fish (B), the near fish (C), and
 * a theme scrim. Each layer moves independently under a very slow gyroscope parallax, so the tank
 * feels deep without the scene ever competing with the text on top.
 *
 * Everything that changes per frame is read **inside `graphicsLayer`/`draw` lambdas**, never in
 * composition, and one frame loop drives all of them. The sensor and the loop are torn down the
 * moment the screen leaves RESUMED, or when avoid-the-motion settings ask for a still scene.
 */
@Composable
fun LiveSeaBackground(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    if (!enabled) return

    val geometry = LocalHawraaGeometry.current.liveSea
    val tokens = LocalHawraaTokens.current
    val context = LocalContext.current
    val motionEnabled = useMotionEnabled()
    val lifecycleOwner = LocalLifecycleOwner.current

    var resumed by remember { mutableStateOf(false) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> resumed = true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> resumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        resumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val powerSave = rememberPowerSaveMode(resumed)
    // Still scene: reduced motion, battery saver, or simply not on screen. The fish then sit at their
    // home positions and no sensor is registered.
    val animate = resumed && motionEnabled && !powerSave

    val tilt = rememberTiltParallax(active = animate)

    val timeSeconds = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(animate) {
        if (!animate) return@LaunchedEffect
        var originNanos = 0L
        withInfiniteAnimationFrameNanos { frame ->
            if (originNanos == 0L) originNanos = frame
            timeSeconds.floatValue = (frame - originNanos) / 1_000_000_000f
        }
    }

    val plate = ImageBitmap.imageResource(R.drawable.home_bg_plate)

    // The scene is pure decoration positioned in physical screen pixels, so its sized children must
    // anchor top-left in *every* locale. `Alignment.TopStart` anchors to the right edge under
    // Persian/Arabic (RTL), and a left-based translation would then land on top of it — so the scene
    // subtree is pinned LTR. This is a layout fix, not a parallax mirror.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(modifier = modifier.fillMaxSize()) {
            val density = LocalDensity.current
            val screenWidth = with(density) { maxWidth.toPx() }
            val screenHeight = with(density) { maxHeight.toPx() }
            val plateRect = remember(screenWidth, screenHeight, geometry.overscan) {
                fitPlate(screenWidth, screenHeight, geometry.overscan)
            }

            PlateLayer(
                image = plate,
                rect = plateRect,
                tilt = tilt,
                animate = animate,
                geometry = geometry,
                density = density,
            )

            FISH_SPECS.forEach { spec ->
                FishLayer(
                    spec = spec,
                    image = ImageBitmap.imageResource(spec.drawable),
                    rect = plateRect,
                    screenWidth = screenWidth,
                    screenHeight = screenHeight,
                    timeSeconds = timeSeconds,
                    tilt = tilt,
                    animate = animate,
                    geometry = geometry,
                )
            }

            val scrimColor = MaterialTheme.colorScheme.background
            Canvas(Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to scrimColor.copy(alpha = geometry.scrimTop),
                        geometry.scrimMidStop to scrimColor.copy(alpha = geometry.scrimMid),
                        1f to scrimColor.copy(alpha = geometry.scrimBottom),
                    ),
                )
            }
        }
    }
}

/**
 * The plate: cover-fitted, overscanned, centred, and translated a little *opposite* the tilt so it
 * reads as the far wall of the tank. Its overscan guarantees the translation can never show an edge.
 */
@Composable
private fun PlateLayer(
    image: ImageBitmap,
    rect: PlateRect,
    tilt: TiltParallax,
    animate: Boolean,
    geometry: LiveSeaGeometry,
    density: androidx.compose.ui.unit.Density,
) {
    val amplitudePx = with(density) { geometry.plateParallaxDp.dp.toPx() }
    Canvas(Modifier.fillMaxSize()) {
        val dx = if (animate) -tilt.x.floatValue * amplitudePx else 0f
        val dy = if (animate) -tilt.y.floatValue * amplitudePx * geometry.pitchScale else 0f
        drawImage(
            image = image,
            dstOffset = IntOffset(
                (rect.left + dx).roundToInt(),
                (rect.top + dy).roundToInt(),
            ),
            dstSize = IntSize(rect.width.roundToInt(), rect.height.roundToInt()),
            filterQuality = FilterQuality.Medium,
        )
    }
}

/**
 * One fish. Its layout position is the home position from the manifest; every frame adds the drift,
 * wander, bob, sway and parallax as layer-only transforms. Reading [timeSeconds] and [tilt] inside
 * the layer block means the scene redraws without ever recomposing.
 */
@Composable
private fun FishLayer(
    spec: FishSpec,
    image: ImageBitmap,
    rect: PlateRect,
    screenWidth: Float,
    screenHeight: Float,
    timeSeconds: androidx.compose.runtime.MutableFloatState,
    tilt: TiltParallax,
    animate: Boolean,
    geometry: LiveSeaGeometry,
) {
    val widthPx = spec.widthFraction * rect.width
    if (widthPx <= 0f || image.width <= 0 || image.height <= 0) return
    val heightPx = widthPx * (image.height.toFloat() / image.width.toFloat())

    val homeLeft = rect.x(spec.homeX)
    val homeTop = rect.y(spec.homeY)
    val driftAmplitudePx = spec.driftAmplitude * screenWidth
    val wanderAmplitudePx = driftAmplitudePx * WANDER_RATIO
    val bobPx = spec.bobFraction * screenHeight

    val density = LocalDensity.current
    val parallaxPx = with(density) { spec.parallaxDp.dp.toPx() }

    val heading = spec.headingDeg * (PI / 180.0).toFloat()
    val alongX = cos(heading)
    val alongY = sin(heading)
    val perpX = -alongY
    val perpY = alongX
    val twoPi = (2.0 * PI).toFloat()

    val bendAmplitudePx = maxOf(widthPx, heightPx) * geometry.bendAmplitude
    val bend = remember(widthPx, heightPx, spec.tailFlip, geometry.bendShaderEnabled, animate) {
        if (geometry.bendShaderEnabled && animate) {
            createFishBendShader(
                widthPx = widthPx,
                heightPx = heightPx,
                amplitudePx = bendAmplitudePx,
                cycles = geometry.bendCycles,
                tailFlip = spec.tailFlip,
            )
        } else {
            null
        }
    }

    val widthDp = with(density) { widthPx.toDp() }
    val heightDp = with(density) { heightPx.toDp() }

    Image(
        bitmap = image,
        contentDescription = null,
        contentScale = ContentScale.FillBounds,
        alpha = spec.alpha,
        modifier = Modifier
            .size(widthDp, heightDp)
            .graphicsLayer {
                transformOrigin = TransformOrigin.Center
                if (animate) {
                    val t = timeSeconds.floatValue
                    val along = driftAmplitudePx * sin(twoPi * t / spec.driftPeriod + spec.driftPhase)
                    val wander = wanderAmplitudePx * sin(twoPi * t / spec.wanderPeriod + spec.wanderPhase)
                    val bob = bobPx * sin(twoPi * t / spec.bobPeriod + spec.bobPhase)
                    translationX = homeLeft + along * alongX + wander * perpX -
                        tilt.x.floatValue * parallaxPx
                    translationY = homeTop + along * alongY + wander * perpY + bob -
                        tilt.y.floatValue * parallaxPx * geometry.pitchScale
                    rotationZ = spec.swayDeg * sin(twoPi * spec.swayHz * t + spec.swayPhase)
                    if (bend != null) {
                        bend.setPhase(twoPi * geometry.bendFlutterHz * t + spec.driftPhase)
                        renderEffect = bend.effect
                    }
                } else {
                    translationX = homeLeft
                    translationY = homeTop
                    rotationZ = 0f
                }
            },
    )
}

/**
 * Battery saver, tracked live via [PowerManager.ACTION_POWER_SAVE_MODE_CHANGED] rather than sampled
 * once, so a reader who turns it on mid-session gets the still scene immediately. Registered only
 * while [resumed]; the receiver is removed on dispose.
 */
@Composable
private fun rememberPowerSaveMode(resumed: Boolean): Boolean {
    val context = LocalContext.current
    var powerSave by remember { mutableStateOf(false) }
    DisposableEffect(resumed, context) {
        if (!resumed) {
            powerSave = false
            return@DisposableEffect onDispose { }
        }
        val manager = context.getSystemService(PowerManager::class.java)
        val query = { runCatching { manager?.isPowerSaveMode == true }.getOrDefault(false) }
        powerSave = query()
        if (manager == null) return@DisposableEffect onDispose { }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                powerSave = query()
            }
        }
        context.registerReceiver(
            receiver,
            IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
        )
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }
    return powerSave
}

@androidx.compose.ui.tooling.preview.Preview(name = "Live sea — light", showBackground = true)
@Composable
private fun LiveSeaBackgroundLightPreview() {
    ir.hawraa.quran.ui.theme.HawraaTheme(themeMode = ir.hawraa.quran.domain.ThemeMode.LIGHT) {
        LiveSeaBackground(Modifier.fillMaxSize())
    }
}

@androidx.compose.ui.tooling.preview.Preview(name = "Live sea — dark", showBackground = true)
@Composable
private fun LiveSeaBackgroundDarkPreview() {
    ir.hawraa.quran.ui.theme.HawraaTheme(themeMode = ir.hawraa.quran.domain.ThemeMode.DARK) {
        LiveSeaBackground(Modifier.fillMaxSize())
    }
}
