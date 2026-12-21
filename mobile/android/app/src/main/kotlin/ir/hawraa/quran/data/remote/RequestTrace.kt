package ir.hawraa.quran.data.remote

import android.util.Log
import ir.hawraa.quran.BuildConfig
import kotlinx.serialization.json.Json

/**
 * The single JSON configuration used to encode Lesan requests. `explicitNulls = false` keeps
 * `details.get` out of the body when it is absent — the server validates `get` as an object and
 * rejects an explicit null.
 */
internal val LesanJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    encodeDefaults = true
}

private val SECRET_PATTERN =
    Regex("""("(?:token|password|email)"\s*:\s*)"(?:[^"\\]|\\.)*"""", RegexOption.IGNORE_CASE)

/**
 * Masks the credential fields of a serialized Lesan body, then bounds the result.
 *
 * Redaction runs over the whole body before truncation so a secret cannot survive by landing at the
 * cut. The keys are the ones this app can send: `token` if it ever travelled in `set`, and
 * `password` / `email` from the account acts.
 */
internal fun redactBody(body: String, maxChars: Int = RequestTrace.MAX_CHARS): String {
    val masked = SECRET_PATTERN.replace(body) { "${it.groupValues[1]}\"***\"" }
    if (masked.length <= maxChars) return masked
    return masked.take(maxChars) + "…[truncated ${masked.length - maxChars}]"
}

/**
 * Debug-only record of the exact body a failed Lesan call sent.
 *
 * A malformed body fails inside the framework's JSON parser before any act or validator sees it,
 * and the server logs only the `SyntaxError` — no caller, no body. Logging the outgoing body on
 * the client's failing call is the other end of that trace: one `adb logcat -s HawraaWire` line
 * names the model, act, size and redacted prefix. Release builds compile the call away.
 */
object RequestTrace {

    const val MAX_CHARS = 512
    private const val TAG = "HawraaWire"

    fun failedCall(baseUrl: String, body: String, reason: String?) {
        if (BuildConfig.DEBUG) {
            Log.i(
                TAG,
                "POST $baseUrl model/act in body bytes=${body.length} reason=$reason body=${redactBody(body)}",
            )
        }
    }
}
