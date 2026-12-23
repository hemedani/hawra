package ir.hawraa.quran.data.search

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import ir.hawraa.quran.domain.search.ArabicNormalizationProfile
import ir.hawraa.quran.domain.search.SearchMode
import ir.hawraa.quran.domain.search.SearchScope
import ir.hawraa.quran.domain.search.SearchSort
import java.util.UUID
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * One query the reader has run. Mode and profile travel with it so "search again" restores the
 * interpretation that produced the old result, not merely the text.
 */
@Serializable
data class RecentSearch(
    val query: String,
    val mode: String = SearchMode.SIMPLE.name,
    val profile: String = ArabicNormalizationProfile.DEFAULT.key,
)

/**
 * A named, re-runnable search: the query plus every option that shapes its result.
 *
 * Option keys are stored as the enums' own names/keys rather than ordinals, so reordering an enum
 * in a future build can never silently change what a saved search means.
 */
@Serializable
data class SavedSearch(
    val id: String,
    val name: String,
    val query: String,
    val mode: String = SearchMode.SIMPLE.name,
    val profile: String = ArabicNormalizationProfile.DEFAULT.key,
    val arabic: Boolean = true,
    val translations: List<String> = emptyList(),
    val surahNames: Boolean = false,
    val sort: String = SearchSort.RELEVANCE.name,
    val fuzzy: Boolean = false,
) {
    fun toScope(): SearchScope = SearchScope(
        arabic = arabic,
        translations = translations.toSet(),
        surahNames = surahNames,
    )

    fun modeOrDefault(): SearchMode =
        SearchMode.entries.firstOrNull { it.name == mode } ?: SearchMode.SIMPLE

    fun profileOrDefault(): ArabicNormalizationProfile =
        ArabicNormalizationProfile.fromKey(profile)

    fun sortOrDefault(): SearchSort =
        SearchSort.entries.firstOrNull { it.name == sort } ?: SearchSort.RELEVANCE
}

/**
 * Recent and saved searches in their own DataStore file (`hawraa_search`), plan 29.
 *
 * Kept apart from `hawraa_settings` so clearing search history is one file's worth of keys and
 * never touches reading preferences. The payload is JSON under two string keys; a corrupt or
 * older payload decodes to an empty list instead of crashing the search screen.
 */
@Singleton
class SearchHistoryStore @Inject constructor(
    @Named("search") private val dataStore: DataStore<Preferences>,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val recentKey = stringPreferencesKey("recent")
    private val savedKey = stringPreferencesKey("saved")

    val recent: Flow<List<RecentSearch>> = dataStore.data.map { prefs ->
        decodeRecent(prefs[recentKey])
    }

    val saved: Flow<List<SavedSearch>> = dataStore.data.map { prefs ->
        decodeSaved(prefs[savedKey])
    }

    /**
     * Records a completed search at the head of the recent list, de-duplicating the same query
     * under the same mode/profile so retyping does not fill the list with copies.
     */
    suspend fun record(
        query: String,
        mode: SearchMode,
        profile: ArabicNormalizationProfile,
    ) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        val entry = RecentSearch(trimmed, mode.name, profile.key)
        dataStore.edit { prefs ->
            val current = decodeRecent(prefs[recentKey])
            val next = buildList {
                add(entry)
                for (item in current) {
                    if (item.query != entry.query || item.mode != entry.mode || item.profile != entry.profile) {
                        add(item)
                    }
                }
            }.take(MAX_RECENT)
            prefs[recentKey] = json.encodeToString(ListSerializer(RecentSearch.serializer()), next)
        }
    }

    suspend fun removeRecent(query: String) {
        dataStore.edit { prefs ->
            val current = decodeRecent(prefs[recentKey])
            val next = current.filterNot { it.query == query }
            prefs[recentKey] = json.encodeToString(ListSerializer(RecentSearch.serializer()), next)
        }
    }

    suspend fun clearRecent() {
        dataStore.edit { prefs -> prefs.remove(recentKey) }
    }

    /** Saves (or replaces by name) a named search and returns the stored record. */
    suspend fun save(
        name: String,
        query: String,
        mode: SearchMode,
        profile: ArabicNormalizationProfile,
        scope: SearchScope,
        sort: SearchSort,
        fuzzy: Boolean,
    ): SavedSearch {
        val trimmedQuery = query.trim()
        val trimmedName = name.trim().ifEmpty { trimmedQuery }
        val entry = SavedSearch(
            id = UUID.randomUUID().toString(),
            name = trimmedName,
            query = trimmedQuery,
            mode = mode.name,
            profile = profile.key,
            arabic = scope.arabic,
            translations = scope.translations.sorted(),
            surahNames = scope.surahNames,
            sort = sort.name,
            fuzzy = fuzzy,
        )
        dataStore.edit { prefs ->
            val current = decodeSaved(prefs[savedKey])
            // Saving the same name again replaces the old entry instead of duplicating it.
            val next = buildList {
                add(entry)
                for (item in current) {
                    if (!item.name.equals(trimmedName, ignoreCase = true)) add(item)
                }
            }.take(MAX_SAVED)
            prefs[savedKey] = json.encodeToString(ListSerializer(SavedSearch.serializer()), next)
        }
        return entry
    }

    suspend fun deleteSaved(id: String) {
        dataStore.edit { prefs ->
            val current = decodeSaved(prefs[savedKey])
            val next = current.filterNot { it.id == id }
            prefs[savedKey] = json.encodeToString(ListSerializer(SavedSearch.serializer()), next)
        }
    }

    private fun decodeRecent(raw: String?): List<RecentSearch> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(RecentSearch.serializer()), raw)
        }.getOrDefault(emptyList()).filter { it.query.isNotBlank() }
    }

    private fun decodeSaved(raw: String?): List<SavedSearch> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(SavedSearch.serializer()), raw)
        }.getOrDefault(emptyList()).filter { it.query.isNotBlank() && it.id.isNotBlank() }
    }

    companion object {
        const val MAX_RECENT = 30
        const val MAX_SAVED = 50
    }
}
