package ir.hawraa.quran

import ir.hawraa.quran.domain.search.FieldName
import ir.hawraa.quran.domain.search.SearchError
import ir.hawraa.quran.domain.search.SearchNode
import ir.hawraa.quran.domain.search.SearchParseException
import ir.hawraa.quran.domain.search.SearchParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** The query language's grammar and its error reporting (plan 29). */
class SearchParserTest {

    private fun parse(raw: String): SearchNode = requireNotNull(SearchParser.parse(raw))

    private fun errorOf(raw: String): SearchParseException {
        try {
            SearchParser.parse(raw)
        } catch (e: SearchParseException) {
            return e
        }
        fail("expected a parse error for: $raw")
        throw AssertionError()
    }

    @Test
    fun blank_query_is_null_not_an_error() {
        assertNull(SearchParser.parse(""))
        assertNull(SearchParser.parse("   "))
    }

    @Test
    fun a_single_word_is_a_term() {
        val node = parse("الله") as SearchNode.Term
        assertEquals("الله", node.raw)
        assertEquals(false, node.wildcard)
        assertNull(node.fuzzy)
    }

    @Test
    fun adjacent_words_are_an_implicit_and() {
        val node = parse("الله رحيم") as SearchNode.And
        assertEquals("الله", (node.left as SearchNode.Term).raw)
        assertEquals("رحيم", (node.right as SearchNode.Term).raw)
    }

    @Test
    fun explicit_boolean_operators_and_precedence() {
        val and = parse("الله AND رحيم") as SearchNode.And
        assertEquals("الله", (and.left as SearchNode.Term).raw)
        assertEquals("رحيم", (and.right as SearchNode.Term).raw)

        val or = parse("الله OR الرحمن") as SearchNode.Or
        assertEquals("الله", (or.left as SearchNode.Term).raw)
        assertEquals("الرحمن", (or.right as SearchNode.Term).raw)

        // AND binds tighter than OR: a OR b AND c = a OR (b AND c)
        val mixed = parse("الله OR رحيم AND غفور") as SearchNode.Or
        assertTrue(mixed.left is SearchNode.Term)
        assertTrue(mixed.right is SearchNode.And)

        // Parentheses override it.
        val grouped = parse("(الله OR رحيم) AND غفور") as SearchNode.And
        assertTrue(grouped.left is SearchNode.Or)
    }

    @Test
    fun not_is_supported_as_keyword_and_bang() {
        val keyword = parse("الله AND NOT كفر") as SearchNode.And
        assertTrue(keyword.right is SearchNode.Not)
        val bang = parse("الله !كفر") as SearchNode.And
        assertTrue(bang.right is SearchNode.Not)
    }

    @Test
    fun phrases_keep_their_words_and_support_escaped_quotes() {
        val phrase = parse("\"الحمد لله رب العالمين\"") as SearchNode.Phrase
        assertEquals(listOf("الحمد", "لله", "رب", "العالمين"), phrase.words)

        val escaped = parse("\"قال \\\"لا\\\"\"") as SearchNode.Phrase
        assertEquals(listOf("قال", "\"لا\""), escaped.words)
    }

    @Test
    fun proximity_takes_a_distance_and_defaults_to_five() {
        val near = parse("الله NEAR/5 رحيم") as SearchNode.Proximity
        assertEquals(5, near.distance)
        assertEquals("الله", (near.left as SearchNode.Term).raw)

        val default = parse("الله NEAR رحيم") as SearchNode.Proximity
        assertEquals(SearchParser.DEFAULT_NEAR, default.distance)

        // NEAR binds tighter than AND.
        val combined = parse("الله NEAR/3 رحيم AND غفور") as SearchNode.And
        assertTrue(combined.left is SearchNode.Proximity)
    }

    @Test
    fun wildcards_and_fuzzy_suffixes_are_recognised() {
        val prefix = parse("رحم*") as SearchNode.Term
        assertTrue(prefix.wildcard)
        val glob = parse("ال?حمن") as SearchNode.Term
        assertTrue(glob.wildcard)
        val fuzzyAuto = parse("الرحيم~") as SearchNode.Term
        assertEquals(0, fuzzyAuto.fuzzy)
        val fuzzyTwo = parse("الرحيم~2") as SearchNode.Term
        assertEquals(2, fuzzyTwo.fuzzy)
        assertEquals("الرحيم", fuzzyTwo.raw)
    }

