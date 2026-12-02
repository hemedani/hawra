package ir.hawraa.quran

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import ir.hawraa.quran.data.quran.QuranContentRepository
import ir.hawraa.quran.ui.screens.reader.MushafAtlas
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The atlas index behind the quick-move sheet (round 5, D54), pinned against the bundled mushaf.
 *
 * The atlas is the one place where five coordinates — surah, ayah, juz, hizb, page — are derived
 * from each other, so a wrong index does not look wrong: the sheet still draws, the needle still
 * moves, and the reader lands in the wrong half of the book. These assertions are the only thing
 * that catches that, which is why they are on exact pages rather than on "somewhere reasonable".
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class MushafAtlasTest {

    private val content by lazy {
        val context = ApplicationProvider.getApplicationContext<Context>()
        runBlocking { QuranContentRepository(context).content() }
    }

    private val indexed by lazy { MushafAtlas.build(content.pages, content.surahs) }

    private fun atlas(): MushafAtlas =
        requireNotNull(indexed) { "the bundled mushaf must index into an atlas" }

    @Test
    fun the_atlas_covers_the_whole_mushaf() {
        val atlas = atlas()
        assertEquals("the Madani mushaf is 604 pages", 604, atlas.pageCount)
        assertEquals(114, atlas.surahCount)
        assertEquals(30, atlas.juzCount)
        assertEquals(60, atlas.hizbCount)
        // One stop per page, in the mushaf's own order, with no page skipped or repeated.
        atlas.stops.forEachIndexed { index, stop ->
            assertEquals(index + 1, stop.page)
            assertEquals(index, stop.index)
        }
    }

    @Test
    fun a_verse_resolves_to_the_page_that_carries_it() {
        val atlas = atlas()
        assertEquals("al-Fatiha 1:1 opens the book", 0, atlas.pageIndexOf(1, 1))
        assertEquals("al-Baqarah 2:286 closes page 49", 48, atlas.pageIndexOf(2, 286))
        assertEquals("al-Kahf 18:10 is on page 294", 293, atlas.pageIndexOf(18, 10))
        assertEquals("an-Nas 114:6 closes the book", 603, atlas.pageIndexOf(114, 6))
    }

    @Test
    fun a_surah_knows_where_it_starts_and_how_long_it_is() {
        val atlas = atlas()
        val kahf = requireNotNull(atlas.surah(18))
        assertEquals(292, kahf.firstPageIndex)
        assertEquals(110, kahf.ayahCount)
        val baqarah = atlas.surah(2)!!
        assertEquals("the longest surah starts on page 2", 1, baqarah.firstPageIndex)
        assertEquals(286, baqarah.ayahCount)
        // Every span starts inside the book and starts after the surah before it.
        var previous = -1
        atlas.surahs.forEach { span ->
            assertTrue("surah ${span.number} starts at ${span.firstPageIndex}", span.firstPageIndex in 0 until 604)
            assertTrue("surah ${span.number} must follow ${previous + 1}", span.firstPageIndex >= previous)
            previous = span.firstPageIndex
        }
    }

    @Test
    fun the_juz_and_hizb_ladders_are_monotonic() {
        val atlas = atlas()
        assertEquals(0, atlas.juzStartIndex(1))
        assertEquals("juz 30 opens on page 582", 581, atlas.juzStartIndex(30))
        assertEquals(0, atlas.hizbStartIndex(1))
        // A hizb can begin in the middle of a page, and the atlas is page-granular, so it rounds
        // *forward* to the page that opens the hizb: hizb 60 starts on page 592, not on 604.
        assertEquals(591, atlas.hizbStartIndex(60))
        for (i in 2..atlas.juzCount) {
            assertTrue(
                "juz $i must not start before juz ${i - 1}",
                atlas.juzStartIndex(i) >= atlas.juzStartIndex(i - 1),
            )
        }
        for (i in 2..atlas.hizbCount) {
            assertTrue(
                "hizb $i must not start before hizb ${i - 1}",
                atlas.hizbStartIndex(i) >= atlas.hizbStartIndex(i - 1),
            )
        }
    }

    @Test
    fun the_bands_cover_the_ribbon_end_to_end() {
        val atlas = atlas()
        listOf(
            atlas.surahBoundaries(),
            atlas.juzBoundaries(),
            atlas.hizbBoundaries(),
        ).forEach { bounds ->
            assertEquals("the first band starts at the first page", 0, bounds.first())
            assertEquals("the last band ends at the last page", atlas.pageCount, bounds.last())
            for (i in 1 until bounds.size) {
                assertTrue("bands must not run backwards", bounds[i] >= bounds[i - 1])
            }
        }
    }

    @Test
    fun empty_content_yields_no_atlas() {
        assertNull(MushafAtlas.build(emptyList(), emptyMap()))
        assertNull(MushafAtlas.build(content.pages, emptyMap()))
    }
}
