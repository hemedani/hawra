package ir.hawraa.quran

import ir.hawraa.quran.domain.quran.ContentLayer
import ir.hawraa.quran.domain.quran.LayerKind
import org.junit.Assert.assertEquals
import org.junit.Test

/** The player's translation label uses the reader's own "no kind word" rule. */
class TranslationNameTest {

    private val layer = ContentLayer(
        key = "fa.ansarian",
        kind = LayerKind.TRANSLATION,
        nameFa = "ترجمهٔ انصاریان",
        nameEn = "Translation Ansarian (Persian)",
        language = "fa",
    )

    @Test
    fun the_name_drops_its_kind_word_in_both_scripts() {
        assertEquals("انصاریان", layer.shortName(true))
        assertEquals("Ansarian", layer.shortName(false))
    }

    @Test
    fun a_layer_named_only_by_its_kind_keeps_a_name() {
        val bare = layer.copy(nameFa = "ترجمه", nameEn = "Translation")
        assertEquals("ترجمه", bare.shortName(true))
        assertEquals("Translation", bare.shortName(false))
    }
}
