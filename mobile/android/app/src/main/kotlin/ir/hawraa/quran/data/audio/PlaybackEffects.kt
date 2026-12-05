package ir.hawraa.quran.data.audio

import androidx.media3.exoplayer.ExoPlayer

/**
 * What the recitation engine needs from the audio treatments: bind to the player's
 * session, follow the transport, and let go on teardown.
 *
 * An interface so the engine (and its JVM test) need not construct the Android audio
 * stack just to play a queue.
 */
interface PlaybackEffects {
    fun bind(player: ExoPlayer, sessionId: Int)
    fun unbind()
    fun syncPlayback(playing: Boolean)
    fun releaseTransport()
}
