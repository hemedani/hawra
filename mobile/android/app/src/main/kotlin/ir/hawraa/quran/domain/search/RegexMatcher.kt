package ir.hawraa.quran.domain.search

import com.google.re2j.Pattern
import com.google.re2j.PatternSyntaxException

/**
 * Regular-expression matching on **normalized** text (plan 29).
 *
 * Backed by RE2/J, a linear-time NFA engine: it has no backreferences and no look-around, which is
 * exactly why it cannot be driven into catastrophic backtracking. A pattern that a backtracking
 * engine would happily spend minutes on fails fast or runs in O(n·m). The limits here are the
 * belt to that braces: a pattern length cap, a per-document match cap and a wall-clock deadline
 * checked between documents.
 *
 * Supported: literals, `.`, character classes `[abc]`, `[^a]`, `\d \w \s`, alternation `|`,
 * groups `( )` and `(?: )`, quantifiers `* + ? {n,m}` (greedy and non-greedy), anchors `^ $`,
 * Unicode escapes `\uXXXX`, inline flags such as `(?i)`. **Not** supported (and reported as a
 * syntax error by RE2): backreferences `\1`, look-ahead `(?=…)`, look-behind `(?<=…)`,
 * possessive quantifiers.
 */
object RegexMatcher {

    const val MAX_MATCHES_PER_DOC = 24
    const val BUDGET_MILLIS = 400L

    /** Compile [pattern], translating a syntax error into a positioned [SearchParseException]. */
    fun compile(pattern: String, position: Int = 0): Pattern {
        if (pattern.length > SearchParser.MAX_REGEX_LENGTH) {
            throw SearchParseException(SearchError.REGEX_TOO_LONG, position)
        }
        return try {
            Pattern.compile(pattern)
        } catch (e: PatternSyntaxException) {
            throw SearchParseException(SearchError.INVALID_REGEX, position, e.description ?: e.message)
        }
    }

    /** Non-overlapping matches in [text], capped at [maxMatches], stopping past [deadlineNanos]. */
    fun findAll(
        pattern: Pattern,
        text: String,
        deadlineNanos: Long,
        maxMatches: Int = MAX_MATCHES_PER_DOC,
    ): List<CharSpan> {
        if (text.isEmpty()) return emptyList()
        val matcher = pattern.matcher(text)
        val out = ArrayList<CharSpan>(4)
        var count = 0
        while (count < maxMatches && matcher.find()) {
            val start = matcher.start()
            val end = matcher.end()
            if (end > start) out.add(CharSpan(start, end))
            count++
            if ((count and 0x0F) == 0 && System.nanoTime() > deadlineNanos) break
        }
        return out
    }
}
