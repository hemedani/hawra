package ir.hawraa.quran

import ir.hawraa.quran.data.quran.QuranContentDto
import ir.hawraa.quran.domain.quran.ContentLayer
import ir.hawraa.quran.domain.quran.LayerKind
import ir.hawraa.quran.domain.quran.QuranContent
import ir.hawraa.quran.domain.quran.QuranPage
import ir.hawraa.quran.domain.quran.QuranVerse
import ir.hawraa.quran.domain.quran.SurahInfo
import ir.hawraa.quran.domain.quran.VerseTranslation
import ir.hawraa.quran.domain.search.SearchEngine
import ir.hawraa.quran.domain.search.SearchIndex
import java.io.File
import kotlinx.serialization.json.Json

/**
 * The real bundled mushaf for search tests — the actual `pages-v2.json`, not a fixture.
 *
 * Decoding mirrors `QuranContentRepository.loadBase()` without needing a `Context`, so the engine
 * is exercised against all 6 236 verses and both bundled translations on the plain JVM.
 */
internal object SearchTestCorpus {

    val content: QuranContent by lazy {
        val raw = File("src/main/assets/quran/pages-v2.json").readText()
        val dto = Json { ignoreUnknownKeys = true }.decodeFromString<QuranContentDto>(raw)
        QuranContent(
            schemaVersion = dto.schemaVersion,
            mushaf = dto.mushaf,
            basmalaUthmani = dto.basmalaUthmani,
            layers = dto.layers.mapNotNull { layer ->
                LayerKind.fromWire(layer.kind)?.let {
                    ContentLayer(
                        key = layer.key,
                        kind = it,
                        nameFa = layer.nameFa,
                        nameEn = layer.nameEn,
                        language = layer.language,
                    )
                }
            },
            surahs = dto.surahs.associate { surah ->
                surah.number to SurahInfo(
                    number = surah.number,
                    nameArabic = surah.nameArabic,
                    nameFa = surah.nameFa,
                    nameEn = surah.nameEn,
                    ayahCount = surah.ayahCount,
                    revelationPlace = surah.revelationPlace,
                    bismillahPre = surah.bismillahPre,
                )
            },
            pages = dto.pages.map { page ->
                QuranPage(
                    page = page.page,
                    juz = page.juz,
                    verses = page.verses.map { verse ->
                        QuranVerse(
                            key = verse.key,
                            surah = verse.surah,
                            ayah = verse.ayah,
                            textUthmani = verse.textUthmani,
                            translations = verse.translations.map {
                                VerseTranslation(key = it.key, text = it.text)
                            },
                            commentaries = verse.commentaries.map {
                                VerseTranslation(key = it.key, text = it.text)
                            },
                            juz = verse.juz,
                            hizb = verse.hizb,
                            rubElHizb = verse.rubElHizb,
                            sajdah = verse.sajdah,
                        )
                    },
                )
            },
        )
    }

    val index: SearchIndex by lazy { SearchIndex(content) }
    val engine: SearchEngine by lazy { SearchEngine(index) }
}
