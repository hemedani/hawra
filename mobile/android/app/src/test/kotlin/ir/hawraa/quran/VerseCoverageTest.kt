package ir.hawraa.quran

import ir.hawraa.quran.domain.download.DoneVerse
import ir.hawraa.quran.domain.download.VerseCoverage
import ir.hawraa.quran.domain.download.VerseSpan
import ir.hawraa.quran.domain.recitation.AyahNumbering
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What is already on the device, per edition.
 *
 * The coverage set is what stops the range grid offering a surah the reader already owns (plan 07
 * AD23), so the tests are about *boundaries*: a run of verses that starts at the first ayah, ends at
 * the last, or straddles a surah edge. An off-by-one here is invisible in a screenshot and obvious
 * to a reader who is told they have 285 of 286.
 */
class VerseCoverageTest {

    @Test
    fun nothing_done_answers_zero_everywhere() {
        val empty = VerseCoverage.EMPTY
        assertTrue(empty.isEmpty)
        assertEquals(0, empty.doneVerses)
        assertEquals(0, empty.doneInSurah(1))
        assertEquals(0, empty.doneInJuz(1))
        assertEquals(0, empty.doneInHizb(1))
        assertEquals(0f, empty.fraction, 0.0001f)
        assertFalse(empty.isSurahComplete(114))
    }

    @Test
    fun a_prefix_of_a_surah_is_counted_from_the_first_ayah() {
        val coverage = VerseCoverage.of((1..10).map { DoneVerse(2, it, 1_000L) })
        assertEquals(10, coverage.doneVerses)
        assertEquals(10, coverage.doneInSurah(2))
        assertEquals(5, coverage.doneIn(2, 1, 2, 5))
        // Verse 11 is not there, and the query is inclusive on both ends.
        assertEquals(0, coverage.doneIn(2, 11, 2, 20))
        assertEquals(5, coverage.doneIn(2, 6, 2, 10))
        assertFalse(coverage.isSurahComplete(2))
    }

    @Test
    fun a_whole_small_surah_reads_as_complete() {
        val last = AyahNumbering.SURAH_COUNT
        val count = AyahNumbering.ayahCount(last)
        val coverage = VerseCoverage.of((1..count).map { DoneVerse(last, it, 1_000L) })
        assertTrue(coverage.isSurahComplete(last))
        assertEquals(count, coverage.doneInSurah(last))
    }

    @Test
    fun a_span_that_crosses_a_surah_edge_is_counted_once() {
        // The end of al-Fatihah (7 ayahs) and the start of al-Baqarah (3 ayahs).
        val coverage = VerseCoverage.of(
            (1..7).map { DoneVerse(1, it, 1L) } + (1..3).map { DoneVerse(2, it, 1L) },
        )
        // Verses 5, 6 and 7 of al-Fatihah, then 1, 2 and 3 of al-Baqarah.
        assertEquals(6, coverage.doneIn(VerseSpan(1, 5, 2, 3)))
        assertEquals(3, coverage.doneIn(VerseSpan(2, 1, 2, 10)))
        assertTrue(coverage.isSpanComplete(VerseSpan(1, 1, 2, 3)))
        assertFalse(coverage.isSpanComplete(VerseSpan(1, 1, 2, 4)))
    }

    @Test
    fun a_duplicate_verse_counts_once_and_its_bytes_once() {
        val coverage = VerseCoverage.of(
            listOf(
                DoneVerse(2, 1, 500L),
                DoneVerse(2, 1, 500L),
                DoneVerse(2, 2, 400L),
            ),
        )
        assertEquals(2, coverage.doneVerses)
        assertEquals(900L, coverage.bytes)
    }

    @Test
    fun a_whole_juz_is_complete_only_at_its_last_verse() {
        val juz = 1
        val start = AyahNumbering.juzStart(juz)!!
        val firstGlobal = AyahNumbering.globalAyah(start.first, start.second)!!
        val size = VerseCoverage.EMPTY.sizeOfJuz(juz)
        // Juz 1 is al-Fatihah plus al-Baqarah to 2:141 — 7 + 141.
        assertEquals(148, size)

        val everyVerse = (0 until size).map { offset ->
            val pair = AyahNumbering.surahAyah(firstGlobal + offset)!!
            DoneVerse(pair.first, pair.second, 1L)
        }

        val nearly = VerseCoverage.of(everyVerse.dropLast(1))
        assertFalse(nearly.isJuzComplete(juz))
        assertEquals(size - 1, nearly.doneInJuz(juz))

        val full = VerseCoverage.of(everyVerse)
        assertTrue(full.isJuzComplete(juz))
        assertEquals(size, full.doneInJuz(juz))
    }

    @Test
    fun the_fraction_is_over_the_whole_mushaf() {
        val coverage = VerseCoverage.of(listOf(DoneVerse(1, 1, 1L)))
        assertEquals(1, coverage.doneVerses)
        assertEquals(1f / AyahNumbering.TOTAL_AYAHS, coverage.fraction, 0.000001f)
    }

    @Test
    fun a_whole_hizb_is_complete_only_at_its_last_verse() {
        val hizb = 1
        val start = AyahNumbering.hizbStart(hizb)!!
        val firstGlobal = AyahNumbering.globalAyah(start.first, start.second)!!
        val size = VerseCoverage.EMPTY.sizeOfHizb(hizb)
        // Hizb 1 is al-Fatihah plus al-Baqarah to 2:74 — 7 + 74.
        assertEquals(81, size)

        val everyVerse = (0 until size).map { offset ->
            val pair = AyahNumbering.surahAyah(firstGlobal + offset)!!
            DoneVerse(pair.first, pair.second, 1L)
        }

        val nearly = VerseCoverage.of(everyVerse.dropLast(1))
        assertFalse(nearly.isHizbComplete(hizb))
        assertEquals(size - 1, nearly.doneInHizb(hizb))

        val full = VerseCoverage.of(everyVerse)
        assertTrue(full.isHizbComplete(hizb))
        assertEquals(size, full.doneInHizb(hizb))
    }
}
