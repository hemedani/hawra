package ir.hawraa.quran.ui.screens.reader

import androidx.compose.runtime.Immutable
import ir.hawraa.quran.domain.quran.MoveBook
import ir.hawraa.quran.domain.quran.MoveSurah
import ir.hawraa.quran.domain.quran.QuranPage
import ir.hawraa.quran.domain.quran.SurahInfo

/**
 * One page of the mushaf, as the atlas needs it: where it sits, which juz and hizb it belongs to,
 * and the first verse on it.
 *
 * The first verse is what makes a page a **destination**: the atlas picks a page, and the page
 * hands back the exact (surah, ayah) the reader lands on. There is no second lookup table that
 * could disagree with the first.
 */
@Immutable
data class AtlasStop(
    /** 0-based position in the atlas — what the ribbon measures. */
    val index: Int,
    /** The mushaf's own page number, 1-based — what the reader sees. */
    val page: Int,
    val juz: Int,
    val hizb: Int,
    val surah: Int,
    val ayah: Int,
)

/** A surah's extent in the atlas: where it starts and how many ayahs it holds. */
@Immutable
data class SurahSpan(
    val number: Int,
    val nameFa: String,
    val nameEn: String,
    val ayahCount: Int,
    /** Atlas index of the page that carries ayah 1. */
    val firstPageIndex: Int,
    /** Atlas index of the page that carries the last ayah. */
    val lastPageIndex: Int,
) {
    fun name(persian: Boolean): String = if (persian) nameFa else nameEn
}

/**
 * The whole book, indexed for the quick-move atlas (`docs/DESIGN.md` §10.9, round 5 D54).
 *
 * ## Why an index and not a list
 *
 * Surah, juz, hizb, page and ayah are not five separate things to choose between — they are five
 * **scales of one position**. Any four of them can be derived from the fifth, and the atlas exists
 * to make that visible: one thumb, three bands, four readouts, all moving together. A picker built
 * as a list of surahs would force the reader to translate their intent into a category first; a
 * picker built as one continuous map does not.
 *
 * Everything here is derived from the bundled content at load time ([build]) and is immutable
 * afterwards, so the ribbon never re-derives a juz on a frame.
 *
 * `null` from [build] means the content has not arrived; the caller must not open the atlas.
 */
