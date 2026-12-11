package ir.hawraa.quran

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import ir.hawraa.quran.data.quran.QuranContentRepository
import ir.hawraa.quran.domain.quran.WaqfHint
import ir.hawraa.quran.domain.quran.WaqfSigns
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The waqf signs and the words they annotate, checked against the real Uthmani asset: the counts
 * here are properties of the bundled text, not of invented strings.
 *
 * The renderer depends on two claims made here — that a sign always belongs to exactly one word,
 * and that a word almost never carries two meanings — because it clips the waqf ink layer to a
 * word box and paints one colour per box.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class WaqfSignsTest {

    private val content by lazy {
        val context = ApplicationProvider.getApplicationContext<Context>()
        runBlocking { QuranContentRepository(context).content() }
    }

    private val verses by lazy {
        content.pages.flatMap { it.verses }.map { it.textUthmani }
    }

    private fun verse(surah: Int, ayah: Int): String =
        content.pages.flatMap { it.verses }.first { it.surah == surah && it.ayah == ayah }.textUthmani

    // --- the seven Madinah signs, plus the legacy ط, and what they say ----------------

    @Test
    fun every_sajavandi_sign_carries_a_meaning() {
        for (code in 0x06D6..0x06DC) {
            assertTrue("U+%04X".format(code), WaqfSigns.hint(code.toChar()) != null)
        }
        assertEquals(WaqfHint.STOP, WaqfSigns.hint('\u0615')) // ؕ ط — وقف مطلق (legacy)
        assertNull(WaqfSigns.hint('\u06DD')) // end of ayah — a marker, not an instruction
        assertNull(WaqfSigns.hint('\u06E1')) // sukun
        assertNull(WaqfSigns.hint('\u06E2')) // ۢ — rasm/tajwid annotation, not a waqf instruction
        assertNull(WaqfSigns.hint('\u06EC')) // ۬ — ishmam here, not a waqf instruction
    }

    @Test
    fun the_meanings_follow_the_mushaf_legend() {
        assertEquals(WaqfHint.CONTINUE, WaqfSigns.hint('\u06D6')) // صلى — الوصل أولى
        assertEquals(WaqfHint.STOP, WaqfSigns.hint('\u06D7')) //     قلى — الوقف أولى
        assertEquals(WaqfHint.STOP, WaqfSigns.hint('\u06D8')) //     م   — لازم
        assertEquals(WaqfHint.PROHIBITED, WaqfSigns.hint('\u06D9')) // لا — لا تقف (red)
        assertEquals(WaqfHint.OPEN, WaqfSigns.hint('\u06DA')) //     ج   — جائز
        assertEquals(WaqfHint.STOP, WaqfSigns.hint('\u06DB')) //     ∴   — تعانق
        assertEquals(WaqfHint.CONTINUE, WaqfSigns.hint('\u06DC')) // س   — سكتة
    }

    @Test
    fun the_hint_keys_survive_a_round_trip() {
        for (hint in WaqfHint.entries) {
            assertEquals(hint, WaqfHint.fromKey(hint.key))
        }
        assertNull(WaqfHint.fromKey("nonsense"))
        assertNull(WaqfHint.fromKey(null))
    }

    // --- the book --------------------------------------------------------------------

    @Test
    fun the_whole_book_carries_exactly_these_signs() {
        val counts = verses.flatMap { text -> WaqfSigns.ranges(text).map { it.hint } }
            .groupingBy { it }
            .eachCount()
        // The 68 prohibited stops (لا, U+06D9) restored from Tanzil have their own ink now.
        assertEquals(
            mapOf(
                WaqfHint.OPEN to 2083,
                WaqfHint.CONTINUE to 1659,
                WaqfHint.STOP to 538,
                WaqfHint.PROHIBITED to 68,
            ),
            counts,
        )
    }

    @Test
    fun every_sign_belongs_to_exactly_one_reported_word() {
        var words = 0
        for (text in verses) {
            val reported = WaqfSigns.words(text)
            words += reported.size
            // Ascending, disjoint, and each one really contains a sign.
            var previousEnd = -1
            for (word in reported) {
                assertTrue("${word.start} > $previousEnd in «$text»", word.start >= previousEnd)
                previousEnd = word.end
                val slice = text.substring(word.start, word.end)
                assertTrue("blank word «$slice»", slice.isNotBlank())
                assertTrue("no sign in «$slice»", WaqfSigns.hasAny(slice))
            }
            // And the other way round: no sign is left outside a reported word.
            val covered = reported.sumOf { word -> WaqfSigns.ranges(text.substring(word.start, word.end)).size }
            assertEquals(WaqfSigns.ranges(text).size, covered)
        }
        assertEquals(4345, words)
    }

    @Test
    fun two_words_in_the_book_carry_two_meanings() {
        val mixed = content.pages.flatMap { it.verses }.filter { verse ->
            WaqfSigns.words(verse.textUthmani).any { word ->
                WaqfSigns.ranges(verse.textUthmani.substring(word.start, word.end))
                    .map { it.hint }
                    .distinct()
                    .size > 1
            }
        }.map { "${it.surah}:${it.ayah}" }
        // `مَّرۡقَدِنَاۜۗ` (يس 52): سكتة says carry on, قلى says stop → STOP wins.
        // `مَلَٰٓئِكَةࣰۖۙ` (المدّثر 31): صلى says carry on, لا says do not stop → PROHIBITED wins.
        // The rank order in WaqfHint is what resolves both, and the renderer paints in that order.
        assertEquals(listOf("36:52", "74:31"), mixed)
        fun winningHint(key: String): WaqfHint {
            val text = verse(key.substringBefore(':').toInt(), key.substringAfter(':').toInt())
            return WaqfSigns.words(text).single { word ->
                WaqfSigns.ranges(text.substring(word.start, word.end)).map { it.hint }.distinct().size > 1
            }.hint
        }
        assertEquals(WaqfHint.STOP, winningHint("36:52"))
        assertEquals(WaqfHint.PROHIBITED, winningHint("74:31"))
    }

    // --- individual verses -----------------------------------------------------------

    @Test
    fun the_prohibited_stop_gets_its_own_hint() {
        val text = verse(2, 262)
        val word = WaqfSigns.words(text).single { '\u06D9' in text.substring(it.start, it.end) }
        assertEquals(WaqfHint.PROHIBITED, word.hint)
        assertEquals("أَذࣰىۙ", text.substring(word.start, word.end))
    }

    @Test
    fun a_verse_without_signs_reports_nothing() {
        val text = verse(1, 2)
        assertFalse(WaqfSigns.hasAny(text))
        assertTrue(WaqfSigns.ranges(text).isEmpty())
        assertTrue(WaqfSigns.words(text).isEmpty())
    }

    @Test
    fun the_words_of_al_baqarah_2_are_reported_with_their_meaning() {
        val text = verse(2, 2)
        val words = WaqfSigns.words(text).map { text.substring(it.start, it.end) to it.hint }
        // Both ۛ marks are تعانق — stop at one of the two, never both.
        assertEquals(
            listOf("رَيۡبَۛ" to WaqfHint.STOP, "فِيهِۛ" to WaqfHint.STOP),
            words,
        )
    }
}
