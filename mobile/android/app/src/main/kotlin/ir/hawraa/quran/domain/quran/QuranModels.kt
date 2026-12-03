package ir.hawraa.quran.domain.quran

import ir.hawraa.quran.domain.session.VerseRef

/**
 * Immutable Quran content models. Pure Kotlin — no Android imports — so they can
 * be unit tested and reused. Instances come from the bundled, versioned asset
 * (`assets/quran/pages-v2.json`); sacred text is never fetched or edited at runtime.
 */
data class SurahInfo(
    val number: Int,
    val nameArabic: String,
    val nameFa: String,
    val nameEn: String,
    val ayahCount: Int,
    val revelationPlace: String,
    val bismillahPre: Boolean,
)

/**
 * One translation of one verse, keyed so a verse can carry several at once.
 *
 * The key is the source's own identifier (`fa.ansarian`, `fa.fooladvand`, …). The reader's
 * selection state is keyed by it, so three translations can be shown and highlighted
 * independently; adding one is a content change, not a UI one.
 */
data class VerseTranslation(val key: String, val text: String)

/**
 * A display/playback layer the bundled content carries — a translation or a tafsir.
 *
 * The registry (asset `layers`) is what the page-layout presets arrange (plan 03 D36/D38):
 * names for the vertical rail, kind for the icon, language for TTS. [hasAudio] is only a
 * hint — the authoritative audio answer is the server's verified mediaEdition at play time.
 */
data class ContentLayer(
    val key: String,
    val kind: LayerKind,
    val nameFa: String,
    val nameEn: String,
    val language: String,
) {
    fun displayName(persian: Boolean): String =
        if (persian) nameFa.ifBlank { nameEn } else nameEn.ifBlank { nameFa }
}

/** What a content layer is; the asset's `kind` vocabulary. */
enum class LayerKind(val wire: String) {
    TRANSLATION("translation"),
    TAFSIR("tafsir"),
    ;

    companion object {
        fun fromWire(value: String?): LayerKind? = entries.firstOrNull { it.wire == value }
    }
}

data class QuranVerse(
    val key: String,
    val surah: Int,
    val ayah: Int,
    /** Uthmani text exactly as published by the source. Never normalised. */
    val textUthmani: String,
    /** Every bundled translation, in display order. */
    val translations: List<VerseTranslation> = emptyList(),
    /** Every bundled commentary/tafsir, in display order (plan 03 D38). */
    val commentaries: List<VerseTranslation> = emptyList(),
    val juz: Int,
    val hizb: Int,
    val rubElHizb: Int,
    val sajdah: Int?,
) {
    /** The first translation — for one-line previews (Home), never for the reader's panes. */
    val translationFa: String get() = translations.firstOrNull()?.text.orEmpty()

    /** A layer's text by key, whichever kind it is; null when the bundle lacks it. */
    fun layerText(key: String): String? =
        (translations + commentaries).firstOrNull { it.key == key }?.text
}

/** Translation keys known to the bundled content. */
object TranslationKeys {
    const val ANSARIAN = "fa.ansarian"
    const val MALEKI = "fa.maleki"
    const val FOOLADVAND = "fa.fooladvand"
    const val KHORRAMSHAHI = "fa.khorramshahi"

    /** Legacy single-translation asset key (`pages-v1`); the registry uses the Tanzil keys. */
    const val LEGACY_ANSARIAN = "ansarian"
}

data class QuranPage(
    val page: Int,
    val juz: Int,
    val verses: List<QuranVerse>,
)

data class QuranContent(
    val schemaVersion: Int,
    val mushaf: String,
    val basmalaUthmani: String,
    val surahs: Map<Int, SurahInfo>,
    val pages: List<QuranPage>,
    /** The bundled display layers in registry order (plan 03 D38). */
    val layers: List<ContentLayer> = emptyList(),
) {
    fun surah(number: Int): SurahInfo? = surahs[number]

    fun surahOf(page: QuranPage): SurahInfo? = page.verses.firstOrNull()?.let { surah(it.surah) }

    fun layer(key: String): ContentLayer? = layers.firstOrNull { it.key == key }
}

/**
 * A surah opens with a basmala line that is *not* a numbered ayah (all surahs but
 * Al-Fatiha, where it is ayah 1, and At-Tawbah, which has none).
 */
fun QuranVerse.showsStandaloneBasmala(surah: SurahInfo?): Boolean =
    ayah == 1 && surah != null && surah.bismillahPre && surah.number != 1 && surah.number != 9

/** This verse as a session-tracking position on [page]. */
fun QuranVerse.toRef(page: Int): VerseRef = VerseRef(surah = surah, ayah = ayah, page = page)
