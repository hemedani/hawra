package ir.hawraa.quran

import ir.hawraa.quran.data.quran.MushafIndexCodec
import ir.hawraa.quran.domain.quran.MushafIndex
import ir.hawraa.quran.domain.quran.PlayUntilScope
import ir.hawraa.quran.domain.quran.playUntilBoundary
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The mini-player's "play until" boundaries come from the same vetted mushaf partition the rest of
 * the reader uses. These tests pin the five scopes against the asset, so a change to the data or the
 * resolver cannot silently stop a verse early or late.
 */
class PlayUntilTest {

    private val index: MushafIndex by lazy {
        MushafIndexCodec.decode(File("src/main/assets/quran/mushaf-index.json").readText())
    }

    @Test
    fun page_stops_at_the_page_end() {
        val end = requireNotNull(index.playUntilBoundary(PlayUntilScope.PAGE, 1, 3))
        assertEquals(1, end.surah)
        assertEquals(7, end.ayah)
        assertEquals(7, end.global)
    }

    @Test
    fun surah_stops_at_the_pinned_surah_length() {
        val end = requireNotNull(index.playUntilBoundary(PlayUntilScope.SURAH, 2, 1))
        assertEquals(2, end.surah)
        assertEquals(286, end.ayah)
    }

    @Test
    fun rub_stops_at_the_end_of_the_quarter() {
        val end = requireNotNull(index.playUntilBoundary(PlayUntilScope.RUB, 1, 1))
        assertEquals(2, end.surah)
        assertEquals(25, end.ayah)

        val second = requireNotNull(index.playUntilBoundary(PlayUntilScope.RUB, 2, 26))
        assertEquals(2, second.surah)
        assertEquals(43, second.ayah)
    }

    @Test
    fun hizb_stops_at_the_end_of_the_hizb() {
        val end = requireNotNull(index.playUntilBoundary(PlayUntilScope.HIZB, 1, 1))
        assertEquals(2, end.surah)
        assertEquals(74, end.ayah)
    }

    @Test
    fun juz_stops_one_verse_before_the_next_juz() {
        val first = requireNotNull(index.playUntilBoundary(PlayUntilScope.JUZ, 1, 1))
        assertEquals(2, first.surah)
        assertEquals(141, first.ayah)

        val last = requireNotNull(index.playUntilBoundary(PlayUntilScope.JUZ, 114, 1))
        assertEquals(114, last.surah)
        assertEquals(6, last.ayah)
    }

    @Test
    fun a_verse_outside_the_mushaf_has_no_boundary() {
        assertNull(index.playUntilBoundary(PlayUntilScope.PAGE, 0, 0))
        assertNull(index.playUntilBoundary(PlayUntilScope.SURAH, 115, 1))
        assertNull(index.playUntilBoundary(PlayUntilScope.RUB, 1, 8))
        assertNull(index.playUntilBoundary(PlayUntilScope.JUZ, 115, 1))
    }

    @Test
    fun every_scope_from_every_verse_ends_at_or_after_that_verse() {
        for (surah in 1..114) {
            val count = ir.hawraa.quran.domain.recitation.AyahNumbering.ayahCount(surah)
            for (ayah in listOf(1, count)) {
                val start = requireNotNull(
                    ir.hawraa.quran.domain.recitation.AyahNumbering.globalAyah(surah, ayah),
                )
                PlayUntilScope.entries.forEach { scope ->
                    val end = requireNotNull(index.playUntilBoundary(scope, surah, ayah)) {
                        "no $scope boundary for $surah:$ayah"
                    }
                    assertEquals(
                        "$scope boundary ends before $surah:$ayah",
                        true,
                        end.global >= start,
                    )
                }
            }
        }
    }
}
