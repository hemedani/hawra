package ir.hawraa.quran

import ir.hawraa.quran.ui.quran.mahiNumberScale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `MahiMark` sizes its numeral so a large ayah number can never spill out of the chamber.
 * The input is the already-formatted label (Persian digits on the reading surface).
 */
class MahiMarkScaleTest {

    @Test
    fun empty_label_is_full_scale() {
        assertEquals(1f, mahiNumberScale(""), 0f)
    }

    @Test
    fun single_digit_is_full_scale_persian() {
        assertEquals(1f, mahiNumberScale("۱"), 0f)
        assertEquals(1f, mahiNumberScale("۹"), 0f)
    }

    @Test
    fun single_digit_is_full_scale_latin() {
        assertEquals(1f, mahiNumberScale("1"), 0f)
        assertEquals(1f, mahiNumberScale("9"), 0f)
    }

    @Test
    fun two_digit_shrinks_slightly_persian() {
        assertEquals(0.92f, mahiNumberScale("۱۲"), 0f)
        assertEquals(0.92f, mahiNumberScale("۹۹"), 0f)
    }

    @Test
    fun two_digit_shrinks_slightly_latin() {
        assertEquals(0.92f, mahiNumberScale("12"), 0f)
        assertEquals(0.92f, mahiNumberScale("99"), 0f)
    }

    @Test
    fun three_digit_shrinks_more_max_ayah_286_persian() {
        assertEquals(0.78f, mahiNumberScale("۱۲۸"), 0f)
        assertEquals(0.78f, mahiNumberScale("۲۸۶"), 0f)
        assertEquals(0.78f, mahiNumberScale("۱۰۰"), 0f)
    }

    @Test
    fun three_digit_shrinks_more_max_ayah_286_latin() {
        assertEquals(0.78f, mahiNumberScale("128"), 0f)
        assertEquals(0.78f, mahiNumberScale("286"), 0f)
    }

    @Test
    fun scale_never_below_floor() {
        assertTrue(mahiNumberScale("۱۲۸۶") >= 0.72f)
        assertTrue(mahiNumberScale("123456789") >= 0.72f)
    }

    @Test
    fun scale_monotonic_with_digit_count() {
        val one = mahiNumberScale("۱")
        val two = mahiNumberScale("۱۲")
        val three = mahiNumberScale("۱۲۸")
        assertTrue(one >= two && two >= three)
    }
}
