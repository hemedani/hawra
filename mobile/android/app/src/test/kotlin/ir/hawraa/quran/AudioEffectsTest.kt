package ir.hawraa.quran

import ir.hawraa.quran.domain.audio.AudioEnhancerSettings
import ir.hawraa.quran.domain.audio.DEFAULT_TONE_ID
import ir.hawraa.quran.domain.audio.DEFAULT_VOLUME
import ir.hawraa.quran.domain.audio.EnhancerRange
import ir.hawraa.quran.domain.audio.TONE_MAX
import ir.hawraa.quran.domain.audio.TONE_CREDITS
import ir.hawraa.quran.domain.audio.TONES
import ir.hawraa.quran.domain.audio.ToneKind
import ir.hawraa.quran.domain.audio.VOLUME_MAX
import ir.hawraa.quran.domain.audio.bassWeight
import ir.hawraa.quran.domain.audio.buildToneWav
import ir.hawraa.quran.domain.audio.describeGainDb
import ir.hawraa.quran.domain.audio.isEnhancerActive
import ir.hawraa.quran.domain.audio.normalizeEnhancer
import ir.hawraa.quran.domain.audio.normalizeTone
import ir.hawraa.quran.domain.audio.normalizeVolume
import ir.hawraa.quran.domain.audio.parseStoredEnhancer
import ir.hawraa.quran.domain.audio.parseToneId
import ir.hawraa.quran.domain.audio.patchEnhancer
import ir.hawraa.quran.domain.audio.shouldAmbientPlay
import ir.hawraa.quran.domain.audio.toneAssetName
import ir.hawraa.quran.domain.audio.serializeEnhancer
import ir.hawraa.quran.domain.audio.toneAmplitude
import ir.hawraa.quran.domain.audio.trebleWeight
import ir.hawraa.quran.domain.audio.volumeAmplitude
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The device audio treatments' pure decisions (volume, ambient bed, tone curve).
 *
 * These are pinned because each fails as a bad *listen* rather than a crash: a wrong
 * volume curve silences a fresh install, a wrong tone amplitude makes the ambient bed
 * either inaudible or a roar, and a wrong gain mapping colours speech the reader never
 * asked to change.
 */
class AudioEffectsTest {

    @Test
    fun full_volume_is_unity_and_zero_is_silence() {
        assertEquals(1f, volumeAmplitude(VOLUME_MAX), 0.0001f)
        assertEquals(0f, volumeAmplitude(0), 0f)
    }

    @Test
    fun the_volume_curve_is_monotonic() {
        val steps = listOf(1, 10, 25, 50, 75, 99, 100).map(::volumeAmplitude)
        for (i in 1 until steps.size) {
            assertTrue("volume should not fall as the slider rises", steps[i] > steps[i - 1])
        }
    }

    @Test
    fun an_absent_volume_is_full_scale_never_muted() {
        assertEquals(DEFAULT_VOLUME, normalizeVolume(null))
        assertEquals(DEFAULT_VOLUME, normalizeVolume(""))
        assertEquals(DEFAULT_VOLUME, normalizeVolume("not a number"))
        assertEquals(0, normalizeVolume("0"))
        assertEquals(100, normalizeVolume("250"))
    }

    @Test
    fun moving_a_band_switches_the_enhancer_on() {
        val patched = patchEnhancer(AudioEnhancerSettings(), bassDb = 4.0)
        assertTrue(patched.enabled)
        assertEquals(4.0, patched.bassDb, 0.0)
    }

    @Test
    fun the_switch_alone_does_not_move_a_band() {
        val patched = patchEnhancer(AudioEnhancerSettings(), enabled = true)
        assertTrue(patched.enabled)
        assertEquals(0.0, patched.bassDb, 0.0)
    }

    @Test
    fun gains_are_quantized_to_half_db_and_clamped_to_their_range() {
        val normalized = normalizeEnhancer(
            AudioEnhancerSettings(boostDb = 99.0, bassDb = -99.0, trebleDb = 0.26),
        )
        assertEquals(EnhancerRange.boostDb.max, normalized.boostDb, 0.0)
        assertEquals(EnhancerRange.bassDb.min, normalized.bassDb, 0.0)
        assertEquals(0.5, normalized.trebleDb, 0.0)
    }

    @Test
    fun a_flat_curve_is_not_active_even_when_switched_on() {
        assertFalse(isEnhancerActive(AudioEnhancerSettings(enabled = true)))
        assertTrue(isEnhancerActive(AudioEnhancerSettings(enabled = true, trebleDb = 2.0)))
        assertFalse(isEnhancerActive(AudioEnhancerSettings(enabled = false, trebleDb = 2.0)))
    }

