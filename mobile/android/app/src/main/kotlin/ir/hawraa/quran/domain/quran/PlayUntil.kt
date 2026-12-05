package ir.hawraa.quran.domain.quran

import ir.hawraa.quran.domain.recitation.AyahNumbering

/**
 * Where a "play until" run should stop.
 *
 * The mini-player offers the five divisions a reader actually thinks in: the page in front of them,
 * the surah, the rub' (quarter-Hizb), the hizb and the juz. Every boundary comes from the bundled
 * [MushafIndex] or the pinned [AyahNumbering] table — never an estimate. Pure Kotlin on purpose: the
 * reader ViewModel resolves a boundary and the tests can pin it without Android.
 */
enum class PlayUntilScope { PAGE, SURAH, RUB, HIZB, JUZ }

/** The inclusive last verse of a "play until" run. [global] is 1…6236. */
data class PlayUntilBoundary(
    val surah: Int,
    val ayah: Int,
    val global: Int,
)

/**
 * The last verse of [scope]'s division containing `surah:ayah`, or `null` outside the mushaf.
 *
 * Page, hizb and rub' are read straight from [MushafIndex]; the surah end is the pinned Hafs length;
 * a juz ends one verse before the next juz starts (the last juz ends at 114:6). A division that
 * straddles a surah boundary therefore returns the last verse of the *division*, which may be in a
 * later surah — the caller decides how far its queue can honour that.
 */
fun MushafIndex.playUntilBoundary(
    scope: PlayUntilScope,
    surah: Int,
    ayah: Int,
): PlayUntilBoundary? {
    val global = AyahNumbering.globalAyah(surah, ayah) ?: return null
    return when (scope) {
        PlayUntilScope.PAGE -> pageContaining(surah, ayah)?.endBoundary()
        PlayUntilScope.SURAH -> boundaryOf(surah, AyahNumbering.ayahCount(surah))
        PlayUntilScope.RUB -> quarterContaining(surah, ayah)?.endBoundary()
        PlayUntilScope.HIZB -> hizbContaining(surah, ayah)?.endBoundary()
        PlayUntilScope.JUZ -> {
            val juz = AyahNumbering.juzOf(surah, ayah) ?: return null
            val endGlobal = AyahNumbering.juzStart(juz + 1)
                ?.let { next -> AyahNumbering.globalAyah(next.first, next.second)?.minus(1) }
                ?: AyahNumbering.TOTAL_AYAHS
            AyahNumbering.surahAyah(endGlobal)?.let { (s, a) -> boundaryOf(s, a) }
        }
    }?.takeIf { it.global >= global }
}

private fun DivisionSpan.endBoundary(): PlayUntilBoundary? =
    boundaryOf(toSurah, toAyah)

private fun boundaryOf(surah: Int, ayah: Int): PlayUntilBoundary? {
    val global = AyahNumbering.globalAyah(surah, ayah) ?: return null
    return PlayUntilBoundary(surah = surah, ayah = ayah, global = global)
}
