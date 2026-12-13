package ir.hawraa.quran

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import ir.hawraa.quran.data.local.DownloadBatch
import ir.hawraa.quran.data.local.EditionHolding
import ir.hawraa.quran.domain.AppLanguage
import ir.hawraa.quran.domain.ThemeMode
import ir.hawraa.quran.domain.download.DoneVerse
import ir.hawraa.quran.domain.download.DownloadRange
import ir.hawraa.quran.domain.download.DownloadScope
import ir.hawraa.quran.domain.download.EditionGranularity
import ir.hawraa.quran.domain.download.EditionInfo
import ir.hawraa.quran.domain.download.RangeUnit
import ir.hawraa.quran.domain.download.ReciterInfo
import ir.hawraa.quran.domain.download.ResolvedRange
import ir.hawraa.quran.domain.download.VerseCoverage
import ir.hawraa.quran.domain.download.VerseSpan
import ir.hawraa.quran.domain.media.MediaContentType
import ir.hawraa.quran.domain.media.MediaEdition
import ir.hawraa.quran.domain.quran.ContentLayer
import ir.hawraa.quran.domain.quran.ContentPackEntry
import ir.hawraa.quran.domain.quran.LayerKind
import ir.hawraa.quran.ui.LocalizedApp
import ir.hawraa.quran.ui.screens.downloads.DownloadNotice
import ir.hawraa.quran.ui.screens.downloads.DownloadsContent
import ir.hawraa.quran.ui.screens.downloads.DownloadsTab
import ir.hawraa.quran.ui.screens.downloads.DownloadsUiState
import ir.hawraa.quran.ui.screens.downloads.MediaSheetContent
import ir.hawraa.quran.ui.screens.downloads.VoiceSheetContent
import ir.hawraa.quran.ui.theme.HawraaTheme
import ir.hawraa.quran.ui.theme.LocalGlassColors
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders the downloads screen on the JVM into `app/build/screenshots/`.
 *
 * This screen is the one most likely to break in translation — a reciter name, a Persian digit run
 * and a byte-size unit share a line — and it is now two screens in one: a library of what is on the
 * device and a catalogue of what exists to fetch. Both tabs are captured in both themes and both
 * locales, plus the voice sheet with a span that is already half on disk, because "۲۸۶ آیه از قبل
 * روی این دستگاه است" is the line that stops a reader re-downloading al-Baqarah.
 *
 * The sheet body is composed directly rather than through [ir.hawraa.quran.ui.components.GlassSheet]
 * (plan 07 AD25): no test in this repo renders a dialog window, and a root capture would miss one.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "fa-rIR-w411dp-h891dp-xxhdpi")
class DownloadsScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val reciters = listOf(
        ReciterInfo(
            key = "parhizgar",
            nameFa = "شهریار پرهیزگار",
            nameEn = "Shahriar Parhizgar",
            countryCode = "IR",
            sortOrder = 10,
            editions = listOf(
                edition("parhizgar", "parhizgar-murattal-ayah-48", "murattal", 48, default = true),
            ),
        ),
        ReciterInfo(
            key = "minshawi",
            nameFa = "محمد صدیق منشاوی",
            nameEn = "Mohamed Siddiq al-Minshawi",
            countryCode = "EG",
            sortOrder = 20,
            editions = listOf(
                edition("minshawi", "minshawi-murattal-ayah-128", "murattal", 128, default = true),
                edition("minshawi", "minshawi-mujawwad-ayah-192", "mujawwad", 192),
            ),
        ),
        ReciterInfo(
            key = "shakernejad",
            nameFa = "حامد شاکرنژاد",
            nameEn = "Hamed Shakernejad",
            countryCode = "IR",
            sortOrder = 30,
            editions = listOf(edition("shakernejad", "shakernejad-tartil-ayah-64", "tartil", 64)),
        ),
        ReciterInfo(
            key = "sudais",
            nameFa = "عبدالرحمن السدیس",
            nameEn = "Abdurrahman as-Sudais",
            countryCode = "SA",
            sortOrder = 40,
            editions = listOf(edition("sudais", "sudais-murattal-ayah-64", "murattal", 64)),
        ),
    )

    private val batches = listOf(
        DownloadBatch(
            scopeKey = "surah-2",
            editionKey = "parhizgar-murattal-ayah-48",
            reciterKey = "parhizgar",
            total = 286,
            done = 286,
            failed = 0,
            bytes = 12L * 1024 * 1024,
        ),
        DownloadBatch(
            scopeKey = "surah-18",
            editionKey = "minshawi-murattal-ayah-128",
            reciterKey = "minshawi",
            total = 110,
            done = 74,
            failed = 0,
            bytes = 9L * 1024 * 1024,
        ),
        DownloadBatch(
            scopeKey = "range-2:255-3:5",
            editionKey = "sudais-murattal-ayah-64",
            reciterKey = "sudais",
            total = 36,
            done = 30,
            failed = 6,
            bytes = 4L * 1024 * 1024,
        ),
    )

    private val holdings = listOf(
        EditionHolding("parhizgar-murattal-ayah-48", "parhizgar", 286, 12L * 1024 * 1024),
        EditionHolding("minshawi-murattal-ayah-128", "minshawi", 74, 9L * 1024 * 1024),
        EditionHolding("sudais-murattal-ayah-64", "sudais", 30, 4L * 1024 * 1024),
    )

    private val mediaEditions = listOf(
        spokenEdition(
            "ansarian-guya-ayah-mobin",
            MediaContentType.TRANSLATION,
            "ترجمهٔ گویای انصاریان",
            "Ansarian — spoken translation",
        ),
        spokenEdition(
            "fooladvand-guya-ayah-mobin",
            MediaContentType.TRANSLATION,
            "ترجمهٔ گویای فولادوند",
            "Fooladvand — spoken translation",
        ),
    )

    private val textPacks = listOf(
        textPack(
            key = "fa.fooladvand",
            kind = LayerKind.TRANSLATION,
            nameFa = "ترجمه فولادوند",
            nameEn = "Fooladvand (Persian)",
            bytes = 1_389_118L,
            license = "Tanzil translation download terms",
        ),
        textPack(
            key = "ar.muyassar",
            kind = LayerKind.TAFSIR,
            nameFa = "تفسیر بسیار ساده (عربی)",
            nameEn = "Tafsir Muyassar (Arabic)",
            bytes = 1_937_811L,
            license = "King Fahd Complex",
        ),
    )

    /** Everything the device holds: the library tab. */
    private fun libraryState(notice: DownloadNotice? = null) = DownloadsUiState(
        loading = false,
        tab = DownloadsTab.LIBRARY,
        tabChosen = true,
        reciters = reciters,
        batches = batches,
        holdings = holdings,
        totalBytes = 25L * 1024 * 1024,
        pendingFiles = 36,
        freeBytes = 48L * 1024 * 1024 * 1024,
        pageCount = 604,
        notice = notice,
    )

    /** The catalogue to browse: the voices tab. */
    private fun voicesState(query: String = "", region: String? = null) = DownloadsUiState(
        loading = false,
        tab = DownloadsTab.VOICES,
        tabChosen = true,
        query = query,
        region = region,
        reciters = reciters,
        holdings = holdings,
        totalBytes = 25L * 1024 * 1024,
        freeBytes = 48L * 1024 * 1024 * 1024,
        pageCount = 604,
    )

    /**
     * One voice's sheet, mid-pick: surahs 2–5 of Minshawi's murattal, with al-Baqarah already held.
     *
     * The resolved span and the coverage are what the view model would have computed from the
     * bundled mushaf and the `downloads` table; a screenshot test has no reason to load 604 pages,
     * but leaving them empty would render a disabled button and "۰ آیه", which is not the screen
     * under test.
     */
    private fun sheetState() = DownloadsUiState(
        loading = false,
        tab = DownloadsTab.VOICES,
        tabChosen = true,
        reciters = reciters,
        openReciterKey = "minshawi",
        style = "murattal",
        unit = RangeUnit.SURAH,
        range = DownloadRange(RangeUnit.SURAH, from = 2, to = 5),
        resolved = ResolvedRange(
            scope = DownloadScope.Range(2, 1, 5, 120),
            span = VerseSpan(2, 1, 5, 120),
            ayahs = 782,
        ),
        coverage = VerseCoverage.of((1..286).map { DoneVerse(2, it, 44_000L) }),
        holdings = holdings,
        totalBytes = 25L * 1024 * 1024,
        freeBytes = 48L * 1024 * 1024 * 1024,
        pageCount = 604,
    )

    /** The bundled translation layers a fresh device carries (plan 10): Ansarian + Maleki. */
    private fun textLayer(key: String, nameFa: String, nameEn: String, kind: LayerKind = LayerKind.TRANSLATION) =
        ContentLayer(key, kind, nameFa, nameEn, if (kind == LayerKind.TAFSIR) "ar" else "fa")

    private val bundledTextLayers = listOf(
        textLayer("fa.ansarian", "ترجمه انصاریان", "Ansarian (Persian)"),
        textLayer("fa.maleki", "ترجمهٔ خواندنی ملکی", "Maleki (Persian)"),
    )

    /** The spoken-media tab: translations and tafsir, each its own card (plan 08 AD17). */
    private fun mediaState() = DownloadsUiState(
        loading = false,
        tab = DownloadsTab.MEDIA,
        tabChosen = true,
        mediaEditions = mediaEditions,
        translationLayers = bundledTextLayers,
        freeBytes = 48L * 1024 * 1024 * 1024,
        pageCount = 604,
    )

    /** The MEDIA tab with written packs: one installed, one still to fetch (plan 10 MD6). */
    private fun writtenState(
        installed: Set<String> = emptySet(),
        busy: String? = null,
    ): DownloadsUiState {
        // An installed pack is already merged into the content layers; a downloadable one is not.
        val installedTranslationLayers = textPacks
            .filter { it.kind == LayerKind.TRANSLATION && it.key in installed }
            .map { textLayer(it.key, it.nameFa, it.nameEn) }
        val installedTafsirLayers = textPacks
            .filter { it.kind == LayerKind.TAFSIR && it.key in installed }
            .map { textLayer(it.key, it.nameFa, it.nameEn, LayerKind.TAFSIR) }
        return DownloadsUiState(
            loading = false,
            tab = DownloadsTab.MEDIA,
            tabChosen = true,
            mediaEditions = mediaEditions,
            textPacks = textPacks,
            installedPacks = installed,
            busyPack = busy,
            translationLayers = bundledTextLayers + installedTranslationLayers,
            tafsirLayers = installedTafsirLayers,
            freeBytes = 48L * 1024 * 1024 * 1024,
            pageCount = 604,
        )
    }

    /** One spoken edition's sheet, mid-pick: surahs 2–5 with al-Baqarah already narrated. */
    private fun mediaSheetState() = DownloadsUiState(
        loading = false,
        tab = DownloadsTab.MEDIA,
        tabChosen = true,
        mediaEditions = mediaEditions,
        openMediaKey = "ansarian-guya-ayah-mobin",
        unit = RangeUnit.SURAH,
        range = DownloadRange(RangeUnit.SURAH, from = 2, to = 5),
        resolved = ResolvedRange(
            scope = DownloadScope.Range(2, 1, 5, 120),
            span = VerseSpan(2, 1, 5, 120),
            ayahs = 782,
        ),
        coverage = VerseCoverage.of((1..286).map { DoneVerse(2, it, 44_000L) }),
        totalBytes = 25L * 1024 * 1024,
        freeBytes = 48L * 1024 * 1024 * 1024,
        pageCount = 604,
    )

    private fun capture(name: String) {
        // The list cards enter with `oceanEntrance`, whose first frame is fully transparent. A
        // capture taken before the entrance settles photographs a blank list, which is not a screen
        // the app ever shows — so the clock is advanced past the stagger before the shutter.
        composeRule.mainClock.advanceTimeBy(1_200)
        composeRule.waitForIdle()
        val bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, name).outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    private fun stage(
        language: AppLanguage,
        theme: ThemeMode,
        state: DownloadsUiState,
    ) {
        composeRule.setContent {
            LocalizedApp(language) {
                HawraaTheme(themeMode = theme) {
                    TestShell(selected = "settings") {
                        DownloadsContent(state = state, onBack = {})
                    }
                }
            }
        }
    }

    @Test
    fun library_light_fa() {
        stage(AppLanguage.PERSIAN, ThemeMode.LIGHT, libraryState())
        composeRule.onNodeWithTag("download_storage").assertIsDisplayed()
        capture("downloads-library-light-fa.png")
    }

    @Test
    fun library_dark_fa() {
        stage(
            AppLanguage.PERSIAN,
            ThemeMode.DARK,
            libraryState(DownloadNotice.Queued(files = 36, alreadyHave = 250)),
        )
        composeRule.onNodeWithTag("download_group_parhizgar-murattal-ayah-48").performScrollTo()
        capture("downloads-library-dark-fa.png")
    }

    @Test
    fun library_light_en() {
        stage(AppLanguage.ENGLISH, ThemeMode.LIGHT, libraryState())
        capture("downloads-library-light-en.png")
    }

    @Test
    fun library_dark_en() {
        stage(AppLanguage.ENGLISH, ThemeMode.DARK, libraryState())
        capture("downloads-library-dark-en.png")
    }

    /** The capture the in-app guide shows on an Arabic phone. */
    @Test
    fun library_light_ar() {
        stage(AppLanguage.ARABIC, ThemeMode.LIGHT, libraryState())
        capture("downloads-library-light-ar.png")
    }

    @Test
    fun voices_light_fa() {
        stage(AppLanguage.PERSIAN, ThemeMode.LIGHT, voicesState())
        composeRule.onNodeWithTag("download_voice_minshawi").assertIsDisplayed()
        capture("downloads-voices-light-fa.png")
    }

    @Test
    fun voices_dark_en() {
        stage(AppLanguage.ENGLISH, ThemeMode.DARK, voicesState(region = "EG"))
        composeRule.onNodeWithTag("download_voice_minshawi").assertIsDisplayed()
        capture("downloads-voices-dark-en.png")
    }

    /**
     * The sheet body on its own, at sheet width.
     *
     * Composed outside `GlassSheet` on purpose (AD25) but on the sheet's own opaque fallback token,
     * so the capture is the surface a reader actually sees rather than a transparent column on the
     * canvas.
     */
    @Test
    fun voice_sheet_partial_span_fa() {
        sheetStage(AppLanguage.PERSIAN, ThemeMode.LIGHT, "downloads-sheet-fa.png")
        composeRule.onNodeWithTag("download_span_summary").assertIsDisplayed()
        composeRule.onNodeWithTag("download_span_already").assertIsDisplayed()
    }

    /** English is the tighter fit: four range labels and "Whole Quran" in one row of segments. */
    @Test
    fun voice_sheet_partial_span_en_dark() {
        sheetStage(AppLanguage.ENGLISH, ThemeMode.DARK, "downloads-sheet-en-dark.png")
        composeRule.onNodeWithTag("download_action").assertIsDisplayed()
    }

    /**
     * A fully-held pick is a finished pick: the one action admits it ("no need to download again")
     * and is disabled instead of queueing an empty request (AD23 follow-up).
     */
    @Test
    fun voice_sheet_all_downloaded_admits_it() {
        composeRule.setContent {
            LocalizedApp(AppLanguage.PERSIAN) {
                HawraaTheme(themeMode = ThemeMode.LIGHT) {
                    val glass = LocalGlassColors.current
                    val geometry = LocalHawraaGeometry.current
                    val state = sheetState().copy(
                        range = DownloadRange(RangeUnit.SURAH, from = 2, to = 2),
                        resolved = ResolvedRange(
                            scope = DownloadScope.Range(2, 1, 2, 286),
                            span = VerseSpan(2, 1, 2, 286),
                            ayahs = 286,
                        ),
                    )
                    Box(Modifier.fillMaxSize().background(glass.frostFallback)) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(geometry.screenPadding),
                        ) {
                            VoiceSheetContent(
                                state = state,
                                reciter = state.reciters.first { it.key == "minshawi" },
                                persian = true,
                            )
                        }
                    }
                }
            }
        }
        composeRule.onNodeWithTag("download_action").assertIsDisplayed()
        composeRule.onNodeWithText("دریافت شد · نیازی به دانلود دوباره نیست").assertIsDisplayed()
        capture("downloads-sheet-done-fa.png")
    }

    private fun sheetStage(language: AppLanguage, theme: ThemeMode, name: String) {
        composeRule.setContent {
            LocalizedApp(language) {
                HawraaTheme(themeMode = theme) {
                    val glass = LocalGlassColors.current
                    val geometry = LocalHawraaGeometry.current
                    val state = sheetState()
                    Box(Modifier.fillMaxSize().background(glass.frostFallback)) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(geometry.screenPadding),
                        ) {
                            VoiceSheetContent(
                                state = state,
                                reciter = state.reciters.first { it.key == "minshawi" },
                                persian = language == AppLanguage.PERSIAN,
                            )
                        }
                    }
                }
            }
        }
        composeRule.onNodeWithTag("download_style_murattal").assertIsDisplayed()
        composeRule.onNodeWithTag("download_unit_surah").assertIsDisplayed()
        capture(name)
    }

    /** An empty library is not a blank screen: it names the next action and offers it. */
    @Test
    fun empty_library_offers_the_browse_action() {
        stage(
            AppLanguage.PERSIAN,
            ThemeMode.LIGHT,
            libraryState().copy(
                batches = emptyList(),
                holdings = emptyList(),
                totalBytes = 0,
                pendingFiles = 0,
            ),
        )
        composeRule.onNodeWithTag("download_empty_browse").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithTag("download_group_parhizgar-murattal-ayah-48").assertCountEquals(0)
        capture("downloads-library-empty-fa.png")
    }

    /** Search narrows the catalogue to one voice; the rest of the list is gone, not hidden. */
    @Test
    fun search_narrows_the_voice_list() {
        stage(AppLanguage.PERSIAN, ThemeMode.LIGHT, voicesState(query = "منشاوی"))
        composeRule.onNodeWithTag("download_voice_minshawi").assertIsDisplayed()
        composeRule.onAllNodesWithTag("download_voice_parhizgar").assertCountEquals(0)
        capture("downloads-voices-search-fa.png")
    }

    /**
     * A cold start has no cached catalogue, so an empty list means "not yet", not "no match".
     *
     * Before this branch the first frame of the screen told the reader that no reciter matched a
     * search they had never typed.
     */
    @Test
    fun cold_start_shows_skeleton_rows_not_a_no_match_state() {
        stage(
            AppLanguage.PERSIAN,
            ThemeMode.DARK,
            voicesState().copy(loading = true, reciters = emptyList(), holdings = emptyList()),
        )
        composeRule.onNodeWithTag("download_loading").assertIsDisplayed()
        composeRule.onAllNodesWithTag("download_voice_minshawi").assertCountEquals(0)
        capture("downloads-voices-loading-fa.png")
    }

    /**
     * The spoken-media tab: translations and tafsir are their own destination, not mixed into the
     * reciter list (plan 08 AD17). A reader who wants Ansarian's narration is not scrolling 31 tilāwa
     * voices to find it.
     */
    @Test
    fun media_light_fa() {
        stage(AppLanguage.PERSIAN, ThemeMode.LIGHT, mediaState())
        composeRule.onNodeWithTag("download_translation_fa.ansarian").assertIsDisplayed()
        composeRule.onNodeWithTag("download_audio_open_fa.ansarian").assertIsDisplayed()
        composeRule.onNodeWithTag("download_media_tafsir-group").assertIsDisplayed()
        capture("downloads-media-light-fa.png")
    }

    @Test
    fun media_dark_en() {
        stage(AppLanguage.ENGLISH, ThemeMode.DARK, mediaState())
        composeRule.onNodeWithTag("download_translation_fa.ansarian").assertIsDisplayed()
        capture("downloads-media-dark-en.png")
    }

    /**
     * The per-translation card (plan 10 MD6): a bundled text reads "built in", an installed pack
     * offers remove, a still-to-fetch pack offers install with its size — text and audio separate.
     */
    @Test
    fun media_written_light_fa() {
        writtenPlate(AppLanguage.PERSIAN, "downloads-media-written-light-fa.png")
    }

    /** The guide's English and Arabic plates: the same two states, in the reader's language. */
    @Test
    fun media_written_light_en() {
        writtenPlate(AppLanguage.ENGLISH, "downloads-media-written-light-en.png")
    }

    @Test
    fun media_written_light_ar() {
        writtenPlate(AppLanguage.ARABIC, "downloads-media-written-light-ar.png")
    }

    /**
     * One installed written pack and one still to fetch, so a single plate shows both halves of the
     * card's promise: what is on the device, and what it would cost to add.
     */
    private fun writtenPlate(language: AppLanguage, name: String) {
        stage(
            language,
            ThemeMode.LIGHT,
            writtenState(installed = setOf("fa.fooladvand")),
        )
        composeRule.onNodeWithTag("download_translation_fa.fooladvand").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("download_text_remove_fa.fooladvand").assertIsDisplayed()
        composeRule.onNodeWithTag("download_text_install_ar.muyassar").performScrollTo().assertIsDisplayed()
        capture(name)
    }

    /** An in-flight install draws its progress state, not a second install button. */
    @Test
    fun media_written_dark_en_busy() {
        stage(
            AppLanguage.ENGLISH,
            ThemeMode.DARK,
            writtenState(busy = "ar.muyassar"),
        )
        composeRule.onNodeWithTag("download_translation_ar.muyassar").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("download_text_busy_ar.muyassar").assertIsDisplayed()
        composeRule.onAllNodesWithTag("download_text_install_ar.muyassar").assertCountEquals(0)
        capture("downloads-media-written-dark-en.png")
    }

    /**
     * The spoken-media sheet body on its own (AD25). No style segments — a translation edition names
     * its own text, so the sheet opens straight onto the range picker.
     */
    /**
     * A downloaded spoken translation appears in the library as its own narration, not as the raw
     * edition key — the batch's `reciterKey` is the media key, so it must resolve through the media
     * catalogue (plan 08 AD17 / task 6d).
     */
    @Test
    fun library_names_a_spoken_translation_group_fa() {
        val mediaBatch = DownloadBatch(
            scopeKey = "surah-2",
            editionKey = "ansarian-guya-ayah-mobin",
            reciterKey = "ansarian-guya-ayah-mobin",
            total = 286,
            done = 286,
            failed = 0,
            bytes = 11L * 1024 * 1024,
        )
        stage(
            AppLanguage.PERSIAN,
            ThemeMode.LIGHT,
            libraryState().copy(
                batches = listOf(mediaBatch),
                holdings = listOf(
                    EditionHolding("ansarian-guya-ayah-mobin", "ansarian-guya-ayah-mobin", 286, 11L * 1024 * 1024),
                ),
                totalBytes = 11L * 1024 * 1024,
                mediaEditions = mediaEditions,
            ),
        )
        composeRule.onNodeWithTag("download_group_ansarian-guya-ayah-mobin").performScrollTo()
        composeRule.onNodeWithText("ترجمهٔ گویای انصاریان").assertIsDisplayed()
        capture("downloads-library-media-fa.png")
    }

    @Test
    fun media_sheet_partial_span_fa() {
        composeRule.setContent {
            LocalizedApp(AppLanguage.PERSIAN) {
                HawraaTheme(themeMode = ThemeMode.LIGHT) {
                    val glass = LocalGlassColors.current
                    val geometry = LocalHawraaGeometry.current
                    val state = mediaSheetState()
                    Box(Modifier.fillMaxSize().background(glass.frostFallback)) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(geometry.screenPadding),
                        ) {
                            MediaSheetContent(
                                state = state,
                                edition = state.mediaEditions.first(),
                                persian = true,
                            )
                        }
                    }
                }
            }
        }
        composeRule.onNodeWithTag("download_span_summary").assertIsDisplayed()
        composeRule.onNodeWithTag("download_unit_surah").assertIsDisplayed()
        capture("downloads-media-sheet-fa.png")
    }
}

