package ir.hawraa.quran.domain.audio

/**
 * Device-only audio preferences: recitation volume, the ambient bed and the tone
 * curve. They never sync — they describe this phone's output, not the reader's
 * activity.
 */
data class AudioEffectsState(
    val enhancer: AudioEnhancerSettings = AudioEnhancerSettings(),
    val toneId: String = DEFAULT_TONE_ID,
    /** Same install default the persisted preferences use, so the pre-load state matches them. */
    val toneLevel: Int = DEFAULT_TONE_LEVEL,
    val volume: Int = DEFAULT_VOLUME,
    val loaded: Boolean = false,
)
