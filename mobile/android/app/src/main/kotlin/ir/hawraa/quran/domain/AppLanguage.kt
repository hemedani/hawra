package ir.hawraa.quran.domain

/**
 * The language the UI is shown in. [SYSTEM] follows the device; the explicit values override it so
 * a reader can keep the mushaf in Persian on an English phone (or the other way round) without
 * changing the device language.
 *
 * Persian is the default: this is a Persian-language mushaf app first. Arabic is a first-class
 * choice because the guide and the scripture are Arabic; its UI copy can be completed without
 * changing the locale plumbing again.
 */
enum class AppLanguage(val key: String, val tag: String?) {
    SYSTEM("system", null),
    PERSIAN("fa", "fa"),
    ENGLISH("en", "en"),
    ARABIC("ar", "ar"),
    ;

    /** Layout direction that follows from the choice, or null when the system decides. */
    val isRtl: Boolean? get() = when (this) {
        SYSTEM -> null
        PERSIAN, ARABIC -> true
        ENGLISH -> false
    }

    companion object {
        /** Persian is the install default; [SYSTEM] stays selectable but is not the initial value. */
        val DEFAULT = PERSIAN

        fun fromKey(key: String?): AppLanguage =
            entries.firstOrNull { it.key == key } ?: DEFAULT
    }
}
