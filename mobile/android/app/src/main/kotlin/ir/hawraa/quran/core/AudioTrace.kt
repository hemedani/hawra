package ir.hawraa.quran.core

import android.util.Log
import ir.hawraa.quran.BuildConfig

/**
 * One line per audio decision, in debug builds only.
 *
 * The playback path makes four choices per verse — disk or network, which origin, did the load
 * fail, did a download land — and every one of them is invisible from the outside. When the reader
 * reports "it does not play", the honest question is *which* of the four went wrong, and guessing at
 * it from the code costs a build and a round trip per guess. `adb logcat -s HawraaAudio` answers it.
 *
 * Release builds compile the calls away: `BuildConfig.DEBUG` is a constant, so the body is a no-op
 * and R8 strips it. Nothing here is a substitute for the state the UI already publishes — it exists
 * only to explain *why* that state is what it is.
 */
object AudioTrace {

    private const val TAG = "HawraaAudio"

    /** A decision, with whatever coordinates make it identifiable. */
    fun event(message: String) {
        if (BuildConfig.DEBUG) Log.i(TAG, message)
    }

    /** A decision that went wrong: the reason matters more than the coordinates. */
    fun problem(message: String) {
        if (BuildConfig.DEBUG) Log.w(TAG, message)
    }
}
