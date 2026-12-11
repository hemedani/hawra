package ir.hawraa.quran.ui.recitation

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.view.KeyEvent
import androidx.core.content.IntentCompat
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionResult
import dagger.hilt.android.AndroidEntryPoint
import ir.hawraa.quran.R
import ir.hawraa.quran.data.recitation.Media3RecitationEngine
import javax.inject.Inject

/**
 * Keeps a recitation sounding with the screen off.
 *
 * The engine remains the single owner of the ExoPlayer (its disk-first queue, fail-over chain and
 * effects are all tied to that instance); this service owns only the foreground notification and
 * the [MediaSession] the platform uses for lock-screen and headset controls. Screen-off is never a
 * stop signal: the reader screen's `ON_STOP` hook ends the reading ledger, not the audio.
 */
@UnstableApi
@AndroidEntryPoint
class RecitationPlaybackService : MediaSessionService() {

    @Inject lateinit var engine: Media3RecitationEngine
    @Inject lateinit var transport: RecitationTransport

    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        // startForegroundService gives five seconds to post a notification. Resolving the first
        // ayah can take longer, so promote immediately with a placeholder on the very channel and
        // id Media3 uses; its media notification replaces this one in place.
        startForeground(NOTIFICATION_ID, buildPlaceholderNotification())
        mediaSession = MediaSession.Builder(this, engine.activePlayer())
            .setCallback(TransportCallback())
            .build()
            .also { addSession(it) }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onDestroy() {
        mediaSession?.release()
        mediaSession = null
        // Deliberately no engine.release() here: stopService() is asynchronous, and a reader who
        // reopened the mushaf could already have armed the singleton's player when onDestroy runs.
        // Releasing then would silence the new sitting. The engine keeps its player for the
        // process lifetime; its armed queue already survives a release by design.
        super.onDestroy()
    }

    /**
     * Platform transport goes through the shared [transport], never straight to the player: a
     * preset's spoken and gap cues have no ExoPlayer audio, and a lock-screen pause must take the
     * same sitting-teardown path as a tap on the dock.
     */
    @Suppress("DEPRECATION")
    private inner class TransportCallback : MediaSession.Callback {
        @Deprecated("Media3 1.11 deprecates the override, not the hook; transport still needs it.")
        override fun onPlayerCommandRequest(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            playerCommand: Int,
        ): Int = when (playerCommand) {
            Player.COMMAND_PLAY_PAUSE -> {
                transport.toggle()
                SessionResult.RESULT_SUCCESS
            }
            Player.COMMAND_SEEK_TO_NEXT -> {
                transport.next()
                SessionResult.RESULT_SUCCESS
            }
            Player.COMMAND_SEEK_TO_PREVIOUS -> {
                transport.previous()
                SessionResult.RESULT_SUCCESS
            }
            else -> super.onPlayerCommandRequest(session, controller, playerCommand)
        }

        override fun onMediaButtonEvent(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            intent: Intent,
        ): Boolean {
            val event = IntentCompat.getParcelableExtra(
                intent, Intent.EXTRA_KEY_EVENT, KeyEvent::class.java,
            ) ?: return false
            if (event.action != KeyEvent.ACTION_DOWN) return false
            return when (event.keyCode) {
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                    transport.toggle()
                    true
                }
                KeyEvent.KEYCODE_MEDIA_NEXT -> {
                    transport.next()
                    true
                }
                KeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
                    transport.previous()
                    true
                }
                else -> false
            }
        }
    }

    private fun buildPlaceholderNotification(): android.app.Notification {
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.app_name),
                    NotificationManager.IMPORTANCE_LOW,
                ).apply { setShowBadge(false) },
            )
        }
        val launch: PendingIntent? = packageManager.getLaunchIntentForPackage(packageName)?.let {
            PendingIntent.getActivity(this, 0, it, PendingIntent.FLAG_IMMUTABLE)
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(androidx.media3.session.R.drawable.media3_notification_small_icon)
            .setContentTitle(getString(R.string.app_name))
            .setContentIntent(launch)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = DefaultMediaNotificationProvider.DEFAULT_CHANNEL_ID
        private const val NOTIFICATION_ID = DefaultMediaNotificationProvider.DEFAULT_NOTIFICATION_ID

        fun start(context: Context) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, RecitationPlaybackService::class.java),
            )
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, RecitationPlaybackService::class.java))
        }
    }
}
