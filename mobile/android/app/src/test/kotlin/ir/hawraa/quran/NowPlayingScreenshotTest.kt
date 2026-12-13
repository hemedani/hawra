package ir.hawraa.quran

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import ir.hawraa.quran.data.quran.QuranContentRepository
import ir.hawraa.quran.domain.AppLanguage
import ir.hawraa.quran.domain.ThemeMode
import ir.hawraa.quran.domain.audio.AudioEnhancerSettings
import ir.hawraa.quran.domain.preset.PresetStepKind
import ir.hawraa.quran.domain.recitation.AudioOrigin
import ir.hawraa.quran.domain.recitation.PlaybackSpeed
import ir.hawraa.quran.ui.LocalizedApp
import ir.hawraa.quran.ui.components.AmbientCanvas
import ir.hawraa.quran.ui.recitation.NowPlayingStore
import ir.hawraa.quran.ui.recitation.PlayerPreset
import ir.hawraa.quran.ui.recitation.PlayerReciter
import ir.hawraa.quran.ui.recitation.PlayerUi
import ir.hawraa.quran.ui.recitation.PlayerVerse
import ir.hawraa.quran.ui.screens.player.AmbientToneBody
import ir.hawraa.quran.ui.screens.player.AudioEnhancerBody
import ir.hawraa.quran.ui.screens.player.NowPlayingSheet
import ir.hawraa.quran.ui.screens.player.PlayerContent
import ir.hawraa.quran.ui.theme.HawraaGeometry
import ir.hawraa.quran.ui.theme.HawraaTheme
import ir.hawraa.quran.ui.theme.LocalHawraaTokens
import ir.hawraa.quran.ui.theme.LocalMotionPreference
import ir.hawraa.quran.ui.theme.MotionPreference
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The full-screen player content, rendered on the JVM (real Skia + HarfBuzz + the bundled mushaf
 * face) into `app/build/screenshots/`. This is the visual gate for the ported Pejvak layout: the
 * verse must register on the opaque reading surface in both themes, the chrome must survive both
 * locales, and a juz track must show «جزء N» with no verse card.
 *
 * Motion is pinned to reduced so the hero entrance and the playing pulse are static; the capture
 * is the resting layout, not a frame from an animation.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "fa-rIR-w411dp-h891dp-xxhdpi")
class NowPlayingScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val content by lazy {
        val context = ApplicationProvider.getApplicationContext<Context>()
        runBlocking { QuranContentRepository(context).content() }
    }

    private val verse by lazy {
        content.pages.flatMap { p -> p.verses.map { p.page to it } }
            .first { it.second.surah == 1 && it.second.ayah == 3 }
    }

    /**
     * 1:7 is the verse that closes page 1, so it is the one the frame's single contextual note is owed
     * (plan 18, D96). Claiming the note on 1:3 would prove nothing about when it appears.
     */
    private val pageClosingVerse by lazy {
        content.pages.flatMap { p -> p.verses.map { p.page to it } }
            .first { it.second.surah == 1 && it.second.ayah == 7 }
    }

    private val store = NowPlayingStore().apply {
        bindPositionProvider { 7_400 to 21_000 }
    }

    private fun player(
        persian: Boolean,
        isPlaying: Boolean,
        juz: Int? = null,
        activePreset: Boolean = false,
        origin: AudioOrigin? = null,
        pageEnd: Boolean = false,
        busy: Boolean = false,
    ): PlayerUi {
        val v = if (pageEnd) pageClosingVerse.second else verse.second
        val at = if (pageEnd) pageClosingVerse else verse
        val presetName = if (persian) "آیه، ترجمه، آیه" else "Verse, translation, verse"
        return PlayerUi(
            surahNumber = 1,
            surahNameFa = "الفاتحة",
            surahNameEn = "Al-Fatiha",
            ayah = if (juz != null) 1 else v.ayah,
            juzNumber = juz,
            reciterNameFa = "شهریار پرهیزگار",
            reciterNameEn = "Shahriar Parhizgar",
            presetNameFa = if (activePreset) presetName else null,
            stepKind = if (activePreset) PresetStepKind.TRANSLATION else null,
            isPlaying = isPlaying,
            busy = busy,
            failed = false,
            speed = PlaybackSpeed.ONE_AND_QUARTER,
            repeatAyah = true,
            reciters = listOf(
                PlayerReciter("shakernejad", "حامد شاکرنژاد", "Hamed Shakernejad", perAyah = true),
                PlayerReciter("parhizgar", "شهریار پرهیزگار", "Shahriar Parhizgar", perAyah = true),
                PlayerReciter("alafasy", "مشاری العفاسی", "al-Afasy", perAyah = true),
            ),
            selectedReciterKey = "parhizgar",
            presets = listOf(
                PlayerPreset("p1", presetName, true, 3),
                PlayerPreset("p2", if (persian) "حفظ" else "Memorising", false, 4),
            ),
            featuredVerse = if (juz != null) {
                null
            } else {
                PlayerVerse(
                    surah = v.surah,
                    ayah = v.ayah,
                    page = at.first,
                    arabic = v.textUthmani,
                    translationNameFa = "انصاریان",
                    translationNameEn = "Ansarian",
                    translation = v.translations.firstOrNull()?.text
                        ?: if (persian) {
                            "ستایش خداوندی را که پروردگار جهانیان است."
                        } else {
                            "Praise belongs to the Lord of all the worlds."
                        },
                    pageEnd = pageEnd,
                )
            },
            downloadablePage = at.first,
            fontSizeSp = 30,
            origin = origin,
            ambientToneId = "forest",
            ambientLevel = 35,
        )
    }

    private fun render(
        mode: ThemeMode,
        persian: Boolean,
        isPlaying: Boolean,
        juz: Int? = null,
        activePreset: Boolean = false,
        origin: AudioOrigin? = null,
        pageEnd: Boolean = false,
        busy: Boolean = false,
    ) {
        composeRule.setContent {
            HawraaTheme(themeMode = mode) {
                Box(Modifier.fillMaxSize()) {
                    AmbientCanvas()
                    CompositionLocalProvider(
                        LocalMotionPreference provides MotionPreference.Reduced,
                    ) {
                        PlayerContent(
                            ui = player(persian, isPlaying, juz, activePreset, origin, pageEnd, busy),
                            store = store,
                            onClose = {},
                        )
                    }
                }
            }
        }
    }

    /**
     * Plan 06: audio served by a backup archive is named in the dock line, and only then.
     *
     * The claim being proved is small but user-visible — the reader is told where the audio came from
     * when it did not come from their own server, and is *not* told when it did. A wrong origin would
     * credit the wrong party for recitation, so the label has to be legible in both scripts.
     */
    @Test
    fun player_fallback_origin_fa() {
        render(ThemeMode.DARK, persian = true, isPlaying = true, origin = AudioOrigin.NOOR)
        capture("player-origin-fallback-fa.png")
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-xxhdpi")
    fun player_fallback_origin_en() {
        render(ThemeMode.DARK, persian = false, isPlaying = true, origin = AudioOrigin.MOBIN)
        capture("player-origin-fallback-en.png")
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-xxhdpi")
    fun player_normal_origin_has_no_label() {
        render(ThemeMode.DARK, persian = false, isPlaying = true, origin = AudioOrigin.SELF)
        capture("player-origin-self-en.png")
    }

    /**
     * Plan 18 D96: the frame's one contextual note, shown on the verse that earns it. The ordinary
     * `player-light-fa.png` is the negative half of the same claim — 1:3 sits mid-page and says nothing.
     */
    @Test
    fun player_page_end_fa() {
        render(ThemeMode.LIGHT, persian = true, isPlaying = true, pageEnd = true)
        capture("player-page-end-fa.png")
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-xxhdpi")
    fun player_page_end_en() {
        render(ThemeMode.DARK, persian = false, isPlaying = true, pageEnd = true)
        capture("player-page-end-en.png")
    }

    /**
     * Plan 19 D99: the player loader is a `SwimmerLoader`, not a Material arc. These captures run
     * under reduced motion, so they prove the mark renders as a still fish on a still current and
     * never crashes the Robolectric render — the animated orbit is the owner's on-device check.
     */
    @Test
    fun player_loading_light_fa() {
        render(ThemeMode.LIGHT, persian = true, isPlaying = true, busy = true)
        capture("player-loading-light-fa.png")
    }

    @Test
    fun player_loading_dark_fa() {
        render(ThemeMode.DARK, persian = true, isPlaying = true, busy = true)
        capture("player-loading-dark-fa.png")
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-xxhdpi")
    fun player_loading_light_en() {
        render(ThemeMode.LIGHT, persian = false, isPlaying = true, busy = true)
        capture("player-loading-light-en.png")
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-xxhdpi")
    fun player_loading_dark_en() {
        render(ThemeMode.DARK, persian = false, isPlaying = true, busy = true)
        capture("player-loading-dark-en.png")
    }

    private fun capture(name: String) {
        composeRule.waitForIdle()
        val bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /**
     * The dock's measured player half at the capture device's size, in root pixels.
     *
     * The sheet morphs out of this rect, so the mini capture is only truthful if the rect matches
     * where the dock would actually sit: inset by the dock margin, one player row tall, resting on
     * the bottom edge.
     */
    private fun sheetRect(): Rect {
        val metrics = ApplicationProvider.getApplicationContext<Context>().resources.displayMetrics
        val density = metrics.density
        val dock = HawraaGeometry().dock
        val margin = dock.margin.value * density
        val rowHeight = dock.playerHeight.value * density
        val bottom = metrics.heightPixels - margin
        return Rect(
            left = margin,
            top = bottom - rowHeight,
            right = metrics.widthPixels - margin,
            bottom = bottom,
        )
    }

    private fun renderSheet(
        mode: ThemeMode,
        language: AppLanguage,
        progress: Float,
    ) {
        store.publish(player(persian = language == AppLanguage.PERSIAN, isPlaying = true))
        store.setMiniPlayerRect(sheetRect())
        store.setExpanded(true)
        composeRule.setContent {
            LocalizedApp(language) {
                HawraaTheme(themeMode = mode) {
                    Box(Modifier.fillMaxSize()) {
                        AmbientCanvas()
                        CompositionLocalProvider(
                            LocalMotionPreference provides MotionPreference.Reduced,
                        ) {
                            NowPlayingSheet(
                                store = store,
                                backdropBlur = 0f,
                                progressOverride = progress,
                            )
                        }
                    }
                }
            }
        }
    }

    private fun sheet(progress: Float, state: String, mode: ThemeMode, language: AppLanguage) {
        renderSheet(mode, language, progress)
        val theme = if (mode == ThemeMode.LIGHT) "light" else "dark"
        val locale = if (language == AppLanguage.PERSIAN) "fa" else "en"
        capture("sheet-$state-$theme-$locale.png")
    }

    @Test
    fun player_light_persian_playing() {
        render(ThemeMode.LIGHT, persian = true, isPlaying = true, activePreset = true)
        capture("player-light-fa.png")
    }

    @Test
    fun player_dark_persian_paused() {
        render(ThemeMode.DARK, persian = true, isPlaying = false)
        capture("player-dark-fa.png")
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-xxhdpi")
    fun player_light_english() {
        render(ThemeMode.LIGHT, persian = false, isPlaying = true)
        capture("player-light-en.png")
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-xxhdpi")
    fun player_dark_english() {
        render(ThemeMode.DARK, persian = false, isPlaying = true)
        capture("player-dark-en.png")
    }

    /**
     * Arabic chrome, for the in-app guide.
     *
     * `PlayerContent` picks its numerals and its surah name from the *locale*, not from a flag, so
     * this capture is also the honest record of a gap: the payload ships `nameFa` / `nameEn` only,
     * and an Arabic phone therefore reads the transliterated name with Latin figures. It is a
     * content limitation, not a layout bug — the fix is Arabic names in the payload, not a third
     * branch in the player.
     */
    @Test
    @Config(qualifiers = "ar-rSA-w411dp-h891dp-xxhdpi")
    fun player_light_arabic() {
        render(ThemeMode.LIGHT, persian = false, isPlaying = true)
        capture("player-light-ar.png")
    }

    @Test
    fun player_dark_persian_juz() {
        render(ThemeMode.DARK, persian = true, isPlaying = true, juz = 1)
        capture("player-dark-fa-juz.png")
    }

    // The morph itself, pinned at the three frames that matter: the dock's own capsule, the
    // hand-off where content and the mini row cross-fade, and the full-screen player.
    @Test
    fun sheet_mini_light_fa() = sheet(0f, "mini", ThemeMode.LIGHT, AppLanguage.PERSIAN)

    @Test
    fun sheet_mini_dark_fa() = sheet(0f, "mini", ThemeMode.DARK, AppLanguage.PERSIAN)

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-xxhdpi")
    fun sheet_mini_light_en() = sheet(0f, "mini", ThemeMode.LIGHT, AppLanguage.ENGLISH)

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-xxhdpi")
    fun sheet_mini_dark_en() = sheet(0f, "mini", ThemeMode.DARK, AppLanguage.ENGLISH)

    @Test
    fun sheet_mid_light_fa() = sheet(0.5f, "mid", ThemeMode.LIGHT, AppLanguage.PERSIAN)

    @Test
    fun sheet_mid_dark_fa() = sheet(0.5f, "mid", ThemeMode.DARK, AppLanguage.PERSIAN)

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-xxhdpi")
    fun sheet_mid_light_en() = sheet(0.5f, "mid", ThemeMode.LIGHT, AppLanguage.ENGLISH)

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-xxhdpi")
    fun sheet_mid_dark_en() = sheet(0.5f, "mid", ThemeMode.DARK, AppLanguage.ENGLISH)

    @Test
    fun sheet_full_light_fa() = sheet(1f, "full", ThemeMode.LIGHT, AppLanguage.PERSIAN)

    @Test
    fun sheet_full_dark_fa() = sheet(1f, "full", ThemeMode.DARK, AppLanguage.PERSIAN)

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-xxhdpi")
    fun sheet_full_light_en() = sheet(1f, "full", ThemeMode.LIGHT, AppLanguage.ENGLISH)

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-xxhdpi")
    fun sheet_full_dark_en() = sheet(1f, "full", ThemeMode.DARK, AppLanguage.ENGLISH)

    /** The enhancer body is composed directly: its `ModalBottomSheet` never reaches `captureToImage()`. */
    private fun renderEnhancer(mode: ThemeMode, language: AppLanguage) {
        composeRule.setContent {
            LocalizedApp(language) {
                HawraaTheme(themeMode = mode) {
                    val tokens = LocalHawraaTokens.current
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(tokens.canvasBase)
                            .padding(24.dp),
                    ) {
                        CompositionLocalProvider(
                            LocalMotionPreference provides MotionPreference.Reduced,
                        ) {
                            AudioEnhancerBody(
                                settings = AudioEnhancerSettings(
                                    enabled = true,
                                    boostDb = 4.0,
                                    bassDb = 5.5,
                                    trebleDb = -3.0,
                                ),
                                available = true,
                                unavailableReason = null,
                                onUpdate = { _, _, _, _ -> },
                            )
                        }
                    }
                }
            }
        }
    }

    @Test
    fun enhancer_light_fa() {
        renderEnhancer(ThemeMode.LIGHT, AppLanguage.PERSIAN)
        capture("player-enhancer-light-fa.png")
    }

    @Test
    fun enhancer_light_en() {
        renderEnhancer(ThemeMode.LIGHT, AppLanguage.ENGLISH)
        capture("player-enhancer-light-en.png")
    }

    @Test
    fun enhancer_light_ar() {
        renderEnhancer(ThemeMode.LIGHT, AppLanguage.ARABIC)
        capture("player-enhancer-light-ar.png")
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-xxhdpi")
    fun enhancer_dark_en() {
        renderEnhancer(ThemeMode.DARK, AppLanguage.ENGLISH)
        capture("player-enhancer-dark-en.png")
    }

    /** The tone picker body: all seven beds, the level wave and the recording credits. */
    private fun renderTone(mode: ThemeMode, language: AppLanguage) {
        composeRule.setContent {
            LocalizedApp(language) {
                HawraaTheme(themeMode = mode) {
                    val tokens = LocalHawraaTokens.current
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(tokens.canvasBase)
                            .padding(24.dp),
                    ) {
                        CompositionLocalProvider(
                            LocalMotionPreference provides MotionPreference.Reduced,
                        ) {
                            AmbientToneBody(
                                toneId = "birds",
                                level = 45,
                                onSelect = {},
                                onLevel = {},
                            )
                        }
                    }
                }
            }
        }
    }

    @Test
    fun ambient_picker_light_fa() {
        renderTone(ThemeMode.LIGHT, AppLanguage.PERSIAN)
        capture("player-ambient-picker-light-fa.png")
    }

    @Test
    fun ambient_picker_dark_fa() {
        renderTone(ThemeMode.DARK, AppLanguage.PERSIAN)
        capture("player-ambient-picker-dark-fa.png")
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-xxhdpi")
    fun ambient_picker_light_en() {
        renderTone(ThemeMode.LIGHT, AppLanguage.ENGLISH)
        capture("player-ambient-picker-light-en.png")
    }

    @Test
    fun ambient_picker_light_ar() {
        renderTone(ThemeMode.LIGHT, AppLanguage.ARABIC)
        capture("player-ambient-picker-light-ar.png")
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-xxhdpi")
    fun ambient_picker_dark_en() {
        renderTone(ThemeMode.DARK, AppLanguage.ENGLISH)
        capture("player-ambient-picker-dark-en.png")
    }

    /** Zen mode is entered from the mark inside the featured card, then captured at rest. */
    private fun renderZen(mode: ThemeMode, persian: Boolean) {
        render(mode, persian, isPlaying = true)
        composeRule.onNodeWithTag("player-zen-enter").performClick()
        composeRule.waitForIdle()
        // Plan 18 D94: in zen the frame owns the only scroll on the axis. Proved here rather than
        // eyeballed, because a verse taller than the screen is the case that has to work.
        composeRule.onNodeWithTag("player-verse-scroll").assert(hasScrollAction())
    }

    /** The normal player scrolls in its body, so the frame must not also claim the axis (D94). */
    @Test
    fun player_frame_does_not_scroll_outside_zen() {
        render(ThemeMode.LIGHT, persian = true, isPlaying = true)
        composeRule.onNodeWithTag("player-verse-scroll").assert(hasScrollAction().not())
    }

    @Test
    fun zen_light_fa() {
        renderZen(ThemeMode.LIGHT, persian = true)
        capture("player-zen-light-fa.png")
    }

    @Test
    fun zen_dark_fa() {
        renderZen(ThemeMode.DARK, persian = true)
        capture("player-zen-dark-fa.png")
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-xxhdpi")
    fun zen_light_en() {
        renderZen(ThemeMode.LIGHT, persian = false)
        capture("player-zen-light-en.png")
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h891dp-xxhdpi")
    fun zen_dark_en() {
        renderZen(ThemeMode.DARK, persian = false)
        capture("player-zen-dark-en.png")
    }

    /**
     * Zen mode in Arabic chrome — the guide's Arabic plate. `persian = false` is deliberate: the
     * player's numerals follow the locale, so an Arabic phone reads Arabic-Indic figures, and the
     * payload's missing Arabic surah name is the same known gap `player_light_arabic` records.
     */
    @Test
    @Config(qualifiers = "ar-rSA-w411dp-h891dp-xxhdpi")
    fun zen_light_ar() {
        renderZen(ThemeMode.LIGHT, persian = false)
        capture("player-zen-light-ar.png")
    }
}
