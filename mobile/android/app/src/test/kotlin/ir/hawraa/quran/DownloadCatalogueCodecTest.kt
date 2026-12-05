package ir.hawraa.quran

import ir.hawraa.quran.data.download.DownloadCodec
import ir.hawraa.quran.domain.download.EditionGranularity
import ir.hawraa.quran.domain.download.EditionInfo
import ir.hawraa.quran.domain.download.ReciterInfo
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The persisted catalogue is what a download plans from while the backend is unreachable, so the
 * encode/decode pair must round-trip the edition's templates. Dropping them turns a known edition
 * into one that cannot say where its bytes live, which is exactly the "it streams every time and
 * never saves" failure.
 */
class DownloadCatalogueCodecTest {

    @Test
    fun persisting_a_catalogue_keeps_the_templates_needed_for_an_offline_download() {
        val reciter = ReciterInfo(
            key = "parhizgar",
            nameFa = "پرهیزگار",
            nameEn = "Parhizgar",
            editions = listOf(
                EditionInfo(
                    key = "parhizgar-murattal-ayah-48",
                    reciterKey = "parhizgar",
                    labelFa = "ترتیل",
                    labelEn = "Murattal",
                    style = "murattal",
                    granularity = EditionGranularity.AYAH,
                    bitrateKbps = 48,
                    totalFiles = 6236,
                    availability = "verified",
                    sourceName = "Inoor",
                    urlTemplate = "https://cdn.example/{ayah}.mp3",
                    fallbackTemplates = listOf("https://partner.example/{ayah}.mp3"),
                ),
            ),
        )

        val edition = DownloadCodec.reciterOf(DownloadCodec.dtoOf(reciter)).editions.single()

        assertEquals("https://cdn.example/{ayah}.mp3", edition.urlTemplate)
        assertEquals(listOf("https://partner.example/{ayah}.mp3"), edition.fallbackTemplates)
    }
}
