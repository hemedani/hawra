package ir.hawraa.quran.data.download

import ir.hawraa.quran.core.AudioNotice
import ir.hawraa.quran.core.AudioNotices
import ir.hawraa.quran.core.AudioTrace
import ir.hawraa.quran.di.ApplicationScope
import ir.hawraa.quran.domain.download.DownloadScope
import ir.hawraa.quran.domain.download.EditionGranularity
import ir.hawraa.quran.domain.download.VerseAudioProvisioner
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The production [VerseAudioProvisioner]: disk first, else queue the verse and wait for it to land.
 *
 * The policy is deliberately ordered so the common cases cost nothing and the failure cases cost
 * one stream:
 *
 *  1. **On disk already** → return the path. No network, no wait. This is every verse after the
 *     first play, and it is what makes a replay instant.
 *  2. **No downloadable per-ayah edition** → `null` immediately. A surah- or juz-granularity
 *     edition has no file that starts at this verse, so waiting would be waiting for a file that
 *     will never be written; streaming (or, for a juz voice in a per-ayah preset, the caller's own
 *     fallback) is the honest answer.
 *  3. **Not yet fetched** → [AudioAutoCache.ensure] the single-verse scope (which schedules the
 *     worker) and wait for the playback index to report the verse, **bounded by the caller's
 *     budget**.
 *
 * ## One budget, covering the request *and* the file
 *
 * The old shape had two constants — four seconds to queue, six to fetch — so a dead backend cost
 * ten seconds of silence *per verse* before playback was even allowed to start. Ten seconds is not
 * a wait, it is a bug report. [provision] now takes the caller's budget and spends it across both
 * steps, so the worst case is one number the caller chose, and a caller that chose zero gets the
 * queue write with no wait at all.
 *
 * ## Why the queue write is not on the caller's clock
 *
 * The caller is playback: it can be cancelled by a stop button, a screen change, or its own
 * patience. If that cancellation landed inside [AudioAutoCache.ensure] — before the row was
 * written — the verse would have **no download at all**, and the next play would stream it again.
 * The request therefore runs on the application scope and reports back through a deferred, so
 * giving up waiting never loses the download. Waiting is bounded; queueing is not.
 *
 * It depends on the write side ([DownloadManager] for the index, [AudioAutoCache] for the queue)
 * rather than the read-only [ir.hawraa.quran.domain.download.LocalAudioSource], because provisioning
 * is by definition an action, not a lookup — the player still uses `LocalAudioSource` for the
 * cheap "already here?" check before it ever calls in here.
 */
@Singleton
class AutoCacheVerseProvisioner @Inject constructor(
    private val autoCache: AudioAutoCache,
    private val downloads: DownloadManager,
    private val notices: AudioNotices,
    @ApplicationScope private val scope: CoroutineScope,
) : VerseAudioProvisioner {

    override suspend fun provision(
        reciterKey: String,
        style: String,
        surah: Int,
        ayah: Int,
        budgetMs: Long,
    ): String? {
        downloads.current().find(reciterKey, style, surah, ayah)?.let { return it }

        // The background form: the *whole* job — resolving the edition, asking the catalogue,
        // writing the row — moves to the application scope, so a prefetch of four verses costs the
        // caller four list appends rather than four catalogue lookups.
        if (budgetMs <= 0L) {
            scope.launch { provide(reciterKey, style, surah, ayah) }
            return null
        }

        // The work itself runs on the application scope and the caller only *waits* for it, with a
        // deadline. That split is the whole contract: running it here would mean a caller that loses
        // patience cancels the download along with its own wait, and the verse would have to be
        // fetched again on the next play. It also bounds the edition lookup, which can reach the
        // network — leaving that outside the budget is how "1.5 s" becomes twenty.
        val result = CompletableDeferred<String?>()
        scope.launch { result.complete(provide(reciterKey, style, surah, ayah)) }

        val path = withTimeoutOrNull(budgetMs) { result.await() }
        AudioTrace.event(
            "recitation $reciterKey $surah:$ayah -> " +
                (path?.let { "file" } ?: "stream") + " (budget ${budgetMs}ms)",
        )
        // The reader is about to hear this verse from the network. If that is because the download
        // *failed* — rather than because it is still in flight — say so once, so "why is this slow
        // every time?" has an answer instead of being a mystery.
        if (path == null) scope.launch { reportIfUnsaved(reciterKey, style, surah, ayah) }
        return path
    }

    /**
     * Tells the reader that this verse could not be kept.
     *
     * Deliberately narrow: only a **failed** row counts. A file that is still downloading when the
     * budget expires is not a failure — it will land while the verse plays, and the next listen is
     * local — so telling the reader it failed would be a lie they would then act on.
     */
    private suspend fun reportIfUnsaved(reciterKey: String, style: String, surah: Int, ayah: Int) {
        val edition = autoCache.editionFor(reciterKey, style) ?: return
        if (edition.granularity != EditionGranularity.AYAH) return
        val scopeKey = DownloadScope.Ayah(surah, ayah).scopeKey
        if (downloads.hasFailed(edition.key, scopeKey)) {
            AudioTrace.problem("could not save $surah:$ayah for $reciterKey")
            notices.post(AudioNotice.AUDIO_NOT_SAVED)
        }
    }

    /**
     * Queues one verse and waits for it to land: the body of [provision], off the caller's clock.
     *
     * The wait for the *file* is capped separately from the caller's budget. That cap is not a
     * user-facing deadline — nobody is waiting on this coroutine — it only stops a download that
     * never completes (a source that accepts the request and then stalls) from holding a slot for
     * the rest of the session. When it expires the file still lands; only this deferred gives up.
     */
    private suspend fun provide(
        reciterKey: String,
        style: String,
        surah: Int,
        ayah: Int,
    ): String? {
        val edition = autoCache.editionFor(reciterKey, style) ?: return null
        if (edition.granularity != EditionGranularity.AYAH) return null

        // `retry = true`: this call is the playback critical path. If a previous attempt failed,
        // asking again is the only thing that can turn a stream into a local file — the fire-and-
        // forget path would answer "already asked" and leave the verse streaming forever.
        when (autoCache.ensure(reciterKey, style, DownloadScope.Ayah(surah, ayah), retry = true)) {
            is AutoCacheOutcome.NoEdition, is AutoCacheOutcome.Failed -> return null
            AutoCacheOutcome.NothingToDo, is AutoCacheOutcome.Queued -> Unit
        }

        val index = withTimeoutOrNull(SETTLE_MS) {
            downloads.index.first { it.find(reciterKey, style, surah, ayah) != null }
        } ?: return null
        return index.find(reciterKey, style, surah, ayah)
    }

    private companion object {
        /**
         * How long the *background* coroutine watches for the file before letting go.
         *
         * Generous on purpose: it is not a deadline anybody feels, and a verse queued behind a bulk
         * download can legitimately take minutes to arrive. It exists so a permanently stalled fetch
         * does not keep a coroutine and a deferred alive for the life of the process.
         */
        const val SETTLE_MS = 120_000L
    }
}
