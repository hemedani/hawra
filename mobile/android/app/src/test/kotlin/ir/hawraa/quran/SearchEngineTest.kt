package ir.hawraa.quran

import ir.hawraa.quran.domain.search.ArabicNormalizationProfile
import ir.hawraa.quran.domain.search.ArabicNormalizer
import ir.hawraa.quran.domain.search.MatchKind
import ir.hawraa.quran.domain.search.QuranReference
import ir.hawraa.quran.domain.search.SearchCancelledException
import ir.hawraa.quran.domain.search.SearchMode
import ir.hawraa.quran.domain.search.SearchOptions
import ir.hawraa.quran.domain.search.SearchResults
import ir.hawraa.quran.domain.search.SearchScope
import ir.hawraa.quran.domain.search.SearchSort
import ir.hawraa.quran.domain.search.FuzzyOptions
import ir.hawraa.quran.domain.search.SearchTokenizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Accuracy against the **real bundled mushaf** (plan 29). Expected locations and counts were
 * verified independently against the asset, not produced by running this engine.
 */
class SearchEngineTest {

    private val engine = SearchTestCorpus.engine

    private fun search(
        query: String,
        mode: SearchMode = SearchMode.SIMPLE,
        options: SearchOptions = SearchOptions(),
    ): SearchResults = engine.search(query, mode, options)

    private fun SearchResults.locs(): Set<Pair<Int, Int>> = hits.map { it.surah to it.ayah }.toSet()

    private fun normalized(text: String) =
        ArabicNormalizer.normalize(text, ArabicNormalizationProfile.ORTHOGRAPHIC).text

    @Test
    fun exact_phrase_finds_every_occurrence_and_marks_them_as_phrases() {
        val results = search("\"الحمد لله رب العالمين\"")
        assertEquals(4, results.totalVerses)
        assertTrue(results.locs().containsAll(setOf(1 to 2, 10 to 10, 39 to 75, 40 to 65)))
        assertTrue(results.hits.all { it.bestKind == MatchKind.PHRASE })
        assertTrue(results.hits.all { it.arabicRanges.isNotEmpty() })
    }

    @Test
    fun phrase_mode_treats_the_whole_input_as_a_phrase() {
        val results = search("اهدنا الصراط المستقيم", mode = SearchMode.PHRASE)
        assertEquals(1, results.totalVerses)
        assertEquals(setOf(1 to 6), results.locs())
    }

    @Test
    fun exact_word_finds_all_45_verses_of_al_rahman() {
        val results = search("الرحمن")
        assertEquals(45, results.totalVerses)
        assertTrue(results.locs().containsAll(setOf(1 to 1, 2 to 163, 17 to 110, 19 to 45)))
        assertEquals(MatchKind.EXACT_WORD, results.hits.first().bestKind)
    }

    @Test
    fun modern_spelling_matches_uthmani_dagger_alef_without_changing_the_text() {
        // Uthmani writes ٱلۡعَٰلَمِينَ (no full alef); a reader types العالمين.
        val world = search("العالمين")
        assertEquals(61, world.totalVerses)
        assertTrue(world.locs().contains(1 to 2))

        // إِبۡرَٰهِـۧمَ uses a dagger alef and a small high yeh; a reader types ابراهيم.
        val ibrahim = search("ابراهيم")
        assertEquals(52, ibrahim.totalVerses)
        assertTrue(ibrahim.locs().contains(2 to 124))

        // ٱلصِّرَٰطَ (no full alef) vs الصراط.
        val path = search("الصراط المستقيم")
        assertEquals(2, path.totalVerses)
        assertEquals(setOf(1 to 6, 37 to 118), path.locs())

        // The stored text is untouched: 1:2 still carries its dagger alef.
        val verse = SearchTestCorpus.index.verses.first { it.surah == 1 && it.ayah == 2 }
        assertTrue(verse.textUthmani.contains('\u0670'))
    }

    @Test
    fun strict_profile_preserves_orthographic_distinctions() {
        val strict = SearchOptions(profile = ArabicNormalizationProfile.STRICT)
        // Without marks, the query is not equal to any fully marked Uthmani token.
        assertEquals(0, search("الرحمن", options = strict).totalVerses)
        // With the exact Uthmani token (marks and all) it matches.
        val token = SearchTestCorpus.index.verses.first { it.surah == 1 && it.ayah == 1 }
            .textUthmani.split(" ")[2]
        val exact = search(token, options = strict)
        assertTrue(exact.totalVerses > 0)
    }

    @Test
    fun and_requires_both_terms() {
        val results = search("الله AND رحيم")
        assertEquals(41, results.totalVerses)
        for (hit in results.hits) {
            val tokens = SearchTokenizer.tokenize(normalized(hit.textUthmani)).map { it.text }
            assertTrue("missing الله in ${hit.surah}:${hit.ayah}", tokens.any { it == "الله" || it == "اللهم" })
            assertTrue("missing رحيم in ${hit.surah}:${hit.ayah}", tokens.any { it == "رحيم" })
        }
    }

