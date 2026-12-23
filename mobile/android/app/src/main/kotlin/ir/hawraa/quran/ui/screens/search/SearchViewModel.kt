package ir.hawraa.quran.ui.screens.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import ir.hawraa.quran.data.search.RecentSearch
import ir.hawraa.quran.data.search.SavedSearch
import ir.hawraa.quran.data.search.SearchRepository
import ir.hawraa.quran.domain.search.ArabicNormalizationProfile
import ir.hawraa.quran.domain.search.FuzzyOptions
import ir.hawraa.quran.domain.search.SearchCancelledException
import ir.hawraa.quran.domain.search.SearchError
import ir.hawraa.quran.domain.search.SearchLayer
import ir.hawraa.quran.domain.search.SearchMode
import ir.hawraa.quran.domain.search.SearchOptions
import ir.hawraa.quran.domain.search.SearchParseException
import ir.hawraa.quran.domain.search.SearchResults
import ir.hawraa.quran.domain.search.SearchScope
import ir.hawraa.quran.domain.search.SearchSort
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SearchStatus { IDLE, SEARCHING, RESULTS, ERROR, CANCELLED }

/** Everything the search screen draws. Immutable so the body can be screenshot-tested statelessly. */
data class SearchUiState(
    val query: String = "",
    val mode: SearchMode = SearchMode.SIMPLE,
    val profile: ArabicNormalizationProfile = ArabicNormalizationProfile.DEFAULT,
    val scope: SearchScope = SearchScope.ARABIC,
    val sort: SearchSort = SearchSort.RELEVANCE,
    val fuzzy: FuzzyOptions = FuzzyOptions(),
    val status: SearchStatus = SearchStatus.IDLE,
    val results: SearchResults? = null,
    val error: SearchParseException? = null,
    val layers: List<SearchLayer> = emptyList(),
    val recent: List<RecentSearch> = emptyList(),
    val saved: List<SavedSearch> = emptyList(),
    val indexReady: Boolean = false,
) {
    val options: SearchOptions get() = SearchOptions(profile, scope, sort, fuzzy)
}

