package ir.hawraa.quran.core

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.result.ActivityResultLauncher
import androidx.core.content.ContextCompat
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The one place that asks for the notification permission.
 *
 * A media foreground service is what keeps an auto preset sounding with the screen off, but its
 * lock-screen controls live in the media notification. The permission is requested on the first
 * play, not at launch. A reader who denies it still hears the recitation — only the controls are
 * missing — so asking never blocks playback.
 */
@Singleton
class NotificationPermissionBridge @Inject constructor() {
    private var launcher: ActivityResultLauncher<String>? = null
    private var context: Context? = null

    fun register(launcher: ActivityResultLauncher<String>, context: Context) {
        this.launcher = launcher
        // A singleton must never pin an Activity: the launcher is re-registered by the next one.
        this.context = context.applicationContext
    }

    fun request() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val target = context ?: return
        val pending = launcher ?: return
        val granted = ContextCompat.checkSelfPermission(
            target,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) pending.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}
