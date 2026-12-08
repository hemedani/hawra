package ir.hawraa.quran.data.audio

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.media3.exoplayer.ExoPlayer
import dagger.hilt.android.qualifiers.ApplicationContext
import ir.hawraa.quran.domain.audio.AudioEnhancerSettings
import ir.hawraa.quran.domain.audio.AudioEffectsState
import ir.hawraa.quran.domain.audio.shouldAmbientPlay
import ir.hawraa.quran.domain.audio.volumeAmplitude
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
import kotlinx.coroutines.launch

/** Whether this device will let the enhancer attach, and why not when it won't. */
data class EnhancerStatus(val available: Boolean = false, val reason: String? = null)

/**
 * Owns the two audio treatments, with deliberately different lifecycles.
 *
 * The enhancer attaches to the track player's real audio session and is released the
 * moment playback stops, so it never colours audio the listener did not ask for. The
 * ambient bed follows the *recitation run*: it runs through loading, verse changes and
 * a spoken translation, but stops when the run is paused or ends. A short grace covers
 * the silence between two cues so switching never produces an audible cut.
 */
@Singleton
class AudioEffectsController @Inject constructor(
    @ApplicationContext context: Context,
    private val repository: AudioEffectsRepository,
) : PlaybackEffects {
    val state: StateFlow<AudioEffectsState> = repository.state

    private val _enhancerStatus = MutableStateFlow(EnhancerStatus())
    val enhancerStatus: StateFlow<EnhancerStatus> = _enhancerStatus.asStateFlow()

    private val main = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val enhancer = NativeEnhancer()
    private val tonePlayer = TonePlayer(context)
    private var player: ExoPlayer? = null
    private var sessionId: Int = 0
    private var playbackActive = false
    private var ambientActive = false
    private var ambientHeld = false
    private var bedStopped = false
    private var stopJob: Job? = null

    init {
        scope.launch {
            repository.load()
            main.post { applyAll() }
        }
    }

    /** Called by the engine once the track player exists and has a session id. */
    override fun bind(player: ExoPlayer, sessionId: Int) {
        main.post {
            val sessionChanged = this.player !== player || this.sessionId != sessionId
            this.player = player
            if (sessionChanged) {
                this.sessionId = sessionId
                detachEnhancer()
            }
            applyVolume()
            if (playbackActive) applyEnhancer() else detachEnhancer()
            applyTone()
        }
    }

    /** The engine is going away: the run is over, so the bed ends with it. */
    override fun unbind() {
        main.post {
            player = null
            playbackActive = false
            ambientActive = false
            ambientHeld = false
            detachEnhancer()
            applyTone()
        }
    }

    fun setEnhancer(
        enabled: Boolean? = null,
        boostDb: Double? = null,
        bassDb: Double? = null,
        trebleDb: Double? = null,
    ) {
        repository.setEnhancer(enabled, boostDb, bassDb, trebleDb)
        main.post { applyEnhancer() }
    }

    fun setTone(id: String) {
        repository.setTone(id)
        main.post { applyTone() }
    }

    fun setToneLevel(level: Int) {
        repository.setToneLevel(level)
        main.post { applyTone() }
    }

    /** An explicit stop from the reader ends the bed immediately, with no grace. */
    fun stopAmbient() {
        main.post {
            bedStopped = true
            ambientActive = false
            ambientHeld = false
            stopJob?.cancel()
            applyTone()
        }
    }

    /** Called by the engine when the run starts, loads, pauses or ends. */
    override fun setAmbientActive(active: Boolean) {
        main.post {
            if (active) bedStopped = false
            ambientActive = active
            scheduleAmbient()
        }
    }

    /** A spoken translation inside the run keeps the bed alive across a cleared engine. */
    override fun setAmbientHeld(held: Boolean) {
        main.post {
            ambientHeld = held
            scheduleAmbient()
        }
    }

    /**
     * A false from the transport is often just the gap between two cues. Wait a beat before
     * ending the bed, and cancel that wait if the next cue arrives — switching verses must
     * never be heard as a dropout.
     */
    private fun scheduleAmbient() {
        stopJob?.cancel()
        if (ambientActive || ambientHeld) {
            applyTone()
        } else {
            stopJob = scope.launch {
                delay(AMBIENT_STOP_GRACE_MS)
                main.post { applyTone() }
            }
        }
    }

    fun setVolume(percent: Int) {
        repository.setVolume(percent)
        main.post { applyVolume() }
    }

    /** Idempotent; the engine's state listener may call it freely. The bed ignores it. */
    override fun syncPlayback(playing: Boolean) {
        main.post {
            if (playing == playbackActive) return@post
            playbackActive = playing
            if (playing) applyEnhancer() else detachEnhancer()
        }
    }

    /** A cleared engine loses the enhancer; the bed gets the same short grace as a pause. */
    override fun releaseTransport() {
        main.post {
            playbackActive = false
            ambientActive = false
            detachEnhancer()
            scheduleAmbient()
        }
    }

    /** Asks the device whether the enhancer is usable without switching it on. */
    fun probe() {
        main.post {
            if (!enhancer.available) enhancer.attach(sessionId)
            publishStatus()
        }
    }

    private fun applyAll() {
        val current = repository.state.value
        applyVolume()
        if (current.enhancer.enabled && playbackActive) applyEnhancer() else detachEnhancer()
        applyTone()
    }

    private fun applyVolume() {
        player?.volume = volumeAmplitude(repository.state.value.volume)
    }

    private fun applyEnhancer() {
        val settings: AudioEnhancerSettings = repository.state.value.enhancer
        if (!settings.enabled) {
            detachEnhancer()
            return
        }
        if (!enhancer.attach(sessionId)) {
            publishStatus()
            return
        }
        enhancer.setGains(settings.boostDb, settings.bassDb, settings.trebleDb)
        enhancer.setEnabled(true)
        publishStatus()
    }

    private fun detachEnhancer() {
        enhancer.detach()
        publishStatus()
    }

    private fun publishStatus() {
        val next = EnhancerStatus(enhancer.available, enhancer.reason)
        if (_enhancerStatus.value != next) _enhancerStatus.value = next
    }

    private fun applyTone() {
        val current = repository.state.value
        if (shouldAmbientPlay(current.toneLevel, ambientActive, ambientHeld, bedStopped)) {
            tonePlayer.apply(current.toneId, current.toneLevel)
        } else {
            tonePlayer.stop()
        }
    }

    private companion object {
        const val AMBIENT_STOP_GRACE_MS = 400L
    }
}
