package ir.hawraa.quran.domain.quran

/**
 * One contiguous run of verses that a mushaf division names: a page or a hizb.
 *
 * Coordinates only — never text. [index] is the 1-based rank inside its own partition (page 1…604,
 * hizb 1…60), and the span is inclusive on both ends. `ayahCount` is carried rather than recomputed
 * so the asset can be checked against the [ir.hawraa.quran.domain.recitation.AyahNumbering] table
 * without a second source of truth.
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
 * The bundled mushaf partition: 604 Madani pages and 60 hizbs, each a verse span.
 *
 * The reader asks two questions of it — "which verses are on page p?" and "which verses are in
 * hizb h?" — and both are answered offline, from an asset that carries coordinates and no sacred
 * text. Derived from Tanzil metadata (`tools/build-mushaf-index.py`); see plan 08 AD34/AD35.
 */
data class MushafIndex(
    val pageCount: Int,
    val pages: List<DivisionSpan>,
    val hizbCount: Int,
    val hizbs: List<DivisionSpan>,
) {
    /** The verses on 1-based [page], or `null` outside 1…[pageCount]. */
    fun pageSpan(page: Int): DivisionSpan? =
        if (page in 1..pageCount) pages.getOrNull(page - 1) else null

    /** The verses in 1-based [hizb], or `null` outside 1…[hizbCount]. */
    fun hizbSpan(hizb: Int): DivisionSpan? =
        if (hizb in 1..hizbCount) hizbs.getOrNull(hizb - 1) else null

    companion object {
        /** What the app uses when the asset cannot be read: no divisions, no false claims. */
        val EMPTY = MushafIndex(pageCount = 0, pages = emptyList(), hizbCount = 0, hizbs = emptyList())
    }
}
