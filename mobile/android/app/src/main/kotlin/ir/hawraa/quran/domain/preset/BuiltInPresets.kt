package ir.hawraa.quran.domain.preset

import ir.hawraa.quran.domain.quran.TranslationKeys

/**
 * The presets the app ships with (plan 10, widened in round 16).
 *
 * A preset is a **page layout** (plan 03 D36), a **voice** and — for automatic mode — a play recipe,
 * so the shipped set is the whole "how the Quran sounds on this app" story, in Persian:
 *
 *  - [dual] — automatic: verse (Shakernejad) → Ansarian → Maleki, and the page shows both
 *    translations. This is [DEFAULT_LAYOUT_CLIENT_ID], so a fresh reader opens on it.
 *  - [manual] — manual: the same voice and the same two panes, but nothing plays by itself; the
 *    reader recites and marks how far they got (D111/D124).
 *  - [single] — automatic: verse → Ansarian, for a reader who wants one translation.
 *
 * Both modes carry the same components on purpose (D124): the automatic preset's `steps` are its
 * recipe *and* its arrangement, the manual preset's `steps` are its arrangement alone. That is why
 * the two Shakernejad presets differ by `mode` and by nothing else.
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
    const val SINGLE_CLIENT_ID = "builtin.single"
    const val DUAL_CLIENT_ID = "builtin.dual"
    const val MANUAL_CLIENT_ID = "builtin.manual"

    /** The layout a fresh reader gets: both translations (plan 10 MD3). */
    const val DEFAULT_LAYOUT_CLIENT_ID = DUAL_CLIENT_ID

    /**
     * The voice the shipped presets pin — the same key the bundled catalogue names as
     * `defaultReciter`, so "the app's default reciter" and "what the default presets use" cannot
     * drift apart. He is published **verse by verse**, so pinning him is honoured rather than
     * degraded (see `presetVoice`).
     */
    const val DEFAULT_RECITER_KEY = "shakernejad"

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

    /** The default: Shakernejad recites, the page carries Ansarian and Maleki. */
    val dual: Preset
        get() = Preset(
            clientId = DUAL_CLIENT_ID,
            name = "ترتیل شاکرنژاد (انصاریان + ملکی)",
            description = "آیه با شاکرنژاد، سپس انصاریان و ملکی.",
            mode = PresetMode.AUTOMATIC,
            steps = listOf(
                PresetStep.ayah(),
                PresetStep.translation(TranslationKeys.ANSARIAN),
                PresetStep.translation(TranslationKeys.MALEKI),
            ),
            reciterKey = DEFAULT_RECITER_KEY,
            isDefault = true,
        )

    /**
     * The same voice and the same page, recited by the reader. Its steps arrange the page and are
     * never played (D124) — the app only supplies the reference voice and the position to mark.
     */
    val manual: Preset
        get() = Preset(
            clientId = MANUAL_CLIENT_ID,
            name = "خواندن با شاکرنژاد (انصاریان + ملکی)",
            description = "خودت می‌خوانی؛ صفحه انصاریان و ملکی.",
            mode = PresetMode.MANUAL,
            steps = listOf(
                PresetStep.translation(TranslationKeys.ANSARIAN),
                PresetStep.translation(TranslationKeys.MALEKI),
            ),
            reciterKey = DEFAULT_RECITER_KEY,
            isDefault = false,
        )

    /** Seed order: the default first, so an "isDefault only if none" rule leaves it the default. */
    val all: List<Preset> get() = listOf(dual, manual, single)
}
