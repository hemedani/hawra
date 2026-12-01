package ir.hawraa.quran

import ir.hawraa.quran.data.download.LocalManifestFactory
import ir.hawraa.quran.data.download.downloadRowsFor
import ir.hawraa.quran.domain.download.DownloadRange
import ir.hawraa.quran.domain.download.DownloadScope
import ir.hawraa.quran.domain.download.DownloadSizing
import ir.hawraa.quran.domain.download.EditionGranularity
import ir.hawraa.quran.domain.download.ResolvedRange
import ir.hawraa.quran.domain.download.VerseSpan
import ir.hawraa.quran.domain.media.MediaContentType
import ir.hawraa.quran.domain.media.MediaEdition
import ir.hawraa.quran.ui.screens.downloads.DownloadsUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Planning a spoken-translation download while the backend is unreachable.
 *
 * The file shape is the recitation shape with the media edition as the key (plan 08 AD32), so the
 * tests pin exactly that: the key on the manifest, the per-ayah path, the extension the edition
 * declares, and the refusal to fabricate a plan for anything that is not verse-addressed.
 */
class MediaDownloadTest {

    private fun media(
        key: String = "ansarian-guya",
        granularity: EditionGranularity = EditionGranularity.AYAH,
        extension: String = "mp3",
        urlTemplate: String = "https://asset.example/{surah3}{ayah3}.$extension",
    ) = MediaEdition(
        key = key,
        contentType = MediaContentType.TRANSLATION,
        labelFa = "",
        labelEn = "",
        granularity = granularity,
        urlTemplate = urlTemplate,
        fileExtension = extension,
        language = "fa",
        textKey = "fa.ansarian",
        narrator = null,
        availability = MediaEdition.VERIFIED,
        isDefault = false,
    )

    @Test
    fun a_media_edition_plans_the_same_verse_files_as_recitation_under_its_own_key() {
        val manifest = LocalManifestFactory.buildForMedia(
            media = media(),
            scope = DownloadScope.Surah(1),
            serverUrl = "https://srv.example",
        )
        requireNotNull(manifest)
        assertEquals("ansarian-guya", manifest.editionKey)
        // AD32: the media edition is its own "reciter" in the downloads table.
        assertEquals("ansarian-guya", manifest.reciterKey)
        assertEquals(DownloadScope.Surah(1), manifest.scope)
        assertEquals(7, manifest.fileCount)

        val first = manifest.files.first()
        assertEquals("ansarian-guya/ayah/001/001.mp3", first.relativePath)
        assertTrue(first.url.startsWith("https://srv.example"))
        assertTrue(first.url.endsWith("/" + first.relativePath))
    }

    @Test
    fun the_edition_extension_is_honoured_not_assumed_to_be_mp3() {
        val manifest = LocalManifestFactory.buildForMedia(
            media = media(extension = "m4a"),
            scope = DownloadScope.Range(1, 1, 1, 1),
            serverUrl = "https://srv.example",
        )
        requireNotNull(manifest)
        assertEquals("ansarian-guya/ayah/001/001.m4a", manifest.files.single().relativePath)
    }

    @Test
    fun a_non_ayah_media_edition_has_no_per_verse_plan() {
        assertNull(
            LocalManifestFactory.buildForMedia(
                media = media(granularity = EditionGranularity.SURAH),
                scope = DownloadScope.Surah(1),
                serverUrl = "https://srv.example",
            ),
        )
    }

    @Test
    fun a_blank_key_or_template_is_refused_rather_than_guessed() {
        assertNull(
            LocalManifestFactory.buildForMedia(media(key = ""), DownloadScope.Surah(1), "https://srv.example"),
        )
        assertNull(
            LocalManifestFactory.buildForMedia(
                media(urlTemplate = ""),
                DownloadScope.Surah(1),
                "https://srv.example",
            ),
        )
    }

    @Test
    fun a_media_plan_is_recorded_under_the_media_key_as_its_own_reciter() {
        val manifest = requireNotNull(
            LocalManifestFactory.buildForMedia(media(), DownloadScope.Surah(1), "https://srv.example"),
        )
        val rows = downloadRowsFor(manifest, DownloadScope.Surah(1), now = 123L)

        assertEquals(7, rows.size)
        assertTrue(
            "every row must be owned by the media key",
            rows.all { it.editionKey == "ansarian-guya" && it.reciterKey == "ansarian-guya" },
        )
        assertEquals("surah", rows.first().scope)
        assertEquals("surah-1", rows.first().scopeKey)
        assertEquals("ayah:1:1", rows.first().fileKey)
        assertEquals(123L, rows.first().requestedAt)
    }

    @Test
    fun the_state_opens_a_media_edition_and_sizes_the_pick_from_its_bitrate() {
        val edition = media()
        val resolved = ResolvedRange(DownloadScope.Surah(1), VerseSpan(1, 1, 1, 7), 7)
        val state = DownloadsUiState(
            mediaEditions = listOf(edition),
            openMediaKey = edition.key,
            resolved = resolved,
            coverage = ir.hawraa.quran.domain.download.VerseCoverage.EMPTY,
        )

        assertEquals(edition.key, state.openMedia?.key)
        assertTrue("a media edition with a resolved span can be downloaded", state.canDownload)
        assertEquals(
            DownloadSizing.estimateBytes(edition.bitrateKbps, 7),
            state.estimatedBytes,
        )
    }

    @Test
    fun the_state_has_no_media_open_by_default() {
        val state = DownloadsUiState()
        assertNull(state.openMedia)
        assertEquals(0L, state.estimatedBytes)
    }

    @Test
    fun a_range_of_hizbs_resolves_for_a_media_plan_too() {
        // The range picker's unit is shared; hizb must work here exactly as for recitation.
        val resolved = DownloadRange(ir.hawraa.quran.domain.download.RangeUnit.HIZB, 1, 1)
            .resolve(object : ir.hawraa.quran.domain.download.PageIndex {
                override val pageCount: Int = 0
                override fun span(page: Int): VerseSpan? = null
            })
        requireNotNull(resolved)
        assertEquals(VerseSpan(1, 1, 2, 74), resolved.span)
    }
}
