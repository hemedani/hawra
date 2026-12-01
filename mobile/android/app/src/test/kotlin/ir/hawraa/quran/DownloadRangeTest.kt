package ir.hawraa.quran

import ir.hawraa.quran.domain.download.DownloadRange
import ir.hawraa.quran.domain.download.DownloadScope
import ir.hawraa.quran.domain.download.PageIndex
import ir.hawraa.quran.domain.download.RangeUnit
import ir.hawraa.quran.domain.download.VerseSpan
import ir.hawraa.quran.domain.recitation.AyahNumbering
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The span resolver, tested without the mushaf.
 *
 * Every verified edition in the catalogue is verse-by-verse, so the unit a reader picks (surah, juz,
 * page) is only a way of *naming* a run of verses (plan 07 AD20). These tests pin the two things
 * that can silently go wrong: the ayah count a download is quoted at, and the wire scope — a wrong
 * scope downloads the wrong verses, and a scope that is too wide re-downloads what is already on
 * disk.
 */
class DownloadRangeTest {

    /** A two-page mushaf: page 1 is al-Fatihah, page 2 is the first five of al-Baqarah. */
    private val twoPages = object : PageIndex {
        override val pageCount: Int = 2
        override fun span(page: Int): VerseSpan? = when (page) {
            1 -> VerseSpan(1, 1, 1, 7)
            2 -> VerseSpan(2, 1, 2, 5)
            else -> null
        }
    }

    /** No mushaf loaded yet — the state a fresh install reaches the page unit in. */
    private val noPages = object : PageIndex {
        override val pageCount: Int = 0
        override fun span(page: Int): VerseSpan? = null
    }

    @Test
    fun the_whole_quran_is_every_verse() {
        val resolved = DownloadRange(RangeUnit.ALL).resolve(twoPages)!!
        assertEquals(AyahNumbering.TOTAL_AYAHS, resolved.ayahs)
        assertEquals(VerseSpan(1, 1, 114, 6), resolved.span)
        // A whole mushaf is never one narrow scope, even when the unit is "all".
        assertEquals(DownloadScope.Range(1, 1, 114, 6), resolved.scope)
    }

    @Test
    fun a_single_surah_keeps_the_narrow_scope_so_it_dedupes_with_what_is_on_disk() {
        val resolved = DownloadRange(RangeUnit.SURAH, from = 2, to = 2).resolve(twoPages)!!
        assertEquals(DownloadScope.Surah(2), resolved.scope)
        assertEquals(AyahNumbering.ayahCount(2), resolved.ayahs)
        assertEquals(VerseSpan(2, 1, 2, AyahNumbering.ayahCount(2)), resolved.span)
    }

    @Test
    fun a_surah_span_becomes_a_range_scope() {
        val resolved = DownloadRange(RangeUnit.SURAH, from = 2, to = 5).resolve(twoPages)!!
        // 286 + 200 + 176 + 120
        assertEquals(782, resolved.ayahs)
        assertEquals(DownloadScope.Range(2, 1, 5, 120), resolved.scope)
    }

    @Test
    fun a_single_juz_keeps_the_juz_scope_and_stops_at_the_next_juz_boundary() {
        val resolved = DownloadRange(RangeUnit.JUZ, from = 1, to = 1).resolve(twoPages)!!
        assertEquals(DownloadScope.Juz(1), resolved.scope)
        // Juz 1 is al-Fatihah plus al-Baqarah up to 2:141 = 7 + 141.
        assertEquals(148, resolved.ayahs)
    }

    @Test
    fun the_last_juz_ends_at_the_last_verse_not_past_it() {
        val resolved = DownloadRange(RangeUnit.JUZ, from = 30, to = 30).resolve(twoPages)!!
        assertEquals(DownloadScope.Juz(30), resolved.scope)
        assertEquals(78 to 1, resolved.span.fromSurah to resolved.span.fromAyah)
        assertEquals(114 to 6, resolved.span.toSurah to resolved.span.toAyah)
    }

    @Test
    fun a_page_span_resolves_against_the_bundled_mushaf() {
        val resolved = DownloadRange(RangeUnit.PAGE, from = 1, to = 2).resolve(twoPages)!!
        assertEquals(VerseSpan(1, 1, 2, 5), resolved.span)
        // Seven ayahs of al-Fatihah plus the first five of al-Baqarah.
        assertEquals(12, resolved.ayahs)
        // The wire has no page scope, so a page span is always sent as a verse range.
        assertEquals(DownloadScope.Range(1, 1, 2, 5), resolved.scope)
    }

    @Test
    fun the_page_unit_resolves_to_nothing_when_the_mushaf_is_not_loaded() {
        assertNull(DownloadRange(RangeUnit.PAGE, from = 1, to = 2).resolve(noPages))
    }

    @Test
    fun an_inverted_pick_is_ordered_rather_than_emptied() {
        val reversed = DownloadRange(RangeUnit.SURAH, from = 5, to = 2)
        assertEquals(2, reversed.start)
        assertEquals(5, reversed.end)
        assertEquals(782, reversed.resolve(twoPages)!!.ayahs)
    }

    @Test
    fun an_index_past_the_table_is_clamped_not_dropped() {
        val tooWide = DownloadRange(RangeUnit.SURAH, from = 100, to = 200)
        val resolved = tooWide.resolve(twoPages)!!
        assertEquals(114 to 6, resolved.span.toSurah to resolved.span.toAyah)
    }

    @Test
    fun the_unit_reports_its_own_last_index() {
        assertEquals(AyahNumbering.SURAH_COUNT, RangeUnit.SURAH.last(pageCount = 604))
        assertEquals(AyahNumbering.JUZ_COUNT, RangeUnit.JUZ.last(pageCount = 604))
        assertEquals(AyahNumbering.HIZB_COUNT, RangeUnit.HIZB.last(pageCount = 604))
        assertEquals(604, RangeUnit.PAGE.last(pageCount = 604))
        assertEquals(1, RangeUnit.ALL.last(pageCount = 604))
        // A page unit with no mushaf has nothing to point at.
        assertEquals(0, RangeUnit.PAGE.last(pageCount = 0))
    }

    @Test
    fun a_single_hizb_ends_at_the_next_hizb_boundary() {
        val resolved = DownloadRange(RangeUnit.HIZB, from = 1, to = 1).resolve(twoPages)!!
        // Hizb 1 is al-Fatihah plus al-Baqarah up to 2:74 = 7 + 74.
        assertEquals(VerseSpan(1, 1, 2, 74), resolved.span)
        assertEquals(81, resolved.ayahs)
        // The wire has no hizb scope, so a hizb span is sent as a verse range.
        assertEquals(DownloadScope.Range(1, 1, 2, 74), resolved.scope)
    }

    @Test
    fun the_last_hizb_ends_at_the_last_verse_not_past_it() {
        val resolved = DownloadRange(RangeUnit.HIZB, from = 60, to = 60).resolve(twoPages)!!
        assertEquals(87 to 1, resolved.span.fromSurah to resolved.span.fromAyah)
        assertEquals(114 to 6, resolved.span.toSurah to resolved.span.toAyah)
    }
}
