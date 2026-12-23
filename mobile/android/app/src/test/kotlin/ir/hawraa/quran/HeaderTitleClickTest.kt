package ir.hawraa.quran

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import ir.hawraa.quran.domain.AppLanguage
import ir.hawraa.quran.domain.ThemeMode
import ir.hawraa.quran.ui.LocalizedApp
import ir.hawraa.quran.ui.components.AmbientCanvas
import ir.hawraa.quran.ui.components.GlassHeader
import ir.hawraa.quran.ui.components.LocalBackdrop
import ir.hawraa.quran.ui.components.backdropSource
import ir.hawraa.quran.ui.components.rememberBackdrop
import ir.hawraa.quran.ui.theme.HawraaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The header's title block is a tap target only when the screen asks for one — the reader passes
 * `onTitleClick` so tapping the surah name opens quick move on the surahs tab.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "fa-rIR-w411dp-h891dp-xxhdpi")
class HeaderTitleClickTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Composable
    private fun Backdropped(content: @Composable () -> Unit) {
        val backdrop = rememberBackdrop()
        CompositionLocalProvider(LocalBackdrop provides backdrop) {
            Box(Modifier.fillMaxSize()) {
                AmbientCanvas(Modifier.backdropSource(backdrop, zIndex = 0f))
                content()
            }
        }
    }

    private fun setHeader(onTitleClick: (() -> Unit)?) {
        composeRule.setContent {
            LocalizedApp(AppLanguage.PERSIAN) {
                HawraaTheme(themeMode = ThemeMode.LIGHT) {
                    Backdropped {
                        GlassHeader(
                            title = "الکهف",
                            overline = "صفحه ۲۹۴ · جزء ۱۵ · حزب ۳۰",
                            userTitle = true,
                            onTitleClick = onTitleClick,
                        )
                    }
                }
            }
        }
    }

    @Test
    fun tapping_the_surah_name_reports_the_click() {
        var clicks = 0
        setHeader(onTitleClick = { clicks++ })

        composeRule.onNodeWithTag("header-title").performClick()

        assertEquals(1, clicks)
    }

    @Test
    fun a_header_without_a_title_action_has_no_title_target() {
        setHeader(onTitleClick = null)

        composeRule.onNodeWithTag("header-title").assertDoesNotExist()
    }
}
