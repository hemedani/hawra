package ir.hawraa.quran

import ir.hawraa.quran.domain.preset.BuiltInPresets
import ir.hawraa.quran.domain.preset.PresetCue
import ir.hawraa.quran.domain.preset.PresetMode
import ir.hawraa.quran.domain.preset.PresetSequenceBuilder
import ir.hawraa.quran.domain.preset.PresetStepKind
import ir.hawraa.quran.domain.quran.QuranVerse
import ir.hawraa.quran.domain.quran.TranslationKeys
import ir.hawraa.quran.domain.quran.VerseItem
import ir.hawraa.quran.domain.quran.VerseTranslation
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
    fun automatic_is_shakernejad_then_maleki_then_ansarian() {
        val automatic = BuiltInPresets.automatic
        val steps = automatic.playableSteps
        assertEquals(
            listOf(PresetStepKind.AYAH, PresetStepKind.TRANSLATION, PresetStepKind.TRANSLATION),
            steps.map { it.kind },
        )
        assertEquals(
            listOf(TranslationKeys.MALEKI, TranslationKeys.ANSARIAN),
            steps.filter { it.kind == PresetStepKind.TRANSLATION }.map { it.textKey },
        )
        assertEquals(BuiltInPresets.DEFAULT_RECITER_KEY, automatic.reciterKey)
        assertEquals(BuiltInPresets.DEFAULT_RECITER_KEY, steps.first().reciterKey)
        assertEquals(PresetMode.AUTOMATIC, automatic.mode)
        assertEquals("خودکار", automatic.name)
    }

    /**
     * The second preset: the same Shakernejad voice, the full flow Shakernejad then Ansarian then
     * Maleki, and nothing played by itself. Its text steps are its **arrangement** (D124).
     */
    @Test
    fun manual_is_shakernejad_then_ansarian_then_maleki() {
        val manual = BuiltInPresets.manual
        assertEquals(PresetMode.MANUAL, manual.mode)
        assertEquals(BuiltInPresets.DEFAULT_RECITER_KEY, manual.reciterKey)
        assertTrue("a manual preset is always playable", manual.isPlayable)
        assertEquals(
            listOf(PresetStepKind.AYAH, PresetStepKind.TRANSLATION, PresetStepKind.TRANSLATION),
            manual.steps.map { it.kind },
        )
        assertEquals(BuiltInPresets.DEFAULT_RECITER_KEY, manual.steps.first().reciterKey)
        assertEquals(
            listOf(TranslationKeys.ANSARIAN, TranslationKeys.MALEKI),
            manual.steps.filter { it.kind == PresetStepKind.TRANSLATION }.map { it.textKey },
        )
        assertEquals(
            listOf(TranslationKeys.ANSARIAN, TranslationKeys.MALEKI),
            manual.arrangement.map { it.textKey },
        )
        assertEquals(2, manual.layerCount)
        assertTrue(manual.hasArrangement)
        assertEquals("دستی", manual.name)
    }

    @Test
    fun the_automatic_recipe_plays_verse_then_maleki_then_ansarian() {
        val verse = VerseItem(
            page = 1,
            verse = QuranVerse(
                key = "1:1",
                surah = 1,
                ayah = 1,
                textUthmani = "…",
                translations = listOf(
                    VerseTranslation(TranslationKeys.ANSARIAN, "ترجمهٔ انصاریان"),
                    VerseTranslation(TranslationKeys.MALEKI, "ترجمهٔ ملکی"),
                ),
                juz = 1,
                hizb = 1,
                rubElHizb = 1,
                sajdah = null,
            ),
        )
        val sequence = PresetSequenceBuilder.build(BuiltInPresets.automatic, listOf(verse))
        assertEquals(
            listOf(
                PresetStepKind.AYAH,
                PresetStepKind.TRANSLATION,
                PresetStepKind.TRANSLATION,
            ),
            sequence.cues.map { it.kind },
        )
        assertEquals(
            listOf(TranslationKeys.MALEKI, TranslationKeys.ANSARIAN),
            sequence.cues.filterIsInstance<PresetCue.Speak>().map { it.textKey },
        )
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
