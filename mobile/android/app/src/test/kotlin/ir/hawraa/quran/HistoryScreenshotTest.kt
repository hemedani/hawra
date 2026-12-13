package ir.hawraa.quran

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import ir.hawraa.quran.domain.AppLanguage
import ir.hawraa.quran.domain.ThemeMode
import ir.hawraa.quran.domain.audio.PlaybackConditions
import ir.hawraa.quran.domain.preset.PresetMode
import ir.hawraa.quran.domain.preset.PresetSitting
import ir.hawraa.quran.domain.preset.PresetSittingStatus
import ir.hawraa.quran.ui.LocalizedApp
import ir.hawraa.quran.ui.screens.history.ALL_SEGMENT
import ir.hawraa.quran.ui.screens.history.HistoryContent
import ir.hawraa.quran.ui.screens.history.HistoryDay
import ir.hawraa.quran.ui.screens.history.HistoryRow
import ir.hawraa.quran.ui.screens.history.HistorySegment
import ir.hawraa.quran.ui.screens.history.HistoryUiState
import ir.hawraa.quran.ui.theme.HawraaTheme
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Screenshots of the History screen, in both themes and both locales.
 *
 * The seeded state is the shape the screen actually gets after D121: a segment rail with one
 * pattern of each mode plus the unfiltered entry, and **pattern rows only** — browsing the mushaf
 * no longer produces a row, so there is no plain reading row to draw.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "fa-rIR-w411dp-h891dp-xxhdpi")
class HistoryScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun at(day: LocalDate, hour: Int): Long =
        day.atTime(hour, 30).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private val today = LocalDate.now()

    private fun presetRow(
        key: String,
        presetName: String,
        mode: PresetMode,
        startedAt: Long,
        durationSec: Int,
        marked: Boolean = false,
        fromAyah: Int = 1,
        toAyah: Int = 5,
        conditions: PlaybackConditions? = PlaybackConditions(),
    ) = HistoryRow(
        key = key,
        surahNameFa = "بقره",
        surahNameEn = "Al-Baqarah",
        ayahSpan = "$fromAyah\u2013$toAyah",
        startedAt = startedAt,
        durationSec = durationSec,
        completed = true,
        marked = marked,
        mode = mode,
        presetName = presetName,
        conditions = conditions,
        reciterName = "عبدالباسط",
        speed = 1.25f,
        fromSurah = 2,
        fromAyah = fromAyah,
        toSurah = 2,
        toAyah = toAyah,
        fromPage = 3,
        toPage = 4,
        pages = 2,
        sitting = PresetSitting(
            clientId = key,
            presetClientId = if (mode.isManual) "hifz" else "tahajjud",
            presetName = presetName,
            startedAt = startedAt,
            endedAt = startedAt + durationSec * 1_000L,
            activeSec = durationSec,
            fromSurah = 2,
            fromAyah = fromAyah,
            toSurah = 2,
            toAyah = toAyah,
            fromPage = 3,
            toPage = 4,
            lastEventAt = startedAt + durationSec * 1_000L,
            status = PresetSittingStatus.FINALIZED,
            reciterName = "عبدالباسط",
            speed = 1.25f,
            mode = mode,
            conditions = conditions ?: PlaybackConditions(),
            completed = true,
            markedManually = marked,
        ),
    )

    private fun state() = HistoryUiState(
        isLoading = false,
        segments = listOf(
            HistorySegment(ALL_SEGMENT, null, null, 4),
            HistorySegment("tahajjud", "تهجد", PresetMode.AUTOMATIC, 2),
            HistorySegment("hifz", "حفظ صفحه", PresetMode.MANUAL, 2),
        ),
        selected = ALL_SEGMENT,
        totalSeconds = 3 * 3600 + 24 * 60,
        pagesTouched = 8,
        streakDays = 4,
        totalSessions = 4,
        days = listOf(
            HistoryDay(
                day = today,
                durationSec = 1_920,
                rows = listOf(
                    presetRow(
                        key = "a",
                        presetName = "تهجد",
                        mode = PresetMode.AUTOMATIC,
                        startedAt = at(today, 21),
                        durationSec = 1_020,
                    ),
                    presetRow(
                        key = "b",
                        presetName = "حفظ صفحه",
                        mode = PresetMode.MANUAL,
                        startedAt = at(today, 19),
                        durationSec = 240,
                        marked = true,
                        fromAyah = 17,
                        toAyah = 24,
                        conditions = PlaybackConditions(
                            ambientTone = "rain",
                            ambientLevel = 40,
                            volume = 80,
                            enhancerEnabled = true,
                            enhancerBassDb = 3.0,
                        ),
                    ),
                ),
            ),
            HistoryDay(
                day = today.minusDays(1),
                durationSec = 640,
                rows = listOf(
                    presetRow(
                        key = "c",
                        presetName = "تهجد",
                        mode = PresetMode.AUTOMATIC,
                        startedAt = at(today.minusDays(1), 20),
                        durationSec = 640,
                        fromAyah = 1,
                        toAyah = 7,
                    ),
                ),
            ),
            HistoryDay(
                day = today.minusDays(3),
                durationSec = 210,
                rows = listOf(
                    presetRow(
                        key = "d",
                        presetName = "حفظ صفحه",
                        mode = PresetMode.MANUAL,
                        startedAt = at(today.minusDays(3), 18),
                        durationSec = 210,
                        marked = true,
                        fromAyah = 8,
                        toAyah = 12,
                    ),
                ),
            ),
        ),
    )

    private fun capture(name: String) {
        composeRule.waitForIdle()
        val bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, name).outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    private fun stage(language: AppLanguage, theme: ThemeMode, name: String) {
        composeRule.setContent {
            LocalizedApp(language) {
                HawraaTheme(themeMode = theme) {
                    TestShell(selected = "history") {
                        HistoryContent(state = state())
                    }
                }
            }
        }
        capture(name)
    }

    @Test
    fun history_light_fa() = stage(
        language = AppLanguage.PERSIAN,
        theme = ThemeMode.LIGHT,
        name = "history-light-fa.png",
    )

    @Test
    fun history_dark_fa() = stage(
        language = AppLanguage.PERSIAN,
        theme = ThemeMode.DARK,
        name = "history-dark-fa.png",
    )

    @Test
    fun history_light_en() = stage(
        language = AppLanguage.ENGLISH,
        theme = ThemeMode.LIGHT,
        name = "history-light-en.png",
    )

    @Test
    fun history_dark_en() = stage(
        language = AppLanguage.ENGLISH,
        theme = ThemeMode.DARK,
        name = "history-dark-en.png",
    )

    /**
     * Arabic is a shipped locale, not a translation of convenience: this capture is the one the
     * in-app guide shows on an Arabic phone, so a key that fell back to Persian would be visible
     * inside the help page itself.
     */
    @Test
    fun history_light_ar() = stage(
        language = AppLanguage.ARABIC,
        theme = ThemeMode.LIGHT,
        name = "history-light-ar.png",
    )
}
