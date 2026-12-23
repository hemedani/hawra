package ir.hawraa.quran

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToIndex
import ir.hawraa.quran.domain.AppLanguage
import ir.hawraa.quran.domain.ThemeMode
import ir.hawraa.quran.domain.activity.ReadingVoyage
import ir.hawraa.quran.domain.activity.ReadingVoyageCalculator
import ir.hawraa.quran.ui.LocalizedApp
import ir.hawraa.quran.ui.screens.history.HistoryStatsContent
import ir.hawraa.quran.ui.screens.history.HistoryStatsUiState
import ir.hawraa.quran.ui.theme.HawraaTheme
import ir.hawraa.quran.ui.theme.LocalMotionPreference
import ir.hawraa.quran.ui.theme.MotionPreference
import java.io.File
import java.time.LocalDate
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Screenshots of the Voyage page in both themes and all three shipped locales.
 *
 * The first plate is the page's opening frame (hero + tide); the remaining plates are captured at
 * their own scroll position so every instrument is a plate a reviewer can actually read, not a
 * strip peeking from the bottom edge.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "fa-rIR-w411dp-h891dp-xxhdpi")
class HistoryStatsScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val today = LocalDate.now()

    private fun state(empty: Boolean = false) = HistoryStatsUiState(
        isLoading = false,
        voyage = if (empty) {
            ReadingVoyage.Empty
        } else {
            ReadingVoyageCalculator.of(statsFixtureSittings(today), today)
        },
        surahNamesFa = statsFixtureSurahNamesFa,
        surahNamesEn = statsFixtureSurahNamesEn,
        today = today,
    )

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
        scrollToIndex: Int? = null,
        empty: Boolean = false,
    ) {
        composeRule.setContent {
            LocalizedApp(language) {
                HawraaTheme(themeMode = theme) {
                    // Plates below the fold enter when scrolled into view; reduced motion renders
                    // them at rest so the capture is the plate, never a frame of its entrance.
                    CompositionLocalProvider(LocalMotionPreference provides MotionPreference.Reduced) {
                        TestShell(selected = "history") {
                            HistoryStatsContent(state = state(empty = empty))
                        }
                    }
                }
            }
        }
        if (scrollToIndex != null) {
            composeRule.onNodeWithTag("history_stats_screen").performScrollToIndex(scrollToIndex)
        }
        capture(name)
    }

    @Test
    fun stats_top_light_fa() =
        stage(AppLanguage.PERSIAN, ThemeMode.LIGHT, "stats-light-fa.png")

    @Test
    fun stats_top_dark_fa() =
        stage(AppLanguage.PERSIAN, ThemeMode.DARK, "stats-dark-fa.png")

    @Test
    fun stats_top_light_en() =
        stage(AppLanguage.ENGLISH, ThemeMode.LIGHT, "stats-light-en.png")

    @Test
    fun stats_top_dark_en() =
        stage(AppLanguage.ENGLISH, ThemeMode.DARK, "stats-dark-en.png")

    @Test
    fun stats_top_light_ar() =
        stage(AppLanguage.ARABIC, ThemeMode.LIGHT, "stats-light-ar.png")

    @Test
    fun stats_ring_light_fa() =
        stage(AppLanguage.PERSIAN, ThemeMode.LIGHT, "stats-ring-light-fa.png", scrollToIndex = 2)

    @Test
    fun stats_ring_dark_en() =
        stage(AppLanguage.ENGLISH, ThemeMode.DARK, "stats-ring-dark-en.png", scrollToIndex = 2)

    @Test
    fun stats_clock_light_fa() =
        stage(AppLanguage.PERSIAN, ThemeMode.LIGHT, "stats-clock-light-fa.png", scrollToIndex = 3)

    @Test
    fun stats_clock_dark_en() =
        stage(AppLanguage.ENGLISH, ThemeMode.DARK, "stats-clock-dark-en.png", scrollToIndex = 3)

    @Test
    fun stats_strand_light_fa() =
        stage(AppLanguage.PERSIAN, ThemeMode.LIGHT, "stats-strand-light-fa.png", scrollToIndex = 4)

    @Test
    fun stats_strand_dark_en() =
        stage(AppLanguage.ENGLISH, ThemeMode.DARK, "stats-strand-dark-en.png", scrollToIndex = 4)

    @Test
    fun stats_rivers_light_fa() =
        stage(AppLanguage.PERSIAN, ThemeMode.LIGHT, "stats-rivers-light-fa.png", scrollToIndex = 5)

    @Test
    fun stats_rivers_dark_en() =
        stage(AppLanguage.ENGLISH, ThemeMode.DARK, "stats-rivers-dark-en.png", scrollToIndex = 5)

    @Test
    fun stats_empty_light_fa() =
        stage(AppLanguage.PERSIAN, ThemeMode.LIGHT, "stats-empty-light-fa.png", empty = true)
}
