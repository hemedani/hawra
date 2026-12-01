package ir.hawraa.quran.domain.download

import ir.hawraa.quran.domain.recitation.AyahNumbering

/** One verse that is already on the device, as the `downloads` table reports it. */
data class DoneVerse(val surah: Int, val ayah: Int, val bytes: Long)

/**
 * Which verses of **one edition** this device already holds.
 *
 * The downloads screen's real question is not "what can I download" but "what do I still need", and
 * the only honest answer is derived from the rows that say `done`. It is built as a prefix-sum over
 * global ayah numbers so that any span — a surah, a juz, five pages — is answered in constant time
 * instead of a query per chip: a 114-chip grid that each hit the database is how an asset manager
 * becomes a stutter.
 *
 * One instance belongs to one edition. Coverage never carries across renditions: holding Minshawi's
 * murattal says nothing about his tahqig.
 */
class VerseCoverage private constructor(
    /** `prefix[i]` = how many of global ayahs `1…i` are on disk. Length [AyahNumbering.TOTAL_AYAHS] + 1. */
    private val prefix: IntArray,
    val doneVerses: Int,
    val bytes: Long,
) {
    /** Verses on disk inside `surah:ayah … surah:ayah`, inclusive. */
    fun doneIn(fromSurah: Int, fromAyah: Int, toSurah: Int, toAyah: Int): Int {
        val start = AyahNumbering.globalAyah(fromSurah, fromAyah) ?: return 0
        val end = AyahNumbering.globalAyah(toSurah, toAyah) ?: return 0
        if (end < start) return 0
        return prefix[end.coerceAtMost(prefix.size - 1)] - prefix[(start - 1).coerceAtLeast(0)]
    }

    fun doneIn(span: VerseSpan): Int =
        doneIn(span.fromSurah, span.fromAyah, span.toSurah, span.toAyah)

    /** How many of [surah]'s verses are on disk — the chip's fill state. */
    fun doneInSurah(surah: Int): Int =
        doneIn(surah, 1, surah, AyahNumbering.ayahCount(surah))

    fun isSurahComplete(surah: Int): Boolean {
        val count = AyahNumbering.ayahCount(surah)
        return count > 0 && doneInSurah(surah) == count
    }

    /** How many of [juz]'s verses are on disk. */
    fun doneInJuz(juz: Int): Int {
        val begin = AyahNumbering.juzStart(juz) ?: return 0
        val end = if (juz >= AyahNumbering.JUZ_COUNT) {
            AyahNumbering.SURAH_COUNT to AyahNumbering.ayahCount(AyahNumbering.SURAH_COUNT)
        } else {
            AyahNumbering.juzStart(juz + 1)?.let { previousVerse(it.first, it.second) }
                ?: (AyahNumbering.SURAH_COUNT to AyahNumbering.ayahCount(AyahNumbering.SURAH_COUNT))
        }
        return doneIn(begin.first, begin.second, end.first, end.second)
    }

    /** The verses a juz holds, from the same table [doneInJuz] reads. */
    fun sizeOfJuz(juz: Int): Int {
        val begin = AyahNumbering.juzStart(juz) ?: return 0
        val end = if (juz >= AyahNumbering.JUZ_COUNT) {
            AyahNumbering.SURAH_COUNT to AyahNumbering.ayahCount(AyahNumbering.SURAH_COUNT)
        } else {
            AyahNumbering.juzStart(juz + 1)?.let { previousVerse(it.first, it.second) }
                ?: (AyahNumbering.SURAH_COUNT to AyahNumbering.ayahCount(AyahNumbering.SURAH_COUNT))
        }
        val from = AyahNumbering.globalAyah(begin.first, begin.second) ?: return 0
        val to = AyahNumbering.globalAyah(end.first, end.second) ?: return 0
        return (to - from + 1).coerceAtLeast(0)
    }

    fun isJuzComplete(juz: Int): Boolean {
        val size = sizeOfJuz(juz)
        return size > 0 && doneInJuz(juz) == size
    }

    /** How many of [hizb]'s verses are on disk. */
    fun doneInHizb(hizb: Int): Int {
        val begin = AyahNumbering.hizbStart(hizb) ?: return 0
        val end = hizbEnd(hizb) ?: return 0
        return doneIn(begin.first, begin.second, end.first, end.second)
    }

    /** The verses a hizb holds, from the same table [doneInHizb] reads. */
    fun sizeOfHizb(hizb: Int): Int {
        val begin = AyahNumbering.hizbStart(hizb) ?: return 0
        val end = hizbEnd(hizb) ?: return 0
        val from = AyahNumbering.globalAyah(begin.first, begin.second) ?: return 0
        val to = AyahNumbering.globalAyah(end.first, end.second) ?: return 0
        return (to - from + 1).coerceAtLeast(0)
    }

    fun isHizbComplete(hizb: Int): Boolean {
        val size = sizeOfHizb(hizb)
        return size > 0 && doneInHizb(hizb) == size
    }

    private fun hizbEnd(hizb: Int): Pair<Int, Int> {
        if (hizb >= AyahNumbering.HIZB_COUNT) {
            return AyahNumbering.SURAH_COUNT to AyahNumbering.ayahCount(AyahNumbering.SURAH_COUNT)
        }
        return AyahNumbering.hizbStart(hizb + 1)?.let { previousVerse(it.first, it.second) }
            ?: (AyahNumbering.SURAH_COUNT to AyahNumbering.ayahCount(AyahNumbering.SURAH_COUNT))
    }

    fun isSpanComplete(span: VerseSpan): Boolean {
        val from = AyahNumbering.globalAyah(span.fromSurah, span.fromAyah) ?: return false
        val to = AyahNumbering.globalAyah(span.toSurah, span.toAyah) ?: return false
        val size = to - from + 1
        return size > 0 && doneIn(span) == size
    }

    /** 0…1 across the whole mushaf — the voice card's coverage bar. */
    val fraction: Float
        get() = if (AyahNumbering.TOTAL_AYAHS <= 0) 0f else doneVerses.toFloat() / AyahNumbering.TOTAL_AYAHS

    val isEmpty: Boolean get() = doneVerses == 0

    companion object {
        val EMPTY = VerseCoverage(IntArray(AyahNumbering.TOTAL_AYAHS + 1), 0, 0L)

        /** Builds the prefix sum from a set of done verses. Duplicate verses count once. */
        fun of(verses: List<DoneVerse>): VerseCoverage {
            if (verses.isEmpty()) return EMPTY
            val held = BooleanArray(AyahNumbering.TOTAL_AYAHS + 1)
            var bytes = 0L
            for (verse in verses) {
                val global = AyahNumbering.globalAyah(verse.surah, verse.ayah) ?: continue
                if (held[global]) continue
                held[global] = true
                bytes += verse.bytes
            }
            val prefix = IntArray(AyahNumbering.TOTAL_AYAHS + 1)
            var count = 0
            for (index in 1..AyahNumbering.TOTAL_AYAHS) {
                if (held[index]) count++
                prefix[index] = count
            }
            return VerseCoverage(prefix, count, bytes)
        }

        /** The verse before `surah:ayah`, walking back over a surah boundary. */
        private fun previousVerse(surah: Int, ayah: Int): Pair<Int, Int> {
            val global = AyahNumbering.globalAyah(surah, ayah) ?: return surah to ayah
            return AyahNumbering.surahAyah(global - 1) ?: (surah to ayah)
        }
    }
}