@Immutable
class MushafAtlas private constructor(
    val stops: List<AtlasStop>,
    val surahs: List<SurahSpan>,
    /** Atlas index where juz `n` starts, indexed by `n - 1`. */
    private val juzStart: IntArray,
    /** Atlas index where hizb `n` starts, indexed by `n - 1`. */
    private val hizbStart: IntArray,
    /** Packed (surah, ayah) to atlas index. */
    private val versePage: Map<Int, Int>,
) {
    val pageCount: Int get() = stops.size
    val surahCount: Int get() = surahs.size
    val juzCount: Int get() = juzStart.size
    val hizbCount: Int get() = hizbStart.size

    fun stop(index: Int): AtlasStop = stops[index.coerceIn(0, stops.lastIndex)]

    fun surah(number: Int): SurahSpan? = surahs.firstOrNull { it.number == number }

    /** The atlas index of a verse, or of its surah's first page when the bundle lacks the verse. */
    fun pageIndexOf(surah: Int, ayah: Int): Int =
        versePage[pack(surah, ayah)]
            ?: this.surah(surah)?.firstPageIndex
            ?: 0

    /** Atlas index where juz [juz] (1-based) begins. */
    fun juzStartIndex(juz: Int): Int = juzStart[juz.coerceIn(1, juzCount) - 1]

    /** Atlas index where hizb [hizb] (1-based) begins. */
    fun hizbStartIndex(hizb: Int): Int = hizbStart[hizb.coerceIn(1, hizbCount) - 1]

    /**
     * The atlas index of a printed page number, or of the nearest page when it is out of range.
     *
     * A page number is not an index: the index is a position in *this* atlas, and the two only
     * coincide because the Madani mushaf is printed 1…604 without gaps. Searching rather than
     * subtracting keeps the quick-move field honest if a bundle ever ships a different pagination.
     */
    fun indexOfPage(page: Int): Int {
        var low = 0
        var high = stops.lastIndex
        while (low <= high) {
            val mid = (low + high) ushr 1
            val value = stops[mid].page
            when {
                value == page -> return mid
                value < page -> low = mid + 1
                else -> high = mid - 1
            }
        }
        return low.coerceIn(0, stops.lastIndex)
    }

    /**
     * The book as the quick-move parser needs it (round 6, D55): numbers, ranges and two spellings
     * per surah, with the folded aliases precomputed once. Built lazily because most sessions never
     * open the atlas, and a reader who does open it types into a field on every keystroke.
     */
    val book: MoveBook by lazy {
        MoveBook(
            surahs = surahs.map { MoveSurah(it.number, it.nameFa, it.nameEn, it.ayahCount) },
            pageCount = pageCount,
            juzCount = juzCount,
            hizbCount = hizbCount,
        )
    }

    /**
     * A band of the ribbon: the atlas index at which each of the [count] bands begins, plus a
     * closing sentinel at [pageCount]. The ribbon draws one segment per gap.
     */
    fun surahBoundaries(): IntArray {
        val out = IntArray(surahs.size + 1)
        surahs.forEachIndexed { i, span -> out[i] = span.firstPageIndex }
        out[surahs.size] = pageCount
        return out
    }

    fun juzBoundaries(): IntArray = juzStart.copyOf(juzStart.size + 1).also { it[it.lastIndex] = pageCount }

    fun hizbBoundaries(): IntArray = hizbStart.copyOf(hizbStart.size + 1).also { it[it.lastIndex] = pageCount }

    companion object {
        private fun pack(surah: Int, ayah: Int): Int = surah * 1000 + ayah

        /**
         * Index [pages] and [surahs], or return null when there is nothing to index.
         *
         * The pages are sorted defensively: the atlas is a *map*, and a map drawn from an
         * unsorted list would put surah 2 before surah 1 and nobody would notice until a reader
         * jumped into the wrong half of the book.
         */
        fun build(pages: List<QuranPage>, surahs: Map<Int, SurahInfo>): MushafAtlas? {
            val ordered = pages.filter { it.verses.isNotEmpty() }.sortedBy { it.page }
            if (ordered.isEmpty() || surahs.isEmpty()) return null

            val versePage = HashMap<Int, Int>(8192)
            val stops = ArrayList<AtlasStop>(ordered.size)
            ordered.forEachIndexed { index, page ->
                val first = page.verses.first()
                stops += AtlasStop(
                    index = index,
                    page = page.page,
                    juz = first.juz,
                    hizb = first.hizb,
                    surah = first.surah,
                    ayah = first.ayah,
                )
                page.verses.forEach { verse -> versePage[pack(verse.surah, verse.ayah)] = index }
            }

            val spans = ArrayList<SurahSpan>(surahs.size)
            surahs.values.sortedBy { it.number }.forEach { info ->
                val first = versePage[pack(info.number, 1)] ?: return@forEach
                // The last ayah is not always on the last page the surah touches, but the page
                // that carries it always contains one of its verses, so walking back from the
                // surah's own count is exact.
                val last = versePage[pack(info.number, info.ayahCount)] ?: first
                spans += SurahSpan(
                    number = info.number,
                    nameFa = info.nameFa,
                    nameEn = info.nameEn,
                    ayahCount = info.ayahCount,
                    firstPageIndex = first,
                    lastPageIndex = last,
                )
            }

            val maxJuz = stops.maxOf { it.juz }.coerceAtLeast(1)
            val maxHizb = stops.maxOf { it.hizb }.coerceAtLeast(1)
            val juzStart = IntArray(maxJuz) { -1 }
            val hizbStart = IntArray(maxHizb) { -1 }
            stops.forEach { stop ->
                if (stop.juz in 1..maxJuz && juzStart[stop.juz - 1] < 0) juzStart[stop.juz - 1] = stop.index
                if (stop.hizb in 1..maxHizb && hizbStart[stop.hizb - 1] < 0) {
                    hizbStart[stop.hizb - 1] = stop.index
                }
            }
            // A division the bundle never mentions still needs a thumb position: fill forward so
            // the arrays are monotonic instead of pointing at page one.
            for (i in 1 until juzStart.size) {
                if (juzStart[i] < 0) juzStart[i] = juzStart[i - 1]
            }
            for (i in 1 until hizbStart.size) {
                if (hizbStart[i] < 0) hizbStart[i] = hizbStart[i - 1]
            }
            if (juzStart.isNotEmpty() && juzStart[0] < 0) juzStart[0] = 0
            if (hizbStart.isNotEmpty() && hizbStart[0] < 0) hizbStart[0] = 0

            return MushafAtlas(
                stops = stops,
                surahs = spans,
                juzStart = juzStart,
                hizbStart = hizbStart,
                versePage = versePage,
            )
        }
    }
}