/** A verified, verse-by-verse edition as the server would describe it. */
private fun edition(
    reciterKey: String,
    key: String,
    style: String,
    bitrate: Int,
    default: Boolean = false,
): EditionInfo = EditionInfo(
    key = key,
    reciterKey = reciterKey,
    labelFa = "ترتیل",
    labelEn = "Murattal",
    style = style,
    granularity = EditionGranularity.AYAH,
    bitrateKbps = bitrate,
    totalFiles = 6236,
    availability = EditionInfo.VERIFIED,
    sourceName = "KetabMobin",
    isDefault = default,
)

/** One downloadable written layer as the bundled catalogue would describe it (plan 09 AD40). */
private fun textPack(
    key: String,
    kind: LayerKind,
    nameFa: String,
    nameEn: String,
    bytes: Long,
    license: String,
): ContentPackEntry = ContentPackEntry(
    key = key,
    kind = kind,
    nameFa = nameFa,
    nameEn = nameEn,
    language = if (kind == LayerKind.TAFSIR) "ar" else "fa",
    license = license,
    source = "Tanzil",
    sourceUrl = "https://tanzil.net",
    bytes = bytes,
    sha256 = "0".repeat(64),
    path = "/uploads/content/$key.json",
    verseCount = 6236,
)

/** A verified, verse-by-verse spoken edition as the server would describe it. */
private fun spokenEdition(
    key: String,
    contentType: MediaContentType,
    labelFa: String,
    labelEn: String,
): MediaEdition = MediaEdition(
    key = key,
    contentType = contentType,
    labelFa = labelFa,
    labelEn = labelEn,
    granularity = EditionGranularity.AYAH,
    urlTemplate = "/uploads/recitation/$key/ayah/{surah3}/{ayah3}.mp3",
    mirrorTemplate = "/uploads/recitation/$key/ayah/{surah3}/{ayah3}.mp3",
    fileExtension = "mp3",
    language = "fa",
    textKey = if (contentType == MediaContentType.TAFSIR) "fa.qaraati" else "fa.ansarian",
    narrator = null,
    availability = MediaEdition.VERIFIED,
    isDefault = contentType == MediaContentType.TRANSLATION,
)
