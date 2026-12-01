package ir.hawraa.quran

import android.app.Application
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.LayoutDirection
import ir.hawraa.quran.domain.AppLanguage
import ir.hawraa.quran.ui.LocalizedApp
import ir.hawraa.quran.ui.components.GlassSheet
import ir.hawraa.quran.ui.theme.HawraaTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The sheet renders in its own dialog window, which does not inherit `LocalizedApp`'s locals.
 *
 * Before the fix, opening a sheet under a Persian UI on an English (LTR) device showed English text
 * in an LTR layout: `ModalBottomSheet`'s window fell back to the device configuration. These tests
 * pin the re-provision inside [GlassSheet] for both directions of the mismatch — the app language is
 * independent of the device's.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "en-rUS-w411dp-h891dp-xxhdpi")
class GlassSheetLocaleTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sheet(language: AppLanguage) {
        composeRule.setContent {
            LocalizedApp(language) {
                HawraaTheme {
                    GlassSheet(onDismiss = {}, title = "t") {
                        Text(
                            text = stringResource(R.string.downloads_tab_library),
                            modifier = Modifier.testTag("sheet_locale"),
                        )
                        Text(
                            text = when (LocalLayoutDirection.current) {
                                LayoutDirection.Rtl -> "RTL"
                                LayoutDirection.Ltr -> "LTR"
                            },
                            modifier = Modifier.testTag("sheet_direction"),
                        )
                    }
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.waitForIdle()
    }

    @Test
    fun persian_app_on_english_device_shows_persian_and_rtl_in_the_sheet() {
        sheet(AppLanguage.PERSIAN)
        composeRule.onNodeWithTag("sheet_locale").assertIsDisplayed()
        composeRule.onNodeWithText("کتابخانه").assertIsDisplayed()
        composeRule.onNodeWithText("RTL").assertIsDisplayed()
    }

    @Test
    fun english_app_shows_english_and_ltr_in_the_sheet() {
        sheet(AppLanguage.ENGLISH)
        composeRule.onNodeWithText("Library").assertIsDisplayed()
        composeRule.onNodeWithText("LTR").assertIsDisplayed()
    }
}
