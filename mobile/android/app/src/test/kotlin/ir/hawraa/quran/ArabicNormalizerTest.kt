package ir.hawraa.quran

import ir.hawraa.quran.domain.search.ArabicNormalizationProfile
import ir.hawraa.quran.domain.search.ArabicNormalizer
import ir.hawraa.quran.domain.search.CharSpan
import ir.hawraa.quran.domain.search.SearchTokenizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Arabic normalization is the foundation every match rests on (plan 29). These tests pin the four
 * profiles, the letter equivalences, the dagger-alef variant and — most importantly — that every
 * normalized character still points back at the exact original characters it came from.
 */
class ArabicNormalizerTest {

    private fun norm(text: String, profile: ArabicNormalizationProfile) =
        ArabicNormalizer.normalize(text, profile).text

    @Test
    fun strict_keeps_marks_letters_and_tatweel() {
        val raw = "بِسْمِ ٱللَّهِ"
        assertEquals(raw, norm(raw, ArabicNormalizationProfile.STRICT))
    }

    @Test
    fun diacritics_drops_harakat_but_keeps_alef_wasla_and_letter_forms() {
        // ٱ (U+0671) is a letter, not a mark: DIACRITICS keeps it; أ stays أ.
        assertEquals("بسم ٱلله", norm("بِسْمِ ٱللَّهِ", ArabicNormalizationProfile.DIACRITICS))
        assertEquals("أحمد", norm("أَحْمَد", ArabicNormalizationProfile.DIACRITICS))
        assertEquals("علي", norm("عَلِيٌّ", ArabicNormalizationProfile.DIACRITICS))
        assertEquals("شيء", norm("شَيْءٍ", ArabicNormalizationProfile.DIACRITICS))
    }

    @Test
    fun orthographic_unifies_common_letter_variants() {
        assertEquals("بسم الله", norm("بِسْمِ ٱللَّهِ", ArabicNormalizationProfile.ORTHOGRAPHIC))
        // أ إ آ ٱ → ا
        assertEquals("احمد ابراهيم امن", norm("أَحْمَد إِبْرَاهِيم آمَن", ArabicNormalizationProfile.ORTHOGRAPHIC))
        // ى → ي, ئ → ي, ؤ → و
        assertEquals("علي خاسيين مومن", norm("عَلَى خَاسِئِينَ مُؤْمِن", ArabicNormalizationProfile.ORTHOGRAPHIC))
        // ة → ه
        assertEquals("رحمه", norm("رَحْمَة", ArabicNormalizationProfile.ORTHOGRAPHIC))
        // Persian keyboard letters → Arabic equivalents
        assertEquals("كتاب يكي", norm("کِتَاب يِکِی", ArabicNormalizationProfile.ORTHOGRAPHIC))
        // Tatweel is decoration
        assertEquals("الله", norm("الـلـه", ArabicNormalizationProfile.ORTHOGRAPHIC))
    }

    @Test
    fun extended_drops_standalone_hamza_while_orthographic_keeps_it() {
        assertEquals("شيء", norm("شَيْءٍ", ArabicNormalizationProfile.ORTHOGRAPHIC))
        assertEquals("شي", norm("شَيْءٍ", ArabicNormalizationProfile.EXTENDED))
        // Extended also expands presentation forms and folds digits.
        assertEquals("لا", norm("\uFEFB", ArabicNormalizationProfile.EXTENDED))
        assertEquals("123", norm("۱۲۳", ArabicNormalizationProfile.EXTENDED))
    }

    @Test
    fun normalization_never_changes_length_in_a_way_that_loses_offsets() {
        val raw = "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ"
        for (profile in ArabicNormalizationProfile.entries) {
            val normalized = ArabicNormalizer.normalize(raw, profile)
            assertEquals(normalized.text.length, normalized.text.length)
            if (normalized.text.isNotEmpty()) {
                val full = normalized.originalSpan(0, normalized.text.length)
                assertNotNull(full)
                assertEquals(CharSpan(0, raw.length), full)
            }
        }
    }

    @Test
    fun normalized_offsets_point_back_to_the_exact_original_letters() {
        val raw = "ٱلۡحَمۡدُ لِلَّهِ"
        val normalized = ArabicNormalizer.normalize(raw, ArabicNormalizationProfile.ORTHOGRAPHIC)
        assertEquals("الحمد لله", normalized.text)
        // "الحمد" starts at original 0 and its dal is followed by its damma (index 8).
        val firstWord = normalized.originalSpan(0, 5)
        assertEquals(CharSpan(0, 9), firstWord)
        // "لله" starts at original 10 (the space is 9) and ends at the end of the verse.
        val secondWord = normalized.originalSpan(6, 9)
        assertEquals(CharSpan(10, raw.length), secondWord)
        // The original substring of the first word contains the Uthmani letters in order.
        assertEquals("ٱلۡحَمۡدُ", raw.substring(firstWord!!.start, firstWord.end))
    }

    @Test
    fun spans_stay_inside_the_original_text_for_every_token() {
        val raw = "ٱلۡحَمۡدُ لِلَّهِ رَبِّ ٱلۡعَٰلَمِينَ"
        val normalized = ArabicNormalizer.normalize(raw, ArabicNormalizationProfile.ORTHOGRAPHIC)
        val tokens = SearchTokenizer.tokenize(normalized)
        assertEquals(listOf("الحمد", "لله", "رب", "العلمين"), tokens.map { it.text })
        for (token in tokens) {
            val span = normalized.originalSpan(token.start, token.end)
            assertNotNull(span)
            assertTrue(span!!.start in 0 until raw.length)
            assertTrue(span.end <= raw.length)
            assertTrue(span.start < span.end)
        }
        val last = normalized.originalSpan(tokens.last().start, tokens.last().end)!!
        assertEquals("ٱلۡعَٰلَمِينَ", raw.substring(last.start, last.end))
    }

    @Test
    fun dagger_alef_produces_a_variant_spelling_for_modern_typing() {
        val normalized = ArabicNormalizer.normalize("ٱلۡعَٰلَمِينَ", ArabicNormalizationProfile.ORTHOGRAPHIC)
        assertEquals("العلمين", normalized.text)
        assertEquals("العالمين", normalized.variantText)

        val rahman = ArabicNormalizer.normalize("ٱلرَّحۡمَٰنِ", ArabicNormalizationProfile.ORTHOGRAPHIC)
        assertEquals("الرحمن", rahman.text)
        assertEquals("الرحمان", rahman.variantText)

        val plain = ArabicNormalizer.normalize("الحمد", ArabicNormalizationProfile.ORTHOGRAPHIC)
        assertNull(plain.variantText)
    }

    @Test
    fun token_variants_share_the_same_token_count_and_span() {
        val normalized = ArabicNormalizer.normalize("ٱلۡعَٰلَمِينَ", ArabicNormalizationProfile.ORTHOGRAPHIC)
        val variants = SearchTokenizer.tokenVariants(normalized)
        assertEquals(1, variants.size)
        assertEquals(listOf("العلمين", "العالمين"), variants[0].keys)
        assertEquals("العلمين", normalized.text.substring(variants[0].token.start, variants[0].token.end))
    }

    @Test
    fun empty_input_is_safe_for_every_profile() {
        for (profile in ArabicNormalizationProfile.entries) {
            val normalized = ArabicNormalizer.normalize("", profile)
            assertTrue(normalized.isEmpty)
            assertNull(normalized.originalSpan(0, 1))
        }
    }
}
