package ir.hawraa.quran

import ir.hawraa.quran.ui.components.ICON_GLYPHS
import ir.hawraa.quran.ui.screens.guide.GuideAppContent
import ir.hawraa.quran.ui.screens.guide.GuideLanguage
import ir.hawraa.quran.ui.screens.guide.GuideTopic
import ir.hawraa.quran.ui.screens.guide.text
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The app guide is content, and content rots silently: a paragraph with an empty Arabic string
 * renders as a blank card, and a plate whose asset was never regenerated renders as an empty frame
 * that still looks deliberate.
 *
 * These checks cover structural integrity and language completeness across all chapters, packaged
 * plates (`GuideAppContent.shots`), and explicit placeholder slots (`GuideAppContent.pendingShots`).
 */
class GuideAppContentTest {

    /** Tests run with the module directory as the working directory, like the screenshot suite. */
    private val assets = File("src/main/assets/guide")

    private fun bodies(language: GuideLanguage): List<String> =
        listOf(
            GuideAppContent.title.text(language),
            GuideAppContent.subtitle.text(language),
            GuideAppContent.placeholderLabel.text(language),
        ) + GuideAppContent.categories.flatMap { category ->
            listOf(category.title.text(language), category.intro.text(language)) +
                category.items.flatMap { item ->
                    listOfNotNull(
                        item.badge?.text(language),
                        item.title.text(language),
                        item.body.text(language),
                        item.tip?.text(language),
                        item.shot?.caption?.text(language),
                    ) +
                        item.recipe.map { it.text(language) } +
                        item.bullets.map { it.text(language) }
                }
        }

    @Test
    fun the_manual_is_the_first_topic_in_the_guide() {
        assertEquals(
            "The app guide must lead: it is the chapter a new reader needs first.",
            GuideTopic.APP,
            GuideTopic.entries.first(),
        )
    }

    @Test
    fun the_quick_start_chapter_leads_the_app_guide() {
        assertEquals(
            "Quick start must open the app guide so newcomers learn the core loop in a minute.",
            "quickstart",
            GuideAppContent.categories.first().key,
        )
        val quickStart = GuideAppContent.categories.first()
        assertTrue("quick start should have >= 4 steps", quickStart.items.size >= 4)
    }

    @Test
    fun every_paragraph_exists_in_all_three_languages() {
        GuideLanguage.entries.forEach { language ->
            val blanks = bodies(language).filter { it.isBlank() }
            assertTrue(
                "${language.code}: ${blanks.size} blank strings in the app guide",
                blanks.isEmpty(),
            )
        }
    }

    @Test
    fun the_three_languages_are_not_copies_of_each_other() {
        // A missing translation is often a pasted one: `values/` is Persian, so an Arabic string
        // that equals its Persian twin is the classic silent fallback.
        val fa = bodies(GuideLanguage.PERSIAN)
        val ar = bodies(GuideLanguage.ARABIC)
        val en = bodies(GuideLanguage.ENGLISH)
        assertEquals(fa.size, ar.size)
        assertEquals(fa.size, en.size)
        val identical = fa.indices.count { fa[it] == ar[it] }
        assertTrue("$identical Arabic strings are identical to the Persian ones", identical <= 2)
    }

    @Test
    fun every_shot_is_packaged_for_every_language() {
        val missing = GuideAppContent.shots.flatMap { shot ->
            GuideLanguage.entries
                .map { language -> File(assets, "${language.code}/${shot.key}.webp") }
                .filterNot { it.isFile }
        }
        assertTrue(
            "Run the screenshot suite, then tools/guide_assets.py. Missing: " +
                missing.joinToString { it.path },
            missing.isEmpty(),
        )
    }

    @Test
    fun every_packaged_plate_is_a_real_image() {
        GuideAppContent.shots.forEach { shot ->
            GuideLanguage.entries.forEach { language ->
                val file = File(assets, "${language.code}/${shot.key}.webp")
                assertTrue("${file.path} is suspiciously small", file.length() > 4_000)
                val header = file.inputStream().use { stream ->
                    ByteArray(4).also { stream.read(it) }
                }
                // "RIFF" — a WebP that is not a WebP is usually a failed copy, not a corrupt file.
                assertEquals(
                    "not a WebP: ${file.path}",
                    "RIFF",
                    String(header, Charsets.US_ASCII),
                )
            }
        }
    }

    @Test
    fun chapter_keys_and_shot_keys_are_unique() {
        val chapterKeys = GuideAppContent.categories.map { it.key }
        assertEquals(chapterKeys.size, chapterKeys.toSet().size)
        val shotKeys = GuideAppContent.allShots.map { it.key }
        assertEquals(shotKeys.size, shotKeys.toSet().size)
    }

    /**
     * The mushaf page, recitation presets, and main player + Zen mode are deep flagship chapters
     * and must stay substantial.
     */
    @Test
    fun the_page_the_presets_and_the_player_are_described_in_depth() {
        val page = GuideAppContent.categories.single { it.key == "page" }
        val presets = GuideAppContent.categories.single { it.key == "presets" }
        val player = GuideAppContent.categories.single { it.key == "player" }
        assertTrue("the page chapter has ${page.items.size} items", page.items.size >= 6)
        assertTrue("the presets chapter has ${presets.items.size} items", presets.items.size >= 4)
        assertTrue("the player chapter has ${player.items.size} items", player.items.size >= 4)

        // Each of these is a distinct thing on the page, and each must be its own item.
        val pageTitles = page.items.map { it.title.en.lowercase() }.joinToString(" | ")
        listOf("page", "surah", "layer", "boundar", "ayah", "ornament", "header", "face").forEach {
            assertTrue("the page chapter never mentions «$it»", pageTitles.contains(it))
        }

        val presetTitles = presets.items.map { it.title.en.lowercase() }.joinToString(" | ")
        listOf("preset", "mode", "field", "recent", "reader").forEach {
            assertTrue("the presets chapter never mentions «$it»", presetTitles.contains(it))
        }

        val playerTitles = player.items.map { it.title.en.lowercase() }.joinToString(" | ")
        listOf("player", "zen", "ambient", "enhancer").forEach {
            assertTrue("the player chapter never mentions «$it»", playerTitles.contains(it))
        }
    }

    @Test
    fun every_chapter_and_shot_carries_a_glyph_from_the_catalog() {
        val catalog = ICON_GLYPHS.keys
        GuideAppContent.categories.forEach { category ->
            assertTrue(
                "chapter «${category.key}» uses unknown glyph «${category.icon}»",
                category.icon in catalog,
            )
        }
        GuideAppContent.allShots.forEach { shot ->
            assertTrue(
                "shot «${shot.key}» uses unknown glyph «${shot.icon}»",
                shot.icon in catalog,
            )
        }
    }
}