    @Test
    fun not_excludes_every_verse_containing_the_expression() {
        val results = search("الله AND NOT كفر")
        assertEquals(1553, results.totalVerses)
        assertTrue(results.locs().contains(1 to 1))
        for (hit in results.hits) {
            val tokens = SearchTokenizer.tokenize(normalized(hit.textUthmani)).map { it.text }
            assertFalse("كفر leaked into ${hit.surah}:${hit.ayah}", tokens.any { it == "كفر" })
        }
    }

    @Test
    fun or_unions_both_sides() {
        val results = search("قل OR الرحمن", options = SearchOptions(limit = 2000))
        assertTrue(results.totalVerses > 45)
        val rahman = search("الرحمن").locs()
        val qul = search("قل", options = SearchOptions(limit = 2000)).locs()
        assertTrue(results.locs().containsAll(rahman))
        assertTrue(results.locs().containsAll(qul))
    }

    @Test
    fun proximity_finds_words_close_together() {
        // 1:1 is بسم الله الرحمن الرحيم: الله and الرحيم are two tokens apart.
        val results = search("الله NEAR/2 الرحيم")
        assertTrue(results.locs().contains(1 to 1))
        assertTrue(results.hits.all { it.bestKind == MatchKind.PROXIMITY })
        // Far-apart words do not match a tight proximity.
        val tight = search("الله NEAR/1 الرحيم")
        assertFalse(tight.locs().contains(1 to 1))
    }

    @Test
    fun surah_field_restricts_results() {
        val results = search("surah:2 AND إبراهيم")
        assertEquals(12, results.totalVerses)
        assertTrue(results.hits.all { it.surah == 2 })

        val named = search("surah:البقرة AND page:10")
        assertEquals(8, named.totalVerses)
        assertTrue(named.hits.all { it.surah == 2 && it.pageNumber == 10 })

        val page = search("surah:2 AND page:10")
        assertEquals(8, page.totalVerses)
        assertTrue(page.hits.all { it.surah == 2 && it.pageNumber == 10 })
    }

    @Test
    fun juz_field_and_terms_intersect() {
        val results = search("juz:3 AND رحمة")
        assertEquals(1, results.totalVerses)
        assertEquals(setOf(3 to 8), results.locs())
        assertEquals(3, results.hits.first().juz)
    }

    @Test
    fun field_only_query_lists_every_verse_of_a_surah() {
        val results = search("surah:114")
        assertEquals(6, results.totalVerses)
        assertTrue(results.hits.all { it.surah == 114 })
        assertEquals(MatchKind.FIELD, results.hits.first().bestKind)
    }

    @Test
    fun reference_resolves_to_one_verse() {
        val results = search("2:255")
        assertEquals(1, results.totalVerses)
        assertEquals(setOf(2 to 255), results.locs())
        assertEquals(QuranReference.Verse(2, 255), results.reference)
        assertEquals(MatchKind.REFERENCE, results.hits.first().bestKind)
        assertTrue(results.hits.first().pageNumber > 0)
    }

    @Test
    fun surah_name_scope_finds_a_surah_by_its_names() {
        val results = search(
            "بقره",
            options = SearchOptions(scope = SearchScope(arabic = false, surahNames = true)),
        )
        assertTrue(results.totalVerses >= 1)
        assertEquals(setOf(2 to 1), results.locs())
        assertEquals(MatchKind.SURAH_NAME, results.hits.first().bestKind)
    }

    @Test
    fun translation_scope_matches_the_translation_and_highlights_its_own_text() {
        val options = SearchOptions(
            scope = SearchScope(arabic = false, translations = setOf("fa.ansarian")),
        )
        val results = search("جهانیان", options = options)
        assertTrue(results.totalVerses >= 70)
        assertTrue(results.locs().contains(1 to 2))
        val hit = results.hits.first { it.surah == 1 && it.ayah == 2 }
        assertEquals(1, hit.translationMatches.size)
        val match = hit.translationMatches.first()
        assertTrue(match.ranges.isNotEmpty())
        assertTrue(match.ranges.any { range -> match.text.substring(range.start, range.end).contains("جهانیان") })
        assertTrue(hit.arabicRanges.isEmpty())
        assertEquals("ترجمه انصاریان", match.layerNameFa)
    }

    @Test
    fun combined_scope_can_match_arabic_and_translation_in_the_same_verse() {
        val options = SearchOptions(
            scope = SearchScope(arabic = true, translations = setOf("fa.ansarian")),
        )
        // ابراهيم appears in the Arabic of 2:124 and in Ansarian's translation of it.
        val results = search("ابراهيم", options = options)
        val hit = results.hits.first { it.surah == 2 && it.ayah == 124 }
        assertTrue(hit.matches.any { it.sourceKey == "arabic" })
        assertTrue(hit.matches.any { it.sourceKey == "fa.ansarian" })
    }

