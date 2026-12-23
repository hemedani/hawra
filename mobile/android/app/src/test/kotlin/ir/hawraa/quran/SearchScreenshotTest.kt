package ir.hawraa.quran

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import ir.hawraa.quran.data.search.RecentSearch
import ir.hawraa.quran.data.search.SavedSearch
import ir.hawraa.quran.domain.AppLanguage
import ir.hawraa.quran.domain.ThemeMode
import ir.hawraa.quran.domain.search.SearchError
import ir.hawraa.quran.domain.search.SearchMode
import ir.hawraa.quran.domain.search.SearchOptions
import ir.hawraa.quran.domain.search.SearchParseException
import ir.hawraa.quran.domain.search.SearchScope
import ir.hawraa.quran.domain.search.SearchSort
import ir.hawraa.quran.ui.LocalizedApp
import ir.hawraa.quran.ui.components.GlassSheetSurface
import ir.hawraa.quran.ui.screens.search.SearchContent
import ir.hawraa.quran.ui.screens.search.SearchHelpContent
import ir.hawraa.quran.ui.screens.search.SearchStatus
import ir.hawraa.quran.ui.screens.search.SearchUiState
import ir.hawraa.quran.ui.theme.HawraaTheme
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalHawraaTokens
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Visual gate for the search screen (plan 29): initial (examples, history, saved), results with
 * highlighted Uthmani text, a translation-scoped result, the no-result suggestions, a typed error,
 * in Persian, English and Arabic, light and dark.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class SearchScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun capture(
        appLanguage: AppLanguage,
        themeMode: ThemeMode,
        name: String,
        state: SearchUiState,
    ) {
        composeRule.setContent {
            LocalizedApp(appLanguage) {
                HawraaTheme(themeMode = themeMode) {
                    TestShell(selected = "home") {
                        SearchContent(state = state, autoFocus = false)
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

    private fun resultsState(
        query: String,
        mode: SearchMode = SearchMode.SIMPLE,
        options: SearchOptions = SearchOptions(limit = 2),
    ): SearchUiState {
        val results = SearchTestCorpus.engine.search(query, mode, options)
        return SearchUiState(
            query = query,
            mode = mode,
            profile = options.profile,
            scope = options.scope,
            sort = options.sort,
            status = SearchStatus.RESULTS,
            results = results,
            layers = SearchTestCorpus.index.translationLayers,
            indexReady = true,
        )
    }

    private fun initialState() = SearchUiState(
        recent = listOf(
            RecentSearch("الرحمن"),
            RecentSearch("2:255"),
        ),
        saved = listOf(
            SavedSearch(
                id = "s1",
                name = "رحیم در بقره",
                query = "surah:2 رحمة",
                mode = SearchMode.ADVANCED.name,
                profile = "orthographic",
                sort = SearchSort.RELEVANCE.name,
            ),
        ),
        layers = SearchTestCorpus.index.translationLayers,
        indexReady = true,
    )

    @Test
    fun search_initial_light_fa() = capture(
        AppLanguage.PERSIAN,
        ThemeMode.LIGHT,
        "search-initial-light-fa.png",
        initialState(),
    )

    @Test
    fun search_results_light_fa() = capture(
        AppLanguage.PERSIAN,
        ThemeMode.LIGHT,
        "search-results-light-fa.png",
        resultsState("الرحمن"),
    )

    @Test
    fun search_results_dark_fa() = capture(
        AppLanguage.PERSIAN,
        ThemeMode.DARK,
        "search-results-dark-fa.png",
        resultsState("الرحمن"),
    )

    @Test
    fun search_results_light_en() = capture(
        AppLanguage.ENGLISH,
        ThemeMode.LIGHT,
        "search-results-light-en.png",
        resultsState("الرحمن"),
    )

    @Test
    fun search_results_light_ar() = capture(
        AppLanguage.ARABIC,
        ThemeMode.LIGHT,
        "search-results-light-ar.png",
        resultsState("الرحمن"),
    )

    @Test
    fun search_translation_light_fa() = capture(
        AppLanguage.PERSIAN,
        ThemeMode.LIGHT,
        "search-translation-light-fa.png",
        resultsState(
            query = "جهانیان",
            options = SearchOptions(
                scope = SearchScope(arabic = false, translations = setOf("fa.ansarian")),
                limit = 2,
            ),
        ),
    )

    @Test
    fun search_no_results_light_fa() = capture(
        AppLanguage.PERSIAN,
        ThemeMode.LIGHT,
        "search-no-results-light-fa.png",
        resultsState("الرحمي"),
    )

    @Test
    fun search_error_light_fa() = capture(
        AppLanguage.PERSIAN,
        ThemeMode.LIGHT,
        "search-error-light-fa.png",
        SearchUiState(
            query = "surah:2 AND",
            status = SearchStatus.ERROR,
            error = SearchParseException(SearchError.MISSING_OPERAND, position = 10),
            indexReady = true,
        ),
    )

    /**
     * The help sheet as the reader sees it: the modal panel over the real search screen, scrim
     * dimming the screen behind, the sheet's own surface (handle, help glyph, title, subtitle,
     * close bubble) above the guide. The modal window cannot be captured (AD25), so
     * [GlassSheetSurface] and [SearchHelpContent] are composed over the real [SearchContent].
     */
    private fun captureHelp(
        appLanguage: AppLanguage,
        themeMode: ThemeMode,
        name: String,
        scrollToExamples: Boolean = false,
        scrollToText: String? = null,
    ) {
        composeRule.setContent {
            LocalizedApp(appLanguage) {
                HawraaTheme(themeMode = themeMode) {
                    val tokens = LocalHawraaTokens.current
                    val geometry = LocalHawraaGeometry.current
                    Box(Modifier.fillMaxSize()) {
                        TestShell(selected = "home") {
                            SearchContent(state = initialState(), autoFocus = false)
                        }
                        Box(Modifier.matchParentSize().background(tokens.scrim))
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .padding(
                                    start = geometry.spacing.sm,
                                    end = geometry.spacing.sm,
                                    bottom = geometry.spacing.sm,
                                ),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            GlassSheetSurface(
                                title = stringResource(R.string.search_help_title),
                                subtitle = stringResource(R.string.search_help_subtitle),
                                icon = "help",
                                progress = 1f,
                                onClose = {},
                            ) {
                                SearchHelpContent(
                                    onDismiss = {},
                                    onApplyExample = {},
                                )
                            }
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("glass_sheet").assertExists()
        composeRule.onNodeWithTag("search_help_sheet").assertExists()
        if (scrollToExamples) {
            composeRule.onNodeWithTag("search_help_example_12").performScrollTo()
            composeRule.waitForIdle()
        }
        if (scrollToText != null) {
            composeRule.onNodeWithText(scrollToText).performScrollTo()
            composeRule.waitForIdle()
        }
        val bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, name).outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test
    fun search_help_light_fa() = captureHelp(
        AppLanguage.PERSIAN,
        ThemeMode.LIGHT,
        "search-help-light-fa.png",
    )

    @Test
    fun search_help_dark_en() = captureHelp(
        AppLanguage.ENGLISH,
        ThemeMode.DARK,
        "search-help-dark-en.png",
    )

    /** The middle of the guide: the options reference and the match-kind table. */
    @Test
    fun search_help_options_light_fa() = captureHelp(
        AppLanguage.PERSIAN,
        ThemeMode.LIGHT,
        "search-help-options-light-fa.png",
        scrollToText = "نکته‌ها و محدودیت‌ها",
    )

    /** The bottom of the guide: the tappable examples and the closing button. */
    @Test
    fun search_help_examples_light_fa() = captureHelp(
        AppLanguage.PERSIAN,
        ThemeMode.LIGHT,
        "search-help-examples-light-fa.png",
        scrollToExamples = true,
    )
}
