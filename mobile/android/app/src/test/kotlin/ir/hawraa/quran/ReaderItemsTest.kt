package ir.hawraa.quran

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import ir.hawraa.quran.data.quran.QuranContentRepository
import ir.hawraa.quran.domain.quran.BasmalaItem
import ir.hawraa.quran.domain.quran.MarkerItem
import ir.hawraa.quran.domain.quran.MarkerKind
import ir.hawraa.quran.domain.quran.ReaderItem
import ir.hawraa.quran.domain.quran.ReaderItems
import ir.hawraa.quran.domain.quran.SurahHeaderItem
import ir.hawraa.quran.domain.quran.VerseItem
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The continuous scroll is built from the same content the sessions and the audio use, so
 * what matters is the mapping: one item per verse, a surah plate only where a surah
 * starts, a basmala only where the mushaf prints one, and every item knowing its page.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class ReaderItemsTest {

    private val content by lazy {
        val context = ApplicationProvider.getApplicationContext<Context>()
        runBlocking { QuranContentRepository(context).content() }
    }

    private val items by lazy { ReaderItems.build(content.pages, content.surahs) }

    @Test
    fun one_item_per_verse_and_none_lost() {
        val verses = content.pages.sumOf { it.verses.size }
        assertEquals(verses, items.filterIsInstance<VerseItem>().size)
        assertEquals(6236, verses)
        assertEquals(604, content.pages.size)
        assertEquals(114, content.surahs.size)
    }

    @Test
    fun a_surah_plate_only_where_a_surah_starts() {
        val headers = items.filterIsInstance<SurahHeaderItem>()

        // The whole mushaf: every surah opens exactly once, in order.
        assertEquals((1..114).toList(), headers.map { it.surah.number })
        // …and each plate opens its surah: the first verse after it is that surah's ayah 1,
        // possibly behind a standalone basmala line (al-Baqarah has one, al-Fatiha does not).
        headers.forEach { header ->
            val index = items.indexOf(header)
            var next = items[index + 1]
            if (next is BasmalaItem) {
                assertEquals(header.surah.number, next.surah)
                next = items[index + 2]
            }
            assertTrue("plate for surah ${header.surah.number} is not followed by its verse", next is VerseItem)
            assertEquals(header.surah.number, (next as VerseItem).verse.surah)
            assertEquals(1, next.verse.ayah)
        }
    }

    @Test
    fun page_boundaries_carry_markers_not_plates() {
        // Plan 03 D39 amended the old rule: the scroll is demarcated (page rosettes, hizb/juz
        // bands) but never *paginated*. A surah plate still belongs where the surah starts —
        // al-Baqarah, running across pages 2–5, must carry exactly one plate.
        val baqarahPlates = items.filterIsInstance<SurahHeaderItem>().filter { it.surah.number == 2 }
        assertEquals(1, baqarahPlates.size)
        assertEquals(2, baqarahPlates.single().page)

        // Every one of the 604 pages carries a PAGE marker, and the marker is followed by the
        // page's verses — a marker is furniture, not a plate, and it never duplicates a surah opening.
        val pageMarkers = items.filterIsInstance<MarkerItem>().filter { it.kind == MarkerKind.PAGE }
        assertEquals((1..604).toList(), pageMarkers.map { it.value })
        val third = items.first { it is MarkerItem && it.kind == MarkerKind.PAGE && it.value == 3 }
        val next = items[items.indexOf(third) + 1]
        assertTrue("page 3 must open its verses right after its rosette", next is VerseItem)
        assertEquals(2, (next as VerseItem).verse.surah)
    }

    @Test
    fun hizb_and_rub_boundaries_come_from_the_asset() {
        // The asset now covers the whole mushaf, so juz/hizb boundaries exist; the first juz
        // boundary is the documented al-Baqarah 2:142, and the first rub' moves at 2:26.
        val markers = items.filterIsInstance<MarkerItem>()
        val firstJuz = markers.first { it.kind == MarkerKind.JUZ_START }
        val afterJuz = items[items.indexOf(firstJuz) + 1] as VerseItem
        assertEquals(2, afterJuz.verse.surah)
        assertEquals(142, afterJuz.verse.ayah)

        val rub = markers.first { it.kind == MarkerKind.RUB_START }
        val after = items[items.indexOf(rub) + 1]
        assertTrue(after is VerseItem && after.verse.ayah == 26 && after.verse.surah == 2)
    }

    @Test
    fun basmala_only_where_the_mushaf_prints_one() {
        val basmalas = items.filterIsInstance<BasmalaItem>()

        // al-Fatiha's basmala is ayah 1; at-Tawbah has none; every other surah needs the line.
        assertEquals((2..114).filter { it != 9 }, basmalas.map { it.surah })
        val index = items.indexOf(basmalas.first { it.surah == 2 })
        assertTrue(items[index + 1] is VerseItem)
        assertEquals(1, (items[index + 1] as VerseItem).verse.ayah)
    }

    @Test
    fun pages_are_monotonic_and_match_their_verse() {
        val byPage = content.pages.associateBy { it.page }
        var lastPage = 0
        items.forEach { item ->
            assertTrue("page went backwards at ${item.key}", item.page >= lastPage)
            lastPage = item.page
            if (item is VerseItem) {
                val declared = requireNotNull(byPage[item.page])
                assertTrue(
                    "verse ${item.verse.key} is listed under page ${item.page}",
                    declared.verses.any { it.key == item.verse.key },
                )
            }
        }
    }

    @Test
    fun keys_are_unique_across_the_whole_mushaf() {
        val keys = items.map(ReaderItem::key)
        assertEquals(keys.size, keys.toSet().size)
    }

    @Test
    fun lookups_used_by_resume_and_follow_along() {
        // Page 1 opens with its rosette (D39), then the plate and the seven ayahs.
        assertEquals(0, ReaderItems.indexOfPage(items, 1))
        assertTrue(items[0] is MarkerItem)
        // al-Fatiha is rosette + plate + its 7 ayahs = 9 items, so page 2 opens at index 9.
        assertEquals(9, ReaderItems.indexOfPage(items, 2))
        assertTrue("page 2 opens with its rosette, before the al-Baqarah plate", items[9] is MarkerItem)
        assertTrue(items[10] is SurahHeaderItem)
        assertEquals(-1, ReaderItems.indexOfPage(items, 605))

        val first = ReaderItems.indexOfVerse(items, 2, 1)
        assertTrue(first > 0)
        assertTrue(items[first] is VerseItem)
        assertEquals(-1, ReaderItems.indexOfVerse(items, 2, 287))
    }

    @Test
    fun empty_content_produces_an_empty_scroll() {
        assertTrue(ReaderItems.build(emptyList(), emptyMap()).isEmpty())
        assertEquals(-1, ReaderItems.indexOfPage(emptyList(), 1))
        assertEquals(-1, ReaderItems.indexOfVerse(emptyList(), 1, 1))
    }

    @Test
    fun surah_landing_opens_the_banner_not_the_first_ayah() {
        val start = ReaderItems.indexOfSurah(items, 61)
        assertTrue(items[start] is SurahHeaderItem)
        assertEquals(61, (items[start] as SurahHeaderItem).surah.number)
        // Ayah 1 of a surah lands on its banner, so the heading is what the reader arrives at.
        assertEquals(start, ReaderItems.indexOfLanding(items, 61, 1))
        // Any later ayah lands on the verse itself.
        val second = ReaderItems.indexOfLanding(items, 61, 2)
        assertTrue(items[second] is VerseItem)
        assertEquals(2, (items[second] as VerseItem).verse.ayah)
        // Unknown targets fall through to -1 rather than to an unrelated item.
        assertEquals(-1, ReaderItems.indexOfSurah(items, 115))
        assertEquals(-1, ReaderItems.indexOfLanding(items, 115, 1))
    }

    @Test
    fun a_page_can_span_two_surahs_and_the_scroll_knows_both() {
        // Page 551 carries the end of al-Mumtahana (60) and the opening of as-Saff (61). The
        // header names the first visible *verse*, never the page's first verse — that was the bug
        // that kept saying 60 while the reader was already in 61.
        val page = content.pages.first { it.page == 551 }
        assertEquals(listOf(60, 61), page.verses.map { it.surah }.distinct())

        val banner = ReaderItems.indexOfSurah(items, 61)
        val lastOf60 = items.subList(0, banner).last { it is VerseItem } as VerseItem
        assertEquals(60, lastOf60.verse.surah)
        val firstOf61 = items.subList(banner + 1, items.size).first { it is VerseItem } as VerseItem
        assertEquals(61, firstOf61.verse.surah)
        assertEquals(1, firstOf61.verse.ayah)
    }
}
