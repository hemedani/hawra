package ir.hawraa.quran

import ir.hawraa.quran.domain.preset.PresetMode
import ir.hawraa.quran.domain.preset.PresetStep
import ir.hawraa.quran.domain.preset.PresetStepKind
import ir.hawraa.quran.ui.screens.presets.EditorChoice
import ir.hawraa.quran.ui.screens.presets.PresetEditorUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The manual pattern's **arrangement** editor (round 15, D124), as pure state.
 *
 * The arrangement is not a second field: it is the text steps of the same list the automatic mode
 * edits as a recipe. Two things follow, and both are pinned here — the editor can only add panes
 * (never a verse or a silence, which arrange nothing and mean nothing when the reader keeps their
 * own time), and reordering moves a pane past its **nearest pane**, not past whatever step happens
 * to sit next to it in a recipe the pattern kept from automatic mode (D111).
 */
class PresetArrangementEditorTest {

    private val state = PresetEditorUiState(
        name = "تدریجی",
        mode = PresetMode.MANUAL,
        loading = false,
        translations = listOf(
            EditorChoice("fa.ansarian", "انصاریان", "Ansarian"),
            EditorChoice("fa.fooladvand", "فولادوند", "Fooladvand"),
        ),
        tafsirs = listOf(EditorChoice("ar.muyassar", "بسیار ساده", "Muyassar")),
    )

    @Test
    fun adding_a_pane_appends_a_step_that_arranges_the_page() {
        val withTranslation = state.withLayer(PresetStepKind.TRANSLATION)
        assertEquals(1, withTranslation.steps.size)
        assertEquals("fa.ansarian", withTranslation.steps.single().textKey)
        assertTrue(withTranslation.steps.single().arrangesPage)

        val withBoth = withTranslation.withLayer(PresetStepKind.TAFSIR)
        assertEquals(listOf("fa.ansarian", "ar.muyassar"), withBoth.arrangement.map { it.textKey })
    }

    /** A verse or a silence is not a pane: the manual editor has no way to create one. */
    @Test
    fun the_arrangement_refuses_steps_that_show_nothing() {
        assertEquals(state, state.withLayer(PresetStepKind.AYAH))
        assertEquals(state, state.withLayer(PresetStepKind.SILENCE))
    }

    @Test
    fun a_pane_moves_past_its_nearest_pane_not_past_the_next_step() {
        // A recipe kept from automatic mode: ayah, Ansarian, silence, Muyassar (D111 keeps it).
        val switched = state.copy(
            steps = listOf(
                PresetStep.ayah(),
                PresetStep.translation("fa.ansarian"),
                PresetStep.silence(500),
                PresetStep.tafsir("ar.muyassar"),
            ),
        )
        assertEquals(listOf(1, 3), switched.arrangementIndices)

        // The Muyassar pane moves up: it swaps with Ansarian and leaves the ayah/silence in place.
        val moved = switched.movedLayer(index = 3, delta = -1)
        assertEquals(
            listOf(
                PresetStepKind.AYAH,
                PresetStepKind.TAFSIR,
                PresetStepKind.SILENCE,
                PresetStepKind.TRANSLATION,
            ),
            moved.steps.map { it.kind },
        )
        assertEquals(listOf("ar.muyassar", "fa.ansarian"), moved.arrangement.map { it.textKey })
    }

    @Test
    fun a_pane_cannot_move_past_either_end() {
        val two = state.withLayer(PresetStepKind.TRANSLATION).withLayer(PresetStepKind.TAFSIR)
        assertEquals(two, two.movedLayer(index = 0, delta = -1))
        assertEquals(two, two.movedLayer(index = 1, delta = 1))
        assertEquals(two, two.movedLayer(index = 5, delta = 1))
    }

    /** A manual pattern needs a name and nothing else — an arrangement is optional. */
    @Test
    fun a_named_manual_pattern_saves_without_any_recipe_or_arrangement() {
        assertTrue(state.canSave)
        assertFalse(state.copy(name = "  ").canSave)
        assertFalse("an automatic pattern still needs a recipe", state.copy(mode = PresetMode.AUTOMATIC).canSave)
        assertTrue(
            state.copy(mode = PresetMode.AUTOMATIC, steps = listOf(PresetStep.ayah())).canSave,
        )
    }
}