    @Test
    fun fields_accept_numbers_ranges_lists_and_names() {
        val surah = parse("surah:2") as SearchNode.Field
        assertEquals(FieldName.SURAH, surah.field)
        assertEquals(listOf("2"), surah.values)

        val range = parse("surah:2-5") as SearchNode.Field
        assertEquals(listOf("2-5"), range.values)

        val list = parse("surah:2,3") as SearchNode.Field
        assertEquals(listOf("2", "3"), list.values)

        val name = parse("surah:البقرة") as SearchNode.Field
        assertEquals(listOf("البقرة"), name.values)

        // Persian digits fold to ASCII.
        val persian = parse("juz:۳") as SearchNode.Field
        assertEquals(FieldName.JUZ, persian.field)
        assertEquals(listOf("3"), persian.values)

        // Persian/Arabic field names work too.
        assertEquals(FieldName.PAGE, (parse("صفحه:10") as SearchNode.Field).field)
        assertEquals(FieldName.AYAH, (parse("آیه:255") as SearchNode.Field).field)
        assertEquals(FieldName.HIZB, (parse("hizb:5") as SearchNode.Field).field)
    }

    @Test
    fun regex_is_delimited_by_slashes_and_keeps_escapes() {
        val regex = parse("/رحيم|غفور/") as SearchNode.Regex
        assertEquals("رحيم|غفور", regex.pattern)

        val escapedSlash = parse("/a\\/b/") as SearchNode.Regex
        assertEquals("a/b", escapedSlash.pattern)

        val group = parse("/\\b(رحمن|رحيم)\\b/") as SearchNode.Regex
        assertEquals("\\b(رحمن|رحيم)\\b", group.pattern)
    }

    @Test
    fun field_combined_with_terms_is_an_and() {
        val node = parse("surah:2 AND إبراهيم") as SearchNode.And
        assertTrue(node.left is SearchNode.Field)
        assertTrue(node.right is SearchNode.Term)
    }

    @Test
    fun errors_carry_typed_codes_and_positions() {
        assertEquals(SearchError.UNTERMINATED_QUOTE, errorOf("\"الحمد").error)
        assertEquals(0, errorOf("\"الحمد").position)

        assertEquals(SearchError.EMPTY_GROUP, errorOf("()").error)
        assertEquals(SearchError.UNBALANCED_PAREN, errorOf("(الله OR رحيم").error)
        assertEquals(SearchError.UNBALANCED_PAREN, errorOf("الله)").error)

        assertEquals(SearchError.MISSING_OPERAND, errorOf("الله AND").error)
        assertEquals(SearchError.MISSING_OPERAND, errorOf("NOT").error)

        assertEquals(SearchError.UNKNOWN_FIELD, errorOf("foo:2").error)
        assertEquals(SearchError.MISSING_FIELD_VALUE, errorOf("surah:").error)
        assertEquals(SearchError.INVALID_FIELD_VALUE, errorOf("juz:abc").error)
        assertEquals(SearchError.INVALID_NEAR, errorOf("الله NEAR/0 رحيم").error)
        assertEquals(SearchError.INVALID_NEAR, errorOf("الله NEAR/x رحيم").error)
        assertEquals(SearchError.INVALID_FUZZY, errorOf("الله~9").error)
        assertEquals(SearchError.EMPTY_PHRASE, errorOf("\"  \"").error)
        assertEquals(SearchError.UNTERMINATED_REGEX, errorOf("/abc").error)
        assertEquals(SearchError.EMPTY_REGEX, errorOf("//").error)
        assertEquals(SearchError.QUERY_TOO_LONG, errorOf("ا".repeat(600)).error)
        assertEquals(SearchError.UNEXPECTED_TOKEN, errorOf("OR الله").error)
    }

    @Test
    fun error_position_points_at_the_problem() {
        val error = errorOf("الله AND (رحيم OR")
        assertTrue(error.position in 0.."الله AND (رحيم OR".length)
        val unknown = errorOf("surah:2 AND badfield:3")
        assertEquals(12, unknown.position)
    }
}
