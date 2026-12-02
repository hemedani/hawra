package ir.hawraa.quran.domain.quran

/**
 * Where a quick-move query points (`docs/DESIGN.md` §10.9, round 6 D55).
 *
 * The four cases are the four *scales* of one position, not four kinds of destination: a page is a
 * place in the book, a juz and a hizb are spans that begin at a place, and a surah:ayah is a verse
 * that sits on a place. The sheet resolves every one of them to a single page before it moves the
 * needle, which is why the map, the ribbon and the four coordinates can never disagree.
 *
 * The type deliberately carries **no label and no page**: labels need resources and pages need the
 * atlas, and a parser that needed either could not be tested without an Android runtime.
 */
sealed interface MoveTarget {
    /** A mushaf page, 1-based, as printed. */
    data class Page(val page: Int) : MoveTarget

    /** A verse: the most specific thing a reader can ask for. */
    data class SurahAyah(val surah: Int, val ayah: Int) : MoveTarget

    /** A juz (1–30): lands on the page where it begins. */
    data class Juz(val juz: Int) : MoveTarget

    /** A hizb (1–60): lands on the page where it begins. */
    data class Hizb(val hizb: Int) : MoveTarget
}

/**
 * Why a query resolved to nothing.
 *
 * A `null` target with no problem means "the reader has not typed anything yet"; a `null` target
 * *with* a problem is a sentence the sheet owes them. The two are not the same state and must not
 * be collapsed into one — an empty field is not an error.
 */
sealed interface MoveProblem {
    /** Nothing in the book answers to that. */
    data object NoMatch : MoveProblem

    data object PageOutOfRange : MoveProblem
    data object JuzOutOfRange : MoveProblem
    data object HizbOutOfRange : MoveProblem
    data object SurahOutOfRange : MoveProblem

    /** The surah exists but has no such ayah — the sheet says how many it has. */
    data class AyahOutOfRange(val surah: Int, val max: Int) : MoveProblem
}

/**
 * What one keystroke's worth of text means.
 *
 * [primary] is what the map previews and what Enter goes to; [alternatives] are the *other* things
 * the same text could mean, offered as pills. A bare «۵» has four readings — page 5, juz 5, hizb 5,
 * and the surah that happens to be number five — and the sheet's job is to show them rather than to
 * guess silently. Anything explicit ("page 5", «جزء ۵», «نجم ۱۲») has exactly one reading and no
 * alternatives at all.
 */
data class MoveResolution(
    val primary: MoveTarget? = null,
    val alternatives: List<MoveTarget> = emptyList(),
    val problem: MoveProblem? = null,
) {
    /** Everything the query could mean, primary first — what the pill row draws. */
    val options: List<MoveTarget> get() = if (primary == null) alternatives else listOf(primary) + alternatives

    val isEmpty: Boolean get() = primary == null && alternatives.isEmpty() && problem == null
}

/** One surah, as the parser needs it: a number, two spellings, and a length. */
data class MoveSurah(
    val number: Int,
    val nameFa: String,
    val nameEn: String,
    val ayahCount: Int,
)

/**
 * The book the parser searches: 114 surahs, 604 pages, 30 juz, 60 hizb.
 *
 * The folded spellings are built **once**, here, rather than per keystroke: matching a name runs
 * every alias of every surah, and re-folding 114 names on each character typed is the difference
 * between a field that keeps up and one that does not. [aliases] is the only reason this is a class
 * and not a data class.
 */
class MoveBook(
    val surahs: List<MoveSurah>,
    val pageCount: Int,
    val juzCount: Int,
    val hizbCount: Int,
) {
    val surahCount: Int get() = surahs.size

    /** Folded spellings per surah, in the same order as [surahs]. */
    internal val aliases: List<List<String>> = surahs.map { surah ->
        buildList {
            listOf(surah.nameFa, surah.nameEn).forEach { name ->
                val folded = foldMoveText(name)
                if (folded.isEmpty()) return@forEach
                add(folded)
                // «Al-Baqarah», «An-Najm», «Ar-Rahman»: the article is how the transliteration is
                // printed, not how the reader says it.
                val bare = stripMoveArticle(folded)
                if (bare != folded && bare.length >= 2) add(bare)
            }
        }
    }

    fun ayahCount(surah: Int): Int = surahs.firstOrNull { it.number == surah }?.ayahCount ?: 0

    fun nameOf(surah: Int, persian: Boolean): String =
        surahs.firstOrNull { it.number == surah }?.let { if (persian) it.nameFa else it.nameEn }.orEmpty()
}

