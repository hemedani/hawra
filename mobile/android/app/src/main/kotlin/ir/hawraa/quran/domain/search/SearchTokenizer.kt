package ir.hawraa.quran.domain.search

/**
 * One word of a normalized text: its characters in the normalized string and its half-open range
 * there. Offsets are **normalized** offsets; [NormalizedText.originalSpan] maps them back.
 */
data class SearchToken(val text: String, val start: Int, val end: Int)

/**
 * One token plus every spelling key it answers to: its base normalized form, and — when the
 * Uthmani text carries a dagger alef — the spelling with that alef written out (see
 * [NormalizedText.variantText]). Spans always refer to the base normalized text.
 */
data class TokenVariants(val token: SearchToken, val keys: List<String>)

/**
 * Splits normalized text into words (plan 29).
 *
 * A word is a maximal run of letters, digits and combining marks; everything else — whitespace,
 * punctuation, Quranic stop signs that survived the profile, symbols — is a separator. Combining
 * marks count as word characters so [ArabicNormalizationProfile.STRICT] keeps each word one token
 * (its marks stay attached to their letters).
 */
object SearchTokenizer {

    fun isTokenChar(ch: Char): Boolean {
        if (ch.isLetterOrDigit()) return true
        return when (Character.getType(ch)) {
            Character.NON_SPACING_MARK.toInt(),
            Character.ENCLOSING_MARK.toInt(),
            Character.COMBINING_SPACING_MARK.toInt(),
            -> true
            else -> false
        }
    }

    fun isSeparator(ch: Char): Boolean =
        ch.isWhitespace() || Character.isSpaceChar(ch) || !isTokenChar(ch)

    fun tokenize(normalized: NormalizedText): List<SearchToken> = tokenize(normalized.text)

    fun tokenize(text: String): List<SearchToken> {
        val out = ArrayList<SearchToken>(12)
        var start = -1
        for (i in text.indices) {
            if (isTokenChar(text[i])) {
                if (start < 0) start = i
            } else if (start >= 0) {
                out.add(SearchToken(text.substring(start, i), start, i))
                start = -1
            }
        }
        if (start >= 0) out.add(SearchToken(text.substring(start), start, text.length))
        return out
    }

    /**
     * Tokenize [normalized] keeping the dagger-alef variant keys. The variant text inserts a
     * letter inside words only, so both tokenizations have the same token count and the base
     * token's span stays valid.
     */
    fun tokenVariants(normalized: NormalizedText): List<TokenVariants> {
        val base = tokenize(normalized.text)
        val variantText = normalized.variantText ?: return base.map { TokenVariants(it, listOf(it.text)) }
        val variantTokens = tokenize(variantText)
        if (variantTokens.size != base.size) return base.map { TokenVariants(it, listOf(it.text)) }
        return base.mapIndexed { index, token ->
            val alternate = variantTokens[index].text
            TokenVariants(token, if (alternate != token.text) listOf(token.text, alternate) else listOf(token.text))
        }
    }

    /** The distinct normalized words of a raw string, used for suggestions and tests. */
    fun words(raw: String, profile: ArabicNormalizationProfile): List<String> =
        tokenize(ArabicNormalizer.normalize(raw, profile)).map { it.text }
}
