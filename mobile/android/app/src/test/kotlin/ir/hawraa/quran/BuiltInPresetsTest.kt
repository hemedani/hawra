package ir.hawraa.quran

import ir.hawraa.quran.domain.preset.BuiltInPresets
import ir.hawraa.quran.domain.preset.PresetMode
import ir.hawraa.quran.domain.preset.PresetStepKind
import ir.hawraa.quran.domain.quran.TranslationKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The shipped presets (plan 10, round 16). The ids are load-bearing — the "default active layout"
 * pointer and idempotent seeding both reference them — so they are pinned here exactly as the wire
 * keys are.
 */
class BuiltInPresetsTest {

    @Test
    fun ids_are_stable() {
        assertEquals("builtin.single", BuiltInPresets.SINGLE_CLIENT_ID)
        assertEquals("builtin.dual", BuiltInPresets.DUAL_CLIENT_ID)
        assertEquals("builtin.manual", BuiltInPresets.MANUAL_CLIENT_ID)
        // The reader opens on the dual (plan 10 MD3).
        assertEquals(BuiltInPresets.DUAL_CLIENT_ID, BuiltInPresets.DEFAULT_LAYOUT_CLIENT_ID)
    }

    @Test
    fun single_is_verse_then_ansarian() {
        val steps = BuiltInPresets.single.playableSteps
        assertEquals(listOf(PresetStepKind.AYAH, PresetStepKind.TRANSLATION), steps.map { it.kind })
        assertEquals(
            listOf(TranslationKeys.ANSARIAN),
            steps.filter { it.kind == PresetStepKind.TRANSLATION }.map { it.textKey },
        )
    }

    @Test
    fun dual_is_verse_then_ansarian_then_maleki_in_shakernejad() {
        val steps = BuiltInPresets.dual.playableSteps
        assertEquals(
            listOf(PresetStepKind.AYAH, PresetStepKind.TRANSLATION, PresetStepKind.TRANSLATION),
            steps.map { it.kind },
        )
        assertEquals(
            listOf(TranslationKeys.ANSARIAN, TranslationKeys.MALEKI),
            steps.filter { it.kind == PresetStepKind.TRANSLATION }.map { it.textKey },
        )
        // Round 16: the shipped presets name their voice instead of inheriting the selection.
        assertEquals(BuiltInPresets.DEFAULT_RECITER_KEY, BuiltInPresets.dual.reciterKey)
        assertEquals(PresetMode.AUTOMATIC, BuiltInPresets.dual.mode)
    }

    /**
     * Round 16's second preset: the same voice and the same page, recited by the reader. It carries
     * no ayah step at all — a manual preset's steps are its **arrangement** (D124), and nothing in
     * them is ever played.
     */
    @Test
    fun manual_arranges_the_same_two_layers_and_plays_nothing() {
        val manual = BuiltInPresets.manual
        assertEquals(PresetMode.MANUAL, manual.mode)
        assertEquals(BuiltInPresets.DEFAULT_RECITER_KEY, manual.reciterKey)
        assertTrue("a manual preset is always playable", manual.isPlayable)
        assertEquals(
            listOf(TranslationKeys.ANSARIAN, TranslationKeys.MALEKI),
            manual.steps.map { it.textKey },
        )
        assertTrue("no ayah step — the arrangement is the whole recipe", manual.steps.none { it.kind == PresetStepKind.AYAH })
        assertEquals(2, manual.layerCount)
        assertTrue(manual.hasArrangement)
        // The two Shakernejad presets differ by mode alone, which is exactly what D124 promises.
        assertEquals(BuiltInPresets.dual.arrangement.map { it.textKey }, manual.arrangement.map { it.textKey })
    }

    @Test
    fun all_are_playable_and_deduped_in_order() {
        assertTrue(BuiltInPresets.single.isPlayable)
        assertTrue(BuiltInPresets.dual.isPlayable)
        assertTrue(BuiltInPresets.manual.isPlayable)
        // Seed order puts the default first so an "isDefault only if none" rule leaves it the default.
        assertEquals(
            listOf(BuiltInPresets.DUAL_CLIENT_ID, BuiltInPresets.MANUAL_CLIENT_ID, BuiltInPresets.SINGLE_CLIENT_ID),
            BuiltInPresets.all.map { it.clientId },
        )
        assertTrue(BuiltInPresets.all.first().isDefault)
        assertFalse(BuiltInPresets.all.drop(1).any { it.isDefault })
    }
}
