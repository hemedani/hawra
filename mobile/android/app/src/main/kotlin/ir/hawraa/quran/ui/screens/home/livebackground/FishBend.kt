package ir.hawraa.quran.ui.screens.home.livebackground

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect

/**
 * A tiny AGSL warp that bends the fish perpendicular to its long axis with a travelling sine whose
 * amplitude grows from the head (0) to the tail (~3–4 % of the body). It is a progressive enhancement:
 * API 33+ only, API 29–32 relies on body sway alone, and [LiveSeaGeometry.bendShaderEnabled] drops it
 * if it ever costs frames.
 *
 * The content shader is handed in by `RenderEffect.createRuntimeShaderEffect` under the name
 * `content`; `flip` picks which horizontal end is the tail so the undulation grows the right way.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal class FishBendShader(
    widthPx: Float,
    heightPx: Float,
    amplitudePx: Float,
    cycles: Float,
    tailFlip: Boolean,
) {
    private val shader = RuntimeShader(AGSL).apply {
        setFloatUniform("size", widthPx, heightPx)
        setFloatUniform("ampPx", amplitudePx)
        setFloatUniform("cycles", cycles)
        setFloatUniform("flip", if (tailFlip) 1f else 0f)
        setFloatUniform("phase", 0f)
    }

    val effect: RenderEffect =
        android.graphics.RenderEffect
            .createRuntimeShaderEffect(shader, "content")
            .asComposeRenderEffect()

    fun setPhase(phase: Float) {
        shader.setFloatUniform("phase", phase)
    }

    private companion object {
        /**
         * Sampling is displaced vertically (a common, cheap swim warp) rather than rotating vertices,
         * and the sample is clamped to the bitmap's top and bottom so the tail never reveals an empty
         * band. `along` normalises from the head end to the tail end before the amplitude tapers in.
         */
        const val AGSL = """
            uniform shader content;
            uniform float2 size;
            uniform float ampPx;
            uniform float phase;
            uniform float cycles;
            uniform float flip;

            half4 main(float2 coord) {
                float u = clamp(coord.x / max(size.x, 1.0), 0.0, 1.0);
                float along = mix(u, 1.0 - u, flip);
                float taper = along * along;
                float dy = ampPx * taper * sin(phase + along * cycles * 6.2831853);
                float2 src = float2(coord.x, clamp(coord.y + dy, 0.0, max(size.y - 1.0, 0.0)));
                return content.eval(src);
            }
        """
    }
}

/** Builds the bend shader, or returns null on older APIs / if AGSL compilation fails. */
internal fun createFishBendShader(
    widthPx: Float,
    heightPx: Float,
    amplitudePx: Float,
    cycles: Float,
    tailFlip: Boolean,
): FishBendShader? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
    return runCatching {
        FishBendShader(
            widthPx = widthPx,
            heightPx = heightPx,
            amplitudePx = amplitudePx,
            cycles = cycles,
            tailFlip = tailFlip,
        )
    }.getOrNull()
}
