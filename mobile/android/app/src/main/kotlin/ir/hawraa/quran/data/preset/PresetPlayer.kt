package ir.hawraa.quran.data.preset

import ir.hawraa.quran.data.audio.NoOpPlaybackEffects
import ir.hawraa.quran.data.audio.PlaybackEffects
import ir.hawraa.quran.data.recitation.PlaybackState
import ir.hawraa.quran.data.recitation.RecitationEngine
import ir.hawraa.quran.data.recitation.SpeechEngine
import ir.hawraa.quran.di.ApplicationScope
import ir.hawraa.quran.di.Main
import ir.hawraa.quran.domain.Clock
import ir.hawraa.quran.domain.download.LocalAudioSource
import ir.hawraa.quran.domain.download.MediaAudioProvisioner
import ir.hawraa.quran.domain.download.VerseAudioProvisioner
import ir.hawraa.quran.domain.media.GuyaAudioSource
import ir.hawraa.quran.domain.media.MediaContentType
import ir.hawraa.quran.domain.preset.PresetCue
import ir.hawraa.quran.domain.preset.PresetSequence
import ir.hawraa.quran.domain.recitation.AyahNumbering
import ir.hawraa.quran.domain.recitation.PlaybackSpeed
import ir.hawraa.quran.domain.recitation.RecitationTrack
import ir.hawraa.quran.domain.recitation.Reciter
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What the reader and the dock need to know while a preset is running. */
data class PresetPlaybackState(
    val active: Boolean = false,
    /** Name of the preset being played, for the mini-player. */
    val presetName: String = "",
    val index: Int = -1,
    val size: Int = 0,
    val cue: PresetCue? = null,
    val isPlaying: Boolean = false,
    /** A declared gap is elapsing. The UI shows a paused-looking transport, not silence. */
    val waiting: Boolean = false,
    /** Audio player is fetching/buffering over the network (never true for local disk files). */
    val buffering: Boolean = false,
    /** Active cue is speaking device TTS (no audio duration exists). */
    val speakingTts: Boolean = false,
    /** True once [engine.setQueue] has loaded the current audio cue. */
    val audioPrepared: Boolean = false,
    val finished: Boolean = false,
    val failed: Boolean = false,
) {
    val currentAyah: Pair<Int, Int>? get() = cue?.let { it.surah to it.ayah }
    val progress: Float get() = if (size <= 0) 0f else (index + 1).toFloat() / size
}

/** Told about each finished cue, so the caller can bill history and coverage. */
interface PresetPlaybackListener {
    /**
     * One cue completed: a recitation, a spoken translation, or a silence.
     *
     * [elapsedMs] is how long it actually took, which is the only honest way to record
     * listening time — an ayah's length is not derivable from the preset.
     */
    fun onCueFinished(cue: PresetCue, elapsedMs: Long)

    /** The run reached its last cue. */
    fun onFinished()

    /**
     * The run stopped for good before its last cue — a manual pause, a headset unplug or a
     * permanent focus loss. A transient focus duck does not call this: Media3 resumes it itself,
     * and a notification sound must not split one sitting into two history rows.
     */
    fun onPaused() = Unit
}

/**
 * Plays a [PresetSequence] — the whole recipe language, over two different sound sources.
 *
 * The design follows from one constraint: a preset alternates between a reciter's audio file
 * and speech, and those cannot share a Media3 queue. So instead of one queue that plays
 * itself, this walks the cue list and hands each cue to whichever engine can play it.
 *
 * Three deliberate choices:
 *
 *  - **Sequential and suspending, not callback-driven.** `awaitAudio` waits on the engine's
 *    state flow and `SpeechEngine.speak` suspends until the utterance ends, so the run reads
 *    top-to-bottom. No position polling and no state machine of its own.
 *  - **Pause keeps its place for audio.** Pausing during a recitation leaves the engine
 *    positioned mid-ayah and leaves the run waiting, so pressing play continues the verse
 *    instead of restarting it. Speech cannot be resumed by the platform, so a paused spoken
 *    step restarts — the one asymmetry the platform forces.
 *  - **Gaps are real waits.** A preset says "half a second between the verse and its
 *    translation", so that is a `delay`, not a poll. It is the only timer-like thing here and
 *    it is a duration, not a sampling loop.
 */
