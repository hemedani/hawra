package ir.hawraa.quran.data.search

import ir.hawraa.quran.data.quran.QuranContentRepository
import ir.hawraa.quran.domain.search.ArabicNormalizationProfile
import ir.hawraa.quran.domain.search.SearchEngine
import ir.hawraa.quran.domain.search.SearchIndex
import ir.hawraa.quran.domain.search.SearchLayer
import ir.hawraa.quran.domain.search.SearchMode
import ir.hawraa.quran.domain.search.SearchOptions
import ir.hawraa.quran.domain.search.SearchResults
import ir.hawraa.quran.domain.search.SearchScope
import ir.hawraa.quran.domain.search.SearchSort
import ir.hawraa.quran.domain.search.SearchCancelledException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * The single owner of the search index and search history (plan 29).
 *
 * The index is built lazily on a background dispatcher from [QuranContentRepository]'s merged view
 * and cached for as long as that content object lives. Installing or removing a text pack makes the
 * content repository hand out a new merged view; the reference check below then rebuilds the index
 * on the next search, so an installed translation joins search without any explicit invalidation
 * call from the pack flow.
 *
 * Searches run on [Dispatchers.Default] with the caller's job as the cancellation signal: every
 * document loop in the engine checks it, so a new keystroke stops the previous search promptly.
 */
@Singleton
class SearchRepository @Inject constructor(
    private val contentRepository: QuranContentRepository,
    private val historyStore: SearchHistoryStore,
) {

    private val indexMutex = Mutex()

    @Volatile
    private var index: SearchIndex? = null

    val recent: Flow<List<RecentSearch>> get() = historyStore.recent
    val saved: Flow<List<SavedSearch>> get() = historyStore.saved

    /** The current index, building it off the main thread on first use or after content changes. */
    suspend fun index(): SearchIndex {
        val content = contentRepository.content()
        val cached = index
        if (cached != null && cached.content === content) return cached
        return indexMutex.withLock {
            val again = index
            if (again != null && again.content === content) return@withLock again
            withContext(Dispatchers.Default) {
                SearchIndex(content).also { index = it }
            }
        }
    }

    /** Builds the index ahead of the first query (called when the search screen opens). */
    suspend fun warmUp() {
        index()
    }

    /**
     * Runs one search off the main thread. Throws
     * [ir.hawraa.quran.domain.search.SearchParseException] for a typed query error and
     * [CancellationException] when the calling coroutine is cancelled mid-search.
     */
    suspend fun search(
        rawQuery: String,
        mode: SearchMode = SearchMode.SIMPLE,
        options: SearchOptions = SearchOptions(),
    ): SearchResults {
        val built = index()
        val caller = currentCoroutineContext()
        caller.ensureActive()
        return withContext(Dispatchers.Default) {
            try {
                SearchEngine(built).search(rawQuery, mode, options) { !caller.isActive }
            } catch (e: SearchCancelledException) {
                throw CancellationException("search cancelled", e)
            }
        }
    }

    /** Translation layers currently available to the scope selector (bundled + installed packs). */
    suspend fun layers(): List<SearchLayer> = index().translationLayers

    suspend fun recordSearch(query: String, mode: SearchMode, profile: ArabicNormalizationProfile) {
        historyStore.record(query, mode, profile)
    }

    suspend fun removeRecent(query: String) = historyStore.removeRecent(query)

    suspend fun clearRecent() = historyStore.clearRecent()

    suspend fun saveSearch(
        name: String,
        query: String,
        mode: SearchMode,
        profile: ArabicNormalizationProfile,
        scope: SearchScope,
        sort: SearchSort,
        fuzzy: Boolean,
    ): SavedSearch = historyStore.save(name, query, mode, profile, scope, sort, fuzzy)

    suspend fun deleteSaved(id: String) = historyStore.deleteSaved(id)
}
