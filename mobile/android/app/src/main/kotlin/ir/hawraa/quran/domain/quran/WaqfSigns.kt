package ir.hawraa.quran.domain.quran

/**
 * The sajavandi / waqf signs (علامات الوقف) printed above a word, and what each one tells the
 * reciter to do.
 *
 * The Madinah mushaf writes these as tiny letters, not as symbols: **ج** (جائز — either way),
 * **لا** (لا تقف — do not stop), **صلى** (الوصل أولى — carry on), **قلى** (الوقف أولى — stop),
 * **م** (لازم — you must stop), **∴** (تعانق — stop at one of the two, never both) and **س**
 * (سكتة — a breathless pause, then carry on). In Unicode they are one codepoint each in the
 * Arabic annotation block, which is what the bundled KFGQPC text carries.
 *
 * [WaqfHint] is the *meaning*, not the sign: three inks the reader can learn once. A mushaf
 * that printed seven colours over scripture would be a diagram, not a page; three says the
 * only thing a reciter needs at a glance — halt, carry on, or either.
 *
 * Pure: no Android, no text measurement. Everything here is character offsets, so the renderer
 * can clip and colour without knowing anything about fonts.
 */
enum class WaqfHint(val key: String, val rank: Int) {
    /** Either is correct: ج (permissible). */
    OPEN("open", 0),

    /** Do not stop here: لا (do not stop), صلى (carrying on preferred), س (saktah). */
    CONTINUE("continue", 1),

    /**
     * Stop here: م (لازم), قلى (stopping preferred), ∴ (stop at one of the pair).
     *
     * Ranks highest because a word can carry two signs (`مَّرۡقَدِنَاۜۗ`, the only such word in the
     * book): when they disagree the stricter instruction is the one the eye must catch.
     */
    STOP("stop", 2),
    ;

    companion object {
        fun fromKey(key: String?): WaqfHint? = entries.firstOrNull { it.key == key }
    }
}

/** One sign: the character offset it occupies in the verse string, and what it means. */
data class WaqfSign(val index: Int, val hint: WaqfHint)

/**
 * One word that carries at least one sign, as `[start, end)` character offsets and the meaning
 * to print it in.
 *
 * A word rather than a sign is the unit because a sign has **no width of its own**: it is a
 * zero-advance mark inside its base letter's cluster, so there is no caret that points at it.
 * The word it annotates does have width, and that is the rectangle the renderer clips to.
 */
data class WaqfWord(val start: Int, val end: Int, val hint: WaqfHint)

object WaqfSigns {

    /** U+06D6…U+06DC, mapped to the meaning the mushaf legend gives them. */
    private val BY_SIGN: Map<Char, WaqfHint> = mapOf(
        '\u06D6' to WaqfHint.CONTINUE, // ۖ صلى — الوصل أولى
        '\u06D7' to WaqfHint.STOP, //     ۗ قلى — الوقف أولى
        '\u06D8' to WaqfHint.STOP, //     ۘ م — لازم
        '\u06D9' to WaqfHint.CONTINUE, // ۙ لا — لا تقف
        '\u06DA' to WaqfHint.OPEN, //     ۚ ج — جائز
        '\u06DB' to WaqfHint.STOP, //     ۛ ∴ — تعانق
        '\u06DC' to WaqfHint.CONTINUE, // ۜ س — سكتة
    )

    fun hint(sign: Char): WaqfHint? = BY_SIGN[sign]

    /** Every waqf sign in [text], in reading order. */
    fun ranges(text: String): List<WaqfSign> {
        var out: MutableList<WaqfSign>? = null
        for (index in text.indices) {
            val hint = BY_SIGN[text[index]] ?: continue
            (out ?: mutableListOf<WaqfSign>().also { out = it }).add(WaqfSign(index, hint))
        }
        return out ?: emptyList()
    }

    /**
     * The words that carry a sign, in reading order, each with the meaning to print it in.
     *
     * The whole Quran has 4278 such words and exactly one of them carries two signs of different
     * meaning (`مَّرۡقَدِنَاۜۗ`); [WaqfHint.rank] settles that word on [WaqfHint.STOP], which is also
     * what the renderer would produce anyway, because it paints the strictest hint last.
     */
    fun words(text: String): List<WaqfWord> {
        var out: MutableList<WaqfWord>? = null
        var index = 0
        while (index < text.length) {
            if (text[index].isWhitespace()) {
                index++
                continue
            }
            val start = index
            var hint: WaqfHint? = null
            while (index < text.length && !text[index].isWhitespace()) {
                val found = BY_SIGN[text[index]]
                if (found != null && (hint == null || found.rank > hint.rank)) hint = found
                index++
            }
            if (hint != null) {
                (out ?: mutableListOf<WaqfWord>().also { out = it }).add(WaqfWord(start, index, hint))
            }
        }
        return out ?: emptyList()
    }

    /** True when the text carries any sign — the reader uses it to know the layer is worth drawing. */
    fun hasAny(text: String): Boolean = text.any { BY_SIGN.containsKey(it) }
}
