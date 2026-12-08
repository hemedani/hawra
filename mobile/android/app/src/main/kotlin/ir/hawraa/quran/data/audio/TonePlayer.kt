package ir.hawraa.quran.data.audio

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import ir.hawraa.quran.domain.audio.buildToneWav
import ir.hawraa.quran.domain.audio.toneAmplitude
import ir.hawraa.quran.domain.audio.toneAssetName
import ir.hawraa.quran.domain.audio.toneFileName
import java.io.File

/**
 * The second, looping player that keeps the output stream from ever reaching digital
 * silence (the Bluetooth keep-alive). It is separate from the track player on purpose:
 * it must loop independently, never take audio focus, never be shaped by the enhancer,
 * and — unlike the recitation — never stop when the recitation pauses, buffers or is
 * cleared. Its only stop is an explicit one: level zero, a stop command, or teardown.
 */
class TonePlayer(private val context: Context) {
    private val appContext = context.applicationContext
    private var player: ExoPlayer? = null
    private var currentTone: String? = null

    fun apply(toneId: String, level: Int) {
        if (level <= 0) {
            player?.pause()
            return
        }
        val item = mediaItem(toneId) ?: return
        val p = ensurePlayer() ?: return
        if (toneId != currentTone) {
            p.setMediaItem(item)
            p.prepare()
            currentTone = toneId
        }
        p.volume = toneAmplitude(level)
        if (!p.isPlaying) p.play()
    }

    /** The reader stopped playing: the bed stops with them, not a moment sooner. */
    fun stop() {
        player?.pause()
    }

    fun release() {
        player?.release()
        player = null
        currentTone = null
    }

    private fun ensurePlayer(): ExoPlayer? = try {
        player ?: ExoPlayer.Builder(appContext).build().apply {
            repeatMode = Player.REPEAT_MODE_ONE
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus= */ false,
            )
            volume = 0f
        }.also { player = it }
    } catch (_: Throwable) {
        null
    }

    private fun mediaItem(toneId: String): MediaItem? {
        // Recordings are already in the APK: one local URI, no network, no cache copy, no
        // decode on the main thread. Only the generated room bed is written to cache.
        toneAssetName(toneId)?.let { return MediaItem.fromUri("asset:///$it") }
        val file = File(appContext.cacheDir, toneFileName(toneId))
        return try {
            if (!file.exists() || file.length() == 0L) file.writeBytes(buildToneWav(toneId))
            MediaItem.fromUri(file.toURI().toString())
        } catch (_: Throwable) {
            null
        }
    }
}
