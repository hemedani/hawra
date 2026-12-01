package ir.hawraa.quran.domain.download

import ir.hawraa.quran.domain.recitation.AyahNumbering

/**
 * The unit a download span is expressed in.
 *
 * This is a question about the **mushaf**, not about the files. Every verified edition in the
 * catalogue publishes one file per ayah (measured 2026-11-30: 49 editions, all `ayah`, all
 * `verified`), so "pages 3 to 7" and "surahs 2 to 5" are two ways of naming a set of verses —
 * never two ways of asking for two different shapes of file. Plan 07 AD20.
 *
 * [JUZ], [HIZB] and [SURAH] survive as *span* units for exactly that reason: a reader plans around
 * a juz or a hizb, and the app converts it into verses. The hizb table is the same vetted 60-row
 * one `AyahNumbering` carries (derived from Tanzil metadata, plan 08 AD34).
 */
enum class RangeUnit {
    ALL,
    SURAH,
    JUZ,
    HIZB,
    PAGE,
    ;

    /** The largest pickable index in this unit, or 0 when the unit needs content to answer. */
    fun last(pageCount: Int): Int = when (this) {
        ALL -> 1
        SURAH -> AyahNumbering.SURAH_COUNT
        JUZ -> AyahNumbering.JUZ_COUNT
        HIZB -> AyahNumbering.HIZB_COUNT
        PAGE -> pageCount
    }
}

/** The first and last verse of one page, as `(surah, ayah)` pairs. */
data class VerseSpan(
    val fromSurah: Int,
    val fromAyah: Int,
    val toSurah: Int,
    val toAyah: Int,
)

/**
 * Where the mushaf's pages begin and end.
 *
 * An interface rather than a table because the page boundaries are *content*, shipped with the
 * reader (604 pages, `assets/quran/mushaf-index.json`), while `domain/download` must stay free of
 * the content repository. The view model adapts the bundled index to this; the resolver stays pure
 * and testable without a 604-entry fixture.
 */
interface PageIndex {
    /** Pages the app can actually resolve. Zero until the content loads. */
    val pageCount: Int

    /** The verses on 1-based [page], or `null` when the bundle does not reach it. */
    fun span(page: Int): VerseSpan?
}

/**
 * A span the reader picked: [from] and [to] are indices in [unit], inclusive, 1-based.
 *
 * For [RangeUnit.ALL] both are 1 and the unit carries no picker.
 */