    @Test
    fun prefix_wildcard_matches_word_beginnings() {
        val results = search("الرحم*")
        assertEquals(57, results.totalVerses)
        assertTrue(results.locs().contains(1 to 1))
        assertEquals(MatchKind.PREFIX, results.hits.first { it.surah == 1 && it.ayah == 1 }.bestKind)
    }

    @Test
    fun fuzzy_matches_a_typo_and_is_labelled_as_fuzzy() {
        val results = search("الرحييم~1")
        assertEquals(34, results.totalVerses)
        assertTrue(results.locs().contains(1 to 1))
        assertEquals(MatchKind.FUZZY, results.hits.first { it.surah == 1 && it.ayah == 1 }.bestKind)
    }

    @Test
    fun fuzzy_option_applies_to_plain_terms() {
        val options = SearchOptions(fuzzy = FuzzyOptions(enabled = true, maxDistance = 1))
        val results = search("الرحييم", options = options)
        assertEquals(34, results.totalVerses)
    }

    @Test
    fun regex_matches_in_query_language_and_regex_mode() {
        val slash = search("/رحيم|غفور/")
        val raw = search("رحيم|غفور", mode = SearchMode.REGEX)
        assertTrue(slash.totalVerses > 34)
        assertEquals(slash.totalVerses, raw.totalVerses)
        assertTrue(slash.locs().contains(1 to 1))
        assertTrue(slash.hits.all { it.arabicRanges.isNotEmpty() })
    }

    @Test
    fun regex_anchors_work_on_normalized_text() {
        val results = search("/^بسم/")
        assertTrue(results.locs().contains(1 to 1))
        assertTrue(results.hits.all { it.bestKind == MatchKind.REGEX })
    }

    @Test
    fun highlight_ranges_land_on_the_original_uthmani_letters() {
        val results = search("الرحيم")
        val hit = results.hits.first { it.surah == 1 && it.ayah == 1 }
        val ranges = hit.arabicRanges
        assertTrue(ranges.isNotEmpty())
        for (range in ranges) {
            val original = hit.textUthmani.substring(range.start, range.end)
            assertEquals("الرحيم", normalized(original))
        }
        // The highlight is the last word only, not the whole verse.
        assertTrue(ranges.first().end <= hit.textUthmani.length)
        assertTrue(ranges.last().start > 0)
    }

    @Test
    fun repeated_word_in_one_verse_reports_multiple_occurrences() {
        val results = search("الله")
        assertEquals(1566, results.totalVerses)
        val repeated = results.hits.first { it.occurrences > 1 }
        assertTrue(repeated.occurrences >= 2)
        assertTrue(results.totalOccurrences > results.totalVerses)
    }

    @Test
    fun suggestions_appear_when_nothing_matches() {
        val results = search("الرحمي")
        assertEquals(0, results.totalVerses)
        assertTrue(results.suggestions.isNotEmpty())
        assertTrue(results.suggestions.any { it == "الرحيم" || it == "الرحمن" })
    }

    @Test
    fun sort_modes_order_results_transparently() {
        val quranOrder = search("الرحمن", options = SearchOptions(sort = SearchSort.QURAN_ORDER))
        assertEquals(quranOrder.hits.map { it.verseId }.sorted(), quranOrder.hits.map { it.verseId })

        val relevance = search("الرحمن", options = SearchOptions(sort = SearchSort.RELEVANCE))
        assertEquals(relevance.hits.map { it.score }.sortedDescending(), relevance.hits.map { it.score })

        val frequency = search("الله", options = SearchOptions(sort = SearchSort.FREQUENCY))
        assertEquals(
            frequency.hits.map { it.occurrences }.sortedDescending(),
            frequency.hits.map { it.occurrences },
        )
    }

    @Test
    fun totals_and_distribution_are_computed_before_the_result_cap() {
        val options = SearchOptions(limit = 5)
        val results = search("الرحمن", options = options)
        assertEquals(5, results.hits.size)
        assertTrue(results.truncated)
        assertEquals(45, results.totalVerses)
        assertEquals(45, results.distribution.sum())
        assertEquals(17, results.surahCount)
    }

    @Test
    fun empty_and_invalid_queries_are_safe() {
        assertEquals(0, search("").totalVerses)
        assertEquals(0, search("   ").totalVerses)
        // A term that normalizes to nothing is simply no match.
        assertEquals(0, search("*").totalVerses)
    }

    @Test
    fun cancellation_stops_a_search() {
        var threw = false
        try {
            engine.search("الله", SearchMode.SIMPLE, SearchOptions(), cancelled = { true })
        } catch (e: SearchCancelledException) {
            threw = true
        }
        assertTrue(threw)
    }

    @Test
    fun elapsed_time_is_reported() {
        val results = search("الرحمن")
        assertNotNull(results.elapsedMs)
        assertTrue(results.elapsedMs >= 0)
    }
}