/**
 * Search screen state (plan 29).
 *
 * Queries run debounced while typing and immediately on submit or option change. Every new query
 * cancels the previous job, which stops the engine at its next document check; a superseded result
 * can therefore never overwrite a newer query's state (the snapshot guard in [scheduleSearch]).
 * History is recorded only on deliberate searches — submit, a tapped example/history/saved entry,
 * or opening a result — never on every keystroke.
 */
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val repository: SearchRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()

    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            repository.recent.collect { list -> _state.update { it.copy(recent = list) } }
        }
        viewModelScope.launch {
            repository.saved.collect { list -> _state.update { it.copy(saved = list) } }
        }
        viewModelScope.launch {
            try {
                val layers = repository.layers()
                val available = layers.map { it.key }.toSet()
                _state.update { current ->
                    current.copy(
                        layers = layers,
                        indexReady = true,
                        scope = current.scope.copy(
                            translations = current.scope.translations.filterTo(LinkedHashSet()) { it in available },
                        ),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update { it.copy(indexReady = true) }
            }
        }
    }

    fun onQueryChange(value: String) {
        _state.update { it.copy(query = value) }
        scheduleSearch(delayMs = DEBOUNCE_MS, record = false)
    }

    /** IME search / submit: runs at once and records the query in recent history. */
    fun onSearchNow() {
        scheduleSearch(delayMs = 0, record = true)
    }

    fun clearQuery() {
        searchJob?.cancel()
        _state.update {
            it.copy(query = "", status = SearchStatus.IDLE, results = null, error = null)
        }
    }

    fun onModeChange(mode: SearchMode) {
        _state.update { it.copy(mode = mode) }
        scheduleSearch(delayMs = 0, record = false)
    }

    fun onProfileChange(profile: ArabicNormalizationProfile) {
        _state.update { it.copy(profile = profile) }
        scheduleSearch(delayMs = 0, record = false)
    }

    fun onSortChange(sort: SearchSort) {
        _state.update { it.copy(sort = sort) }
        scheduleSearch(delayMs = 0, record = false)
    }

    fun onToggleFuzzy() {
        _state.update { current ->
            current.copy(fuzzy = current.fuzzy.copy(enabled = !current.fuzzy.enabled))
        }
        scheduleSearch(delayMs = 0, record = false)
    }

    fun onToggleArabic() = updateScope { scope ->
        scope.copy(arabic = !scope.arabic)
    }

    fun onToggleTranslation(key: String) = updateScope { scope ->
        val next = scope.translations.toMutableSet()
        if (!next.add(key)) next.remove(key)
        scope.copy(translations = next)
    }

    fun onToggleSurahNames() = updateScope { scope ->
        scope.copy(surahNames = !scope.surahNames)
    }

    private fun updateScope(transform: (SearchScope) -> SearchScope) {
        _state.update { current ->
            val next = transform(current.scope)
            // A scope with nothing selected cannot search; refuse the toggle that empties it.
            if (next.isEmpty) current else current.copy(scope = next)
        }
        scheduleSearch(delayMs = 0, record = false)
    }

    /** A tapped example, suggestion or recent entry. */
    fun applyQuery(
        query: String,
        mode: SearchMode? = null,
        profile: ArabicNormalizationProfile? = null,
    ) {
        _state.update {
            it.copy(
                query = query,
                mode = mode ?: it.mode,
                profile = profile ?: it.profile,
            )
        }
        scheduleSearch(delayMs = 0, record = true)
    }

    fun applySaved(saved: SavedSearch) {
        val scope = saved.toScope().let { if (it.isEmpty) SearchScope.ARABIC else it }
        _state.update {
            it.copy(
                query = saved.query,
                mode = saved.modeOrDefault(),
                profile = saved.profileOrDefault(),
                scope = scope,
                sort = saved.sortOrDefault(),
                fuzzy = FuzzyOptions(enabled = saved.fuzzy),
            )
        }
        scheduleSearch(delayMs = 0, record = true)
    }

    fun removeRecent(query: String) {
        viewModelScope.launch { repository.removeRecent(query) }
    }

    fun clearRecent() {
        viewModelScope.launch { repository.clearRecent() }
    }

    fun saveCurrent(name: String) {
        val current = _state.value
        if (current.query.isBlank()) return
        viewModelScope.launch {
            repository.saveSearch(
                name = name,
                query = current.query,
                mode = current.mode,
                profile = current.profile,
                scope = current.scope,
                sort = current.sort,
                fuzzy = current.fuzzy.enabled,
            )
        }
    }

    fun deleteSaved(id: String) {
        viewModelScope.launch { repository.deleteSaved(id) }
    }

    /** Called when a result is opened, so a query that led somewhere is remembered. */
    fun recordCurrent() {
        val current = _state.value
        if (current.query.isBlank()) return
        viewModelScope.launch {
            repository.recordSearch(current.query, current.mode, current.profile)
        }
    }

    private fun scheduleSearch(delayMs: Long, record: Boolean) {
        searchJob?.cancel()
        val snapshot = _state.value
        val query = snapshot.query.trim()
        if (query.isEmpty()) {
            _state.update { it.copy(status = SearchStatus.IDLE, results = null, error = null) }
            return
        }
        searchJob = viewModelScope.launch {
            if (delayMs > 0) delay(delayMs)
            _state.update { it.copy(status = SearchStatus.SEARCHING, error = null) }
            try {
                val results = repository.search(snapshot.query, snapshot.mode, snapshot.options)
                var applied = false
                _state.update { current ->
                    if (!sameRequest(current, snapshot, query)) {
                        current
                    } else {
                        applied = true
                        current.copy(status = SearchStatus.RESULTS, results = results, error = null)
                    }
                }
                if (record && applied) {
                    repository.recordSearch(snapshot.query, snapshot.mode, snapshot.profile)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: SearchParseException) {
                _state.update { current ->
                    if (!sameRequest(current, snapshot, query)) {
                        current
                    } else {
                        current.copy(status = SearchStatus.ERROR, results = null, error = e)
                    }
                }
            } catch (_: SearchCancelledException) {
                _state.update { current ->
                    if (!sameRequest(current, snapshot, query)) {
                        current
                    } else {
                        current.copy(status = SearchStatus.CANCELLED, results = null)
                    }
                }
            }
        }
    }

    private fun sameRequest(current: SearchUiState, snapshot: SearchUiState, query: String): Boolean =
        current.query.trim() == query &&
            current.mode == snapshot.mode &&
            current.profile == snapshot.profile &&
            current.scope == snapshot.scope &&
            current.sort == snapshot.sort &&
            current.fuzzy == snapshot.fuzzy

    private companion object {
        const val DEBOUNCE_MS = 240L
    }
}

/** Localized copy for a typed query error; the engine never builds sentences. */
fun SearchParseException.messageRes(): Int = when (error) {
    SearchError.EMPTY_GROUP -> ir.hawraa.quran.R.string.search_error_empty_group
    SearchError.UNTERMINATED_QUOTE -> ir.hawraa.quran.R.string.search_error_unterminated_quote
    SearchError.UNTERMINATED_REGEX -> ir.hawraa.quran.R.string.search_error_unterminated_regex
    SearchError.EMPTY_PHRASE -> ir.hawraa.quran.R.string.search_error_empty_phrase
    SearchError.EMPTY_REGEX -> ir.hawraa.quran.R.string.search_error_empty_regex
    SearchError.UNBALANCED_PAREN -> ir.hawraa.quran.R.string.search_error_unbalanced_paren
    SearchError.UNEXPECTED_TOKEN -> ir.hawraa.quran.R.string.search_error_unexpected_token
    SearchError.MISSING_OPERAND -> ir.hawraa.quran.R.string.search_error_missing_operand
    SearchError.MISSING_FIELD_VALUE -> ir.hawraa.quran.R.string.search_error_missing_field_value
    SearchError.UNKNOWN_FIELD -> ir.hawraa.quran.R.string.search_error_unknown_field
    SearchError.INVALID_FIELD_VALUE -> ir.hawraa.quran.R.string.search_error_invalid_field_value
    SearchError.INVALID_NEAR -> ir.hawraa.quran.R.string.search_error_invalid_near
    SearchError.INVALID_FUZZY -> ir.hawraa.quran.R.string.search_error_invalid_fuzzy
    SearchError.INVALID_REGEX -> ir.hawraa.quran.R.string.search_error_invalid_regex
    SearchError.REGEX_TOO_LONG -> ir.hawraa.quran.R.string.search_error_regex_too_long
    SearchError.REGEX_TIMEOUT -> ir.hawraa.quran.R.string.search_error_regex_timeout
    SearchError.QUERY_TOO_LONG -> ir.hawraa.quran.R.string.search_error_query_too_long
    SearchError.EMPTY_QUERY -> ir.hawraa.quran.R.string.search_error_empty_query
}
