package ir.hawraa.quran.domain.media

/**
 * "Is there spoken audio for this verse's translation/tafsir, and where do I play it from?"
 *
 * The seam that lets a preset's `translation`/`tafsir` step play **real guya audio** (ترجمه‌گویا /
 * تفسیرگویا) downloaded or streamed verse by verse, instead of always falling back to on-device TTS.
 * It is an interface so the preset player stays unit-testable (a fake answers a chain, or an empty list
 * to mean "no audio — use TTS") and so the whole "find a verified edition → disk first → our server →
 * upstream archives → give up to TTS" policy lives in one production class.
 *
 * Pure Kotlin: the contract speaks in keys and coordinates, never in URLs it builds itself.
 */
fun interface GuyaAudioSource {
    /**
     * Every place this verse's guya audio can be played from, **in the order to try them**.
     *
     * Index 0 is what the player is handed first; the rest are what it falls through to when a load
     * fails (plan 06). A `file://` entry leads whenever the verse is already on disk, because a kept
     * recording needs no network and no fallback.
     *
     * An **empty list is a normal outcome, not an error**: a media edition may be unverified, the
     * edition for [textKey] may not exist, or this verse may have no narration at all. The caller then
     * speaks the bundled text with TTS — a verse must be heard, never skipped.
     *
     * [editionKey] pins a specific media edition (plan 03 D37 — "which specific audio version should be
     * played"); null or unusable falls back to the verified edition for [textKey].
     */
    suspend fun resolveOrigins(
        contentType: MediaContentType,
        textKey: String?,
        surah: Int,
        ayah: Int,
        editionKey: String?,
    ): List<String>
}