/**
 * The article of a transliterated name, longest first so «ash» beats «as».
 *
 * «Al-Baqarah», «An-Najm», «Ar-Rahman»: the article is how the transliteration is *printed*, not
 * how the reader says it, so both spellings have to match.
 */
private val MOVE_ARTICLES = listOf("ash", "ath", "al", "an", "at", "ar", "as", "ad", "az", "el", "ul")

/**
 * Fold a word to the shape that matches: no diacritics, no tatweel, no ZWNJ, no spaces, no
 * apostrophes or hyphens, Arabic letter forms unified with Persian ones, lower case.
 *
 * Dropping every non-letter is what makes «An-Najm», «annajm», «an najm» and «Najm» the same
 * word — and it is safe here because the only thing a surah name is compared against is another
 * surah name.
 */
private fun foldMoveText(text: String): String {
    val out = StringBuilder(text.length)
    for (ch in text) {
        val c = when (ch) {
            'ي', 'ئ', 'ى' -> 'ی'
            'ك' -> 'ک'
            'أ', 'إ', 'آ', 'ٱ', 'ٲ', 'ٳ' -> 'ا'
            'ؤ' -> 'و'
            'ة', 'ۀ', 'ٔ' -> 'ه'
            else -> ch
        }
        if (c.isLetterOrDigit()) out.append(c.lowercaseChar())
    }
    return out.toString()
}

private fun stripMoveArticle(text: String): String {
    MOVE_ARTICLES.forEach { article ->
        if (text.length > article.length + 1 && text.startsWith(article)) {
            return text.substring(article.length)
        }
    }
    return text
}

/** Persian (۰–۹) and Arabic-Indic (٠–٩) numerals to ASCII, so one parser reads them all. */
private fun normalizeMoveDigits(text: String): String {
    if (text.none { it in '\u06F0'..'\u06F9' || it in '\u0660'..'\u0669' }) return text
    val out = StringBuilder(text.length)
    for (ch in text) {
        val digit = when (ch) {
            in '\u06F0'..'\u06F9' -> ch - '\u06F0'
            in '\u0660'..'\u0669' -> ch - '\u0660'
            else -> null
        }
        if (digit == null) out.append(ch) else out.append('0' + digit)
    }
    return out.toString()
}

/**
 * The quick-move command line: one box that understands everything a reader might type.
 *
 * ## What it accepts
 *
 * | typed | means |
 * |---|---|
 * | `115` · `۱۱۵` | page 115 |
 * | `5` | page 5 — and offers juz 5, hizb 5, surah 5 |
 * | `نجم 12` · `An-Najm 12` · `53:12` · `53 12` | an-Najm, ayah 12 |
 * | `کهف` | al-Kahf, ayah 1 |
 * | `صفحه ۴۰` · `page 40` | page 40, unambiguously |
 * | `جزء ۵` · `juz 5` | juz 5 |
 * | `حزب ۳۰` · `hizb 30` | hizb 30 |
 * | `آیه ۵` | ayah 5 **of the surah under the needle** |
 *
 * ## Why a bare number is a page and not a question
 *
 * Page is the unit the mushaf is printed in and the one the header shows, so it is the reading that
 * costs the reader least when they are wrong — and when they are wrong, the pills say so in the
 * same breath. Nothing here is a mode switch: the reader never has to say "I am typing a page now".
 *
 * ## Matching names
 *
 * Persian and Latin spellings both work, with or without the article, with or without the hyphen,
 * with Persian, Arabic-Indic or Latin digits, and with a typo: the query is folded (diacritics,
 * tatweel, ZWNJ, hamza forms, Arabic yeh/kaf) and then matched exactly, by prefix, by containment,
 * or by edit distance. The best score wins, and ties go to the earlier surah so the same query
 * always lands in the same place.
 */
