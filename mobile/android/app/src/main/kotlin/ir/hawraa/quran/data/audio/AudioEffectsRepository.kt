package ir.hawraa.quran.data.audio

import ir.hawraa.quran.data.repository.SettingsRepository
import ir.hawraa.quran.domain.audio.AudioEffectsState
import ir.hawraa.quran.domain.audio.TONE_PICK_LEVEL
import ir.hawraa.quran.domain.audio.normalizeTone
import ir.hawraa.quran.domain.audio.parseToneId
import ir.hawraa.quran.domain.audio.patchEnhancer
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * In-memory audio treatments over [SettingsRepository], written back coalesced.
 *
 * A slider reports every pixel of a drag; a hundred DataStore writes per gesture is
 * not a persistence strategy. The in-memory [state] changes immediately (the player
 * follows it), and the disk catches up once the drag settles.
 */
@Singleton
class AudioEffectsRepository @Inject constructor(
    private val settings: SettingsRepository,
) {
    private val _state = MutableStateFlow(AudioEffectsState())
    val state: StateFlow<AudioEffectsState> = _state.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val dirty = mutableSetOf<Field>()
    private var flushJob: Job? = null

    private enum class Field { VOLUME, TONE_ID, TONE_LEVEL, ENHANCER }

    /**
     * Reads the persisted preferences once; later reads are the in-memory state.
     *
     * The first read of the session is also where a **changed install default** is carried to a
     * device that never chose one: `allowBackup` restores this file on reinstall, so without the
     * migration a new default bed would never reach a phone that had run an older build. A failed
     * migration must not cost us the read, hence the separate `runCatching`.
     */
    suspend fun load(): AudioEffectsState {
        if (_state.value.loaded) return _state.value
        runCatching { settings.applyAmbientDefaultsMigration() }
        val persisted = try {
            settings.audioEffects.first()
        } catch (_: Exception) {
            AudioEffectsState(loaded = true)
        }
        _state.value = persisted
        return persisted
    }

    fun setVolume(percent: Int) {
        val next = percent.coerceIn(0, 100)
        if (next == _state.value.volume) return
        _state.value = _state.value.copy(volume = next)
        markDirty(Field.VOLUME)
    }

    /** Picking a bed while the slider is at zero raises it so the choice is audible. */
    fun setTone(id: String) {
        val next = parseToneId(id)
        val current = _state.value
        if (next == current.toneId) return
        val level = if (current.toneLevel == 0) TONE_PICK_LEVEL else current.toneLevel
        _state.value = current.copy(toneId = next, toneLevel = level)
        markDirty(Field.TONE_ID)
        if (level != current.toneLevel) markDirty(Field.TONE_LEVEL)
    }

    fun setToneLevel(level: Int) {
        val next = normalizeTone(level)
        if (next == _state.value.toneLevel) return
        _state.value = _state.value.copy(toneLevel = next)
        markDirty(Field.TONE_LEVEL)
    }

    fun setEnhancer(
        enabled: Boolean? = null,
        boostDb: Double? = null,
        bassDb: Double? = null,
        trebleDb: Double? = null,
    ) {
        val next = patchEnhancer(_state.value.enhancer, enabled, boostDb, bassDb, trebleDb)
        if (next == _state.value.enhancer) return
        _state.value = _state.value.copy(enhancer = next)
        markDirty(Field.ENHANCER)
    }

    private fun markDirty(field: Field) {
        synchronized(dirty) { dirty += field }
        flushJob?.cancel()
        flushJob = scope.launch {
            delay(PERSIST_DELAY_MS)
            flush()
        }
    }

    suspend fun flush() {
        val fields = synchronized(dirty) {
            val copy = dirty.toSet()
            dirty.clear()
            copy
        }
        if (fields.isEmpty()) return
        val snapshot = _state.value
        try {
            if (Field.VOLUME in fields) settings.setVolume(snapshot.volume)
            if (Field.TONE_ID in fields) settings.setAmbientTone(snapshot.toneId)
            if (Field.TONE_LEVEL in fields) settings.setAmbientLevel(snapshot.toneLevel)
            if (Field.ENHANCER in fields) {
                settings.setEnhancer(
                    enabled = snapshot.enhancer.enabled,
                    boostDb = snapshot.enhancer.boostDb,
                    bassDb = snapshot.enhancer.bassDb,
                    trebleDb = snapshot.enhancer.trebleDb,
                )
            }
        } catch (_: Exception) {
            // A lost preference is not worth a message; the next drag retries.
        }
    }

    private companion object {
        const val PERSIST_DELAY_MS = 250L
    }
}
