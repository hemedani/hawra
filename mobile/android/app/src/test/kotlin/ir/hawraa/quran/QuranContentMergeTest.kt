package ir.hawraa.quran

import ir.hawraa.quran.domain.quran.ContentLayer
import ir.hawraa.quran.domain.quran.LayerKind
import ir.hawraa.quran.domain.quran.QuranContent
import ir.hawraa.quran.domain.quran.QuranPage
import ir.hawraa.quran.domain.quran.QuranVerse
import ir.hawraa.quran.domain.quran.SurahInfo
import ir.hawraa.quran.domain.quran.TextLayerPack
import ir.hawraa.quran.domain.quran.VerseTranslation
import ir.hawraa.quran.domain.quran.mergedWith
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Downloaded text packs live at the content boundary (plan 09 AD42): merging adds a layer and its
 * per-verse text, is gap-tolerant, and removing the pack returns exactly the base.
 */
class QuranContentMergeTest {

    private fun verse(surah: Int, ayah: Int, text: String = "arabic $surah:$ayah") = QuranVerse(
        key = "$surah:$ayah",
        surah = surah,
        ayah = ayah,
        textUthmani = text,
        translations = listOf(VerseTranslation("fa.ansarian", "ansarian $surah:$ayah")),
        juz = 1,
        hizb = 1,
        rubElHizb = 1,
        sajdah = null,
    )

    private fun base(): QuranContent = QuranContent(
        schemaVersion = 2,
        mushaf = "madani-604",
        basmalaUthmani = "بسم الله",
        surahs = mapOf(
            1 to SurahInfo(1, "الفاتحة", "فاتحه", "Al-Fatiha", 7, "makkah", false),
            2 to SurahInfo(2, "البقرة", "بقره", "Al-Baqarah", 286, "madinah", true),
        ),
        pages = listOf(
            QuranPage(1, 1, listOf(verse(1, 1), verse(1, 2))),
            QuranPage(2, 1, listOf(verse(2, 1))),
        ),
        layers = listOf(ContentLayer("fa.ansarian", LayerKind.TRANSLATION, "انصاریان", "Ansarian", "fa")),
    )

    private fun pack(
        key: String,
        kind: LayerKind,
        verses: Map<String, String>,
        nameFa: String = key,
    ) = TextLayerPack(
        key = key,
        kind = kind,
        nameFa = nameFa,
        nameEn = key,
        language = "fa",
        verses = verses,
    )

    @Test
    fun a_translation_pack_adds_a_layer_and_per_verse_text() {
        val merged = base().mergedWith(
            listOf(pack("fa.fooladvand", LayerKind.TRANSLATION, mapOf("1:1" to "فولادوند ۱:۱"))),
        )

        assertEquals(listOf("fa.ansarian", "fa.fooladvand"), merged.layers.map { it.key })
        assertEquals("فولادوند ۱:۱", merged.pages[0].verses[0].translations.single { it.key == "fa.fooladvand" }.text)
    }

    @Test
    fun a_tafsir_pack_lands_in_commentaries_not_translations() {
        val merged = base().mergedWith(
            listOf(pack("ar.muyassar", LayerKind.TAFSIR, mapOf("2:1" to "تفسیر"))),
        )

        val verse = merged.pages[1].verses.single()
        assertEquals("تفسیر", verse.commentaries.single { it.key == "ar.muyassar" }.text)
        assertTrue(verse.translations.none { it.key == "ar.muyassar" })
    }

    @Test
    fun a_verse_missing_from_the_pack_keeps_the_base_text() {
        val merged = base().mergedWith(
            listOf(pack("fa.fooladvand", LayerKind.TRANSLATION, mapOf("1:1" to "only one verse"))),
        )

        val second = merged.pages[0].verses[1]
        assertEquals(listOf("fa.ansarian"), second.translations.map { it.key })
    }

    @Test
    fun removing_a_pack_returns_exactly_the_base() {
        val base = base()
        assertSame(base, base.mergedWith(emptyList()))
    }

    @Test
    fun a_pack_never_duplicates_a_bundled_layer() {
        val merged = base().mergedWith(
            listOf(pack("fa.ansarian", LayerKind.TRANSLATION, mapOf("1:1" to "shadow"))),
        )

        assertEquals(listOf("fa.ansarian"), merged.layers.map { it.key })
        assertEquals("ansarian 1:1", merged.pages[0].verses[0].translations.single().text)
    }

    @Test
    fun layers_are_bundled_first_then_in_pack_order() {
        val merged = base().mergedWith(
            listOf(
                pack("ar.muyassar", LayerKind.TAFSIR, emptyMap()),
                pack("fa.khorramshahi", LayerKind.TRANSLATION, emptyMap()),
            ),
        )

        assertEquals(
            listOf("fa.ansarian", "ar.muyassar", "fa.khorramshahi"),
            merged.layers.map { it.key },
        )
    }
}
