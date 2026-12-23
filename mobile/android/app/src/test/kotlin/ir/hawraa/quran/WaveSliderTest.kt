package ir.hawraa.quran

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import ir.hawraa.quran.domain.ThemeMode
import ir.hawraa.quran.ui.components.WaveSlider
import ir.hawraa.quran.ui.theme.HawraaTheme
import ir.hawraa.quran.ui.theme.LocalMotionPreference
import ir.hawraa.quran.ui.theme.MotionPreference
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The wave slider's gesture contract: a tap sets the value, a horizontal drag tracks the finger,
 * the value can return to where it started, and a vertical drag is left to the scrolling body.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "fa-rIR-w411dp-h891dp-xxhdpi")
class WaveSliderTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val changes = mutableListOf<Float>()
    private var finished = 0

    private fun setSlider(initial: Float) {
        composeRule.setContent {
            HawraaTheme(themeMode = ThemeMode.LIGHT) {
                var value by remember { mutableStateOf(initial) }
                CompositionLocalProvider(
                    LocalMotionPreference provides MotionPreference.Reduced,
                ) {
                    Box(Modifier.fillMaxSize().padding(24.dp)) {
                        WaveSlider(
                            value = value,
                            onValueChange = {
                                value = it
                                changes += it
                            },
                            range = 0f..100f,
                            contentDescription = "level",
                            onValueChangeFinished = { finished++ },
                        )
                    }
                }
            }
        }
    }

    private fun thumbX(width: Float): Float {
        val inset = with(composeRule.density) { 5.dp.toPx() }
        return inset + (width - inset * 2f) * 0.5f
    }

    @Test
    fun tap_sets_the_value_at_the_touched_point() {
        setSlider(50f)
        val node = composeRule.onNodeWithContentDescription("level")
        node.performTouchInput {
            click(Offset(width * 0.2f, centerY))
        }
        composeRule.waitForIdle()
        assertTrue(changes.isNotEmpty())
        assertTrue("tap at 20% should land near 20, was ${changes.last()}", abs(changes.last() - 20f) < 6f)
        assertEquals(0, finished)
    }

    @Test
    fun drag_away_and_back_can_return_to_the_starting_value() {
        setSlider(50f)
        val node = composeRule.onNodeWithContentDescription("level")
        node.performTouchInput {
            down(Offset(thumbX(width.toFloat()), centerY))
            moveTo(Offset(width * 0.9f, centerY))
            moveTo(Offset(width * 0.1f, centerY))
            moveTo(Offset(thumbX(width.toFloat()), centerY))
            up()
        }
        composeRule.waitForIdle()

        assertTrue("the drag must emit while moving", changes.size >= 3)
        assertTrue("the drag must reach the right end", changes.any { it > 80f })
        assertTrue("the drag must reach the left end", changes.any { it < 20f })
        assertTrue(
            "the value must be able to return to the starting 50, was ${changes.last()}",
            abs(changes.last() - 50f) < 1f,
        )
        assertEquals(1, finished)
    }

    @Test
    fun vertical_drag_leaves_the_value_alone() {
        setSlider(50f)
        val node = composeRule.onNodeWithContentDescription("level")
        node.performTouchInput {
            down(Offset(width * 0.5f, centerY))
            moveTo(Offset(width * 0.5f, centerY + 120f))
            up()
        }
        composeRule.waitForIdle()
        assertTrue("a vertical swipe must not change the slider", changes.isEmpty())
    }
}
