package ir.hawraa.quran.data.media

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import ir.hawraa.quran.domain.media.MediaContentType
import ir.hawraa.quran.domain.media.MediaEdition
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.builtins.ListSerializer

/**
 * The media catalogue with an in-process cache **and** a persisted offline copy.
 *
 * One fetch per process answers every guya lookup in a preset run, and the persisted copy answers
 * the downloads screen in airplane mode — which is exactly when a reader looks at what they hold.
 * This mirrors [ir.hawraa.quran.data.download.RecitationCatalogueRepository]; the two catalogues
 * are reference data fetched for the same reason and remembered for the same reason.
 *
 * A failure to reach the server is simply "no guya yet" — the preset player then speaks the text
 * aloud (TTS), which is the honest degraded behaviour, not an error.
 */
@Singleton
class MediaCatalogueRepository @Inject constructor(
    private val client: MediaCatalogueClient,
    private val dataStore: DataStore<Preferences>,
) {
    private val cacheKey = stringPreferencesKey("media_catalogue_v1")
    private val mutex = Mutex()
    private val refreshMutex = Mutex()

    @Volatile
    private var memory: List<MediaEdition>? = null

    /** Last time a refresh was attempted (success or not) — the cooldown's clock. */
    @Volatile
    private var lastRefreshAttemptMs: Long = 0L

    /** Cached catalogue, or an empty list when the app has never been online. */
    suspend fun cached(): List<MediaEdition> =
        memory ?: mutex.withLock { memory ?: read().also { memory = it } }

    /**
     * Cached catalogue, with one network retry when the cache is empty.
     *
     * The friend's-phone bug: a fresh install whose first look at the catalogue happened while the
     * server's catalogue was still empty cached nothing, and every later guya lookup answered "no
     * edition" — the app spoke TTS and never downloaded a translation, even after the server was
     * bootstrapped. `editionFor`/`editionByKey` now go through here, so an empty cache heals itself
     * on the next play tap instead of needing an app restart or a detour to Downloads.
     *
     * Cooldown keeps a genuinely unreachable server from adding a failed request to every spoken
     * cue; a successful refresh fills [memory] and the cooldown stops mattering.
     */
    suspend fun loaded(): List<MediaEdition> {
        val current = cached()
        if (current.isNotEmpty()) return current
        if (System.currentTimeMillis() - lastRefreshAttemptMs < REFRESH_COOLDOWN_MS) return current
        refresh()
        return cached()
    }

    /** Snapshot already in memory (non-suspending, for synchronous tap-frame checks). */
    fun currentCached(): List<MediaEdition> = memory.orEmpty()

    /** Fetches the catalogue and replaces the cache. Falls back to the cache on failure. */
    suspend fun refresh(): Result<List<MediaEdition>> = refreshMutex.withLock {
        lastRefreshAttemptMs = System.currentTimeMillis()
        val fetched = client.editions()
        val list = fetched.getOrNull()
        if (list != null && list.isNotEmpty()) {
            memory = list
            write(list)
            return@withLock fetched
        }
        val fallback = cached()
        if (fallback.isNotEmpty()) {
            Result.success(fallback)
        } else {
            Result.failure(fetched.exceptionOrNull() ?: IllegalStateException("empty catalogue"))
        }
    }

    /** Verified spoken translations and tafsirs — the download picker's only offering (AD17/AD37). */
    suspend fun verifiedMedia(): List<MediaEdition> = mediaForDownload(cached())

    /**
     * The verified media edition to use for a step asking for [contentType] + [textKey].
     *
     * A step that names a text only ever gets an edition of **that same text** — default-with-
     * matching-text, then any-with-matching-text; if none exists it gets `null` and the caller
     * speaks the bundled text aloud (TTS). Substituting another text's narration (e.g. the
     * content-type default) would sound the *wrong* translation, which is worse than no narration.
     * With no [textKey] the content type's default is used, then any verified of that type.
     */
    suspend fun editionFor(contentType: MediaContentType, textKey: String?): MediaEdition? =
        pickEdition(loaded(), contentType, textKey)

    /** Non-suspending variant using only what is already in [memory]. */
    fun cachedEditionFor(contentType: MediaContentType, textKey: String?): MediaEdition? =
        pickEdition(memory.orEmpty(), contentType, textKey)

    private fun pickEdition(
        editions: List<MediaEdition>,
        contentType: MediaContentType,
        textKey: String?,
    ): MediaEdition? {
        var fallback: MediaEdition? = null
        for (edition in editions) {
            if (edition.contentType != contentType || !edition.isVerified) continue
            if (textKey != null) {
                if (edition.textKey != textKey) continue
                if (edition.isDefault) return edition
                if (fallback == null) fallback = edition
            } else {
                if (edition.isDefault) return edition
                if (fallback == null) fallback = edition
            }
        }
        return fallback
    }

    /**
     * A verified edition pinned by a preset step (plan 03 D37). Only `verified` rows answer —
     * a step cannot pin its way into an unverified edition; the caller falls back to the
     * text-key selection, then to TTS.
     */
    suspend fun editionByKey(key: String): MediaEdition? =
        loaded().firstOrNull { it.key == key && it.isVerified }

    private companion object {
        /** How long an empty-cache lookup waits before retrying the catalogue fetch. */
        const val REFRESH_COOLDOWN_MS = 30_000L
    }

    private suspend fun read(): List<MediaEdition> {
        val raw = dataStore.data.first()[cacheKey] ?: return emptyList()
        return runCatching {
            MediaCodec.json
                .decodeFromString(ListSerializer(MediaEditionDto.serializer()), raw)
                .mapNotNull(MediaCodec::editionOf)
        }.getOrDefault(emptyList())
    }

    private suspend fun write(list: List<MediaEdition>) {
        val encoded = MediaCodec.json.encodeToString(
            ListSerializer(MediaEditionDto.serializer()),
            list.map(MediaCodec::dtoOf),
        )
        dataStore.edit { prefs -> prefs[cacheKey] = encoded }
    }
}

/**
 * The download picker's list: verified spoken translations and tafsirs, nothing else (AD17/AD37).
 *
 * Pure so the filter is testable without a client or a DataStore. Recitation is excluded because
 * tilāwa has its own tab and its own catalogue; unverified rows because a half-populated source
 * must never be offered as a download.
 */
internal fun mediaForDownload(editions: List<MediaEdition>): List<MediaEdition> =
    editions.filter {
        it.isVerified && (it.contentType == MediaContentType.TRANSLATION || it.contentType == MediaContentType.TAFSIR)
    }

/**
 * The selection policy, extracted pure so it is testable without a client or a coroutine.
 *
 * [verified] is already filtered to one content type and to verified rows; this only ranks them.
 *
 * A named text is an identity, not a hint: if the caller asked for `fa.khorramshahi` and only
 * `fa.ansarian` audio is verified, the answer is `null` (speak the Khorramshahi text) — never the
 * Ansarian narration. Only an unnamed request may fall back to the content type's default.
 */
internal fun chooseMediaEdition(
    verified: List<MediaEdition>,
    textKey: String?,
): MediaEdition? {
    if (verified.isEmpty()) return null
    if (textKey != null) {
        val matching = verified.filter { it.textKey == textKey }
        return matching.firstOrNull { it.isDefault } ?: matching.firstOrNull()
    }
    return verified.firstOrNull { it.isDefault } ?: verified.firstOrNull()
}
