package ir.hawraa.quran.data.quran

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import ir.hawraa.quran.domain.quran.ContentLayer
import ir.hawraa.quran.domain.quran.LayerKind
import ir.hawraa.quran.domain.quran.QuranContent
import ir.hawraa.quran.domain.quran.QuranPage
import ir.hawraa.quran.domain.quran.QuranVerse
import ir.hawraa.quran.domain.quran.SurahInfo
import ir.hawraa.quran.domain.quran.TranslationKeys
import ir.hawraa.quran.domain.quran.VerseTranslation
import ir.hawraa.quran.domain.quran.mergedWith
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/**
 * Reads the bundled, versioned Quran content and overlays any installed text packs. Offline by
 * construction: the asset ships inside the APK, nothing is fetched at runtime (product invariant:
 * sacred text is never downloaded or mutated).
 *
 * Single owner of the asset. The base is parsed once and cached for the process lifetime; the
 * merged view (base + installed packs) is rebuilt only when the installed key set changes or a
 * caller invalidates it after an install/remove (plan 09 AD42).
 */
@Singleton
class QuranContentRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val packs: ContentPackStore? = null,
) {
    private val json = Json { ignoreUnknownKeys = true }

    private val mutex = Mutex()

    private var base: QuranContent? = null

    @Volatile
    private var merged: QuranContent? = null

    @Volatile
    private var mergedKeys: Set<String>? = null

    /** The catalogue's pack order, so installed layers follow it rather than sorting alphabetically. */
    @Volatile
    private var catalogueOrder: List<String>? = null

    /** Call after installing or removing a pack so the next read rebuilds the merged view. */
    fun invalidatePacks() {
        merged = null
        mergedKeys = null
    }

    suspend fun content(): QuranContent = mutex.withLock {
        val base = base ?: loadBase().also { base = it }
        val store = packs ?: return base
        val keys = store.installedNow()
        merged?.let { if (keys == mergedKeys) return it }
        // Decoding up to ~6 MB of pack JSON and mapping 6,236 verses must not run on the caller's
        // dispatcher: every caller is a ViewModel on Main, and AD45's "no visible reader stall"
        // applies to the merged view, not just the bundled base.
        withContext(Dispatchers.IO) {
            val order = packOrder()
            val ordered = keys.sortedWith(
                compareBy(
                    { key -> order.indexOf(key).let { if (it < 0) Int.MAX_VALUE else it } },
                    { it },
                ),
            )
            val texts = ordered.mapNotNull { key ->
                store.read(key)?.let { raw ->
                    runCatching { ContentPackCodec.pack(raw, expectedKey = key) }.getOrNull()
                }
            }
            base.mergedWith(texts).also {
                merged = it
                mergedKeys = keys
            }
        }
    }

    /** The bundled catalogue's key order, read once; empty if it cannot be read. */
    private suspend fun packOrder(): List<String> {
        catalogueOrder?.let { return it }
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                val raw = context.assets.open(CATALOGUE_ASSET).bufferedReader().use { it.readText() }
                ContentPackCodec.catalogue(raw).map { it.key }
            }.getOrDefault(emptyList())
        }
        catalogueOrder = loaded
        return loaded
    }

    private suspend fun loadBase(): QuranContent = withContext(Dispatchers.IO) {
        val raw = context.assets.open(ASSET_PATH).bufferedReader().use { it.readText() }
        val dto = json.decodeFromString<QuranContentDto>(raw)
        QuranContent(
            schemaVersion = dto.schemaVersion,
            mushaf = dto.mushaf,
            basmalaUthmani = dto.basmalaUthmani,
            layers = dto.layers.mapNotNull { l ->
                LayerKind.fromWire(l.kind)?.let {
                    ContentLayer(
                        key = l.key,
                        kind = it,
                        nameFa = l.nameFa,
                        nameEn = l.nameEn,
                        language = l.language,
                    )
                }
            },
            surahs = dto.surahs.associate { s ->
                s.number to SurahInfo(
                    number = s.number,
                    nameArabic = s.nameArabic,
                    nameFa = s.nameFa,
                    nameEn = s.nameEn,
                    ayahCount = s.ayahCount,
                    revelationPlace = s.revelationPlace,
                    bismillahPre = s.bismillahPre,
                )
            },
            pages = dto.pages.map { p ->
                QuranPage(
                    page = p.page,
                    juz = p.juz,
                    verses = p.verses.map { v ->
                        QuranVerse(
                            key = v.key,
                            surah = v.surah,
                            ayah = v.ayah,
                            textUthmani = v.textUthmani,
                            translations = translationsOf(v),
                            commentaries = v.commentaries.map {
                                VerseTranslation(key = it.key, text = it.text)
                            },
                            juz = v.juz,
                            hizb = v.hizb,
                            rubElHizb = v.rubElHizb,
                            sajdah = v.sajdah,
                        )
                    },
                )
            },
        )
    }

    /**
     * Translations for one verse.
     *
     * The v2 asset emits a `translations` array keyed by the Tanzil identifiers
     * (`fa.ansarian`, …); the v1 shape carried a single `translationFa`. Both map to the
     * same keyed list, so the reader never needs to know which one it is looking at.
     */
    private fun translationsOf(verse: VerseDto): List<VerseTranslation> {
        if (verse.translations.isNotEmpty()) {
            return verse.translations.map { VerseTranslation(key = it.key, text = it.text) }
        }
        if (verse.translationFa.isBlank()) return emptyList()
        return listOf(
            VerseTranslation(key = TranslationKeys.LEGACY_ANSARIAN, text = verse.translationFa),
        )
    }

    private companion object {
        const val ASSET_PATH = "quran/pages-v2.json"
        const val CATALOGUE_ASSET = "quran/content-catalogue.json"
    }
}
