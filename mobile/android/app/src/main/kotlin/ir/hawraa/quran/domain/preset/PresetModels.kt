package ir.hawraa.quran.domain.preset

/**
 * A recitation **preset**: a reusable recipe for how to recite *one* ayah.
 *
 * Pure Kotlin — no Android, no I/O. The shape mirrors `back/models/preset.ts` field for
 * field, because presets travel between devices through the backend and a mapping
 * surprise would silently change a user's recitation on their other phone.
 *
 * The important property is that a preset is **range-independent**. It never names a
 * surah or an ayah; it says "recite, then read the Ansarian translation, then recite
 * again", and the player applies that recipe at every stop of whatever range the reader
 * chose. That is what lets one preset work over a single verse, a page, a juz or the
 * whole Quran without the user maintaining several copies of it.
 */
/**
 * How a preset produces its recitation (round 11, D111; widened in round 15, D124).
 *
 * [AUTOMATIC] is the recipe the app already had: an ordered list of steps the player runs on its
 * own, ayah after ayah. [MANUAL] is the reader's own recitation: nothing is played by itself, and
 * the reader marks the point they reached with the rule on the reader's edge — each mark closes one
 * history item.
 *
 * Both modes carry the same **components** — a page arrangement, a voice, a speed — and differ only
 * in **behaviour**: an automatic preset's steps are a recipe the player executes, while a manual
 * preset's text steps are the *arrangement* the page shows while the reader recites. Nothing plays
 * a manual preset's steps, ever ([PresetSequenceBuilder] substitutes the plain one-ayah recipe).
 *
 * The mode travels on the wire, so it must never be inferred from `steps.isEmpty()`: a broken
 * automatic preset that lost its steps is still automatic, and a manual preset legitimately keeps
 * a recipe it is not using (switching back must not lose it).
 */
enum class PresetMode(val wire: String) {
    AUTOMATIC("automatic"),
    MANUAL("manual"),
    ;

    val isManual: Boolean get() = this == MANUAL

    companion object {
        /** An unknown mode from a newer server degrades to the behaviour every build understands. */
        fun fromWire(value: String?): PresetMode =
            entries.firstOrNull { it.wire == value } ?: AUTOMATIC
    }
}

