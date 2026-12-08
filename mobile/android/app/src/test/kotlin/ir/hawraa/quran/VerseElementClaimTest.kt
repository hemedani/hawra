package ir.hawraa.quran

import ir.hawraa.quran.domain.quran.VerseElement
import ir.hawraa.quran.domain.quran.orNullWhenEnded
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** A finished one-verse run must hand its seal back to "play", not leave a dead resume claim. */
class VerseElementClaimTest {

    private val element = VerseElement.verse(1, 3)

    @Test
    fun a_paused_run_keeps_its_seal_claim() {
        assertEquals(element, element.orNullWhenEnded(ended = false))
    }

    @Test
    fun a_finished_run_releases_its_seal_claim() {
        assertNull(element.orNullWhenEnded(ended = true))
        assertNull(null.orNullWhenEnded(ended = false))
    }
}
