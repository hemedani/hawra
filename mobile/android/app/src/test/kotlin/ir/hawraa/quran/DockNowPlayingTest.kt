package ir.hawraa.quran

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import ir.hawraa.quran.domain.ThemeMode
import ir.hawraa.quran.domain.quran.PlayUntilScope
import ir.hawraa.quran.ui.components.AppDock
import ir.hawraa.quran.ui.components.DockPopoverKind
import ir.hawraa.quran.ui.components.DockPopoverLayer
import ir.hawraa.quran.ui.components.NowPlayingUi
import ir.hawraa.quran.ui.components.PresetChoice
import ir.hawraa.quran.ui.theme.HawraaGeometry
import ir.hawraa.quran.ui.theme.HawraaTheme
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The dock's player row for a **juz-granularity** reciter.
 *
 * A juz track has no verse position, so the row cannot say "ayah 1" — that would be the juz's first
 * verse, which is not where playback started. It says the juz instead, and the identity tile has to
 * agree with the title: `جزء ۵` beside a tile reading `۴` (the juz's starting surah) puts two
 * different numbers in one 58 dp row with nothing to say which is which. That mismatch is invisible
 * in a unit test and obvious in a screenshot, which is why this exists.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "fa-rIR-w411dp-h891dp-xxhdpi")
class DockNowPlayingTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun juzNowPlaying() = NowPlayingUi(
        title = "جزء ۵",
        subtitle = "جزء‌به‌جزء · شهریار پرهیزگار",
        // Juz 5 starts at 4:24, so the *surah* number here would be 4 — deliberately not what the
        // tile should show.
        number = "۵",
        isPlaying = true,
        waiting = false,
    )

    private fun presetNowPlaying() = juzNowPlaying().copy(
        presets = listOf(
            PresetChoice(clientId = "p1", name = "ترجمه"),
            PresetChoice(clientId = "p2", name = "خواندنی"),
        ),
        activePresetId = "p1",
    )

    private fun capture(name: String) {
        composeRule.waitForIdle()
        val bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, name).outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test
    fun nav_only_has_no_player_half_and_marks_the_current_tab() {
        composeRule.setContent {
            HawraaTheme(themeMode = ThemeMode.LIGHT) {
                TestShell(selected = "home", nowPlaying = null) {
                    // The dock is the subject; the screen behind it is empty on purpose.
                }
            }
        }

        composeRule.onNodeWithTag("dock-player").assertDoesNotExist()
        composeRule.onNodeWithTag("dock-home").assertIsSelected()
        composeRule.onNodeWithTag("dock-read").assertIsNotSelected()
    }

    @Test
    fun playing_draws_the_player_half_and_marks_the_reader_tab() {
        composeRule.setContent {
            HawraaTheme(themeMode = ThemeMode.DARK) {
                TestShell(selected = "reader?page=2", nowPlaying = juzNowPlaying()) {
                    // The dock is the subject; the screen behind it is empty on purpose.
                }
            }
        }

        composeRule.onNodeWithTag("dock-player").assertIsDisplayed()
        composeRule.onNodeWithTag("dock-read").assertIsSelected()
        composeRule.onNodeWithTag("dock-home").assertIsNotSelected()
    }

    @Test
    fun the_player_half_offers_only_the_four_actions() {
        composeRule.setContent {
            HawraaTheme(themeMode = ThemeMode.DARK) {
                TestShell(selected = "reader", nowPlaying = juzNowPlaying()) {
                    // The dock is the subject; the screen behind it is empty on purpose.
                }
            }
        }

        composeRule.onNodeWithTag("dock-play").assertIsDisplayed()
        composeRule.onNodeWithTag("dock-until").assertIsDisplayed()
        composeRule.onNodeWithTag("dock-preset").assertIsDisplayed()
        composeRule.onNodeWithTag("dock-close").assertIsDisplayed()
        composeRule.onNodeWithTag("dock-next").assertDoesNotExist()
    }

    @Test
    fun play_until_opens_the_division_chooser() {
        composeRule.setContent {
            HawraaTheme(themeMode = ThemeMode.DARK) {
                TestShell(selected = "reader", nowPlaying = juzNowPlaying()) {
                    // The dock is the subject; the screen behind it is empty on purpose.
                }
            }
        }

        composeRule.onNodeWithTag("dock-until").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dock-until-page").assertIsDisplayed()
        composeRule.onNodeWithTag("dock-until-surah").assertIsDisplayed()
        composeRule.onNodeWithTag("dock-until-rub").assertIsDisplayed()
        composeRule.onNodeWithTag("dock-until-hizb").assertIsDisplayed()
        composeRule.onNodeWithTag("dock-until-juz").assertIsDisplayed()
    }

    @Test
    fun the_tile_and_the_title_name_the_same_juz() {
        composeRule.setContent {
            HawraaTheme(themeMode = ThemeMode.DARK) {
                TestShell(selected = "reader", nowPlaying = juzNowPlaying()) {
                    // The dock is the subject; the screen behind it is empty on purpose.
                }
            }
        }

        composeRule.onNodeWithText("جزء ۵").assertIsDisplayed()
        // Exact match, so this is the tile and not a substring of the title.
        composeRule.onNodeWithText("۵").assertIsDisplayed()
        capture("dock-juz-fa.png")
    }

    @Test
    fun the_dock_publishes_the_measured_player_half_rect() {
        var rect: Rect? = null
        composeRule.setContent {
            HawraaTheme(themeMode = ThemeMode.DARK) {
                Box(Modifier.fillMaxSize()) {
                    AppDock(
                        selectedRoute = "reader",
                        onSelect = {},
                        modifier = Modifier.align(Alignment.BottomCenter),
                        nowPlaying = juzNowPlaying(),
                        onMiniPlayerRect = { rect = it },
                    )
                }
            }
        }

        composeRule.waitForIdle()
        val measured = rect
        assertNotNull("the dock must publish its mini half for the Task 6 morph", measured)
        val expectedHeight = with(composeRule.density) {
            HawraaGeometry().dock.playerHeight.toPx()
        }
        assertEquals(expectedHeight, measured!!.height, 1f)
        assertEquals(true, measured.width > 0f)
    }

    @Test
    fun choosing_a_division_reports_the_scope() {
        var chosen: PlayUntilScope? = null
        composeRule.setContent {
            HawraaTheme(themeMode = ThemeMode.DARK) {
                DockPopoverLayer(
                    kind = DockPopoverKind.UNTIL,
                    nowPlaying = juzNowPlaying(),
                    bottomInset = 0.dp,
                    onDismiss = {},
                    onPlayUntil = { chosen = it },
                    onPlayPreset = {},
                    onExitPreset = {},
                )
            }
        }

        composeRule.onNodeWithTag("dock-until-surah").performClick()
        assertEquals(PlayUntilScope.SURAH, chosen)
    }

    @Test
    fun choosing_a_preset_reports_its_id() {
        var chosen: String? = null
        composeRule.setContent {
            HawraaTheme(themeMode = ThemeMode.DARK) {
                DockPopoverLayer(
                    kind = DockPopoverKind.PRESET,
                    nowPlaying = presetNowPlaying(),
                    bottomInset = 0.dp,
                    onDismiss = {},
                    onPlayUntil = {},
                    onPlayPreset = { chosen = it },
                    onExitPreset = {},
                )
            }
        }

        composeRule.onNodeWithTag("dock-preset-p2").performClick()
        assertEquals("p2", chosen)
    }

    @Test
    fun tapping_outside_dismisses_the_chooser() {
        var dismissed = false
        composeRule.setContent {
            HawraaTheme(themeMode = ThemeMode.DARK) {
                DockPopoverLayer(
                    kind = DockPopoverKind.UNTIL,
                    nowPlaying = juzNowPlaying(),
                    bottomInset = 0.dp,
                    onDismiss = { dismissed = true },
                    onPlayUntil = {},
                    onPlayPreset = {},
                    onExitPreset = {},
                )
            }
        }

        composeRule.onNodeWithTag("dock-popover-scrim").performClick()
        assertTrue(dismissed)
    }
}
