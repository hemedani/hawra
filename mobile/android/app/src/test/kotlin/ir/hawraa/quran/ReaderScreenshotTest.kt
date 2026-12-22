package ir.hawraa.quran

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.core.app.ApplicationProvider
import ir.hawraa.quran.data.quran.QuranContentRepository
import ir.hawraa.quran.domain.AppLanguage
import ir.hawraa.quran.domain.ThemeMode
import ir.hawraa.quran.domain.settings.DiacriticInk
import ir.hawraa.quran.domain.settings.LetterInk
import ir.hawraa.quran.domain.recitation.PlaybackSpeed
import ir.hawraa.quran.domain.quran.mergedWith
import ir.hawraa.quran.domain.settings.ReadingSettings
import ir.hawraa.quran.ui.LocalizedApp
import ir.hawraa.quran.ui.components.NowPlayingUi
import ir.hawraa.quran.ui.screens.reader.PresetOption
import ir.hawraa.quran.ui.screens.reader.RecitationUiState
import ir.hawraa.quran.ui.screens.reader.ReaderContent
import ir.hawraa.quran.ui.quran.BoundarySeparator
import ir.hawraa.quran.ui.quran.BoundaryText
import ir.hawraa.quran.ui.quran.AyahRule
import ir.hawraa.quran.ui.quran.VerseDivider
import ir.hawraa.quran.ui.screens.reader.ReaderUiState
import ir.hawraa.quran.ui.theme.HawraaGeometry
import ir.hawraa.quran.ui.theme.HawraaTheme
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders the reader on the JVM with Robolectric's native graphics (real Skia +
 * HarfBuzz, real bundled fonts) and writes PNGs to `app/build/screenshots/`.
 *
 * This is the gate for the mushaf typography: it proves on Android's own text
 * stack that the two derived ink layers register exactly, in both themes.
 * Run `./gradlew testDebugUnitTest` then open the PNGs.
 *
 * Every capture goes through [TestShell] — the ambient canvas, the real screen frame and the dock —
 * because the reader is deliberately transparent and the dock is part of every destination. A bare
 * `ReaderContent` photographs a screen the app never shows and cannot catch chrome, dock or inset
 * regressions.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "fa-rIR-w411dp-h891dp-xxhdpi")
class ReaderScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    // Parsed ONCE for the whole class (the content is immutable). A per-instance `by lazy` re-decoded
    // the full two-translation mushaf on every @Test method and blew the fork heap (plan 10 grew the
    // asset); a companion loads it a single time.
    private companion object {
        val content: ir.hawraa.quran.domain.quran.QuranContent by lazy {
            val context = ApplicationProvider.getApplicationContext<Context>()
            runBlocking { QuranContentRepository(context).content() }
        }
    }

    /**
     * The catalogue always loads in the real app, so every reader screenshot carries the play
     * affordance — the screenshots are the visual gate, and a gate that omits a permanent part of
     * the layout is a gate that misses regressions in it.
     */
    private fun state(settings: ReadingSettings) = ReaderUiState(
        isLoading = false,
        pages = content.pages,
        surahs = content.surahs,
        basmalaUthmani = content.basmalaUthmani,
        settings = settings,
        // Mirror the ViewModel: even the default arrangement names its translation (round 3).
        defaultLayer = content.layers
            .firstOrNull { it.kind == ir.hawraa.quran.domain.quran.LayerKind.TRANSLATION }
            ?.let {
                ir.hawraa.quran.domain.preset.PageLayer(
                    kind = ir.hawraa.quran.domain.preset.PageLayerKind.TRANSLATION,
                    key = it.key,
                    nameFa = it.nameFa,
                    nameEn = it.nameEn,
                    hasAudio = false,
                )
            },
        recitation = RecitationUiState(
            available = true,
            reciterNameFa = "شهریار پرهیزگار",
            reciterNameEn = "Shahriar Parhizgar",
            // The floating box is now the preset chooser; the real app seeds these before the
            // reader opens, so the visual gate must carry them too.
            presets = listOf(
                PresetOption(
                    clientId = "builtin.dual",
                    nameFa = "دون‌ترجمه (انصاریان + ملکی)",
                    isDefault = true,
                    stepCount = 3,
                ),
                PresetOption(
                    clientId = "builtin.single",
                    nameFa = "تک‌ترجمه (انصاریان)",
                    isDefault = false,
                    stepCount = 2,
                ),
            ),
        ),
    )

    private fun nowPlaying() = NowPlayingUi(
        title = "فاتحه",
        subtitle = "آیۀ ۳ · شهریار پرهیزگار",
        number = "۱",
        isPlaying = true,
    )

    private fun capture(name: String) {
        composeRule.waitForIdle()
        val bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, name).outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    /**
     * The reader as the app actually composes it: the ambient canvas, the reading pane, the
     * floating action box and the dock. Locale is explicit so both `fa` and `en` chrome are gated.
     */
    private fun stage(
        language: AppLanguage = AppLanguage.PERSIAN,
        theme: ThemeMode,
        nowPlaying: NowPlayingUi? = null,
        content: @Composable () -> Unit,
    ) {
        composeRule.setContent {
            LocalizedApp(language) {
                HawraaTheme(themeMode = theme) {
                    TestShell(selected = "reader", nowPlaying = nowPlaying) {
                        content()
                    }
                }
            }
        }
    }

    /**
     * The furniture on its own stage (round 3): the wide khatam↔boteh divider and a boundary
     * separator with its framed label — the pieces the owner reviews closest, captured isolated
     * so a motif regression cannot hide behind verse text.
     */
    @Test
    fun reader_furniture_dividers() {
        stage(theme = ThemeMode.LIGHT) {
            androidx.compose.foundation.layout.Box(
                Modifier.fillMaxSize().background(state(ReadingSettings()).let {
                    ir.hawraa.quran.ui.theme.LocalQuranColors.current.page
                }),
            ) {
                androidx.compose.foundation.layout.Column(Modifier.padding(24.dp)) {
                    VerseDivider()
                    VerseDivider(label = "انصاریان", onPlay = {})
                    BoundarySeparator(
                        BoundaryText(
                            from = "صفحۀ ۱",
                            to = "صفحۀ ۲",
                            context = "جزء ۱ · حزب ۱",
                        ),
                    )
                    VerseDivider(label = "المیزان", onPlay = {})
                    BoundarySeparator(
                        BoundaryText(from = "پایان حزب ۱", to = "آغاز حزب ۲"),
                    )
                }
            }
        }
        capture("reader-furniture.png")
    }

    @Test
    fun reader_furniture_dividers_dark() {
        stage(theme = ThemeMode.DARK) {
            androidx.compose.foundation.layout.Box(
                Modifier.fillMaxSize().background(ir.hawraa.quran.ui.theme.LocalQuranColors.current.page),
            ) {
                androidx.compose.foundation.layout.Column(Modifier.padding(24.dp)) {
                    VerseDivider()
                    VerseDivider(label = "انصاریان", onPlay = {})
                    BoundarySeparator(
                        BoundaryText(
                            from = "صفحۀ ۱",
                            to = "صفحۀ ۲",
                            context = "جزء ۱ · حزب ۱",
                        ),
                    )
                    VerseDivider(label = "المیزان", onPlay = {})
                }
            }
        }
        capture("reader-furniture-dark.png")
    }

    /**
     * Round 19, D127: the verse's own rule — the number marker and its play seal set horizontally at
     * the end of the line, exactly as a layer's name + seal sit on `VerseDivider`. Captured isolated
     * in its three states (resting / reader-marked / sounding) and the no-play case, light + dark, so
     * a motif regression cannot hide behind verse text.
     */
    @Test
    fun reader_ayah_rule_light() {
        stage(theme = ThemeMode.LIGHT) { AyahRuleSheet() }
        capture("reader-ayah-rule.png")
    }

    @Test
    fun reader_ayah_rule_dark() {
        stage(theme = ThemeMode.DARK) { AyahRuleSheet() }
        capture("reader-ayah-rule-dark.png")
    }

    @Test
    fun reader_shell_with_dock_and_selection() {
        stage(theme = ThemeMode.LIGHT, nowPlaying = nowPlaying()) {
            ReaderContent(state = state(ReadingSettings()))
        }
        composeRule.onNodeWithTag("verse-1:3").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("selection-actions").assertIsDisplayed()
        capture("reader-shell.png")
    }

    /** The preset chooser must read in the dark too: the close bubble and the preset pills. */
    @Test
    fun reader_shell_with_dock_and_selection_dark() {
        stage(theme = ThemeMode.DARK, nowPlaying = nowPlaying()) {
            ReaderContent(state = state(ReadingSettings()))
        }
        composeRule.onNodeWithTag("verse-1:3").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("selection-actions").assertIsDisplayed()
        composeRule.onNodeWithTag("selection-close").assertIsDisplayed()
        capture("reader-shell-selection-dark.png")
    }

    /**
     * Round 14, captured in the **English** chrome: the box's close button sits at the *beginning*
     * of the row, which is the left edge in LTR and the right edge in RTL — the same position in
     * the reader's reading order, not a mirrored afterthought.
     */
    @Test
    fun reader_shell_with_selection_en() {
        stage(language = AppLanguage.ENGLISH, theme = ThemeMode.LIGHT) {
            ReaderContent(state = state(ReadingSettings()))
        }
        composeRule.onNodeWithTag("verse-1:3").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("selection-close").assertIsDisplayed()
        capture("reader-shell-selection-en.png")
    }

    /**
     * Plan 03 D34, captured: with the app in **English**, the mushaf block keeps its RTL
     * anatomy — ayah number at the right, Rub el Hizb symbol at the left, Persian translation
     * flowing right-to-left — while the chrome (back bubble, header, dock, action box) follows
     * the English locale. This is the visual proof the owner asked for.
     */
    @Test
    fun reader_en_locale_keeps_the_reading_surface_rtl() {
        stage(language = AppLanguage.ENGLISH, theme = ThemeMode.LIGHT) {
            ReaderContent(state = state(ReadingSettings()))
        }
        capture("reader-en-rtl-content.png")
    }

    /**
     * The reader in Arabic chrome — the capture the in-app guide shows on an Arabic phone. The
     * mushaf's own anatomy is RTL by definition, so what this gates is the chrome around it: the
     * header, the action box and the dock must all resolve in `values-ar`.
     */
    @Test
    fun reader_ar_locale() {
        stage(language = AppLanguage.ARABIC, theme = ThemeMode.LIGHT) {
            ReaderContent(state = state(ReadingSettings()))
        }
        capture("reader-light-ar.png")
    }

    /**
     * Plan 03 D36 + round 4 D49: a page arranged by a layout preset — verse, Ansarian,
     * Al-Mizan-style tafsir, Khorramshahi — each layer named at the **end of the rule above its
     * own pane**, horizontally, with the custom kind and medium marks. This is the capture that
     * proves the old rotated gutter strip is gone and the label is aligned with its text.
     */
    @Test
    fun reader_layout_preset_with_layer_labels() {
        val preset = ir.hawraa.quran.domain.preset.Preset(
            clientId = "layout",
            name = "چیدمان نمونه",
            steps = listOf(
                ir.hawraa.quran.domain.preset.PresetStep.ayah(),
                ir.hawraa.quran.domain.preset.PresetStep.translation("fa.ansarian"),
                ir.hawraa.quran.domain.preset.PresetStep.tafsir("ar.muyassar"),
                ir.hawraa.quran.domain.preset.PresetStep.translation("fa.khorramshahi"),
            ),
        )
        val layers = ir.hawraa.quran.domain.preset.PageLayout.fromPreset(preset, content.layers)
        stage(theme = ThemeMode.LIGHT) {
            ReaderContent(
                state = state(ReadingSettings()).copy(
                    layoutLayers = layers,
                    layoutPresetId = preset.clientId,
                    layoutPresetName = preset.name,
                ),
            )
        }
        capture("reader-layout-labels.png")
    }

    @Test
    fun reader_layout_preset_with_layer_labels_dark() {
        val preset = ir.hawraa.quran.domain.preset.Preset(
            clientId = "layout",
            name = "چیدمان نمونه",
            steps = listOf(
                ir.hawraa.quran.domain.preset.PresetStep.ayah(),
                ir.hawraa.quran.domain.preset.PresetStep.translation("fa.ansarian"),
                ir.hawraa.quran.domain.preset.PresetStep.tafsir("ar.muyassar"),
            ),
        )
        val layers = ir.hawraa.quran.domain.preset.PageLayout.fromPreset(preset, content.layers)
        stage(theme = ThemeMode.DARK) {
            ReaderContent(
                state = state(ReadingSettings()).copy(
                    layoutLayers = layers,
                    layoutPresetId = preset.clientId,
                    layoutPresetName = preset.name,
                ),
            )
        }
        capture("reader-layout-labels-dark.png")
    }

    /**
     * The headline of plan 10: the **dual built-in** over the real bundled content shows the verse
     * then **both** Ansarian and Maleki panes. With Maleki now bundled, `layer-fa.maleki` is present
     * and displayed — the "two translations at once" the app was meant to do.
     */
    @Test
    fun reader_dual_builtin_shows_both_translations() {
        val layers = ir.hawraa.quran.domain.preset.PageLayout.fromPreset(
            ir.hawraa.quran.domain.preset.BuiltInPresets.automatic,
            content.layers,
        )
        stage(theme = ThemeMode.LIGHT) {
            ReaderContent(
                state = state(ReadingSettings()).copy(
                    layoutLayers = layers,
                    layoutPresetId = ir.hawraa.quran.domain.preset.BuiltInPresets.DUAL_CLIENT_ID,
                    layoutPresetName = ir.hawraa.quran.domain.preset.BuiltInPresets.automatic.name,
                ),
            )
        }
        composeRule.onAllNodesWithTag("layer-fa.ansarian").onFirst().assertIsDisplayed()
        composeRule.onAllNodesWithTag("layer-fa.maleki").onFirst().assertIsDisplayed()
        capture("reader-dual.png")
    }

    /**
     * A downloaded written translation on the arranged page (plan 09 task 6b): the merged pack's
     * text renders under the verse, its name rides the rule above its pane, and it is the same
     * layout path a bundled layer takes — nothing in the reader knows a pack came from the network.
     */
    @Test
    fun reader_renders_a_downloaded_translation_pack() {
        val pack = ir.hawraa.quran.domain.quran.TextLayerPack(
            key = "fa.fooladvand",
            kind = ir.hawraa.quran.domain.quran.LayerKind.TRANSLATION,
            nameFa = "فولادوند",
            nameEn = "Fooladvand",
            language = "fa",
            verses = content.pages
                .flatMap { page -> page.verses }
                .associate { it.key to "ترجمهٔ فولادوند — ${it.key}" },
        )
        val merged = content.mergedWith(listOf(pack))
        val preset = ir.hawraa.quran.domain.preset.Preset(
            clientId = "pack",
            name = "ترجمهٔ دانلودی",
            steps = listOf(
                ir.hawraa.quran.domain.preset.PresetStep.ayah(),
                ir.hawraa.quran.domain.preset.PresetStep.translation("fa.fooladvand"),
            ),
        )
        val layers = ir.hawraa.quran.domain.preset.PageLayout.fromPreset(preset, merged.layers)
        stage(theme = ThemeMode.LIGHT) {
            ReaderContent(
                state = state(ReadingSettings()).copy(
                    pages = merged.pages,
                    layoutLayers = layers,
                    layoutPresetId = preset.clientId,
                    layoutPresetName = preset.name,
                ),
            )
        }
        composeRule.onAllNodesWithTag("layer-fa.fooladvand").onFirst().assertIsDisplayed()
        capture("reader-pack-layer.png")
    }

    @Test
    fun reader_shell_with_dock_and_selection_en() {
        stage(language = AppLanguage.ENGLISH, theme = ThemeMode.LIGHT, nowPlaying = nowPlaying()) {
            ReaderContent(state = state(ReadingSettings()))
        }
        composeRule.onNodeWithTag("verse-1:3").performClick()
        capture("reader-shell-en.png")
    }

    /**
     * The dock with nothing playing. This is not a redundant capture: the player half is an
     * [androidx.compose.animation.AnimatedVisibility], so the idle state is a *different height*
     * and a *different seam* — and it is the state the app opens in.
     */
    @Test
    fun reader_shell_dock_idle() {
        stage(theme = ThemeMode.LIGHT) {
            ReaderContent(state = state(ReadingSettings()))
        }
        capture("reader-shell-idle.png")
    }

    @Test
    fun reader_shell_dock_idle_en() {
        stage(language = AppLanguage.ENGLISH, theme = ThemeMode.LIGHT) {
            ReaderContent(state = state(ReadingSettings()))
        }
        capture("reader-shell-idle-en.png")
    }

    /**
     * The manual pattern's ruler (D120): a glass tab and its close button at the physical right
     * edge, and a page-ink hairline running from them to the middle of the screen. It must read as
     * the same glass as the header and the dock, and the rule must be visible on parchment — a
     * white chrome hairline would vanish on the light page.
     */
    @Test
    fun reader_manual_rule_light() {
        stage(theme = ThemeMode.LIGHT) {
            ReaderContent(state = state(ReadingSettings()).withManualRule())
        }
        composeRule.onNodeWithTag("reader_mark_tab").assertIsDisplayed()
        composeRule.onNodeWithTag("reader_mark_close").assertIsDisplayed()
        capture("reader-manual-rule-light.png")
    }

    @Test
    fun reader_manual_rule_dark() {
        stage(theme = ThemeMode.DARK) {
            ReaderContent(state = state(ReadingSettings()).withManualRule())
        }
        composeRule.onNodeWithTag("reader_mark_tab").assertIsDisplayed()
        capture("reader-manual-rule-dark.png")
    }

    @Test
    fun reader_manual_rule_en() {
        stage(language = AppLanguage.ENGLISH, theme = ThemeMode.LIGHT) {
            ReaderContent(state = state(ReadingSettings()).withManualRule())
        }
        capture("reader-manual-rule-en.png")
    }

    /** The bar the way the view model publishes it: a manual session is open, nothing is playing. */
    private fun ReaderUiState.withManualRule(): ReaderUiState =
        copy(recitation = recitation.copy(manualPresetActive = true))

    // ── The two reader states the in-app guide illustrates ───────────────────────────────
    //
    // Both are captured in the three shipped locales, because they are the plates of the guide's
    // "Quran page" and "presets" chapters: a reader on an Arabic phone must see the same box and
    // the same ruler, in Arabic, as the one the manual describes.

    /**
     * A tapped verse and its floating action box.
     *
     * The click goes through the real node rather than setting a flag: the box's position is
     * computed from the selected verse's bounds, so a capture that skipped the gesture would
     * photograph a box anchored to nothing.
     */
    private fun selectionPlate(language: AppLanguage, name: String) {
        stage(language = language, theme = ThemeMode.LIGHT) {
            ReaderContent(state = state(ReadingSettings()))
        }
        // The opening verse, because it is the only one the first screen holds *entirely*: it sits
        // below the surah cartouche, so the box opens beside a verse that is whole, rather than
        // beside one sliced by the viewport edge or hidden under the dock.
        composeRule.onNodeWithTag("verse-1:1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("selection-actions").assertIsDisplayed()
        composeRule.onNodeWithTag("selection-preset-builtin.dual").assertIsDisplayed()
        // The box opens **below** the tapped verse, past the point where the guide's plate crops
        // (it shows the top of a capture). The plate is therefore a window that *ends* at the
        // subject: exactly one plate tall, so nothing is cropped from the sides either.
        val verse = composeRule.onNodeWithTag("verse-1:1").fetchSemanticsNode().boundsInRoot
        val box = composeRule.onNodeWithTag("selection-actions").fetchSemanticsNode().boundsInRoot
        capturePlateWindow(maxOf(verse.bottom, box.bottom), name)
    }

    /**
     * Save the root capture as a window one plate tall, ending at [bottom].
     *
     * `boundsInRoot` is in root pixels, the same space `captureToImage` returns, so the window is
     * measured rather than eyeballed. Its height is the plate's own aspect (`GuideGeometry`), which
     * is what keeps the plate from cropping the picture again.
     */
    private fun capturePlateWindow(bottom: Float, name: String) {
        composeRule.waitForIdle()
        val bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
        val plateHeight = (bitmap.width / HawraaGeometry().guide.shotAspect).roundToInt()
        val end = bottom.roundToInt().coerceIn(plateHeight, bitmap.height)
        val cropped = Bitmap.createBitmap(bitmap, 0, end - plateHeight, bitmap.width, plateHeight)
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, name).outputStream().use {
            cropped.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    /**
     * Round 26: opening the reader from the Home page's verse of the day lands with that verse
     * already selected, which is what raises the floating preset box above it.
     */
    @Test
    fun reader_opens_with_the_focus_verse_already_selected() {
        stage(theme = ThemeMode.LIGHT) {
            ReaderContent(
                state = state(ReadingSettings()).copy(focusVerse = 1 to 3, selectVerse = true),
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("selection-actions").assertIsDisplayed()
        composeRule.onNodeWithTag("selection-preset-builtin.dual").assertIsDisplayed()
        capture("reader-auto-selection.png")
    }

    /** The same floating preset box on the dark reading surface. */
    @Test
    fun reader_opens_with_the_focus_verse_already_selected_dark() {
        stage(theme = ThemeMode.DARK) {
            ReaderContent(
                state = state(ReadingSettings()).copy(focusVerse = 1 to 3, selectVerse = true),
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("selection-actions").assertIsDisplayed()
        composeRule.onNodeWithTag("selection-preset-builtin.dual").assertIsDisplayed()
        capture("reader-auto-selection-dark.png")
    }

    /** Round 26: the selection box ends in a fixed `+` that opens the new-preset modal. */
    @Test
    fun selection_box_ends_with_a_new_preset_button() {
        stage(theme = ThemeMode.LIGHT) {
            ReaderContent(state = state(ReadingSettings()))
        }
        composeRule.onNodeWithTag("verse-1:3").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("selection-actions").assertIsDisplayed()
        composeRule.onNodeWithTag("selection-new-preset").assertIsDisplayed()
        capture("reader-selection-new-preset.png")
    }

    @Test
    fun reader_selection_light_fa() =
        selectionPlate(AppLanguage.PERSIAN, "reader-selection-light-fa.png")

    @Test
    fun reader_selection_light_en() =
        selectionPlate(AppLanguage.ENGLISH, "reader-selection-light-en.png")

    @Test
    fun reader_selection_light_ar() =
        selectionPlate(AppLanguage.ARABIC, "reader-selection-light-ar.png")

    /** The manual session's centred ruler, in the three locales the guide ships. */
    private fun manualBarPlate(language: AppLanguage, name: String) {
        stage(language = language, theme = ThemeMode.LIGHT) {
            ReaderContent(state = state(ReadingSettings()).withManualRule())
        }
        composeRule.onNodeWithTag("reader_mark_tab").assertIsDisplayed()
        composeRule.onNodeWithTag("reader_mark_close").assertIsDisplayed()
        capture(name)
    }

    @Test
    fun reader_manual_bar_light_fa() =
        manualBarPlate(AppLanguage.PERSIAN, "reader-manual-bar-light-fa.png")

    @Test
    fun reader_manual_bar_light_en() =
        manualBarPlate(AppLanguage.ENGLISH, "reader-manual-bar-light-en.png")

    @Test
    fun reader_manual_bar_light_ar() =
        manualBarPlate(AppLanguage.ARABIC, "reader-manual-bar-light-ar.png")

    /** The dock in the dark theme: the fill, border and rim light all invert. */
    @Test
    fun reader_shell_dark() {
        stage(theme = ThemeMode.DARK, nowPlaying = nowPlaying()) {
            ReaderContent(state = state(ReadingSettings()))
        }
        capture("reader-shell-dark.png")
    }

    @Test
    fun reader_shell_dark_en() {
        stage(language = AppLanguage.ENGLISH, theme = ThemeMode.DARK, nowPlaying = nowPlaying()) {
            ReaderContent(state = state(ReadingSettings()))
        }
        capture("reader-shell-dark-en.png")
    }

    @Test
    fun reader_light_default_ink() {
        stage(theme = ThemeMode.LIGHT) {
            ReaderContent(state = state(ReadingSettings()))
        }
        capture("reader-light.png")
    }

    @Test
    fun reader_light_default_ink_en() {
        stage(language = AppLanguage.ENGLISH, theme = ThemeMode.LIGHT) {
            ReaderContent(state = state(ReadingSettings()))
        }
        capture("reader-light-en.png")
    }

    @Test
    fun reader_dark_gold_marks() {
        stage(theme = ThemeMode.DARK) {
            ReaderContent(state = state(ReadingSettings()))
        }
        capture("reader-dark.png")
    }

    @Test
    fun reader_dark_gold_marks_en() {
        stage(language = AppLanguage.ENGLISH, theme = ThemeMode.DARK) {
            ReaderContent(state = state(ReadingSettings()))
        }
        capture("reader-dark-en.png")
    }

    @Test
    fun reader_light_green_letters_burgundy_marks() {
        stage(theme = ThemeMode.LIGHT) {
            ReaderContent(
                state = state(
                    ReadingSettings(
                        fontSizeSp = 34,
                        letterInk = LetterInk.GREEN,
                        diacriticInk = DiacriticInk.BURGUNDY,
                    ),
                ),
            )
        }
        capture("reader-ink-variant.png")
    }

    /**
     * Page 2 opens Al-Baqarah: it is the first page that needs the standalone
     * basmala line and it carries the longest verses, so it exercises the wrapping
     * and the multi-line two-layer registration.
     */
    @Test
    fun reader_light_page_two_with_basmala() {
        val pageTwo = state(ReadingSettings()).copy(pages = content.pages.drop(1))
        stage(theme = ThemeMode.LIGHT) {
            ReaderContent(state = pageTwo)
        }
        capture("reader-page-two.png")
    }

    /**
     * Tapping the Arabic highlights the Arabic **only**: gold wash, leading-edge bar,
     * filled rosette — and its translation appears even though translations are switched
     * off in this state (the tap is a peek, not a settings change).
     */
    @Test
    fun reader_light_selected_verse() {
        stage(theme = ThemeMode.LIGHT) {
            ReaderContent(
                state = state(ReadingSettings(showTranslation = false)),
            )
        }
        composeRule.onNodeWithTag("verse-1:3").performClick()
        capture("reader-selected-verse.png")
    }

    /**
     * Tapping a translation highlights that translation **only** — the Arabic above it
     * stays unselected. This is the state the reader could not express before: verse and
     * translation are separate panes with separate state, so a later layout can show
     * three translations and a commentary and let the reader point at any one of them.
     */
    @Test
    fun reader_light_selected_translation_only() {
        stage(theme = ThemeMode.LIGHT) {
            ReaderContent(
                state = state(ReadingSettings(showTranslation = true)),
            )
        }
        composeRule.onNodeWithTag("translation-1:3-fa.ansarian").performClick()
        capture("reader-selected-translation.png")
    }

    /**
     * The end of al-Fatiha running straight into the al-Baqarah plate: page 1 ends and
     * page 2 begins with no break, no rule and no page number between them. This is the
     * continuous scroll, captured.
     */
    @Test
    fun reader_continuous_across_a_page_boundary() {
        stage(theme = ThemeMode.LIGHT) {
            ReaderContent(state = state(ReadingSettings()))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("mushaf-scroll").performScrollToIndex(6)
        capture("reader-page-boundary.png")
    }

    /**
     * Recitation state: the verse being recited tinted in the accent (not the gold of a tapped
     * verse), rosette filled, translation shown. Playback controls now live in the dock, which the
     * shell draws — see `reader_shell_with_dock_and_selection`.
     */
    @Test
    fun reader_light_recitation_playing() {
        stage(theme = ThemeMode.LIGHT) {
            ReaderContent(
                state = state(ReadingSettings()).copy(
                    recitation = RecitationUiState(
                        available = true,
                        reciterNameFa = "شهریار پرهیزگار",
                        reciterNameEn = "Shahriar Parhizgar",
                        isPlaying = true,
                        speed = PlaybackSpeed.ONE_AND_QUARTER,
                        repeatAyah = true,
                        playingVerse = 1 to 3,
                        hasQueue = true,
                    ),
                ),
            )
        }
        capture("reader-recitation.png")
    }

    /** The same state in the dark theme, paused mid-page. */
    @Test
    fun reader_dark_recitation_paused() {
        stage(theme = ThemeMode.DARK) {
            ReaderContent(
                state = state(ReadingSettings()).copy(
                    recitation = RecitationUiState(
                        available = true,
                        reciterNameFa = "شهریار پرهیزگار",
                        reciterNameEn = "Shahriar Parhizgar",
                        isPlaying = false,
                        playingVerse = 1 to 5,
                        hasQueue = true,
                    ),
                ),
            )
        }
        capture("reader-recitation-dark.png")
    }

    /**
     * Round 7, D56: the new drawn verse-number element [MahiMark], captured isolated at the numbers
     * that used to spill (1 / 2-digit / 3-digit incl. max 286) and in its three states (resting /
     * reader-marked / playing), light + dark. A screenshot a motif regression cannot hide behind
     * verse text.
     */
    @Test
    fun reader_mahi_mark_sheet() {
        stage(theme = ThemeMode.LIGHT) { MahiMarkSheet(dark = false) }
        capture("reader-mahi-mark-sheet.png")
    }

    @Test
    fun reader_mahi_mark_sheet_dark() {
        stage(theme = ThemeMode.DARK) { MahiMarkSheet(dark = true) }
        capture("reader-mahi-mark-sheet-dark.png")
    }

    /**
     * Round 7, D59: surah names follow the **app** language, not the device. Here the app is
     * Persian on an English device; both the page header and the surah separator must read Persian
     * (`nameFa`). The reverse (English app on Persian device) is covered by `reader-*-en`.
     */
    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-xxhdpi")
    fun reader_surah_names_follow_app_language_persian_on_english_device() {
        stage(language = AppLanguage.PERSIAN, theme = ThemeMode.LIGHT) {
            ReaderContent(state = state(ReadingSettings()))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("mushaf-scroll").performScrollToIndex(6)
        capture("reader-surah-names-fa-on-en-device.png")
    }

    /** The inverse: English app on a Persian device shows English names + LTR chrome. */
    @Test
    @Config(qualifiers = "fa-rIR-w411dp-h891dp-xxhdpi")
    fun reader_surah_names_follow_app_language_english_on_persian_device() {
        stage(language = AppLanguage.ENGLISH, theme = ThemeMode.LIGHT) {
            ReaderContent(state = state(ReadingSettings()))
        }
        capture("reader-surah-names-en-on-fa-device.png")
    }

    @Test
    fun reader_mahi_mark_286_isolated() {
        composeRule.setContent {
            ir.hawraa.quran.ui.theme.HawraaTheme(themeMode = ThemeMode.LIGHT) {
                androidx.compose.foundation.layout.Box(
                    Modifier.background(ir.hawraa.quran.ui.theme.LocalQuranColors.current.page).padding(24.dp),
                ) {
                    ir.hawraa.quran.ui.quran.MahiMark(number = 286)
                }
            }
        }
        capture("reader-mahi-286-isolated.png")
    }

    /**
     * Round 3, D64: the vertical rhythm at the type extremes. A very large Quran size must not
     * push the marker onto the frame edge or the rule onto its pane; a small one must not close
     * the gaps into a single block.
     */
    @Test
    fun reader_framing_large_type() {
        stage(theme = ThemeMode.LIGHT) {
            ReaderContent(state = state(ReadingSettings(fontSizeSp = 44)))
        }
        capture("reader-framing-large.png")
    }

    @Test
    fun reader_framing_small_type_dark() {
        stage(theme = ThemeMode.DARK) {
            ReaderContent(state = state(ReadingSettings(fontSizeSp = 22)))
        }
        capture("reader-framing-small-dark.png")
    }

    /** Round 3, D64: the longest verse (2:282) alone, so wrapping inside the frame is checked. */
    @Test
    fun reader_framing_longest_verse() {
        val base = state(ReadingSettings())
        val only = base.copy(
            pages = base.pages
                .map { page -> page.copy(verses = page.verses.filter { it.key == "2:282" }) }
                .filter { it.verses.isNotEmpty() },
        )
        stage(theme = ThemeMode.LIGHT) { ReaderContent(state = only) }
        capture("reader-framing-282.png")
    }

    /** Round 7, D58: dual translation (Ansarian + Maleki) — two clearly separate framed panes, dark. */
    @Test
    fun reader_dual_builtin_shows_both_translations_dark() {
        val layers = ir.hawraa.quran.domain.preset.PageLayout.fromPreset(
            ir.hawraa.quran.domain.preset.BuiltInPresets.automatic,
            content.layers,
        )
        stage(theme = ThemeMode.DARK) {
            ReaderContent(
                state = state(ReadingSettings()).copy(
                    layoutLayers = layers,
                    layoutPresetId = ir.hawraa.quran.domain.preset.BuiltInPresets.DUAL_CLIENT_ID,
                    layoutPresetName = ir.hawraa.quran.domain.preset.BuiltInPresets.automatic.name,
                ),
            )
        }
        capture("reader-dual-dark.png")
    }

    /**
     * Round 8, D68: the play seal on its own stage — resting and sounding, light and dark. The
     * review-size pair is the gate for "the icon does not look tappable": the rim, the wash and
     * the rounded triangle must survive both themes at the drawn 30 dp.
     */
    @Test
    fun reader_play_seals_sheet() {
        stage(theme = ThemeMode.LIGHT) { PlaySealSheet() }
        capture("reader-play-seals.png")
    }

    @Test
    fun reader_play_seals_sheet_dark() {
        stage(theme = ThemeMode.DARK) { PlaySealSheet() }
        capture("reader-play-seals-dark.png")
    }

    /**
     * A verse's seal must start **that ayah alone** — not the highlighted set, not the arrangement.
     */
    @Test
    fun verse_seal_plays_that_ayah_only() {
        val elements = mutableListOf<ir.hawraa.quran.domain.quran.VerseElement>()
        stage(theme = ThemeMode.LIGHT) {
            ReaderContent(
                state = state(ReadingSettings()),
                onPlayElement = { elements += it },
            )
        }
        composeRule.onAllNodesWithContentDescription("پخش آیه ۳").onFirst().performClick()
        composeRule.waitForIdle()

        org.junit.Assert.assertEquals(
            listOf(ir.hawraa.quran.domain.quran.VerseElement.verse(1, 3)),
            elements,
        )
    }

    /**
     * A layer's seal speaks **that layer alone** (guya audio where verified, TTS otherwise), and
     * never silently broadens into the verse's recitation.
     */
    @Test
    fun layer_seal_plays_that_layer_only() {
        val elements = mutableListOf<ir.hawraa.quran.domain.quran.VerseElement>()
        val expectedKey = state(ReadingSettings()).defaultLayer?.key
            ?: error("the default arrangement must carry a translation")
        stage(theme = ThemeMode.LIGHT) {
            ReaderContent(
                state = state(ReadingSettings()),
                onPlayElement = { elements += it },
            )
        }
        composeRule.onAllNodesWithContentDescription("پخش انصاریان").onFirst().performClick()
        composeRule.waitForIdle()

        org.junit.Assert.assertEquals(
            listOf(
                ir.hawraa.quran.domain.quran.VerseElement.translation(
                    1,
                    1,
                    expectedKey,
                ),
            ),
            elements,
        )
    }

    /**
     * Round 8, D71: a sounding verse's **seal border** becomes the playback rail — a sine ripple,
     * the played portion solid and a dot at the true fraction (42% here) — while its glyph turns
     * to pause. The verse frame stays a quiet jadval.
     */
    @Test
    fun reader_live_seal_verse() {
        val element = ir.hawraa.quran.domain.quran.VerseElement.verse(1, 3)
        stage(theme = ThemeMode.LIGHT) {
            ReaderContent(
                state = playingState(element),
                progressFraction = { 0.42f },
            )
        }
        capture("reader-live-seal.png")
    }

    /**
     * The recitation store slide: a sounding verse on the dark surface with the floating preset
     * window open over it, so the reader sees both the live seal and the patterns one tap away.
     */
    @Test
    fun reader_live_seal_verse_dark() {
        val element = ir.hawraa.quran.domain.quran.VerseElement.verse(1, 3)
        stage(theme = ThemeMode.DARK) {
            ReaderContent(
                state = playingState(element).copy(focusVerse = 1 to 3, selectVerse = true),
                progressFraction = { 0.42f },
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("selection-actions").assertIsDisplayed()
        composeRule.onNodeWithTag("selection-preset-builtin.dual").assertIsDisplayed()
        capture("reader-live-seal-dark.png")
    }

    /**
     * A sounding layer animates only its rule seal's border; the single layers frame stays a quiet
     * jadval, and only that layer's seal shows pause.
     */
    @Test
    fun reader_live_seal_layer() {
        val key = state(ReadingSettings()).defaultLayer?.key
            ?: error("the default arrangement must carry a translation")
        val element = ir.hawraa.quran.domain.quran.VerseElement.translation(1, 1, key)
        stage(theme = ThemeMode.LIGHT) {
            ReaderContent(
                state = playingState(element),
                progressFraction = { -1f },
            )
        }
        capture("reader-live-seal-layer.png")
    }

    /**
     * Tap-to-pause: a seal whose element is already sounding must resume/pause, not restart a new
     * one-verse run.
     */
    @Test
    fun sounding_seal_toggles_playback() {
        val element = ir.hawraa.quran.domain.quran.VerseElement.verse(1, 3)
        var toggles = 0
        val elements = mutableListOf<ir.hawraa.quran.domain.quran.VerseElement>()
        stage(theme = ThemeMode.LIGHT) {
            ReaderContent(
                state = playingState(element),
                onPlayElement = { elements += it },
                onPlayPause = { _, _ -> toggles++ },
            )
        }
        composeRule.onAllNodesWithContentDescription("توقف آیه ۳").onFirst().performClick()
        composeRule.waitForIdle()

        org.junit.Assert.assertEquals(1, toggles)
        org.junit.Assert.assertTrue(elements.isEmpty())
    }

    /**
     * Round 8 follow-up: selecting a single verse makes the floating box a **preset chooser**.
     * Tapping a preset starts exactly that recipe from the selected verse.
     */
    @Test
    fun selecting_a_verse_plays_the_chosen_preset_from_it() {
        var played: Pair<String, Pair<Int, Int>>? = null
        stage(theme = ThemeMode.LIGHT) {
            ReaderContent(
                state = state(ReadingSettings()),
                onPlayPreset = { clientId, from -> played = clientId to from },
            )
        }
        composeRule.onNodeWithTag("verse-1:3").performClick()
        composeRule.onNodeWithTag("selection-preset-builtin.dual").performClick()
        composeRule.waitForIdle()

        org.junit.Assert.assertEquals("builtin.dual" to (1 to 3), played)
    }

    /**
     * Round 8 second pass: starting a preset from the box also **switches the page layout** to it,
     * so the reading surface and the sound are the same recipe. "unset" distinguishes "not called"
     * from a real `null` (the bare default layout).
     */
    @Test
    fun choosing_a_preset_also_applies_that_layout() {
        var played: Pair<String, Pair<Int, Int>>? = null
        var layout: String? = "unset"
        stage(theme = ThemeMode.LIGHT) {
            ReaderContent(
                state = state(ReadingSettings()),
                onPlayPreset = { clientId, from -> played = clientId to from },
                onSetLayout = { layout = it },
            )
        }
        composeRule.onNodeWithTag("verse-1:3").performClick()
        composeRule.onNodeWithTag("selection-preset-builtin.dual").performClick()
        composeRule.waitForIdle()

        org.junit.Assert.assertEquals("builtin.dual", layout)
        org.junit.Assert.assertEquals("builtin.dual" to (1 to 3), played)
    }

    /**
     * Round 8 second pass: the box carries the **default** entry too (mirroring the layout sheet).
     * It restores the bare default arrangement and plays the built-in default recipe from the verse.
     */
    @Test
    fun the_default_preset_pill_restores_the_default_layout_and_plays_the_default_recipe() {
        var played: Pair<String, Pair<Int, Int>>? = null
        var layout: String? = "unset"
        stage(theme = ThemeMode.LIGHT) {
            ReaderContent(
                state = state(ReadingSettings()),
                onPlayPreset = { clientId, from -> played = clientId to from },
                onSetLayout = { layout = it },
            )
        }
        composeRule.onNodeWithTag("verse-1:3").performClick()
        composeRule.onNodeWithTag("selection-preset-default").performClick()
        composeRule.waitForIdle()

        org.junit.Assert.assertNull(layout)
        org.junit.Assert.assertEquals("builtin.dual" to (1 to 3), played)
    }

    /**
     * Round 14: the box asks exactly one question and **closes on the answer**. A row left open
     * over the page after the pattern has started invites a second tap on something already
     * running, and it covers the verse the reader just chose.
     */
    @Test
    fun choosing_a_preset_closes_the_box() {
        stage(theme = ThemeMode.LIGHT) {
            ReaderContent(state = state(ReadingSettings()))
        }
        composeRule.onNodeWithTag("verse-1:3").performClick()
        composeRule.onNodeWithTag("selection-preset-builtin.dual").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("selection-actions").assertDoesNotExist()
    }

    /**
     * Round 14: the way out sits at the **beginning** of the row and closes the box without
     * choosing anything — nothing plays, no layout changes.
     */
    @Test
    fun the_close_button_dismisses_the_box_without_playing() {
        var played: Pair<String, Pair<Int, Int>>? = null
        var layout: String? = "unset"
        stage(theme = ThemeMode.LIGHT) {
            ReaderContent(
                state = state(ReadingSettings()),
                onPlayPreset = { clientId, from -> played = clientId to from },
                onSetLayout = { layout = it },
            )
        }
        composeRule.onNodeWithTag("verse-1:3").performClick()
        composeRule.onNodeWithTag("selection-close").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("selection-actions").assertDoesNotExist()
        org.junit.Assert.assertNull(played)
        org.junit.Assert.assertEquals("unset", layout)
    }

    /**
     * Round 14: the trailing download bubble is gone. Downloading is a page task the player owns;
     * in this row it read as one more thing to do with *this verse*.
     */
    @Test
    fun the_box_offers_no_download_bubble() {
        stage(theme = ThemeMode.LIGHT) {
            ReaderContent(state = state(ReadingSettings()))
        }
        composeRule.onNodeWithTag("verse-1:3").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("selection-actions").assertIsDisplayed()
        composeRule.onNodeWithTag("selection-download").assertDoesNotExist()
    }

    private fun playingState(
        element: ir.hawraa.quran.domain.quran.VerseElement,
    ): ReaderUiState = state(ReadingSettings()).let {
        it.copy(
            recitation = it.recitation.copy(playingElement = element, isPlaying = true),
        )
    }
}

@androidx.compose.runtime.Composable
private fun PlaySealSheet() {
    androidx.compose.foundation.layout.Box(
        Modifier.fillMaxSize().background(ir.hawraa.quran.ui.theme.LocalQuranColors.current.page),
    ) {
        androidx.compose.foundation.layout.Column(Modifier.padding(24.dp)) {
            androidx.compose.foundation.layout.Row(
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                ir.hawraa.quran.ui.quran.ReaderPlayControl("آیۀ ۳", onClick = {})
                ir.hawraa.quran.ui.quran.ReaderPlayControl("آیۀ ۳", onClick = {}, playing = true)
                ir.hawraa.quran.ui.quran.VerseDivider(
                    modifier = Modifier.weight(1f),
                    label = "انصاریان",
                    onPlay = {},
                )
            }
            androidx.compose.foundation.layout.Spacer(Modifier.height(24.dp))
            androidx.compose.foundation.layout.Row(
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                androidx.compose.foundation.layout.Box(
                    Modifier.size(88.dp),
                    contentAlignment = androidx.compose.ui.Alignment.Center,
                ) {
                    ir.hawraa.quran.ui.quran.ReaderPlayControl("آیۀ ۳", onClick = {})
                }
                ir.hawraa.quran.ui.quran.ReaderPlayControl(
                    contentDescription = "آیۀ ۳",
                    onClick = {},
                    playing = true,
                )
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun MahiMarkSheet(dark: Boolean) {
    androidx.compose.foundation.layout.Box(
        Modifier.fillMaxSize().background(ir.hawraa.quran.ui.theme.LocalQuranColors.current.page),
    ) {
        androidx.compose.foundation.layout.Column(Modifier.padding(24.dp)) {
            androidx.compose.foundation.layout.Row(
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp),
            ) {
                ir.hawraa.quran.ui.quran.MahiMark(number = 1)
                ir.hawraa.quran.ui.quran.MahiMark(number = 9)
                ir.hawraa.quran.ui.quran.MahiMark(number = 12)
                ir.hawraa.quran.ui.quran.MahiMark(number = 99)
            }
            androidx.compose.foundation.layout.Spacer(Modifier.height(16.dp))
            androidx.compose.foundation.layout.Row(
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp),
            ) {
                ir.hawraa.quran.ui.quran.MahiMark(number = 100)
                ir.hawraa.quran.ui.quran.MahiMark(number = 286)
                ir.hawraa.quran.ui.quran.MahiMark(number = 17, highlight = ir.hawraa.quran.ui.theme.LocalQuranColors.current.mark)
                ir.hawraa.quran.ui.quran.MahiMark(number = 3, highlight = ir.hawraa.quran.ui.theme.LocalQuranColors.current.accent, playing = true)
            }
        }
    }
}

/**
 * The ayah rule on its own stage (round 19, D127): resting, reader-marked (gold), sounding (accent,
 * live seal) and the no-play case where only the number rides the line.
 */
@androidx.compose.runtime.Composable
private fun AyahRuleSheet() {
    val colors = ir.hawraa.quran.ui.theme.LocalQuranColors.current
    androidx.compose.foundation.layout.Box(
        Modifier.fillMaxSize().background(colors.page),
    ) {
        androidx.compose.foundation.layout.Column(Modifier.padding(24.dp)) {
            AyahRule(number = 3, canPlay = true, onPlay = {})
            androidx.compose.foundation.layout.Spacer(Modifier.height(16.dp))
            AyahRule(number = 12, canPlay = true, highlight = colors.mark, onPlay = {})
            androidx.compose.foundation.layout.Spacer(Modifier.height(16.dp))
            AyahRule(
                number = 286,
                canPlay = true,
                highlight = colors.accent,
                playing = true,
                onPlay = {},
            )
            androidx.compose.foundation.layout.Spacer(Modifier.height(16.dp))
            AyahRule(number = 7)
        }
    }
}
