package ir.hawraa.quran

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import ir.hawraa.quran.domain.AppLanguage
import ir.hawraa.quran.domain.ThemeMode
import ir.hawraa.quran.domain.activity.ReadingVoyage
import ir.hawraa.quran.domain.activity.ReadingVoyageCalculator
import ir.hawraa.quran.domain.preset.PresetSitting
import ir.hawraa.quran.ui.LocalizedApp
import ir.hawraa.quran.ui.screens.history.ALL_SEGMENT
import ir.hawraa.quran.ui.screens.history.HistoryContent
import ir.hawraa.quran.ui.screens.history.HistoryDay
import ir.hawraa.quran.ui.screens.history.HistoryRow
import ir.hawraa.quran.ui.screens.history.HistorySegment
import ir.hawraa.quran.ui.screens.history.HistoryStatsContent
import ir.hawraa.quran.ui.screens.history.HistoryStatsUiState
import ir.hawraa.quran.ui.screens.history.HistoryUiState
import ir.hawraa.quran.ui.screens.history.tideIndexAt
import ir.hawraa.quran.ui.theme.HawraaTheme
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The Voyage's doors, its five instruments and its empty state.
 *
 * The pure tide-hit test is in here too because the chart's RTL mirroring is the one piece of the
 * touch maths that a screenshot cannot prove: a finger on the right edge must pick the oldest day
 * in a right-to-left layout and the newest in a left-to-right one.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "fa-rIR-w411dp-h891dp-xxhdpi")
class HistoryStatsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val today = LocalDate.now()

    private fun statsState(empty: Boolean = false) = HistoryStatsUiState(
        isLoading = false,
        voyage = if (empty) {
            ReadingVoyage.Empty
        } else {
            ReadingVoyageCalculator.of(statsFixtureSittings(today), today)
        },
        surahNamesFa = statsFixtureSurahNamesFa,
        surahNamesEn = statsFixtureSurahNamesEn,
        today = today,
    )

    private fun historyRow(sitting: PresetSitting) = HistoryRow(
        key = sitting.clientId,
        surahNameFa = "بقره",
        surahNameEn = "Al-Baqarah",
        ayahSpan = "${sitting.fromAyah}\u2013${sitting.toAyah}",
        startedAt = sitting.startedAt,
        durationSec = sitting.activeSec,
        completed = sitting.completed,
        marked = sitting.markedManually,
        mode = sitting.mode,
        presetName = sitting.presetName,
        conditions = sitting.conditions,
        reciterName = sitting.reciterName,
        speed = sitting.speed,
        fromSurah = sitting.fromSurah,
        fromAyah = sitting.fromAyah,
        toSurah = sitting.toSurah,
        toAyah = sitting.toAyah,
        fromPage = sitting.fromPage,
        toPage = sitting.toPage,
        pages = 1,
        sitting = sitting,
    )

    private fun stage(
        language: AppLanguage = AppLanguage.PERSIAN,
        content: @Composable () -> Unit,
    ) {
        composeRule.setContent {
            LocalizedApp(language) {
                HawraaTheme(themeMode = ThemeMode.LIGHT) {
                    TestShell(selected = "history") { content() }
                }
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun history_header_insights_button_opens_the_voyage() {
        var opened = 0
        stage {
            HistoryContent(
                state = HistoryUiState(isLoading = false),
                onOpenStats = { opened++ },
            )
        }

        composeRule.onNodeWithContentDescription("آمار و نمودارها").performClick()
        assertEquals(1, opened)
    }

    @Test
    fun history_summary_card_opens_the_voyage() {
        var opened = 0
        val sitting = statsFixtureSittings(today).first()
        val row = historyRow(sitting)
        stage {
            HistoryContent(
                state = HistoryUiState(
                    isLoading = false,
                    segments = listOf(HistorySegment(ALL_SEGMENT, null, null, 1)),
                    days = listOf(HistoryDay(today, sitting.activeSec, listOf(row))),
                    totalSeconds = sitting.activeSec,
                    pagesTouched = 1,
                    streakDays = 1,
                    totalSessions = 1,
                ),
                onOpenStats = { opened++ },
            )
        }

        composeRule.onNodeWithTag("history_summary_open").performClick()
        assertEquals(1, opened)
    }

    @Test
    fun stats_empty_state_shows_the_card_and_back_returns() {
        var backs = 0
        stage {
            HistoryStatsContent(state = statsState(empty = true), onBack = { backs++ })
        }

        composeRule.onNodeWithTag("stats_empty").assertIsDisplayed()
        composeRule.onNodeWithText("هنوز سیاحت‌نامه‌ای نیست").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("بازگشت").performClick()
        assertEquals(1, backs)
    }

    @Test
    fun stats_all_five_instruments_compose_as_the_reader_scrolls() {
        stage { HistoryStatsContent(state = statsState()) }

        val scroll = composeRule.onNodeWithTag("history_stats_screen")
        val plates = listOf(
            0 to ("stats_hero" to "stats_coverage_ring"),
            1 to ("stats_tide" to "stats_tide_chart"),
            2 to ("stats_ring" to "stats_ring_chart"),
            3 to ("stats_clock" to "stats_clock_chart"),
            4 to ("stats_strand" to "stats_strand_chart"),
            5 to ("stats_rivers" to "stats_rivers_chart"),
        )
        plates.forEach { (index, tags) ->
            val (plate, chart) = tags
            scroll.performScrollToIndex(index)
            composeRule.waitForIdle()
            composeRule.onNodeWithTag(plate).assertExists()
            composeRule.onNodeWithTag(chart).assertExists()
        }
    }

    @Test
    fun stats_tide_tap_selects_the_touched_day() {
        stage(language = AppLanguage.ENGLISH) {
            HistoryStatsContent(state = statsState())
        }

        val readout = composeRule.onNodeWithTag("stats_tide_readout")
        // Today holds two sittings: 1500s + 420s = 1920s = 32 minutes.
        readout.assertTextContains("32 min", substring = true)

        // In LTR the oldest day sits at the left edge and today at the right. Thirteen days ago is
        // index 70 of 84 (window of 83 intervals): 540s = 9 minutes.
        composeRule.onNodeWithTag("stats_tide_chart").performTouchInput {
            click(Offset(width * 70f / 83f, height / 2f))
        }
        composeRule.waitForIdle()
        readout.assertTextContains("9 min", substring = true)
    }

    @Test
    fun tide_index_is_linear_in_ltr_and_mirrored_in_rtl() {
        assertEquals(0, tideIndexAt(0f, 100f, 5, rtl = false))
        assertEquals(2, tideIndexAt(50f, 100f, 5, rtl = false))
        assertEquals(4, tideIndexAt(100f, 100f, 5, rtl = false))
        assertEquals(4, tideIndexAt(0f, 100f, 5, rtl = true))
        assertEquals(2, tideIndexAt(50f, 100f, 5, rtl = true))
        assertEquals(0, tideIndexAt(100f, 100f, 5, rtl = true))
        // Dragging past either edge clamps to the first/last day instead of throwing.
        assertEquals(0, tideIndexAt(-40f, 100f, 5, rtl = false))
        assertEquals(4, tideIndexAt(240f, 100f, 5, rtl = false))
        assertEquals(0, tideIndexAt(50f, 0f, 5, rtl = false))
        assertEquals(0, tideIndexAt(50f, 100f, 1, rtl = false))
    }
}