@Singleton
class PresetPlayer @Inject constructor(
    private val engine: RecitationEngine,
    private val speech: SpeechEngine,
    private val clock: Clock,
    private val audio: LocalAudioSource,
    private val provisioner: VerseAudioProvisioner,
    private val guya: GuyaAudioSource,
    @Main private val main: CoroutineDispatcher,
    @ApplicationScope private val scope: CoroutineScope,
    private val mediaProvisioner: MediaAudioProvisioner = MediaAudioProvisioner { _, _, _, _, _, _ -> null },
    private val effects: PlaybackEffects = NoOpPlaybackEffects,
) {
    private val _state = MutableStateFlow(PresetPlaybackState())
    val state: StateFlow<PresetPlaybackState> = _state.asStateFlow()

    private var sequence: PresetSequence = PresetSequence()
    private var reciter: Reciter? = null
    private var listener: PresetPlaybackListener? = null

    /**
     * Resolves a step's pinned `reciterKey` to a per-ayah [Reciter] (plan 03 D37), or null to
     * fall back to the run's default voice. Passed at load time so the player stays free of the
     * catalogue's concrete type and remains unit-testable on the JVM.
     */
    private var voiceResolver: suspend (String?) -> Reciter? = { null }

    /** The reader's own speed, restored when the preset run ends. */
    private var restoreSpeed: PlaybackSpeed = PlaybackSpeed.NORMAL

    private var job: Job? = null

    /**
     * The cue index whose pause has already been announced, so a manual pause and the engine's own
     * paused emission cannot file two teardowns for the same stop. Reset when the cue plays again
     * and when a new run is loaded.
     */
    private var pauseAnnouncedFor: Int = -1

    /**
     * The inclusive global ayah a "play until" run must not pass, or `null` for a normal run.
     *
     * The mini-player offers page/surah/rub'/hizb/juz stops. A preset interleaves cues rather than
     * holding one queue, so the boundary is checked before each cue instead of truncating a list.
     * Cleared by [load] and [stop]: a stop point belongs to one run, not to every later one.
     */
    private var stopAtGlobal: Int? = null

    /**
     * Wall-clock length of the last recited verse (plan 03 D37). A `pauseFromVerse` silence
     * waits about this long — the tartil *is* the ruler, so the pause is measured from what
     * actually sounded, never estimated from text length.
     */
    private var lastVerseMs = 0L

    /**
     * Index whose audio has actually been handed to the engine. `-1` when the current cue is
     * not playing audio. Pause uses this to decide between "let the engine hold its position"
     * and "cancel the run" — without it, a pause during a gap would either be ignored or
     * resume audio that was never started.
     */
    private var audioStartedFor: Int = -1

    /**
     * Prepares a run. [startIndex] is a cue index — callers resolve "start at this ayah" with
     * [PresetSequence.indexOfAyah], so this class never re-implements that lookup.
     */
    fun load(
        sequence: PresetSequence,
        presetName: String,
        reciter: Reciter?,
        speed: PlaybackSpeed,
        startIndex: Int = 0,
        listener: PresetPlaybackListener? = null,
        voiceResolver: suspend (reciterKey: String?) -> Reciter? = { null },
    ) {
        stop()
        this.sequence = sequence
        this.reciter = reciter
        this.listener = listener
        this.voiceResolver = voiceResolver
        restoreSpeed = speed
        stopAtGlobal = null
        pauseAnnouncedFor = -1
        val start = startIndex.coerceIn(0, (sequence.size - 1).coerceAtLeast(0))
        _state.value = PresetPlaybackState(
            active = !sequence.isEmpty,
            presetName = presetName,
            index = if (sequence.isEmpty) -1 else start,
            size = sequence.size,
            cue = sequence.cueAt(start),
        )
    }

    fun play() {
        if (sequence.isEmpty) return
        if (job?.isActive == true) {
            // Resuming a paused recitation: the engine still holds the queue and its position.
            if (audioStartedFor == _state.value.index) {
                pauseAnnouncedFor = -1
                engine.play()
                // Report what the engine actually did, never what was asked for: an optimistic
                // `isPlaying` is how the dock ends up showing a pause icon over silent speakers.
                _state.update { it.copy(isPlaying = engine.state.value.sounding) }
            }
            return
        }
        val from = _state.value.index.takeIf { it >= 0 } ?: 0
        start(from)
    }

    fun pause() {
        val index = _state.value.index
        val wasPlaying = _state.value.isPlaying
        if (audioStartedFor == index && job?.isActive == true) {
            engine.pause()
        } else {
            // A spoken step or a gap cannot be resumed mid-way, so the run stops here and
            // `play` re-runs this cue from its beginning.
            job?.cancel()
            job = null
            speech.stop()
        }
        _state.update { it.copy(isPlaying = false, waiting = false, buffering = false) }
        if (wasPlaying) announcePause(index)
    }

    /** One teardown per stop, whether it came from the reader, a media button or the platform. */
    private fun announcePause(index: Int) {
        if (pauseAnnouncedFor == index) return
        pauseAnnouncedFor = index
        listener?.onPaused()
    }

    fun toggle() {
        if (_state.value.isPlaying) pause() else play()
    }

    /** Skips the rest of this ayah's recipe and starts the next one. */
    fun next() {
        sequence.nextAyahIndex(_state.value.index)?.let(::seek)
    }

    fun previous() {
        sequence.previousAyahIndex(_state.value.index)?.let(::seek)
    }

    /** Jump to a specific ayah inside the run (follow-along, a tap on a verse). */
    fun seekToAyah(surah: Int, ayah: Int) {
        sequence.indexOfAyah(surah, ayah)?.let(::seek)
    }

    /** Ends the run and hands the reader back their own speed. */
    fun stop() {
        job?.cancel()
        job = null
        speech.stop()
        engine.clear()
        engine.setSpeed(restoreSpeed)
        audioStartedFor = -1
        lastVerseMs = 0L
        voiceResolver = { null }
        sequence = PresetSequence()
        listener = null
        stopAtGlobal = null
        _state.value = PresetPlaybackState()
    }

    /**
     * Stops the current run once it has sounded [globalAyah] (inclusive), or clears the stop with
     * `null`. The next cue for a later verse ends the run through the normal [PresetPlaybackListener]
     * path, so the sitting closes exactly as a preset that reached its last cue.
     */
    fun setStopAt(globalAyah: Int?) {
        stopAtGlobal = globalAyah
    }

    /**
     * Updates the reader's standing speed while a run is loaded.
     *
     * The speed chip is the reader's own choice, not a recipe step: the current audio cue follows
     * it immediately, and leaving the run hands this speed back instead of the one the run
     * started with. A cue that pins its own speed still plays at the recipe's speed.
     */
    fun updateSpeed(speed: PlaybackSpeed) {
        restoreSpeed = speed
        if (job?.isActive == true && audioStartedFor == _state.value.index) {
            engine.setSpeed(speed)
        }
    }

    // ---- the run ----------------------------------------------------------------

    private fun seek(target: Int) {
        val wasPlaying = _state.value.isPlaying
        job?.cancel()
        job = null
        speech.stop()
        engine.clear()
        audioStartedFor = -1
        _state.update {
            it.copy(
                index = target,
                cue = sequence.cueAt(target),
                isPlaying = false,
                waiting = false,
                buffering = false,
                speakingTts = false,
                audioPrepared = false,
                finished = false,
                failed = false,
            )
        }
        if (wasPlaying) start(target)
    }

    private fun start(from: Int) {
        job?.cancel()
        job = scope.launch {
            var index = from
            while (index in sequence.cues.indices) {
                val cue = sequence.cues[index]
                val stop = stopAtGlobal
                val cueGlobal = AyahNumbering.globalAyah(cue.surah, cue.ayah)
                if (stop != null && cueGlobal != null && cueGlobal > stop) {
                    stopAtGlobal = null
                    _state.update {
                        it.copy(
                            isPlaying = false,
                            finished = true,
                            index = (index - 1).coerceAtLeast(0),
                        )
                    }
                    listener?.onFinished()
                    return@launch
                }
                _state.update {
                    it.copy(
                        index = index,
                        cue = cue,
                        isPlaying = true,
                        waiting = false,
                        buffering = false,
                        speakingTts = false,
                        audioPrepared = false,
                        finished = false,
                        failed = false,
                    )
                }

                // The whole cue is guarded so a fault — a URL the engine rejects, a TTS error,
                // anything — ends the run as `failed` rather than throwing onto the application
                // scope. An uncaught throw there has no handler and would kill the process, so a
                // reader must never be able to crash the app by choosing a preset.
                val played = try {
                    // Gaps are real waits. A `pauseFromVerse` silence waits about the tartil of
                    // the verse that just sounded (plan 03 D37) — measured, never estimated; the
                    // declared gap is the floor and the fallback when no verse has played yet.
                    val gapMs = if (cue.gapBeforeFromVerse && lastVerseMs > 0L) {
                        maxOf(cue.gapBeforeMs, lastVerseMs.toInt())
                    } else {
                        cue.gapBeforeMs
                    }
                    if (gapMs > 0) {
                        _state.update { it.copy(waiting = true) }
                        delay(gapMs.toLong())
                        _state.update { it.copy(waiting = false) }
                    }

                    val startedAt = clock.nowMillis()
                    val ok = when (cue) {
                        is PresetCue.Recite -> awaitAudio(cue, index)
                        is PresetCue.Speak -> playSpeak(cue, index)
                    }
                    if (ok) {
                        val elapsed = clock.nowMillis() - startedAt
                        // A recited verse becomes the ruler for the next verse-sized pause.
                        if (cue is PresetCue.Recite) lastVerseMs = elapsed
                        listener?.onCueFinished(cue, elapsed)
                    }
                    ok
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    false
                }

                if (!played) {
                    _state.update {
                        it.copy(isPlaying = false, waiting = false, buffering = false, speakingTts = false, failed = true)
                    }
                    return@launch
                }
                index++
            }

            _state.update {
                it.copy(isPlaying = false, finished = true, index = sequence.size - 1)
            }
            stopAtGlobal = null
            listener?.onFinished()
        }
    }

    /**
     * Hands one ayah to the audio engine and waits for it to end.
     *
     * `ended`/`failed` are the only two terminal states that matter here; buffering and
     * position are the engine's business. Because the queue is a single item, "the queue
     * ended" and "this ayah ended" are the same event — the same property that makes
     * follow-along highlighting work without a poll.
     *
     * A step may pin its own reciter (plan 03 D37). A pinned voice that cannot recite
     * verse-by-verse (a whole-juz file cannot start at verse 17) is *not* silently used —
     * the run's default voice takes the cue, the same honesty rule as D22.
     */
    private suspend fun awaitAudio(cue: PresetCue.Recite, index: Int): Boolean {
        val voice = cue.reciterKey?.let { voiceResolver(it) } ?: reciter ?: return false
        val url = resolveReciteUrl(voice, cue, index)
        return playUrl(
            url = url,
            surah = cue.surah,
            ayah = cue.ayah,
            globalAyah = cue.globalAyah,
            page = cue.page,
            speed = cue.speed,
            index = index,
            alternates = reciteAlternates(voice, cue, url),
            // Carried so the engine can still prefer a file that landed between this cue being
            // resolved and it being opened — the same rule the reader's own queue gets.
            voice = voice.key to voice.style,
        )
    }

    /**
     * A translation/tafsir step: play its **guya audio** when the backend has one for this verse —
     * the step's pinned media edition first, else the verified edition for its text key —
     * otherwise speak the bundled text aloud (TTS). Audio wins because the owner asked to hear real
     * narrated translation/tafsir verse by verse; TTS is the honest fallback so a step is never
     * skipped silently.
     */
    private suspend fun playSpeak(cue: PresetCue.Speak, index: Int): Boolean {
        val pinnedLocal = cue.audioEditionKey?.ifBlank { null }?.let { editionKey ->
            audio.current().find(editionKey, "", cue.surah, cue.ayah)
        }
        val contentType = if (cue.tafsir) MediaContentType.TAFSIR else MediaContentType.TRANSLATION
        val provisioned = if (pinnedLocal != null) {
            pinnedLocal
        } else {
            val slowNotice = scope.launch {
                delay(LOCAL_RESOLVE_GRACE_MS)
                _state.update {
                    if (it.index == index && !it.audioPrepared && !it.speakingTts) {
                        it.copy(buffering = true)
                    } else {
                        it
                    }
                }
            }
            try {
                mediaProvisioner.provision(
                    contentType, cue.textKey, cue.audioEditionKey, cue.surah, cue.ayah,
                    VerseAudioProvisioner.DEFAULT_BUDGET_MS,
                )
            } finally {
                slowNotice.cancel()
            }
        }
        val origins = if (provisioned != null) {
            listOf(FILE_SCHEME + provisioned)
        } else {
            guya.resolveOrigins(contentType, cue.textKey, cue.surah, cue.ayah, cue.audioEditionKey)
        }
        val url = origins.firstOrNull()
        if (url == null) {
            // A text-only cue has no audio to report: clear the engine so the page's wave reads
            // "no duration" (sweep) instead of the previous cue's stale position, then speak.
            _state.update { it.copy(buffering = false, speakingTts = true, audioPrepared = false) }
            // The engine goes quiet for this step, but the run does not end: hold the ambient bed
            // across the clear and let it go when the utterance finishes, errors or is cancelled.
            effects.setAmbientHeld(true)
            withContext(main) { engine.clear() }
            try {
                speech.speak(cue.text, cue.languageCode, cue.speed)
            } finally {
                effects.setAmbientHeld(false)
            }
            return true
        }
        val global = AyahNumbering.globalAyah(cue.surah, cue.ayah) ?: return false
        return playUrl(
            url = url,
            surah = cue.surah,
            ayah = cue.ayah,
            globalAyah = global,
            page = cue.page,
            speed = cue.speed,
            index = index,
            alternates = if (provisioned != null) emptyList() else origins.drop(1),
        )
    }

    /**
     * Plays one fixed URL through the engine and waits for it to end. Shared by a recited ayah and
     * a spoken step's guya audio — both are just "play this file, then move on."
     *
     * The engine calls run under [withContext] on [main]: ExoPlayer is single-threaded and this
     * loop runs on the IO application scope, so touching the player from here without the hop is
     * what crashed the app the moment a preset started.
     */
    private suspend fun playUrl(
        url: String,
        surah: Int,
        ayah: Int,
        globalAyah: Int,
        page: Int,
        speed: Float,
        index: Int,
        alternates: List<String> = emptyList(),
        voice: Pair<String, String>? = null,
    ): Boolean {
        val track = RecitationTrack(
            surah = surah,
            ayah = ayah,
            globalAyah = globalAyah,
            page = page,
            url = url,
            alternates = alternates,
            // A cue resolved from a spoken edition has no reciter to re-resolve against, and its URL
            // is already the answer — blank identity tells the engine to leave it alone.
            reciterKey = voice?.first.orEmpty(),
            style = voice?.second.orEmpty(),
        )
        audioStartedFor = index
        withContext(main) {
            engine.setSpeed(PlaybackSpeed.fromValue(speed))
            engine.setQueue(listOf(track), startIndex = 0, playWhenReady = true)
        }
        val armedState = engine.state.value
        _state.update {
            if (it.index == index) {
                it.copy(
                    audioPrepared = true,
                    buffering = armedState.buffering,
                    isPlaying = armedState.sounding,
                )
            } else {
                it
            }
        }
        val terminal = engine.state
            .onEach { playback -> mirrorAudio(playback, index) }
            .first { playback -> playback.ended || playback.failed }
        audioStartedFor = -1
        return !terminal.failed
    }

    /**
     * Keeps the run's [PresetPlaybackState.isPlaying] honest about the player underneath it.
     *
     * The engine can go silent without the cue ending — Bluetooth dropped, headphones unplugged,
     * another app taking audio focus, the reader screen pausing it as it stops. If the run still
     * claims to be playing, the dock shows a pause icon over silent speakers and the first tap only
     * corrects the flag, which is exactly what a dead play/pause button looks and feels like. Buffering
     * counts as sounding (see `PlaybackState.sounding`), so a slow first ayah is never mistaken for a
     * pause.
     */
    private fun mirrorAudio(playback: PlaybackState, index: Int) {
        if (audioStartedFor != index) return
        if (playback.sounding) pauseAnnouncedFor = -1
        if (playback.sustainedPause) announcePause(index)
        val sounding = playback.sounding
        val buffering = playback.buffering
        _state.update {
            if (it.isPlaying == sounding && it.buffering == buffering) {
                it
            } else {
                it.copy(isPlaying = sounding, buffering = buffering)
            }
        }
    }

    /**
     * Disk first, then download-and-wait, then stream — for a recited ayah.
     *
     * The reader chose this reciter to hear verse by verse, so a verse that is not yet on disk is
     * fetched and awaited before it sounds — the "auto-download while playing" behaviour. A verse
     * that cannot be provided (no per-ayah edition, offline, timed out) still plays by streaming
     * rather than stalling the run: provisioning may speed playback up, never break it.
     */
    private suspend fun resolveReciteUrl(voice: Reciter, cue: PresetCue.Recite, index: Int): String {
        val remote = voice.urlFor(cue.surah, cue.ayah, cue.globalAyah)
        audio.current().find(voice.key, voice.style, cue.surah, cue.ayah)?.let { return FILE_SCHEME + it }
        _state.update {
            if (it.index == index && !it.audioPrepared) it.copy(buffering = true) else it
        }
        val provisioned = provisioner.provision(
            reciterKey = voice.key,
            style = voice.style,
            surah = cue.surah,
            ayah = cue.ayah,
            budgetMs = VerseAudioProvisioner.DEFAULT_BUDGET_MS,
        )
        return provisioned?.let { FILE_SCHEME + it } ?: remote
    }

    /**
     * The origins after the one [resolveReciteUrl] chose, so a streamed ayah can fall through too.
     *
     * A disk hit or a freshly provisioned file returns nothing: that verse is already on the device and
     * has no business reaching a network. Only a streamed URL gets a chain, and the chosen one is
     * filtered out so the engine never retries the identical request.
     */
    private fun reciteAlternates(voice: Reciter, cue: PresetCue.Recite, chosen: String): List<String> {
        if (chosen.startsWith(FILE_SCHEME)) return emptyList()
        return voice.urlCandidates(cue.surah, cue.ayah, cue.globalAyah).filterNot { it == chosen }
    }

    private companion object {
        const val FILE_SCHEME = "file://"
        const val LOCAL_RESOLVE_GRACE_MS = 40L
    }
}
