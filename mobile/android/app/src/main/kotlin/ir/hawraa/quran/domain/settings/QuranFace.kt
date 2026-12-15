package ir.hawraa.quran.domain.settings

/**
 * The bundled mushaf typefaces.
 *
 * Every face is drawn as **three derived ink layers** (letters, marks, waqf), not as shipped, so
 * faces that forbid modification (KFGQPC's Uthmanic Hafs) cannot be bundled. Most are SIL OFL 1.1.
 * Vazeh is the deliberate exception the owner asked for: it is proprietary, and its copyright
 * notice ships in `assets/licenses/Vazeh-NOTICE.txt` — do not assume the OFL covers it.
 *
 * The key is what DataStore stores; renaming an entry must keep its key. The **declaration order is
 * the Settings face-gallery order** (`QuranFace.entries`), so [VAZEH] leads: the owner set واضح as the
 * default face and wants it offered first.
 */
enum class QuranFace(val key: String) {
    /** واضح — Ketab Mobien's clear Naskh, with its OpenType features left on. The install default. */
    VAZEH("vazeh"),

    /** واضح ۲ — the same face with `jalt`/`dlig`/`kern` off, exactly as Ketab Mobien sets it. */
    VAZEH2("vazeh2"),

    /** Scheherazade New — a classic Naskh, the reader's former default. */
    SCHEHERAZADE("scheherazade"),

    /** Noto Naskh Arabic — the most legible of the four at small sizes. */
    NOTO("noto"),

    /** Lateef — tall, open Naskh; the Indo-Pakistani reading habit. */
    LATEEF("lateef"),

    /** Harmattan — wide, airy Naskh with generous counters. */
    HARMATTAN("harmattan"),
    ;

    companion object {
        /** The install default: واضح, the face the owner reads the mushaf in. */
        val DEFAULT = VAZEH

        fun fromKey(key: String?): QuranFace = entries.firstOrNull { it.key == key } ?: DEFAULT
    }
}
