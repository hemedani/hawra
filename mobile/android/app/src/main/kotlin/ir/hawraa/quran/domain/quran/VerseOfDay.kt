package ir.hawraa.quran.domain.quran

import java.time.LocalDate

/**
 * «آیهٔ روز» — one verse, chosen by the calendar rather than by chance.
 *
 * Two properties matter and both are the point:
 *
 *  * **The same verse all day, a different one tomorrow.** The pick is a pure function of the
 *    local date, so re-entering Home, rotating the phone or reopening the app never reshuffles it
 *    — a "random" verse that changes every time the screen recomposes is not a daily reading, it
 *    is a slot machine. The mixing below is deliberately not `day % size`: consecutive days would
 *    then walk the mushaf in order, which reads as a bug rather than as a surprise.
 *  * **No verse that carries a prostration.** The bundled payload (`Quran.com` v4) records *which*
 *    prostration a verse is (its ordinal) but not *which kind*, so the four obligatory ones cannot
 *    be told apart from the recommended ones here. A verse whose recitation obliges a sajdah must
 *    never be offered as a casual daily reading — a reader would meet it with a coffee in one hand
 *    and no intention of prostrating — so every marked verse is excluded, which is the safe
 *    superset of "sajdah wājib".
 *
 * Pure Kotlin, no clock: the caller passes the day, so the pick is testable and reproducible.
 */
object VerseOfDay {

    /**
     * Verses a daily reading may land on: everything the mushaf prints without a prostration mark.
     *
     * Exposed separately from [pick] because a caller that redraws on every database emission can
     * build this list once and pick from it cheaply.
     */
    fun eligible(content: QuranContent): List<QuranVerse> =
        content.verses().filter { it.sajdah == null }

    /** Today's verse from the whole book. */
    fun pick(content: QuranContent, day: LocalDate): QuranVerse? =
        pick(eligible(content), day)

    /** Today's verse from a list already filtered by [eligible]. */
    fun pick(eligible: List<QuranVerse>, day: LocalDate): QuranVerse? =
        eligible.getOrNull(indexFor(day, eligible.size))

    /**
     * The position [day] maps to in a list of [size].
     *
     * `splitmix64`-style mixing: cheap, deterministic, and — unlike `%` on the epoch day — it
     * decorrelates neighbouring dates, so two days in a row land far apart in the book.
     */
    internal fun indexFor(day: LocalDate, size: Int): Int {
        if (size <= 0) return 0
        var x = day.toEpochDay() * GOLDEN
        x = x xor (x ushr 30)
        x *= GOLDEN2
        x = x xor (x ushr 27)
        x *= GOLDEN3
        x = x xor (x ushr 31)
        return Math.floorMod(x, size.toLong()).toInt()
    }

    /** 2^64 / φ — the usual odd 64-bit mixing constants. */
    private const val GOLDEN = -0x61c8864680b583ebL
    private const val GOLDEN2 = -0x40a7b892e31b1a47L
    private const val GOLDEN3 = -0x6b2fb644ecceee15L
}
