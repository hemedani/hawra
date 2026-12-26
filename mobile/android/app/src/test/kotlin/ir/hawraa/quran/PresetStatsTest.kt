package ir.hawraa.quran

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import ir.hawraa.quran.domain.AppLanguage
import ir.hawraa.quran.domain.ThemeMode
import ir.hawraa.quran.domain.audio.PlaybackConditions
import ir.hawraa.quran.domain.preset.AyahProgress
import ir.hawraa.quran.domain.preset.Preset
import ir.hawraa.quran.domain.preset.PresetAyahEntry
import ir.hawraa.quran.domain.preset.PresetMode
import ir.hawraa.quran.domain.preset.PresetSitting
import ir.hawraa.quran.domain.preset.PresetSittingStatus
import ir.hawraa.quran.domain.preset.PresetStatistics
import ir.hawraa.quran.domain.preset.PresetStatisticsCalculator
import ir.hawraa.quran.domain.recitation.AyahNumbering
import ir.hawraa.quran.ui.LocalizedApp
import ir.hawraa.quran.ui.screens.history.HistoryDetailSheet
import ir.hawraa.quran.ui.screens.history.HistoryRow
import ir.hawraa.quran.ui.screens.presets.PresetStatsContent
import ir.hawraa.quran.ui.screens.presets.PresetStatsScope
import ir.hawraa.quran.ui.screens.presets.PresetStatsUiState
import ir.hawraa.quran.ui.screens.presets.PresetsContent
import ir.hawraa.quran.ui.screens.presets.PresetsUiState
import ir.hawraa.quran.ui.theme.HawraaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The presets' statistics page (DESIGN.md §10.6.1): its plates, its empty and loading states, the
 * back door, and the "Statistics" action that opens it from the presets page.
 *
 * The arithmetic behind the plates is pinned separately in [PresetStatisticsTest]; this class
 * checks that every instrument is actually composed, scrollable and reachable.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "fa-rIR-w411dp-h891dp-xxhdpi")
class PresetStatsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun state(empty: Boolean = false) = PresetStatsUiState(
        isLoading = false,
        stats = if (empty) PresetStatistics.Empty else statsFixturePresetStatistics(),
        surahNamesFa = statsFixtureSurahNamesFa,
        surahNamesEn = statsFixtureSurahNamesEn,
    )

    private fun stage(
        language: AppLanguage = AppLanguage.PERSIAN,
        content: @Composable () -> Unit,
    ) {
        composeRule.setContent {
            LocalizedApp(language) {
                HawraaTheme(themeMode = ThemeMode.LIGHT) {
                    TestShell(selected = "settings") { content() }
                }
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun presets_page_statistics_action_opens_the_statistics_page() {
        var opened = 0
        stage {
            PresetsContent(
                state = PresetsUiState(loading = false),
                onBack = {},
                onOpenStats = { opened++ },
            )
        }

        composeRule.onNodeWithTag("presets_stats_open").assertIsDisplayed().performClick()
        assertEquals(1, opened)
        // The primary "new preset" action keeps its place beside it.
        composeRule.onNodeWithTag("presets_new").assertIsDisplayed()
    }

    @Test
    fun statistics_page_shows_every_plate_and_back_returns() {
        var backs = 0
        stage { PresetStatsContent(state = state(), onBack = { backs++ }) }

        composeRule.onNodeWithTag("preset_stats_hero").assertIsDisplayed()
        composeRule.onNodeWithTag("preset_stats_coverage_ring").assertIsDisplayed()

        val scroll = composeRule.onNodeWithTag("preset_stats_screen")
        val plates = listOf(
            0 to "preset_stats_hero",
            1 to "preset_stats_ring",
            2 to "preset_stats_echo",
            3 to "preset_stats_juz",
            4 to "preset_stats_presets",
        )
        plates.forEach { (index, tag) ->
            scroll.performScrollToIndex(index)
            composeRule.waitForIdle()
            composeRule.onNodeWithTag(tag).assertExists()
        }

        // The ring is the centrepiece: the chart and the two ends of the juz grid exist.
        scroll.performScrollToIndex(1)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("preset_stats_ring_chart").assertExists()
        scroll.performScrollToIndex(3)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("preset_stats_juz_1").assertExists()
        composeRule.onNodeWithTag("preset_stats_juz_30").assertExists()

        // Every preset with coverage gets a row, archived ones included.
        scroll.performScrollToIndex(4)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("preset_stats_preset_tahajjud").assertExists()
        composeRule.onNodeWithTag("preset_stats_preset_review").assertExists()
        composeRule.onNodeWithTag("preset_stats_preset_old").assertExists()

        composeRule.onNodeWithContentDescription("بازگشت").performClick()
        assertEquals(1, backs)
    }

    @Test
    fun statistics_hero_reads_the_fixture_totals_in_persian_digits() {
        stage { PresetStatsContent(state = state()) }

        // 186 covered verses, 42 repeated, 279 passes and 93 extra passes in the fixture.
        composeRule.onNodeWithTag("preset_stats_hero").assertExists()
        composeRule.onAllNodesWithText("۱۸۶").onFirst().assertIsDisplayed()

        composeRule.onNodeWithTag("preset_stats_screen").performScrollToIndex(1)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("۴۲").assertExists()
    }

    @Test
    fun statistics_empty_state_explains_how_the_map_is_built() {
        stage { PresetStatsContent(state = state(empty = true)) }

        composeRule.onNodeWithTag("preset_stats_empty").assertIsDisplayed()
        composeRule.onNodeWithText("هنوز آماری نیست").assertIsDisplayed()
        composeRule.onNodeWithTag("preset_stats_screen").assertDoesNotExist()
    }

    @Test
    fun statistics_loading_state_renders_no_empty_card_and_no_plates() {
        stage { PresetStatsContent(state = PresetStatsUiState()) }

        composeRule.onNodeWithTag("preset_stats_empty").assertDoesNotExist()
        composeRule.onNodeWithTag("preset_stats_screen").assertDoesNotExist()
        composeRule.onNodeWithTag("preset_stats_hero").assertDoesNotExist()
    }

    @Test
    fun statistics_page_speaks_english_when_the_app_does() {
        stage(language = AppLanguage.ENGLISH) { PresetStatsContent(state = state()) }

        composeRule.onNodeWithText("Recitation statistics").assertIsDisplayed()
        composeRule.onNodeWithTag("preset_stats_screen").performScrollToIndex(1)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Al-Baqarah").assertExists()
    }

    private fun scopedState(
        presetId: String,
        name: String,
        archived: Boolean = false,
    ) = PresetStatsUiState(
        isLoading = false,
        stats = statsFixturePresetStatisticsFor(presetId),
        surahNamesFa = statsFixtureSurahNamesFa,
        surahNamesEn = statsFixtureSurahNamesEn,
        scope = PresetStatsScope(presetId, name, PresetMode.AUTOMATIC, archived),
    )

    @Test
    fun scoped_page_shows_only_that_presets_plates_and_numbers() {
        stage { PresetStatsContent(state = scopedState("review", "مرور")) }

        // The header overline and the hero name the scope; 50 covered verses is "review"'s own
        // count, not the 186 of the whole ledger.
        composeRule.onNodeWithText("آمار این الگو").assertExists()
        composeRule.onNodeWithTag("preset_stats_scope_name").assertIsDisplayed()
        composeRule.onAllNodesWithText("۵۰").onFirst().assertIsDisplayed()
        composeRule.onNodeWithTag("preset_stats_journey").assertExists()

        val scroll = composeRule.onNodeWithTag("preset_stats_screen")
        val plates = listOf(
            0 to "preset_stats_hero",
            1 to "preset_stats_ring",
            2 to "preset_stats_echoes",
            3 to "preset_stats_echo",
            4 to "preset_stats_surahs",
            5 to "preset_stats_juz",
        )
        plates.forEach { (index, tag) ->
            scroll.performScrollToIndex(index)
            composeRule.waitForIdle()
            composeRule.onNodeWithTag(tag).assertExists()
        }
        // The cross-preset share plate has no meaning on a single-preset page.
        composeRule.onNodeWithTag("preset_stats_presets").assertDoesNotExist()

        // Echoes: the seven Fatihah verses at three passes lead, each row with its own tag.
        scroll.performScrollToIndex(2)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("preset_stats_echoes_1").assertExists()
        composeRule.onNodeWithText("فاتحه ۱").assertExists()

        // Surahs: the skyline chart and the completed-surah count (al-Fatihah alone).
        scroll.performScrollToIndex(4)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("preset_stats_surahs_chart").assertExists()
        composeRule.onNodeWithText("سوره‌های کامل: ۱").assertExists()
    }

    @Test
    fun scoped_page_explains_when_no_verse_was_repeated_yet() {
        val fresh = PresetStatisticsCalculator.of(
            presets = listOf(Preset(clientId = "fresh", name = "تازه")),
            entries = listOf(
                PresetAyahEntry(
                    presetClientId = "fresh",
                    progress = AyahProgress(
                        surah = 1,
                        ayah = 1,
                        globalAyah = 1,
                        page = 1,
                        plays = 1,
                        listenedSec = 20,
                        firstAt = 1_000,
                        lastAt = 1_000,
                        lastKind = "ayah",
                    ),
                ),
            ),
        )
        stage {
            PresetStatsContent(
                state = PresetStatsUiState(
                    isLoading = false,
                    stats = fresh,
                    surahNamesFa = statsFixtureSurahNamesFa,
                    surahNamesEn = statsFixtureSurahNamesEn,
                    scope = PresetStatsScope("fresh", "تازه", PresetMode.AUTOMATIC, archived = false),
                ),
            )
        }

        composeRule.onNodeWithTag("preset_stats_screen").performScrollToIndex(2)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("preset_stats_echoes_empty").assertExists()
        composeRule.onNodeWithText("هنوز هیچ آیه‌ای دوبار خوانده نشده است").assertExists()

        composeRule.onNodeWithTag("preset_stats_screen").performScrollToIndex(4)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("هنوز هیچ سوره‌ای کامل نشده است").assertExists()
    }

    @Test
    fun scoped_page_speaks_english_when_the_app_does() {
        stage(language = AppLanguage.ENGLISH) {
            PresetStatsContent(state = scopedState("review", "مرور"))
        }

        // The header overlines are uppercased, so the scoped overline reads "PRESET STATISTICS".
        composeRule.onNodeWithText("PRESET STATISTICS").assertExists()
        composeRule.onNodeWithTag("preset_stats_screen").performScrollToIndex(2)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Most returned verses").assertExists()
        composeRule.onNodeWithText("Al-Fatihah 1").assertExists()
    }

    private fun historyRow(mode: PresetMode, presetId: String?): HistoryRow {
        val sitting = PresetSitting(
            clientId = "row",
            presetClientId = presetId,
            presetName = "مرور",
            startedAt = 1_700_000_000_000L,
            endedAt = 1_700_000_600_000L,
            activeSec = 600,
            fromSurah = 2,
            fromAyah = 1,
            toSurah = 2,
            toAyah = 5,
            fromPage = 3,
            toPage = 3,
            ayahsCompleted = 5,
            stepsCompleted = 5,
            playCount = 1,
            pauseCount = 0,
            lastEventAt = 1_700_000_600_000L,
            status = PresetSittingStatus.FINALIZED,
            reciterName = "عبدالباسط",
            speed = 1.25f,
            mode = mode,
            conditions = PlaybackConditions(),
            completed = true,
            markedManually = false,
        )
        return HistoryRow(
            key = "row",
            surahNameFa = "بقره",
            surahNameEn = "Al-Baqarah",
            ayahSpan = "۱–۵",
            startedAt = 1_700_000_000_000L,
            durationSec = 600,
            completed = true,
            marked = false,
            mode = mode,
            presetName = "مرور",
            conditions = PlaybackConditions(),
            reciterName = "عبدالباسط",
            speed = 1.25f,
            fromSurah = 2,
            fromAyah = 1,
            toSurah = 2,
            toAyah = 5,
            fromPage = 3,
            toPage = 3,
            pages = 1,
            sitting = sitting,
        )
    }

    private fun stageSheet(content: @Composable () -> Unit) {
        composeRule.setContent {
            LocalizedApp(AppLanguage.PERSIAN) {
                HawraaTheme(themeMode = ThemeMode.LIGHT) {
                    Box(Modifier.fillMaxSize()) { content() }
                }
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun history_record_opens_that_presets_statistics_for_an_automatic_sitting() {
        var opened: String? = null
        stageSheet {
            HistoryDetailSheet(
                row = historyRow(PresetMode.AUTOMATIC, "review"),
                onDismiss = {},
                onResume = {},
                onDelete = {},
                onOpenPresetStats = { opened = it },
            )
        }

        composeRule.onNodeWithTag("history_detail_stats").assertIsDisplayed().performClick()
        assertEquals("review", opened)
    }

    @Test
    fun history_record_opens_that_presets_statistics_for_a_manual_sitting() {
        var opened: String? = "unset"
        stageSheet {
            HistoryDetailSheet(
                row = historyRow(PresetMode.MANUAL, "hifz"),
                onDismiss = {},
                onResume = {},
                onDelete = {},
                onOpenPresetStats = { opened = it },
            )
        }

        // Every record has the door: a manual preset's page is built from its sittings.
        composeRule.onNodeWithTag("history_detail_stats").assertIsDisplayed().performClick()
        assertEquals("hifz", opened)
        composeRule.onNodeWithTag("history_detail_footer").assertExists()
    }

    @Test
    fun history_record_opens_the_all_presets_page_when_the_sitting_has_no_preset() {
        var opened: String? = "unset"
        stageSheet {
            HistoryDetailSheet(
                row = historyRow(PresetMode.AUTOMATIC, null),
                onDismiss = {},
                onResume = {},
                onDelete = {},
                onOpenPresetStats = { opened = it },
            )
        }

        // A preset deleted while the session was open leaves no id to scope by; the pill still
        // shows and asks for the all-presets page (a null id) rather than being absent.
        composeRule.onNodeWithTag("history_detail_stats").assertIsDisplayed().performClick()
        assertEquals(null, opened)
    }

    private fun manualState() = PresetStatsUiState(
        isLoading = false,
        stats = statsFixtureManualStatistics(),
        surahNamesFa = statsFixtureSurahNamesFa,
        surahNamesEn = statsFixtureSurahNamesEn,
        scope = PresetStatsScope("hifz", "حفظ صفحه", PresetMode.MANUAL, archived = false),
        derivedFromSittings = true,
    )

    @Test
    fun scoped_manual_preset_page_charts_its_sittings_and_says_so() {
        stage { PresetStatsContent(state = manualState()) }

        // The hero names the manual preset and its 37 covered verses (7 + 30).
        composeRule.onNodeWithTag("preset_stats_scope_name").assertIsDisplayed()
        composeRule.onAllNodesWithText("۳۷").onFirst().assertIsDisplayed()
        composeRule.onNodeWithText("آمار این الگو").assertExists()

        val scroll = composeRule.onNodeWithTag("preset_stats_screen")
        // Echoes: 2:18, 2:19 and 2:20 are the three verses read twice.
        scroll.performScrollToIndex(2)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("preset_stats_echoes_${AyahNumbering.globalAyah(2, 18)}").assertExists()
        composeRule.onNodeWithText("بقره ۱۸").assertExists()

        // Surahs: al-Fatihah is complete (7/7), al-Baqarah is not (30/286).
        scroll.performScrollToIndex(4)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("preset_stats_surahs_chart").assertExists()
        composeRule.onNodeWithText("سوره‌های کامل: ۱").assertExists()

        // The footnote names the source: a manual preset's sittings, not the ledger.
        scroll.performScrollToIndex(6)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("این الگو دستی است", substring = true).assertExists()
    }

    @Test
    fun scoped_manual_empty_state_speaks_of_manual_sessions() {
        stage {
            PresetStatsContent(
                state = PresetStatsUiState(
                    isLoading = false,
                    stats = PresetStatistics.Empty,
                    scope = PresetStatsScope("hifz", "حفظ صفحه", PresetMode.MANUAL, archived = false),
                ),
            )
        }

        composeRule.onNodeWithTag("preset_stats_empty").assertIsDisplayed()
        composeRule.onNodeWithText("نشست دستی", substring = true).assertExists()
    }
}
