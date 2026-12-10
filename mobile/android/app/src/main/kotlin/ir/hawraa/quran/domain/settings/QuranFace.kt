package ir.hawraa.quran.domain.settings

/**
 * The bundled mushaf typefaces.
 *
 * Every face is SIL OFL 1.1, because the reader does not draw a face as shipped: it draws
 * **two derived ink layers** of it (letters and marks), which is a modification. KFGQPC's
 * Uthmanic Hafs — the face the owner's reference app uses — forbids modification outright, so
 * it is deliberately absent (`tools/build-quran-fonts.py`).
 *
 * The key is what DataStore stores; renaming an entry must keep its key.
 */
enum class QuranFace(val key: String) {
    /** Scheherazade New — a classic Naskh, the reader's long-standing default. */
    SCHEHERAZADE("scheherazade"),

    /** Noto Naskh Arabic — the most legible of the four at small sizes. */
    NOTO("noto"),

    /** Lateef — tall, open Naskh; the Indo-Pakistani reading habit. */
    LATEEF("lateef"),

    /** Harmattan — wide, airy Naskh with generous counters. */
    HARMATTAN("harmattan"),
    ;

    companion object {
        val DEFAULT = SCHEHERAZADE

        fun fromKey(key: String?): QuranFace = entries.firstOrNull { it.key == key } ?: DEFAULT
    }
}
