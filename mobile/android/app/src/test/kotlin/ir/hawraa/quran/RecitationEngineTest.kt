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
import ir.hawraa.quran.domain.recitation.PlaybackSpeed
import ir.hawraa.quran.domain.recitation.RecitationTrack
import java.io.File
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

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        cacheDir = File(context.cacheDir, "recitation-test").apply { mkdirs() }
        cache = SimpleCache(
            cacheDir,
            LeastRecentlyUsedCacheEvictor(8L * 1024 * 1024),
            StandaloneDatabaseProvider(context),
        )
        engine = Media3RecitationEngine(context, cache, NoOpPlaybackEffects)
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
        )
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
