package ir.hawraa.quran

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import ir.hawraa.quran.domain.AppLanguage
import ir.hawraa.quran.domain.ThemeMode
import ir.hawraa.quran.ui.LocalizedApp
import ir.hawraa.quran.ui.components.AmbientCanvas
import ir.hawraa.quran.ui.screens.onboarding.OnboardingScreen
import ir.hawraa.quran.ui.theme.HawraaTheme
import ir.hawraa.quran.ui.theme.LocalMotionPreference
import ir.hawraa.quran.ui.theme.MotionPreference
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The first-launch tour: every page in the default Persian, the script page in all three
 * languages, the player page in all three languages and dark mode, and the contracts the tour has
 * to keep.
 *
 * The tour is drawn over the ambient canvas with no dock — exactly the frame `HawraaShell` gives
 * it — so a capture is the screen the reader actually sees on first launch. The language pills
 * are the one interactive promise: picking English or Arabic must re-render the *tour* in that
 * language and report the pick upward (the shell persists it as the app language), while the
 * pills themselves stay legible in their own script.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "fa-rIR-w411dp-h891dp-xxhdpi")
class OnboardingScreenshotTest {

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

    private fun stage(
        language: AppLanguage,
        theme: ThemeMode,
        name: String,
        initialPage: Int = 0,
        onDone: () -> Unit = {},
        onLanguage: (AppLanguage) -> Unit = {},
    ) {
        composeRule.setContent {
            LocalizedApp(language) {
                HawraaTheme(themeMode = theme) {
                    CompositionLocalProvider(
                        LocalMotionPreference provides MotionPreference.Reduced,
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            AmbientCanvas()
                            OnboardingScreen(
                                onDone = onDone,
                                onLanguage = onLanguage,
                                initialPage = initialPage,
                            )
                        }
                    }
                }
            }
        }
        capture(name)
    }

    // ---- the seven pages, in the default Persian -------------------------------------------

    @Test
    fun page_one_the_script() = stage(AppLanguage.PERSIAN, ThemeMode.LIGHT, "onboarding-1-script-fa.png")

    @Test
    fun page_two_the_presets() =
        stage(AppLanguage.PERSIAN, ThemeMode.LIGHT, "onboarding-2-presets-fa.png", initialPage = 1)

    @Test
    fun page_three_the_reading_page() =
        stage(AppLanguage.PERSIAN, ThemeMode.LIGHT, "onboarding-3-page-fa.png", initialPage = 2)

    @Test
    fun page_four_quick_move() =
        stage(AppLanguage.PERSIAN, ThemeMode.LIGHT, "onboarding-4-move-fa.png", initialPage = 3)

    @Test
    fun page_five_history() =
        stage(AppLanguage.PERSIAN, ThemeMode.LIGHT, "onboarding-5-history-fa.png", initialPage = 4)

    @Test
    fun page_six_the_player() =
        stage(AppLanguage.PERSIAN, ThemeMode.LIGHT, "onboarding-6-player-fa.png", initialPage = 5)

    @Test
    fun page_seven_settings() =
        stage(AppLanguage.PERSIAN, ThemeMode.LIGHT, "onboarding-7-settings-fa.png", initialPage = 6)

    // ---- the player page in the other languages and themes ---------------------------------

    @Test
    fun the_player_page_in_english() =
        stage(AppLanguage.ENGLISH, ThemeMode.LIGHT, "onboarding-6-player-en.png", initialPage = 5)

    @Test
    fun the_player_page_in_arabic() =
        stage(AppLanguage.ARABIC, ThemeMode.LIGHT, "onboarding-6-player-ar.png", initialPage = 5)

    @Test
    fun the_player_page_in_dark_theme() =
        stage(AppLanguage.PERSIAN, ThemeMode.DARK, "onboarding-6-player-dark-fa.png", initialPage = 5)

    // ---- the language pills ----------------------------------------------------------------

    @Test
    fun the_script_page_in_english() =
        stage(AppLanguage.ENGLISH, ThemeMode.LIGHT, "onboarding-1-script-en.png")

    @Test
    fun the_script_page_in_arabic() =
        stage(AppLanguage.ARABIC, ThemeMode.LIGHT, "onboarding-1-script-ar.png")

    @Test
    fun the_history_page_in_dark_theme() =
        stage(AppLanguage.PERSIAN, ThemeMode.DARK, "onboarding-5-history-dark-fa.png", initialPage = 4)

    @Test
    fun the_language_pills_switch_the_tour_and_report_the_choice() {
        val picked = mutableListOf<AppLanguage>()
        stage(
            language = AppLanguage.PERSIAN,
            theme = ThemeMode.LIGHT,
            name = "onboarding-language-pills.png",
            onLanguage = { picked += it },
        )
        composeRule.onNodeWithText("قلم، اعراب و نشانه‌ها").assertIsDisplayed()

        composeRule.onNodeWithTag("onboarding-lang-en").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Script, diacritics & marks").assertIsDisplayed()

        composeRule.onNodeWithTag("onboarding-lang-ar").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("الحرف والإعراب والعلامات").assertIsDisplayed()

        composeRule.onNodeWithTag("onboarding-lang-fa").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("قلم، اعراب و نشانه‌ها").assertIsDisplayed()

        assertEquals(listOf(AppLanguage.ENGLISH, AppLanguage.ARABIC, AppLanguage.PERSIAN), picked)
    }

    // ---- walking, skipping, finishing ------------------------------------------------------

    @Test
    fun next_walks_the_seven_pages_and_the_last_button_finishes() {
        var done = 0
        stage(
            language = AppLanguage.PERSIAN,
            theme = ThemeMode.LIGHT,
            name = "onboarding-walk.png",
            onDone = { done++ },
        )
        composeRule.onNodeWithText("قلم، اعراب و نشانه‌ها").assertIsDisplayed()

        composeRule.onNodeWithTag("onboarding-next").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("پیش‌تنظیم‌ها و چیدمان").assertIsDisplayed()

        composeRule.onNodeWithTag("onboarding-next").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("صفحه‌ای که با شما همراه است").assertIsDisplayed()

        composeRule.onNodeWithTag("onboarding-next").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("یافتن هر جای قرآن").assertIsDisplayed()

        composeRule.onNodeWithTag("onboarding-next").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("تاریخچهٔ تلاوت شما").assertIsDisplayed()

        composeRule.onNodeWithTag("onboarding-next").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("پخش‌کننده؛ کوچک و تمام‌صفحه").assertIsDisplayed()

        composeRule.onNodeWithTag("onboarding-next").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("همه‌چیز در تنظیمات").assertIsDisplayed()
        composeRule.onNodeWithText("شروع کنید").assertIsDisplayed()

        // Only the last page's button finishes the tour, and it finishes it once.
        assertEquals(0, done)
        composeRule.onNodeWithTag("onboarding-next").performClick()
        composeRule.waitForIdle()
        assertEquals(1, done)
    }

    @Test
    fun skip_finishes_the_tour_from_the_first_page() {
        var done = 0
        stage(
            language = AppLanguage.PERSIAN,
            theme = ThemeMode.LIGHT,
            name = "onboarding-skip.png",
            onDone = { done++ },
        )
        composeRule.onNodeWithTag("onboarding-skip").performClick()
        composeRule.waitForIdle()
        assertEquals(1, done)
    }

    @Test
    fun back_appears_after_the_first_page_and_walks_back() {
        var done = 0
        stage(
            language = AppLanguage.PERSIAN,
            theme = ThemeMode.LIGHT,
            name = "onboarding-back.png",
            initialPage = 2,
            onDone = { done++ },
        )
        composeRule.onNodeWithText("صفحه‌ای که با شما همراه است").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding-back").assertIsDisplayed()

        composeRule.onNodeWithTag("onboarding-back").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("پیش‌تنظیم‌ها و چیدمان").assertIsDisplayed()

        composeRule.onNodeWithTag("onboarding-back").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("قلم، اعراب و نشانه‌ها").assertIsDisplayed()
        assertTrue(
            "the first page has no back",
            composeRule.onAllNodesWithTag("onboarding-back").fetchSemanticsNodes().isEmpty(),
        )
        assertEquals(0, done)
    }
}
