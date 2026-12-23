package ir.hawraa.quran

import android.app.Application
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.core.app.ApplicationProvider
import ir.hawraa.quran.data.search.SearchHistoryStore
import ir.hawraa.quran.domain.search.ArabicNormalizationProfile
import ir.hawraa.quran.domain.search.SearchMode
import ir.hawraa.quran.domain.search.SearchScope
import ir.hawraa.quran.domain.search.SearchSort
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Recent and saved searches round-trip through their own DataStore file (plan 29). */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class SearchHistoryStoreTest {

    private fun dataStore(): DataStore<Preferences> {
        val context = ApplicationProvider.getApplicationContext<Application>()
        return PreferenceDataStoreFactory.create(
            scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
        ) {
            File(context.cacheDir, "search-${System.nanoTime()}.preferences_pb")
        }
    }

    private fun store(dataStore: DataStore<Preferences> = dataStore()): SearchHistoryStore =
        SearchHistoryStore(dataStore)

    @Test
    fun recent_dedupes_and_lists_newest_first() = runBlocking {
        val store = store()
        store.record("الرحمن", SearchMode.SIMPLE, ArabicNormalizationProfile.ORTHOGRAPHIC)
        store.record("2:255", SearchMode.SIMPLE, ArabicNormalizationProfile.ORTHOGRAPHIC)
        store.record("الرحمن", SearchMode.SIMPLE, ArabicNormalizationProfile.ORTHOGRAPHIC)

        val recent = store.recent.first()
        assertEquals(listOf("الرحمن", "2:255"), recent.map { it.query })
        assertEquals(SearchMode.SIMPLE.name, recent.first().mode)
        assertEquals(ArabicNormalizationProfile.ORTHOGRAPHIC.key, recent.first().profile)
    }

    @Test
    fun same_query_in_a_different_mode_is_a_different_entry() = runBlocking {
        val store = store()
        store.record("الرحمن", SearchMode.SIMPLE, ArabicNormalizationProfile.ORTHOGRAPHIC)
        store.record("الرحمن", SearchMode.PHRASE, ArabicNormalizationProfile.ORTHOGRAPHIC)
        val recent = store.recent.first()
        assertEquals(2, recent.size)
        assertEquals(SearchMode.PHRASE.name, recent.first().mode)
    }

    @Test
    fun recent_is_capped_and_ignores_blank_queries() = runBlocking {
        val store = store()
        store.record("   ", SearchMode.SIMPLE, ArabicNormalizationProfile.ORTHOGRAPHIC)
        assertTrue(store.recent.first().isEmpty())
        for (i in 1..SearchHistoryStore.MAX_RECENT + 5) {
            store.record("q$i", SearchMode.SIMPLE, ArabicNormalizationProfile.ORTHOGRAPHIC)
        }
        val recent = store.recent.first()
        assertEquals(SearchHistoryStore.MAX_RECENT, recent.size)
        assertEquals("q${SearchHistoryStore.MAX_RECENT + 5}", recent.first().query)
    }

    @Test
    fun recent_remove_and_clear() = runBlocking {
        val store = store()
        store.record("a", SearchMode.SIMPLE, ArabicNormalizationProfile.ORTHOGRAPHIC)
        store.record("b", SearchMode.SIMPLE, ArabicNormalizationProfile.ORTHOGRAPHIC)
        store.removeRecent("a")
        assertEquals(listOf("b"), store.recent.first().map { it.query })
        store.clearRecent()
        assertTrue(store.recent.first().isEmpty())
    }

    @Test
    fun saved_search_round_trips_every_option() = runBlocking {
        val store = store()
        val saved = store.save(
            name = "رحیم در بقره",
            query = "رحمة",
            mode = SearchMode.ADVANCED,
            profile = ArabicNormalizationProfile.EXTENDED,
            scope = SearchScope(arabic = true, translations = setOf("fa.ansarian"), surahNames = true),
            sort = SearchSort.FREQUENCY,
            fuzzy = true,
        )
        val list = store.saved.first()
        assertEquals(1, list.size)
        val loaded = list.first()
        assertEquals(saved.id, loaded.id)
        assertEquals("رحیم در بقره", loaded.name)
        assertEquals("رحمة", loaded.query)
        assertEquals(SearchMode.ADVANCED, loaded.modeOrDefault())
        assertEquals(ArabicNormalizationProfile.EXTENDED, loaded.profileOrDefault())
        assertEquals(SearchSort.FREQUENCY, loaded.sortOrDefault())
        assertEquals(
            SearchScope(arabic = true, translations = setOf("fa.ansarian"), surahNames = true),
            loaded.toScope(),
        )
        assertTrue(loaded.fuzzy)
    }

    @Test
    fun saving_the_same_name_replaces_instead_of_duplicating() = runBlocking {
        val store = store()
        store.save("Mercy", "رحمة", SearchMode.SIMPLE, ArabicNormalizationProfile.DEFAULT, SearchScope.ARABIC, SearchSort.RELEVANCE, false)
        store.save("mercy", "الرحيم", SearchMode.SIMPLE, ArabicNormalizationProfile.DEFAULT, SearchScope.ARABIC, SearchSort.RELEVANCE, false)
        val list = store.saved.first()
        assertEquals(1, list.size)
        assertEquals("الرحيم", list.first().query)
    }

    @Test
    fun blank_name_falls_back_to_the_query_and_delete_removes_it() = runBlocking {
        val store = store()
        val saved = store.save("  ", "2:255", SearchMode.SIMPLE, ArabicNormalizationProfile.DEFAULT, SearchScope.ARABIC, SearchSort.RELEVANCE, false)
        assertEquals("2:255", saved.name)
        store.deleteSaved(saved.id)
        assertTrue(store.saved.first().isEmpty())
    }

    @Test
    fun corrupt_payload_decodes_to_empty_instead_of_crashing() = runBlocking {
        val dataStore = dataStore()
        dataStore.edit { prefs ->
            prefs[stringPreferencesKey("recent")] = "not-json"
            prefs[stringPreferencesKey("saved")] = "{broken"
        }
        val store = store(dataStore)
        assertTrue(store.recent.first().isEmpty())
        assertTrue(store.saved.first().isEmpty())
    }
}
