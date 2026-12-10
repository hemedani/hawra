package ir.hawraa.quran.domain.audio

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** How a bed gets its bytes: generated on device, or a bundled field recording. */
enum class ToneKind { Generated, Recorded }

/** One selectable ambient bed. Display names and hints stay in string resources. */
data class AmbientTone(
    val id: String,
    val kind: ToneKind,
    val seconds: Int? = null,
    val seed: Int? = null,
)

/** Attribution for a bundled recording; shown in the picker, never shortened away. */
data class ToneCredit(val work: String, val artist: String, val licence: String)

/**
 * The full Pejvak ambience catalogue, offline and licence-clean: one generated room
 * tone plus six recorded beds bundled in `assets/tones/`. Pure and testable.
 */
val TONES: List<AmbientTone> = listOf(
    AmbientTone("room", ToneKind.Generated, seconds = 4, seed = 0x9e3779b9.toInt()),
    AmbientTone("rain", ToneKind.Recorded),
    AmbientTone("forest", ToneKind.Recorded),
    AmbientTone("river", ToneKind.Recorded),
    AmbientTone("ocean", ToneKind.Recorded),
    AmbientTone("wind", ToneKind.Recorded),
    AmbientTone("birds", ToneKind.Recorded),
)

val TONE_CREDITS: Map<String, ToneCredit> = mapOf(
    "rain" to ToneCredit("Rain on leaves", "Gravity Sound", "CC BY 4.0"),
    "forest" to ToneCredit("2020-04-28 deciduous forest", "Strebo7", "CC BY-SA 4.0"),
    "river" to ToneCredit("James River Rapids 1", "Jarrod Stanley", "CC0"),
    "ocean" to ToneCredit("Ocean Waves on a Tropical Beach", "Jarrod Stanley", "CC0"),
    "wind" to ToneCredit("Windy day", "Gravity Sound", "CC BY 4.0"),
    "birds" to ToneCredit("Dawn chorus at Glencairnie, Craigmore", "DivyaCM", "CC BY 4.0"),
)

/**
 * The bed a fresh install starts on (round 16): the bundled **forest** recording, which the picker
 * labels «جنگل» — the jungle bed the owner asked to hear by default. It is a real field recording
 * (`assets/tones/forest.mp3`, credited above), so nothing has to be synthesised to honour the wish.
 */
const val DEFAULT_TONE_ID: String = "forest"

/**
 * The level that bed starts at. Deliberately **not** zero: a default bed nobody can hear is the same
 * as no default at all, and [shouldAmbientPlay] treats zero as "off". Sits under [TONE_PICK_LEVEL]
 * so a deliberate pick still reads as an increase over what the app chose.
 */
const val DEFAULT_TONE_LEVEL: Int = 25

const val TONE_MAX: Int = 100

/** Picking a bed when the slider is at zero raises it to an audible level. */
const val TONE_PICK_LEVEL: Int = 35

/** 22.05 kHz is plenty for noise and halves the generated file. */
const val TONE_SAMPLE_RATE: Int = 22050

/** Loudness every tone is normalised to, as RMS in full-scale units (~-18.4 dBFS). */
const val TONE_TARGET_RMS: Double = 0.12
val TONE_TARGET_RMS_DB: Double = 20 * log10(TONE_TARGET_RMS)

/** The ambient slider's output level, in dBFS, at its bottom and top. */
const val TONE_FLOOR_DB: Double = -75.0
const val TONE_CEILING_DB: Double = -30.0

fun findTone(id: String?): AmbientTone? = TONES.firstOrNull { it.id == id }

/** A tone removed from the catalogue degrades to the default, never to a dead control. */
fun parseToneId(value: String?): String = findTone(value)?.id ?: DEFAULT_TONE_ID

/** The bundled recording for a recorded bed, or null for the generated one. */
fun toneAssetName(id: String): String? =
    if (findTone(id)?.kind == ToneKind.Recorded) "tones/$id.mp3" else null

fun describeCredits(): String = TONE_CREDITS.values
    .joinToString(" \u00b7 ") { "${it.work} \u2014 ${it.artist} (${it.licence})" }

/**
 * The bed follows the recitation run, not every silent frame inside it.
 *
 * `active` is the run (playing or loading); `held` covers a spoken translation whose
 * engine is momentarily cleared. A pause, a finished run or an explicit stop ends it.
 */
fun shouldAmbientPlay(
    level: Int,
    active: Boolean,
    held: Boolean,
    explicitlyStopped: Boolean,
): Boolean = level > 0 && !explicitlyStopped && (active || held)

/** Where a generated tone's bytes live in the cache. Regenerable, so reclaimable. */
fun toneFileName(id: String): String = "tone-$id.wav"

/** Coerces a stored or dragged level into 0-100 whole percent; absent is zero. */
fun normalizeTone(value: String?): Int {
    if (value.isNullOrBlank()) return 0
    val parsed = value.trim().toDoubleOrNull() ?: return 0
    if (!parsed.isFinite()) return 0
    return parsed.roundToInt().coerceIn(0, TONE_MAX)
}

fun normalizeTone(value: Int): Int = value.coerceIn(0, TONE_MAX)

/** "Off" or "24%": the readout beside the ambient slider. */
fun describeTone(percent: Int): String {
    val clamped = percent.coerceIn(0, TONE_MAX)
    return if (clamped == 0) "Off" else "$clamped%"
}

/**
 * The ambient player's linear volume for a slider position. Mapped in decibels
 * because the ear hears that way; the buffer is normalised to the shared RMS, so
 * the player's volume is one subtraction from the level wanted.
 */
