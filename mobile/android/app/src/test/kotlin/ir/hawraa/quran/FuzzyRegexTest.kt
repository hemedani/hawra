package ir.hawraa.quran

import com.google.re2j.Pattern
import ir.hawraa.quran.domain.search.FuzzyMatcher
import ir.hawraa.quran.domain.search.RegexMatcher
import ir.hawraa.quran.domain.search.SearchError
import ir.hawraa.quran.domain.search.SearchParseException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** Fuzzy distance, regex safety and limits (plan 29). */
class FuzzyRegexTest {

    @Test
    fun damerau_levenshtein_counts_insert_delete_substitute_and_transpose() {
        assertEquals(0, FuzzyMatcher.distance("كتاب", "كتاب", 2))
        assertEquals(1, FuzzyMatcher.distance("كتاب", "كتب", 2))          // delete alef
        assertEquals(1, FuzzyMatcher.distance("قال", "قل", 2))            // delete alef
        assertEquals(1, FuzzyMatcher.distance("الرحيم", "الرحييم", 2))    // insert yeh
        assertEquals(1, FuzzyMatcher.distance("ab", "ba", 2))             // transposition
        assertEquals(3, FuzzyMatcher.distance("كتب", "قلم", 2))           // three substitutions → max + 1
        assertEquals(3, FuzzyMatcher.distance("abc", "xyz", 2))           // exceeds max → max + 1
        assertEquals(3, FuzzyMatcher.distance("a", "abcd", 2))            // length guard
    }

    @Test
    fun fuzzy_candidates_are_ranked_by_distance_and_capped() {
        val vocabulary = listOf("الرحيم", "الرحمن", "الرحيمم", "غفور", "رحيم", "الرحين")
        val matches = FuzzyMatcher.matches("الرحيم", vocabulary, max = 1)
        val terms = matches.map { it.term }
        // The exact word comes first (distance 0); the rest are one edit away.
        assertEquals("الرحيم", matches.first().term)
        assertEquals(0, matches.first().distance)
        assertTrue(terms.contains("الرحين"))
        assertTrue(terms.contains("الرحيمم"))
        assertTrue(matches.drop(1).all { it.distance == 1 })
        // الرحمن is two edits away (ي→م, م→ن), so it only appears at max = 2.
        val wide = FuzzyMatcher.matches("الرحيم", vocabulary, max = 2)
        assertTrue(wide.any { it.term == "الرحمن" && it.distance == 2 })
        assertTrue(FuzzyMatcher.matches("", vocabulary, 1).isEmpty())
        assertTrue(FuzzyMatcher.matches("الرحيم", vocabulary, 1, limit = 2).size <= 2)
    }

    @Test
    fun invalid_regex_is_reported_with_a_typed_error() {
        try {
            RegexMatcher.compile("(abc", 3)
            fail("expected a syntax error")
        } catch (e: SearchParseException) {
            assertEquals(SearchError.INVALID_REGEX, e.error)
            assertEquals(3, e.position)
            assertNotNull(e.detail)
        }
    }

    @Test
    fun unsupported_backtracking_features_are_refused_not_silently_accepted() {
        // RE2 has no backreferences or look-around — they are syntax errors, never slow paths.
        for (pattern in listOf("(a)\\1", "(?=abc)", "(?<=abc)d", "a++")) {
            try {
                RegexMatcher.compile(pattern)
                fail("expected $pattern to be rejected")
            } catch (e: SearchParseException) {
                assertEquals(SearchError.INVALID_REGEX, e.error)
            }
        }
    }

    @Test
    fun overly_long_patterns_are_refused() {
        try {
            RegexMatcher.compile("a".repeat(600))
            fail("expected length error")
        } catch (e: SearchParseException) {
            assertEquals(SearchError.REGEX_TOO_LONG, e.error)
        }
    }

    @Test
    fun findAll_returns_non_overlapping_spans() {
        val pattern = RegexMatcher.compile("رحي?م")
        val text = "رحيم رحم"
        val spans = RegexMatcher.findAll(pattern, text, System.nanoTime() + 1_000_000_000L)
        assertEquals(2, spans.size)
        assertEquals("رحيم", text.substring(spans[0].start, spans[0].end))
        assertEquals("رحم", text.substring(spans[1].start, spans[1].end))
    }

    @Test
    fun a_pathological_pattern_cannot_backtrack_for_minutes() {
        val pattern = RegexMatcher.compile("(a+)+$")
        val text = "a".repeat(200) + "!"
        val started = System.nanoTime()
        val spans = RegexMatcher.findAll(pattern, text, System.nanoTime() + 1_000_000_000L)
        val elapsedMs = (System.nanoTime() - started) / 1_000_000
        assertTrue(spans.isEmpty())
        assertTrue("linear-time engine took ${elapsedMs}ms", elapsedMs < 500)
    }

    @Test
    fun inline_flags_and_unicode_classes_are_supported() {
        val pattern = RegexMatcher.compile("(?i)ALI")
        assertTrue(RegexMatcher.findAll(pattern, "ali Ali", Long.MAX_VALUE).size == 2)
        val digits = RegexMatcher.compile("\\d+")
        val spans = RegexMatcher.findAll(digits, "سورة 2 آية 255", Long.MAX_VALUE)
        assertEquals(2, spans.size)
    }
}
