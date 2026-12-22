package ir.hawraa.quran

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.core.app.ApplicationProvider
import ir.hawraa.quran.data.quran.QuranContentRepository
import ir.hawraa.quran.domain.AppLanguage
import ir.hawraa.quran.domain.ThemeMode
import ir.hawraa.quran.domain.quran.ContentLayer
import ir.hawraa.quran.domain.preset.Preset
import ir.hawraa.quran.domain.preset.PresetMode
import ir.hawraa.quran.domain.quran.LayerKind
import ir.hawraa.quran.domain.recitation.Reciter
import ir.hawraa.quran.domain.settings.DiacriticInk
import ir.hawraa.quran.domain.settings.LetterInk
import ir.hawraa.quran.domain.settings.ReadingSettings
import ir.hawraa.quran.domain.settings.RecitationSettings
import ir.hawraa.quran.ui.LocalizedApp
import ir.hawraa.quran.ui.screens.presets.PresetRow
import ir.hawraa.quran.ui.screens.settings.SettingsContent
import ir.hawraa.quran.ui.theme.HawraaTheme
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders the settings screen on the JVM and writes PNGs to `app/build/screenshots/` — the only
 * way to eyeball this screen without a device.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "fa-rIR-w411dp-h891dp-xxhdpi")
class SettingsScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val basmala by lazy {
        val context = ApplicationProvider.getApplicationContext<Context>()
        runBlocking { QuranContentRepository(context).content().basmalaUthmani }
    }

    private val translations = listOf(
        ContentLayer("fa.ansarian", LayerKind.TRANSLATION, "ترجمهٔ انصاریان", "Ansarian", "fa"),
        ContentLayer("fa.maleki", LayerKind.TRANSLATION, "ترجمهٔ ملکی", "Maleki", "fa"),
        ContentLayer("en.sahih", LayerKind.TRANSLATION, "ترجمهٔ صیحی", "Sahih International", "en"),
    )

    private val reciters = listOf(
        Reciter("parhizgar", "شهریار پرهیزگار", "Shahriar Parhizgar", "murattal", 48, "u1"),
        Reciter("alafasy", "مشاری راشد العفاسی", "Mishary Rashid al-Afasy", "murattal", 128, "u2"),
        Reciter("husary", "محمود خلیل الحصری", "Mahmoud Khalil al-Husary", "murattal", 128, "u3"),
        Reciter("minshawi", "محمد صدیق منشاوی", "Mohamed Siddiq al-Minshawi", "murattal", 128, "u4"),
    )


    private val presets = listOf(
        PresetRow(
            preset = Preset(
                clientId = "p-night",
                name = "شب‌خوانی",
                description = "آیه، ترجمه، سکوت کوتاه",
                updatedAtMs = 3_000L,
            ),
            coverage = null,
        ),
        PresetRow(
            preset = Preset(
                clientId = "p-morning",
                name = "صبحگاهی",
                description = "تلاوت ساده",
                updatedAtMs = 2_000L,
            ),
            coverage = null,
        ),
        PresetRow(
            preset = Preset(
                clientId = "p-default",
                name = "الگوی پیش‌فرض",
                description = null,
                isDefault = true,
                updatedAtMs = 1_000L,
            ),
            coverage = null,
        ),
        PresetRow(
            preset = Preset(
                clientId = "p-old",
                name = "قدیمی",
                description = "باید بیرون از فهرست تازه‌ها بماند",
                updatedAtMs = 10L,
            ),
            coverage = null,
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
        reading: ReadingSettings = ReadingSettings(
            fontSizeSp = 32,
            letterInk = LetterInk.INK,
            diacriticInk = DiacriticInk.GOLD,
        ),
        recitation: RecitationSettings = RecitationSettings(),
    ) {
        composeRule.setContent {
            LocalizedApp(language) {
                HawraaTheme(themeMode = theme) {
                    TestShell(selected = "settings") {
                        SettingsContent(
                            themeMode = theme,
                            language = language,
                            recitation = recitation,
                            presets = presets,
                            reciters = reciters,
                            reading = reading,
                            previewText = basmala,
                            translations = translations,
                            onBack = {},
                            onLanguage = {},
                            onThemeMode = {},
                            onFontSize = {},
                            onDefaultTranslation = {},
                            onGuide = {},
                            onLetterInk = {},
                            onDiacriticInk = {},
                        )
                    }
                }
            }
        }
        capture(name)
    }

    @Test
    fun settings_light_fa() = stage(
        language = AppLanguage.PERSIAN,
        theme = ThemeMode.LIGHT,
        name = "settings-light-fa.png",
    )

    @Test
    fun settings_dark_fa() = stage(
        language = AppLanguage.PERSIAN,
        theme = ThemeMode.DARK,
        name = "settings-dark-fa.png",
        reading = ReadingSettings(
            fontSizeSp = 36,
            letterInk = LetterInk.GREEN,
            diacriticInk = DiacriticInk.BURGUNDY,
        ),
        recitation = RecitationSettings(reciterKey = "alafasy"),
    )

    @Test
    fun settings_light_en() = stage(
        language = AppLanguage.ENGLISH,
        theme = ThemeMode.LIGHT,
        name = "settings-light-en.png",
    )

    @Test
    fun settings_dark_en() = stage(
        language = AppLanguage.ENGLISH,
        theme = ThemeMode.DARK,
        name = "settings-dark-en.png",
        reading = ReadingSettings(
            fontSizeSp = 28,
            letterInk = LetterInk.NAVY,
            diacriticInk = DiacriticInk.GREY,
        ),
        recitation = RecitationSettings(reciterKey = "parhizgar"),
    )

    @Test
    fun settings_redesign_controls_exist() {
        stage(
            language = AppLanguage.ENGLISH,
            theme = ThemeMode.LIGHT,
            name = "settings-redesign-controls.png",
        )
        composeRule.onNodeWithTag("settings_guide").assertExists()
        composeRule.onNodeWithTag("settings-font-size").assertExists()
        composeRule.onNodeWithTag("settings_face_vazeh2").performScrollTo().assertExists()
        composeRule.onNodeWithTag("settings-translations").performScrollTo().assertExists()
        composeRule.onNodeWithTag("reciter-chips").performScrollTo().assertExists()
        composeRule.onNodeWithTag("settings_presets").performScrollTo().assertExists()
        composeRule.onNodeWithTag("settings_add_preset").performScrollTo().assertExists()
        composeRule.onNodeWithTag("settings_downloads").performScrollTo().assertExists()
    }

    /**
     * The bundled Quran faces are single-weight, so the artificial letters-only thickness slider
     * was removed rather than shown. This pins that decision: the control must not come back
     * without a real multi-weight family behind it.
     */
    @Test
    fun settings_has_no_letter_weight_control() {
        stage(
            language = AppLanguage.ENGLISH,
            theme = ThemeMode.LIGHT,
            name = "settings-no-weight.png",
        )
        composeRule.onNodeWithTag("settings-font-weight").assertDoesNotExist()
        composeRule.onNodeWithTag("settings-letter-weight").assertDoesNotExist()
    }

    /** The presets container lists only the most recent three, newest first. */
    @Test
    fun settings_recent_presets_are_capped_and_ordered() {
        stage(
            language = AppLanguage.PERSIAN,
            theme = ThemeMode.LIGHT,
            name = "settings-presets-fa.png",
        )
        composeRule.onNodeWithTag("settings_presets").performScrollTo()
        composeRule.onNodeWithTag("settings_preset_p-night").assertExists()
        composeRule.onNodeWithTag("settings_preset_p-morning").assertExists()
        composeRule.onNodeWithTag("settings_preset_p-default").assertExists()
        // Fourth by recency: it belongs to the full presets page, not to Settings.
        composeRule.onNodeWithTag("settings_preset_p-old").assertDoesNotExist()
        capture("settings-presets-fa.png")
    }

    /** The tail of the page: the manage-all link, the downloads row and both attributions. */
    @Test
    fun settings_bottom_fa() {
        stage(
            language = AppLanguage.PERSIAN,
            theme = ThemeMode.LIGHT,
            name = "settings-bottom-fa.png",
        )
        composeRule.onNodeWithTag("settings_downloads").performScrollTo()
        capture("settings-bottom-fa.png")
    }

    /** Arabic is a first-class locale, not a fallback to Persian. */
    @Test
    fun settings_light_ar() = stage(
        language = AppLanguage.ARABIC,
        theme = ThemeMode.LIGHT,
        name = "settings-light-ar.png",
    )

    @Test
    fun settings_font_gallery_fa() {
        stage(
            language = AppLanguage.PERSIAN,
            theme = ThemeMode.LIGHT,
            name = "settings-font-gallery-fa.png",
            reading = ReadingSettings(
                fontSizeSp = 32,
                letterInk = LetterInk.NAVY,
                diacriticInk = DiacriticInk.GOLD,
            ),
        )
        composeRule.onNodeWithTag("settings-face-gallery").performScrollTo()
        capture("settings-font-gallery-fa.png")
    }

    /**
     * The store's font slide: the dark reading box with the six-face gallery under it. Scrolled
     * to the gallery so the live preview (the reading box) and all six faces share one frame.
     */
    @Test
    fun settings_dark_reading_box_fa() {
        stage(
            language = AppLanguage.PERSIAN,
            theme = ThemeMode.DARK,
            name = "settings-dark-reading-box-fa.png",
            reading = ReadingSettings(
                fontSizeSp = 36,
                letterInk = LetterInk.GREEN,
                diacriticInk = DiacriticInk.BURGUNDY,
            ),
            recitation = RecitationSettings(reciterKey = "alafasy"),
        )
        composeRule.onNodeWithTag("settings-reading-preview").assertExists()
        composeRule.onNodeWithTag("settings-face-gallery").performScrollTo()
        // `performScrollTo` only brings the gallery's top edge into view; pull the page up so
        // the live reading box and all six faces sit clear of the dock in one frame.
        composeRule.onAllNodes(hasScrollAction()).onFirst().performTouchInput {
            swipeUp(startY = centerY + 200f, endY = centerY - 500f, durationMillis = 300)
        }
        capture("settings-dark-reading-box-fa.png")
    }

    /**
     * The waqf legend lives below the fold, next to the face picker. Scroll to it so all four
     * inks — including the red "do not stop" — can actually be looked at.
     */
    private fun waqfLegend(theme: ThemeMode, name: String) {
        composeRule.setContent {
            LocalizedApp(AppLanguage.ENGLISH) {
                HawraaTheme(themeMode = theme) {
                    TestShell(selected = "settings") {
                        SettingsContent(
                            themeMode = theme,
                            language = AppLanguage.ENGLISH,
                            recitation = RecitationSettings(),
                            presets = presets,
                            reciters = reciters,
                            reading = ReadingSettings(),
                            previewText = basmala,
                            translations = translations,
                            onBack = {},
                            onLanguage = {},
                            onThemeMode = {},
                            onFontSize = {},
                            onDefaultTranslation = {},
                            onGuide = {},
                            onLetterInk = {},
                            onDiacriticInk = {},
                        )
                    }
                }
            }
        }
        composeRule.onNodeWithTag("reciter-chips").performScrollTo()
        capture(name)
    }

    @Test
    fun waqf_legend_light() = waqfLegend(ThemeMode.LIGHT, "waqf-legend-light.png")

    @Test
    fun waqf_legend_dark() = waqfLegend(ThemeMode.DARK, "waqf-legend-dark.png")

    /**
     * The recitation section lives below the fold; scroll to it so the reciter chips and
     * both attribution lines can actually be looked at.
     */
    @Test
    fun settings_recitation_section() {
        composeRule.setContent {
            LocalizedApp(AppLanguage.PERSIAN) {
                HawraaTheme(themeMode = ThemeMode.LIGHT) {
                    TestShell(selected = "settings") {
                        SettingsContent(
                            themeMode = ThemeMode.LIGHT,
                            language = AppLanguage.PERSIAN,
                            recitation = RecitationSettings(reciterKey = "parhizgar"),
                            presets = presets,
                            reciters = reciters,
                            reading = ReadingSettings(),
                            previewText = basmala,
                            translations = translations,
                            onBack = {},
                            onLanguage = {},
                            onThemeMode = {},
                            onFontSize = {},
                            onDefaultTranslation = {},
                            onGuide = {},
                            onLetterInk = {},
                            onDiacriticInk = {},
                        )
                    }
                }
            }
        }
        composeRule.onNodeWithTag("reciter-chips").performScrollTo()
        capture("settings-recitation-light-fa.png")
    }

    /**
     * The CC BY attribution for the ayah marker and the audio CDN credit must be present
     * in the product, not only in `assets/licenses/`. This is the assertion that keeps
     * them from being deleted as "unused string".
     */
    @Test
    fun settings_carries_both_attributions() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        composeRule.setContent {
            LocalizedApp(AppLanguage.PERSIAN) {
                HawraaTheme(themeMode = ThemeMode.LIGHT) {
                    TestShell(selected = "settings") {
                        SettingsContent(
                            themeMode = ThemeMode.LIGHT,
                            language = AppLanguage.PERSIAN,
                            recitation = RecitationSettings(),
                            presets = presets,
                            reciters = reciters,
                            reading = ReadingSettings(),
                            previewText = basmala,
                            translations = translations,
                            onBack = {},
                            onLanguage = {},
                            onThemeMode = {},
                            onFontSize = {},
                            onDefaultTranslation = {},
                            onGuide = {},
                            onLetterInk = {},
                            onDiacriticInk = {},
                        )
                    }
                }
            }
        }
        composeRule.onNodeWithTag("reciter-chips").assertExists()
        composeRule.onNodeWithText(context.getString(R.string.settings_credits)).assertExists()
        composeRule.onNodeWithText(context.getString(R.string.recitation_credit)).assertExists()
    }
}