data class DownloadRange(
    val unit: RangeUnit,
    val from: Int = 1,
    val to: Int = 1,
) {
    /** Ordered, clamped, and never inverted — the pickers may be dragged in either direction. */
    val start: Int get() = minOf(from, to).coerceAtLeast(1)
    val end: Int get() = maxOf(from, to)

    /**
     * The verses this span names, and the wire scope that asks the server for them.
     *
     * Returns `null` only when the span cannot be resolved at all — a page beyond the bundled
     * mushaf, or a juz table that has gone missing. The caller disables the action rather than
     * guessing a range, because a wrong range downloads the wrong verses.
     *
     * The scope choice is deliberate (AD20): a single surah is sent as `surah`, a single juz as
     * `juz`, and anything wider as `range`. The first two keep the batch keys the device already
     * has from earlier builds, so re-asking for surah 2 dedupes against `surah-2` instead of
     * opening a second card for the same 286 files.
     */
    fun resolve(pages: PageIndex): ResolvedRange? {
        val bounds = when (this.unit) {
            RangeUnit.ALL -> VerseSpan(1, 1, AyahNumbering.SURAH_COUNT, AyahNumbering.ayahCount(AyahNumbering.SURAH_COUNT))

            RangeUnit.SURAH -> {
                val first = start.coerceIn(1, AyahNumbering.SURAH_COUNT)
                val last = end.coerceIn(first, AyahNumbering.SURAH_COUNT)
                VerseSpan(first, 1, last, AyahNumbering.ayahCount(last))
            }

            RangeUnit.JUZ -> {
                val first = start.coerceIn(1, AyahNumbering.JUZ_COUNT)
                val last = end.coerceIn(first, AyahNumbering.JUZ_COUNT)
                val begin = AyahNumbering.juzStart(first) ?: return null
                val endVerse = nextJuzStart(last)?.let { previous(it.first, it.second) }
                    ?: (AyahNumbering.SURAH_COUNT to AyahNumbering.ayahCount(AyahNumbering.SURAH_COUNT))
                VerseSpan(begin.first, begin.second, endVerse.first, endVerse.second)
            }

            RangeUnit.HIZB -> {
                val first = start.coerceIn(1, AyahNumbering.HIZB_COUNT)
                val last = end.coerceIn(first, AyahNumbering.HIZB_COUNT)
                val begin = AyahNumbering.hizbStart(first) ?: return null
                val endVerse = nextHizbStart(last)?.let { previous(it.first, it.second) }
                    ?: (AyahNumbering.SURAH_COUNT to AyahNumbering.ayahCount(AyahNumbering.SURAH_COUNT))
                VerseSpan(begin.first, begin.second, endVerse.first, endVerse.second)
            }

            RangeUnit.PAGE -> {
                if (pages.pageCount <= 0) return null
                val first = start.coerceIn(1, pages.pageCount)
                val last = end.coerceIn(first, pages.pageCount)
                val begin = pages.span(first) ?: return null
                val finish = pages.span(last) ?: return null
                VerseSpan(begin.fromSurah, begin.fromAyah, finish.toSurah, finish.toAyah)
            }
        }

        val fromGlobal = AyahNumbering.globalAyah(bounds.fromSurah, bounds.fromAyah) ?: return null
        val toGlobal = AyahNumbering.globalAyah(bounds.toSurah, bounds.toAyah) ?: return null
        if (toGlobal < fromGlobal) return null

        return ResolvedRange(
            scope = scopeFor(bounds),
            span = bounds,
            ayahs = toGlobal - fromGlobal + 1,
        )
    }

    /** The narrowest wire scope that means exactly this span. */
    private fun scopeFor(bounds: VerseSpan): DownloadScope = when (unit) {
        RangeUnit.SURAH -> if (start == end) {
            DownloadScope.Surah(start)
        } else {
            DownloadScope.Range(bounds.fromSurah, bounds.fromAyah, bounds.toSurah, bounds.toAyah)
        }

        RangeUnit.JUZ -> if (start == end) {
            DownloadScope.Juz(start)
        } else {
            DownloadScope.Range(bounds.fromSurah, bounds.fromAyah, bounds.toSurah, bounds.toAyah)
        }

        RangeUnit.ALL,
        RangeUnit.HIZB,
        RangeUnit.PAGE,
        -> DownloadScope.Range(bounds.fromSurah, bounds.fromAyah, bounds.toSurah, bounds.toAyah)
    }

    /** The start of juz [juz] + 1, or null past the last juz — which ends the mushaf. */
    private fun nextJuzStart(juz: Int): Pair<Int, Int>? =
        if (juz >= AyahNumbering.JUZ_COUNT) null else AyahNumbering.juzStart(juz + 1)

    /** The start of hizb [hizb] + 1, or null past the last hizb — which ends the mushaf. */
    private fun nextHizbStart(hizb: Int): Pair<Int, Int>? =
        if (hizb >= AyahNumbering.HIZB_COUNT) null else AyahNumbering.hizbStart(hizb + 1)

    /** The verse immediately before `surah:ayah`, walking back over a surah boundary. */
    private fun previous(surah: Int, ayah: Int): Pair<Int, Int> {
        val global = AyahNumbering.globalAyah(surah, ayah) ?: return surah to ayah
        return AyahNumbering.surahAyah(global - 1) ?: (surah to ayah)
    }
}

/** A resolved span, ready to be quoted to the reader and sent to the server. */
data class ResolvedRange(
    val scope: DownloadScope,
    val span: VerseSpan,
    val ayahs: Int,
) {
    /** `surah:ayah` of the first and last verse, for the summary line. */
    val from: String get() = "${span.fromSurah}:${span.fromAyah}"
    val to: String get() = "${span.toSurah}:${span.toAyah}"
}