data class Preset(
    /**
     * Device-minted id and the server's idempotency key. Stable across renames, so a
     * rename is an update rather than a new preset on the other device.
     */
    val clientId: String,
    val name: String,
    /** Optional note shown under the name in the preset list. */
    val description: String? = null,
    /** Automatic (a recipe the player runs) or manual (the reader recites and marks). */
    val mode: PresetMode = PresetMode.AUTOMATIC,
    val steps: List<PresetStep> = emptyList(),
    /** Pins a voice; null means "whatever the reader currently has selected". */
    val reciterKey: String? = null,
    /** Move to the next ayah by itself when the recipe finishes. */
    val autoAdvance: Boolean = true,
    /** Silence inserted between two ayahs, on top of the last step's own gap. */
    val ayahGapMs: Int = 0,
    val isDefault: Boolean = false,
    /** Deleted but kept because it has coverage or history (backend D13). */
    val isArchived: Boolean = false,
    val revision: Int = 1,
    /** Last-write-wins stamp, epoch millis from the editing device's clock. */
    val updatedAtMs: Long = 0L,
) {
    /** Steps that will actually do something, in order. See [PresetStep.isPlayable]. */
    val playableSteps: List<PresetStep> get() = steps.filter { it.isPlayable }

    /**
     * The **page arrangement** this preset asks for, in display order (round 15, D124).
     *
     * For an automatic pattern these are the text layers of its recipe — exactly what
     * [PageLayout.fromPreset] projects into panes. For a manual pattern they are the *whole point*
     * of the preset: nothing plays, so the steps exist only to say which translations the page
     * shows while the reader recites. One field, one order, two behaviours — that is what "both
     * modes share the components" means here.
     *
     * A step that arranges nothing (an ayah, a silence) is skipped; a spoken step with no
     * `textKey` cannot be displayed either, and is skipped for the same reason
     * [PresetStep.arrangesPage] exists.
     */
    val arrangement: List<PresetStep> get() = steps.filter { it.arrangesPage }

    /** Whether this preset asks the page to show anything besides the verse. */
    val hasArrangement: Boolean get() = arrangement.isNotEmpty()

    /**
     * How many panes this preset adds under the verse, distinct by key: the count a list row or a
     * picker badge shows. Two steps naming the same translation are one pane.
     */
    val layerCount: Int get() = arrangement.mapNotNull { it.textKey }.distinct().size

    /**
     * A preset with no playable step cannot recite anything, so the player must refuse it
     * rather than silently do nothing when the user presses play.
     *
     * A **manual** preset is always playable: what it "plays" is the plain per-ayah recitation
     * that gives the reader a reference voice and the app a position to mark (D111/D112).
     */
    val isPlayable: Boolean get() = mode.isManual || playableSteps.isNotEmpty()

    /** Every text key this preset will ask for — used to warn about missing translations. */
    val requiredTextKeys: Set<String>
        get() = playableSteps.mapNotNull { it.textKey }.toSet()

    /**
     * A local edit: same identity, new content, and a stamp that beats the stored copy on
     * the server (LWW) and on this device. Callers must not hand-roll the stamp — a preset
     * edited with an unchanged `updatedAtMs` would lose its own edit on the next sync.
     */
    fun edited(
        name: String = this.name,
        description: String? = this.description,
        mode: PresetMode = this.mode,
        steps: List<PresetStep> = this.steps,
        reciterKey: String? = this.reciterKey,
        autoAdvance: Boolean = this.autoAdvance,
        ayahGapMs: Int = this.ayahGapMs,
        atMs: Long,
    ): Preset = copy(
        name = name.trim().ifBlank { this.name },
        description = description,
        mode = mode,
        steps = steps,
        reciterKey = reciterKey,
        autoAdvance = autoAdvance,
        ayahGapMs = ayahGapMs.coerceIn(0, MAX_GAP_MS),
        revision = revision + 1,
        updatedAtMs = atMs,
    )

    companion object {
        /** Long enough to breathe, short enough not to feel broken. */
        const val MAX_GAP_MS = 10_000

        /**
         * Keeps a preset usable when it arrives from the server or from an older build.
         * Drops what cannot be played instead of playing something wrong: a `translation`
         * step with no `textKey` has no text to speak, and a `repeat` of 0 would silently
         * skip the verse the preset is about.
         */
        fun sanitized(
            clientId: String,
            name: String,
            description: String? = null,
            mode: PresetMode = PresetMode.AUTOMATIC,
            steps: List<PresetStep>,
            reciterKey: String?,
            autoAdvance: Boolean,
            ayahGapMs: Int,
            isDefault: Boolean,
            isArchived: Boolean,
            revision: Int,
            updatedAtMs: Long,
        ): Preset = Preset(
            clientId = clientId,
            name = name.trim().ifBlank { clientId },
            description = description,
            mode = mode,
            steps = steps.filter { it.isPlayable }.map { step ->
                step.copy(
                    repeat = step.repeat.coerceIn(1, PresetStep.MAX_REPEAT),
                    gapMs = step.gapMs.coerceIn(0, MAX_GAP_MS),
                    speed = step.speed?.takeIf { it.isFinite() && it > 0f },
                    // Blank keys are "no explicit choice", not a key of empty string.
                    reciterKey = step.reciterKey?.ifBlank { null },
                    audioEditionKey = step.audioEditionKey?.ifBlank { null },
                    // A verse-sized pause is a property of a silence step only.
                    pauseFromVerse = step.pauseFromVerse && step.kind == PresetStepKind.SILENCE,
                )
            },
            reciterKey = reciterKey,
            autoAdvance = autoAdvance,
            ayahGapMs = ayahGapMs.coerceIn(0, MAX_GAP_MS),
            isDefault = isDefault,
            isArchived = isArchived,
            revision = revision.coerceAtLeast(1),
            updatedAtMs = updatedAtMs,
        )
    }
}

