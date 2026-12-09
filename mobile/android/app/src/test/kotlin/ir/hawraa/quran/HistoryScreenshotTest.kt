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
import ir.hawraa.quran.ui.LocalizedApp
import ir.hawraa.quran.ui.screens.history.ALL_SEGMENT
import ir.hawraa.quran.ui.screens.history.HistoryContent
import ir.hawraa.quran.ui.screens.history.HistoryDay
import ir.hawraa.quran.ui.screens.history.HistoryKind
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
 * The seeded state is the shape the screen actually gets after round 11: a segment rail with one
 * pattern of each mode plus the unfiltered entry, pattern rows that carry their sound, and a plain
 * reading row that carries none. A screenshot with only reading rows would not exercise the parts
 * this round added.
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
        completed: Boolean,
        marked: Boolean = false,
        fromAyah: Int = 1,
        toAyah: Int = 5,
        conditions: PlaybackConditions? = PlaybackConditions(),
    ) = HistoryRow(
        key = key,
        kind = HistoryKind.PRESET,
        surahNameFa = "بقره",
        surahNameEn = "Al-Baqarah",
        ayahSpan = "$fromAyah\u2013$toAyah",
        startedAt = startedAt,
        durationSec = durationSec,
        completed = completed,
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
        sitting = null,
        readingClientId = null,
    )

    private fun readingRow(key: String, startedAt: Long, durationSec: Int, completed: Boolean) =
        HistoryRow(
            key = key,
            kind = HistoryKind.READING,
            surahNameFa = "فاتحه",
            surahNameEn = "Al-Fatihah",
            ayahSpan = "1\u20137",
            startedAt = startedAt,
            durationSec = durationSec,
            completed = completed,
            marked = false,
            mode = null,
            presetName = null,
            conditions = null,
            reciterName = null,
            speed = 1f,
            fromSurah = 1,
            fromAyah = 1,
            toSurah = 1,
            toAyah = 7,
            fromPage = 1,
            toPage = 1,
            pages = 1,
            sitting = null,
            readingClientId = key,
        )

    private fun state() = HistoryUiState(
        isLoading = false,
        segments = listOf(
            HistorySegment(ALL_SEGMENT, null, null, 4),
            HistorySegment("tahajjud", "تهجد", PresetMode.AUTOMATIC, 2),
            HistorySegment("hifz", "حفظ صفحه", PresetMode.MANUAL, 1),
        ),
        selected = ALL_SEGMENT,
        totalSeconds = 3 * 3600 + 24 * 60,
        pagesTouched = 5,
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
                        completed = true,
                    ),
                    presetRow(
                        key = "b",
                        presetName = "حفظ صفحه",
                        mode = PresetMode.MANUAL,
                        startedAt = at(today, 19),
                        durationSec = 240,
                        completed = true,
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
                rows = listOf(readingRow("c", at(today.minusDays(1), 20), 640, true)),
            ),
            HistoryDay(
                day = today.minusDays(3),
                durationSec = 210,
                rows = listOf(readingRow("d", at(today.minusDays(3), 18), 210, false)),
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
}
