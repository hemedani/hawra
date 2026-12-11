package ir.hawraa.quran

import ir.hawraa.quran.data.recitation.PlaybackState
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A brief focus duck and a real pause must not be confused — history depends on the difference. */
class PlaybackStateTest {

    @Test
    fun a_transient_focus_duck_is_not_a_sustained_pause() {
        val ducked = PlaybackState(
            isPlaying = false,
            queueSize = 1,
            ducked = true,
        )
        assertFalse(ducked.sustainedPause)
    }

    @Test
    fun buffering_is_not_a_sustained_pause() {
        val buffering = PlaybackState(
            isPlaying = false,
            buffering = true,
            queueSize = 1,
        )
        assertFalse(buffering.sustainedPause)
    }

    @Test
    fun the_end_of_a_cue_is_not_a_sustained_pause() {
        val ended = PlaybackState(
            isPlaying = false,
            queueSize = 1,
            ended = true,
        )
        assertFalse(ended.sustainedPause)
    }

    @Test
    fun an_idle_engine_with_no_queue_is_not_a_sustained_pause() {
        assertFalse(PlaybackState().sustainedPause)
    }

    @Test
    fun a_paused_queue_is_a_sustained_pause() {
        val paused = PlaybackState(isPlaying = false, queueSize = 1)
        assertTrue(paused.sustainedPause)
    }
}
