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

    /**
     * The recitation run is sounding (playing or loading). A short false between two cues is
     * tolerated, so switching verses never cuts the ambient bed.
     */
    fun setAmbientActive(active: Boolean)

    /** A spoken translation is inside the same run: keep the bed even though the engine is quiet. */
    fun setAmbientHeld(held: Boolean)
}

/** For tests and other owners that have no audio treatments to drive. */
object NoOpPlaybackEffects : PlaybackEffects {
    override fun bind(player: ExoPlayer, sessionId: Int) = Unit
    override fun unbind() = Unit
    override fun syncPlayback(playing: Boolean) = Unit
    override fun releaseTransport() = Unit
    override fun setAmbientActive(active: Boolean) = Unit
    override fun setAmbientHeld(held: Boolean) = Unit
}
