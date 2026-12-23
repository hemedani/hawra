package ir.hawraa.quran

import android.app.Application
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import ir.hawraa.quran.data.quran.QuranContentRepository
import ir.hawraa.quran.domain.AppLanguage
import ir.hawraa.quran.domain.ThemeMode
import ir.hawraa.quran.ui.LocalizedApp
import ir.hawraa.quran.ui.screens.reader.MoveTab
import ir.hawraa.quran.ui.screens.reader.MushafAtlas
import ir.hawraa.quran.ui.screens.reader.QuickMoveSheetContent
import ir.hawraa.quran.ui.theme.HawraaTheme
import ir.hawraa.quran.ui.theme.LocalHawraaTokens
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The quick-move sheet's starting tab: tapping the surah name in the reader header opens the
 * sheet on the **surahs** list, while the quick-move bubble still opens the map. The sheet body
 * is composed directly (a modal never reaches `captureToImage`), and the selected tab is read
 * from semantics so the assertion is about state, not colour.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "fa-rIR-w411dp-h891dp-xxhdpi")
class QuickMoveTabTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val content by lazy {
        val context = ApplicationProvider.getApplicationContext<Context>()
        runBlocking { QuranContentRepository(context).content() }
    }

    private fun atlas(): MushafAtlas =
        requireNotNull(MushafAtlas.build(content.pages, content.surahs))

    private fun setSheet(initialTab: MoveTab) {
        composeRule.setContent {
            LocalizedApp(AppLanguage.PERSIAN) {
                HawraaTheme(themeMode = ThemeMode.LIGHT) {
                    val tokens = LocalHawraaTokens.current
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(tokens.canvasBase)
                            .padding(16.dp),
                    ) {
                        QuickMoveSheetContent(
                            atlas = atlas(),
                            surah = 18,
                            ayah = 10,
                            persian = true,
                            onGo = { _, _ -> },
                            initialTab = initialTab,
                        )
                    }
                }
            }
        }
    }

    @Test
    fun surah_name_opens_the_sheet_on_the_surahs_tab() {
        setSheet(MoveTab.SURAHS)

        composeRule.onNodeWithTag("move-tab-surahs").assertIsSelected()
        composeRule.onNodeWithTag("move-tab-map").assertIsNotSelected()
        composeRule.onNodeWithTag("move-tab-pages").assertIsNotSelected()
        composeRule.onNodeWithTag("quick-move-surahs-panel").assertExists()
        composeRule.onNodeWithTag("quick-move-atlas").assertDoesNotExist()
    }

    @Test
    fun quick_move_bubble_still_opens_the_map() {
        setSheet(MoveTab.MAP)

        composeRule.onNodeWithTag("move-tab-map").assertIsSelected()
        composeRule.onNodeWithTag("move-tab-surahs").assertIsNotSelected()
        composeRule.onNodeWithTag("quick-move-atlas").assertExists()
        composeRule.onNodeWithTag("quick-move-surahs-panel").assertDoesNotExist()
    }

    @Test
    fun tapping_a_tab_switches_the_panel_and_marks_the_new_tab() {
        setSheet(MoveTab.MAP)

        composeRule.onNodeWithTag("move-tab-pages").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("move-tab-pages").assertIsSelected()
        composeRule.onNodeWithTag("move-tab-map").assertIsNotSelected()
        composeRule.onNodeWithTag("quick-move-pages-panel").assertExists()
        composeRule.onNodeWithTag("quick-move-atlas").assertDoesNotExist()
    }
}
