package ir.hawraa.quran

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import ir.hawraa.quran.data.quran.QuranContentRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Gates the text encoding against the owner's reference mushaf. The QPC API payload uses
 * U+065E/U+0656 for dammatan/kasratan; the reference (Inoor / Ketab Mobin) uses the open
 * forms U+08F1/U+08F2. `tools/build-quran-assets.py` re-encodes them at build time — these
 * tests stop anyone "fixing" the asset back to the API's bytes, and pin the four verses the
 * owner reported.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class QuranTextEncodingTest {

    private val content by lazy {
        val context = ApplicationProvider.getApplicationContext<Context>()
        runBlocking { QuranContentRepository(context).content() }
    }

    private val verses by lazy { content.pages.flatMap { it.verses } }

    private fun verse(surah: Int, ayah: Int): String =
        verses.first { it.surah == surah && it.ayah == ayah }.textUthmani

    @Test
    fun reported_verses_match_the_reference_mushaf() {
        assertEquals("وَإِنَّ ٱلدِّينَ لَوَٰقِعࣱ", verse(51, 6))
        assertEquals("إِنَّكُمۡ لَفِي قَوۡلࣲ مُّخۡتَلِفࣲ", verse(51, 8))
        assertEquals("إِنَّ ٱلۡمُتَّقِينَ فِي جَنَّٰتࣲ وَعُيُونٍ", verse(51, 15))
        assertEquals(
            "فَفِرُّوٓاْ إِلَى ٱللَّهِۖ إِنِّي لَكُم مِّنۡهُ نَذِيرࣱ مُّبِينࣱ",
            verse(51, 50),
        )
        // The owner's first example is still right after the re-encoding.
        assertTrue(verse(8, 72).contains("وَلَٰيَتِهِم"))
        // Prohibited stop (لا) — Tanzil has it, the QPC payload drops it; the builder now
        // attaches it to the word the Madinah mushaf prints it above.
        assertEquals("أَذࣰىۙ", verse(2, 262).split(Regex("\\s+")).first { 'ۙ' in it })
    }

    @Test
    fun prohibited_stop_signs_are_attached_and_complete() {
        val marked = verses.filter { 'ۙ' in it.textUthmani }
        assertEquals(64, marked.size)
        assertEquals(68, marked.sumOf { v -> v.textUthmani.count { c -> c == '\u06d9' } })
        for (verse in marked) {
            for (word in verse.textUthmani.split(Regex("\\s+"))) {
                if ('ۙ' in word) assertTrue("لا must attach to its word", word.endsWith('ۙ'))
                assertFalse('\u0657' in word)
            }
        }
        assertFalse(verses.any { '\u0657' in it.textUthmani })
        assertTrue(verses.any { '\u08f0' in it.textUthmani })
    }

    @Test
    fun qpc_tanwin_codepoints_do_not_survive_the_build() {
        for (verse in verses) {
            assertFalse("51:6-style dammatan leaked into the asset", '\u065e' in verse.textUthmani)
            assertFalse("51:8-style kasratan leaked into the asset", '\u0656' in verse.textUthmani)
        }
        assertTrue(verses.any { '\u08f1' in it.textUthmani })
        assertTrue(verses.any { '\u08f2' in it.textUthmani })
    }

    @Test
    fun fathatan_and_the_small_high_noon_are_not_tanwin() {
        // U+064B and U+06E8 are already exactly what the reference prints; a blanket
        // "normalise all tanwin" pass must not swallow either of them.
        assertEquals("وَقُلۡنَا يَٰٓـَٔادَمُ ٱسۡكُنۡ أَنتَ وَزَوۡجُكَ ٱلۡجَنَّةَ وَكُلَا مِنۡهَا رَغَدًا حَيۡثُ شِئۡتُمَا وَلَا تَقۡرَبَا هَٰذِهِ ٱلشَّجَرَةَ فَتَكُونَا مِنَ ٱلظَّٰلِمِينَ", verse(2, 35))
        assertTrue(verse(21, 88).contains("نُـۨجِي"))
    }
}
