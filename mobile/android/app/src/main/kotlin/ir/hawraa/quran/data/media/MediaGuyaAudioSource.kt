package ir.hawraa.quran.data.media

import ir.hawraa.quran.di.ServerUrl
import ir.hawraa.quran.domain.download.EditionGranularity
import ir.hawraa.quran.domain.download.LocalAudioSource
import ir.hawraa.quran.domain.media.GuyaAudioSource
import ir.hawraa.quran.domain.media.MediaContentType
import ir.hawraa.quran.domain.recitation.AyahNumbering
import ir.hawraa.quran.domain.recitation.AyahUrl
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The production [GuyaAudioSource]: find the verified edition for a step, then hand back a URL for
 * this verse — **disk first, then the server's own stream** — or `null` to let the caller speak the
 * text aloud.
 *
 * Why stream is enough for the first cut: the guya audio is served from the backend's own
 * `uploads/` tree (a server-relative template), so "the server can serve it now" is the normal case
 * and needs no separate download. A genuine offline copy (download-then-play, mirroring what
 * recitation does through `VerseAudioProvisioner`) is the next step; until then a previously
 * downloaded file is still preferred here, so the disk-first branch is not dead code — it is the
 * seam the offline path will fill.
 *
 * Only an **ayah-granularity** edition is used: a whole-surah or whole-juz narration cannot start at
 * verse N, exactly the rule that keeps a juz reciter out of a per-ayah preset queue.
 *
 * The template is filled by [AyahUrl], the same vocabulary recitation uses — so a narration archived
 * as `002005.mp3` (`{surah3}{ayah3}`) and one addressed by the global verse number (`{ayah}`, the
 * drop-file contract) both resolve here. Before that, only `{ayah}` was substituted and a padded
 * archive could not be handed to the player at all.
 */
@Singleton
class MediaGuyaAudioSource @Inject constructor(
    private val catalogue: MediaCatalogueRepository,
    private val audio: LocalAudioSource,
    @ServerUrl private val serverUrl: String,
) : GuyaAudioSource {

    override suspend fun resolveOrigins(
        contentType: MediaContentType,
        textKey: String?,
        surah: Int,
        ayah: Int,
        editionKey: String?,
    ): List<String> {
        // Check disk first for a pinned edition key so an already-downloaded file answers without
        // waiting on catalogue I/O.
        if (!editionKey.isNullOrBlank()) {
            audio.current().find(reciterKey = editionKey, style = "", surah = surah, ayah = ayah)
                ?.let { return listOf(FILE_SCHEME + it) }
        }

        // A step may pin its audio version (plan 03 D37); a pinned edition that is not verified, not
        // ayah-granular, or not of this step's content type is refused here and the step falls back to
        // the text's edition.
        val edition = editionKey?.ifBlank { null }
            ?.let { catalogue.editionByKey(it) }
            ?.takeIf { it.contentType == contentType }
            ?: catalogue.editionFor(contentType, textKey)
            ?: return emptyList()
        if (edition.granularity != EditionGranularity.AYAH) return emptyList()
        val global = AyahNumbering.globalAyah(surah, ayah) ?: return emptyList()

        // A guya file already on disk (keyed by the edition, style-blank) wins over the network, and
        // ends the chain: a verse the reader kept has no reason to fall back to anything.
        audio.current().find(reciterKey = edition.key, style = "", surah = surah, ayah = ayah)
            ?.let { return listOf(FILE_SCHEME + it) }

        // Our own mirror first, then this edition's archive, then its cross-archive partners — the
        // same order recitation uses, and the same reason: the backend is the origin the app is built
        // against, and the archives exist so a dead or unbootstrapped server is not silence.
        val templates = listOfNotNull(edition.mirrorTemplate, edition.urlTemplate) +
            edition.fallbackTemplates
        return AyahUrl.fillAll(templates, surah, ayah, global).map { absolute(it) }
    }

    /** A server-relative template (`/uploads/…`) resolves against the origin the app already knows. */
    private fun absolute(url: String): String =
        if (url.startsWith("/")) serverUrl.trimEnd('/') + url else url

    private companion object {
        const val FILE_SCHEME = "file://"
    }
}
