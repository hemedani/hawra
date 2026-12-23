package ir.hawraa.quran

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import ir.hawraa.quran.data.quran.QuranContentRepository
import ir.hawraa.quran.domain.AppLanguage
import ir.hawraa.quran.domain.ThemeMode
import ir.hawraa.quran.domain.settings.ReadingSettings
import ir.hawraa.quran.ui.LocalizedApp
import ir.hawraa.quran.ui.quran.BoundarySeparator
import ir.hawraa.quran.ui.quran.BoundaryText
import ir.hawraa.quran.ui.screens.reader.ReaderContent
import ir.hawraa.quran.ui.screens.reader.ReaderUiState
import ir.hawraa.quran.ui.theme.HawraaTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The page boundary rule on the reader is a tap target: tapping it opens quick-move on the
 * **pages** tab (the same door as the header's surah-name tap → surahs, quick-move bubble → map).
 * A boundary with no handler stays ornament and has no click action.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "fa-rIR-w411dp-h891dp-xxhdpi")
class ReaderPageBoundaryTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val content by lazy {
        val context = ApplicationProvider.getApplicationContext<Context>()
        runBlocking { QuranContentRepository(context).content() }
    }

    private fun readerState() = ReaderUiState(
        isLoading = false,
        pages = content.pages,
        surahs = content.surahs,
        basmalaUthmani = content.basmalaUthmani,
        settings = ReadingSettings(),
    )

    @Test
    fun tapping_the_page_separator_opens_quick_move_on_the_pages_tab() {
        composeRule.setContent {
            LocalizedApp(AppLanguage.PERSIAN) {
                HawraaTheme(themeMode = ThemeMode.LIGHT) {
                    ReaderContent(state = readerState())
                }
            }
        }
        composeRule.waitForIdle()

        // The first marker in the scroll is page 1's boundary, visible at the top of the mushaf.
        composeRule.onNodeWithTag("page-boundary-1").performClick()
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("move-tab-pages").assertIsSelected()
        composeRule.onNodeWithTag("quick-move-pages-panel").assertExists()
        composeRule.onNodeWithTag("quick-move-atlas").assertDoesNotExist()
    }

    @Test
    fun a_clickable_boundary_reports_the_click_and_a_plain_one_has_no_action() {
        var clicks = 0
        composeRule.setContent {
            LocalizedApp(AppLanguage.PERSIAN) {
                HawraaTheme(themeMode = ThemeMode.LIGHT) {
                    Column(Modifier.fillMaxSize()) {
                        BoundarySeparator(
                            text = BoundaryText("صفحۀ ۱", "صفحۀ ۲", "جزء ۱ · حزب ۱"),
                            modifier = Modifier.testTag("clickable-boundary"),
                            onClick = { clicks++ },
                        )
                        BoundarySeparator(
                            text = BoundaryText("جزء ۱", "جزء ۲"),
                            modifier = Modifier.testTag("plain-boundary"),
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("clickable-boundary").performClick()
        assertEquals(1, clicks)
        composeRule.onNodeWithTag("plain-boundary").assertHasNoClickAction()
    }
}
