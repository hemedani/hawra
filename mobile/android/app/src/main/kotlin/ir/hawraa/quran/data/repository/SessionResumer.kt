package ir.hawraa.quran.data.repository

import ir.hawraa.quran.data.audio.AudioEffectsRepository
import ir.hawraa.quran.data.quran.QuranContentRepository
import ir.hawraa.quran.domain.audio.PlaybackConditions
import ir.hawraa.quran.domain.preset.PresetSitting
import ir.hawraa.quran.domain.recitation.PlaybackSpeed
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Where a resumed sitting lands, and which pattern it brings back with it.
 *
 * [pageIndex] is the **0-based index into the page list** the reader route takes — not the printed
 * mushaf page number — because the two differ by one and the difference is invisible until a
 * resume opens the wrong page.
 */
data class ResumeTarget(
    val pageIndex: Int,
    val surah: Int,
    val ayah: Int,
    val presetClientId: String?,
)

/**
 * Rebuilds the conditions a sitting was heard in, and says where to land (D115/D117/D121).
 *
 * This exists because **two** screens resume a sitting now: History's detail sheet and the same
 * sheet opened from a preset card on Home. A resume that restores the sound in one place and not
 * the other is the kind of drift nobody notices until a reader reports that "continue" is quieter
 * on the home screen — so the whole contract lives here once, and both call sites only decide
 * *which* sitting and whether to replay it from its start.
 *
 * Nothing here mutates the row: a resume is a **new** sitting, opened by the reader when the first
 * play happens. The old row stays history.
 */
@Singleton
class SessionResumer @Inject constructor(
    private val presets: PresetRepository,
    private val settings: SettingsRepository,
    private val audioEffects: AudioEffectsRepository,
    private val content: QuranContentRepository,
) {

    /**
     * Applies the sitting's sound and pattern, and returns the verse to open on.
     *
     * [fromStart] replays the sitting's opening verse; otherwise it resumes at the point it
     * reached.
     */
    suspend fun prepare(sitting: PresetSitting, fromStart: Boolean): ResumeTarget {
        val conditions = sitting.conditions
        audioEffects.setVolume(conditions.volume)
        if (conditions.ambientTone == PlaybackConditions.NO_TONE) {
            audioEffects.setToneLevel(0)
        } else {
            audioEffects.setTone(conditions.ambientTone)
            audioEffects.setToneLevel(conditions.ambientLevel)
        }
        audioEffects.setEnhancer(
            enabled = conditions.enhancerEnabled,
            boostDb = conditions.enhancerBoostDb,
            bassDb = conditions.enhancerBassDb,
            trebleDb = conditions.enhancerTrebleDb,
        )
        settings.setReciter(sitting.reciterKey)
        settings.setPlaybackSpeed(PlaybackSpeed.fromValue(sitting.speed))

        val preset = sitting.presetClientId?.let { id -> presets.preset(id) }
        // Both modes arrange the page (round 15, D124): an automatic pattern through its recipe, a
        // manual one through its arrangement. A pattern that arranges nothing is skipped —
        // restoring it would blank the translations the reader is reading.
        if (preset != null && (!preset.mode.isManual || preset.hasArrangement)) {
            settings.setLayoutPreset(preset.clientId)
        }

        val surah = if (fromStart) sitting.fromSurah else sitting.toSurah
        val ayah = if (fromStart) sitting.fromAyah else sitting.toAyah
        // The verse decides the page: a sitting's stored page is the printed number, and it may be
        // missing on a row written before pages were recorded. Asking the book is exact in both
        // cases; the stored number is only the fallback for a verse this build cannot find.
        val pageIndex = content.content().pageIndexOf(surah, ayah)
            ?: (((if (fromStart) sitting.fromPage else sitting.toPage) ?: 1) - 1).coerceAtLeast(0)

        return ResumeTarget(
            pageIndex = pageIndex,
            surah = surah,
            ayah = ayah,
            // A deleted pattern cannot be resumed: it has no recipe any more, so the reader is
            // taken to the place and the pattern is simply not re-activated.
            presetClientId = preset?.clientId,
        )
    }
}