object MoveQuery {

    private enum class Kind { PAGE, JUZ, HIZB, SURAH, AYAH }

    private val PAGE_WORDS = setOf("صفحه", "page", "pages", "p")
    private val JUZ_WORDS = setOf("جزء", "جزو", "juz", "juze", "juzs")
    private val HIZB_WORDS = setOf("حزب", "hezb", "hizb")
    private val SURAH_WORDS = setOf("سوره", "surah", "sura", "surat", "sourat")
    private val AYAH_WORDS = setOf("ایه", "ایت", "ayah", "aya", "ayat", "verse")

    /** Characters that separate one token from the next. `-` is not one of them: «An-Najm». */
    private val SEPARATORS = charArrayOf(' ', '\t', '\n', ':', '.', '/', ',', '،', '|', '·', '(', ')')

    /**
     * Parse [raw] against [book]. [contextSurah] is the surah the needle is already over: it is what
     * makes a bare «آیه ۵» a destination instead of a riddle.
     */
    fun parse(raw: String, book: MoveBook, contextSurah: Int = 1): MoveResolution {
        val parts = tokenize(raw)
        if (parts.isEmpty()) return MoveResolution()

        val numbers = parts.filterIsInstance<Part.Num>().map { it.value }
        val words = parts.filterIsInstance<Part.Word>().map { it.text }
        val kind = words.firstNotNullOfOrNull { kindOf(it) }
        val names = words.filter { kindOf(it) == null }

        // A kind word outranks everything: the reader has told us what the number is.
        if (kind != null) {
            val value = numbers.firstOrNull() ?: return MoveResolution(problem = MoveProblem.NoMatch)
            return when (kind) {
                Kind.PAGE -> page(book, value)
                Kind.JUZ -> juz(book, value)
                Kind.HIZB -> hizb(book, value)
                Kind.SURAH -> verse(book, value, numbers.getOrNull(1) ?: 1)
                Kind.AYAH -> verse(book, contextSurah, value)
            }
        }

        // A surah name (or the tail of one) plus a number is «surah ayah», in either order.
        if (names.isNotEmpty()) {
            val surah = findSurah(book, names) ?: return MoveResolution(problem = MoveProblem.NoMatch)
            return verse(book, surah, numbers.firstOrNull() ?: 1)
        }

        // Two bare numbers are how a reader writes 53:12 without a colon.
        if (numbers.size >= 2 && numbers[0] in 1..book.surahCount) {
            return verse(book, numbers[0], numbers[1])
        }

        return ambiguous(book, numbers[0])
    }

    // ---- resolution ---------------------------------------------------------------------------

    private fun page(book: MoveBook, value: Int): MoveResolution =
        if (value in 1..book.pageCount) {
            MoveResolution(primary = MoveTarget.Page(value))
        } else {
            MoveResolution(problem = MoveProblem.PageOutOfRange)
        }

    private fun juz(book: MoveBook, value: Int): MoveResolution =
        if (value in 1..book.juzCount) {
            MoveResolution(primary = MoveTarget.Juz(value))
        } else {
            MoveResolution(problem = MoveProblem.JuzOutOfRange)
        }

    private fun hizb(book: MoveBook, value: Int): MoveResolution =
        if (value in 1..book.hizbCount) {
            MoveResolution(primary = MoveTarget.Hizb(value))
        } else {
            MoveResolution(problem = MoveProblem.HizbOutOfRange)
        }

    private fun verse(book: MoveBook, surah: Int, ayah: Int): MoveResolution {
        if (surah !in 1..book.surahCount) return MoveResolution(problem = MoveProblem.SurahOutOfRange)
        val max = book.ayahCount(surah)
        if (ayah < 1 || ayah > max) {
            return MoveResolution(problem = MoveProblem.AyahOutOfRange(surah, max))
        }
        return MoveResolution(primary = MoveTarget.SurahAyah(surah, ayah))
    }

