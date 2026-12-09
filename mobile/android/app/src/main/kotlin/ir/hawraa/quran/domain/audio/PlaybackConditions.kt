package ir.hawraa.quran.domain.audio

/**
 * The sound a history item was heard in (round 11, D115).
 *
 * A history row that only remembers *where* the reader stopped is half a memory: "resume this
 * session" must also restore the rain, the volume and the bass the reader chose, or the same
 * verse sounds like a different app. These are **snapshots**, not preferences — they never write
 * back to the device settings unless the reader explicitly resumes a row.
 *
 * Pure Kotlin and deliberately flat: the same seven values travel to the server
 * (`presetSession.start`) and are stored as columns, so a snapshot read on another device needs
 * no decoding.
 */
data class PlaybackConditions(
    /**
     * The ambient bed's id, or [NO_TONE]. Level zero is the off switch, not a silent bed: the
     * picker keeps the last chosen id while the slider sits at zero, and that id must never be
     * recorded as "this was playing" (the same rule Pejvak learned).
     */
    val ambientTone: String = NO_TONE,
    val ambientLevel: Int = 0,
    /** Recitation volume, 0…100. */
    val volume: Int = DEFAULT_VOLUME,
    val enhancerEnabled: Boolean = false,
    val enhancerBoostDb: Double = 0.0,
    val enhancerBassDb: Double = 0.0,
    val enhancerTrebleDb: Double = 0.0,
) {
    val ambientActive: Boolean get() = ambientLevel > 0 && ambientTone != NO_TONE

    /** A flat curve is indistinguishable from off, so the history row says nothing about it. */
    val enhancerActive: Boolean
        get() = enhancerEnabled &&
            (enhancerBoostDb != 0.0 || enhancerBassDb != 0.0 || enhancerTrebleDb != 0.0)

    /** The enhancer settings as the audio stack wants them, for a resume. */
    fun enhancer(): AudioEnhancerSettings = AudioEnhancerSettings(
        enabled = enhancerEnabled,
        boostDb = enhancerBoostDb,
        bassDb = enhancerBassDb,
        trebleDb = enhancerTrebleDb,
    )

    companion object {
        /** "No bed" is a value, not an empty string: the wire needs a word it can compare. */
        const val NO_TONE = "none"

        /** Captures what the phone is doing right now. */
        fun capture(state: AudioEffectsState): PlaybackConditions = PlaybackConditions(
            ambientTone = if (state.toneLevel > 0) parseToneId(state.toneId) else NO_TONE,
            ambientLevel = if (state.toneLevel > 0) normalizeTone(state.toneLevel) else 0,
            volume = state.volume.coerceIn(0, VOLUME_MAX),
            enhancerEnabled = state.enhancer.enabled,
            enhancerBoostDb = state.enhancer.boostDb,
            enhancerBassDb = state.enhancer.bassDb,
            enhancerTrebleDb = state.enhancer.trebleDb,
        )

        /**
         * Rebuilds a snapshot from storage or the wire. A bed that no longer exists degrades to
         * [NO_TONE] rather than to a dead control, and the level follows it to zero — a level
         * with no bed is silence pretending to be ambience.
         */
        fun sanitized(
            ambientTone: String?,
            ambientLevel: Int,
            volume: Int,
            enhancerEnabled: Boolean,
            enhancerBoostDb: Double,
            enhancerBassDb: Double,
            enhancerTrebleDb: Double,
        ): PlaybackConditions {
            val tone = findTone(ambientTone)?.id ?: NO_TONE
            val level = if (tone == NO_TONE) 0 else normalizeTone(ambientLevel)
            return PlaybackConditions(
                ambientTone = tone,
                ambientLevel = level,
                volume = volume.coerceIn(0, VOLUME_MAX),
                enhancerEnabled = enhancerEnabled,
                enhancerBoostDb = enhancerBoostDb.takeIf { it.isFinite() } ?: 0.0,
                enhancerBassDb = enhancerBassDb.takeIf { it.isFinite() } ?: 0.0,
                enhancerTrebleDb = enhancerTrebleDb.takeIf { it.isFinite() } ?: 0.0,
            )
        }
    }
}
