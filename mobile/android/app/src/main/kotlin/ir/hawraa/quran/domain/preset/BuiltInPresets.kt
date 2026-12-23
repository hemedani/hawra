package ir.hawraa.quran.domain.preset

import ir.hawraa.quran.domain.quran.TranslationKeys

/**
 * The presets the app ships with (plan 10, narrowed to the owner's fresh-install pair).
 *
 * A preset is a **page layout** (plan 03 D36), a **voice** and — for automatic mode — a play recipe,
 * so the shipped set is the whole "how the Quran sounds on this app" story, in Persian:
 *
 *  - [automatic] — automatic: Shakernejad recites, then Maleki, then Ansarian; the page shows both
 *    translations in that order. This is [DEFAULT_LAYOUT_CLIENT_ID], so a fresh reader opens on it.
 *  - [manual] — manual: the same Shakernejad voice, with the full flow Shakernejad recitation,
 *    Ansarian then Maleki; the page arranges Ansarian then Maleki and nothing plays by itself —
 *    the reader recites and marks how far they got (D111/D124).
 *
 * Both modes carry the same components on purpose (D124): the automatic preset's `steps` are its
 * recipe *and* its arrangement, the manual preset's `steps` carry its voice step and arrangement
 * (the arrangement is the text steps alone; nothing plays them in manual mode). The manual preset
 * also pins Shakernejad through its `reciterKey`, which becomes the reader's standing voice when
 * the session opens.
 *
 * They are **ordinary presets** with fixed [Preset.clientId]s. The fixed id buys two things and
 * nothing else: seeding stays idempotent (a re-seed finds the row instead of duplicating it), and the
 * "default active layout" pointer is the same string on every device, so it can be referenced before
 * the row has synced in. The reader can rename, edit, re-default or delete them like any preset —
 * `ensureBuiltins` only fills a *missing* row, never overwrites one.
 *
 * Pure Kotlin. Names are user data (they travel to the server verbatim), written in Persian because
 * that is the app's default locale; nothing here depends on the platform.
 */
object BuiltInPresets {
    const val DUAL_CLIENT_ID = "builtin.dual"
    const val MANUAL_CLIENT_ID = "builtin.manual"

    /** The layout a fresh reader gets: the automatic Shakernejad pattern. */
    const val DEFAULT_LAYOUT_CLIENT_ID = DUAL_CLIENT_ID

    /**
     * The voice the shipped presets pin — the same key the bundled catalogue names as
     * `defaultReciter`, so "the app's default reciter" and "what the default presets use" cannot
     * drift apart. He is published **verse by verse**, so pinning him is honoured rather than
     * degraded (see `presetVoice`).
     */
    const val DEFAULT_RECITER_KEY = "shakernejad"

    /** The default: Shakernejad recites, then Maleki and Ansarian; the page carries both. */
    val automatic: Preset
        get() = Preset(
            clientId = DUAL_CLIENT_ID,
            name = "خودکار",
            description = "ترتیل شاکرنژاد، سپس ترجمهٔ ملکی، سپس ترجمهٔ انصاریان.",
            mode = PresetMode.AUTOMATIC,
            steps = listOf(
                PresetStep.ayah(reciterKey = DEFAULT_RECITER_KEY),
                PresetStep.translation(TranslationKeys.MALEKI),
                PresetStep.translation(TranslationKeys.ANSARIAN),
            ),
            reciterKey = DEFAULT_RECITER_KEY,
            isDefault = true,
        )

    /**
     * The same voice, recited by the reader. Its steps carry the full flow — Shakernejad
     * recitation, then Ansarian, then Maleki — while its arrangement (the text steps) is what
     * the page shows. Nothing plays the steps in manual mode (D124) — the app only supplies the
     * reference voice and the position to mark.
     */
    val manual: Preset
        get() = Preset(
            clientId = MANUAL_CLIENT_ID,
            name = "دستی",
            description = "خودت می‌خوانی؛ ترتیل شاکرنژاد، سپس ترجمهٔ انصاریان، سپس ترجمهٔ ملکی.",
            mode = PresetMode.MANUAL,
            steps = listOf(
                PresetStep.ayah(reciterKey = DEFAULT_RECITER_KEY),
                PresetStep.translation(TranslationKeys.ANSARIAN),
                PresetStep.translation(TranslationKeys.MALEKI),
            ),
            reciterKey = DEFAULT_RECITER_KEY,
            isDefault = false,
        )

    /** Seed order: the default first, so an "isDefault only if none" rule leaves it the default. */
    val all: List<Preset> get() = listOf(automatic, manual)

    /**
     * Whether [clientId] names one of the shipped presets rather than one the reader created.
     *
     * The reader may rename or edit a built-in, but its fixed id is what tells the two groups
     * apart for display ordering: every preset list shows the reader's own presets first, then
     * these two ([PresetOrder]).
     */
    fun isBuiltIn(clientId: String): Boolean =
        clientId == DUAL_CLIENT_ID || clientId == MANUAL_CLIENT_ID
}