/**
 * One instruction inside a preset.
 *
 * [textKey] names *which* translation or tafsir, in the same vocabulary as the bundled content
 * registry (`fa.ansarian`, `ar.muyassar`, …), so adding a layer to the asset needs no change here.
 *
 * Preset v2 (plan 03 D37) makes the **voice** of every step explicit: an AYAH step names its
 * [reciterKey] (blank = the preset's pinned/default voice), and a spoken step may name a specific
 * [audioEditionKey] media edition (blank = pick the verified edition for [textKey], else TTS).
 * A SILENCE step with [pauseFromVerse] lasts about the recitation of the verse itself — measured
 * at play time from the preceding verse track, [gapMs] as the fallback.
 */
data class PresetStep(
    val kind: PresetStepKind,
    val textKey: String? = null,
    val repeat: Int = 1,
    /** Per-step playback rate override; null inherits the reader's speed. */
    val speed: Float? = null,
    /** Silence after this step, every time it runs. */
    val gapMs: Int = 0,
    /** TTS voice hint for a spoken step. */
    val languageCode: String? = null,
    /** Which reciter performs an AYAH step; null = the run's default voice. */
    val reciterKey: String? = null,
    /** Which spoken media edition narrates a TRANSLATION/TAFSIR step; null = auto-select. */
    val audioEditionKey: String? = null,
    /** A SILENCE step sized to the verse's own tartil length (plan 03 D37). */
    val pauseFromVerse: Boolean = false,
) {
    /**
     * Whether this step can produce sound. A spoken step without a text key has nothing to
     * say, and a repeat of zero would skip the ayah the preset exists for — both are
     * dropped rather than played as silence, so a corrupt preset fails visibly.
     */
    val isPlayable: Boolean
        get() = repeat >= 1 && when (kind) {
            PresetStepKind.AYAH, PresetStepKind.SILENCE -> true
            PresetStepKind.TRANSLATION, PresetStepKind.TAFSIR -> !textKey.isNullOrBlank()
        }

    /**
     * Whether this step puts a **pane on the page** (round 15, D124): a spoken step that names its
     * text. An ayah step shows the verse (which is always there), a silence shows nothing, and a
     * spoken step without a key has no text to display — none of the three arranges anything.
     *
     * The one predicate both modes read: an automatic preset's panes are the arrangement of its
     * recipe, a manual preset's panes are the arrangement itself.
     */
    val arrangesPage: Boolean
        get() = kind.isSpoken && !textKey.isNullOrBlank()

    companion object {
        /**
         * Capped so a stuck "repeat" spinner cannot queue 10 000 copies of a verse and make
         * the app look frozen. Ten is past any real recitation habit.
         */
        const val MAX_REPEAT = 10

        fun ayah(repeat: Int = 1, gapMs: Int = 0, speed: Float? = null, reciterKey: String? = null): PresetStep =
            PresetStep(PresetStepKind.AYAH, repeat = repeat, gapMs = gapMs, speed = speed, reciterKey = reciterKey)

        fun translation(textKey: String, repeat: Int = 1, gapMs: Int = 0, audioEditionKey: String? = null): PresetStep =
            PresetStep(
                PresetStepKind.TRANSLATION,
                textKey = textKey,
                repeat = repeat,
                gapMs = gapMs,
                audioEditionKey = audioEditionKey,
            )

        fun tafsir(textKey: String, repeat: Int = 1, gapMs: Int = 0, audioEditionKey: String? = null): PresetStep =
            PresetStep(
                PresetStepKind.TAFSIR,
                textKey = textKey,
                repeat = repeat,
                gapMs = gapMs,
                audioEditionKey = audioEditionKey,
            )

        fun silence(gapMs: Int, fromVerse: Boolean = false): PresetStep =
            PresetStep(PresetStepKind.SILENCE, gapMs = gapMs, pauseFromVerse = fromVerse)
    }
}

/**
 * What a step asks for. The wire names match the backend enum exactly; [fromWire] is
 * deliberately tolerant, because an unknown kind from a newer server must degrade to
 * "skip this step", never to a crash in the reader.
 */
enum class PresetStepKind(val wire: String) {
    AYAH("ayah"),
    TRANSLATION("translation"),
    TAFSIR("tafsir"),
    SILENCE("silence"),
    ;

    /** Whether this kind is read aloud by TTS rather than by the reciter. */
    val isSpoken: Boolean get() = this == TRANSLATION || this == TAFSIR

    companion object {
        fun fromWire(value: String?): PresetStepKind? = entries.firstOrNull { it.wire == value }
    }
}
