package ir.hawraa.quran

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import ir.hawraa.quran.domain.AppLanguage
import ir.hawraa.quran.domain.ThemeMode
import ir.hawraa.quran.ui.LocalizedApp
import ir.hawraa.quran.ui.screens.glossary.GlossaryScreen
import ir.hawraa.quran.ui.theme.HawraaTheme
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Visual gate for the glossary's destination.
 *
 * The page is deliberately empty, so what these captures protect is not content but the **promise**:
 * a frosted card that says «به‌زودی» in the reader's own language, under a header that names the
 * page, with the dock still lit on Home (this is a push off the front door, not a fifth peer).
 * Arabic and English are captured for the reason every screen is: `values/` is Persian, so a missing
 * `values-ar` key would render Persian inside an Arabic page and only a picture would show it.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class GlossaryScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun stage(
        appLanguage: AppLanguage,
        themeMode: ThemeMode,
        name: String,
    ) {
        composeRule.setContent {
            LocalizedApp(appLanguage) {
                HawraaTheme(themeMode = themeMode) {
                    TestShell(selected = "home") {
                        GlossaryScreen(onBack = {})
                    }
                }
            }
        }
        composeRule.waitForIdle()
        val bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, name).outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test
    fun glossary_light_fa() = stage(AppLanguage.PERSIAN, ThemeMode.LIGHT, "glossary-light-fa.png")

    @Test
    fun glossary_light_en() = stage(AppLanguage.ENGLISH, ThemeMode.LIGHT, "glossary-light-en.png")

    @Test
    fun glossary_light_ar() = stage(AppLanguage.ARABIC, ThemeMode.LIGHT, "glossary-light-ar.png")

    @Test
    fun glossary_dark_fa() = stage(AppLanguage.PERSIAN, ThemeMode.DARK, "glossary-dark-fa.png")
}
