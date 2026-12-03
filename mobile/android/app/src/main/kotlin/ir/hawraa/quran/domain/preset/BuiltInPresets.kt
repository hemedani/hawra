package ir.hawraa.quran.domain.preset

import ir.hawraa.quran.domain.quran.TranslationKeys

/**
 * The two presets the app ships with (plan 10).
 *
 * A preset is a **page layout** (plan 03 D36) *and* a play recipe, so these two are the whole
 * "one translation vs two translations" story: [single] arranges verse → Ansarian, [dual] arranges
 * verse → Ansarian → Maleki. The reader opens on [DEFAULT_LAYOUT_CLIENT_ID] (the dual) until it
 * chooses otherwise.
 *
 * They are **ordinary presets** with fixed [Preset.clientId]s. The fixed id buys two things and
 * nothing else: [PresetRepository-style seeding stays idempotent (a re-seed finds the row instead of
 * duplicating it), and the "default active layout" pointer is the same string on every device, so it
 * can be referenced before the row has synced in. The reader can rename, edit, re-default or delete
 * them like any preset — `ensureBuiltins` only fills a *missing* row, never overwrites one.
 *
 * Pure Kotlin. Names are user data (they travel to the server verbatim), written in Persian because
 * that is the app's default locale; nothing here depends on the platform.
 */
object BuiltInPresets {
    const val SINGLE_CLIENT_ID = "builtin.single"
    const val DUAL_CLIENT_ID = "builtin.dual"

    /** The layout a fresh reader gets: both translations (plan 10 MD3). */
    const val DEFAULT_LAYOUT_CLIENT_ID = DUAL_CLIENT_ID

    /** The name the reader's layout sheet shows for the *bare* arrangement (verse + first layer). */
    const val PLAIN_LAYOUT = "default"

    val single: Preset
        get() = Preset(
            clientId = SINGLE_CLIENT_ID,
            name = "تک‌ترجمه (انصاریان)",
            description = "آیه، سپس ترجمهٔ انصاریان.",
            steps = listOf(
                PresetStep.ayah(),
                PresetStep.translation(TranslationKeys.ANSARIAN),
            ),
            isDefault = false,
        )

    val dual: Preset
        get() = Preset(
            clientId = DUAL_CLIENT_ID,
            name = "دون‌ترجمه (انصاریان + ملکی)",
            description = "آیه، سپس ترجمهٔ انصاریان و ترجمهٔ خواندنی ملکی.",
            steps = listOf(
                PresetStep.ayah(),
                PresetStep.translation(TranslationKeys.ANSARIAN),
                PresetStep.translation(TranslationKeys.MALEKI),
            ),
            isDefault = true,
        )

    /** Seed order: the dual first so an "isDefault only if none" rule leaves it the default. */
    val all: List<Preset> get() = listOf(dual, single)
}
