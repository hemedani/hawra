package ir.hawraa.quran.domain.search

/** A vocabulary word within edit distance [distance] of the query. */
data class FuzzyCandidate(val term: String, val distance: Int)

/**
 * Approximate matching for readers who do not remember the exact spelling (plan 29).
 *
 * Uses optimal-string-alignment distance (a restricted Damerau-Levenshtein: insert, delete,
 * substitute and an adjacent transposition each cost one) with an early exit as soon as a row
 * cannot beat [max]. Arabic orthographic variants are already collapsed by
 * [ArabicNormalizer] before this runs, so distance is only spent on genuine typos.
 */
object FuzzyMatcher {

    /** Default cap on candidate words per fuzzy term — keeps ranking legible. */
    const val MAX_CANDIDATES = 48

    /**
     * Edit distance between [a] and [b], or [max] + 1 when it exceeds [max].
     */
    fun distance(a: String, b: String, max: Int): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        if (kotlin.math.abs(a.length - b.length) > max) return max + 1

        var prev2 = IntArray(b.length + 1)
        var prev = IntArray(b.length + 1) { it }
        var cur = IntArray(b.length + 1)
        for (i in 1..a.length) {
            cur[0] = i
            var rowMin = cur[0]
            val ca = a[i - 1]
            for (j in 1..b.length) {
                val cost = if (ca == b[j - 1]) 0 else 1
                var value = minOf(
                    cur[j - 1] + 1,      // insertion
                    prev[j] + 1,         // deletion
                    prev[j - 1] + cost,  // substitution
                )
                if (i > 1 && j > 1 && ca == b[j - 2] && a[i - 2] == b[j - 1]) {
                    value = minOf(value, prev2[j - 2] + 1) // adjacent transposition
                }
                cur[j] = value
                if (value < rowMin) rowMin = value
            }
            if (rowMin > max) return max + 1
            val recycled = prev2
            prev2 = prev
            prev = cur
            cur = recycled
        }
        return prev[b.length]
    }

    /** Every vocabulary term within [max] edits of [query], closest first, capped at [limit]. */
    fun matches(query: String, vocabulary: List<String>, max: Int, limit: Int = MAX_CANDIDATES): List<FuzzyCandidate> {
        if (query.isEmpty() || max < 1) return emptyList()
        val minLen = query.length - max
        val maxLen = query.length + max
        val out = ArrayList<FuzzyCandidate>(8)
        for (term in vocabulary) {
            if (term.length < minLen || term.length > maxLen) continue
            val d = distance(query, term, max)
            if (d <= max) out.add(FuzzyCandidate(term, d))
        }
        out.sortWith(
            compareBy<FuzzyCandidate> { it.distance }
                .thenBy { kotlin.math.abs(it.term.length - query.length) }
                .thenBy { it.term },
        )
        return if (out.size > limit) out.subList(0, limit) else out
    }
}
