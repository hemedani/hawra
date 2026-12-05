package ir.hawraa.quran.domain

/** User's theme preference. Persisted via DataStore; SYSTEM follows the device. */
enum class ThemeMode {
    LIGHT,
    DARK,
    SYSTEM,
    ;

    companion object {
        /** The install default: the reading surface is dark until the reader chooses otherwise. */
        val DEFAULT = DARK

        fun fromKey(key: String?): ThemeMode = when (key) {
            "light" -> LIGHT
            "dark" -> DARK
            "system" -> SYSTEM
            else -> DEFAULT
        }
    }

    val key: String
        get() = when (this) {
            LIGHT -> "light"
            DARK -> "dark"
            SYSTEM -> "system"
        }
}