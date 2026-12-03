package ir.hawraa.quran

import ir.hawraa.quran.domain.download.EditionGranularity
import ir.hawraa.quran.domain.media.MediaContentType
import ir.hawraa.quran.domain.media.MediaEdition
import ir.hawraa.quran.domain.quran.ContentLayer
import ir.hawraa.quran.domain.quran.ContentPackEntry
import ir.hawraa.quran.domain.quran.LayerKind
import ir.hawraa.quran.ui.screens.downloads.TranslationTextStatus
import ir.hawraa.quran.ui.screens.downloads.DownloadsUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The MEDIA tab's per-translation grouping (plan 10 MD6): the join of bundled/installed layers, the
 * downloadable pack catalogue, and the verified spoken editions, on the translation key. Pure — it
 * is a method on the state data class, so it is checked without a ViewModel, Room or a network.
 */
class DownloadsGroupingTest {

    private fun layer(key: String, kind: LayerKind = LayerKind.TRANSLATION) =
        ContentLayer(key, kind, "«$key»", "$key (en)", "fa")

    private fun pack(key: String, kind: LayerKind = LayerKind.TRANSLATION) = ContentPackEntry(
        key = key, kind = kind, nameFa = "«$key»", nameEn = "$key (en)", language = "fa",
        license = "Tanzil", source = "Tanzil.net", sourceUrl = "https://tanzil.net/trans/$key",
        bytes = 1_300_000, sha256 = "abc", path = "/uploads/content/$key.json", verseCount = 6236,
    )

    private fun guya(key: String, textKey: String) = MediaEdition(
        key = key, contentType = MediaContentType.TRANSLATION, labelFa = "$key guya", labelEn = key,
        granularity = EditionGranularity.AYAH, urlTemplate = "/x/{surah3}{ayah3}.mp3",
        fileExtension = "mp3", language = "fa", textKey = textKey, narrator = "n",
        availability = MediaEdition.VERIFIED, isDefault = false,
    )

    @Test
    fun bundled_layers_come_first_in_registry_order() {
        val state = DownloadsUiState(
            translationLayers = listOf(layer("fa.ansarian"), layer("fa.maleki")),
        )
        val assets = state.translationAssets()
        assertEquals(listOf("fa.ansarian", "fa.maleki"), assets.map { it.key })
        assertEquals(
            listOf(TranslationTextStatus.BUNDLED, TranslationTextStatus.BUNDLED),
            assets.map { it.textStatus },
        )
        assets.forEach { assertNull(it.pack) }
    }

    @Test
    fun a_catalogue_pack_not_installed_is_downloadable() {
        val state = DownloadsUiState(
            translationLayers = listOf(layer("fa.ansarian")),
            textPacks = listOf(pack("fa.fooladvand")),
        )
        val fooladvand = state.translationAssets().first { it.key == "fa.fooladvand" }
        assertEquals(TranslationTextStatus.DOWNLOADABLE, fooladvand.textStatus)
        assertNotNull(fooladvand.pack)
    }

    @Test
    fun an_installed_pack_reads_as_installed_and_keeps_its_pack() {
        // An installed pack is already merged into the content layers AND present in the ledger.
        val state = DownloadsUiState(
            translationLayers = listOf(layer("fa.ansarian"), layer("fa.fooladvand")),
            textPacks = listOf(pack("fa.fooladvand")),
            installedPacks = setOf("fa.fooladvand"),
        )
        val fooladvand = state.translationAssets().first { it.key == "fa.fooladvand" }
        assertEquals(TranslationTextStatus.INSTALLED, fooladvand.textStatus)
        assertNotNull(fooladvand.pack)
    }

    @Test
    fun audio_is_attached_to_its_text_and_an_audio_only_key_still_shows() {
        val state = DownloadsUiState(
            translationLayers = listOf(layer("fa.ansarian")),
            mediaEditions = listOf(guya("ansarian-guya", "fa.ansarian"), guya("tarhima", "fa.unknown")),
        )
        val assets = state.translationAssets()
        assertEquals("ansarian-guya", assets.first { it.key == "fa.ansarian" }.audio?.key)
        val audioOnly = assets.first { it.key == "fa.unknown" }
        assertEquals(TranslationTextStatus.NONE, audioOnly.textStatus)
        assertEquals("tarhima", audioOnly.audio?.key)
    }

    @Test
    fun tafsir_grouping_is_independent_of_translations() {
        val state = DownloadsUiState(
            translationLayers = listOf(layer("fa.ansarian")),
            tafsirLayers = listOf(layer("ar.muyassar", LayerKind.TAFSIR)),
            textPacks = listOf(pack("ar.muyassar", LayerKind.TAFSIR)),
        )
        assertEquals(listOf("ar.muyassar"), state.tafsirAssets().map { it.key })
        assertEquals(listOf("fa.ansarian"), state.translationAssets().map { it.key })
    }
}
