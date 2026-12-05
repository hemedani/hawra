package ir.hawraa.quran.domain.download

import ir.hawraa.quran.domain.media.MediaContentType

/**
 * "Put this verse's spoken translation/tafsir on disk before I play it."
 *
 * The guya sibling of [VerseAudioProvisioner]: a preset's translation or tafsir step asks for one
 * verse of narration to be provisioned and suspends until it is on disk, so the second listen of a
 * spoken layer is local instead of a fresh stream from the server.
 *
 * It is an interface rather than a direct download call so [ir.hawraa.quran.data.preset.PresetPlayer]
 * stays unit-testable (a fake answers with a path, or `null` to mean "stream it") and so the whole
 * "prefer disk, else fetch and wait, else fall back to streaming" policy lives in one production class.
 *
 * Pure Kotlin: the contract speaks in content identity and coordinates, never in URLs or files.
 */
fun interface MediaAudioProvisioner {
    /**
     * Ensures `surah:ayah` of the spoken edition that narrates [textKey] (or the pinned [editionKey])
     * is on disk and returns its absolute path, or `null` when it cannot be provided (no verified
     * ayah-granular edition, offline, or the fetch did not land in time). `null` is not an error —
     * the caller streams, or speaks the text with TTS.
     */
    suspend fun provision(
        contentType: MediaContentType,
        textKey: String?,
        editionKey: String?,
        surah: Int,
        ayah: Int,
    ): String?
}
