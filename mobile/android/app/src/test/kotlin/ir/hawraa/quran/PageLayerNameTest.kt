package ir.hawraa.quran

import ir.hawraa.quran.domain.preset.PageLayer
import ir.hawraa.quran.domain.preset.PageLayerKind
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The label on the rule above a layer's pane (round 4, D49): the kind word is dropped, because the
 * mark beside the name already says it — «ترجمه انصاریان» under a book glyph prints the same fact
 * twice, and it is what forced the old label into two rotated columns.
 */
class PageLayerNameTest {

    private fun layer(nameFa: String, nameEn: String) = PageLayer(
        kind = PageLayerKind.TRANSLATION,
        key = "k",
        nameFa = nameFa,
        nameEn = nameEn,
        hasAudio = false,
    )

    @Test
    fun a_persian_translation_loses_its_kind_word() {
        assertEquals("انصاریان", layer("ترجمه انصاریان", "Ansarian").shortName(persian = true))
        assertEquals("فولادوند", layer("ترجمه فولادوند", "Fooladvand").shortName(persian = true))
        assertEquals("خرمشاهی", layer("ترجمه خرمشاهی", "Khorramshahi").shortName(persian = true))
    }

    @Test
    fun a_tafsir_loses_its_kind_word_and_its_language_tag() {
        assertEquals(
            "بسیار ساده",
            layer("تفسیر بسیار ساده (عربی)", "Tafsir Muyassar (Arabic)").shortName(persian = true),
        )
        assertEquals(
            "Muyassar",
            layer("تفسیر بسیار ساده (عربی)", "Tafsir Muyassar (Arabic)").shortName(persian = false),
        )
    }

    @Test
    fun an_english_name_loses_its_kind_word() {
        assertEquals("Ansarian", layer("ترجمه انصاریان", "Translation Ansarian").shortName(false))
        assertEquals("Al-Mizan", layer("المیزان", "Tafsir Al-Mizan").shortName(false))
    }

    @Test
    fun a_name_that_is_only_a_kind_word_is_left_whole() {
        // Stripping would leave nothing; a blank label is worse than a redundant one.
        assertEquals("تفسیر", layer("تفسیر", "Tafsir").shortName(persian = true))
    }

    @Test
    fun a_name_without_a_kind_word_is_untouched() {
        assertEquals("المیزان", layer("المیزان", "Al-Mizan").shortName(persian = true))
    }

    @Test
    fun the_english_fallback_holds_when_the_persian_name_is_blank() {
        assertEquals("Khorramshahi", layer("", "Translation Khorramshahi").shortName(persian = true))
    }
}
