package ir.hawraa.quran

import ir.hawraa.quran.domain.search.MatchKind
import ir.hawraa.quran.domain.search.SearchMode
import ir.hawraa.quran.domain.search.SearchOptions
import ir.hawraa.quran.ui.screens.search.SearchExamples
import ir.hawraa.quran.ui.screens.search.SearchHelpExamples
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every example the search screen offers — the chips on the initial state and the rows in the help
 * sheet — is a promise to the reader. Each one must parse, must return hits on the real 6 236-verse
 * corpus, and a few pinned totals guard the corpus itself against accidental drift.
 */
class SearchExamplesTest {

    private fun search(query: String, mode: SearchMode = SearchMode.ADVANCED) =
        SearchTestCorpus.engine.search(query, mode, SearchOptions(limit = 5))

    @Test
    fun every_chip_example_parses_and_finds_verses_in_simple_mode() {
        for (query in SearchExamples.QUERIES) {
            assertNotNull("validate failed for: $query", SearchTestCorpus.engine.validate(query, SearchMode.SIMPLE))
            val results = search(query, SearchMode.SIMPLE)
            assertTrue("no hits for chip example: $query", results.totalVerses > 0)
        }
    }

    @Test
    fun every_help_example_parses_and_finds_verses_in_advanced_mode() {
        for (example in SearchHelpExamples.ROWS) {
            assertNotNull(
                "validate failed for: ${example.query}",
                SearchTestCorpus.engine.validate(example.query, SearchMode.ADVANCED),
            )
            val results = search(example.query, SearchMode.ADVANCED)
            assertTrue("no hits for help example: ${example.query}", results.totalVerses > 0)
        }
    }

    @Test
    fun the_help_sheet_lists_every_chip_example() {
        val helpQueries = SearchHelpExamples.ROWS.map { it.query }
        for (query in SearchExamples.QUERIES) {
            assertTrue("help sheet is missing chip example: $query", query in helpQueries)
        }
        assertEquals(helpQueries.size, helpQueries.toSet().size)
    }

    @Test
    fun the_example_groups_are_distinct_and_sized_as_designed() {
        assertEquals(6, SearchExamples.SIMPLE.size)
        assertEquals(6, SearchExamples.ADVANCED.size)
        assertTrue(SearchExamples.SIMPLE.intersect(SearchExamples.ADVANCED.toSet()).isEmpty())
    }

    @Test
    fun pinned_example_totals_hold_on_the_real_corpus() {
        // Verified independently against pages-v2.json; these guard corpus and engine together.
        assertEquals(1, search("2:255").totalVerses)
        assertEquals(MatchKind.REFERENCE, search("2:255").hits.first().bestKind)
        assertEquals(45, search("الرحمن").totalVerses)
        assertEquals(4, search("\"الحمد لله رب العالمين\"").totalVerses)
        assertEquals(71, search("رحم*").totalVerses)
        assertEquals(134, search("/رحيم|غفور/").totalVerses)
        assertEquals(2, search("الله NEAR/2 الرحيم").totalVerses)
        assertEquals(12, search("surah:2 إبراهيم").totalVerses)
        assertEquals(21, search("surah:2-5 AND إبراهيم").totalVerses)
        assertEquals(17, search("جنة AND NOT نار").totalVerses)
        assertEquals(2, search("(الله OR الرحمن) AND surah:1").totalVerses)
        assertEquals(1, search("surah:البقرة AND ayah:255").totalVerses)
        assertEquals(9, search("juz:30 AND الناس").totalVerses)
    }
}
