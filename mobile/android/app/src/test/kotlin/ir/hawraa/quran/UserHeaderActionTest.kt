package ir.hawraa.quran

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import ir.hawraa.quran.domain.AppLanguage
import ir.hawraa.quran.domain.ThemeMode
import ir.hawraa.quran.domain.settings.ReadingSettings
import ir.hawraa.quran.ui.LocalizedApp
import ir.hawraa.quran.ui.screens.history.HistoryContent
import ir.hawraa.quran.ui.screens.history.HistoryUiState
import ir.hawraa.quran.ui.screens.settings.SettingsContent
import ir.hawraa.quran.ui.theme.HawraaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The Settings and History headers carry the same **person** bubble Home's header does, and
 * tapping it opens the user page — one account door from every top-level screen that shows the
 * header without being the account page itself.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "fa-rIR-w411dp-h891dp-xxhdpi")
class UserHeaderActionTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun stage(selected: String, content: @Composable () -> Unit) {
        composeRule.setContent {
            LocalizedApp(AppLanguage.PERSIAN) {
                HawraaTheme(themeMode = ThemeMode.LIGHT) {
                    TestShell(selected = selected) { content() }
                }
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun settings_header_person_button_opens_the_user_page() {
        var opened = 0
        stage("settings") {
            SettingsContent(
                themeMode = ThemeMode.LIGHT,
                language = AppLanguage.PERSIAN,
                reading = ReadingSettings(),
                previewText = "",
                onBack = {},
                onLanguage = {},
                onThemeMode = {},
                onFontSize = {},
                onLetterInk = {},
                onDiacriticInk = {},
                onUser = { opened++ },
            )
        }

        composeRule.onNodeWithContentDescription("حساب کاربری").performClick()
        assertEquals(1, opened)
    }

    @Test
    fun history_header_person_button_opens_the_user_page() {
        var opened = 0
        stage("history") {
            HistoryContent(
                state = HistoryUiState(isLoading = false),
                onUser = { opened++ },
            )
        }

        composeRule.onNodeWithContentDescription("حساب کاربری").performClick()
        assertEquals(1, opened)
    }
}
