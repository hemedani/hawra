package ir.hawraa.quran.data.download

import ir.hawraa.quran.domain.download.DownloadScope
import ir.hawraa.quran.domain.download.EditionGranularity
import ir.hawraa.quran.domain.download.MediaAudioProvisioner
import ir.hawraa.quran.domain.media.MediaContentType
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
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
 *     worker) and suspend until the playback index reports the verse, bounded by a timeout so a dead
 *     network degrades to streaming rather than a stuck player.
 *
 * A media row stores the edition key as both its `editionKey` and its `reciterKey`, and its style is
 * blank (media editions are not in the recitation catalogue), which is why the lookup uses the media
 * key with a blank style.
 */
@Singleton
class AutoCacheMediaProvisioner @Inject constructor(
    private val mediaAutoCache: MediaAutoCache,
    private val downloads: DownloadManager,
) : MediaAudioProvisioner {

    override suspend fun provision(
        contentType: MediaContentType,
        textKey: String?,
        editionKey: String?,
        surah: Int,
        ayah: Int,
    ): String? {
        val edition = mediaAutoCache.resolveEdition(contentType, textKey, editionKey) ?: return null
        if (edition.granularity != EditionGranularity.AYAH) return null

        downloads.current().find(edition.key, "", surah, ayah)?.let { return it }

        when (mediaAutoCache.ensure(contentType, textKey, editionKey, DownloadScope.Ayah(surah, ayah))) {
            is AutoCacheOutcome.NoEdition, is AutoCacheOutcome.Failed -> return null
            AutoCacheOutcome.NothingToDo, is AutoCacheOutcome.Queued -> Unit
        }

        val index = withTimeoutOrNull(TIMEOUT_MS) {
            downloads.index.first { it.find(edition.key, "", surah, ayah) != null }
        } ?: return null
        return index.find(edition.key, "", surah, ayah)
    }

    private companion object {
        /** Long enough for a worker to start and fetch one short narration; short enough not to freeze. */
        const val TIMEOUT_MS = 15_000L
    }
}
