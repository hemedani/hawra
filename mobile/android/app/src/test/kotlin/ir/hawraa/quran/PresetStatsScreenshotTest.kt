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
import ir.hawraa.quran.domain.preset.PresetMode
import ir.hawraa.quran.domain.preset.PresetStatistics
import ir.hawraa.quran.ui.LocalizedApp
import ir.hawraa.quran.ui.screens.presets.PresetStatsContent
import ir.hawraa.quran.ui.screens.presets.PresetStatsScope
import ir.hawraa.quran.ui.screens.presets.PresetStatsUiState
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
 * Screenshots of the presets' statistics page in both themes and all three shipped locales.
 *
 * The first plate is the page's opening frame (hero); the remaining plates are captured at their
 * own scroll position so every instrument — the recitation ring, the returns, the thirty-juz grid
 * and the preset shares — is a plate a reviewer can actually read, not a strip peeking from the
 * bottom edge.
 *
 * The `scoped-*` plates are the single-preset page opened from a History record ("review"): its
 * hero names the preset and its journey, and its echoes and surah-skyline plates replace the
 * cross-preset share plate. The `manual-*` plates are the same page for a manual preset, whose
 * figures come from its recorded sittings and whose footnote says so.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "fa-rIR-w411dp-h891dp-xxhdpi")
class PresetStatsScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun state(empty: Boolean = false) = PresetStatsUiState(
        isLoading = false,
        stats = if (empty) PresetStatistics.Empty else statsFixturePresetStatistics(),
        surahNamesFa = statsFixtureSurahNamesFa,
        surahNamesEn = statsFixtureSurahNamesEn,
    )

    private fun scopedState(presetId: String, name: String) = PresetStatsUiState(
        isLoading = false,
        stats = statsFixturePresetStatisticsFor(presetId),
        surahNamesFa = statsFixtureSurahNamesFa,
        surahNamesEn = statsFixtureSurahNamesEn,
        scope = PresetStatsScope(presetId, name, PresetMode.AUTOMATIC, archived = false),
    )

    private fun manualState() = PresetStatsUiState(
        isLoading = false,
        stats = statsFixtureManualStatistics(),
        surahNamesFa = statsFixtureSurahNamesFa,
        surahNamesEn = statsFixtureSurahNamesEn,
        scope = PresetStatsScope("hifz", "حفظ صفحه", PresetMode.MANUAL, archived = false),
        derivedFromSittings = true,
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
        scoped: Boolean = false,
        manual: Boolean = false,
    ) {
        composeRule.setContent {
            LocalizedApp(language) {
                HawraaTheme(themeMode = theme) {
                    // Plates below the fold enter when scrolled into view; reduced motion renders
                    // them at rest so the capture is the plate, never a frame of its entrance.
                    CompositionLocalProvider(LocalMotionPreference provides MotionPreference.Reduced) {
                        TestShell(selected = "settings") {
                            PresetStatsContent(
                                state = when {
                                    manual -> manualState()
                                    scoped -> scopedState("review", "مرور")
                                    else -> state(empty = empty)
                                },
                            )
                        }
                    }
                }
            }
        }
        if (scrollToIndex != null) {
            composeRule.onNodeWithTag("preset_stats_screen").performScrollToIndex(scrollToIndex)
        }
        capture(name)
    }

    @Test
    fun stats_top_light_fa() =
        stage(AppLanguage.PERSIAN, ThemeMode.LIGHT, "preset-stats-light-fa.png")

    @Test
    fun stats_top_dark_fa() =
        stage(AppLanguage.PERSIAN, ThemeMode.DARK, "preset-stats-dark-fa.png")

    @Test
    fun stats_top_light_en() =
        stage(AppLanguage.ENGLISH, ThemeMode.LIGHT, "preset-stats-light-en.png")

    @Test
    fun stats_top_dark_en() =
        stage(AppLanguage.ENGLISH, ThemeMode.DARK, "preset-stats-dark-en.png")

    @Test
    fun stats_top_light_ar() =
        stage(AppLanguage.ARABIC, ThemeMode.LIGHT, "preset-stats-light-ar.png")

    @Test
    fun stats_ring_light_fa() =
        stage(AppLanguage.PERSIAN, ThemeMode.LIGHT, "preset-stats-ring-light-fa.png", scrollToIndex = 1)

    @Test
    fun stats_ring_dark_en() =
        stage(AppLanguage.ENGLISH, ThemeMode.DARK, "preset-stats-ring-dark-en.png", scrollToIndex = 1)

    @Test
    fun stats_echo_light_fa() =
        stage(AppLanguage.PERSIAN, ThemeMode.LIGHT, "preset-stats-echo-light-fa.png", scrollToIndex = 2)

    @Test
    fun stats_echo_dark_en() =
        stage(AppLanguage.ENGLISH, ThemeMode.DARK, "preset-stats-echo-dark-en.png", scrollToIndex = 2)

    @Test
    fun stats_juz_light_fa() =
        stage(AppLanguage.PERSIAN, ThemeMode.LIGHT, "preset-stats-juz-light-fa.png", scrollToIndex = 3)

    @Test
    fun stats_juz_dark_en() =
        stage(AppLanguage.ENGLISH, ThemeMode.DARK, "preset-stats-juz-dark-en.png", scrollToIndex = 3)

    @Test
    fun stats_juz_light_ar() =
        stage(AppLanguage.ARABIC, ThemeMode.LIGHT, "preset-stats-juz-light-ar.png", scrollToIndex = 3)

    @Test
    fun stats_presets_light_fa() =
        stage(AppLanguage.PERSIAN, ThemeMode.LIGHT, "preset-stats-presets-light-fa.png", scrollToIndex = 4)

    @Test
    fun stats_presets_dark_en() =
        stage(AppLanguage.ENGLISH, ThemeMode.DARK, "preset-stats-presets-dark-en.png", scrollToIndex = 4)

    @Test
    fun stats_empty_light_fa() =
        stage(AppLanguage.PERSIAN, ThemeMode.LIGHT, "preset-stats-empty-light-fa.png", empty = true)

    @Test
    fun scoped_top_light_fa() =
        stage(AppLanguage.PERSIAN, ThemeMode.LIGHT, "preset-stats-scoped-light-fa.png", scoped = true)

    @Test
    fun scoped_top_dark_en() =
        stage(AppLanguage.ENGLISH, ThemeMode.DARK, "preset-stats-scoped-dark-en.png", scoped = true)

    @Test
    fun scoped_top_light_ar() =
        stage(AppLanguage.ARABIC, ThemeMode.LIGHT, "preset-stats-scoped-light-ar.png", scoped = true)

    @Test
    fun scoped_echoes_light_fa() =
        stage(AppLanguage.PERSIAN, ThemeMode.LIGHT, "preset-stats-scoped-echoes-light-fa.png", scrollToIndex = 2, scoped = true)

    @Test
    fun scoped_echoes_dark_en() =
        stage(AppLanguage.ENGLISH, ThemeMode.DARK, "preset-stats-scoped-echoes-dark-en.png", scrollToIndex = 2, scoped = true)

    @Test
    fun scoped_surahs_light_fa() =
        stage(AppLanguage.PERSIAN, ThemeMode.LIGHT, "preset-stats-scoped-surahs-light-fa.png", scrollToIndex = 4, scoped = true)

    @Test
    fun scoped_surahs_dark_en() =
        stage(AppLanguage.ENGLISH, ThemeMode.DARK, "preset-stats-scoped-surahs-dark-en.png", scrollToIndex = 4, scoped = true)

    @Test
    fun manual_top_light_fa() =
        stage(AppLanguage.PERSIAN, ThemeMode.LIGHT, "preset-stats-manual-light-fa.png", manual = true)

    @Test
    fun manual_top_dark_en() =
        stage(AppLanguage.ENGLISH, ThemeMode.DARK, "preset-stats-manual-dark-en.png", manual = true)

    @Test
    fun manual_echoes_light_fa() =
        stage(AppLanguage.PERSIAN, ThemeMode.LIGHT, "preset-stats-manual-echoes-light-fa.png", scrollToIndex = 2, manual = true)
}
