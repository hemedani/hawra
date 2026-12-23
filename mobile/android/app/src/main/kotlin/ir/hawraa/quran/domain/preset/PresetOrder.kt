package ir.hawraa.quran.domain.preset

/**
 * The one display order every preset list uses (owner request, 2026-12-23): **the reader's own
 * presets first, then the shipped built-ins** (`خودکار` and `دستی`).
 *
 * Inside each group the existing rule is kept: the default preset leads, then the most recently
 * updated. That means a preset the reader created always appears before the built-ins — in the
 * presets page, in Settings' recent list, on Home's pattern cards, and in every picker the reader
 * meets while reading (the selection box, the layout sheet, the player and the dock chooser),
 * because they all read the one ordered list from `PresetRepository`.
 *
 * Pure Kotlin and stable: the sort is total over the fields the app already orders by, so the
 * lists never reshuffle on an unchanged set.
 */
object PresetOrder {

    fun userFirst(presets: List<Preset>): List<Preset> =
        presets.sortedWith(
            compareBy<Preset> { BuiltInPresets.isBuiltIn(it.clientId) }
                .thenByDescending { it.isDefault }
                .thenByDescending { it.updatedAtMs },
        )
}
