package ir.hawraa.quran

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.filterToOne
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onChildren
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.geometry.Offset
import androidx.test.core.app.ApplicationProvider
import ir.hawraa.quran.domain.ThemeMode
import ir.hawraa.quran.domain.audio.AudioEnhancerSettings
import ir.hawraa.quran.domain.preset.PresetStepKind
import ir.hawraa.quran.domain.quran.PlayUntilScope
import ir.hawraa.quran.domain.recitation.PlaybackSpeed
import ir.hawraa.quran.ui.components.AmbientCanvas
import ir.hawraa.quran.ui.recitation.NowPlayingStore
import ir.hawraa.quran.ui.recitation.PlayerPreset
import ir.hawraa.quran.ui.recitation.PlayerReciter
import ir.hawraa.quran.ui.recitation.PlayerUi
import ir.hawraa.quran.ui.recitation.PlayerVerse
import ir.hawraa.quran.ui.screens.player.NowPlayingSheet
import ir.hawraa.quran.ui.screens.player.PlayerContent
import ir.hawraa.quran.ui.theme.HawraaTheme
import ir.hawraa.quran.ui.theme.LocalMotionPreference
import ir.hawraa.quran.ui.theme.MotionPreference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Every control inside the full-screen player routes to the store command it advertises, and
 * every selected state reflects the snapshot.
 *
 * The player is stateless: it draws [PlayerUi] and calls [NowPlayingStore]. A button that looks
 * right but calls nothing (or calls the wrong command) is invisible in a screenshot, which is why
 * these are behavioural assertions against a recording store rather than captures.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "fa-rIR-w411dp-h891dp-xxhdpi")
class PlayerControlsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class Recorder {
        var toggle = 0
        var next = 0
        var previous = 0
        var speed = 0
        var repeat = 0
        var download = 0
        var exitPreset = 0
        var openControls = 0
        var close = 0
        var stop = 0
        var probes = 0
        val seeks = mutableListOf<Long>()
        val reciters = mutableListOf<String>()
        val presets = mutableListOf<String>()
        val until = mutableListOf<PlayUntilScope>()
        val volumes = mutableListOf<Int>()
        val ambientLevels = mutableListOf<Int>()
        val tones = mutableListOf<String>()
        val enhancers = mutableListOf<List<Any?>>()
    }

    private val recorder = Recorder()

    private val store = NowPlayingStore().apply {
        bindPositionProvider { 7_400 to 21_000 }
        bindCommands(
            onToggle = { recorder.toggle++ },
            onNext = { recorder.next++ },
            onPrevious = { recorder.previous++ },
            onSeek = { recorder.seeks += it },
            onCycleSpeed = { recorder.speed++ },
            onToggleRepeat = { recorder.repeat++ },
            onSelectReciter = { recorder.reciters += it },
            onDownload = { recorder.download++ },
            onPlayPreset = { recorder.presets += it },
            onExitPreset = { recorder.exitPreset++ },
            onOpenControls = { recorder.openControls++ },
            onClose = { recorder.close++ },
            onStop = { recorder.stop++ },
            onPlayUntil = { recorder.until += it },
            onSetVolume = { recorder.volumes += it },
            onSetAmbientLevel = { recorder.ambientLevels += it },
            onSetAmbientTone = { recorder.tones += it },
            onSetEnhancer = { enabled, boost, bass, treble ->
                recorder.enhancers += listOf(enabled, boost, bass, treble)
            },
            onProbeEnhancer = { recorder.probes++ },
        )
    }

    private fun playerUi(
        isPlaying: Boolean = true,
        busy: Boolean = false,
        activePresetId: String? = null,
        presetNameFa: String? = null,
        playUntilScope: PlayUntilScope? = null,
        volume: Int = 80,
        ambientLevel: Int = 35,
        downloadablePage: Int? = 3,
        enhancerAvailable: Boolean = true,
    ): PlayerUi = PlayerUi(
        surahNumber = 1,
        surahNameFa = "الفاتحة",
        surahNameEn = "Al-Fatiha",
        ayah = 3,
        reciterNameFa = "شهریار پرهیزگار",
        reciterNameEn = "Shahriar Parhizgar",
        presetNameFa = presetNameFa,
        activePresetId = activePresetId,
        stepKind = if (presetNameFa != null) PresetStepKind.TRANSLATION else null,
        isPlaying = isPlaying,
        busy = busy,
        failed = false,
        speed = PlaybackSpeed.ONE_AND_QUARTER,
        repeatAyah = false,
        reciters = listOf(
            PlayerReciter("parhizgar", "شهریار پرهیزگار", "Shahriar Parhizgar", perAyah = true),
        ),
        selectedReciterKey = "parhizgar",
        presets = listOf(
            PlayerPreset("p1", "ترجمه", isDefault = true, stepCount = 3),
            PlayerPreset("p2", "حفظ", isDefault = false, stepCount = 4),
        ),
        featuredVerse = PlayerVerse(
            surah = 1,
            ayah = 3,
            page = 3,
            arabic = "الَّذِينَ يُؤْمِنُونَ بِالْغَيْبِ",
            translation = "آنان که به غیب ایمان می‌آورند.",
            translationNameFa = "انصاریان",
            translationNameEn = "Ansarian",
        ),
        downloadablePage = downloadablePage,
        fontSizeSp = 30,
        volume = volume,
        ambientToneId = "forest",
        ambientLevel = ambientLevel,
        enhancer = AudioEnhancerSettings(enabled = false),
        enhancerAvailable = enhancerAvailable,
        playUntilScope = playUntilScope,
    )

    private fun setPlayer(ui: PlayerUi = playerUi(), onClose: () -> Unit = {}) {
        composeRule.setContent {
            HawraaTheme(themeMode = ThemeMode.LIGHT) {
                Box(Modifier.fillMaxSize()) {
                    AmbientCanvas()
                    CompositionLocalProvider(
                        LocalMotionPreference provides MotionPreference.Reduced,
                    ) {
                        PlayerContent(ui = ui, store = store, onClose = onClose)
                    }
                }
            }
        }
    }

    private fun clickTag(tag: String) {
        composeRule.onNodeWithTag(tag).performScrollTo().performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun transport_buttons_report_previous_toggle_and_next() {
        setPlayer()

        clickTag("player-prev")
        clickTag("player-toggle")
        clickTag("player-next")

        assertEquals(1, recorder.previous)
        assertEquals(1, recorder.toggle)
        assertEquals(1, recorder.next)
    }

    @Test
    fun waiting_play_bubble_still_cancels_the_wait() {
        setPlayer(playerUi(busy = true))

        composeRule.onNodeWithTag("player-toggle").performClick()

        assertEquals(1, recorder.toggle)
    }

    @Test
    fun play_until_chips_show_the_active_scope_and_report_the_tapped_one() {
        setPlayer(playerUi(playUntilScope = PlayUntilScope.PAGE))

        composeRule.onNodeWithTag("player-until-page").performScrollTo()
        composeRule.onNodeWithTag("player-until-page").assertIsSelected()
        composeRule.onNodeWithTag("player-until-surah").assertIsNotSelected()

        clickTag("player-until-surah")

        assertEquals(listOf(PlayUntilScope.SURAH), recorder.until)
    }

    @Test
    fun preset_chips_mark_the_running_preset_and_report_plain_and_other() {
        setPlayer(playerUi(activePresetId = "p1", presetNameFa = "ترجمه"))

        composeRule.onNodeWithTag("player-preset-p1").performScrollTo()
        composeRule.onNodeWithTag("player-preset-p1").assertIsSelected()
        composeRule.onNodeWithTag("player-preset-p2").assertIsNotSelected()
        composeRule.onNodeWithTag("player-preset-plain").assertIsNotSelected()

        clickTag("player-preset-plain")
        clickTag("player-preset-p2")

        assertEquals(1, recorder.exitPreset)
        assertEquals(listOf("p2"), recorder.presets)
    }

    @Test
    fun plain_recitation_marks_the_plain_chip() {
        setPlayer(playerUi(activePresetId = null, presetNameFa = null))

        composeRule.onNodeWithTag("player-preset-plain").performScrollTo()
        composeRule.onNodeWithTag("player-preset-plain").assertIsSelected()
        composeRule.onNodeWithTag("player-preset-p1").assertIsNotSelected()
    }

    @Test
    fun speed_and_download_chips_report_their_commands() {
        setPlayer()

        clickTag("player-speed")
        clickTag("player-download")

        assertEquals(1, recorder.speed)
        assertEquals(1, recorder.download)
    }

    @Test
    fun download_chip_is_absent_without_a_page() {
        setPlayer(playerUi(downloadablePage = null))

        composeRule.onNodeWithTag("player-download").assertDoesNotExist()
    }

    @Test
    fun enhancer_chip_probes_and_opens_the_sheet() {
        setPlayer(playerUi(enhancerAvailable = true))

        clickTag("player-enhance")

        assertEquals(1, recorder.probes)
        val context = ApplicationProvider.getApplicationContext<Context>()
        composeRule.onAllNodesWithText(context.getString(R.string.player_enhancer_enabled))
            .onFirst()
            .assertExists()
    }

    @Test
    fun close_button_calls_on_close() {
        var closed = 0
        setPlayer(onClose = { closed++ })

        clickTag("player-close")

        assertEquals(1, closed)
    }

    @Test
    fun zen_enter_collapses_the_chrome_and_zen_close_returns() {
        setPlayer()

        clickTag("player-zen-enter")
        composeRule.onNodeWithTag("player-zen-close").assertIsDisplayed()
        composeRule.onNodeWithTag("player-toggle").assertDoesNotExist()

        // In zen the bar is pinned outside the scrolling body; tap it directly.
        composeRule.onNodeWithTag("player-zen-close").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player-zen-enter").assertExists()
        composeRule.onNodeWithTag("player-toggle").assertExists()
    }

    @Test
    fun volume_slider_reports_a_new_value_on_tap_and_drag() {
        setPlayer(playerUi(volume = 80))

        val volumeLabel = ApplicationProvider.getApplicationContext<Context>()
            .getString(R.string.player_volume)
        val slider = composeRule.onNodeWithContentDescription(volumeLabel)
        slider.performTouchInput {
            click(Offset(width * 0.2f, centerY))
        }
        composeRule.waitForIdle()
        assertTrue("a tap on the track must set a new volume", recorder.volumes.isNotEmpty())
        assertTrue(recorder.volumes.last() in 0..100)
        assertTrue(recorder.volumes.last() < 80)

        val before = recorder.volumes.size
        slider.performTouchInput {
            swipe(
                start = Offset(width * 0.2f, centerY),
                end = Offset(width * 0.9f, centerY),
                durationMillis = 200,
            )
        }
        composeRule.waitForIdle()
        assertTrue("a drag must keep reporting", recorder.volumes.size > before)
        assertTrue(recorder.volumes.last() > 70)
    }

    @Test
    fun ambient_label_opens_the_tone_picker_and_picking_reports_the_tone() {
        setPlayer()

        // The row's header is the clickable label; the slider beneath it is not.
        composeRule.onNodeWithTag("player-ambient-row").performScrollTo()
        composeRule.onNodeWithTag("player-ambient-row").onChildren()
            .filterToOne(hasClickAction())
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("player-tone-forest").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("forest"), recorder.tones)
    }

    private fun setSheet(progress: Float) {
        store.publish(playerUi())
        store.setMiniPlayerRect(Rect(100f, 2000f, 1000f, 2200f))
        store.setExpanded(true)
        composeRule.setContent {
            HawraaTheme(themeMode = ThemeMode.LIGHT) {
                Box(Modifier.fillMaxSize()) {
                    AmbientCanvas()
                    CompositionLocalProvider(
                        LocalMotionPreference provides MotionPreference.Reduced,
                    ) {
                        NowPlayingSheet(
                            store = store,
                            backdropBlur = 0f,
                            progressOverride = progress,
                        )
                    }
                }
            }
        }
    }

    @Test
    fun the_full_screen_sheet_lets_the_player_buttons_through() {
        setSheet(1f)

        composeRule.onNodeWithTag("player-toggle").performClick()
        composeRule.waitForIdle()
        assertEquals(1, recorder.toggle)

        // The full player's close collapses the sheet (keeps playing); it is not the mini stop.
        composeRule.onNodeWithTag("player-close").performClick()
        composeRule.waitForIdle()
        assertEquals(1, recorder.close)
        assertEquals(0, recorder.stop)
    }

    @Test
    fun the_capsule_sheet_runs_the_mini_player_actions() {
        setSheet(0f)

        composeRule.onNodeWithTag("dock-play").performClick()
        composeRule.waitForIdle()
        assertEquals(1, recorder.toggle)

        composeRule.onNodeWithTag("dock-until").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dock-until-surah").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(PlayUntilScope.SURAH), recorder.until)

        composeRule.onNodeWithTag("dock-preset").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dock-preset-p2").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("p2"), recorder.presets)

        composeRule.onNodeWithTag("dock-close").performClick()
        composeRule.waitForIdle()
        assertEquals(1, recorder.stop)
        assertEquals(0, recorder.close)
    }
}
