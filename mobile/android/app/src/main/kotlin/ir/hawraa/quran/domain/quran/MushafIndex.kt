package ir.hawraa.quran.domain.quran

/**
 * One contiguous run of verses that a mushaf division names: a page, a hizb or a rub' quarter.
 *
 * Coordinates only — never text. [index] is the 1-based rank inside its own partition (page 1…604,
 * hizb 1…60, rub' 1…240), and the span is inclusive on both ends. `ayahCount` is carried rather than
 * recomputed so the asset can be checked against the
 * [ir.hawraa.quran.domain.recitation.AyahNumbering] table without a second source of truth.
 */
data class DivisionSpan(
    val index: Int,
    val fromSurah: Int,
    val fromAyah: Int,
    val toSurah: Int,
    val toAyah: Int,
    val ayahCount: Int,
)

/**
 * The bundled mushaf partition: 604 Madani pages, 60 hizbs and 240 rub' quarters, each a verse span.
 *
 * The reader asks three questions of it — "which verses are on page p?", "which verses are in hizb
 * h?" and "which verses are in rub' q?" — and all are answered offline, from an asset that carries
 * coordinates and no sacred text. Derived from Tanzil metadata (`tools/build-mushaf-index.py`); see
 * plan 08 AD34/AD35.
 */
data class MushafIndex(
    val pageCount: Int,
    val pages: List<DivisionSpan>,
    val hizbCount: Int,
    val hizbs: List<DivisionSpan>,
    val quarterCount: Int = 0,
    val quarters: List<DivisionSpan> = emptyList(),
) {
    /** The verses on 1-based [page], or `null` outside 1…[pageCount]. */
    fun pageSpan(page: Int): DivisionSpan? =
        if (page in 1..pageCount) pages.getOrNull(page - 1) else null

    /** The verses in 1-based [hizb], or `null` outside 1…[hizbCount]. */
    fun hizbSpan(hizb: Int): DivisionSpan? =
        if (hizb in 1..hizbCount) hizbs.getOrNull(hizb - 1) else null

    /** The verses in 1-based [quarter] (rub'), or `null` outside 1…[quarterCount]. */
    fun quarterSpan(quarter: Int): DivisionSpan? =
        if (quarter in 1..quarterCount) quarters.getOrNull(quarter - 1) else null

    /** The page span containing `surah:ayah`, or `null` outside the mushaf. */
    fun pageContaining(surah: Int, ayah: Int): DivisionSpan? =
        spanContaining(pages, surah, ayah)

    /** The hizb span containing `surah:ayah`, or `null` outside the mushaf. */
    fun hizbContaining(surah: Int, ayah: Int): DivisionSpan? =
        spanContaining(hizbs, surah, ayah)

    /** The rub' quarter span containing `surah:ayah`, or `null` outside the mushaf. */
    fun quarterContaining(surah: Int, ayah: Int): DivisionSpan? =
        spanContaining(quarters, surah, ayah)

    private fun spanContaining(
        spans: List<DivisionSpan>,
        surah: Int,
        ayah: Int,
    ): DivisionSpan? {
        val target = ir.hawraa.quran.domain.recitation.AyahNumbering.globalAyah(surah, ayah)
            ?: return null
        return spans.firstOrNull { span ->
            val start = ir.hawraa.quran.domain.recitation.AyahNumbering.globalAyah(
                span.fromSurah,
                span.fromAyah,
            )
            val end = ir.hawraa.quran.domain.recitation.AyahNumbering.globalAyah(
                span.toSurah,
                span.toAyah,
            )
            start != null && end != null && target in start..end
        }
    }

    companion object {
        /** What the app uses when the asset cannot be read: no divisions, no false claims. */
        val EMPTY = MushafIndex(
            pageCount = 0,
            pages = emptyList(),
            hizbCount = 0,
            hizbs = emptyList(),
            quarterCount = 0,
            quarters = emptyList(),
        )
    }
}

