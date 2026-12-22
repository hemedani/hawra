package ir.hawraa.quran

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import ir.hawraa.quran.data.quran.QuranContentRepository
import ir.hawraa.quran.domain.AppLanguage
import ir.hawraa.quran.domain.ThemeMode
import ir.hawraa.quran.domain.settings.ReadingSettings
import ir.hawraa.quran.ui.LocalizedApp
import ir.hawraa.quran.ui.components.GlassSheetSurface
import ir.hawraa.quran.ui.screens.reader.MushafAtlas
import ir.hawraa.quran.ui.screens.reader.QuickMoveBody
import ir.hawraa.quran.ui.screens.reader.QuickMoveSheetContent
import ir.hawraa.quran.ui.screens.reader.ReaderContent
import ir.hawraa.quran.ui.screens.reader.ReaderUiState
import ir.hawraa.quran.ui.screens.reader.rememberQuickMoveState
import ir.hawraa.quran.ui.theme.HawraaTheme
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalHawraaTokens
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The quick-move atlas and its command line, captured (rounds 5–6, D54/D55).
 *
 * The sheet body is composed **directly** rather than through `GlassSheet` (AD25): the sheet is a
 * `ModalBottomSheet`, which renders into its own window and never appears in
 * `captureToImage()`. The stage paints the sheet's own `canvasBase` underneath, so the capture is
 * the surface a reader actually sees rather than a transparent column on the ambient canvas.
 *
 * These captures are the gate for the map's legibility: the three bands must read as three
 * different rhythms (114 surahs, 30 juz, 60 hizb), the needle must be findable at a glance, and
 * the four coordinates must be readable without counting pixels. The typed states are the gate for
 * the field: the hint must be readable, the pills must fit on one line without shouting, and the
 * line under the field must state the rule without a manual.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "fa-rIR-w411dp-h891dp-xxhdpi")
class QuickMoveScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val content by lazy {
        val context = ApplicationProvider.getApplicationContext<Context>()
        runBlocking { QuranContentRepository(context).content() }
    }

    private fun atlas(): MushafAtlas = requireNotNull(MushafAtlas.build(content.pages, content.surahs))

    private fun capture(name: String) {
        composeRule.waitForIdle()
        val bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, name).outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    /**
     * Compose the body at a position, optionally typing [type] into the field the way a reader
     * would — through the real field, so the capture proves the wiring and not just the layout.
     */
    private fun stage(
        language: AppLanguage,
        theme: ThemeMode,
        surah: Int,
        ayah: Int,
        name: String,
        type: String? = null,
    ) {
        composeRule.setContent {
            LocalizedApp(language) {
                HawraaTheme(themeMode = theme) {
                    Stage(
                        atlas = atlas(),
                        surah = surah,
                        ayah = ayah,
                        // The atlas' digit switch is still a two-way one (Eastern / Latin), so
                        // Arabic borrows the Eastern branch rather than falling back to `123`.
                        persian = language != AppLanguage.ENGLISH,
                    )
                }
            }
        }
        if (type != null) composeRule.onNodeWithTag("quick-move-search").performTextInput(type)
        // The body must have drawn its map and its action before the shutter.
        composeRule.onNodeWithTag("quick-move-atlas").assertExists()
        composeRule.onNodeWithTag("quick-move-go").assertExists()
        capture(name)
    }

    @Composable
    private fun Stage(atlas: MushafAtlas, surah: Int, ayah: Int, persian: Boolean) {
        val tokens = LocalHawraaTokens.current
        val geometry = LocalHawraaGeometry.current
        val state = rememberQuickMoveState(atlas, surah, ayah)
        Box(Modifier.fillMaxSize().background(tokens.canvasBase)) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(geometry.screenPadding),
            ) {
                QuickMoveBody(state = state, atlas = atlas, persian = persian, onGo = {})
            }
        }
    }

    /** Persian, light: al-Kahf 10 — a surah in the middle of the book, on page 294 of 604. */
    @Test
    fun quick_move_atlas_fa() {
        stage(AppLanguage.PERSIAN, ThemeMode.LIGHT, surah = 18, ayah = 10, name = "quick-move-fa.png")
    }

    /**
     * The sheet as the reader sees it: a modal over the mushaf, scrim dimming the page behind,
     * the sheet floating on the sheet's own surface (handle, title, close bubble, hairline) with
     * the three tabs — map, surahs, pages — above the atlas. The modal window itself cannot be
     * captured (AD25), so [GlassSheetSurface] and [QuickMoveSheetContent] are the real pieces
     * composed over the real reader at al-Kahf 10.
     */
    @Test
    fun quick_move_modal_fa() {
        val book = atlas()
        composeRule.setContent {
            LocalizedApp(AppLanguage.PERSIAN) {
                HawraaTheme(themeMode = ThemeMode.LIGHT) {
                    val tokens = LocalHawraaTokens.current
                    val geometry = LocalHawraaGeometry.current
                    Box(Modifier.fillMaxSize()) {
                        TestShell(selected = "reader") {
                            ReaderContent(
                                state = ReaderUiState(
                                    isLoading = false,
                                    pages = content.pages,
                                    surahs = content.surahs,
                                    basmalaUthmani = content.basmalaUthmani,
                                    settings = ReadingSettings(),
                                    focusVerse = 18 to 10,
                                ),
                            )
                        }
                        Box(Modifier.matchParentSize().background(tokens.scrim))
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .padding(
                                    start = geometry.spacing.sm,
                                    end = geometry.spacing.sm,
                                    bottom = geometry.spacing.sm,
                                ),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            GlassSheetSurface(
                                title = stringResource(R.string.reader_move_title),
                                icon = "quickMove",
                                progress = 1f,
                                onClose = {},
                            ) {
                                QuickMoveSheetContent(
                                    atlas = book,
                                    surah = 18,
                                    ayah = 10,
                                    persian = true,
                                    onGo = { _, _ -> },
                                )
                            }
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("glass_sheet").assertExists()
        composeRule.onNodeWithTag("quick-move-atlas").assertExists()
        capture("quick-move-modal-fa.png")
    }

    /** English, dark: al-Baqarah 255 — the widest surah band, so the map's scale is visible. */
    @Test
    fun quick_move_atlas_en_dark() {
        stage(
            AppLanguage.ENGLISH,
            ThemeMode.DARK,
            surah = 2,
            ayah = 255,
            name = "quick-move-en-dark.png",
        )
    }

    /** Arabic, light: the same al-Kahf position, for the in-app guide's Arabic capture. */
    @Test
    fun quick_move_atlas_ar() {
        stage(AppLanguage.ARABIC, ThemeMode.LIGHT, surah = 18, ayah = 10, name = "quick-move-ar.png")
    }

    /** English, light: the guide's English plate, so all three locales share one theme. */
    @Test
    fun quick_move_atlas_en() {
        stage(AppLanguage.ENGLISH, ThemeMode.LIGHT, surah = 18, ayah = 10, name = "quick-move-light-en.png")
    }

    /** The opening of the book: the needle at the leading edge, the first surah band at full width. */
    @Test
    fun quick_move_atlas_first_page_fa() {
        stage(AppLanguage.PERSIAN, ThemeMode.LIGHT, surah = 1, ayah = 1, name = "quick-move-start-fa.png")
    }

    /**
     * A bare «۵»: the sheet does not guess — it asks, and offers the four readings as pills with
     * the previewed one marked. This is the capture that proves the ambiguity row exists and fits.
     */
    @Test
    fun quick_move_ambiguous_fa() {
        stage(
            AppLanguage.PERSIAN,
            ThemeMode.LIGHT,
            surah = 1,
            ayah = 1,
            name = "quick-move-ambiguous-fa.png",
            type = "۵",
        )
    }

    /** A name and an ayah: one line under the field says what it read and where that lands. */
    @Test
    fun quick_move_resolved_fa() {
        stage(
            AppLanguage.PERSIAN,
            ThemeMode.LIGHT,
            surah = 1,
            ayah = 1,
            name = "quick-move-resolved-fa.png",
            type = "نجم ۱۲",
        )
    }

    /** English, dark: the same promise, with a Latin name and the LTR field. */
    @Test
    fun quick_move_resolved_en_dark() {
        stage(
            AppLanguage.ENGLISH,
            ThemeMode.DARK,
            surah = 1,
            ayah = 1,
            name = "quick-move-resolved-en-dark.png",
            type = "Kahf 10",
        )
    }

    /**
     * A query the book cannot answer: the note explains in the reader's own terms and the action
     * dims instead of offering a page nobody asked for.
     */
    @Test
    fun quick_move_error_fa() {
        stage(
            AppLanguage.PERSIAN,
            ThemeMode.LIGHT,
            surah = 1,
            ayah = 1,
            name = "quick-move-error-fa.png",
            type = "کهف ۲۰۰",
        )
    }

    /** Round 7: the dedicated **Pages** tab — a focused page-navigator separate from the atlas. */
    @Test
    fun quick_move_page_tab() {
        pageTab(AppLanguage.PERSIAN, "quick-move-page-tab.png")
    }

    /** The guide's English and Arabic plates for the same tab. */
    @Test
    fun quick_move_page_tab_en() {
        pageTab(AppLanguage.ENGLISH, "quick-move-page-tab-en.png")
    }

    @Test
    fun quick_move_page_tab_ar() {
        pageTab(AppLanguage.ARABIC, "quick-move-page-tab-ar.png")
    }

    private fun pageTab(language: AppLanguage, name: String) {
        composeRule.setContent {
            LocalizedApp(language) {
                HawraaTheme(themeMode = ThemeMode.LIGHT) {
                    val glass = LocalHawraaTokens.current
                    Box(
                        Modifier.fillMaxSize().background(glass.canvasBase).padding(24.dp),
                    ) {
                        ir.hawraa.quran.ui.screens.reader.PageJumpPanel(
                            atlas = atlas(),
                            // Page numbers are a digit switch, not a copy switch: Arabic borrows
                            // the Eastern branch the atlas already uses for Persian.
                            persian = language != AppLanguage.ENGLISH,
                            currentPage = 255,
                            onGoToPage = {},
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        capture(name)
    }

    /** Round 24: the dedicated **Surahs** tab — the page tab's peer, opened at al-Kahf. */
    @Test
    fun quick_move_surah_tab() {
        surahTab(AppLanguage.PERSIAN, "quick-move-surah-tab.png")
    }

    @Test
    fun quick_move_surah_tab_en() {
        surahTab(AppLanguage.ENGLISH, "quick-move-surah-tab-en.png")
    }

    @Test
    fun quick_move_surah_tab_ar() {
        surahTab(AppLanguage.ARABIC, "quick-move-surah-tab-ar.png")
    }

    private fun surahTab(language: AppLanguage, name: String) {
        composeRule.setContent {
            LocalizedApp(language) {
                HawraaTheme(themeMode = ThemeMode.LIGHT) {
                    val glass = LocalHawraaTokens.current
                    Box(
                        Modifier.fillMaxSize().background(glass.canvasBase).padding(24.dp),
                    ) {
                        ir.hawraa.quran.ui.screens.reader.SurahJumpPanel(
                            atlas = atlas(),
                            persian = language != AppLanguage.ENGLISH,
                            currentSurah = 18,
                            onGoToSurah = {},
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        capture(name)
    }
}
