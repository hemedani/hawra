package ir.hawraa.quran

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import ir.hawraa.quran.data.repository.PresetCoverageSummary
import ir.hawraa.quran.domain.AppLanguage
import ir.hawraa.quran.domain.ThemeMode
import ir.hawraa.quran.domain.preset.Preset
import ir.hawraa.quran.domain.preset.PresetStep
import ir.hawraa.quran.ui.LocalizedApp
import ir.hawraa.quran.ui.screens.presets.EditorChoice
import ir.hawraa.quran.ui.screens.presets.PresetEditorSheetBody
import ir.hawraa.quran.ui.screens.presets.PresetEditorUiState
import ir.hawraa.quran.ui.screens.presets.PresetListBody
import ir.hawraa.quran.ui.screens.presets.PresetRow
import ir.hawraa.quran.ui.screens.presets.PresetsUiState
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
 * Visual gate for the two halves of preset management, which are now separate destinations:
 *
 *  - the **dedicated presets page** ([PresetListBody]), reached from Settings, which owns the
 *    full list, "new preset", set-default and delete;
 *  - the **editor sheet body** ([PresetEditorSheetBody]), the only thing Settings opens as a
 *    modal — it creates one preset and returns.
 *
 * Both are composed outside `GlassSheet` on the sheet's opaque fallback token, the same approach
 * used for the downloads sheets: a native dialog is a separate window and does not capture
 * reliably here.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "fa-rIR-w411dp-h891dp-xxhdpi")
class PresetManagerScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val listState = PresetsUiState(
        loading = false,
        rows = listOf(
            PresetRow(
                preset = Preset(
                    clientId = "morning",
                    name = "صبح و شب",
                    description = "آیه، سپس ترجمه",
                    steps = listOf(PresetStep.ayah(2), PresetStep.translation("fa.ansarian")),
                    isDefault = true,
                ),
                coverage = PresetCoverageSummary("morning", 312, 5.0, emptyList(), emptyMap()),
            ),
            PresetRow(
                preset = Preset(
                    clientId = "review",
                    name = "مرور هفتگی",
                    steps = listOf(PresetStep.ayah(), PresetStep.translation("fa.maleki", 2)),
                ),
                coverage = null,
            ),
        ),
    )

    private val editorState = PresetEditorUiState(
        name = "صبح و شب",
        description = "دو آیه، سپس ترجمهٔ انصاریان",
        isNew = false,
        loading = false,
        steps = listOf(PresetStep.ayah(2), PresetStep.translation("fa.ansarian")),
        translations = listOf(
            EditorChoice("fa.ansarian", "ترجمهٔ انصاریان", "Ansarian"),
            EditorChoice("fa.maleki", "ترجمهٔ ملکی", "Maleki"),
        ),
        reciters = listOf(
            EditorChoice("shakernejad", "شاکرنژاد", "Shakernejad"),
            EditorChoice("parhizgar", "پرهیزگار", "Parhizgar"),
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

    /** The dedicated page: the whole list, plus the "new preset" action. */
    private fun stageList(language: AppLanguage, theme: ThemeMode, name: String) {
        composeRule.setContent {
            LocalizedApp(language) {
                HawraaTheme(themeMode = theme) {
                    val glass = LocalGlassColors.current
                    val geometry = LocalHawraaGeometry.current
                    Box(Modifier.fillMaxSize().background(glass.frostFallback)) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = geometry.spacing.xxl),
                        ) {
                            PresetListBody(state = listState)
                        }
                    }
                }
            }
        }
        capture(name)
    }

    /** The editor sheet, rendered as its scrollable body. */
    private fun stageEditor(language: AppLanguage, theme: ThemeMode, name: String) {
        composeRule.setContent {
            LocalizedApp(language) {
                HawraaTheme(themeMode = theme) {
                    val glass = LocalGlassColors.current
                    val geometry = LocalHawraaGeometry.current
                    Box(Modifier.fillMaxSize().background(glass.frostFallback)) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = geometry.spacing.xxl),
                        ) {
                            PresetEditorSheetBody(state = editorState)
                        }
                    }
                }
            }
        }
        capture(name)
    }

    @Test
    fun presets_page_fa() {
        stageList(AppLanguage.PERSIAN, ThemeMode.LIGHT, "presets-page-fa.png")
        composeRule.onNodeWithTag("preset_card_morning").assertExists()
        composeRule.onNodeWithTag("preset_card_review").assertExists()
        composeRule.onNodeWithTag("presets_new").performScrollTo().assertExists()
        composeRule.onNodeWithTag("presets_stats_open").performScrollTo().assertExists()
    }

    @Test
    fun presets_page_en_dark() {
        stageList(AppLanguage.ENGLISH, ThemeMode.DARK, "presets-page-en-dark.png")
        composeRule.onNodeWithTag("preset_card_morning").assertExists()
    }

    @Test
    fun preset_sheet_editor_fa() {
        stageEditor(AppLanguage.PERSIAN, ThemeMode.LIGHT, "preset-sheet-editor-fa.png")
        composeRule.onNodeWithTag("editor_name").assertExists()
        composeRule.onNodeWithTag("editor_about").assertExists()
        composeRule.onNodeWithTag("editor_history_note").assertExists()
        composeRule.onNodeWithTag("editor_reciter_shakernejad").assertExists()
        composeRule.onNodeWithTag("editor_save").assertExists()
    }

    @Test
    fun preset_sheet_editor_en_dark() {
        stageEditor(AppLanguage.ENGLISH, ThemeMode.DARK, "preset-sheet-editor-en-dark.png")
        composeRule.onNodeWithTag("editor_name").assertExists()
    }
}
