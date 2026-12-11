package ir.hawraa.quran

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import ir.hawraa.quran.domain.AppLanguage
import ir.hawraa.quran.domain.ThemeMode
import ir.hawraa.quran.ui.LocalizedApp
import ir.hawraa.quran.ui.screens.guide.GuideContentScreen
import ir.hawraa.quran.ui.screens.guide.GuideTopic
import ir.hawraa.quran.ui.theme.HawraaTheme
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Visual gate for the guide.
 *
 * The guide has no language switcher of its own any more: it reads the app locale, so every
 * capture here sets [AppLanguage] and lets the screen derive its copy. That is the whole point of
 * the change — one language for the app, one language for the guide, never two controls that can
 * disagree.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class GuideScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun stage(
        appLanguage: AppLanguage,
        topic: GuideTopic?,
        name: String,
        scrollTo: String? = null,
    ) {
        composeRule.setContent {
            LocalizedApp(appLanguage) {
                HawraaTheme(themeMode = ThemeMode.LIGHT) {
                    TestShell(selected = "settings") {
                        GuideContentScreen(
                            topic = topic,
                            onTopic = {},
                            onTopics = {},
                            onBack = {},
                        )
                    }
                }
            }
        }
        if (scrollTo != null) {
            composeRule.onNodeWithTag(scrollTo).performScrollTo()
        }
        composeRule.waitForIdle()
        val bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, name).outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test
    fun guide_topics_fa() = stage(AppLanguage.PERSIAN, null, "guide-topics-fa.png")

    @Test
    fun guide_topics_en() = stage(AppLanguage.ENGLISH, null, "guide-topics-en.png")

    @Test
    fun guide_topics_ar() = stage(AppLanguage.ARABIC, null, "guide-topics-ar.png")

    @Test
    fun guide_symbols_fa() = stage(
        AppLanguage.PERSIAN,
        GuideTopic.SYMBOLS,
        "guide-symbols-fa.png",
    )

    @Test
    fun guide_symbols_en() = stage(
        AppLanguage.ENGLISH,
        GuideTopic.SYMBOLS,
        "guide-symbols-en.png",
    )

    @Test
    fun guide_symbols_ar() = stage(
        AppLanguage.ARABIC,
        GuideTopic.SYMBOLS,
        "guide-symbols-ar.png",
    )

    @Test
    fun guide_prohibited_stop_example() = stage(
        AppLanguage.ENGLISH,
        GuideTopic.SYMBOLS,
        "guide-prohibited-stop.png",
        scrollTo = "guide-symbol-lam-alef",
    )

    /** The vowel cards carry a real explanation now, not a copy of the name. */
    @Test
    fun guide_vowel_cards_fa() = stage(
        AppLanguage.PERSIAN,
        GuideTopic.SYMBOLS,
        "guide-vowels-fa.png",
        scrollTo = "guide-symbol-fatha",
    )

    @Test
    fun guide_coming_soon_en() = stage(
        AppLanguage.ENGLISH,
        GuideTopic.RECITATION,
        "guide-coming-soon-en.png",
    )
}
