package ir.hawraa.quran.domain.quran

/**
 * The reader as one continuous scroll instead of numbered pages.
 *
 * The mushaf flows: a surah banner where a surah starts, the basmala line where the
 * mushaf prints one, then verse after verse, running straight through page boundaries.
 * Pages still exist — sessions, recitation queues and the resume point are page-based —
 * but they are no longer *shown*, so there is nothing to paginate and nothing to count.
 *
 * Pure and list-shaped so the layout can be unit-tested without Compose, and so the
 * mapping "which page am I looking at" stays a lookup rather than a pager side effect.
 */
sealed interface ReaderItem {
    /** Mushaf page this item belongs to. Carried on every item so scrolling can report it. */
    val page: Int

    /** Stable identity for the lazy list; unique across the whole mushaf. */
    val key: String
}

/** Surah plate. Emitted once, where the surah starts. */
data class SurahHeaderItem(
    override val page: Int,
    val surah: SurahInfo,
    val juz: Int,
) : ReaderItem {
    override val key: String get() = "surah-${surah.number}"
}

/** The standalone basmala line that opens a surah (not an ayah, except in al-Fatiha). */
data class BasmalaItem(
    override val page: Int,
    val surah: Int,
) : ReaderItem {
    override val key: String get() = "basmala-$surah"
}

data class VerseItem(
    override val page: Int,
    val verse: QuranVerse,
) : ReaderItem {
    override val key: String get() = "verse-${verse.key}"
}

/**
 * An inline mushaf demarcation (plan 03 D39): where the printed edition would show a page
 * rosette or a hizb/juz band. Like every other item it carries its [page], so "which page is
 * on top of the screen" keeps working through markers.
 */
enum class MarkerKind { PAGE, JUZ_START, HIZB_START, RUB_START }

data class MarkerItem(
    override val page: Int,
    val kind: MarkerKind,
    /** The number the marker names: a page, juz or hizb/rub' index. */
    val value: Int,
    /**
     * The division that ends where this one starts (round 2, D45): a juz or hizb boundary is
     * ONE separator carrying both names, not two stacked bands.
     */
    val endValue: Int? = null,
) : ReaderItem {
    override val key: String get() = "marker-${kind.name.lowercase()}-$value"
}

object ReaderItems {

    /**
     * Flattens [pages] (already in mushaf order) into the scroll.
     *
     * A surah header is emitted when the surah changes, *not* at every page boundary:
     * with continuous scrolling a page break inside al-Baqarah has nothing to announce,
     * and repeating the plate every page would be exactly the pagination we removed.
     *
     * Demarcation markers (plan 03 D39) are a different thing from a plate: they name the
     * boundary the reader crossed — a new page, the end and start of a juz, the start of a
     * hizb or rub' — and they are emitted **only where the data says the boundary is**,
     * derived from the per-verse juz/hizb/rub' columns the asset already carries.
     */
    fun build(pages: List<QuranPage>, surahs: Map<Int, SurahInfo>): List<ReaderItem> {
        val items = ArrayList<ReaderItem>(pages.sumOf { it.verses.size } + pages.size)
        var currentSurah = 0
        var currentPage = 0
        var previous: QuranVerse? = null
        pages.sortedBy { it.page }.forEach { page ->
            page.verses.forEach { verse ->
                if (page.page != currentPage) {
                    // The first page of the bundle gets its rosette too — the printed mushaf
                    // numbers page 1 as well.
                    currentPage = page.page
                    items += MarkerItem(page.page, MarkerKind.PAGE, page.page)
                }
                previous?.let { prev ->
                    if (verse.juz != prev.juz) {
                        // One separator: "end of juz N ◆ juz N+1 begins" (D45).
                        items += MarkerItem(page.page, MarkerKind.JUZ_START, verse.juz, prev.juz)
                    } else if (verse.hizb != prev.hizb) {
                        items += MarkerItem(page.page, MarkerKind.HIZB_START, verse.hizb, prev.hizb)
                    } else if (verse.rubElHizb != prev.rubElHizb) {
                        items += MarkerItem(page.page, MarkerKind.RUB_START, verse.rubElHizb)
                    }
                }
                val surah = surahs[verse.surah]
                if (verse.surah != currentSurah) {
                    currentSurah = verse.surah
                    if (surah != null) items += SurahHeaderItem(page.page, surah, page.juz)
                }
                if (verse.showsStandaloneBasmala(surah)) {
                    items += BasmalaItem(page.page, verse.surah)
                }
                items += VerseItem(page.page, verse)
                previous = verse
            }
        }
        return items
    }

    /** First item belonging to [page], or -1. Used to restore the resume position. */
    fun indexOfPage(items: List<ReaderItem>, page: Int): Int =
        items.indexOfFirst { it.page == page }

    /** Index of a specific verse in the scroll, or -1. Used by follow-along scrolling. */
    fun indexOfVerse(items: List<ReaderItem>, surah: Int, ayah: Int): Int =
        items.indexOfFirst { it is VerseItem && it.verse.surah == surah && it.verse.ayah == ayah }

    /**
     * Index of a surah's opening plate, or -1 when the bundle lacks the surah. Used by quick-move
     * so jumping to a surah lands on its name banner rather than on the first verse beneath it
     * (which would leave the banner scrolled off the top of the screen).
     */
    fun indexOfSurah(items: List<ReaderItem>, surah: Int): Int {
        val header = items.indexOfFirst { it is SurahHeaderItem && it.surah.number == surah }
        if (header >= 0) return header
        return items.indexOfFirst { it is VerseItem && it.verse.surah == surah }
    }

    /**
     * Where a quick-move destination should land: a surah's first ayah lands on its banner, every
     * other verse on the verse itself.
     */
    fun indexOfLanding(items: List<ReaderItem>, surah: Int, ayah: Int): Int {
        if (ayah <= 1) {
            val surahStart = indexOfSurah(items, surah)
            if (surahStart >= 0) return surahStart
        }
        return indexOfVerse(items, surah, ayah)
    }
}
