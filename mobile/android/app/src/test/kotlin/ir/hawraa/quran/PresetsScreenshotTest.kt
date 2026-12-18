package ir.hawraa.quran

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import ir.hawraa.quran.data.repository.PresetCoverageSummary
import ir.hawraa.quran.domain.AppLanguage
import ir.hawraa.quran.domain.ThemeMode
import ir.hawraa.quran.domain.preset.BuiltInPresets
import ir.hawraa.quran.domain.preset.CoverageRange
import ir.hawraa.quran.domain.preset.Preset
import ir.hawraa.quran.domain.preset.PresetMode
import ir.hawraa.quran.domain.preset.PresetStep
import ir.hawraa.quran.domain.quran.TranslationKeys
import ir.hawraa.quran.ui.LocalizedApp
import ir.hawraa.quran.ui.screens.presets.EditorChoice
import ir.hawraa.quran.ui.screens.presets.PresetEditorContent
import ir.hawraa.quran.ui.screens.presets.PresetEditorUiState
import ir.hawraa.quran.ui.screens.presets.PresetRow
import ir.hawraa.quran.ui.screens.presets.PresetsContent
import ir.hawraa.quran.ui.screens.presets.PresetsUiState
import ir.hawraa.quran.ui.theme.HawraaGeometry
import ir.hawraa.quran.ui.theme.HawraaTheme
import java.io.File
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders the preset list and the preset editor on the JVM into `app/build/screenshots/`.
 *
 * The list is the screen that has to survive a real recipe: two of the three presets here are the
 * ones from the brief (`verse → Ansarian → al-Mizan`, and `verse twice → translation → verse`), so
 * the capture doubles as a check that the recipe summary is readable rather than a pile of words.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "fa-rIR-w411dp-h891dp-xxhdpi")
class PresetsScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    /** The brief's first recipe. */
    private val alMizan = Preset(
        clientId = "preset-almizan",
        name = "آیه، ترجمه، المیزان",
        steps = listOf(
            PresetStep.ayah(),
            PresetStep.translation(TranslationKeys.ANSARIAN),
            PresetStep.tafsir("almizan"),
        ),
        isDefault = true,
    )

    /** The brief's second recipe: the verse twice, then the translation, then the verse again. */
    private val twice = Preset(
        clientId = "preset-twice",
        name = "دو بار آیه، ترجمه، آیه",
        steps = listOf(
            PresetStep.ayah(repeat = 2),
            PresetStep.translation(TranslationKeys.ANSARIAN),
            PresetStep.ayah(),
        ),
    )

    private val memorising = Preset(
        clientId = "preset-memorising",
        name = "حفظ",
        steps = listOf(
            PresetStep.ayah(),
            PresetStep.silence(3_000),
            PresetStep.ayah(),
        ),
    )

    private fun coverage(id: String, ayahs: Int, ranges: List<CoverageRange>) =
        PresetCoverageSummary(
            presetClientId = id,
            coveredAyahs = ayahs,
            percent = ayahs * 100.0 / 6236,
            ranges = ranges,
            bySurah = ranges.associate { it.fromSurah to it.ayahs },
        )

    /** Preset names are user data, so they are not translated — the en capture shows English ones. */
    private fun listState(english: Boolean = false) = PresetsUiState(
        loading = false,
        rows = listOf(
            PresetRow(
                preset = if (english) alMizan.copy(name = "Verse, translation, al-Mizan") else alMizan,
                coverage = coverage(
                    alMizan.clientId,
                    ayahs = 149,
                    ranges = listOf(
                        CoverageRange(1, 1, 1, 7, 7),
                        CoverageRange(2, 1, 2, 141, 141),
                        CoverageRange(18, 1, 18, 1, 1),
                    ),
                ),
            ),
            PresetRow(
                preset = if (english) twice.copy(name = "Verse twice, translation, verse") else twice,
                coverage = coverage(twice.clientId, ayahs = 7, ranges = listOf(CoverageRange(1, 1, 1, 7, 7))),
            ),
            PresetRow(
                preset = if (english) memorising.copy(name = "Memorising") else memorising,
                coverage = null,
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

    private fun stage(
        language: AppLanguage,
        theme: ThemeMode,
        name: String,
    ) {
        composeRule.setContent {
            LocalizedApp(language) {
                HawraaTheme(themeMode = theme) {
                    TestShell(selected = "settings") {
                        PresetsContent(
                            state = listState(english = language == AppLanguage.ENGLISH),
                            onBack = {},
                        )
                    }
                }
            }
        }
        capture(name)
    }

    @Test
    fun presets_light_fa() = stage(
        language = AppLanguage.PERSIAN,
        theme = ThemeMode.LIGHT,
        name = "presets-light-fa.png",
    )

    @Test
    fun presets_dark_fa() = stage(
        language = AppLanguage.PERSIAN,
        theme = ThemeMode.DARK,
        name = "presets-dark-fa.png",
    )

    @Test
    fun presets_light_en() = stage(
        language = AppLanguage.ENGLISH,
        theme = ThemeMode.LIGHT,
        name = "presets-light-en.png",
    )

    @Test
    fun presets_dark_en() = stage(
        language = AppLanguage.ENGLISH,
        theme = ThemeMode.DARK,
        name = "presets-dark-en.png",
    )

    /**
     * Arabic. The rows carry user data (pattern names) which stay in the face they were written in,
     * so what this gates is the chrome and the recipe summary around them.
     */
    @Test
    fun presets_light_ar() = stage(
        language = AppLanguage.ARABIC,
        theme = ThemeMode.LIGHT,
        name = "presets-light-ar.png",
    )

    /**
     * Round 16: the list a **fresh install** actually shows — the three shipped presets, no coverage
     * yet. Captured because their names are longer than the fixtures above and the manual row
     * carries a layer count instead of a recipe, so "does this still read as one list?" is a real
     * question rather than an assumption.
     */
    @Test
    fun the_shipped_defaults() {
        composeRule.setContent {
            LocalizedApp(AppLanguage.PERSIAN) {
                HawraaTheme(themeMode = ThemeMode.DARK) {
                    TestShell(selected = "settings") {
                        PresetsContent(
                            state = PresetsUiState(
                                loading = false,
                                rows = BuiltInPresets.all.map { PresetRow(preset = it, coverage = null) },
                            ),
                            onBack = {},
                        )
                    }
                }
            }
        }
        capture("presets-defaults-fa.png")
    }

    @Test
    fun editor_light_persian() {
        composeRule.setContent {
            LocalizedApp(AppLanguage.PERSIAN) {
                HawraaTheme(themeMode = ThemeMode.LIGHT) {
                    TestShell(selected = "settings") {
                        PresetEditorContent(
                            state = PresetEditorUiState(
                                name = twice.name,
                                steps = twice.steps,
                                isNew = false,
                                loading = false,
                            ),
                            onBack = {},
                        )
                    }
                }
            }
        }
        capture("preset-editor-light-fa.png")
    }

    /**
     * Round 15 (D124): the **manual** editor — the same name/note/mode/voice fields as an
     * automatic one, then an *arrangement* instead of a recipe. Captured because the two halves
     * must read as one form: the reader should not be able to tell where the shared part ends
     * except by what the controls are.
     */
    private fun manualState(english: Boolean) = PresetEditorUiState(
        name = if (english) "Tarteel with Parhizgar" else "تلاوت با پرهیزگار",
        description = if (english) "Self-paced, two translations" else "با تأنی، دو ترجمه",
        mode = PresetMode.MANUAL,
        steps = listOf(
            PresetStep.translation(TranslationKeys.ANSARIAN),
            PresetStep.tafsir("almizan"),
        ),
        isNew = false,
        loading = false,
        translations = listOf(EditorChoice(TranslationKeys.ANSARIAN, "انصاریان", "Ansarian")),
        tafsirs = listOf(EditorChoice("almizan", "المیزان", "al-Mizan")),
    )

    @Test
    fun editor_manual_persian() {
        composeRule.setContent {
            LocalizedApp(AppLanguage.PERSIAN) {
                HawraaTheme(themeMode = ThemeMode.LIGHT) {
                    TestShell(selected = "settings") {
                        PresetEditorContent(state = manualState(english = false), onBack = {})
                    }
                }
            }
        }
        capture("preset-editor-manual-fa.png")
    }

    @Test
    fun editor_manual_english() {
        composeRule.setContent {
            LocalizedApp(AppLanguage.ENGLISH) {
                HawraaTheme(themeMode = ThemeMode.DARK) {
                    TestShell(selected = "settings") {
                        PresetEditorContent(state = manualState(english = true), onBack = {})
                    }
                }
            }
        }
        capture("preset-editor-manual-en.png")
    }

    /**
     * The manual editor in **light** chrome, in the three shipped locales: these three are the
     * captures the in-app guide shows, and the guide's preset chapter is the one that has to explain
     * the form field by field — so it cannot be illustrated with a dark English page and a light
     * Persian one.
     */
    private fun editorLight(language: AppLanguage, name: String) {
        composeRule.setContent {
            LocalizedApp(language) {
                HawraaTheme(themeMode = ThemeMode.LIGHT) {
                    TestShell(selected = "settings") {
                        PresetEditorContent(
                            state = manualState(english = language == AppLanguage.ENGLISH),
                            onBack = {},
                        )
                    }
                }
            }
        }
        capture(name)
    }

    @Test
    fun editor_light_en() = editorLight(AppLanguage.ENGLISH, "preset-editor-light-en.png")

    @Test
    fun editor_light_ar() = editorLight(AppLanguage.ARABIC, "preset-editor-light-ar.png")

    // ── The automatic recipe, scrolled to its steps ──────────────────────────────────────
    //
    // The guide's preset chapter explains the recipe field by field, so its plate has to show the
    // steps themselves — a repeat count, a step's own voice, a spoken-audio choice and a silence
    // measured against the verse. The editor's identity fields sit above the fold, so the capture
    // scrolls to the list rather than photographing four text fields.

    /**
     * The recipe the guide describes: the verse three times, its spoken translation, then a pause
     * the length of the verse — the hifz loop, which is the one a reader actually builds first.
     */
    private fun stepsState(name: String) = PresetEditorUiState(
        name = name,
        mode = PresetMode.AUTOMATIC,
        steps = listOf(
            PresetStep.ayah(repeat = 3, reciterKey = "shakernejad"),
            PresetStep.translation(
                TranslationKeys.ANSARIAN,
                audioEditionKey = "ansarian-guya-ayah-mobin",
            ),
            PresetStep.silence(0, fromVerse = true),
        ),
        isNew = false,
        loading = false,
        translations = listOf(EditorChoice(TranslationKeys.ANSARIAN, "انصاریان", "Ansarian")),
        reciters = listOf(
            EditorChoice("shakernejad", "شاکرنژاد", "Shakernejad"),
            EditorChoice("parhizgar", "پرهیزگار", "Parhizgar"),
        ),
        // Without a verified narration the step draws no audio rail, and the plate would be
        // missing the very control the chapter's caption names.
        audioByTextureKey = mapOf(
            TranslationKeys.ANSARIAN to listOf(
                EditorChoice("ansarian-guya-ayah-mobin", "گویای انصاریان", "Ansarian (spoken)"),
            ),
        ),
        audioKeys = setOf(TranslationKeys.ANSARIAN),
    )

    private fun editorSteps(language: AppLanguage, name: String) {
        val presetName = when (language) {
            AppLanguage.PERSIAN -> "آیه ×۳، ترجمهٔ گویا، مکث"
            AppLanguage.ARABIC -> "آیة ×٣، ترجمة منطوقة، صمت"
            // SYSTEM has no copy of its own; it resolves to the device locale, which these
            // captures pin explicitly.
            AppLanguage.ENGLISH, AppLanguage.SYSTEM -> "Verse ×3, spoken translation, pause"
        }
        composeRule.setContent {
            LocalizedApp(language) {
                HawraaTheme(themeMode = ThemeMode.LIGHT) {
                    TestShell(selected = "settings") {
                        PresetEditorContent(state = stepsState(presetName), onBack = {})
                    }
                }
            }
        }
        // The recipe, not the form header. The guide's plate crops every capture to its **top**
        // (aspect 0.72), and the editor's four identity fields are taller than that crop — so a
        // whole-page capture of this screen can only ever show the fields. The plate is therefore
        // trimmed to the step list itself, which is exactly what its caption promises.
        composeRule.onNodeWithTag("editor_save").performScrollTo()
        composeRule.onNodeWithTag("editor_step_0").assertIsDisplayed()
        composeRule.onNodeWithTag("editor_pause_from_verse").assertIsDisplayed()
        captureFromFirstStep(name)
    }

    /**
     * The capture, trimmed to start at the first step row.
     *
     * `boundsInRoot` is in root pixels, the same space `captureToImage` returns, so the crop is
     * exact rather than eyeballed. The height is the **plate's own aspect** (`GuideGeometry`), so
     * the plate scales the picture without cropping its sides — a card whose edges were shaved off
     * would look like a rendering fault rather than a photograph.
     */
    private fun captureFromFirstStep(name: String) {
        composeRule.waitForIdle()
        val firstStep = composeRule.onNodeWithTag("editor_step_0").fetchSemanticsNode().boundsInRoot
        val bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
        val top = firstStep.top.roundToInt().coerceIn(0, bitmap.height - 1)
        val aspect = HawraaGeometry().guide.shotAspect
        val height = (bitmap.width / aspect).roundToInt().coerceAtMost(bitmap.height - top)
        val cropped = Bitmap.createBitmap(bitmap, 0, top, bitmap.width, height)
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, name).outputStream().use {
            cropped.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test
    fun editor_steps_light_fa() =
        editorSteps(AppLanguage.PERSIAN, "preset-editor-steps-light-fa.png")

    @Test
    fun editor_steps_light_en() =
        editorSteps(AppLanguage.ENGLISH, "preset-editor-steps-light-en.png")

    @Test
    fun editor_steps_light_ar() =
        editorSteps(AppLanguage.ARABIC, "preset-editor-steps-light-ar.png")

    /**
     * Round 27: adding a verse step offers the per-ayah reciters **inside the step row**, the same
     * way a translation step offers its translations — and choosing one reports it for that step.
     * There is no preset-level voice list any more; the list lives with the step it belongs to.
     */
    @Test
    fun a_verse_step_lists_reciters_and_picking_one_chooses_that_step_voice() {
        var picked: Pair<Int, String?>? = null
        val state = PresetEditorUiState(
            name = "آزمون",
            steps = listOf(PresetStep.ayah()),
            loading = false,
            reciters = listOf(
                EditorChoice("shakernejad", "شاکرنژاد", "Shakernejad"),
                EditorChoice("parhizgar", "پرهیزگار", "Parhizgar"),
            ),
        )
        composeRule.setContent {
            LocalizedApp(AppLanguage.PERSIAN) {
                HawraaTheme(themeMode = ThemeMode.LIGHT) {
                    TestShell(selected = "settings") {
                        PresetEditorContent(
                            state = state,
                            onBack = {},
                            onChangeReciter = { index, key -> picked = index to key },
                        )
                    }
                }
            }
        }
        composeRule.onNodeWithTag("editor_reciter_shakernejad").assertExists()
        composeRule.onNodeWithTag("editor_reciter_parhizgar").assertExists()
        composeRule.onNodeWithTag("editor_reciter_parhizgar").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(0 to "parhizgar", picked)
    }
}