    @Test
    fun the_shelves_reach_only_their_own_end_of_the_spectrum() {
        assertEquals(1.0, bassWeight(80.0), 0.0)
        assertEquals(0.0, bassWeight(500.0), 0.0)
        assertEquals(0.0, trebleWeight(1_000.0), 0.0)
        assertEquals(1.0, trebleWeight(10_000.0), 0.0)
    }

    @Test
    fun the_curve_survives_a_round_trip_and_a_bad_blob() {
        val settings = AudioEnhancerSettings(enabled = true, boostDb = 6.0, bassDb = -3.5, trebleDb = 2.0)
        assertEquals(settings, parseStoredEnhancer(serializeEnhancer(settings)))
        assertEquals(AudioEnhancerSettings(), parseStoredEnhancer("{not json"))
        assertEquals(AudioEnhancerSettings(), parseStoredEnhancer(null))
    }

    @Test
    fun the_gain_readout_is_signed_and_localized_never() {
        assertEquals("0 dB", describeGainDb(0.0))
        assertEquals("+3.0 dB", describeGainDb(3.0))
        assertEquals("\u22123.0 dB", describeGainDb(-3.0))
    }

    @Test
    fun an_unknown_tone_degrades_to_the_default() {
        assertEquals(DEFAULT_TONE_ID, parseToneId("not-a-tone"))
        assertEquals(DEFAULT_TONE_ID, parseToneId(null))
        assertEquals("rain", parseToneId("rain"))
    }

    @Test
    fun the_ambient_level_is_clamped_and_absent_is_off() {
        assertEquals(0, normalizeTone(null))
        assertEquals(0, normalizeTone("0"))
        assertEquals(35, normalizeTone("35"))
        assertEquals(TONE_MAX, normalizeTone("900"))
    }

    @Test
    fun the_ambient_amplitude_rises_with_the_slider() {
        assertEquals(0f, toneAmplitude(0), 0f)
        assertTrue(toneAmplitude(100) > toneAmplitude(50))
        assertTrue(toneAmplitude(50) > toneAmplitude(10))
    }

    @Test
    fun the_generated_bed_is_a_deterministic_wav() {
        val first = buildToneWav("rain", sampleRate = 8_000, seconds = 1, seed = 7)
        val second = buildToneWav("rain", sampleRate = 8_000, seconds = 1, seed = 7)
        assertArrayEquals(first, second)
        assertEquals("RIFF", String(first, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(first, 8, 4, Charsets.US_ASCII))
        assertTrue("the bed must not be digital silence", first.any { it.toInt() != 0 })
    }

    @Test
    fun every_bed_has_its_own_bytes() {
        val room = buildToneWav("room", sampleRate = 8_000, seconds = 1, seed = 1)
        val rain = buildToneWav("rain", sampleRate = 8_000, seconds = 1, seed = 1)
        assertFalse(room.contentEquals(rain))
    }

    @Test
    fun all_seven_pejvak_beds_are_available() {
        assertEquals(
            listOf("room", "rain", "forest", "river", "ocean", "wind", "birds"),
            TONES.map { it.id },
        )
        assertEquals(1, TONES.count { it.kind == ToneKind.Generated })
        assertEquals(6, TONES.count { it.kind == ToneKind.Recorded })
    }

    @Test
    fun recorded_beds_have_a_bundled_asset_and_a_credit() {
        TONES.filter { it.kind == ToneKind.Recorded }.forEach { tone ->
            assertEquals("tones/${tone.id}.mp3", toneAssetName(tone.id))
            assertTrue("${tone.id} needs a licence credit", TONE_CREDITS.containsKey(tone.id))
        }
        assertEquals(null, toneAssetName("room"))
        for (id in listOf("forest", "river", "birds")) {
            assertEquals(id, parseToneId(id))
        }
    }

    @Test
    fun the_bed_follows_the_run_but_not_a_moment_of_silence_inside_it() {
        assertTrue(shouldAmbientPlay(35, active = true, held = false, explicitlyStopped = false))
        assertTrue(shouldAmbientPlay(35, active = false, held = true, explicitlyStopped = false))
        assertFalse(shouldAmbientPlay(35, active = false, held = false, explicitlyStopped = false))
        assertFalse(shouldAmbientPlay(0, active = true, held = true, explicitlyStopped = false))
        assertFalse(shouldAmbientPlay(35, active = true, held = true, explicitlyStopped = true))
    }
}
