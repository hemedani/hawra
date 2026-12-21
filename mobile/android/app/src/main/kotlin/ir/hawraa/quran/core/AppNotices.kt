package ir.hawraa.quran.core

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** A short, shell-wide message about the account or the connection, shown as a top toast. */
enum class AppNoticeKind {
    /** The server refused the cached credential; the reader has to sign in again. */
    SESSION_EXPIRED,

    /** The request never reached a server answer (offline, blocked cleartext, DNS, timeout). */
    SERVER_UNAVAILABLE,
}

/** One notice, with an optional action the banner offers as a button. */
data class AppNotice(
    val kind: AppNoticeKind,
    val action: (suspend () -> Unit)? = null,
)

/**
 * One-way messages from the auth/sync layer to the shell, which owns the toast host.
 *
 * A [SharedFlow] on purpose: a notice is an event, not state. Rotation or returning to a screen
 * must not replay "session expired" from ten minutes ago. `extraBufferCapacity` keeps [post] from
 * suspending when it is called from a finishing login or launch-check coroutine.
 */
@Singleton
class AppNotices @Inject constructor() {
    private val _messages = MutableSharedFlow<AppNotice>(extraBufferCapacity = 4)
    val messages: SharedFlow<AppNotice> = _messages.asSharedFlow()

    fun post(kind: AppNoticeKind, action: (suspend () -> Unit)? = null) {
        _messages.tryEmit(AppNotice(kind, action))
    }
}
