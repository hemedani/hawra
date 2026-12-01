package ir.hawraa.quran.data.download

import ir.hawraa.quran.domain.download.AyahOrigin
import ir.hawraa.quran.domain.download.DownloadManifest
import ir.hawraa.quran.domain.download.DownloadScope
import ir.hawraa.quran.domain.download.EditionGranularity
import ir.hawraa.quran.domain.download.EditionInfo
import ir.hawraa.quran.domain.download.ManifestFile
import ir.hawraa.quran.domain.media.MediaEdition
import ir.hawraa.quran.domain.recitation.AyahNumbering

/**
 * Builds the file list a download needs **without asking the server** — plan 06's offline path.
 *
 * `DownloadCatalogueClient.manifest()` is the normal route and this is not a replacement for it: it is
 * what runs when that call fails, which is precisely the case where the app would otherwise refuse to
 * queue anything. The reader who downloaded surah 1 at home and is now on a train with a dead backend
 * should still be able to keep the audio they asked for.
 *
 * ## Why a duplicate of `buildManifest.ts` is acceptable here
 *
 * `back/AGENTS.md` §5.4 and mobile plan 01 both say the app never builds a URL, and that rule exists
 * because two implementations of one layout silently diverge — and the divergence is expensive: the
 * Room primary key is `(editionKey, fileKey)` and the storage path is `relativePath`, so a client that
 * numbers files differently makes every already-downloaded verse look undownloaded and fetches it again.
 *
 * The rule is therefore kept honest rather than simply dropped: `app/src/test/resources/manifest-vectors.json`
 * is **generated from the backend's own `buildManifest`** (`deno task manifest-vectors`) and
 * `LocalManifestFactoryTest` asserts this function reproduces it, ayah for ayah. A change to the layout
 * on either side fails a test instead of corrupting a user's library.
 *
 * ## What this cannot know
 *
 * `bytes` — the size the server measured on its own disk. It has no offline equivalent, so every row
 * gets `expectedBytes = null`, which the schema already means "the source never promised a length".
 * The fetcher then cannot detect a truncated file, which is why the mirror path is still tried first:
 * when the server is reachable at all, it gives back the number.
 */
object LocalManifestFactory {

    /**
     * The ayah manifest for [edition] over [scope], or `null` when it cannot be built.
     *
     * `null` rather than a guess for two cases: a non-ayah granularity (a whole-surah or whole-juz file
     * has no per-verse identity to reproduce), and an edition with no upstream template at all — an
     * older cached catalogue predating plan 06. Fabricating a path for those would produce rows that
     * fail one at a time, which is the exact "queue of doomed rows" the online path avoids by fetching
     * the manifest first.
     */
    fun build(edition: EditionInfo, scope: DownloadScope, serverUrl: String): DownloadManifest? {
        if (edition.granularity != EditionGranularity.AYAH) return null
        if (edition.originTemplates().isEmpty()) return null
        if (edition.key.isBlank()) return null
        return buildFor(edition.key, edition.reciterKey, "mp3", scope, serverUrl)
    }

    /**
     * The same plan for a spoken translation/tafsir edition (plan 08 AD32).
     *
     * The file shape is identical — verse-addressed, mirrored under the edition's key — so this
     * reuses [buildFor] rather than duplicating the layout. The media edition is its own "reciter"
     * in the download table, which is why `reciterKey == media.key`. A non-ayah granularity or a
     * blank key/template yields `null` rather than a queue of doomed rows.
     */
    fun buildForMedia(media: MediaEdition, scope: DownloadScope, serverUrl: String): DownloadManifest? {
        if (media.granularity != EditionGranularity.AYAH) return null
        if (media.key.isBlank() || media.urlTemplate.isBlank()) return null
        return buildFor(media.key, media.key, media.fileExtension.ifBlank { "mp3" }, scope, serverUrl)
    }

    /** The shared core: a key, a "reciter" key, an extension, and a scope → the file list. */
    private fun buildFor(
        key: String,
        reciterKey: String,
        fileExtension: String,
        scope: DownloadScope,
        serverUrl: String,
    ): DownloadManifest? {
        val verses = versesOf(scope) ?: return null
        if (verses.isEmpty()) return null

        val files = verses.map { (surah, ayah) ->
            val global = AyahNumbering.globalAyah(surah, ayah) ?: return null
            val relativePath = AyahOrigin.relativePath(key, surah, ayah, fileExtension)
            ManifestFile(
                key = "ayah:$surah:$ayah",
                kind = EditionGranularity.AYAH,
                surah = surah,
                ayah = ayah,
                juz = AyahNumbering.juzOf(surah, ayah),
                globalAyah = global,
                // Our own mirror first, exactly as an online manifest would resolve `mirrorPath`.
                url = AyahOrigin.mirrorUrl(relativePath, serverUrl),
                relativePath = relativePath,
                bytes = null,
            )
        }

        return DownloadManifest(
            editionKey = key,
            reciterKey = reciterKey,
            scope = scope,
            ayahCount = verses.size,
            fileCount = files.size,
            files = files,
        )
    }

    /**
     * The verses a scope covers, as `(surah, ayah)` pairs in mushaf order.
     *
     * Mirrors `resolveScope` in the backend. A malformed or empty scope returns `null` so the caller
     * reports a failure instead of queueing zero files and calling the page downloaded.
     */
    private fun versesOf(scope: DownloadScope): List<Pair<Int, Int>>? = when (scope) {
        is DownloadScope.Ayah -> (scope.surah to scope.ayah).takeIf { valid(it) }?.let(::listOf)
        is DownloadScope.Surah -> surahAyahs(scope.surah)
        is DownloadScope.Juz -> juzAyahs(scope.number)
        is DownloadScope.Range -> rangeAyahs(
            scope.fromSurah, scope.fromAyah, scope.toSurah, scope.toAyah,
        )
    }

    private fun surahAyahs(surah: Int): List<Pair<Int, Int>>? {
        val count = AyahNumbering.ayahCount(surah)
        if (count <= 0) return null
        return (1..count).map { surah to it }
    }

    private fun juzAyahs(juz: Int): List<Pair<Int, Int>>? {
        val start = AyahNumbering.juzStart(juz) ?: return null
        // Juz 30 runs to the last ayah of the mushaf; every other juz stops where the next begins.
        val end = AyahNumbering.juzStart(juz + 1)
            ?: AyahNumbering.surahAyah(AyahNumbering.TOTAL_AYAHS)
            ?: return null
        return rangeAyahs(start.first, start.second, end.first, end.second)
    }

    private fun rangeAyahs(
        fromSurah: Int,
        fromAyah: Int,
        toSurah: Int,
        toAyah: Int,
    ): List<Pair<Int, Int>>? {
        if (!valid(fromSurah to fromAyah) || !valid(toSurah to toAyah)) return null
        val fromGlobal = AyahNumbering.globalAyah(fromSurah, fromAyah) ?: return null
        val toGlobal = AyahNumbering.globalAyah(toSurah, toAyah) ?: return null
        if (fromGlobal > toGlobal) return null
        return (fromGlobal..toGlobal).mapNotNull { AyahNumbering.surahAyah(it) }
    }

    private fun valid(ref: Pair<Int, Int>): Boolean {
        val (surah, ayah) = ref
        val count = AyahNumbering.ayahCount(surah)
        return count > 0 && ayah in 1..count
    }
}

/** The templates a download may try, in order: the edition's own archive, then its partners. */
internal fun EditionInfo.originTemplates(): List<String> =
    (listOf(urlTemplate) + fallbackTemplates).filter { it.isNotBlank() }
