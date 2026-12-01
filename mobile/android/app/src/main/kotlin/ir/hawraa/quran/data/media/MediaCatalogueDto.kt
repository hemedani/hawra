package ir.hawraa.quran.data.media

import ir.hawraa.quran.domain.download.EditionGranularity
import ir.hawraa.quran.domain.media.MediaContentType
import ir.hawraa.quran.domain.media.MediaEdition
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Wire shape for `mediaEdition/gets`, mirroring `back/models/mediaEdition.ts`. Every field has a
 * default so a newer server adding a column does not break an older build (`ignoreUnknownKeys`),
 * and an unknown `contentType` decodes to `null` and is dropped rather than guessed.
 */
@Serializable
data class MediaEditionDto(
    val key: String = "",
    val contentType: String = "",
    val labelFa: String = "",
    val labelEn: String = "",
    val granularity: String = "ayah",
    val urlTemplate: String = "",
    /**
     * Where this server serves the file itself, once `deno task bootstrap` has fetched it. Absent on
     * an older backend and on editions the mirror does not hold — the client then streams
     * [urlTemplate], exactly as before.
     */
    val mirrorTemplate: String? = null,
    /** Ordered upstream archives beyond `urlTemplate`; empty on an older backend. */
    val fallbackTemplates: List<String> = emptyList(),
    val fileExtension: String = "mp3",
    val language: String? = null,
    val textKey: String? = null,
    val narrator: String? = null,
    val availability: String = "unverified",
    val isDefault: Boolean = false,
    val bitrateKbps: Int = 64,
)

object MediaCodec {
    val json: Json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true
    }

    /** `null` when the row is unusable: no key, or a content type this build does not know. */
    fun editionOf(dto: MediaEditionDto): MediaEdition? {
        val contentType = MediaContentType.fromWire(dto.contentType) ?: return null
        if (dto.key.isBlank()) return null
        return MediaEdition(
            key = dto.key,
            contentType = contentType,
            labelFa = dto.labelFa,
            labelEn = dto.labelEn,
            granularity = EditionGranularity.fromWire(dto.granularity),
            urlTemplate = dto.urlTemplate,
            mirrorTemplate = dto.mirrorTemplate?.ifBlank { null },
            fallbackTemplates = dto.fallbackTemplates.filter { it.isNotBlank() },
            fileExtension = dto.fileExtension,
            language = dto.language,
            textKey = dto.textKey,
            narrator = dto.narrator,
            availability = dto.availability,
            isDefault = dto.isDefault,
            bitrateKbps = dto.bitrateKbps,
        )
    }

    /** The inverse of [editionOf], for the persisted offline copy (plan 08 AD33). */
    fun dtoOf(media: MediaEdition): MediaEditionDto = MediaEditionDto(
        key = media.key,
        contentType = media.contentType.wire,
        labelFa = media.labelFa,
        labelEn = media.labelEn,
        granularity = media.granularity.wire,
        urlTemplate = media.urlTemplate,
        mirrorTemplate = media.mirrorTemplate,
        fallbackTemplates = media.fallbackTemplates,
        fileExtension = media.fileExtension,
        language = media.language,
        textKey = media.textKey,
        narrator = media.narrator,
        availability = media.availability,
        isDefault = media.isDefault,
        bitrateKbps = media.bitrateKbps,
    )
}
