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
 * The shipped presets (plan 10, narrowed to the owner's fresh-install pair). The ids are
 * load-bearing — the "default active layout" pointer and idempotent seeding both reference them —
 * so they are pinned here exactly as the wire keys are.
 */
class BuiltInPresetsTest {

    @Test
    fun ids_are_stable() {
        assertEquals("builtin.dual", BuiltInPresets.DUAL_CLIENT_ID)
        assertEquals("builtin.manual", BuiltInPresets.MANUAL_CLIENT_ID)
        // The reader opens on the automatic (plan 10 MD3).
        assertEquals(BuiltInPresets.DUAL_CLIENT_ID, BuiltInPresets.DEFAULT_LAYOUT_CLIENT_ID)
    }

    @Test
    fun automatic_is_shakernejad_then_ansarian_then_maleki() {
        val automatic = BuiltInPresets.automatic
        val steps = automatic.playableSteps
        assertEquals(
            listOf(PresetStepKind.AYAH, PresetStepKind.TRANSLATION, PresetStepKind.TRANSLATION),
            steps.map { it.kind },
        )
        assertEquals(
            listOf(TranslationKeys.ANSARIAN, TranslationKeys.MALEKI),
            steps.filter { it.kind == PresetStepKind.TRANSLATION }.map { it.textKey },
        )
        assertEquals(BuiltInPresets.DEFAULT_RECITER_KEY, automatic.reciterKey)
        assertEquals(BuiltInPresets.DEFAULT_RECITER_KEY, steps.first().reciterKey)
        assertEquals(PresetMode.AUTOMATIC, automatic.mode)
        assertEquals("خودکار", automatic.name)
    }

    /**
     * The second preset: the same Shakernejad voice, the page arranged Maleki then Ansarian, and
     * nothing played by itself. Its steps are its **arrangement** (D124).
     */
    @Test
    fun manual_arranges_maleki_then_ansarian_in_shakernejad_voice() {
        val manual = BuiltInPresets.manual
        assertEquals(PresetMode.MANUAL, manual.mode)
        assertEquals(BuiltInPresets.DEFAULT_RECITER_KEY, manual.reciterKey)
        assertTrue("a manual preset is always playable", manual.isPlayable)
        assertEquals(
            listOf(TranslationKeys.MALEKI, TranslationKeys.ANSARIAN),
            manual.steps.map { it.textKey },
        )
        assertTrue("no ayah step — the arrangement is the whole recipe", manual.steps.none { it.kind == PresetStepKind.AYAH })
        assertEquals(2, manual.layerCount)
        assertTrue(manual.hasArrangement)
        assertEquals("دستی", manual.name)
    }

    @Test
    fun all_are_playable_and_are_only_the_two_shipped_presets() {
        assertTrue(BuiltInPresets.automatic.isPlayable)
        assertTrue(BuiltInPresets.manual.isPlayable)
        // Seed order puts the default first so an "isDefault only if none" rule leaves it the default.
        assertEquals(
            listOf(BuiltInPresets.DUAL_CLIENT_ID, BuiltInPresets.MANUAL_CLIENT_ID),
            BuiltInPresets.all.map { it.clientId },
        )
        assertEquals(2, BuiltInPresets.all.size)
        assertTrue(BuiltInPresets.all.first().isDefault)
        assertFalse(BuiltInPresets.all.drop(1).any { it.isDefault })
    }
}
