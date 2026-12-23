package ir.hawraa.quran.domain.search

import java.text.Normalizer

/**
 * How aggressively Arabic text is folded before it is compared (plan 29).
 *
 * The profiles are ordered from least to most aggressive. Every profile is a **comparison** tool:
 * the Quran asset itself is never modified, and every normalized character carries the range of
 * original characters it came from, so a match can always be highlighted on the Uthmani text
 * exactly where the source wrote it.
 */
enum class ArabicNormalizationProfile(val key: String) {
    /** As written: letters, marks, annotation signs and tatweel all stay. */
    STRICT("strict"),

    /**
     * Vowel marks (harakat, tanwin, shadda, sukun), Quranic annotation marks, the small rasm
     * letters (U+06E5/U+06E6) and tatweel are dropped; letters keep their exact spelling
     * (أ ≠ ا, ى ≠ ي, ة ≠ ه).
     */
    DIACRITICS("diacritics"),

    /**
     * The default. Everything [DIACRITICS] does, plus the ordinary orthographic equivalences a
     * reader types on a phone keyboard: أ إ آ ٱ → ا, ى and ئ → ي, ؤ → و, ة → ه, Persian ک/ی → ك/ي.
     */
    ORTHOGRAPHIC("orthographic"),

    /**
     * [ORTHOGRAPHIC] plus presentation-form expansion and the dropping of a standalone hamza (ء),
     * which folds «شيء» and «شي». Deliberately aggressive — a match here is labelled as extended.
     */
    EXTENDED("extended"),
    ;

    companion object {
        val DEFAULT = ORTHOGRAPHIC
        fun fromKey(key: String?): ArabicNormalizationProfile =
            entries.firstOrNull { it.key == key } ?: DEFAULT
    }
}

/** A half-open range `[start, end)` of UTF-16 character indices. */
data class CharSpan(val start: Int, val end: Int) {
    val isEmpty: Boolean get() = end <= start
    val length: Int get() = (end - start).coerceAtLeast(0)
}

/**
 * A normalized copy of [text] plus the original range of every normalized character.
 *
 * `starts[i]` / `ends[i]` are the `[start, end)` indices in the **original** string that produced
 * normalized character `i`. Deletions leave no entry; an expansion (presentation-form ligature →
 * two letters) maps both letters back to the single original character, so [originalSpan] always
 * returns a range that exists in the original text.
 */
class NormalizedText(
    val text: String,
    private val starts: IntArray,
    private val ends: IntArray,
    val originalLength: Int,
    /**
     * A second spelling of the same text where every Uthmani dagger alef (U+0670) is written as
     * a full alef, or null when the text has none. Uthmani rasm omits an alef where modern
     * spelling writes one (ٱلۡعَٰلَمِينَ → العلمين, العالمين) and writes one where modern spelling
     * omits it (ٱلرَّحۡمَٰنِ → الرحمن, الرحمان); carrying both spellings lets a reader's modern
     * typing find the verse without ever guessing which convention the word follows.
     */
    val variantText: String? = null,
) {
    val isEmpty: Boolean get() = text.isEmpty()

    /**
     * The original range covering normalized characters `[start, end)`, or null when the range is
     * empty or out of bounds.
     */
    fun originalSpan(start: Int, end: Int): CharSpan? {
        if (start < 0 || end > text.length || start >= end) return null
        val from = starts[start]
        val to = ends[end - 1]
        if (to <= from) return null
        return CharSpan(from, to)
    }

    companion object {
        fun identity(text: String): NormalizedText = NormalizedText(
            text = text,
            starts = IntArray(text.length) { it },
            ends = IntArray(text.length) { it + 1 },
            originalLength = text.length,
        )
    }
}

/**
 * The single place Arabic text is folded for search (plan 29).
 *
 * The normalizer is pure Kotlin and allocation-light: one pass over the input, a `StringBuilder`
 * for the output and two int arrays for the offset map. It is used both for the Quran text (at
 * index time) and for the query (at match time) with the same [ArabicNormalizationProfile], which
 * is what makes «ٱلرَّحۡمَٰن» and «الرحمن» meet.
 */
object ArabicNormalizer {

    /** Tatweel (kashida) is decoration, never a letter distinction. */
    private const val TATWEEL = '\u0640'

    /** The small rasm waw/yeh Uthmani writes after a pronoun (بِهِۦ): annotation, not a letter. */
    private const val SMALL_WAW = '\u06E5'
    private const val SMALL_YEH = '\u06E6'

    /** Start-of-rub' and place-of-sajdah signs: symbols that mark the page, not the word. */
    private const val RUB_EL_HIZB = '\u06DE'
    private const val SAJDAH = '\u06E9'

    /** Standalone hamza — dropped only by [ArabicNormalizationProfile.EXTENDED]. */
    private const val HAMZA = '\u0621'

    /**
     * Characters dropped by every profile except [ArabicNormalizationProfile.STRICT]:
     * combining marks (Mn/Me/Mc — harakat, tanwin, shadda, sukun, superscript alef, Quranic
     * annotation signs, open tanwin), invisible format controls (Cf — ZWNJ, ZWJ, direction marks,
     * end-of-ayah), tatweel, and the two small rasm letters / two symbol signs above.
     */
    private fun isIgnorable(ch: Char): Boolean {
        if (ch == TATWEEL || ch == SMALL_WAW || ch == SMALL_YEH || ch == RUB_EL_HIZB || ch == SAJDAH) {
            return true
        }
        return when (Character.getType(ch)) {
            Character.NON_SPACING_MARK.toInt(),
            Character.ENCLOSING_MARK.toInt(),
            Character.COMBINING_SPACING_MARK.toInt(),
            Character.FORMAT.toInt(),
            -> true
            else -> false
        }
    }

