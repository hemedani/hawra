package ir.hawraa.quran.data.download

import ir.hawraa.quran.data.media.MediaCatalogueRepository
import ir.hawraa.quran.domain.download.DownloadScope
import ir.hawraa.quran.domain.media.MediaContentType
import ir.hawraa.quran.domain.media.MediaEdition
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The spoken-translation half of "keep what you are listening to" (plan 10 MD7, closing D27c).
 *
 * [AudioAutoCache] does this for recitation; this does it for **guya** — the narrated translation or
 * tafsir a preset step reads aloud. When a run reaches a spoken verse, its narration is queued for
 * download so the next time it plays from disk ([ir.hawraa.quran.data.media.MediaGuyaAudioSource]
 * already prefers a local file).
 *
 * The same guarantees as [AudioAutoCache], for the same reasons: it **never throws** (it returns an
 * [AutoCacheOutcome]), it **dedupes** per `editionKey|scopeKey` for the process so re-pressing play
 * is not a new round trip, and it is **never required for playback** — the player streams whether or
 * not the cache succeeds. A media edition is its own "reciter" in the downloads table
 * (`reciterKey = media.key`), so [DownloadManager.requestMedia] is the right write.
 */
@Singleton
class MediaAutoCache @Inject constructor(
    private val manager: DownloadManager,
    private val media: MediaCatalogueRepository,
) {
    private val mutex = Mutex()

    /** `editionKey|scopeKey` pairs already requested since launch. */
    private val ensured = mutableSetOf<String>()

    /**
     * Queues [scope] for the verified guya edition that narrates [textKey] (or the step's pinned
     * [editionKey]). `NoEdition` when the catalogue has no verified, ayah-granular narration — then
     * there is nothing to cache and the step falls back to TTS, as before.
     *
     * [retry] has the same meaning as on [AudioAutoCache.ensure]: a caller that is *waiting* for the
     * file ([AutoCacheMediaProvisioner]) must be allowed to re-queue a fetch that failed, or the
     * spoken layer streams on every run forever.
     */
    suspend fun ensure(
        contentType: MediaContentType,
        textKey: String?,
        editionKey: String?,
        scope: DownloadScope,
        retry: Boolean = false,
    ): AutoCacheOutcome {
        val edition = resolveEdition(contentType, textKey, editionKey) ?: return AutoCacheOutcome.NoEdition

        val token = "${edition.key}|${scope.scopeKey}"
        val firstAsk = mutex.withLock { ensured.add(token) }
        // Same rule as [AudioAutoCache]: a scope with a failed file is a retry, not a repeat. Without
        // this, one dropped connection during a spoken verse means that verse streams on every run
        // for the rest of the process — the reader's "translations are always slow" complaint.
        if (!firstAsk && !retry && !manager.hasFailed(edition.key, scope.scopeKey)) {
            return AutoCacheOutcome.NothingToDo
        }

        return manager.requestMedia(edition, scope).fold(
            onSuccess = { request ->
                if (request.queued == 0) AutoCacheOutcome.NothingToDo else AutoCacheOutcome.Queued(request.queued)
            },
            onFailure = { error ->
                mutex.withLock { ensured.remove(token) }
                AutoCacheOutcome.Failed(error.message)
            },
        )
    }

    /**
     * The verified edition a step means: its pinned key when it has one, else the verified edition
     * for [textKey] (or the content-type default when [textKey] is null). Shared with the playback
     * provisioner so the file it waits for is the one [ensure] actually queues.
     */
    suspend fun resolveEdition(
        contentType: MediaContentType,
        textKey: String?,
        editionKey: String?,
    ): MediaEdition? =
        editionKey?.ifBlank { null }
            ?.let { media.editionByKey(it) }
            ?: media.editionFor(contentType, textKey)
}
