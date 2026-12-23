package ir.hawraa.quran

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import ir.hawraa.quran.data.search.RecentSearch
import ir.hawraa.quran.data.search.SavedSearch
import ir.hawraa.quran.domain.AppLanguage
import ir.hawraa.quran.domain.ThemeMode
import ir.hawraa.quran.domain.search.SearchError
import ir.hawraa.quran.domain.search.SearchHit
import ir.hawraa.quran.domain.search.SearchMode
import ir.hawraa.quran.domain.search.SearchOptions
import ir.hawraa.quran.domain.search.SearchParseException
import ir.hawraa.quran.domain.search.SearchResults
import ir.hawraa.quran.ui.LocalizedApp
import ir.hawraa.quran.ui.screens.home.HomeContent
import ir.hawraa.quran.ui.screens.home.HomeUiState
import ir.hawraa.quran.ui.screens.reader.ReaderContent
import ir.hawraa.quran.ui.screens.reader.ReaderUiState
import ir.hawraa.quran.ui.screens.search.SearchContent
import ir.hawraa.quran.ui.screens.search.SearchHelpSheet
import ir.hawraa.quran.ui.screens.search.SearchStatus
import ir.hawraa.quran.ui.screens.search.SearchUiState
import ir.hawraa.quran.ui.theme.HawraaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Interaction gate for the search screen (plan 29): stateless [SearchContent] driven with real
 * engine results, plus the two entry points the reader asked for — the search bubble on Home's
 * header and on the reader's header.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "fa-rIR-w411dp-h891dp-xxhdpi")
class SearchScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun results(query: String, mode: SearchMode = SearchMode.SIMPLE, limit: Int = 3): SearchResults =
        SearchTestCorpus.engine.search(query, mode, SearchOptions(limit = limit))

    private fun stage(content: @Composable () -> Unit) {
        composeRule.setContent {
            LocalizedApp(AppLanguage.PERSIAN) {
                HawraaTheme(themeMode = ThemeMode.LIGHT) {
                    TestShell(selected = "home") { content() }
                }
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun typing_and_submitting_call_back() {
        var typed = ""
        var submitted = 0
        stage {
            SearchContent(
                state = SearchUiState(),
                autoFocus = false,
                onQueryChange = { typed = it },
                onSubmit = { submitted++ },
            )
        }
        composeRule.onNodeWithTag("search_field").performTextInput("الرحمن")
        assertEquals("الرحمن", typed)

        composeRule.onNodeWithContentDescription("جست‌وجو").performClick()
        assertEquals(1, submitted)
    }

    @Test
    fun mode_segment_switches_the_mode() {
        var mode = SearchMode.SIMPLE
        stage {
            SearchContent(
                state = SearchUiState(),
                autoFocus = false,
                onMode = { mode = it },
            )
        }
        composeRule.onNodeWithTag("search_mode_phrase").performClick()
        assertEquals(SearchMode.PHRASE, mode)
    }

    @Test
    fun an_example_chip_applies_its_query() {
        var applied: String? = null
        stage {
            SearchContent(
                state = SearchUiState(),
                autoFocus = false,
                onApply = { applied = it },
            )
        }
        composeRule.onNodeWithText("2:255").performClick()
        assertEquals("2:255", applied)
    }

    @Test
    fun a_recent_row_and_a_saved_row_apply_their_search() {
        var applied: String? = null
        var appliedSaved: SavedSearch? = null
        val saved = SavedSearch(
            id = "s1",
            name = "رحیم در بقره",
            query = "surah:2 رحمة",
            mode = SearchMode.ADVANCED.name,
        )
        stage {
            SearchContent(
                state = SearchUiState(
                    recent = listOf(RecentSearch("الرحيم")),
                    saved = listOf(saved),
                ),
                autoFocus = false,
                onApply = { applied = it },
                onApplySaved = { appliedSaved = it },
            )
        }
        composeRule.onNodeWithText("الرحيم").performClick()
        assertEquals("الرحيم", applied)

        composeRule.onNodeWithText("رحیم در بقره").performScrollTo().performClick()
        assertEquals(saved, appliedSaved)
    }

    @Test
    fun a_result_card_opens_its_verse() {
        val found = results("الرحمن", limit = 2)
        val first = found.hits.first()
        var opened: SearchHit? = null
        stage {
            SearchContent(
                state = SearchUiState(
                    query = "الرحمن",
                    status = SearchStatus.RESULTS,
                    results = found,
                ),
                autoFocus = false,
                onOpenHit = { opened = it },
            )
        }
        composeRule.onNodeWithTag("search_hit_${first.surah}_${first.ayah}").performClick()
        assertEquals(first, opened)
    }

    @Test
    fun a_typed_error_shows_its_localized_message() {
        val error = SearchParseException(SearchError.MISSING_OPERAND, position = 10)
        stage {
            SearchContent(
                state = SearchUiState(
                    query = "surah:2 AND",
                    status = SearchStatus.ERROR,
                    error = error,
                ),
                autoFocus = false,
            )
        }
        composeRule.onNodeWithText("عملگر عبارت بعدی را ندارد.", substring = true).assertIsDisplayed()
    }

    @Test
    fun no_results_offer_spelling_suggestions_that_apply() {
        val found = results("الرحمي", limit = 5)
        assert(found.isEmpty)
        assert(found.suggestions.isNotEmpty())
        var applied: String? = null
        stage {
            SearchContent(
                state = SearchUiState(
                    query = "الرحمي",
                    status = SearchStatus.RESULTS,
                    results = found,
                ),
                autoFocus = false,
                onApply = { applied = it },
            )
        }
        composeRule.onNodeWithText("نتیجه‌ای یافت نشد").assertIsDisplayed()
        composeRule.onNodeWithText(found.suggestions.first()).performClick()
        assertEquals(found.suggestions.first(), applied)
    }

    @Test
    fun the_search_header_help_bubble_opens_help() {
        var opened = 0
        stage {
            SearchContent(
                state = SearchUiState(),
                autoFocus = false,
                onOpenHelp = { opened++ },
            )
        }
        composeRule.onNodeWithContentDescription("راهنمای جست‌وجو").performClick()
        assertEquals(1, opened)
    }

    @Test
    fun the_help_sheet_shows_its_sections_and_runs_an_example() {
        var applied: String? = null
        var dismissed = 0
        composeRule.setContent {
            LocalizedApp(AppLanguage.PERSIAN) {
                HawraaTheme(themeMode = ThemeMode.LIGHT) {
                    TestShell(selected = "home") {
                        SearchHelpSheet(
                            onDismiss = { dismissed++ },
                            onApplyExample = { applied = it },
                        )
                    }
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("search_help_sheet").assertExists()
        composeRule.onNodeWithText("چهار حالت جست‌وجو").assertExists()
        composeRule.onNodeWithText("زبان پرس‌وجو").assertExists()
        composeRule.onNodeWithText("خواندن نتیجه‌ها").assertExists()

        composeRule.onNodeWithTag("search_help_example_0").performScrollTo().performClick()
        assertEquals("2:255", applied)

        composeRule.onNodeWithText("فهمیدم").performScrollTo().performClick()
        assertEquals(1, dismissed)
    }

    @Test
    fun home_header_search_bubble_opens_search() {
        var opened = 0
        stage {
            HomeContent(
                state = HomeUiState(isLoading = false),
                onSearch = { opened++ },
            )
        }
        composeRule.onNodeWithContentDescription("جست‌وجو").performClick()
        assertEquals(1, opened)
    }

    @Test
    fun reader_header_search_bubble_opens_search() {
        var opened = 0
        stage {
            ReaderContent(
                state = ReaderUiState(isLoading = false),
                onSearch = { opened++ },
            )
        }
        composeRule.onNodeWithContentDescription("جست‌وجو").performClick()
        assertEquals(1, opened)
    }
}
