package ir.hawraa.quran.core

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** Something the reader should be told about the audio, in the UI's own words. */
enum class AudioNotice {
    /**
     * A verse or a spoken layer could not be kept on the device — no network, or a source that
     * refused the bytes. Playback still happens (it streams), so this is information, not an error:
     * it says the *next* listen will not be instant.
     */
    AUDIO_NOT_SAVED,
}

/**
 * One-way messages from the audio layer to the screen that is showing it.
 *
 * The download path is fire-and-forget by design: it runs on the application scope and outlives the
 * tap that started it, so it cannot return a value to a composable. It can, however, say what
 * happened — and "this verse was not saved" is exactly the kind of thing the reader should hear
 * once, in passing, rather than discover later by playing it offline.
 *
 * Deliberately a [SharedFlow], not state: a notice is an event. Recomposition, rotation or returning
 * to the screen must not replay a message about something that happened ten minutes ago, which is
 * what a field in the UI state would do.
 */
@Singleton
class AudioNotices @Inject constructor() {

    /**
     * `extraBufferCapacity` so [post] never suspends: it is called from a coroutine that is
     * finishing a download, and blocking there to deliver a message would be backwards.
     */
    private val _messages = MutableSharedFlow<AudioNotice>(extraBufferCapacity = 4)

    val messages: SharedFlow<AudioNotice> = _messages.asSharedFlow()

    fun post(notice: AudioNotice) {
        _messages.tryEmit(notice)
    }
}
