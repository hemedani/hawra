package ir.hawraa.quran

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.unit.dp
import ir.hawraa.quran.domain.AppLanguage
import ir.hawraa.quran.domain.ThemeMode
import ir.hawraa.quran.ui.LocalizedApp
import ir.hawraa.quran.ui.screens.guide.AppGuideChapter
import ir.hawraa.quran.ui.screens.guide.GuideAppCategory
import ir.hawraa.quran.ui.screens.guide.GuideAppContent
import ir.hawraa.quran.ui.screens.guide.GuideContentScreen
import ir.hawraa.quran.ui.screens.guide.GuideLanguage
import ir.hawraa.quran.ui.screens.guide.GuideTopic
import ir.hawraa.quran.ui.theme.HawraaTheme
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Visual gate for the guide.
 *
 * The guide has no language switcher of its own any more: it reads the app locale, so every
 * capture here sets [AppLanguage] and lets the screen derive its copy. That is the whole point of
 * the change — one language for the app, one language for the guide, never two controls that can
 * disagree.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class GuideScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun stage(
        appLanguage: AppLanguage,
        topic: GuideTopic?,
        name: String,
        scrollTo: String? = null,
    ) {
        composeRule.setContent {
            LocalizedApp(appLanguage) {
                HawraaTheme(themeMode = ThemeMode.LIGHT) {
                    TestShell(selected = "settings") {
                        GuideContentScreen(
                            topic = topic,
                            onTopic = {},
                            onTopics = {},
                            onBack = {},
                        )
                    }
                }
            }
        }
        if (scrollTo != null) {
            composeRule.onNodeWithTag(scrollTo).performScrollTo()
        }
        composeRule.waitForIdle()
        val bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, name).outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test
    fun guide_topics_fa() = stage(AppLanguage.PERSIAN, null, "guide-topics-fa.png")

    @Test
    fun guide_topics_en() = stage(AppLanguage.ENGLISH, null, "guide-topics-en.png")

    @Test
    fun guide_topics_ar() = stage(AppLanguage.ARABIC, null, "guide-topics-ar.png")

    @Test
    fun guide_symbols_fa() = stage(
        AppLanguage.PERSIAN,
        GuideTopic.SYMBOLS,
        "guide-symbols-fa.png",
    )

    @Test
    fun guide_symbols_en() = stage(
        AppLanguage.ENGLISH,
        GuideTopic.SYMBOLS,
        "guide-symbols-en.png",
    )

    @Test
    fun guide_symbols_ar() = stage(
        AppLanguage.ARABIC,
        GuideTopic.SYMBOLS,
        "guide-symbols-ar.png",
    )

    @Test
    fun guide_prohibited_stop_example() = stage(
        AppLanguage.ENGLISH,
        GuideTopic.SYMBOLS,
        "guide-prohibited-stop.png",
        scrollTo = "guide-symbol-lam-alef",
    )

    /** The vowel cards carry a real explanation now, not a copy of the name. */
    @Test
    fun guide_vowel_cards_fa() = stage(
        AppLanguage.PERSIAN,
        GuideTopic.SYMBOLS,
        "guide-vowels-fa.png",
        scrollTo = "guide-symbol-fatha",
    )

    @Test
    fun guide_coming_soon_en() = stage(
        AppLanguage.ENGLISH,
        GuideTopic.RECITATION,
        "guide-coming-soon-en.png",
    )

    // ── The app guide ────────────────────────────────────────────────────────────────────
    //
    // Tall captures rather than one screenful: the page is a manual, and the thing worth gating is
    // the rhythm of chapter header → item cards → screenshot plate, which only reads across a few
    // thousand dp. The plates themselves are decoded from `assets/guide/`, so these captures also
    // prove the assets resolve at runtime and not only that the files exist.

    @Test
    @Config(qualifiers = "fa-rIR-w411dp-h2600dp-xxhdpi")
    fun guide_app_fa() = stage(AppLanguage.PERSIAN, GuideTopic.APP, "guide-app-fa.png")

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h2600dp-xxhdpi")
    fun guide_app_en() = stage(AppLanguage.ENGLISH, GuideTopic.APP, "guide-app-en.png")

    @Test
    @Config(qualifiers = "ar-rSA-w411dp-h2600dp-xxhdpi")
    fun guide_app_ar() = stage(AppLanguage.ARABIC, GuideTopic.APP, "guide-app-ar.png")

    /** The chapter the owner asked to be described in full: the Quran page's own layout. */
    @Test
    @Config(qualifiers = "fa-rIR-w411dp-h1800dp-xxhdpi")
    fun guide_app_page_chapter_fa() =
        chapter(GuideAppContent.categories.single { it.key == "page" }, "guide-app-page-fa.png")

    /** …and the other one: the recitation presets. */
    @Test
    @Config(qualifiers = "fa-rIR-w411dp-h2600dp-xxhdpi")
    fun guide_app_presets_chapter_fa() =
        chapter(GuideAppContent.categories.single { it.key == "presets" }, "guide-app-presets-fa.png")

    /** …and the main player, ambient studio, and Zen mode chapter. */
    @Test
    @Config(qualifiers = "fa-rIR-w411dp-h2600dp-xxhdpi")
    fun guide_app_player_chapter_fa() =
        chapter(GuideAppContent.categories.single { it.key == "player" }, "guide-app-player-fa.png")

    /**
     * A chapter on its own, at full length.
     *
     * A page-sized capture of the manual only ever shows its top; the two chapters that carry the
     * detail the owner asked for run past a screenful, so they are captured as themselves — header,
     * every item, every plate — rather than as a scroll position.
     */
    private fun chapter(category: GuideAppCategory, name: String) {
        composeRule.setContent {
            LocalizedApp(AppLanguage.PERSIAN) {
                HawraaTheme(themeMode = ThemeMode.LIGHT) {
                    TestShell(selected = "settings") {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 20.dp, vertical = 20.dp),
                        ) {
                            AppGuideChapter(
                                index = GuideAppContent.categories.indexOf(category),
                                category = category,
                                language = GuideLanguage.PERSIAN,
                            )
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        val bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, name).outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}
