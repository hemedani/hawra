package ir.hawraa.quran

import ir.hawraa.quran.domain.quran.VerseElement
import ir.hawraa.quran.domain.quran.VerseLayer
import ir.hawraa.quran.domain.quran.VerseSelection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The selection is **single** (round 8 follow-up): one verse or one layer at a time. Tapping a
 * second element replaces the first, so the floating box always describes exactly one thing and
 * can never silently act on a set the reader forgot they picked.
 */
class VerseSelectionTest {

    private val verse = VerseElement.verse(surah = 1, ayah = 3)
    private val ansarian = VerseElement.translation(1, 3, "ansarian")
    private val another = VerseElement.translation(1, 3, "ghomshei")

    @Test
    fun selecting_the_verse_does_not_select_its_translation() {
        val selection = VerseSelection().toggle(verse)

        assertTrue(selection.isSelected(verse))
        assertFalse(selection.isSelected(ansarian))
        assertFalse(selection.isSelected(1, 3, VerseLayer.TRANSLATION))
        assertTrue(selection.isSelected(1, 3, VerseLayer.VERSE))
    }

    @Test
    fun selecting_a_translation_does_not_select_the_verse() {
        val selection = VerseSelection().toggle(ansarian)

        assertTrue(selection.isSelected(ansarian))
        assertFalse(selection.isSelected(verse))
        assertFalse(selection.isSelected(1, 3, VerseLayer.VERSE))
    }

    @Test
    fun selecting_another_element_replaces_the_first() {
        val selection = VerseSelection().toggle(ansarian).toggle(another)

        assertTrue(selection.isSelected(another))
        assertFalse("single select — the first translation must be dropped", selection.isSelected(ansarian))
        assertEquals(another, selection.active)
    }

    @Test
    fun toggling_the_selected_element_off_clears_the_selection() {
        val selection = VerseSelection().toggle(verse).toggle(verse)

        assertTrue(selection.isEmpty)
        assertNull(selection.active)
    }

    @Test
    fun active_is_the_picked_element() {
        assertEquals(verse, VerseSelection().toggle(verse).active)
        assertEquals(ansarian, VerseSelection().toggle(ansarian).active)
    }

    @Test
    fun focus_is_per_ayah_not_per_element() {
        val selection = VerseSelection().toggle(ansarian)

        // Drives the "peek at translations" rule, which must fire for the tapped
        // translation's own ayah and for no other.
        assertTrue(selection.isFocused(1, 3))
        assertFalse(selection.isFocused(1, 4))
        assertFalse(selection.isFocused(2, 3))
    }

    @Test
    fun an_empty_selection_is_not_focused_anywhere() {
        val selection = VerseSelection()

        assertTrue(selection.isEmpty)
        assertFalse(selection.isFocused(1, 3))
        assertFalse(selection.isSelected(1, 3, VerseLayer.VERSE))
        assertFalse(selection.isSelected(1, 3, VerseLayer.TRANSLATION))
    }

    @Test
    fun clearing_one_ayah_only_clears_that_ayahs_selection() {
        val otherVerse = VerseElement.verse(surah = 2, ayah = 1)

        val kept = VerseSelection().toggle(otherVerse).clearAyah(1, 3)
        assertTrue(kept.isSelected(otherVerse))

        val cleared = VerseSelection().toggle(verse).clearAyah(1, 3)
        assertTrue(cleared.isEmpty)
    }

    @Test
    fun clear_drops_the_selection() {
        val selection = VerseSelection().toggle(verse).clear()

        assertTrue(selection.isEmpty)
        assertNull(selection.active)
    }

    @Test
    fun commentary_is_its_own_layer() {
        val commentary = VerseElement.commentary(1, 3, "nemuneh")
        val selection = VerseSelection().toggle(commentary)

        assertTrue(selection.isSelected(commentary))
        assertFalse(selection.isSelected(verse))
        assertTrue(selection.isSelected(1, 3, VerseLayer.COMMENTARY))
        assertFalse(selection.isSelected(1, 3, VerseLayer.VERSE))
    }
}
