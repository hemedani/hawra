package ir.hawraa.quran

import ir.hawraa.quran.domain.search.QuranReference
import ir.hawraa.quran.domain.search.QuranReferenceParser
import ir.hawraa.quran.domain.search.SurahNames
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Verse-address parsing and surah-name resolution (plan 29). */
class QuranReferenceTest {

    private val surahs = SearchTestCorpus.index.surahs

    private fun verse(raw: String): QuranReference.Verse? = QuranReferenceParser.parse(raw, surahs)

    @Test
    fun colon_references_in_three_digit_systems() {
        assertEquals(QuranReference.Verse(2, 255), verse("2:255"))
        assertEquals(QuranReference.Verse(2, 255), verse("۲:۲۵۵"))
        assertEquals(QuranReference.Verse(2, 255), verse("٢:٢٥٥"))
        assertEquals(QuranReference.Verse(53, 12), verse("53:12"))
        assertEquals(QuranReference.Verse(2, 255), verse(" 2 : 255 "))
        assertEquals(QuranReference.Verse(2, 255), verse("surah 2:255"))
    }

    @Test
    fun surah_name_plus_ayah_in_persian_arabic_and_english() {
        assertEquals(QuranReference.Verse(2, 255), verse("البقرة ۲۵۵"))
        assertEquals(QuranReference.Verse(2, 255), verse("بقره 255"))
        assertEquals(QuranReference.Verse(2, 255), verse("Baqarah 255"))
        assertEquals(QuranReference.Verse(2, 255), verse("Al-Baqarah 255"))
        assertEquals(QuranReference.Verse(2, 255), verse("al baqarah 255"))
        assertEquals(QuranReference.Verse(18, 10), verse("کهف 10"))
        assertEquals(QuranReference.Verse(114, 1), verse("ناس ۱"))
        assertEquals(QuranReference.Verse(2, 255), verse("سوره ۲ آیه ۲۵۵"))
        assertEquals(QuranReference.Verse(2, 255), verse("surah 2 ayah 255"))
        assertEquals(QuranReference.Verse(2, 255), verse("2 255"))
    }

    @Test
    fun invalid_or_out_of_range_references_are_rejected_not_clamped() {
        assertNull(verse("2:0"))
        assertNull(verse("2:287"))
        assertNull(verse("115:1"))
        assertNull(verse("0:1"))
        assertNull(verse("hello world"))
        assertNull(verse(""))
        assertNull(verse("الله"))
        assertNull(verse("2:255:1"))
    }

    @Test
    fun surah_names_resolve_by_alias_article_and_unique_prefix() {
        assertEquals(2, SurahNames.resolve("بقره", surahs))
        assertEquals(2, SurahNames.resolve("البقرة", surahs))
        assertEquals(2, SurahNames.resolve("Baqarah", surahs))
        assertEquals(2, SurahNames.resolve("Al-Baqarah", surahs))
        assertEquals(2, SurahNames.resolve("albaqarah", surahs))
        assertEquals(18, SurahNames.resolve("کهف", surahs))
        assertEquals(18, SurahNames.resolve("الکهف", surahs))
        assertEquals(114, SurahNames.resolve("ناس", surahs))
        assertEquals(1, SurahNames.resolve("الفاتحة", surahs))
        assertEquals(1, SurahNames.resolve("فاتحه", surahs))
        assertNull(SurahNames.resolve("", surahs))
        assertNull(SurahNames.resolve("zzz", surahs))
    }

    @Test
    fun surah_field_values_handle_numbers_ranges_and_names() {
        assertEquals(listOf(2), SurahNames.resolveField("2", surahs))
        assertEquals(listOf(2, 3, 4, 5), SurahNames.resolveField("2-5", surahs))
        assertEquals(listOf(2), SurahNames.resolveField("البقرة", surahs))
        assertEquals(emptyList<Int>(), SurahNames.resolveField("115", surahs))
        assertNull(SurahNames.resolveField("5-2", surahs))
    }
}
