package ir.hawraa.quran.data.download

import ir.hawraa.quran.core.AudioNotice
import ir.hawraa.quran.core.AudioNotices
import ir.hawraa.quran.core.AudioTrace
import ir.hawraa.quran.di.ApplicationScope
import ir.hawraa.quran.domain.download.DownloadScope
import ir.hawraa.quran.domain.download.EditionGranularity
import ir.hawraa.quran.domain.download.MediaAudioProvisioner
import ir.hawraa.quran.domain.media.MediaContentType
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The production [MediaAudioProvisioner]: disk first, else queue the verse and wait for it to land.
 *
 * The policy mirrors [AutoCacheVerseProvisioner] for recitation, so a spoken layer and a recited
 * verse get the same "download once, then play from disk" behaviour they were promised:
 *
 *  1. **On disk already** → return the path. No network, no wait. This is every play after the first.
 *  2. **No verified ayah-granular edition** → `null` immediately. Whole-surah/juz narration cannot
 *     start at verse N, and a text with no verified guya must fall back to TTS, not to another text.
 *  3. **Not yet fetched** → [MediaAutoCache.ensure] the single-verse scope (which schedules the
 *     worker) and wait for the playback index to report the verse, inside the caller's budget.
 *
 * That last point is what the reader feels as "every translation takes ages": the budget used to be
 * a fixed four seconds to queue plus six to fetch, and it was paid on **every** spoken cue, whether
 * the backend was answering or not. A budget the caller chooses turns a dead backend from ten
 * seconds of silence into a stream that starts immediately.
 *
 * The queue write runs on the application scope for the same reason as its recitation sibling: a
 * caller that gives up waiting must not cancel the download it was waiting for.
 *
 * A media row stores the edition key as both its `editionKey` and its `reciterKey`, and its style is
 * blank (media editions are not in the recitation catalogue), which is why the lookup uses the media
 * key with a blank style.
 */
@Singleton
class AutoCacheMediaProvisioner @Inject constructor(
    private val mediaAutoCache: MediaAutoCache,
    private val downloads: DownloadManager,
    private val notices: AudioNotices,
    @ApplicationScope private val scope: CoroutineScope,
) : MediaAudioProvisioner {

    override suspend fun provision(
        contentType: MediaContentType,
        textKey: String?,
        editionKey: String?,
        surah: Int,
        ayah: Int,
        budgetMs: Long,
    ): String? {
        if (!editionKey.isNullOrBlank()) {
            downloads.current().find(editionKey, "", surah, ayah)?.let { return it }
        }
        val edition = mediaAutoCache.resolveEdition(contentType, textKey, editionKey) ?: return null
        if (edition.granularity != EditionGranularity.AYAH) return null

        downloads.current().find(edition.key, "", surah, ayah)?.let { return it }

        if (budgetMs <= 0L) {
            scope.launch { provide(contentType, textKey, editionKey, surah, ayah) }
            return null
        }

        // Work on the application scope, wait on the caller's clock — the same split as recitation,
        // and for the same reason: a cue that stops waiting must not stop the download.
        val result = CompletableDeferred<String?>()
        scope.launch { result.complete(provide(contentType, textKey, editionKey, surah, ayah)) }

        val path = withTimeoutOrNull(budgetMs) { result.await() }
        AudioTrace.event(
            "media ${edition.key} $surah:$ayah -> " +
                (path?.let { "file" } ?: "stream") + " (budget ${budgetMs}ms)",
        )
        // Same honesty rule as the recitation provisioner: a spoken verse that could not be kept is
        // worth one line to the reader, because it is the reason this translation is slow again.
        if (path == null && downloads.hasFailed(edition.key, DownloadScope.Ayah(surah, ayah).scopeKey)) {
            AudioTrace.problem("could not save media ${edition.key} $surah:$ayah")
            notices.post(AudioNotice.AUDIO_NOT_SAVED)
        }
        return path
    }

    /** Queues one spoken verse and waits for it to land, off the caller's clock. */
    private suspend fun provide(
        contentType: MediaContentType,
        textKey: String?,
        editionKey: String?,
        surah: Int,
        ayah: Int,
    ): String? {
        val edition = mediaAutoCache.resolveEdition(contentType, textKey, editionKey) ?: return null
        if (edition.granularity != EditionGranularity.AYAH) return null

        when (
            mediaAutoCache.ensure(
                contentType, textKey, editionKey, DownloadScope.Ayah(surah, ayah), retry = true,
            )
        ) {
            is AutoCacheOutcome.NoEdition, is AutoCacheOutcome.Failed -> return null
            AutoCacheOutcome.NothingToDo, is AutoCacheOutcome.Queued -> Unit
        }

        val index = withTimeoutOrNull(SETTLE_MS) {
            downloads.index.first { it.find(edition.key, "", surah, ayah) != null }
        } ?: return null
        return index.find(edition.key, "", surah, ayah)
    }

    private companion object {
        /** See `AutoCacheVerseProvisioner.SETTLE_MS`: a leak guard, not a deadline. */
        const val SETTLE_MS = 120_000L
    }
}
