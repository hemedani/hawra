package ir.hawraa.quran

import android.app.Application
import android.content.Context
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.test.core.app.ApplicationProvider
import androidx.media3.exoplayer.ExoPlayer
import ir.hawraa.quran.data.audio.PlaybackEffects
import ir.hawraa.quran.data.recitation.Media3RecitationEngine
import ir.hawraa.quran.domain.download.LocalAudioEntry
import ir.hawraa.quran.domain.download.LocalAudioIndex
import ir.hawraa.quran.domain.download.LocalAudioRepair
import ir.hawraa.quran.domain.download.LocalAudioSource
import ir.hawraa.quran.domain.download.EditionGranularity
import ir.hawraa.quran.domain.recitation.AudioOrigin
import ir.hawraa.quran.domain.recitation.PlaybackSpeed
import ir.hawraa.quran.domain.recitation.RecitationTrack
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Exercises the real Media3 engine on the JVM.
 *
 * This cannot hear anything, but it *can* catch the failures that would otherwise only
 * appear on a device: a `SimpleCache` opened twice, a missing database provider, a player
 * built off the main thread, or a queue that reports the wrong index. Playback itself
 * (and the audio-focus behaviour) stays the owner's on-device check.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
@UnstableApi
class RecitationEngineTest {

    private lateinit var cache: SimpleCache
    private lateinit var engine: Media3RecitationEngine
    private lateinit var cacheDir: File

