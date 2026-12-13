package ir.hawraa.quran.ui.screens.history

import ir.hawraa.quran.domain.preset.PresetSitting
import ir.hawraa.quran.domain.quran.QuranContent

/**
 * Sitting → the row both History and Home draw.
 *
 * Home shows the two newest sittings of each pattern and History shows all of them; they are the
 * same row, so the mapping lives here once. It is a **snapshot** (D115): the name, the mode and
 * the sound are what they were when the sitting was heard, so renaming a preset never rewrites
 * the past.
 */
internal fun PresetSitting.toHistoryRow(quran: QuranContent): HistoryRow = HistoryRow(
    key = clientId,
    surahNameFa = quran.surahs[fromSurah]?.nameFa ?: fromSurah.toString(),
    surahNameEn = quran.surahs[fromSurah]?.nameEn ?: fromSurah.toString(),
    ayahSpan = ayahSpan(fromSurah, fromAyah, toSurah, toAyah),
    startedAt = startedAt,
    durationSec = activeSec,
    completed = completed,
    marked = markedManually,
    mode = mode,
    presetName = presetName,
    conditions = conditions,
    reciterName = reciterName,
    speed = speed,
    fromSurah = fromSurah,
    fromAyah = fromAyah,
    toSurah = toSurah,
    toAyah = toAyah,
    fromPage = fromPage,
    toPage = toPage,
    pages = pageCount(fromPage, toPage),
    sitting = this,
)

/** `۵–۷` inside one surah, `۱:۱–۲:۵` across two, a single verse as `۵`. */
private fun ayahSpan(fromSurah: Int, fromAyah: Int, toSurah: Int, toAyah: Int): String = when {
    fromSurah == toSurah && fromAyah == toAyah -> "$toAyah"
    fromSurah == toSurah -> "$fromAyah\u2013$toAyah"
    else -> "$fromSurah:$fromAyah\u2013$toSurah:$toAyah"
}

private fun pageCount(fromPage: Int?, toPage: Int?): Int {
    val a = fromPage ?: return 0
    val b = toPage ?: return 1
    return (b - a + 1).coerceAtLeast(1)
}
