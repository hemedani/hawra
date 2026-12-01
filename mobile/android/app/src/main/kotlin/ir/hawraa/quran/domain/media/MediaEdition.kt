package ir.hawraa.quran.domain.media

import ir.hawraa.quran.domain.download.EditionGranularity

/**
 * What kind of verse-tied media a `mediaEdition` is — the mobile mirror of the backend enum
 * (`back/models/mediaEdition.ts`). `RECITATION` is accepted for future folding, but tilāwa still
 * comes from the reciter catalogue; this type is how a preset's translation/tafsir step finds the
 * **spoken audio** (ترجمه‌گویا / تفسیرگویا) that narrates it.
 */
enum class MediaContentType(val wire: String) {
    RECITATION("recitation"),
    TRANSLATION("translation"),
    TAFSIR("tafsir"),
    VIDEO("video"),
    IMAGE("image"),
    ;

    companion object {
        fun fromWire(value: String?): MediaContentType? =
            entries.firstOrNull { it.wire == value }
    }
}

/**
 * One server-declared media edition, resolved from `mediaEdition/gets`.
 *
 * The client keeps no URL arithmetic of its own beyond turning one of the edition's templates into a
 * concrete verse URL — the server owns which edition is per-ayah and how its files are named, the
 * same contract as recitation. A blank/`unverified` edition is never offered.
 *
 * Two templates, because they answer different questions:
 * - [urlTemplate] is the upstream origin the backend mirrors *from*;
 * - [mirrorTemplate] is this project's own server (`/uploads/recitation/…`), and is what the player
 *   should reach for when the deployment has run `deno task bootstrap`.
 *
 * Preferring the mirror is what makes "all audio comes from our backend" true for spoken translations
 * as well as for recitation; falling back when it is absent is what keeps a server that has not been
 * bootstrapped yet playable.
 */
data class MediaEdition(
    val key: String,
    val contentType: MediaContentType,
    val labelFa: String,
    val labelEn: String,
    val granularity: EditionGranularity,
    val urlTemplate: String,
    /** The same edition served by the backend's own mirror; null when there is none. */
    val mirrorTemplate: String? = null,
    /**
     * Further archives that publish this narration, in the order to try them (plan 06).
     *
     * Empty for the many editions that exist on exactly one archive — an honest short chain beats a
     * 404 ladder. Only Makarem currently has a partner, because only it is narrated on both.
     */
    val fallbackTemplates: List<String> = emptyList(),
    val fileExtension: String,
    val language: String?,
    /** The text this media narrates/illustrates, e.g. `fa.ansarian` — matched against a step's key. */
    val textKey: String?,
    val narrator: String?,
    val availability: String,
    val isDefault: Boolean,
    /** Encoded bitrate, for the picker's "≈ 64 kbps" line; older servers omit it, so default 64. */
    val bitrateKbps: Int = 64,
) {
    val isVerified: Boolean get() = availability == VERIFIED

    fun displayLabel(persian: Boolean): String =
        if (persian) labelFa.ifBlank { labelEn } else labelEn.ifBlank { labelFa }

    companion object {
        const val VERIFIED = "verified"
    }
}
