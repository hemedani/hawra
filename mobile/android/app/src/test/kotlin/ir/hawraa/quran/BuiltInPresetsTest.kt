package ir.hawraa.quran

import ir.hawraa.quran.domain.preset.BuiltInPresets
import ir.hawraa.quran.domain.preset.PresetStepKind
import ir.hawraa.quran.domain.quran.TranslationKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The two built-in presets (plan 10). The ids are load-bearing — the "default active layout" pointer
 * and idempotent seeding both reference them — so they are pinned here exactly as the wire keys are.
 */
class BuiltInPresetsTest {

    @Test
    fun ids_are_stable() {
        assertEquals("builtin.single", BuiltInPresets.SINGLE_CLIENT_ID)
        assertEquals("builtin.dual", BuiltInPresets.DUAL_CLIENT_ID)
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
    fun dual_is_verse_then_ansarian_then_maleki() {
        val steps = BuiltInPresets.dual.playableSteps
        assertEquals(
            listOf(PresetStepKind.AYAH, PresetStepKind.TRANSLATION, PresetStepKind.TRANSLATION),
            steps.map { it.kind },
        )
        assertEquals(
            listOf(TranslationKeys.ANSARIAN, TranslationKeys.MALEKI),
            steps.filter { it.kind == PresetStepKind.TRANSLATION }.map { it.textKey },
        )
    }

    @Test
    fun both_are_playable_and_deduped_in_order() {
        assertTrue(BuiltInPresets.single.isPlayable)
        assertTrue(BuiltInPresets.dual.isPlayable)
        // Seed order puts the dual first so an "isDefault only if none" rule leaves it the default.
        assertEquals(listOf(BuiltInPresets.DUAL_CLIENT_ID, BuiltInPresets.SINGLE_CLIENT_ID), BuiltInPresets.all.map { it.clientId })
        assertTrue(BuiltInPresets.all.first().isDefault)
        assertFalse(BuiltInPresets.all.last().isDefault)
    }
}
