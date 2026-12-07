package ir.hawraa.quran.domain.download

/**
 * "Put this verse's audio on disk, and tell me if it is there soon enough to play from it."
 *
 * The seam that makes playback **download-then-play, verse by verse**: the caller asks for one
 * verse and may wait [provision]'s budget for it, so a verse the reader has never cached still
 * plays from a file — one ayah at a time, as the run reaches it.
 *
 * ## Why the wait is a parameter and not a constant
 *
 * Waiting is the difference between "the second listen is instant" and "the first listen is
 * silence". Both are real, and which one matters depends on who is asking:
 *
 *  - **The verse a run starts on** is the one the reader is staring at, so it is worth a short
 *    wait: if the file lands inside that window they hear it from disk, exactly as promised.
 *  - **The verses ahead of it** are not being listened to yet, so they get no wait at all — the
 *    request is written and the worker fetches it while the current verse sounds.
 *
 * A provisioner that always waited (the old shape) made every uncached verse cost the same seconds
 * whether anybody was waiting for it or not, and those seconds are the "long loading delay".
 *
 * It is an interface rather than a direct [ir.hawraa.quran.data.download.DownloadManager] call so
 * the player stays unit-testable (a fake answers with a path, or `null` to mean "stream it") and so
 * the whole "prefer disk, else fetch and wait, else fall back to streaming" policy lives in exactly
 * one production class.
 *
 * Pure Kotlin: the contract speaks in keys, coordinates and milliseconds, never in URLs or files.
 */
fun interface VerseAudioProvisioner {

    /**
     * Ensures `surah:ayah` for [reciterKey]/[style] is on disk and returns its absolute path, or
     * `null` when it cannot be provided (no downloadable edition, a non-per-ayah edition, offline,
     * or the fetch did not land within [budgetMs]). `null` is not an error — the caller streams.
     *
     * **A `null` answer never cancels the download.** The request is written to the queue on the
     * application scope, so a caller that ran out of patience still gets the file for the next
     * play: [budgetMs] bounds the *wait*, never the work.
     *
     * `budgetMs = 0` is the background form of the call: queue it, answer immediately.
     *
     * There is no default because the wait is a decision, not a detail: a caller that has somebody
     * listening passes [DEFAULT_BUDGET_MS], and a caller filling the queue ahead of playback passes
     * `0`. A default would let a new call site inherit seconds of silence without ever saying so.
     */
    suspend fun provision(
        reciterKey: String,
        style: String,
        surah: Int,
        ayah: Int,
        budgetMs: Long,
    ): String?

    companion object {
        /**
         * Long enough for one short verse over a working link — a verse is ~200 KB and the mirror
         * answers in tens of milliseconds — and short enough that a dead origin degrades to
         * streaming instead of looking like a frozen player.
         */
        const val DEFAULT_BUDGET_MS = 1_500L
    }
}
