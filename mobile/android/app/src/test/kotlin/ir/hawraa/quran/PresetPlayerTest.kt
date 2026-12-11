package ir.hawraa.quran

import androidx.media3.exoplayer.ExoPlayer
import ir.hawraa.quran.data.audio.NoOpPlaybackEffects
import ir.hawraa.quran.data.audio.PlaybackEffects
import ir.hawraa.quran.data.preset.PresetPlaybackListener
import ir.hawraa.quran.data.preset.PresetPlayer
import ir.hawraa.quran.data.recitation.PlaybackState
import ir.hawraa.quran.data.recitation.RecitationEngine
import ir.hawraa.quran.data.recitation.SpeechEngine
import ir.hawraa.quran.domain.Clock
import ir.hawraa.quran.domain.download.LocalAudioIndex
import ir.hawraa.quran.domain.download.LocalAudioSource
import ir.hawraa.quran.domain.download.MediaAudioProvisioner
import ir.hawraa.quran.domain.download.VerseAudioProvisioner
import ir.hawraa.quran.domain.media.GuyaAudioSource
import ir.hawraa.quran.domain.preset.Preset
import ir.hawraa.quran.domain.preset.PresetCue
import ir.hawraa.quran.domain.preset.PresetSequenceBuilder
import ir.hawraa.quran.domain.preset.PresetStep
import ir.hawraa.quran.domain.quran.QuranVerse
import ir.hawraa.quran.domain.quran.VerseItem
import ir.hawraa.quran.domain.quran.VerseTranslation
import ir.hawraa.quran.domain.recitation.PlaybackSpeed
import ir.hawraa.quran.domain.recitation.RecitationTrack
import ir.hawraa.quran.domain.recitation.Reciter
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The preset player, driven by fake engines.
 *
 * This is where the recipe language actually becomes behaviour, so the tests assert the thing
 * the user hears: **which source makes which sound, in which order**. The fakes end a cue only
 * when the test says so, which makes the ordering deterministic without a single sleep.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PresetPlayerTest {

    // ---- fakes -------------------------------------------------------------------

    private open class FakeEngine : RecitationEngine {
        private val _state = MutableStateFlow(PlaybackState())
        override val state: StateFlow<PlaybackState> = _state.asStateFlow()

        /** Every URL handed to the player, in order — the audible sequence. */
        val played = mutableListOf<String>()
        var currentSpeed: PlaybackSpeed = PlaybackSpeed.NORMAL
        var paused = false
        var cleared = false

        override fun setQueue(tracks: List<RecitationTrack>, startIndex: Int, playWhenReady: Boolean) {
            played += tracks.map { it.url }
            _state.value = PlaybackState(
                isPlaying = playWhenReady,
                index = startIndex,
                queueSize = tracks.size,
                speed = currentSpeed,
            )
        }

        override fun play() {
            paused = false
            _state.update { it.copy(isPlaying = true) }
        }

        override fun pause() {
            paused = true
            _state.update { it.copy(isPlaying = false) }
        }

        override fun seekToIndex(index: Int, play: Boolean) = Unit

        override fun setSpeed(speed: PlaybackSpeed) {
            currentSpeed = speed
            _state.update { it.copy(speed = speed) }
        }

        override fun setRepeatAyah(repeat: Boolean) = Unit

        override fun clear() {
            cleared = true
            _state.value = PlaybackState(speed = currentSpeed)
        }

        override fun release() = Unit

        fun finishCue() = _state.update { it.copy(ended = true, isPlaying = false) }
        fun failCue() = _state.update { it.copy(failed = true, isPlaying = false) }

        /** The player stopped sounding on its own — Bluetooth dropped, focus taken — mid-cue. */
        fun goSilent() = _state.update { it.copy(isPlaying = false) }

        /** A brief focus duck: Media3 still wants to play and will resume on focus gain. */
        fun duck() = _state.update { it.copy(isPlaying = false, ducked = true) }

        /** Loading the next byte of the same cue: silent for a moment, but not paused. */
        fun startBuffering() = _state.update { it.copy(isPlaying = false, buffering = true) }
    }

    private class FakeSpeech : SpeechEngine {
        val spoken = mutableListOf<String>()
        private var pending: (() -> Unit)? = null
        var stopped = false
        override val available: Boolean get() = true

        override suspend fun speak(text: String, languageCode: String?, speed: Float) {
            spoken += text
            kotlinx.coroutines.suspendCancellableCoroutine<Unit> { continuation ->
                pending = { if (continuation.isActive) continuation.resumeWith(Result.success(Unit)) }
            }
        }

        override fun stop() {
            stopped = true
            pending?.invoke()
            pending = null
        }

        override fun release() = Unit

        fun finishUtterance() {
            pending?.invoke()
            pending = null
        }
    }

    private class RecordingListener : PresetPlaybackListener {
        val finished = mutableListOf<PresetCue>()
        var elapsed = mutableListOf<Long>()
        var runFinished = 0
        var paused = 0

        override fun onCueFinished(cue: PresetCue, elapsedMs: Long) {
            finished += cue
            elapsed += elapsedMs
        }

        override fun onFinished() {
            runFinished++
        }

        override fun onPaused() {
            paused++
        }
    }

    // ---- fixtures ----------------------------------------------------------------

    private val reciter = Reciter(
        key = "test",
        nameFa = "قاری",
        nameEn = "Reciter",
        style = "murattal",
        bitrate = 48,
        urlTemplate = "https://cdn.test/{ayah}.mp3",
    )

    private val ansarian = VerseTranslation("ansarian", "ترجمه")

    private fun verse(surah: Int, ayah: Int, page: Int = 1) = VerseItem(
        page = page,
        verse = QuranVerse(
            key = "$surah:$ayah",
            surah = surah,
            ayah = ayah,
            textUthmani = "…",
            translations = listOf(ansarian),
            juz = 1,
            hizb = 1,
            rubElHizb = 1,
            sajdah = null,
        ),
    )

    /** verse ×2, its translation, then verse once more — the second recipe from the brief. */
    private val recipe = Preset(
        clientId = "p1",
        name = "آیه، ترجمه، آیه",
        steps = listOf(
            PresetStep.ayah(repeat = 2),
            PresetStep.translation("ansarian"),
            PresetStep.ayah(),
        ),
    )

    private var now = 1_000_000L

    /**
     * The player's scope must be driven by the test scheduler (so `advanceUntilIdle` runs the
     * cue loop) but must **not** be a child of the test job — a run suspended on an ayah that
     * never ends would otherwise hang `runTest`. `backgroundScope` looks like the right tool
     * and is not: its tasks are not advanced here, which silently produced a player that never
     * started.
     */
    private fun TestScope.playerScope() = CoroutineScope(StandardTestDispatcher(testScheduler))

    /**
     * The player hops to this dispatcher for every Media3 call. In production it is the main
     * thread (ExoPlayer is single-threaded); here it is a test dispatcher on the same scheduler,
     * so `advanceUntilIdle` drives it. Passing the real `Dispatchers.Main` would fail on the JVM.
     */
    private fun TestScope.mainDispatcher() = StandardTestDispatcher(testScheduler)

    private fun TestScope.player(
        engine: FakeEngine,
        speech: FakeSpeech,
        listener: PresetPlaybackListener? = null,
    ): PresetPlayer {
        val player = PresetPlayer(
            engine = engine,
            speech = speech,
            clock = Clock { now },
            audio = LocalAudioSource { LocalAudioIndex.EMPTY },
            provisioner = VerseAudioProvisioner { _, _, _, _, _ -> null },
            guya = GuyaAudioSource { _, _, _, _, _ -> emptyList() },
            main = mainDispatcher(),
            scope = playerScope(),
        )
        player.load(
            sequence = PresetSequenceBuilder.build(recipe, listOf(verse(1, 1))),
            presetName = recipe.name,
            reciter = reciter,
            speed = PlaybackSpeed.NORMAL,
            listener = listener,
        )
        return player
    }

    // ---- the run -----------------------------------------------------------------

    @Test
    fun a_pinned_step_voice_resolves_through_the_loader_resolver() = runTest {
        // Plan 03 D37: the recipe names different reciters per ayah step. The player asks the
        // resolver passed at load time, and the URL of each cue proves which voice answered.
        val engine = FakeEngine()
        val speech = FakeSpeech()
        val pinned = recipe.copy(
            steps = listOf(
                PresetStep.ayah(reciterKey = "other"),
                PresetStep.ayah(reciterKey = "missing"),
            ),
        )
        val other = reciter.copy(key = "other", urlTemplate = "https://other.test/{ayah}.mp3")
        val player = PresetPlayer(
            engine = engine,
            speech = speech,
            clock = Clock { now },
            audio = LocalAudioSource { LocalAudioIndex.EMPTY },
            provisioner = VerseAudioProvisioner { _, _, _, _, _ -> null },
            guya = GuyaAudioSource { _, _, _, _, _ -> emptyList() },
            main = mainDispatcher(),
            scope = playerScope(),
        )
        player.load(
            sequence = PresetSequenceBuilder.build(pinned, listOf(verse(1, 1))),
            presetName = pinned.name,
            reciter = reciter,
            speed = PlaybackSpeed.NORMAL,
            voiceResolver = { key -> if (key == "other") other else null },
        )
        player.play()
        advanceUntilIdle()
        engine.finishCue()
        advanceUntilIdle()
        engine.finishCue()
        advanceUntilIdle()

        // "other" answered the first cue; the unresolvable key fell back to the run's default.
        assertEquals(
            listOf("https://other.test/1.mp3", "https://cdn.test/1.mp3"),
            engine.played,
        )
    }

    @Test
    fun a_verse_sized_pause_waits_the_length_of_the_recitation_that_just_ended() = runTest {
        // Plan 03 D37: the pause is not a guessed constant — it is measured from what sounded.
        val engine = FakeEngine()
        val speech = FakeSpeech()
        val paused = recipe.copy(
            steps = listOf(
                PresetStep.ayah(),
                PresetStep.silence(gapMs = 500, fromVerse = true),
                PresetStep.translation("ansarian"),
            ),
        )
        val player = PresetPlayer(
            engine = engine,
            speech = speech,
            clock = Clock { now },
            audio = LocalAudioSource { LocalAudioIndex.EMPTY },
            provisioner = VerseAudioProvisioner { _, _, _, _, _ -> null },
            guya = GuyaAudioSource { _, _, _, _, _ -> emptyList() },
            main = mainDispatcher(),
            scope = playerScope(),
        )
        player.load(
            sequence = PresetSequenceBuilder.build(paused, listOf(verse(1, 1))),
            presetName = paused.name,
            reciter = reciter,
            speed = PlaybackSpeed.NORMAL,
        )
        player.play()
        advanceUntilIdle()

        // The recitation ends 4_000 ms after it started — the ruler for the next pause.
        // Note: no `advanceUntilIdle` here — it would run the pause out entirely.
        now += 4_000
        engine.finishCue()

        // The spoken cue is gated behind the pause: still unspeaking at +3_999 ms…
        advanceTimeBy(3_999)
        runCurrent()
        assertTrue(speech.spoken.isEmpty())
        // …and spoken right after the measured length elapses.
        advanceTimeBy(1)
        runCurrent()
        assertEquals(listOf("ترجمه"), speech.spoken)
    }


    @Test
    fun a_recipe_alternates_recitation_and_speech_in_order() = runTest {
        val engine = FakeEngine()
        val speech = FakeSpeech()
        val player = player(engine, speech)
        advanceUntilIdle()

        player.play()
        advanceUntilIdle()
        // First repetition of the verse, from the reciter.
        assertEquals(listOf("https://cdn.test/1.mp3"), engine.played)
        assertTrue(speech.spoken.isEmpty())

        engine.finishCue()
        advanceUntilIdle()
        // Second repetition: the same file, queued again.
        assertEquals(2, engine.played.size)

        engine.finishCue()
        advanceUntilIdle()
        // Now the translation is spoken.
        assertEquals(listOf(ansarian.text), speech.spoken)

        speech.finishUtterance()
        advanceUntilIdle()
        // And the verse once more.
        assertEquals(3, engine.played.size)
    }

    @Test
    fun the_run_reports_every_finished_cue_and_then_itself() = runTest {
        val engine = FakeEngine()
        val speech = FakeSpeech()
        val listener = RecordingListener()
        val player = player(engine, speech, listener)
        advanceUntilIdle()

        player.play()
        advanceUntilIdle()
        engine.finishCue(); advanceUntilIdle()
        engine.finishCue(); advanceUntilIdle()
        speech.finishUtterance(); advanceUntilIdle()
        engine.finishCue(); advanceUntilIdle()

        assertEquals(4, listener.finished.size)
        assertEquals(1, listener.runFinished)
        assertTrue(player.state.value.finished)
        assertFalse(player.state.value.isPlaying)
    }

    @Test
    fun a_stop_point_ends_the_run_after_the_requested_verse() = runTest {
        // The mini-player's "play until" sets an inclusive global ayah. A preset interleaves cues,
        // so the player must end the run before queueing the first cue of a later verse.
        val engine = FakeEngine()
        val speech = FakeSpeech()
        val listener = RecordingListener()
        val single = Preset(
            clientId = "stop",
            name = "آیه",
            steps = listOf(PresetStep.ayah()),
        )
        val player = PresetPlayer(
            engine = engine,
            speech = speech,
            clock = Clock { now },
            audio = LocalAudioSource { LocalAudioIndex.EMPTY },
            provisioner = VerseAudioProvisioner { _, _, _, _, _ -> null },
            guya = GuyaAudioSource { _, _, _, _, _ -> emptyList() },
            main = mainDispatcher(),
            scope = playerScope(),
        )
        player.load(
            sequence = PresetSequenceBuilder.build(
                single,
                listOf(verse(1, 1), verse(1, 2), verse(1, 3)),
            ),
            presetName = single.name,
            reciter = reciter,
            speed = PlaybackSpeed.NORMAL,
            listener = listener,
        )
        advanceUntilIdle()

        player.setStopAt(requireNotNull(ir.hawraa.quran.domain.recitation.AyahNumbering.globalAyah(1, 2)))
        player.play()
        advanceUntilIdle()
        assertEquals(listOf("https://cdn.test/1.mp3"), engine.played)

        engine.finishCue()
        advanceUntilIdle()
        assertEquals(listOf("https://cdn.test/1.mp3", "https://cdn.test/2.mp3"), engine.played)

        engine.finishCue()
        advanceUntilIdle()

        assertEquals("must not start the verse after the stop", 2, engine.played.size)
        assertTrue(player.state.value.finished)
        assertFalse(player.state.value.isPlaying)
        assertEquals(1, listener.runFinished)
    }

    @Test
    fun elapsed_time_is_reported_per_cue() = runTest {
        val engine = FakeEngine()
        val listener = RecordingListener()
        val player = player(engine, FakeSpeech(), listener)
        advanceUntilIdle()

        player.play()
        advanceUntilIdle()
        now += 3_500
        engine.finishCue()
        advanceUntilIdle()

        assertEquals(3_500L, listener.elapsed.first())
    }

    @Test
    fun a_declared_gap_is_waited_out_before_the_next_sound() = runTest {
        val engine = FakeEngine()
        val speech = FakeSpeech()
        val gapped = recipe.copy(
            steps = listOf(PresetStep.ayah(gapMs = 2_000), PresetStep.translation("ansarian")),
        )
        val player = PresetPlayer(
            engine = engine,
            speech = speech,
            clock = Clock { now },
            audio = LocalAudioSource { LocalAudioIndex.EMPTY },
            provisioner = VerseAudioProvisioner { _, _, _, _, _ -> null },
            guya = GuyaAudioSource { _, _, _, _, _ -> emptyList() },
            main = mainDispatcher(),
            scope = playerScope(),
        )
        player.load(
            sequence = PresetSequenceBuilder.build(gapped, listOf(verse(1, 1))),
            presetName = gapped.name,
            reciter = reciter,
            speed = PlaybackSpeed.NORMAL,
        )
        advanceUntilIdle()

        player.play()
        advanceUntilIdle()
        engine.finishCue()
        // The translation must not start until the gap has elapsed; virtual time proves it
        // without sleeping.
        advanceTimeBy(1_000)
        assertTrue(speech.spoken.isEmpty())
        advanceUntilIdle()
        assertEquals(listOf(ansarian.text), speech.spoken)
    }

    // ---- transport ----------------------------------------------------------------

    @Test
    fun pause_holds_the_audio_position_and_play_resumes_without_re_queueing() = runTest {
        val engine = FakeEngine()
        val player = player(engine, FakeSpeech())
        advanceUntilIdle()

        player.play()
        advanceUntilIdle()
        assertEquals(1, engine.played.size)

        player.pause()
        advanceUntilIdle()
        assertTrue(engine.paused)
        assertFalse(player.state.value.isPlaying)

        player.play()
        advanceUntilIdle()
        // The same ayah continues: no second queue was built.
        assertEquals(1, engine.played.size)
        assertFalse(engine.paused)
    }

    @Test
    fun pausing_a_run_announces_one_sustained_pause() = runTest {
        val engine = FakeEngine()
        val listener = RecordingListener()
        val player = player(engine, FakeSpeech(), listener)
        advanceUntilIdle()

        player.play()
        advanceUntilIdle()
        player.pause()
        advanceUntilIdle()

        assertEquals("a manual pause is one teardown", 1, listener.paused)
        // The engine's own paused emission arrives too; it must not file a second one.
        engine.goSilent()
        advanceUntilIdle()
        assertEquals(1, listener.paused)
    }

    @Test
    fun a_transient_focus_duck_is_not_announced_as_a_pause() = runTest {
        val engine = FakeEngine()
        val listener = RecordingListener()
        val player = player(engine, FakeSpeech(), listener)
        advanceUntilIdle()

        player.play()
        advanceUntilIdle()
        engine.duck()
        advanceUntilIdle()

        assertEquals("a notification sound must not split the sitting", 0, listener.paused)
    }

    @Test
    fun a_sustained_silent_stop_announces_a_pause() = runTest {
        val engine = FakeEngine()
        val listener = RecordingListener()
        val player = player(engine, FakeSpeech(), listener)
        advanceUntilIdle()

        player.play()
        advanceUntilIdle()
        engine.goSilent()
        advanceUntilIdle()

        assertEquals("a permanent loss is a teardown", 1, listener.paused)
    }

    @Test
    fun pause_during_speech_stops_the_voice_and_play_restarts_that_step() = runTest {
        val engine = FakeEngine()
        val speech = FakeSpeech()
        val spokenFirst = recipe.copy(
            steps = listOf(PresetStep.translation("ansarian"), PresetStep.ayah()),
        )
        val player = PresetPlayer(
            engine = engine,
            speech = speech,
            clock = Clock { now },
            audio = LocalAudioSource { LocalAudioIndex.EMPTY },
            provisioner = VerseAudioProvisioner { _, _, _, _, _ -> null },
            guya = GuyaAudioSource { _, _, _, _, _ -> emptyList() },
            main = mainDispatcher(),
            scope = playerScope(),
        )
        player.load(
            sequence = PresetSequenceBuilder.build(spokenFirst, listOf(verse(1, 1))),
            presetName = spokenFirst.name,
            reciter = reciter,
            speed = PlaybackSpeed.NORMAL,
        )
        advanceUntilIdle()

        player.play()
        advanceUntilIdle()
        assertEquals(1, speech.spoken.size)

        player.pause()
        advanceUntilIdle()
        assertTrue(speech.stopped)
        assertFalse(player.state.value.isPlaying)

        // TTS cannot resume mid-utterance, so play re-speaks the same step.
        player.play()
        advanceUntilIdle()
        assertEquals(2, speech.spoken.size)
    }

    @Test
    fun next_skips_the_rest_of_this_ayah_recipe() = runTest {
        val engine = FakeEngine()
        val speech = FakeSpeech()
        val twoVerses = PresetSequenceBuilder.build(
            recipe,
            listOf(verse(1, 1), verse(1, 2)),
        )
        val player = PresetPlayer(
            engine = engine,
            speech = speech,
            clock = Clock { now },
            audio = LocalAudioSource { LocalAudioIndex.EMPTY },
            provisioner = VerseAudioProvisioner { _, _, _, _, _ -> null },
            guya = GuyaAudioSource { _, _, _, _, _ -> emptyList() },
            main = mainDispatcher(),
            scope = playerScope(),
        )
        player.load(twoVerses, recipe.name, reciter, PlaybackSpeed.NORMAL)
        advanceUntilIdle()

        player.play()
        advanceUntilIdle()
        player.next()
        advanceUntilIdle()

        // Verse 1 is global ayah 1; verse 2 is global ayah 2. Four cues per verse
        // (two recitations, a translation, a recitation), so verse 2 starts at index 4.
        assertEquals("https://cdn.test/2.mp3", engine.played.last())
        assertEquals(2, player.state.value.cue?.ayah)
        assertEquals(4, twoVerses.indexOfAyah(1, 2))
    }

    @Test
    fun a_failed_ayah_stops_the_run_instead_of_skipping_silently() = runTest {
        val engine = FakeEngine()
        val speech = FakeSpeech()
        val player = player(engine, speech)
        advanceUntilIdle()

        player.play()
        advanceUntilIdle()
        engine.failCue()
        advanceUntilIdle()

        assertTrue(player.state.value.failed)
        assertFalse(player.state.value.isPlaying)
        // Nothing was spoken: a broken recitation must not be papered over by continuing.
        assertTrue(speech.spoken.isEmpty())
        assertEquals(1, engine.played.size)
    }

    @Test
    fun stop_clears_the_queue_and_restores_the_readers_own_speed() = runTest {
        val engine = FakeEngine()
        val player = player(engine, FakeSpeech())
        advanceUntilIdle()

        player.play()
        advanceUntilIdle()
        // The recipe's default speed is 1×, but the reader had chosen 1.5×.
        engine.currentSpeed = PlaybackSpeed.ONE_AND_HALF

        player.stop()
        advanceUntilIdle()

        assertTrue(engine.cleared)
        assertEquals(PlaybackSpeed.NORMAL, engine.currentSpeed)
        assertFalse(player.state.value.active)
        assertNull(player.state.value.cue)
    }

    @Test
    fun an_empty_sequence_does_nothing_at_all() = runTest {
        val engine = FakeEngine()
        val player = PresetPlayer(
            engine,
            FakeSpeech(),
            Clock { now },
            LocalAudioSource { LocalAudioIndex.EMPTY },
            VerseAudioProvisioner { _, _, _, _, _ -> null },
            GuyaAudioSource { _, _, _, _, _ -> emptyList() },
            mainDispatcher(),
            playerScope(),
        )
        player.load(PresetSequenceBuilder.build(Preset(clientId = "x", name = "x"), emptyList()), "x", reciter, PlaybackSpeed.NORMAL)
        advanceUntilIdle()

        player.play()
        advanceUntilIdle()

        assertFalse(player.state.value.active)
        assertTrue(engine.played.isEmpty())
    }

    /**
     * The D26 behaviour: a verse that is not on disk is **provisioned** (downloaded and awaited)
     * and then played from that file, not streamed. The provisioner answers with a path; the player
     * must hand the engine a `file://` URL for it.
     */
    @Test
    fun a_verse_that_is_not_on_disk_is_provisioned_and_played_from_the_file() = runTest {
        val engine = FakeEngine()
        val player = PresetPlayer(
            engine = engine,
            speech = FakeSpeech(),
            clock = Clock { now },
            audio = LocalAudioSource { LocalAudioIndex.EMPTY },
            provisioner = VerseAudioProvisioner { _, _, _, _, _ -> "/data/recitation/test/ayah-1.mp3" },
            guya = GuyaAudioSource { _, _, _, _, _ -> emptyList() },
            main = mainDispatcher(),
            scope = playerScope(),
        )
        player.load(
            sequence = PresetSequenceBuilder.build(recipe, listOf(verse(1, 1))),
            presetName = recipe.name,
            reciter = reciter,
            speed = PlaybackSpeed.NORMAL,
        )
        advanceUntilIdle()

        player.play()
        advanceUntilIdle()

        assertEquals(listOf("file:///data/recitation/test/ayah-1.mp3"), engine.played)
    }

    /**
     * The regression the device crash exposed: an engine that throws (a bad URL, a wrong-thread
     * Media3 fault) must end the run as `failed`, never propagate onto the application scope and
     * kill the process. `runTest` fails the test if the exception escapes, so a green test here
     * proves the guard holds.
     */
    @Test
    fun an_engine_that_throws_ends_the_run_as_failed_not_a_crash() = runTest {
        val speech = FakeSpeech()
        val throwing = object : FakeEngine() {
            override fun setQueue(tracks: List<RecitationTrack>, startIndex: Int, playWhenReady: Boolean) {
                throw IllegalStateException("Player accessed on the wrong thread")
            }
        }
        val player = player(throwing, speech)
        advanceUntilIdle()

        player.play()
        advanceUntilIdle()

        assertTrue(player.state.value.failed)
        assertFalse(player.state.value.isPlaying)
        // The run stopped at the broken verse rather than continuing into the translation.
        assertTrue(speech.spoken.isEmpty())
    }

    /** A single translation step — the shape a guya-audio cue is built from. */
    private val translationRecipe = Preset(
        clientId = "t",
        name = "ترجمه",
        steps = listOf(PresetStep.translation("ansarian")),
    )

    private fun TestScope.translationPlayer(
        engine: FakeEngine,
        speech: FakeSpeech,
        guyaUrl: String?,
        mediaProvisioner: MediaAudioProvisioner = MediaAudioProvisioner { _, _, _, _, _, _ -> null },
        effects: PlaybackEffects = NoOpPlaybackEffects,
    ): PresetPlayer {
        val player = PresetPlayer(
            engine = engine,
            speech = speech,
            clock = Clock { now },
            audio = LocalAudioSource { LocalAudioIndex.EMPTY },
            provisioner = VerseAudioProvisioner { _, _, _, _, _ -> null },
            guya = GuyaAudioSource { _, _, _, _, _ -> listOfNotNull(guyaUrl) },
            main = mainDispatcher(),
            scope = playerScope(),
            mediaProvisioner = mediaProvisioner,
            effects = effects,
        )
        player.load(
            sequence = PresetSequenceBuilder.build(translationRecipe, listOf(verse(1, 1))),
            presetName = translationRecipe.name,
            reciter = reciter,
            speed = PlaybackSpeed.NORMAL,
        )
        return player
    }

    /**
     * D27b: a translation step plays the **guya audio** the backend has for the verse, not TTS.
     * The audible difference the owner asked for — a narrated translation, verse by verse.
     */
    @Test
    fun a_translation_step_plays_guya_audio_when_available_instead_of_tts() = runTest {
        val engine = FakeEngine()
        val speech = FakeSpeech()
        val player = translationPlayer(engine, speech, guyaUrl = "https://srv/guya/1.mp3")
        advanceUntilIdle()

        player.play()
        advanceUntilIdle()

        assertEquals(listOf("https://srv/guya/1.mp3"), engine.played)
        assertTrue(speech.spoken.isEmpty())
    }

    /**
     * A spoken layer that is not on disk yet is **provisioned** (downloaded and awaited) and then
     * played from that file, exactly like a recited verse (D26). This is what makes the second
     * listen local instead of another stream from the server.
     */
    @Test
    fun a_translation_step_that_is_not_on_disk_is_provisioned_and_played_from_the_file() = runTest {
        val engine = FakeEngine()
        val speech = FakeSpeech()
        var askedFor: Pair<Int, Int>? = null
        val provisioner = MediaAudioProvisioner { _, _, _, surah, ayah, _ ->
            askedFor = surah to ayah
            "/data/media/ansarian-guya/ayah/001/001.mp3"
        }
        val player = translationPlayer(
            engine,
            speech,
            guyaUrl = "https://srv/guya/1.mp3",
            mediaProvisioner = provisioner,
        )
        advanceUntilIdle()

        player.play()
        advanceUntilIdle()

        assertEquals(1 to 1, askedFor)
        assertEquals(listOf("file:///data/media/ansarian-guya/ayah/001/001.mp3"), engine.played)
        assertTrue(speech.spoken.isEmpty())
    }

    /**
     * The honest fallback: with no guya audio for the verse (the normal state until the owner drops
     * files), the step is spoken aloud by TTS rather than skipped.
     */
    @Test
    fun a_translation_step_falls_back_to_tts_when_no_guya_audio_exists() = runTest {
        val engine = FakeEngine()
        val speech = FakeSpeech()
        val player = translationPlayer(engine, speech, guyaUrl = null)
        advanceUntilIdle()

        player.play()
        advanceUntilIdle()

        assertEquals(listOf(ansarian.text), speech.spoken)
        assertTrue(engine.played.isEmpty())
    }

    // ---- the run's `isPlaying` follows the player, not the request ---------------
    //
    // The engine can go silent without the cue ending: the car turns off and the Bluetooth device
    // disappears, another app takes audio focus, the reader screen pauses as it stops. The run used
    // to keep claiming it was playing, so the dock drew a pause icon over silent speakers and the
    // first tap only corrected the flag — which is the dead play/pause button.

    @Test
    fun a_cue_the_player_went_silent_on_is_not_reported_as_playing() = runTest {
        val engine = FakeEngine()
        val speech = FakeSpeech()
        val player = player(engine, speech)
        advanceUntilIdle()

        player.play()
        advanceUntilIdle()
        assertTrue(player.state.value.isPlaying)

        engine.goSilent()
        advanceUntilIdle()
        assertFalse(player.state.value.isPlaying)

        // The next tap resumes for real, and the state follows the engine's answer.
        player.play()
        advanceUntilIdle()
        assertTrue(player.state.value.isPlaying)
        assertFalse(engine.paused)
    }

    /**
     * Buffering is the ordinary state of a first ayah over the network. Counting it as silence would
     * flip the dock to a play button for audio that is already on its way.
     */
    @Test
    fun a_cue_that_is_only_buffering_is_still_reported_as_playing() = runTest {
        val engine = FakeEngine()
        val speech = FakeSpeech()
        val player = player(engine, speech)
        advanceUntilIdle()

        player.play()
        advanceUntilIdle()

        engine.startBuffering()
        advanceUntilIdle()

        assertTrue(player.state.value.isPlaying)
        assertTrue(player.state.value.buffering)
    }

    @Test
    fun a_cached_pinned_translation_plays_from_disk_without_provisioning_or_buffering() = runTest {
        val engine = FakeEngine()
        val speech = FakeSpeech()
        var provisionCalls = 0
        val pinnedRecipe = Preset(
            clientId = "pinned-tr",
            name = "ترجمه",
            steps = listOf(PresetStep.translation("fa.ansarian", audioEditionKey = "ansarian-guya")),
        )
        val localIndex = LocalAudioIndex(
            entries = listOf(
                ir.hawraa.quran.domain.download.LocalAudioEntry(
                    reciterKey = "ansarian-guya",
                    style = "",
                    kind = ir.hawraa.quran.domain.download.EditionGranularity.AYAH,
                    surah = 1,
                    ayah = 1,
                    path = "/data/media/ansarian-guya/ayah/001/001.mp3",
                ),
            ),
        )
        val player = PresetPlayer(
            engine = engine,
            speech = speech,
            clock = Clock { now },
            audio = LocalAudioSource { localIndex },
            provisioner = VerseAudioProvisioner { _, _, _, _, _ -> null },
            guya = GuyaAudioSource { _, _, _, _, _ -> emptyList() },
            main = mainDispatcher(),
            scope = playerScope(),
            mediaProvisioner = MediaAudioProvisioner { _, _, _, _, _, _ ->
                provisionCalls++
                null
            },
        )
        val pinnedVerse = verse(1, 1).let { item ->
            item.copy(
                verse = item.verse.copy(
                    translations = listOf(VerseTranslation("fa.ansarian", "ترجمه")),
                ),
            )
        }
        player.load(
            sequence = PresetSequenceBuilder.build(pinnedRecipe, listOf(pinnedVerse)),
            presetName = pinnedRecipe.name,
            reciter = reciter,
            speed = PlaybackSpeed.NORMAL,
        )
        advanceUntilIdle()

        player.play()
        advanceUntilIdle()

        assertEquals(0, provisionCalls)
        assertEquals(listOf("file:///data/media/ansarian-guya/ayah/001/001.mp3"), engine.played)
        assertFalse(player.state.value.buffering)
        assertFalse(player.state.value.speakingTts)
        assertTrue(player.state.value.audioPrepared)
    }

    @Test
    fun a_tts_translation_cue_sets_speakingTts_without_buffering() = runTest {
        val engine = FakeEngine()
        val speech = FakeSpeech()
        val player = translationPlayer(engine, speech, guyaUrl = null)
        advanceUntilIdle()

        player.play()
        advanceUntilIdle()

        assertTrue(player.state.value.speakingTts)
        assertFalse(player.state.value.buffering)
        assertFalse(player.state.value.audioPrepared)
    }

    private class RecordingEffects : PlaybackEffects {
        val holds = mutableListOf<Boolean>()
        override fun bind(player: ExoPlayer, sessionId: Int) = Unit
        override fun unbind() = Unit
        override fun syncPlayback(playing: Boolean) = Unit
        override fun releaseTransport() = Unit
        override fun setAmbientActive(active: Boolean) = Unit
        override fun setAmbientHeld(held: Boolean) {
            holds += held
        }
    }

    @Test
    fun a_text_only_translation_holds_the_bed_until_the_voice_finishes() = runTest {
        val effects = RecordingEffects()
        val engine = FakeEngine()
        val speech = FakeSpeech()
        val player = translationPlayer(engine, speech, guyaUrl = null, effects = effects)
        advanceUntilIdle()

        player.play()
        advanceUntilIdle()

        assertEquals(listOf(true), effects.holds)
        assertTrue(player.state.value.speakingTts)

        speech.finishUtterance()
        advanceUntilIdle()

        assertEquals(listOf(true, false), effects.holds)
    }
}
