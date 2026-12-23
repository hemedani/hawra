package ir.hawraa.quran

import android.app.Application
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.test.core.app.ApplicationProvider
import ir.hawraa.quran.data.quran.QuranContentRepository
import ir.hawraa.quran.data.search.SearchHistoryStore
import ir.hawraa.quran.data.search.SearchRepository
import ir.hawraa.quran.domain.search.ArabicNormalizationProfile
import ir.hawraa.quran.domain.search.SearchError
import ir.hawraa.quran.domain.search.SearchMode
import ir.hawraa.quran.domain.search.SearchOptions
import ir.hawraa.quran.domain.search.SearchParseException
import ir.hawraa.quran.domain.search.SearchScope
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The repository against the real bundled asset (plan 29): it builds the index from
 * [QuranContentRepository], caches it while the content object lives, runs the engine off the main
 * thread, maps cancellation to the coroutine's own signal and delegates history to the store.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class SearchRepositoryTest {

    private val context: Application
        get() = ApplicationProvider.getApplicationContext()

    private fun history(): SearchHistoryStore {
        val dataStore: DataStore<Preferences> = PreferenceDataStoreFactory.create(
            scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
        ) {
            File(context.cacheDir, "search-repo-${System.nanoTime()}.preferences_pb")
        }
        return SearchHistoryStore(dataStore)
    }

    private fun repository(history: SearchHistoryStore = history()): SearchRepository =
        SearchRepository(QuranContentRepository(context), history)

    @Test
    fun search_finds_real_verses_and_a_reference() = runBlocking {
        val repo = repository()
        val reference = repo.search("2:255")
        assertEquals(1, reference.totalVerses)
        assertEquals(255, reference.hits.single().ayah)
        assertEquals(2, reference.hits.single().surah)

        val mercy = repo.search("الرحمن")
        assertEquals(45, mercy.totalVerses)
        assertEquals(17, mercy.surahCount)
    }

    @Test
    fun bundled_translation_layers_are_offered() = runBlocking {
        val repo = repository()
        val keys = repo.layers().map { it.key }
        assertTrue("fa.ansarian" in keys)
        assertTrue("fa.maleki" in keys)
    }

    @Test
    fun translation_scope_returns_layer_matches() = runBlocking {
        val repo = repository()
        val results = repo.search(
            rawQuery = "جهانیان",
            mode = SearchMode.SIMPLE,
            options = SearchOptions(scope = SearchScope(arabic = false, translations = setOf("fa.ansarian"))),
        )
        assertTrue(results.totalVerses >= 70)
        val hit = results.hits.first()
        assertTrue(hit.arabicRanges.isEmpty())
        val match = hit.translationMatches.single()
        assertEquals("fa.ansarian", match.sourceKey)
        assertTrue(match.ranges.isNotEmpty())
    }

    @Test
    fun index_is_cached_for_the_same_content() = runBlocking {
        val repo = repository()
        val first = repo.index()
        val second = repo.index()
        assertSame(first, second)
    }

    @Test
    fun invalid_regex_is_a_typed_error() {
        val repo = repository()
        val error = assertThrows(SearchParseException::class.java) {
            runBlocking { repo.search("(a", mode = SearchMode.REGEX) }
        }
        assertEquals(SearchError.INVALID_REGEX, error.error)
    }

    @Test
    fun cancelled_call_throws_cancellation(): Unit = runBlocking {
        val repo = repository()
        val deferred = async(start = CoroutineStart.LAZY) { repo.search("الله") }
        deferred.cancel()
        assertThrows(CancellationException::class.java) {
            runBlocking { deferred.await() }
        }
    }

    @Test
    fun history_operations_delegate_to_the_store() = runBlocking {
        val repo = repository()
        repo.recordSearch("الرحيم", SearchMode.SIMPLE, ArabicNormalizationProfile.ORTHOGRAPHIC)
        assertEquals("الرحيم", repo.recent.first().single().query)

        repo.saveSearch(
            name = "Mercy",
            query = "الرحيم",
            mode = SearchMode.SIMPLE,
            profile = ArabicNormalizationProfile.DEFAULT,
            scope = SearchScope.ARABIC,
            sort = ir.hawraa.quran.domain.search.SearchSort.RELEVANCE,
            fuzzy = false,
        )
        val saved = repo.saved.first().single()
        assertEquals("Mercy", saved.name)
        repo.deleteSaved(saved.id)
        assertTrue(repo.saved.first().isEmpty())
    }
}