    /** Letter equivalences applied by [ArabicNormalizationProfile.ORTHOGRAPHIC] and above. */
    private fun mapOrthographic(ch: Char): Char = when (ch) {
        // Alef family — hamza above/below, maddah, alef wasla, wasla variants.
        '\u0623', '\u0625', '\u0622', '\u0671', '\u0672', '\u0673' -> '\u0627'
        // Alef maqsura and yeh-with-hamza → yeh.
        '\u0649', '\u0626' -> '\u064A'
        // Waw-with-hamza → waw.
        '\u0624' -> '\u0648'
        // Ta marbuta / heh with yeh → heh.
        '\u0629', '\u06C0' -> '\u0647'
        // Persian kaf / yeh → Arabic kaf / yeh.
        '\u06A9' -> '\u0643'
        '\u06CC' -> '\u064A'
        else -> ch
    }

    private fun isPresentationForm(ch: Char): Boolean =
        ch in '\uFB50'..'\uFDFF' || ch in '\uFE70'..'\uFEFF'

    /** Persian (۰–۹) and Arabic-Indic (٠–٩) digits → ASCII, for [ArabicNormalizationProfile.EXTENDED]. */
    private fun mapDigit(ch: Char): Char = when (ch) {
        in '\u06F0'..'\u06F9' -> '0' + (ch - '\u06F0')
        in '\u0660'..'\u0669' -> '0' + (ch - '\u0660')
        else -> ch
    }

    fun normalize(text: String, profile: ArabicNormalizationProfile): NormalizedText {
        if (profile == ArabicNormalizationProfile.STRICT || text.isEmpty()) {
            return NormalizedText.identity(text)
        }
        val out = StringBuilder(text.length)
        // Built only when a dagger alef appears: it mirrors [out] with each dagger alef as ا.
        var variant: StringBuilder? = null
        var starts = IntArray(maxOf(16, text.length * 2))
        var ends = IntArray(maxOf(16, text.length * 2))
        var size = 0

        fun append(ch: Char, from: Int, to: Int) {
            if (size == starts.size) {
                // A presentation-form ligature can expand to several letters; grow on demand.
                val grown = maxOf(starts.size * 2, size + 8)
                starts = starts.copyOf(grown)
                ends = ends.copyOf(grown)
            }
            out.append(ch)
            variant?.append(ch)
            starts[size] = from
            ends[size] = to
            size++
        }

        fun appendMapped(ch: Char, from: Int, to: Int): Boolean {
            // DIACRITICS strips marks but keeps the exact letters; the letter equivalences
            // belong to ORTHOGRAPHIC and above.
            var mapped = if (profile == ArabicNormalizationProfile.DIACRITICS) {
                ch
            } else {
                mapOrthographic(ch)
            }
            if (profile == ArabicNormalizationProfile.EXTENDED) {
                if (mapped == HAMZA) return false
                mapped = mapDigit(mapped)
            }
            if (mapped == ' ' || mapped == '\u00A0' || mapped == '\u2000' || mapped == '\t' || mapped == '\n') {
                // Keep a single ordinary space; the tokenizer treats it as a separator.
                append(' ', from, to)
                return true
            }
            append(mapped, from, to)
            return true
        }

        /**
         * A skipped character (mark, tatweel, annotation sign) still belongs to the character
         * before it in the original text: extend that character's end so a highlight box covers
         * the marks above its letter.
         */
        fun skip(index: Int) {
            if (size > 0) ends[size - 1] = index + 1
        }

        var i = 0
        while (i < text.length) {
            val ch = text[i]
            val rasm = when (ch) {
                // Dagger alef: absent from the base spelling, a full alef in the variant.
                '\u0670' -> '\u0627'
                // Small high yeh / noon: rasm letters that modern spelling writes full
                // (إِبۡرَٰهِـۧم → ابراهيم, ٱلنَّبِيِّـۧن → النبيين, نُـۨجِي → ننجي).
                '\u06E7' -> '\u064A'
                '\u06E8' -> '\u0646'
                else -> null
            }
            if (rasm != null) {
                if (variant == null) variant = StringBuilder(out)
                variant.append(rasm)
                skip(i)
                i++
                continue
            }
            if (profile == ArabicNormalizationProfile.EXTENDED && isPresentationForm(ch)) {
                val expanded = Normalizer.normalize(ch.toString(), Normalizer.Form.NFKC)
                for (c in expanded) {
                    if (!isIgnorable(c)) appendMapped(c, i, i + 1)
                }
            } else if (isIgnorable(ch)) {
                skip(i)
            } else {
                if (!appendMapped(ch, i, i + 1)) skip(i)
            }
            i++
        }
        return NormalizedText(
            text = out.toString(),
            starts = starts.copyOf(size),
            ends = ends.copyOf(size),
            originalLength = text.length,
            variantText = variant?.toString(),
        )
    }

    /**
     * Normalize one query word: fold with [profile] and keep only token characters (letters,
     * digits and marks), so a stray comma or a ZWNJ the reader typed inside a word cannot split it.
     */
    fun normalizeTerm(raw: String, profile: ArabicNormalizationProfile): String {
        val normalized = normalize(raw, profile).text
        val out = StringBuilder(normalized.length)
        for (ch in normalized) {
            if (SearchTokenizer.isTokenChar(ch)) out.append(ch)
        }
        return out.toString()
    }

    /** Normalize a word list (a phrase) and drop empty words. */
    fun normalizeWords(words: List<String>, profile: ArabicNormalizationProfile): List<String> =
        words.map { normalizeTerm(it, profile) }.filter { it.isNotEmpty() }
}
