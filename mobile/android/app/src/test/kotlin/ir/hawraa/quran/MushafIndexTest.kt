package ir.hawraa.quran

import ir.hawraa.quran.data.quran.MushafIndexCodec
import ir.hawraa.quran.domain.quran.MushafIndex
import ir.hawraa.quran.domain.recitation.AyahNumbering
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The bundled mushaf index is what the downloads picker counts in: 604 pages and 60 hizbs, each a
 * run of verses. The counts are read from a vetted source (Tanzil metadata, coordinates only), so
 * the tests pin the whole artefact — the counts, the first and last division, and that both
 * partitions tile the mushaf exactly once with no gap and no overlap.
 */
class MushafIndexTest {

    private val index: MushafIndex by lazy {
        MushafIndexCodec.decode(File("src/main/assets/quran/mushaf-index.json").readText())
    }

    @Test
    fun the_index_holds_604_pages_and_60_hizbs() {
        assertEquals(604, index.pageCount)
        assertEquals(604, index.pages.size)
        assertEquals(60, index.hizbCount)
        assertEquals(60, index.hizbs.size)
        assertEquals(240, index.quarterCount)
        assertEquals(240, index.quarters.size)
    }

    @Test
    fun the_first_and_last_pages_are_the_mushaf_edges() {
        val first = requireNotNull(index.pageSpan(1))
        assertEquals(1, first.fromSurah)
        assertEquals(1, first.fromAyah)
        assertEquals(7, first.ayahCount)

        val last = requireNotNull(index.pageSpan(604))
        assertEquals(112, last.fromSurah)
        assertEquals(1, last.fromAyah)
        assertEquals(114, last.toSurah)
        assertEquals(6, last.toAyah)
        assertEquals(15, last.ayahCount)
    }

    @Test
    fun the_first_and_last_hizbs_are_the_mushaf_edges() {
        val first = requireNotNull(index.hizbSpan(1))
        assertEquals(1, first.fromSurah)
        assertEquals(1, first.fromAyah)
        // Hizb 2 starts at 2:75, so hizb 1 ends at 2:74.
        assertEquals(2, first.toSurah)
        assertEquals(74, first.toAyah)

        val last = requireNotNull(index.hizbSpan(60))
        // The last quarter (240) starts at 100:9, so hizb 60 (quarters 237–240) starts at 87:1.
        assertEquals(87, last.fromSurah)
        assertEquals(1, last.fromAyah)
        assertEquals(114, last.toSurah)
        assertEquals(6, last.toAyah)
    }

    @Test
    fun pages_tile_the_mushaf_exactly_once() {
        assertContiguous(index.pages)
        assertEquals(
            AyahNumbering.TOTAL_AYAHS,
            index.pages.sumOf { it.ayahCount },
        )
    }

    @Test
    fun hizbs_tile_the_mushaf_exactly_once() {
        assertContiguous(index.hizbs)
        assertEquals(
            AyahNumbering.TOTAL_AYAHS,
            index.hizbs.sumOf { it.ayahCount },
        )
    }

    @Test
    fun quarters_tile_the_mushaf_exactly_once() {
        assertContiguous(index.quarters)
        assertEquals(
            AyahNumbering.TOTAL_AYAHS,
            index.quarters.sumOf { it.ayahCount },
        )
    }

    @Test
    fun the_first_and_last_quarters_are_the_mushaf_edges() {
        val first = requireNotNull(index.quarterSpan(1))
        assertEquals(1, first.fromSurah)
        assertEquals(1, first.fromAyah)
        // Rub' 2 starts at 2:26, so rub' 1 ends at 2:25.
        assertEquals(2, first.toSurah)
        assertEquals(25, first.toAyah)

        val last = requireNotNull(index.quarterSpan(240))
        assertEquals(100, last.fromSurah)
        assertEquals(9, last.fromAyah)
        assertEquals(114, last.toSurah)
        assertEquals(6, last.toAyah)
    }

