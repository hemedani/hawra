package ir.hawraa.quran.domain.search

import ir.hawraa.quran.domain.quran.SurahInfo

/** A Quran position a reader typed instead of a search phrase. */
sealed interface QuranReference {
    data class Verse(val surah: Int, val ayah: Int) : QuranReference
}

/**
 * Surah-name folding shared by reference parsing, the `surah:` field and the surah-name index.
 *
 * Folding is deliberately lossy **for names only** (the same idea as quick move's `MoveQuery`):
 * diacritics, spaces, hyphens, apostrophes, Arabic/Persian letter variants and the definite
 * article are removed so «Al-Baqarah», «al baqarah», «البقرة» and «بقره» meet. It is never applied
 * to scripture.
 */
object SurahNames {

    private val ARTICLES = listOf("ash", "ath", "al", "an", "at", "ar", "as", "ad", "az", "el", "ul")

    fun fold(raw: String): String {
        val out = StringBuilder(raw.length)
        for (ch in raw) {
            val mapped = when (ch) {
                'ي', 'ئ', 'ى', 'ی' -> 'ی'
                'ك', 'ک' -> 'ک'
                'أ', 'إ', 'آ', 'ٱ', 'ٲ', 'ٳ' -> 'ا'
                'ؤ' -> 'و'
                'ة', 'ۀ' -> 'ه'
                else -> ch
            }
            if (mapped.isLetterOrDigit()) out.append(mapped.lowercaseChar())
        }
        return out.toString()
    }

    private fun stripArticle(folded: String): String {
        if (folded.startsWith("ال") && folded.length > 2) return folded.substring(2)
        for (article in ARTICLES) {
            if (folded.length > article.length + 1 && folded.startsWith(article)) {
                return folded.substring(article.length)
            }
        }
        return folded
    }

    /** Every folded spelling of a surah, with and without its article. */
    fun aliases(surah: SurahInfo): List<String> = buildList {
        for (name in listOf(surah.nameArabic, surah.nameFa, surah.nameEn)) {
            val folded = fold(name)
            if (folded.isEmpty()) continue
            if (folded !in this) add(folded)
            val bare = stripArticle(folded)
            if (bare != folded && bare.length >= 2 && bare !in this) add(bare)
        }
    }

    /** Exact alias first; then a unique prefix (so «بق» finds البقرة but «ن» never guesses). */
    fun resolve(raw: String, surahs: List<SurahInfo>): Int? {
        val folded = fold(raw)
        if (folded.isEmpty()) return null
        val exact = surahs.filter { surah -> aliases(surah).any { it == folded || stripArticle(it) == folded } }
        if (exact.size == 1) return exact.first().number
        if (folded.length >= 2) {
            val prefixed = surahs.filter { surah -> aliases(surah).any { it.startsWith(folded) } }
            if (prefixed.size == 1) return prefixed.first().number
        }
        return null
    }

    /** Resolve a `surah:` field value: a number, a range `a-b`, or a name. */
    fun resolveField(raw: String, surahs: List<SurahInfo>): List<Int>? {
        val value = raw.trim()
        if (value.isEmpty()) return null
        val range = Regex("(\\d+)-(\\d+)").matchEntire(value)
        if (range != null) {
            val from = range.groupValues[1].toIntOrNull() ?: return null
            val to = range.groupValues[2].toIntOrNull() ?: return null
            if (from > to) return null
            return (from..to).filter { it in 1..surahs.size }
        }
        if (value.all { it.isDigit() }) {
            val n = value.toIntOrNull() ?: return null
            return if (n in 1..surahs.size) listOf(n) else emptyList()
        }
        return resolve(value, surahs)?.let { listOf(it) }
    }
}

/**
 * Recognises the ways a reader writes a verse address (plan 29):
 *
 * | typed | meaning |
 * |---|---|
 * | `2:255` · `۲:۲۵۵` · `٢:٢٥٥` | al-Baqarah 255 |
 * | `البقرة ۲۵۵` · `بقره 255` · `Baqarah 255` · `Al-Baqarah 255` | al-Baqarah 255 |
 * | `سوره ۲ آیه ۲۵۵` · `surah 2 ayah 255` | al-Baqarah 255 |
 * | `2 255` | al-Baqarah 255 |
 *
 * Returns null for anything that is not unambiguously a verse address — the text search handles
 * it instead. Out-of-range references are not silently clamped.
 */
object QuranReferenceParser {

    private val COLON = Regex(
        "^(?:surah|sura|سوره|سورة)?\\s*(\\d+)\\s*[:：]\\s*(\\d+)$",
        RegexOption.IGNORE_CASE,
    )
    private val EXPLICIT = Regex(
        "^(?:surah|sura|سوره|سورة)\\s+(\\d+)\\s+(?:ayah|aya|ayat|verse|آیه|آية|ایه)\\s+(\\d+)$",
        RegexOption.IGNORE_CASE,
    )
    private val TWO_NUMBERS = Regex("^(\\d+)\\s+(\\d+)$")
    private val SPACES = Regex("\\s+")

    fun parse(raw: String, surahs: List<SurahInfo>): QuranReference.Verse? {
        val text = SearchParser.normalizeDigits(raw.trim())
            .replace('\u00A0', ' ')
            .trim()
        if (text.isEmpty() || text.length > 64) return null

        COLON.matchEntire(text)?.let { match ->
            return verse(match.groupValues[1], match.groupValues[2], surahs)
        }
        EXPLICIT.matchEntire(text)?.let { match ->
            return verse(match.groupValues[1], match.groupValues[2], surahs)
        }
        TWO_NUMBERS.matchEntire(text)?.let { match ->
            return verse(match.groupValues[1], match.groupValues[2], surahs)
        }

        // «البقرة ۲۵۵» / «Al-Baqarah 255»: a name (one or two words) followed by a number.
        val parts = text.split(SPACES).filter { it.isNotEmpty() }
        if (parts.size >= 2 && parts.last().all { it.isDigit() }) {
            val ayah = parts.last().toIntOrNull() ?: return null
            val name = parts.dropLast(1).joinToString(" ")
            val surah = SurahNames.resolve(name, surahs) ?: return null
            return verse(surah.toString(), ayah.toString(), surahs)
        }
        return null
    }

    private fun verse(surahText: String, ayahText: String, surahs: List<SurahInfo>): QuranReference.Verse? {
        val surah = surahText.toIntOrNull() ?: return null
        val ayah = ayahText.toIntOrNull() ?: return null
        val info = surahs.firstOrNull { it.number == surah } ?: return null
        if (ayah !in 1..info.ayahCount) return null
        return QuranReference.Verse(surah, ayah)
    }
}
