package ir.hawraa.quran.data.quran

import ir.hawraa.quran.domain.quran.ContentPackEntry
import ir.hawraa.quran.domain.quran.LayerKind
import ir.hawraa.quran.domain.quran.TextLayerPack
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Reads the generated content-pack and catalogue JSON (plan 09 AD39/AD40).
 *
 * These files are produced by `tools/build-quran-assets.py`; the codec is the only reader. Both
 * carry a schema version, which is rejected rather than guessed when it is unknown — a pack from a
 * future build must never be merged into today's content model.
 */
object ContentPackCodec {

    const val PACK_SCHEMA_VERSION = 1
    const val CATALOGUE_SCHEMA_VERSION = 1

    val json = Json { ignoreUnknownKeys = true }

    /**
     * Decodes one pack. When [expectedKey] is given, the pack's own `key` must match the catalogue /
     * ledger key it was fetched for, so a file can never be merged under a different identity.
     */
    fun pack(raw: String, expectedKey: String? = null): TextLayerPack {
        val dto = json.decodeFromString<ContentPackDto>(raw)
        require(dto.schemaVersion == PACK_SCHEMA_VERSION) {
            "unsupported pack schema ${dto.schemaVersion}"
        }
        require(dto.key.isNotBlank()) { "pack has no key" }
        if (expectedKey != null) {
            require(dto.key == expectedKey) { "pack key ${dto.key} does not match $expectedKey" }
        }
        val kind = requireNotNull(LayerKind.fromWire(dto.kind)) { "unknown layer kind ${dto.kind}" }
        return TextLayerPack(
            key = dto.key,
            kind = kind,
            nameFa = dto.nameFa,
            nameEn = dto.nameEn,
            language = dto.language,
            verses = dto.verses,
        )
    }

    fun catalogue(raw: String): List<ContentPackEntry> {
        val dto = json.decodeFromString<ContentCatalogueDto>(raw)
        require(dto.schemaVersion == CATALOGUE_SCHEMA_VERSION) {
            "unsupported catalogue schema ${dto.schemaVersion}"
        }
        return dto.packs.mapNotNull { entry ->
            val kind = LayerKind.fromWire(entry.kind) ?: return@mapNotNull null
            ContentPackEntry(
                key = entry.key,
                kind = kind,
                nameFa = entry.nameFa,
                nameEn = entry.nameEn,
                language = entry.language,
                license = entry.license,
                source = entry.source,
                sourceUrl = entry.sourceUrl,
                bytes = entry.bytes,
                sha256 = entry.sha256,
                path = entry.path,
                verseCount = entry.verseCount,
                upstreamUrl = entry.upstreamUrl,
                sourceSha256 = entry.sourceSha256,
            )
        }
    }

    /**
     * Parse a raw `sura|aya|text` file (the Tanzil shape) into a pack's verse map, keyed `s:a`.
     * Comment (`#`) and blank lines are skipped; a line without a parseable verse key is dropped.
     * The text after the second `|` is kept verbatim (it may itself contain `|`).
     */
    fun tanzilVerses(raw: String): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        raw.lineSequence().forEach { line ->
            val t = line.trim()
            if (t.isEmpty() || t.startsWith("#")) return@forEach
            val parts = t.split('|', limit = 3)
            if (parts.size < 3) return@forEach
            val surah = parts[0].trim().toIntOrNull() ?: return@forEach
            val ayah = parts[1].trim().toIntOrNull() ?: return@forEach
            val text = parts[2].trim()
            if (text.isNotEmpty()) out["$surah:$ayah"] = text
        }
        return out
    }

    /**
     * Serialise a rebuilt pack to the same JSON the builder emits, so [pack] reads it back and the
     * installed file is indistinguishable from a mirror-served one (plan 10 fallback).
     */
    fun encodePack(entry: ContentPackEntry, verses: Map<String, String>): String {
        val dto = ContentPackDto(
            schemaVersion = PACK_SCHEMA_VERSION,
            key = entry.key,
            kind = entry.kind.wire,
            nameFa = entry.nameFa,
            nameEn = entry.nameEn,
            language = entry.language,
            license = entry.license,
            source = entry.source,
            sourceUrl = entry.sourceUrl,
            sha256OfSource = entry.sourceSha256,
            verses = verses,
        )
        return json.encodeToString(ContentPackDto.serializer(), dto)
    }
}

@Serializable
internal data class ContentPackDto(
    val schemaVersion: Int,
    val key: String,
    val kind: String,
    val nameFa: String = "",
    val nameEn: String = "",
    val language: String = "",
    val license: String = "",
    val source: String = "",
    val sourceUrl: String = "",
    val sha256OfSource: String = "",
    val verses: Map<String, String> = emptyMap(),
)

@Serializable
internal data class ContentCatalogueDto(
    val schemaVersion: Int,
    val packs: List<ContentCatalogueEntryDto> = emptyList(),
)

@Serializable
internal data class ContentCatalogueEntryDto(
    val key: String,
    val kind: String,
    val nameFa: String = "",
    val nameEn: String = "",
    val language: String = "",
    val license: String = "",
    val source: String = "",
    val sourceUrl: String = "",
    val bytes: Long = 0,
    val sha256: String = "",
    val path: String = "",
    val verseCount: Int = 0,
    val upstreamUrl: String = "",
    val sourceSha256: String = "",
)
