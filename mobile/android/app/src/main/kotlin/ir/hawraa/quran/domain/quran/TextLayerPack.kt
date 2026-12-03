package ir.hawraa.quran.domain.quran

/**
 * One downloaded text layer — a written translation or a tafsir (plan 09 AD39/AD42).
 *
 * A pack is one file the reader installs or removes; [verses] is keyed by the verse's own
 * `"surah:ayah"` key so a tafsir may leave a verse out without inventing an empty row.
 *
 * Pure data, no Android imports: the merge below is the whole behavioural contract and is
 * tested without a device.
 */
data class TextLayerPack(
    val key: String,
    val kind: LayerKind,
    val nameFa: String,
    val nameEn: String,
    val language: String,
    val verses: Map<String, String>,
) {
    fun toContentLayer(): ContentLayer = ContentLayer(
        key = key,
        kind = kind,
        nameFa = nameFa,
        nameEn = nameEn,
        language = language,
    )
}

/**
 * One catalogue row: a downloadable layer the app knows about, without its bytes (plan 09 AD40).
 *
 * The catalogue ships in the APK; the pack itself is fetched from [path] under the backend origin
 * and verified against [sha256] before it is installed.
 */
data class ContentPackEntry(
    val key: String,
    val kind: LayerKind,
    val nameFa: String,
    val nameEn: String,
    val language: String,
    val license: String,
    val source: String,
    val sourceUrl: String,
    val bytes: Long,
    val sha256: String,
    val path: String,
    val verseCount: Int,
    /**
     * A single-file upstream origin for the raw `sura|aya|text` (plan 10 fallback). When the backend
     * mirror is unreachable the app rebuilds the pack from here, verifying it against [sourceSha256].
     * Blank for a pack with no one-file endpoint (e.g. the paginated tafsir) — backend-only.
     */
    val upstreamUrl: String = "",
    /** sha256 of the raw upstream text, the trust anchor for the fallback rebuild. */
    val sourceSha256: String = "",
) {
    fun displayName(persian: Boolean): String =
        if (persian) nameFa.ifBlank { nameEn } else nameEn.ifBlank { nameFa }

    /** Whether a fallback fetch is possible: needs a single-file upstream and its checksum. */
    val hasFallback: Boolean get() = upstreamUrl.isNotBlank() && sourceSha256.isNotBlank()
}

/**
 * Overlays installed packs onto the bundled content (plan 09 AD42).
 *
 * Bundled layers stay first and keep their order; installed packs follow in the order the
 * catalogue listed them. A pack whose key the base already carries is ignored, so the rail can
 * never show the same layer twice and a bundled default cannot be shadowed by a download.
 * Verses are merged by key: a pack that lacks a verse leaves the base's text untouched, and
 * translations/commentaries keep their own lists.
 */
fun QuranContent.mergedWith(packs: List<TextLayerPack>): QuranContent {
    if (packs.isEmpty()) return this

    val bundledKeys = layers.mapTo(mutableSetOf()) { it.key }
    val accepted = LinkedHashMap<String, TextLayerPack>()
    for (pack in packs) {
        if (pack.key in bundledKeys || pack.key in accepted) continue
        accepted[pack.key] = pack
    }
    if (accepted.isEmpty()) return this

    val installed = accepted.values.toList()
    return copy(
        layers = layers + installed.map { it.toContentLayer() },
        pages = pages.map { page ->
            page.copy(
                verses = page.verses.map { verse ->
                    var translations = verse.translations
                    var commentaries = verse.commentaries
                    for (pack in installed) {
                        val text = pack.verses[verse.key] ?: continue
                        when (pack.kind) {
                            LayerKind.TRANSLATION -> {
                                if (translations.none { it.key == pack.key }) {
                                    translations = translations + VerseTranslation(pack.key, text)
                                }
                            }

                            LayerKind.TAFSIR -> {
                                if (commentaries.none { it.key == pack.key }) {
                                    commentaries = commentaries + VerseTranslation(pack.key, text)
                                }
                            }
                        }
                    }
                    if (translations === verse.translations && commentaries === verse.commentaries) {
                        verse
                    } else {
                        verse.copy(translations = translations, commentaries = commentaries)
                    }
                },
            )
        },
    )
}
