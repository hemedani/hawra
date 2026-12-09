package ir.hawraa.quran

import ir.hawraa.quran.domain.audio.AudioEnhancerSettings
import ir.hawraa.quran.domain.audio.AudioEffectsState
import ir.hawraa.quran.domain.audio.PlaybackConditions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The history's memory of *sound* (round 11, D115).
 *
 * Two rules are worth a test rather than a comment. First: a bed at level zero is **not** a bed —
 * the picker keeps the last chosen id while the slider sits at zero, and recording that id would
 * make the history claim rain was playing in a silent session. Second: an unknown bed id degrades
 * to `none` instead of to a dead control, because a snapshot can outlive the catalogue that named
 * it.
 */
class PlaybackConditionsTest {

    private fun state(
        toneId: String = "rain",
        toneLevel: Int = 40,
        volume: Int = 80,
        enhancer: AudioEnhancerSettings = AudioEnhancerSettings(),
    ) = AudioEffectsState(
        toneId = toneId,
        toneLevel = toneLevel,
        volume = volume,
        enhancer = enhancer,
    )

    @Test
    fun a_silent_bed_is_recorded_as_no_bed() {
        val captured = PlaybackConditions.capture(state(toneLevel = 0))

        assertEquals(PlaybackConditions.NO_TONE, captured.ambientTone)
        assertEquals(0, captured.ambientLevel)
        assertFalse(captured.ambientActive)
    }

    @Test
    fun a_live_bed_keeps_its_name_and_level() {
        val captured = PlaybackConditions.capture(state())

        assertEquals("rain", captured.ambientTone)
        assertEquals(40, captured.ambientLevel)
        assertTrue(captured.ambientActive)
        assertEquals(80, captured.volume)
    }

    @Test
    fun a_flat_curve_is_indistinguishable_from_off() {
        val enabled = PlaybackConditions.capture(
            state(enhancer = AudioEnhancerSettings(enabled = true)),
        )
        assertFalse(enabled.enhancerActive)

        val shaped = PlaybackConditions.capture(
            state(enhancer = AudioEnhancerSettings(enabled = true, bassDb = 3.0)),
        )
        assertTrue(shaped.enhancerActive)
        assertEquals(3.0, shaped.enhancerBassDb, 0.0)
    }

    @Test
    fun a_bed_the_catalogue_no_longer_has_degrades_to_none() {
        val restored = PlaybackConditions.sanitized(
            ambientTone = "thunderstorm",
            ambientLevel = 70,
            volume = 55,
            enhancerEnabled = true,
            enhancerBoostDb = 2.0,
            enhancerBassDb = 0.0,
            enhancerTrebleDb = 1.5,
        )

        assertEquals(PlaybackConditions.NO_TONE, restored.ambientTone)
        // A level with no bed is silence pretending to be ambience, so it follows the bed down.
        assertEquals(0, restored.ambientLevel)
        assertEquals(55, restored.volume)
        assertTrue(restored.enhancerActive)
    }

    @Test
    fun a_stored_snapshot_survives_a_round_trip() {
        val captured = PlaybackConditions.capture(
            state(
                toneId = "ocean",
                toneLevel = 65,
                volume = 42,
                enhancer = AudioEnhancerSettings(enabled = true, boostDb = 1.5, trebleDb = -2.0),
            ),
        )
        val restored = PlaybackConditions.sanitized(
            ambientTone = captured.ambientTone,
            ambientLevel = captured.ambientLevel,
            volume = captured.volume,
            enhancerEnabled = captured.enhancerEnabled,
            enhancerBoostDb = captured.enhancerBoostDb,
            enhancerBassDb = captured.enhancerBassDb,
            enhancerTrebleDb = captured.enhancerTrebleDb,
        )

        assertEquals(captured, restored)
        assertEquals(captured.enhancer(), restored.enhancer())
    }

    @Test
    fun the_wire_value_of_a_mode_is_a_word_and_an_unknown_one_is_automatic() {
        // An older server has no `mode` at all; reading it as manual would turn every stored
        // recipe into a session with no steps.
        assertEquals(ir.hawraa.quran.domain.preset.PresetMode.AUTOMATIC, ir.hawraa.quran.domain.preset.PresetMode.fromWire(null))
        assertEquals(ir.hawraa.quran.domain.preset.PresetMode.AUTOMATIC, ir.hawraa.quran.domain.preset.PresetMode.fromWire("whatever"))
        assertEquals(ir.hawraa.quran.domain.preset.PresetMode.MANUAL, ir.hawraa.quran.domain.preset.PresetMode.fromWire("manual"))
        assertEquals("automatic", ir.hawraa.quran.domain.preset.PresetMode.AUTOMATIC.wire)
    }
}
