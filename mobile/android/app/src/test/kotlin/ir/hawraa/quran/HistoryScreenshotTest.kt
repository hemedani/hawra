package ir.hawraa.quran

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import ir.hawraa.quran.domain.AppLanguage
import ir.hawraa.quran.domain.ThemeMode
import ir.hawraa.quran.domain.audio.PlaybackConditions
import ir.hawraa.quran.domain.preset.PresetMode
import ir.hawraa.quran.domain.preset.PresetSitting
import ir.hawraa.quran.domain.preset.PresetSittingStatus
import ir.hawraa.quran.ui.LocalizedApp
import ir.hawraa.quran.ui.components.AmbientCanvas
import ir.hawraa.quran.ui.screens.history.ALL_SEGMENT
import ir.hawraa.quran.ui.screens.history.HistoryContent
import ir.hawraa.quran.ui.screens.history.HistoryDay
import ir.hawraa.quran.ui.screens.history.HistoryDetailSheet
import ir.hawraa.quran.ui.screens.history.HistoryRow
import ir.hawraa.quran.ui.screens.history.HistorySegment
import ir.hawraa.quran.ui.screens.history.HistoryUiState
import ir.hawraa.quran.ui.theme.HawraaGeometry
import ir.hawraa.quran.ui.theme.HawraaTheme
import ir.hawraa.quran.ui.theme.LocalMotionPreference
import ir.hawraa.quran.ui.theme.MotionPreference
import java.io.File
import kotlin.math.roundToInt
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertTrue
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
        reciterName: String = "عبدالباسط",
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
        reciterName = reciterName,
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
            reciterName = reciterName,
            speed = 1.25f,
            mode = mode,
            conditions = conditions ?: PlaybackConditions(),
            completed = true,
            markedManually = marked,
        ),
    )

    private fun state(isSyncing: Boolean = false) = HistoryUiState(
        isLoading = false,
        isSyncing = isSyncing,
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

    private fun syncingPlate(language: AppLanguage, theme: ThemeMode, name: String) {
        composeRule.setContent {
            LocalizedApp(language) {
                HawraaTheme(themeMode = theme) {
                    TestShell(selected = "history") {
                        HistoryContent(state = state(isSyncing = true))
                    }
                }
            }
        }
        composeRule.onNodeWithTag("history_syncing").assertIsDisplayed()
        capture(name)
    }

    @Test
    fun history_syncing_with_rows_light_fa() =
        syncingPlate(AppLanguage.PERSIAN, ThemeMode.LIGHT, "history-syncing-light-fa.png")

    @Test
    fun history_syncing_with_rows_dark_en() =
        syncingPlate(AppLanguage.ENGLISH, ThemeMode.DARK, "history-syncing-dark-en.png")

    @Test
    fun history_empty_while_syncing_shows_the_loader_not_the_empty_line() {
        composeRule.setContent {
            LocalizedApp(AppLanguage.PERSIAN) {
                HawraaTheme(themeMode = ThemeMode.LIGHT) {
                    TestShell(selected = "history") {
                        HistoryContent(
                            state = HistoryUiState(isLoading = false, isSyncing = true),
                        )
                    }
                }
            }
        }
        composeRule.onNodeWithTag("history_syncing").assertIsDisplayed()
        composeRule.onAllNodesWithText("هنوز تاریخچه‌ای ثبت نشده است").assertCountEquals(0)
        capture("history-syncing-empty-fa.png")
    }

    // ── The session record ────────────────────────────────────────────────────────────────
    //
    // The guide's history chapter promises that a row's record is frozen — the reciter, speed,
    // ambient bed, volume and enhancer curve *as they were that day* — so its plate has to be the
    // sheet, not the list. `HistoryDetailSheet` lives in a `ModalBottomSheet`, which draws into its
    // own window: a root capture photographs the History list behind it and the sheet is simply
    // absent. The capture therefore targets the dialog's own node.

    /**
     * The completed, manually-sealed sitting with every recorded condition set.
     *
     * The preset name is the one field a guide plate would otherwise leak: it is *user data*, so it
     * is never translated at runtime, and a single fixed name would put a Persian preset on the
     * English and Arabic plates. Naming it per language is what a reader in that language would
     * have typed.
     */
    private fun detailRow(language: AppLanguage): HistoryRow = presetRow(
        key = "detail",
        presetName = when (language) {
            AppLanguage.PERSIAN -> "حفظ صفحه"
            AppLanguage.ARABIC -> "حفظ الصفحة"
            AppLanguage.ENGLISH, AppLanguage.SYSTEM -> "Memorising the page"
        },
        mode = PresetMode.MANUAL,
        startedAt = at(today, 19),
        durationSec = 1_040,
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
        // The catalog spells every reciter twice and the app picks by language
        // (`Reciter.displayName(persian)`: Persian gets `nameFa`, English *and* Arabic get
        // `nameEn`). A single Arabic string here would put a Persian-only name on the English
        // and Arabic plates, which is not a state the app can actually be in.
        reciterName = when (language) {
            AppLanguage.PERSIAN -> "عبدالباسط عبدالصمد"
            AppLanguage.ENGLISH, AppLanguage.ARABIC, AppLanguage.SYSTEM -> "Abdul Basit Abdulsamad"
        },
    )

    private fun detailPlate(language: AppLanguage, name: String, automatic: Boolean = false) {
        composeRule.setContent {
            LocalizedApp(language) {
                HawraaTheme(themeMode = ThemeMode.LIGHT) {
                    Box(Modifier.fillMaxSize()) {
                        AmbientCanvas()
                        CompositionLocalProvider(
                            LocalMotionPreference provides MotionPreference.Reduced,
                        ) {
                            HistoryDetailSheet(
                                row = if (automatic) {
                                    presetRow(
                                        key = "detail-auto",
                                        presetName = when (language) {
                                            AppLanguage.PERSIAN -> "تهجد"
                                            AppLanguage.ARABIC -> "تهجد"
                                            AppLanguage.ENGLISH, AppLanguage.SYSTEM -> "Tahajjud"
                                        },
                                        mode = PresetMode.AUTOMATIC,
                                        startedAt = at(today, 21),
                                        durationSec = 1_500,
                                    )
                                } else {
                                    detailRow(language)
                                },
                                onDismiss = {},
                                onResume = {},
                                onDelete = {},
                            )
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        // The record must be the record: the sheet names the pattern twice (its title and the
        // first fact), which is exactly why this is an existence check on the dialog rather than
        // a text match — the capture is the gate, this only proves the window was composed.
        composeRule.onNode(isDialog()).assertExists()
        // Round 26: the record names its start and end page, and the resume footer is pinned
        // below the scrolling facts.
        composeRule.onNodeWithTag("history_detail_from_page").assertExists()
        composeRule.onNodeWithTag("history_detail_to_page").assertExists()
        composeRule.onNodeWithTag("history_detail_footer").assertExists()
        val sheet = composeRule.onNodeWithTag("glass_sheet").fetchSemanticsNode().boundsInRoot
        val body = composeRule.onNodeWithTag("history_detail_body").fetchSemanticsNode().boundsInRoot
        val footer = composeRule.onNodeWithTag("history_detail_footer").fetchSemanticsNode().boundsInRoot
        // The facts scroll; the footer is its sibling and sits below them, never inside the scroll.
        assertTrue("the footer must sit below the scrolling facts", footer.top >= body.bottom - 1f)
        val bitmap = composeRule.onNode(isDialog()).captureToImage().asAndroidBitmap()
        val cropped = cropToRecord(bitmap, body.top, sheet.bottom)
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, name).outputStream().use {
            cropped.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    /**
     * The record, not the window around it.
     *
     * Two crops in one. A dialog window is the whole screen and everything the sheet does not
     * cover is a translucent scrim, so an uncropped capture is two-thirds void — the sheet's own
     * rect (`glass_sheet`) is the only honest bottom edge, and measuring it beats guessing from
     * pixel colours. Then the sheet's header is dropped in favour of its body (`history_detail_body`):
     * the nine facts and the two actions are taller than a plate holds, the header's title is the
     * preset name that the first fact already repeats, and a plate that showed the header would
     * push «replay» off its own bottom edge — the one thing this plate exists to show.
     *
     * If the body is still taller than a plate, the *tail* is kept rather than the head, because
     * the actions are drawn last: a fact trimmed off the front is still described in the prose
     * above the plate, while a clipped action is a plate that contradicts its own caption.
     */
    private fun cropToRecord(bitmap: Bitmap, bodyTop: Float, sheetBottom: Float): Bitmap {
        val head = bodyTop.roundToInt().coerceIn(0, bitmap.height - 1)
        val bottom = sheetBottom.roundToInt().coerceIn(head + 1, bitmap.height)
        val plateHeight = (bitmap.width / HawraaGeometry().guide.shotAspect).roundToInt()
        val top = if (bottom - head > plateHeight) bottom - plateHeight else head
        return Bitmap.createBitmap(bitmap, 0, top, bitmap.width, bottom - top)
    }

    @Test
    fun history_detail_light_fa() =
        detailPlate(AppLanguage.PERSIAN, "history-detail-light-fa.png")

    @Test
    fun history_detail_light_en() =
        detailPlate(AppLanguage.ENGLISH, "history-detail-light-en.png")

    @Test
    fun history_detail_light_ar() =
        detailPlate(AppLanguage.ARABIC, "history-detail-light-ar.png")

    @Test
    fun history_detail_auto_light_fa() =
        detailPlate(AppLanguage.PERSIAN, "history-detail-auto-light-fa.png", automatic = true)

    @Test
    fun history_detail_auto_light_en() =
        detailPlate(AppLanguage.ENGLISH, "history-detail-auto-light-en.png", automatic = true)
}