    /**
     * One bare number: page first, then every other scale that number could name.
     *
     * The order is the order of likelihood, not of size: a page is what the mushaf prints, so it is
     * the preview; the rest are offered because a reader who typed «۵» may well have meant juz 5,
     * and making them delete and retype is the tax this sheet exists to remove.
     */
    private fun ambiguous(book: MoveBook, value: Int): MoveResolution {
        val options = ArrayList<MoveTarget>(4)
        if (value in 1..book.pageCount) options += MoveTarget.Page(value)
        if (value in 1..book.juzCount) options += MoveTarget.Juz(value)
        if (value in 1..book.hizbCount) options += MoveTarget.Hizb(value)
        if (value in 1..book.surahCount) options += MoveTarget.SurahAyah(value, 1)
        if (options.isEmpty()) return MoveResolution(problem = MoveProblem.PageOutOfRange)
        return MoveResolution(primary = options.first(), alternatives = options.drop(1))
    }

    // ---- names --------------------------------------------------------------------------------

    /**
     * The best surah for a run of words, trying the whole run and then each tail of it.
     *
     * The tails matter because Persian surah names are sometimes two words: «آل عمران» folds to one
     * token, but a reader who types only «عمران» must still find it.
     */
    private fun findSurah(book: MoveBook, names: List<String>): Int? {
        var bestScore = 0
        var best = 0
        for (start in names.indices) {
            val query = names.drop(start).joinToString(separator = "")
            if (query.isEmpty()) continue
            book.aliases.forEachIndexed { index, aliases ->
                val score = aliases.maxOfOrNull { score(it, query) } ?: 0
                // Strictly greater: ties keep the earlier surah, so «ناس» never lands on a later
                // surah that merely contains the same letters.
                if (score > bestScore) {
                    bestScore = score
                    best = book.surahs[index].number
                }
            }
        }
        return if (bestScore > 0) best else null
    }

    private fun score(alias: String, query: String): Int = when {
        alias == query -> 1000
        alias.startsWith(query) -> 700 - (alias.length - query.length).coerceAtMost(200)
        query.length >= 3 && alias.contains(query) -> 500 - (alias.length - query.length).coerceAtMost(200)
        query.length >= 4 -> {
            val limit = if (query.length >= 7) 2 else 1
            val distance = distance(alias, query)
            if (distance <= limit) 300 - distance * 50 else 0
        }
        else -> 0
    }

    /** Levenshtein distance, with an early exit once the answer cannot beat [limit]. */
    private fun distance(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var previous = IntArray(b.length + 1) { it }
        var current = IntArray(b.length + 1)
        for (i in 1..a.length) {
            current[0] = i
            var rowMin = current[0]
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                current[j] = minOf(current[j - 1] + 1, previous[j] + 1, previous[j - 1] + cost)
                if (current[j] < rowMin) rowMin = current[j]
            }
            if (rowMin > 3) return rowMin
            val swap = previous
            previous = current
            current = swap
        }
        return previous[b.length]
    }

    private fun kindOf(word: String): Kind? = when {
        word in PAGE_WORDS -> Kind.PAGE
        word in JUZ_WORDS -> Kind.JUZ
        word in HIZB_WORDS -> Kind.HIZB
        word in SURAH_WORDS -> Kind.SURAH
        word in AYAH_WORDS -> Kind.AYAH
        else -> null
    }

    // ---- text ---------------------------------------------------------------------------------

    private sealed interface Part {
        data class Num(val value: Int) : Part
        data class Word(val text: String) : Part
    }

    private fun tokenize(raw: String): List<Part> {
        val out = ArrayList<Part>(4)
        val text = normalizeMoveDigits(raw)
        var start = 0
        fun flush(end: Int) {
            if (end <= start) return
            val token = text.substring(start, end)
            val digits = token.all { it.isDigit() }
            if (digits && token.length <= 4) {
                out += Part.Num(token.toInt())
            } else {
                val folded = foldMoveText(token)
                if (folded.isNotEmpty()) out += Part.Word(folded)
            }
        }
        text.forEachIndexed { index, ch ->
            if (ch in SEPARATORS) {
                flush(index)
                start = index + 1
            }
        }
        flush(text.length)
        return out
    }

}
