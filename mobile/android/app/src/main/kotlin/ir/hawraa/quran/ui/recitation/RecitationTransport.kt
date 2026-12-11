package ir.hawraa.quran.ui.recitation

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import ir.hawraa.quran.core.NotificationPermissionBridge
import ir.hawraa.quran.data.preset.PresetPlayer
import ir.hawraa.quran.data.recitation.RecitationEngine
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The transport shared by the in-app dock and the platform's media controls.
 *
 * The service asks for the notification permission on first play and lives only while audio is
 * meant to be heard. Commands go through [PresetPlayer] when a preset is loaded, because its cues
 * alternate audio with speech and a raw player command would act on a stale queue and skip the
 * sitting teardown that a real pause must file.
 */
@Singleton
class RecitationTransport @Inject constructor(
    @ApplicationContext private val context: Context,
    private val presetPlayer: PresetPlayer,
    private val engine: RecitationEngine,
    private val notificationPermission: NotificationPermissionBridge,
) {
    fun start() {
        notificationPermission.request()
        RecitationPlaybackService.start(context)
    }

    fun stop() {
        RecitationPlaybackService.stop(context)
    }

    fun toggle() {
        val preset = presetPlayer.state.value
        if (preset.active && !preset.finished) {
            presetPlayer.toggle()
            return
        }
        val playback = engine.state.value
        if (!playback.hasQueue) return
        if (playback.isPlaying) engine.pause() else engine.play()
    }

    fun next() {
        val preset = presetPlayer.state.value
        if (preset.active && !preset.finished) {
            presetPlayer.next()
            return
        }
        val playback = engine.state.value
        val target = playback.index + 1
        if (target in 0 until playback.queueSize) engine.seekToIndex(target)
    }

    fun previous() {
        val preset = presetPlayer.state.value
        if (preset.active && !preset.finished) {
            presetPlayer.previous()
            return
        }
        val playback = engine.state.value
        val target = playback.index - 1
        if (target in 0 until playback.queueSize) engine.seekToIndex(target)
    }
}
