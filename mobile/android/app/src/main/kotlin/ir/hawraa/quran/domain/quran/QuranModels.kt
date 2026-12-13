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

    /** The name without its kind word — the same rule the reader's layer rail uses (D49). */
    fun shortName(persian: Boolean): String = shortLayerName(displayName(persian))
}

/**
 * «ترجمهٔ انصاریان» → «انصاریان», «Translation Muyassar (Arabic)» → «Muyassar».
 *
 * The kind is carried by the icon beside a name, so printing it again says the same
 * thing twice. Shared by the reader's `PageLayer` and the player's translation label.
 */
fun shortLayerName(name: String): String {
    var text = name.trim()
    KIND_WORDS.firstOrNull { text.startsWith(it, ignoreCase = true) }?.let { word ->
        // substring, not removePrefix: the match is case-insensitive, removePrefix is not.
        text = text.substring(word.length).trim()
    }
    PAREN_SUFFIX.find(text)?.let { match ->
        val tag = match.groupValues[1].trim().lowercase()
        if (tag in LANGUAGE_TAGS) text = text.removeRange(match.range).trim()
    }
    return text.ifBlank { name.trim() }
}

private val KIND_WORDS = listOf(
    "ترجمهٔ ", "ترجمه ", "تفسیر ", "Translation ", "Tafsir ", "Tarjomeh ",
)
private val PAREN_SUFFIX = Regex("""\(([^)]*)\)\s*$""")
private val LANGUAGE_TAGS = setOf("persian", "arabic", "english", "farsi", "عربی", "فارسی", "انگلیسی")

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

    /**
     * `surah:ayah` → the verse and the index of the page it sits on.
     *
     * Built lazily and once: Home asks "where is this verse" for every row it draws and for the
     * daily pick, and a linear walk of 6 236 verses per question is work nobody sees the result
     * of. The map is not part of the value — it is derived from [pages] — so it stays out of the
     * data class's constructor and out of `equals`.
     */
    private val verseIndex: Map<Long, IndexedVerse> by lazy {
        buildMap {
            pages.forEachIndexed { pageIndex, page ->
                page.verses.forEach { verse ->
                    put(verseKey(verse.surah, verse.ayah), IndexedVerse(verse, pageIndex))
                }
            }
        }
    }

    /** The verse at [surah]:[ayah], or null when the book does not have that pair. */
    fun verseAt(surah: Int, ayah: Int): QuranVerse? =
        verseIndex[verseKey(surah, ayah)]?.verse

    /**
     * 0-based index into [pages] of the page carrying [surah]:[ayah] — the coordinate the reader
     * route takes. Null when the verse is not in this book, so a caller can fall back to the page
     * number it was given rather than opening the wrong one.
     */
    fun pageIndexOf(surah: Int, ayah: Int): Int? =
        verseIndex[verseKey(surah, ayah)]?.pageIndex

    /** Every verse in reading order — the sequence [VerseOfDay] picks from. */
    fun verses(): List<QuranVerse> = pages.flatMap { it.verses }

    private class IndexedVerse(val verse: QuranVerse, val pageIndex: Int)
}

private fun verseKey(surah: Int, ayah: Int): Long = surah.toLong() * 1000L + ayah

/**
 * A surah opens with a basmala line that is *not* a numbered ayah (all surahs but
 * Al-Fatiha, where it is ayah 1, and At-Tawbah, which has none).
 */
fun QuranVerse.showsStandaloneBasmala(surah: SurahInfo?): Boolean =
    ayah == 1 && surah != null && surah.bismillahPre && surah.number != 1 && surah.number != 9

/** This verse as a session-tracking position on [page]. */
fun QuranVerse.toRef(page: Int): VerseRef = VerseRef(surah = surah, ayah = ayah, page = page)
