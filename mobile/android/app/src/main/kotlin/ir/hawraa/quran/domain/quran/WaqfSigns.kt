package ir.hawraa.quran.domain.quran

/**
 * The sajavandi / waqf signs (علامات الوقف) printed above a word, and what each one tells the
 * reciter to do.
 *
 * The Madinah mushaf writes these as tiny letters, not as symbols: **ج** (جائز — either way),
 * **لا** (لا تقف — do not stop), **صلى** (الوصل أولى — carry on), **قلى** (الوقف أولى — stop),
 * **م** (لازم — you must stop), **∴** (تعانق — stop at one of the two, never both) and **س**
 * (سكتة — a breathless pause, then carry on). In Unicode they are one codepoint each in the
 * Arabic annotation block, which is what the bundled KFGQPC text carries. The older **ط**
 * (وقف مطلق — absolute stop, U+0615) is understood too; the Madinah edition replaced it with
 * م, so no verse in this asset actually carries it.
 *
 * [WaqfHint] is the *meaning*, not the sign. Four inks is still a legend a reader can learn
 * once — halt, carry on, either, and the one instruction that must never be missed: **do not
 * stop**. That last one gets its own red rather than being lumped in with the blue carry-on
 * signs, because confusing لا with صلى changes the recitation.
 *
 * Pure: no Android, no text measurement. Everything here is character offsets, so the renderer
 * can clip and colour without knowing anything about fonts.
 */
enum class WaqfHint(val key: String, val rank: Int) {
    /** Either is correct: ج (permissible). */
    OPEN("open", 0),

    /** Carry on here: صلى (الوصل أولى), س (سكتة — a breathless pause, then continue). */
    CONTINUE("continue", 1),

    /**
     * Stop here: م (لازم), ط (مطلق), قلى (الوقف أولى), ∴ (تعانق).
     *
     * A word can carry two signs (`مَّرۡقَدِنَاۜۗ`, the only such word in the book): when they
     * disagree the stricter instruction is the one the eye must catch.
     */
    STOP("stop", 2),

    /**
     * Do **not** stop here: لا (لا تقف), which never carries a stop ink. Given its own colour
     * because "carry on" and "do not stop" are not the same instruction — the first permits a
     * stop, the second forbids it.
     */
    PROHIBITED("prohibited", 3),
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

    /**
     * Every waqf sign the reader may meet, mapped to the meaning the mushaf legend gives it.
     * U+0615 (ط) is kept for older Persian/Pakistani editions; the bundled Madinah text has
     * none, because that sign was replaced by م (U+06D8).
     */
    private val BY_SIGN: Map<Char, WaqfHint> = mapOf(
        '\u0615' to WaqfHint.STOP, //     ؕ ط — وقف مطلق (legacy; superseded by م in Madinah)
        '\u06D6' to WaqfHint.CONTINUE, // ۖ صلى — الوصل أولى
        '\u06D7' to WaqfHint.STOP, //     ۗ قلى — الوقف أولى
        '\u06D8' to WaqfHint.STOP, //     ۘ م — لازم
        '\u06D9' to WaqfHint.PROHIBITED, // ۙ لا — لا تقف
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
     * The whole Quran has 4345 such words; two carry signs of different meaning —
     * `مَّرۡقَدِنَاۜۗ` (36:52) resolves to STOP and `مَلَٰٓئِكَةࣰۖۙ` (74:31) to PROHIBITED.
     * [WaqfHint.rank] settles both, and the renderer paints in that order so the strictest
     * instruction is the one left on top.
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
