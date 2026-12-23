package ir.hawraa.quran

import ir.hawraa.quran.ui.screens.search.BuilderClause
import ir.hawraa.quran.ui.screens.search.BuilderConnector
import ir.hawraa.quran.ui.screens.search.BuilderFilter
import ir.hawraa.quran.ui.screens.search.buildQuery
import ir.hawraa.quran.domain.search.SearchEngine
import ir.hawraa.quran.domain.search.SearchOptions
import ir.hawraa.quran.domain.search.SearchParser
import ir.hawraa.quran.domain.search.SearchNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The visual query builder writes valid engine syntax (plan 29). */
class SearchQueryBuilderTest {

    private fun clause(
        id: Int = 0,
        connector: BuilderConnector = BuilderConnector.AND,
        value: String = "",
        filter: BuilderFilter = BuilderFilter.NONE,
        filterValue: String = "",
    ) = BuilderClause(id, connector, value, filter, filterValue)

    @Test
    fun empty_builder_produces_an_empty_query() {
        assertEquals("", buildQuery(emptyList()))
        assertEquals("", buildQuery(listOf(clause())))
    }

    @Test
    fun a_single_term_is_kept_as_typed() {
        assertEquals("الرحمن", buildQuery(listOf(clause(value = "الرحمن"))))
        assertEquals("الرحيم~1", buildQuery(listOf(clause(value = "الرحيم~1"))))
        assertEquals("الرحم*", buildQuery(listOf(clause(value = "الرحم*"))))
    }

    @Test
    fun a_value_with_spaces_becomes_a_quoted_phrase() {
        assertEquals(
            "\"الحمد لله رب العالمين\"",
            buildQuery(listOf(clause(value = "الحمد لله رب العالمين"))),
        )
    }

    @Test
    fun an_already_quoted_or_regex_value_is_not_quoted_again() {
        assertEquals(
            "\"الحمد لله\"",
            buildQuery(listOf(clause(value = "\"الحمد لله\""))),
        )
        assertEquals(
            "/رحيم|غفور/",
            buildQuery(listOf(clause(value = "/رحيم|غفور/"))),
        )
    }

    @Test
    fun a_filter_with_a_value_joins_its_term_with_and() {
        assertEquals(
            "surah:2 AND رحمة",
            buildQuery(listOf(clause(value = "رحمة", filter = BuilderFilter.SURAH, filterValue = "2"))),
        )
    }

    @Test
    fun a_filter_without_a_term_is_a_valid_field_query() {
        assertEquals(
            "juz:3",
            buildQuery(listOf(clause(filter = BuilderFilter.JUZ, filterValue = "3"))),
        )
    }

    @Test
    fun connectors_between_clauses_are_emitted_in_order() {
        val query = buildQuery(
            listOf(
                clause(id = 0, value = "الله"),
                clause(id = 1, connector = BuilderConnector.OR, value = "الرحمن"),
                clause(id = 2, connector = BuilderConnector.NOT, value = "كفر"),
            ),
        )
        assertEquals("الله OR الرحمن AND NOT كفر", query)
        // The engine's parser accepts the builder's output.
        val ast = SearchParser.parse(query)
        assertTrue(ast != null)
    }

    @Test
    fun not_over_a_compound_body_is_parenthesized() {
        assertEquals(
            "الله AND NOT (surah:2 AND رحمة)",
            buildQuery(
                listOf(
                    clause(id = 0, value = "الله"),
                    clause(
                        id = 1,
                        connector = BuilderConnector.NOT,
                        value = "رحمة",
                        filter = BuilderFilter.SURAH,
                        filterValue = "2",
                    ),
                ),
            ),
        )
    }

    @Test
    fun an_empty_clause_is_skipped_without_leaking_its_connector() {
        val query = buildQuery(
            listOf(
                clause(id = 0),
                clause(id = 1, connector = BuilderConnector.OR, value = "الرحمن"),
                clause(id = 2, connector = BuilderConnector.NOT),
                clause(id = 3, connector = BuilderConnector.AND, value = "رحيم"),
            ),
        )
        assertEquals("الرحمن AND رحيم", query)
    }

    @Test
    fun the_built_query_parses_and_runs_against_the_real_corpus() {
        val query = buildQuery(
            listOf(
                clause(value = "الرحمن", filter = BuilderFilter.SURAH, filterValue = "1"),
            ),
        )
        assertEquals("surah:1 AND الرحمن", query)
        val results = SearchTestCorpus.engine.search(query, ir.hawraa.quran.domain.search.SearchMode.ADVANCED, SearchOptions())
        assertTrue(results.hits.isNotEmpty())
        assertTrue(results.hits.all { it.surah == 1 })
    }
}