    /** What is "on disk" for this test: the engine asks it every time it is about to open a track. */
    private val disk = FakeLocalAudio()

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        cacheDir = File(context.cacheDir, "recitation-test").apply { mkdirs() }
        cache = SimpleCache(
            cacheDir,
            LeastRecentlyUsedCacheEvictor(8L * 1024 * 1024),
            StandaloneDatabaseProvider(context),
        )
        engine = Media3RecitationEngine(
            context,
            cache,
            NoOpPlaybackEffects,
            disk,
            repair,
            CoroutineScope(Dispatchers.Unconfined),
        )
    }

    /** Records what the engine threw away, so a bad file is a fact and not a hope. */
    private val repair = object : LocalAudioRepair {
        val discarded = mutableListOf<String>()

        override suspend fun discard(path: String) {
            discarded += path
        }
    }

    /**
     * A stand-in for `DownloadManager`'s index.
     *
     * Mutable on purpose: the whole point of the rule being tested is that a file can appear
     * *between* the moment a queue is armed and the moment the verse is reached, which is exactly
     * the case that used to stream audio the device already had.
     */
    private class FakeLocalAudio : LocalAudioSource {
        val entries = mutableListOf<LocalAudioEntry>()

        override fun current(): LocalAudioIndex = LocalAudioIndex(entries.toList())

        /** Pretends a download for [surah]:[ayah] has just completed. */
        fun land(reciterKey: String, surah: Int, ayah: Int) {
            entries += LocalAudioEntry(
                reciterKey = reciterKey,
                style = STYLE,
                kind = EditionGranularity.AYAH,
                surah = surah,
                ayah = ayah,
                path = "/data/recitation/$reciterKey/ayah/${surah.toString().padStart(3, '0')}/" +
                    "${ayah.toString().padStart(3, '0')}.mp3",
            )
        }

        companion object {
            const val RECITER = "parhizgar"
            const val STYLE = "murattal"
        }
    }

    /** The engine's audio treatments are Android-only; the queue logic needs none of them. */
    private object NoOpPlaybackEffects : PlaybackEffects {
        override fun bind(player: ExoPlayer, sessionId: Int) = Unit
        override fun unbind() = Unit
        override fun syncPlayback(playing: Boolean) = Unit
        override fun releaseTransport() = Unit
    }

    @After
    fun tearDown() {
        engine.release()
        cache.release()
        cacheDir.deleteRecursively()
    }

    private fun tracks(count: Int) = (1..count).map { ayah ->
        RecitationTrack(
            surah = 1,
            ayah = ayah,
            globalAyah = ayah,
            page = 1,
            url = "https://example.invalid/$ayah.mp3",
            reciterKey = FakeLocalAudio.RECITER,
            style = FakeLocalAudio.STYLE,
        )
    }

    // ---- disk before network -----------------------------------------------------
    //
    // The reader's promise: a verse is downloaded once and then played from storage. A queue is
    // built from a snapshot of the disk, but the download lands seconds later — so the engine has to
    // ask again when it actually opens a track, or it streams a file the device already has.

    @Test
    fun arming_prefers_a_verse_already_on_disk_over_its_streaming_url() {
        disk.land(FakeLocalAudio.RECITER, surah = 1, ayah = 2)

        engine.setQueue(tracks(4), startIndex = 1, playWhenReady = false)

        assertEquals(AudioOrigin.DISK, engine.state.value.origin)
    }

    @Test
    fun a_file_that_lands_after_arming_is_used_when_the_run_reaches_it() {
        engine.setQueue(tracks(4), startIndex = 0, playWhenReady = false)
        // Nothing downloaded yet: the queue's own http URL is what will be fetched.
        assertEquals(AudioOrigin.OTHER, engine.state.value.origin)

        // The auto-cache finishes while verse 1 is still sounding.
        disk.land(FakeLocalAudio.RECITER, surah = 1, ayah = 2)
        engine.seekToIndex(1, play = false)

        assertEquals(AudioOrigin.DISK, engine.state.value.origin)
    }

    @Test
    fun a_track_with_no_voice_identity_is_never_re_resolved() {
        // A preset cue handed an absolute URL, or a downloads-screen row: the URL is already the
        // answer. Re-resolving it would substitute a different voice's file for the one that was
        // chosen, so a blank identity must leave the track exactly as it was built.
        disk.land(FakeLocalAudio.RECITER, surah = 1, ayah = 1)
        val anonymous = listOf(
            RecitationTrack(surah = 1, ayah = 1, globalAyah = 1, page = 1, url = "https://example.invalid/1.mp3"),
        )

        engine.setQueue(anonymous, startIndex = 0, playWhenReady = false)

        assertEquals(AudioOrigin.OTHER, engine.state.value.origin)
    }

    // ---- a dead origin is remembered, not re-tested per verse --------------------
    //
    // Running with the backend down used to cost one refused connection *per verse*: every track
    // started at the mirror, waited for it to fail, and only then fell back. One surah is 286
    // verses, so the reader heard silence at the start of each of them. A host that has just failed
    // is a fact about the session, so the next verse must go straight to the archive that works.

    @Test
    fun a_host_that_just_failed_is_skipped_for_the_verses_behind_it() {
        val queue = (1..3).map { ayah ->
            RecitationTrack(
                surah = 1,
                ayah = ayah,
                globalAyah = ayah,
                page = 1,
                url = "https://down.example/$ayah.mp3",
                alternates = listOf("https://up.example/$ayah.mp3"),
                reciterKey = FakeLocalAudio.RECITER,
                style = FakeLocalAudio.STYLE,
            )
        }

        // Verse 1 was tried and its host refused. The queue is rebuilt from the same catalogue, so
        // its URLs still name that host — which is exactly the stale queue this rule protects.
        engine.markOriginDown("https://down.example/1.mp3")
        engine.setQueue(queue, startIndex = 0, playWhenReady = false)

        assertEquals("https://up.example/1.mp3", engine.resolvedUrl(0))
        assertEquals("https://up.example/2.mp3", engine.resolvedUrl(1))
        assertEquals("https://up.example/3.mp3", engine.resolvedUrl(2))
    }

    @Test
    fun an_origin_that_works_is_still_preferred_over_its_archive() {
        engine.setQueue(tracks(2), startIndex = 0, playWhenReady = false)
        assertEquals("https://example.invalid/1.mp3", engine.resolvedUrl(0))
    }

    @Test
    fun starts_idle() {
        val state = engine.state.value
        assertFalse(state.hasQueue)
        assertFalse(state.isPlaying)
        assertEquals(-1, state.index)
        assertEquals(PlaybackSpeed.NORMAL, state.speed)
    }

    @Test
    fun setting_a_queue_reports_the_start_index_without_playing() {
        engine.setQueue(tracks(5), startIndex = 2, playWhenReady = false)

        val state = engine.state.value
        assertTrue(state.hasQueue)
        assertEquals(5, state.queueSize)
        assertEquals(2, state.index)
        assertFalse(state.isPlaying)
        assertFalse(state.ended)
    }

    @Test
    fun arming_a_playing_run_reports_loading_not_playing() {
        // The reader pressed play, so the queue is *opening*, not sounding. Reporting "playing" with
        // the spinner off is what made the first second of a local verse look like a dead button —
        // and what let a tap during loading look like it had been swallowed.
        engine.setQueue(tracks(3), startIndex = 0, playWhenReady = true)

        val state = engine.state.value
        assertTrue(state.buffering)
        assertTrue(state.sounding)
    }

    @Test
    fun arming_a_local_file_run_does_not_report_buffering() {
        disk.land(FakeLocalAudio.RECITER, surah = 1, ayah = 1)

        engine.setQueue(tracks(3), startIndex = 0, playWhenReady = true)

        val state = engine.state.value
        assertEquals(AudioOrigin.DISK, state.origin)
        assertTrue(state.isPlaying)
        assertFalse(state.buffering)
    }

    @Test
    fun seeking_to_a_newly_landed_local_file_clears_buffering() {
        engine.setQueue(tracks(3), startIndex = 0, playWhenReady = true)
        assertTrue(engine.state.value.buffering)

        disk.land(FakeLocalAudio.RECITER, surah = 1, ayah = 2)
        engine.seekToIndex(1, play = true)

        val state = engine.state.value
        assertEquals(AudioOrigin.DISK, state.origin)
        assertFalse(state.buffering)
    }

    @Test
    fun start_index_is_clamped_into_the_queue() {
        engine.setQueue(tracks(3), startIndex = 99, playWhenReady = false)
        assertEquals(2, engine.state.value.index)

        engine.setQueue(tracks(3), startIndex = -4, playWhenReady = false)
        assertEquals(0, engine.state.value.index)
    }

    @Test
    fun speed_and_repeat_survive_a_cleared_queue() {
        engine.setSpeed(PlaybackSpeed.ONE_AND_HALF)
        engine.setRepeatAyah(true)
        engine.setQueue(tracks(2), startIndex = 0, playWhenReady = false)

        engine.clear()

        val state = engine.state.value
        assertFalse(state.hasQueue)
        assertEquals(-1, state.index)
        // Preferences, not queue state: clearing must not reset the reader's choice.
        assertEquals(PlaybackSpeed.ONE_AND_HALF, state.speed)
        assertTrue(state.repeatAyah)
    }

    @Test
    fun an_empty_queue_clears_instead_of_crashing() {
        engine.setQueue(tracks(2), startIndex = 0, playWhenReady = false)
        engine.setQueue(emptyList(), startIndex = 0, playWhenReady = true)
        assertFalse(engine.state.value.hasQueue)
    }

    @Test
    fun seeking_outside_the_queue_is_ignored() {
        engine.setQueue(tracks(2), startIndex = 0, playWhenReady = false)
        engine.seekToIndex(7, play = false)
        assertEquals(0, engine.state.value.index)
    }

    @Test
    fun release_is_idempotent() {
        engine.setQueue(tracks(2), startIndex = 0, playWhenReady = false)
        engine.release()
        engine.release()
        assertFalse(engine.state.value.hasQueue)
        // A released engine can be brought back: the singleton outlives the screen.
        engine.setQueue(tracks(2), startIndex = 1, playWhenReady = false)
        assertEquals(1, engine.state.value.index)
    }

    // ---- the singleton outliving its screen -------------------------------------
    //
    // `release()` frees the player, but the dock's row and the caller's queue outlive it. Every case
    // here is the dead play/pause button: a transport tap that used to build an *empty* player and
    // report nothing at all.

    @Test
    fun play_after_release_rearms_the_queue_instead_of_an_empty_player() {
        engine.setQueue(tracks(5), startIndex = 2, playWhenReady = true)
        engine.release()
        assertFalse(engine.state.value.hasQueue)

        engine.play()

        val state = engine.state.value
        assertTrue(state.hasQueue)
        assertEquals(5, state.queueSize)
        // Back on the verse it was on, not the top of the queue and not nowhere.
        assertEquals(2, state.index)
        assertTrue(state.isPlaying)
    }

    @Test
    fun a_rearmed_play_keeps_the_reader_s_speed_and_repeat() {
        engine.setSpeed(PlaybackSpeed.ONE_AND_HALF)
        engine.setRepeatAyah(true)
        engine.setQueue(tracks(3), startIndex = 1, playWhenReady = true)

        engine.release()
        engine.play()

        // `ensurePlayer` copies both from the state onto the new player, so dropping them here
        // would resume a recitation at 1× with repeat off.
        assertEquals(PlaybackSpeed.ONE_AND_HALF, engine.state.value.speed)
        assertTrue(engine.state.value.repeatAyah)
    }

    @Test
    fun a_cleared_queue_stays_cleared_after_a_release() {
        engine.setQueue(tracks(3), startIndex = 0, playWhenReady = true)
        engine.clear()
        engine.release()

        engine.play()

        // An intentional stop is not a pause: there is nothing to come back.
        assertFalse(engine.state.value.hasQueue)
        assertEquals(-1, engine.state.value.index)
    }

    @Test
    fun seeking_a_released_engine_lands_on_the_requested_verse() {
        engine.setQueue(tracks(4), startIndex = 0, playWhenReady = false)
        engine.release()

        engine.seekToIndex(3, play = true)

        val state = engine.state.value
        assertTrue(state.hasQueue)
        assertEquals(3, state.index)
        assertTrue(state.isPlaying)
    }

    @Test
    fun seeking_past_an_armed_queue_is_still_ignored_after_release() {
        engine.setQueue(tracks(2), startIndex = 0, playWhenReady = false)
        engine.release()

        engine.seekToIndex(7, play = true)

        assertFalse(engine.state.value.hasQueue)
    }
}
