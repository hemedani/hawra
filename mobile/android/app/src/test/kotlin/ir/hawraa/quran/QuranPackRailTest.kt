package ir.hawraa.quran

import ir.hawraa.quran.domain.preset.PageLayerKind
import ir.hawraa.quran.domain.preset.PageLayout
import ir.hawraa.quran.domain.preset.Preset
import ir.hawraa.quran.domain.preset.PresetStep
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
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A downloaded pack reaches the reader through the same boundary as bundled content (plan 09 task
 * 6a): [QuranContent.mergedWith] adds it to `layers`, and [PageLayout.fromPreset] — the divider label's only
 * source of truth — lists it by name. Removing the pack returns the base, so a preset that names it
 * degrades to a missing pane exactly like a preset naming a bundled key that never existed.
 */
class QuranPackRailTest {

    private fun verse(surah: Int, ayah: Int) = QuranVerse(
        key = "$surah:$ayah",
        surah = surah,
        ayah = ayah,
        textUthmani = "arabic $surah:$ayah",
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

    private fun fooladvandPack() = TextLayerPack(
        key = "fa.fooladvand",
        kind = LayerKind.TRANSLATION,
        nameFa = "فولادوند",
        nameEn = "Fooladvand",
        language = "fa",
        verses = mapOf("1:1" to "فولادوند ۱:۱", "1:2" to "فولادوند ۱:۲"),
    )

    private fun presetWith(key: String) = Preset(
        clientId = "layout",
        name = "چیدمان",
        steps = listOf(PresetStep.ayah(), PresetStep.translation(key)),
    )

    @Test
    fun a_preset_naming_an_installed_pack_lists_it_as_a_layer() {
        val merged = base().mergedWith(listOf(fooladvandPack()))

        val layers = PageLayout.fromPreset(presetWith("fa.fooladvand"), merged.layers)

        assertEquals(listOf("", "fa.fooladvand"), layers.map { it.key })
        assertEquals(PageLayerKind.TRANSLATION, layers[1].kind)
        assertEquals("فولادوند", layers[1].nameFa)
    }

    @Test
    fun the_arranged_verse_carries_the_packs_own_text() {
        val merged = base().mergedWith(listOf(fooladvandPack()))

        val first = merged.pages[0].verses.first()

        assertEquals("فولادوند ۱:۱", first.translations.single { it.key == "fa.fooladvand" }.text)
    }

    @Test
    fun removing_the_pack_drops_the_layer_and_its_text() {
        val base = base()
        val preset = presetWith("fa.fooladvand")

        val layers = PageLayout.fromPreset(preset, base.layers)

        assertEquals(listOf(""), layers.map { it.key })
        assertTrue(base.pages[0].verses.first().translations.none { it.key == "fa.fooladvand" })
    }

    @Test
    fun a_removed_pack_degrades_like_a_bundled_key_that_never_existed() {
        val preset = presetWith("fa.fooladvand")
        val missing = presetWith("fa.does-not-exist")

        assertEquals(
            PageLayout.fromPreset(missing, base().layers).map { it.key },
            PageLayout.fromPreset(preset, base().layers).map { it.key },
        )
    }
}
