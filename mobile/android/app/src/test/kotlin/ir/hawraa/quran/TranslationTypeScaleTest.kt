package ir.hawraa.quran

import ir.hawraa.quran.ui.quran.translationLineHeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TranslationTypeScaleTest {

    @Test
    fun body_medium_gets_a_little_more_than_half_again_its_size() {
        assertEquals(21.7f, translationLineHeight(14f), 0.001f)
    }

    @Test
    fun the_ratio_scales_with_the_type_size() {
        assertEquals(43.4f, translationLineHeight(28f), 0.001f)
        assertEquals(10.85f, translationLineHeight(7f), 0.001f)
    }

    @Test
    fun a_line_never_collapses_below_its_own_em() {
        assertTrue(translationLineHeight(14f) > 14f)
        assertTrue(translationLineHeight(7f) > 7f)
    }

    @Test
    fun a_zero_size_is_still_zero() {
        assertEquals(0f, translationLineHeight(0f), 0.001f)
    }
}