    @Test
    fun a_verse_resolves_to_the_page_hizb_and_rub_that_contain_it() {
        assertEquals(1, index.pageContaining(1, 1)?.index)
        assertEquals(2, index.pageContaining(2, 1)?.index)
        assertEquals(1, index.hizbContaining(2, 74)?.index)
        assertEquals(2, index.hizbContaining(2, 75)?.index)
        assertEquals(1, index.quarterContaining(2, 25)?.index)
        assertEquals(2, index.quarterContaining(2, 26)?.index)
        assertNull(index.pageContaining(115, 1))
        assertNull(index.hizbContaining(0, 0))
        assertNull(index.quarterContaining(1, 8))
    }

    /**
     * The player's page-end note (plan 18, D96) is answered from the content the reader actually
     * displays, while `playUntil(PAGE)` is answered from this partition. Two sources for one fact is
     * only safe while they cannot drift, so every page is pinned against its span, verse for verse.
     */
    @Test
    fun the_partition_and_the_bundled_pages_end_on_the_same_verse() {
        val pages = Json.parseToJsonElement(File("src/main/assets/quran/pages-v2.json").readText())
            .jsonObject.getValue("pages").jsonArray
        assertEquals(index.pageCount, pages.size)
        for (span in index.pages) {
            val verses = pages[span.index - 1].jsonObject.getValue("verses").jsonArray
            val first = verses.first().jsonObject
            val last = verses.last().jsonObject
            assertEquals("page ${span.index} start", "${span.fromSurah}:${span.fromAyah}", verseKey(first))
            assertEquals("page ${span.index} end", "${span.toSurah}:${span.toAyah}", verseKey(last))
            assertEquals("page ${span.index} count", span.ayahCount, verses.size)
        }
    }

    private fun verseKey(verse: JsonObject): String =
        "${verse.getValue("surah").jsonPrimitive.int}:${verse.getValue("ayah").jsonPrimitive.int}"

    @Test
    fun out_of_range_divisions_have_no_span() {
        assertNull(index.pageSpan(0))
        assertNull(index.pageSpan(605))
        assertNull(index.hizbSpan(0))
        assertNull(index.hizbSpan(61))
        assertNull(index.quarterSpan(0))
        assertNull(index.quarterSpan(241))
    }

    @Test
    fun every_page_and_hizb_resolves_to_real_ayahs() {
        for (page in 1..index.pageCount) {
            val span = requireNotNull(index.pageSpan(page)) { "no span for page $page" }
            assertNotNull(
                "page $page starts at an unknown ayah",
                AyahNumbering.globalAyah(span.fromSurah, span.fromAyah),
            )
            assertNotNull(
                "page $page ends at an unknown ayah",
                AyahNumbering.globalAyah(span.toSurah, span.toAyah),
            )
        }
        for (hizb in 1..index.hizbCount) {
            val span = requireNotNull(index.hizbSpan(hizb)) { "no span for hizb $hizb" }
            assertNotNull(
                "hizb $hizb starts at an unknown ayah",
                AyahNumbering.globalAyah(span.fromSurah, span.fromAyah),
            )
        }
    }

    private fun assertContiguous(spans: List<ir.hawraa.quran.domain.quran.DivisionSpan>) {
        assertEquals(1, spans.first().index)
        var cursor = 1
        spans.forEachIndexed { offset, span ->
            assertEquals("rank mismatch at offset $offset", offset + 1, span.index)
            val start = requireNotNull(AyahNumbering.globalAyah(span.fromSurah, span.fromAyah))
            val end = requireNotNull(AyahNumbering.globalAyah(span.toSurah, span.toAyah))
            assertEquals("gap or overlap before rank ${span.index}", cursor, start)
            assertTrue("inverted span at rank ${span.index}", end >= start)
            cursor = end + 1
        }
        assertEquals(AyahNumbering.TOTAL_AYAHS + 1, cursor)
    }
}
