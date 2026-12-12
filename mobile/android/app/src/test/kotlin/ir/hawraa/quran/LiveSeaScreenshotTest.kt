package ir.hawraa.quran

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import ir.hawraa.quran.domain.ThemeMode
import ir.hawraa.quran.ui.screens.home.livebackground.LiveSeaBackground
import ir.hawraa.quran.ui.theme.HawraaTheme
import ir.hawraa.quran.ui.theme.LocalMotionPreference
import ir.hawraa.quran.ui.theme.MotionPreference
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The live sea scene on its own, in both themes. Reduced motion pins the resting frame, so the fish
 * are captured at their home positions and the infinite loop never runs.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "fa-rIR-w411dp-h891dp-xxhdpi")
class LiveSeaScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun capture(name: String) {
        composeRule.waitForIdle()
        val bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, name).outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    private fun stage(theme: ThemeMode, name: String) {
        composeRule.setContent {
            HawraaTheme(themeMode = theme) {
                CompositionLocalProvider(
                    LocalMotionPreference provides MotionPreference.Reduced,
                ) {
                    LiveSeaBackground(Modifier.fillMaxSize())
                }
            }
        }
        capture(name)
    }

    @Test
    fun live_sea_light() = stage(ThemeMode.LIGHT, "live-sea-light.png")

    @Test
    fun live_sea_dark() = stage(ThemeMode.DARK, "live-sea-dark.png")
}
