package ir.hawraa.quran

import ir.hawraa.quran.domain.quran.QuranContent
import ir.hawraa.quran.domain.quran.QuranPage
import ir.hawraa.quran.domain.quran.QuranVerse
import ir.hawraa.quran.domain.quran.SurahInfo
import ir.hawraa.quran.domain.quran.VerseOfDay
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The daily verse: stable within a day, different across days, and never a prostration.
 *
 * Pure JVM — the content is built by hand, so the rules are tested without an asset or a device.
 */
class VerseOfDayTest {

    private fun verse(surah: Int, ayah: Int, sajdah: Int? = null) = QuranVerse(
        key = "$surah:$ayah",
        surah = surah,
        ayah = ayah,
        textUthmani = "آية $surah:$ayah",
        juz = 1,
        hizb = 1,
        rubElHizb = 1,
        sajdah = sajdah,
    )

    private fun content(verses: List<QuranVerse>): QuranContent = QuranContent(
        schemaVersion = 2,
        mushaf = "hafs",
        basmalaUthmani = "",
        surahs = (1..3).associateWith { number ->
            SurahInfo(
                number = number,
                nameArabic = "سورة",
                nameFa = "سوره $number",
                nameEn = "Surah $number",
                ayahCount = verses.count { it.surah == number },
                revelationPlace = "makkah",
                bismillahPre = true,
            )
        },
        pages = listOf(QuranPage(page = 1, juz = 1, verses = verses)),
    )

    private val sample: QuranContent = content(
        buildList {
            for (ayah in 1..20) add(verse(1, ayah))
            // Three prostrations in the middle of the run, one of them an obligatory one.
            add(verse(1, 21, sajdah = 9))
            add(verse(2, 1, sajdah = 1))
            add(verse(2, 2, sajdah = 14))
        },
    )

    @Test
    fun `the same day always yields the same verse`() {
        val day = LocalDate.of(2026, 12, 12)
        val first = VerseOfDay.pick(sample, day)
        assertNotNull(first)
        repeat(20) { assertEquals(first, VerseOfDay.pick(sample, day)) }
    }

    @Test
    fun `consecutive days do not walk the book in order`() {
        val start = LocalDate.of(2026, 1, 1)
        val picks = (0 until 30).map { VerseOfDay.pick(sample, start.plusDays(it.toLong())) }
        // A `day % size` pick would give 23 distinct verses at most here and, far worse, in order.
        assertTrue("only ${picks.distinct().size} distinct verses", picks.distinct().size >= 15)
        val sequential = picks.zipWithNext().count { (a, b) ->
            a != null && b != null && b.ayah == a.ayah + 1
        }
        assertTrue("the pick walked the mushaf: $sequential steps", sequential <= 3)
    }

    @Test
    fun `a verse that carries a prostration is never chosen`() {
        val start = LocalDate.of(2025, 1, 1)
        repeat(400) { offset ->
            val picked = VerseOfDay.pick(sample, start.plusDays(offset.toLong()))
            assertNotNull(picked)
            assertNull("picked a prostration verse: ${picked?.key}", picked?.sajdah)
        }
    }

    @Test
    fun `every eligible verse is reachable`() {
        val eligible = VerseOfDay.eligible(sample)
        assertEquals(20, eligible.size)
        val start = LocalDate.of(2024, 1, 1)
        val seen = (0 until 500).mapNotNull { VerseOfDay.pick(eligible, start.plusDays(it.toLong())) }.toSet()
        assertEquals(eligible.toSet(), seen)
    }

    @Test
    fun `an empty book picks nothing`() {
        assertNull(VerseOfDay.pick(emptyList(), LocalDate.now()))
        assertEquals(0, VerseOfDay.indexFor(LocalDate.now(), 0))
    }

    @Test
    fun `the index always lands inside the list`() {
        val start = LocalDate.of(2000, 1, 1)
        repeat(2_000) { offset ->
            val index = VerseOfDay.indexFor(start.plusDays(offset.toLong()), 7)
            assertTrue("index $index out of range", index in 0 until 7)
        }
    }
}
