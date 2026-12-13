package ir.hawraa.quran

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import ir.hawraa.quran.data.quran.QuranContentRepository
import ir.hawraa.quran.domain.AppLanguage
import ir.hawraa.quran.domain.ThemeMode
import ir.hawraa.quran.domain.preset.BuiltInPresets
import ir.hawraa.quran.ui.LocalizedApp
import ir.hawraa.quran.ui.screens.home.HomeContent
import ir.hawraa.quran.ui.screens.home.HomeUiState
import ir.hawraa.quran.ui.screens.home.HomeVerse
import ir.hawraa.quran.ui.screens.home.PresetSection
import ir.hawraa.quran.ui.screens.home.RecentReading
import ir.hawraa.quran.ui.theme.HawraaTheme
import ir.hawraa.quran.ui.theme.LocalMotionPreference
import ir.hawraa.quran.ui.theme.MotionPreference
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Home in both themes and both locales: with a page of history behind each pattern, and on a fresh
 * install where every card falls back to the basmala.
 *
 * The readings carry `row = null` on purpose — the row's layout does not depend on the sitting
 * behind it, and the sheet that does is not part of a screenshot of the page.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "fa-rIR-w411dp-h891dp-xxhdpi")
class HomeScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val content by lazy {
        val context = ApplicationProvider.getApplicationContext<Context>()
        runBlocking { QuranContentRepository(context).content() }
    }

    /** A real verse of the book, as the ViewModel would resolve it. */
    private fun verse(pageIndex: Int, ayahIndex: Int = 0): HomeVerse {
        val page = content.pages[pageIndex]
        val verse = page.verses[ayahIndex.coerceAtMost(page.verses.size - 1)]
        return HomeVerse(
            surah = verse.surah,
            ayah = verse.ayah,
            surahNameFa = content.surahs[verse.surah]?.nameFa.orEmpty(),
            surahNameEn = content.surahs[verse.surah]?.nameEn.orEmpty(),
            page = page.page,
            pageIndex = pageIndex,
            textUthmani = verse.textUthmani,
        )
    }

    /** Three patterns, two of them with two readings and one just started. */
    private fun sectionsWithHistory(): List<PresetSection> = listOf(
        PresetSection(
            preset = BuiltInPresets.dual,
            readings = listOf(
                RecentReading("a", verse(2), 2_000L, row = null),
                RecentReading("b", verse(41), 1_000L, row = null),
            ),
        ),
        PresetSection(
            preset = BuiltInPresets.manual,
            readings = listOf(RecentReading("c", verse(120), 900L, row = null)),
        ),
        PresetSection(
            preset = BuiltInPresets.single,
            readings = listOf(RecentReading("d", verse(300), 800L, row = null)),
        ),
    )

    /** A fresh install: every pattern shows the basmala. */
    private fun sectionsFirstRun(): List<PresetSection> =
        listOf(BuiltInPresets.dual, BuiltInPresets.manual, BuiltInPresets.single).map { preset ->
            PresetSection(
                preset = preset,
                readings = listOf(
                    RecentReading("first-verse:${preset.clientId}", verse(0), 0L, row = null),
                ),
            )
        }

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
        state: HomeUiState,
        name: String,
    ) {
        composeRule.setContent {
            LocalizedApp(language) {
                HawraaTheme(themeMode = theme) {
                    // The sea scene animates forever; the screenshot only needs its resting frame, so
                    // reduced motion keeps the capture deterministic (and the frame loop off).
                    CompositionLocalProvider(
                        LocalMotionPreference provides MotionPreference.Reduced,
                    ) {
                        TestShell(selected = "home") {
                            HomeContent(state = state)
                        }
                    }
                }
            }
        }
        capture(name)
    }

    @Test
    fun home_light_with_history_fa() = stage(
        language = AppLanguage.PERSIAN,
        theme = ThemeMode.LIGHT,
        state = HomeUiState(
            isLoading = false,
            sections = sectionsWithHistory(),
            daily = verse(50, 2),
        ),
        name = "home-light-fa.png",
    )

    @Test
    fun home_light_with_history_en() = stage(
        language = AppLanguage.ENGLISH,
        theme = ThemeMode.LIGHT,
        state = HomeUiState(
            isLoading = false,
            sections = sectionsWithHistory(),
            daily = verse(50, 2),
        ),
        name = "home-light-en.png",
    )

    @Test
    fun home_dark_first_run_fa() = stage(
        language = AppLanguage.PERSIAN,
        theme = ThemeMode.DARK,
        state = HomeUiState(
            isLoading = false,
            sections = sectionsFirstRun(),
            daily = verse(0),
        ),
        name = "home-dark-fa.png",
    )

    @Test
    fun home_dark_first_run_en() = stage(
        language = AppLanguage.ENGLISH,
        theme = ThemeMode.DARK,
        state = HomeUiState(
            isLoading = false,
            sections = sectionsFirstRun(),
            daily = verse(0),
        ),
        name = "home-dark-en.png",
    )

    /** The capture the in-app guide shows on an Arabic phone. */
    @Test
    fun home_light_with_history_ar() = stage(
        language = AppLanguage.ARABIC,
        theme = ThemeMode.LIGHT,
        state = HomeUiState(
            isLoading = false,
            sections = sectionsWithHistory(),
            daily = verse(50, 2),
        ),
        name = "home-light-ar.png",
    )

    /**
     * The whole page on one tall capture: the header, the guide, the mark, the «ادامه» rule, three
     * pattern cards, the daily verse and the glossary all at once, so the gate can see the
     * composition rather than the top of it.
     */
    @Test
    @Config(qualifiers = "fa-rIR-w411dp-h1640dp-xxhdpi")
    fun home_whole_page_fa() = stage(
        language = AppLanguage.PERSIAN,
        theme = ThemeMode.DARK,
        state = HomeUiState(
            isLoading = false,
            sections = sectionsWithHistory(),
            daily = verse(50, 2),
        ),
        name = "home-page-fa.png",
    )
}