fun toneAmplitude(percent: Int): Float {
    val clamped = percent.coerceIn(0, TONE_MAX)
    if (clamped == 0) return 0f
    val db = TONE_FLOOR_DB + (clamped.toDouble() / TONE_MAX) * (TONE_CEILING_DB - TONE_FLOOR_DB)
    return 10.0.pow((db - TONE_TARGET_RMS_DB) / 20).toFloat()
}

private const val PEAK_CEILING = 0.98
private const val TWO_PI = Math.PI * 2

/** mulberry32: a seeded generator, so the same build always produces the same bytes. */
private fun createRandom(seed: Int): () -> Double {
    var state = seed.toLong() and 0xFFFFFFFFL
    return {
        state = (state + 0x6D2B79F5L) and 0xFFFFFFFFL
        var t = state
        t = ((t xor (t ushr 15)) * (t or 1L)) and 0xFFFFFFFFL
        t = (t xor (t + (((t xor (t ushr 7)) * (t or 61L)) and 0xFFFFFFFFL))) and 0xFFFFFFFFL
        ((t xor (t ushr 14)) and 0xFFFFFFFFL).toDouble() / 4294967296.0
    }
}

/** A mono 16-bit PCM WAV of the requested ambient bed (deterministic, de-meaned, normalised). */
fun buildToneWav(
    id: String = DEFAULT_TONE_ID,
    sampleRate: Int = TONE_SAMPLE_RATE,
    seconds: Int = 4,
    seed: Int = 0x9e3779b9.toInt(),
): ByteArray {
    val rate = sampleRate.coerceAtLeast(8000)
    val length = rate * seconds.coerceAtLeast(1)
    val samples = FloatArray(length)
    val random = createRandom(seed)
    when (parseToneId(id)) {
        "rain" -> {
            var previous = 0.0
            for (i in 0 until length) {
                val white = random() * 2 - 1
                val high = white - previous * 0.97
                previous = white
                samples[i] = (high * 0.7 + white * 0.3).toFloat()
            }
        }
        "wind" -> {
            val coefficient = 1 - exp((-TWO_PI * 700.0) / rate)
            var filtered = 0.0
            for (i in 0 until length) {
                val white = random() * 2 - 1
                filtered += coefficient * (white - filtered)
                val swell = 0.55 + 0.45 * sin(TWO_PI * 0.13 * i / rate)
                samples[i] = (filtered * swell).toFloat()
            }
        }
        "ocean" -> {
            val coefficient = 1 - exp((-TWO_PI * 300.0) / rate)
            var filtered = 0.0
            for (i in 0 until length) {
                val white = random() * 2 - 1
                filtered += coefficient * (white - filtered)
                val swell = 0.35 + 0.65 * sin(TWO_PI * 0.08 * i / rate - Math.PI / 2)
                samples[i] = (filtered * swell).toFloat()
            }
        }
        else -> {
            val coefficient = 1 - exp((-TWO_PI * 4500.0) / rate)
            var filtered = 0.0
            for (i in 0 until length) {
                val white = random() * 2 - 1
                filtered += coefficient * (white - filtered)
                samples[i] = (filtered * 0.8 + white * 0.2).toFloat()
            }
        }
    }
    normaliseTone(samples)
    return encodeToneWav(samples, rate)
}

private fun normaliseTone(samples: FloatArray) {
    if (samples.isEmpty()) return
    var sum = 0.0
    for (sample in samples) sum += sample
    val mean = sum / samples.size
    var energy = 0.0
    var peak = 0.0
    for (i in samples.indices) {
        val value = (samples[i] - mean).toFloat()
        samples[i] = value
        energy += value.toDouble() * value
        peak = max(peak, abs(value.toDouble()))
    }
    val rms = sqrt(energy / samples.size)
    if (rms <= 0 || peak <= 0) {
        samples.fill(0f)
        return
    }
    val gain = minOf(TONE_TARGET_RMS / rms, PEAK_CEILING / peak)
    for (i in samples.indices) samples[i] = (samples[i].toDouble() * gain).toFloat()
}

private fun encodeToneWav(samples: FloatArray, sampleRate: Int): ByteArray {
    val dataBytes = samples.size * 2
    val out = ByteArray(44 + dataBytes)
    fun ascii(offset: Int, text: String) {
        for (i in text.indices) out[offset + i] = text[i].code.toByte()
    }
    fun le32(offset: Int, value: Int) {
        out[offset] = (value and 0xFF).toByte()
        out[offset + 1] = ((value ushr 8) and 0xFF).toByte()
        out[offset + 2] = ((value ushr 16) and 0xFF).toByte()
        out[offset + 3] = ((value ushr 24) and 0xFF).toByte()
    }
    fun le16(offset: Int, value: Int) {
        out[offset] = (value and 0xFF).toByte()
        out[offset + 1] = ((value ushr 8) and 0xFF).toByte()
    }
    ascii(0, "RIFF")
    le32(4, 36 + dataBytes)
    ascii(8, "WAVE")
    ascii(12, "fmt ")
    le32(16, 16)
    le16(20, 1)
    le16(22, 1)
    le32(24, sampleRate)
    le32(28, sampleRate * 2)
    le16(32, 2)
    le16(34, 16)
    ascii(36, "data")
    le32(40, dataBytes)
    for (i in samples.indices) {
        val scaled = samples[i].coerceIn(-1f, 1f)
        le16(44 + i * 2, (scaled * 32767).roundToInt())
    }
    return out
}
