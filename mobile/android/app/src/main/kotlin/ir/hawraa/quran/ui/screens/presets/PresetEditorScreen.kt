package ir.hawraa.quran.ui.screens.presets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.hawraa.quran.R
import ir.hawraa.quran.domain.preset.PresetMode
import ir.hawraa.quran.domain.preset.PresetStep
import ir.hawraa.quran.domain.preset.PresetStepKind
import ir.hawraa.quran.domain.quran.toPersianDigits
import ir.hawraa.quran.ui.appLocale
import ir.hawraa.quran.ui.components.BubbleButton
import ir.hawraa.quran.ui.components.GlassChip
import ir.hawraa.quran.ui.components.GlassHeader
import ir.hawraa.quran.ui.components.GlassSegments
import ir.hawraa.quran.ui.components.GlassSurface
import ir.hawraa.quran.ui.components.ICON_GLYPHS
import ir.hawraa.quran.ui.components.LocalShellInsets
import ir.hawraa.quran.ui.components.NoteDisclosure
import ir.hawraa.quran.ui.components.ScreenFrame
import ir.hawraa.quran.ui.theme.LocalGlassColors
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry

/**
 * The preset editor: a name, an ordered list of steps, and nothing else.
 *
 * Ordering is the whole feature — "verse twice, then the translation" is a sequence — so the
 * steps are a vertical list in play order with a repeat count per row, not a set of toggles.
 */
@Composable
fun PresetEditorScreen(
    onBack: () -> Unit,
    viewModel: PresetEditorViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    // Saving pops: the list is the place where the result is visible, and staying on a form that
    // has already been committed invites a second, accidental save.
    LaunchedEffect(state.finished) {
        if (state.finished) onBack()
    }

    PresetEditorContent(
        state = state,
        onBack = onBack,
        onName = viewModel::onName,
        onDescription = viewModel::onDescription,
        onMode = viewModel::onMode,
        onAddStep = viewModel::addStep,
        onAddLayer = viewModel::addLayer,
        onMoveLayer = viewModel::moveLayer,
        onRemoveStep = viewModel::removeStep,
        onChangeRepeat = viewModel::changeRepeat,
        onChangeKey = viewModel::changeStepKey,
        onChangeReciter = viewModel::changeStepReciter,
        onChangeAudio = viewModel::changeStepAudio,
        onTogglePauseFromVerse = viewModel::togglePauseFromVerse,
        onChangeGap = viewModel::changeGap,
        onDownloadPack = viewModel::downloadPack,
        onRemovePack = viewModel::removePack,
        onSave = viewModel::save,
    )
}

/** Stateless body, so a screenshot test can render it without Hilt. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PresetEditorContent(
    state: PresetEditorUiState,
    onBack: () -> Unit,
    onName: (String) -> Unit = {},
    onDescription: (String) -> Unit = {},
    onMode: (PresetMode) -> Unit = {},
    onAddStep: (EditorStep) -> Unit = {},
    onAddLayer: (PresetStepKind) -> Unit = {},
    onMoveLayer: (Int, Int) -> Unit = { _, _ -> },
    onRemoveStep: (Int) -> Unit = {},
    onChangeRepeat: (Int, Int) -> Unit = { _, _ -> },
    onChangeKey: (Int, String) -> Unit = { _, _ -> },
    onChangeReciter: (Int, String?) -> Unit = { _, _ -> },
    onChangeAudio: (Int, String?) -> Unit = { _, _ -> },
    onTogglePauseFromVerse: (Int) -> Unit = {},
    onChangeGap: (Int, Int) -> Unit = { _, _ -> },
    onDownloadPack: (String) -> Unit = {},
    onRemovePack: (String) -> Unit = {},
    onSave: () -> Unit = {},
) {
    val geometry = LocalHawraaGeometry.current
    val shellInsets = LocalShellInsets.current

    ScreenFrame(
        header = { headerModifier ->
            GlassHeader(
                modifier = headerModifier,
                title = stringResource(
                    if (state.isNew) R.string.editor_title_new else R.string.editor_title_edit,
                ),
                userTitle = true,
                leading = {
                    BubbleButton(
                        icon = ICON_GLYPHS.getValue("back"),
                        contentDescription = stringResource(R.string.back),
                        onClick = onBack,
                        size = geometry.controls.md,
                    )
                },
            )
        },
    ) { topInset ->
        PresetEditorBody(
            state = state,
            onName = onName,
            onDescription = onDescription,
            onMode = onMode,
            onAddStep = onAddStep,
            onAddLayer = onAddLayer,
            onMoveLayer = onMoveLayer,
            onRemoveStep = onRemoveStep,
            onChangeRepeat = onChangeRepeat,
            onChangeKey = onChangeKey,
            onChangeReciter = onChangeReciter,
            onChangeAudio = onChangeAudio,
            onTogglePauseFromVerse = onTogglePauseFromVerse,
            onChangeGap = onChangeGap,
            onDownloadPack = onDownloadPack,
            onRemovePack = onRemovePack,
            onSave = onSave,
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = geometry.screenPadding,
                    end = geometry.screenPadding,
                    top = topInset,
                    bottom = shellInsets.bottom,
                ),
        )
    }
}

/**
 * The editor's fields, ordered-step list, add-step chips and save action — extracted so it can be
 * hosted both by [PresetEditorScreen] (a full page) and by the reader's layout sheet (round 7:
 * create a new playback preset directly from the Quran page, with every configuration option the
 * dedicated settings page offers). Same state, same callbacks; only the surrounding surface differs.
 *
 * Since round 15 (D124) the two modes share the fields above the list — name, note and mode —
 * and differ only below it: an automatic pattern edits a *recipe* (steps with repeats, gaps,
 * silences and per-step audio), a manual one edits an *arrangement* (which translations the page
 * shows, in what order). Neither mode offers the other's controls, because neither would mean
 * anything there: a silence has no place in a recitation the reader times themselves, and a repeat
 * count has no place in a pane.
 *
 * **Round 26:** the form explains itself in two collapsible notes — an "about" note above the
 * fields and a "history" note at the bottom that changes with the mode — and the preset-level
 * voice row is gone: a preset no longer picks one voice for everything. An ayah step still picks
 * its own reciter inside the step row (the same way a translation step picks its translation), and
 * an unpinned step follows the reader's current reciter (an older preset's stored preset-level
 * `reciterKey` is kept untouched for round-trip). [showSave] lets a host move the save action out
 * of the scroll and pin it as a footer (the editor sheet does).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PresetEditorBody(
    state: PresetEditorUiState,
    onName: (String) -> Unit = {},
    onDescription: (String) -> Unit = {},
    onMode: (PresetMode) -> Unit = {},
    onAddStep: (EditorStep) -> Unit = {},
    onAddLayer: (PresetStepKind) -> Unit = {},
    onMoveLayer: (Int, Int) -> Unit = { _, _ -> },
    onRemoveStep: (Int) -> Unit = {},
    onChangeRepeat: (Int, Int) -> Unit = { _, _ -> },
    onChangeKey: (Int, String) -> Unit = { _, _ -> },
    onChangeReciter: (Int, String?) -> Unit = { _, _ -> },
    onChangeAudio: (Int, String?) -> Unit = { _, _ -> },
    onTogglePauseFromVerse: (Int) -> Unit = {},
    onChangeGap: (Int, Int) -> Unit = { _, _ -> },
    onDownloadPack: (String) -> Unit = {},
    onRemovePack: (String) -> Unit = {},
    onSave: () -> Unit = {},
    showSave: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val glass = LocalGlassColors.current
    val persian = LocalConfiguration.current.appLocale().language == "fa"

    Column(modifier = modifier) {
        NoteDisclosure(
            title = stringResource(R.string.editor_about_title),
            text = stringResource(R.string.editor_about_body),
            modifier = Modifier.testTag("editor_about"),
        )

        Spacer(Modifier.height(geometry.spacing.lg))
        OutlinedTextField(
            value = state.name,
            onValueChange = onName,
            label = { Text(stringResource(R.string.editor_name)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth().testTag("editor_name"),
        )

        Spacer(Modifier.height(geometry.spacing.sm))
        OutlinedTextField(
            value = state.description,
            onValueChange = onDescription,
            label = { Text(stringResource(R.string.editor_description)) },
            minLines = 2,
            maxLines = 3,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth().testTag("editor_description"),
        )

        // The mode is a choice, not a filter: automatic runs a recipe, manual records the
        // reader's own recitation (D111). It sits above everything else because it changes what
        // the rest of this form even is.
        Spacer(Modifier.height(geometry.spacing.lg))
        Text(
            text = stringResource(R.string.editor_mode),
            style = MaterialTheme.typography.labelSmall,
            color = glass.textTertiary,
        )
        Spacer(Modifier.height(geometry.spacing.xs))
        GlassSegments(
            options = PresetMode.entries,
            selected = state.mode,
            onSelect = onMode,
            label = { mode ->
                stringResource(
                    if (mode.isManual) R.string.editor_mode_manual else R.string.editor_mode_auto,
                )
            },
            testTagOf = { mode -> "editor_mode_${mode.wire}" },
            modifier = Modifier.testTag("editor_mode"),
        )

        Spacer(Modifier.height(geometry.spacing.lg))
        if (state.mode.isManual) {
            Text(
                text = stringResource(R.string.editor_manual_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = glass.textSecondary,
                modifier = Modifier.testTag("editor_manual_hint"),
            )

            Spacer(Modifier.height(geometry.spacing.md))
            Text(
                text = stringResource(R.string.editor_arrangement),
                style = MaterialTheme.typography.labelSmall,
                color = glass.textTertiary,
            )

            Spacer(Modifier.height(geometry.spacing.xs))
            if (state.arrangementIndices.isEmpty()) {
                Text(
                    text = stringResource(R.string.editor_arrangement_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = glass.textSecondary,
                    modifier = Modifier.testTag("editor_arrangement_empty"),
                )
            } else {
                state.arrangementIndices.forEachIndexed { position, index ->
                    LayerRow(
                        position = position,
                        count = state.arrangementIndices.size,
                        step = state.steps[index],
                        persian = persian,
                        state = state,
                        onChangeKey = { key -> onChangeKey(index, key) },
                        onMove = { delta -> onMoveLayer(index, delta) },
                        onDownloadPack = onDownloadPack,
                        onRemove = { onRemoveStep(index) },
                    )
                    Spacer(Modifier.height(geometry.spacing.sm))
                }
            }

            Spacer(Modifier.height(geometry.spacing.md))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
                verticalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
            ) {
                // Only the display kinds: a manual pattern plays nothing, so a verse step would
                // say nothing the page does not already show, and silence has no meaning when the
                // reader keeps their own time (round 15, D124).
                listOf(EditorStep.TRANSLATION, EditorStep.TAFSIR).forEach { option ->
                    GlassChip(
                        label = stringResource(
                            if (option == EditorStep.TAFSIR) {
                                R.string.editor_add_tafsir
                            } else {
                                R.string.editor_add_translation
                            },
                        ),
                        selected = false,
                        onClick = { onAddLayer(option.kind) },
                        modifier = Modifier.testTag("editor_add_${option.name}"),
                    )
                }
            }
        } else {
            Text(
                text = stringResource(R.string.editor_hint),
                style = MaterialTheme.typography.labelSmall,
                color = glass.textTertiary,
            )

            Spacer(Modifier.height(geometry.spacing.md))
            if (state.steps.isEmpty()) {
                Text(
                    text = stringResource(R.string.editor_no_steps),
                    style = MaterialTheme.typography.bodyMedium,
                    color = glass.textSecondary,
                )
            } else {
                state.steps.forEachIndexed { index, step ->
                    StepRow(
                        index = index,
                        step = step,
                        persian = persian,
                        state = state,
                        onChangeRepeat = { delta -> onChangeRepeat(index, delta) },
                        onChangeKey = { key -> onChangeKey(index, key) },
                        onChangeReciter = { key -> onChangeReciter(index, key) },
                        onChangeAudio = { key -> onChangeAudio(index, key) },
                        onTogglePause = { onTogglePauseFromVerse(index) },
                        onChangeGap = { delta -> onChangeGap(index, delta) },
                        onDownloadPack = onDownloadPack,
                        onRemove = { onRemoveStep(index) },
                    )
                    Spacer(Modifier.height(geometry.spacing.sm))
                }
            }

            Spacer(Modifier.height(geometry.spacing.md))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
                verticalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
            ) {
                EditorStep.entries.forEach { option ->
                    GlassChip(
                        label = stringResource(
                            when (option) {
                                EditorStep.AYAH -> R.string.editor_add_ayah
                                EditorStep.TRANSLATION -> R.string.editor_add_translation
                                EditorStep.TAFSIR -> R.string.editor_add_tafsir
                                EditorStep.SILENCE -> R.string.editor_add_silence
                            },
                        ),
                        selected = false,
                        onClick = { onAddStep(option) },
                        modifier = Modifier.testTag("editor_add_${option.name}"),
                    )
                }
            }
        }

        Spacer(Modifier.height(geometry.spacing.xl))
        if (state.packFailed) {
            Text(
                text = stringResource(R.string.editor_pack_failed),
                style = MaterialTheme.typography.labelSmall,
                color = glass.danger,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = geometry.spacing.sm)
                    .testTag("editor_pack_failed"),
            )
        }
        // Round 26: how this preset files a history row, said in the mode the reader is editing.
        NoteDisclosure(
            title = stringResource(R.string.editor_history_note_title),
            text = stringResource(
                if (state.mode.isManual) {
                    R.string.editor_history_note_manual
                } else {
                    R.string.editor_history_note_auto
                },
            ),
            modifier = Modifier.testTag("editor_history_note"),
        )
        if (showSave) {
            Spacer(Modifier.height(geometry.spacing.xl))
            SaveAction(enabled = state.canSave, busy = state.saving, onClick = onSave)
        }
    }
}

/**
 * One **pane** of a manual pattern's arrangement (round 15, D124).
 *
 * Deliberately not [StepRow]: the two rows look alike but answer different questions. A step asks
 * "how many times, how long a gap, in whose voice"; a pane asks "which translation, and where in
 * the stack" — so this row carries an order control and a key choice, and no repeat, gap, voice or
 * audio picker at all. Reusing one row for both would have meant a row whose controls are mostly
 * meaningless half the time.
 *
 * The order arrows are text glyphs, the same family the repeat stepper uses: the icon set has no
 * plain up/down arrow, and adding two glyphs for this would be the wrong trade.
 */
@Composable
private fun LayerRow(
    position: Int,
    count: Int,
    step: PresetStep,
    persian: Boolean,
    state: PresetEditorUiState,
    onChangeKey: (String) -> Unit,
    onMove: (Int) -> Unit,
    onDownloadPack: (String) -> Unit,
    onRemove: () -> Unit,
) {
    val geometry = LocalHawraaGeometry.current
    val glass = LocalGlassColors.current
    val label = stringResource(
        if (step.kind == PresetStepKind.TAFSIR) R.string.preset_step_tafsir else R.string.preset_step_translation,
    )

    GlassSurface(
        modifier = Modifier.fillMaxWidth().testTag("editor_layer_$position"),
        shape = RoundedCornerShape(geometry.radius.md),
        rimLight = false,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = geometry.spacing.lg, vertical = geometry.spacing.sm),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "${digits(position + 1, persian)}. $label",
                    style = MaterialTheme.typography.bodyLarge,
                    color = glass.text,
                    modifier = Modifier.weight(1f),
                )

                val upLabel = stringResource(R.string.editor_layer_up)
                val downLabel = stringResource(R.string.editor_layer_down)
                OrderGlyph(
                    glyph = "\u2191",
                    enabled = position > 0,
                    description = upLabel,
                    onClick = { onMove(-1) },
                )
                OrderGlyph(
                    glyph = "\u2193",
                    enabled = position < count - 1,
                    description = downLabel,
                    onClick = { onMove(1) },
                )

                val removeLabel = stringResource(R.string.editor_remove)
                Text(
                    text = removeLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.danger,
                    modifier = Modifier
                        .clip(RoundedCornerShape(geometry.radius.pill))
                        .clickable(onClick = onRemove)
                        .padding(horizontal = geometry.spacing.sm, vertical = geometry.spacing.xs)
                        .semantics { contentDescription = removeLabel },
                )
            }

            val options = if (step.kind == PresetStepKind.TAFSIR) state.tafsirs else state.translations
            if (options.isNotEmpty()) {
                Spacer(Modifier.height(geometry.spacing.xs))
                ChoiceChips(
                    choices = options,
                    selected = step.textKey ?: "",
                    onPick = onChangeKey,
                    onDownload = onDownloadPack,
                    busyKey = state.busyPack,
                    persian = persian,
                )
            }
        }
    }
}

@Composable
private fun OrderGlyph(glyph: String, enabled: Boolean, description: String, onClick: () -> Unit) {
    val geometry = LocalHawraaGeometry.current
    Text(
        text = glyph,
        style = MaterialTheme.typography.titleMedium,
        color = if (enabled) LocalGlassColors.current.icon else LocalGlassColors.current.textTertiary,
        modifier = Modifier
            .clip(RoundedCornerShape(geometry.radius.pill))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = geometry.spacing.sm, vertical = geometry.spacing.xs)
            .semantics { contentDescription = description },
    )
}

@Composable
private fun StepRow(
    index: Int,
    step: PresetStep,
    persian: Boolean,
    state: PresetEditorUiState,
    onChangeRepeat: (Int) -> Unit,
    onChangeKey: (String) -> Unit,
    onChangeReciter: (String?) -> Unit,
    onChangeAudio: (String?) -> Unit,
    onTogglePause: () -> Unit,
    onChangeGap: (Int) -> Unit,
    onDownloadPack: (String) -> Unit,
    onRemove: () -> Unit,
) {
    val geometry = LocalHawraaGeometry.current
    val glass = LocalGlassColors.current
    val label = stringResource(
        when (step.kind) {
            PresetStepKind.AYAH -> R.string.preset_step_ayah
            PresetStepKind.TRANSLATION -> R.string.preset_step_translation
            PresetStepKind.TAFSIR -> R.string.preset_step_tafsir
            PresetStepKind.SILENCE -> R.string.preset_step_silence
        },
    )

    GlassSurface(
        modifier = Modifier.fillMaxWidth().testTag("editor_step_$index"),
        shape = RoundedCornerShape(geometry.radius.md),
        rimLight = false,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = geometry.spacing.lg, vertical = geometry.spacing.sm),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "${digits(index + 1, persian)}. $label",
                    style = MaterialTheme.typography.bodyLarge,
                    color = glass.text,
                    modifier = Modifier.weight(1f),
                )

                // Repeat is a stepper, not a slider: the meaningful values are 1…10 and a tap is
                // more precise than a drag for a number this small.
                if (step.kind != PresetStepKind.SILENCE) {
                    Stepper(
                        value = digits(step.repeat, persian),
                        decrease = { onChangeRepeat(-1) },
                        increase = { onChangeRepeat(1) },
                        decreaseEnabled = step.repeat > 1,
                        increaseEnabled = step.repeat < PresetStep.MAX_REPEAT,
                        description = stringResource(R.string.editor_step_repeat),
                    )
                } else {
                    // A silence is measured in time, not repetitions.
                    Stepper(
                        value = gapLabel(step.gapMs, persian),
                        decrease = { onChangeGap(-1) },
                        increase = { onChangeGap(1) },
                        decreaseEnabled = step.gapMs > 0,
                        increaseEnabled = step.gapMs < 5_000,
                        description = stringResource(R.string.editor_step_repeat),
                    )
                }

                val removeLabel = stringResource(R.string.editor_remove)
                Text(
                    text = removeLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.danger,
                    modifier = Modifier
                        .clip(RoundedCornerShape(geometry.radius.pill))
                        .clickable(onClick = onRemove)
                        .padding(horizontal = geometry.spacing.sm, vertical = geometry.spacing.xs)
                        .semantics { contentDescription = removeLabel },
                )
            }

            // Preset v2 (plan 03 D37): the step's *content*, *voice* and *audio* are explicit
            // choices. Round 26 removed the preset-level voice row, not the ayah step's own
            // reciter list: picking a verse offers the reciters right in its row, exactly as
            // picking a translation offers its translations.
            when (step.kind) {
                PresetStepKind.AYAH -> {
                    if (state.reciters.isNotEmpty()) {
                        Spacer(Modifier.height(geometry.spacing.xs))
                        Text(
                            text = stringResource(R.string.editor_step_reciter),
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.textTertiary,
                        )
                        Spacer(Modifier.height(geometry.spacing.xs))
                        ChoiceChips(
                            choices = state.reciters,
                            selected = step.reciterKey ?: "",
                            onPick = { key -> onChangeReciter(key.ifBlank { null }) },
                            persian = persian,
                            testTagPrefix = "editor_reciter",
                        )
                    }
                }

                PresetStepKind.TRANSLATION, PresetStepKind.TAFSIR -> {
                    val options = if (step.kind == PresetStepKind.TAFSIR) state.tafsirs else state.translations
                    if (options.isNotEmpty()) {
                        Spacer(Modifier.height(geometry.spacing.xs))
                        ChoiceChips(
                            choices = options,
                            selected = step.textKey ?: "",
                            onPick = onChangeKey,
                            onDownload = onDownloadPack,
                            busyKey = state.busyPack,
                            persian = persian,
                        )
                    }
                    val audio = state.audioByTextureKey[step.textKey].orEmpty()
                    if (audio.isNotEmpty()) {
                        Spacer(Modifier.height(geometry.spacing.xs))
                        Text(
                            text = stringResource(R.string.editor_step_audio),
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.textTertiary,
                        )
                        Spacer(Modifier.height(geometry.spacing.xs))
                        ChoiceChips(
                            choices = listOf(EditorChoice("", stringResource(R.string.editor_audio_auto))) + audio,
                            selected = step.audioEditionKey ?: "",
                            onPick = { key -> onChangeAudio(key.ifBlank { null }) },
                            persian = persian,
                        )
                    }
                }

                PresetStepKind.SILENCE -> {
                    Spacer(Modifier.height(geometry.spacing.xs))
                    GlassChip(
                        label = stringResource(R.string.editor_pause_from_verse),
                        selected = step.pauseFromVerse,
                        onClick = onTogglePause,
                        modifier = Modifier.testTag("editor_pause_from_verse"),
                    )
                }
            }
        }
    }
}

/**
 * A horizontal set of one-of-N chips for a step's content/voice choice.
 *
 * An available choice selects (one-of-N). A translation/tafsir whose **text is not on the device**
 * is not selectable — picking it would make an empty pane — so it renders as a download affordance
 * instead (plan 10 MD5): tapping it fetches the pack inline, and once installed it returns as a
 * normal chip on the next content read. Reciter and audio chips are always available, so they never
 * carry [onDownload].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChoiceChips(
    choices: List<EditorChoice>,
    selected: String,
    onPick: (String) -> Unit,
    persian: Boolean,
    onDownload: ((String) -> Unit)? = null,
    busyKey: String? = null,
    testTagPrefix: String? = null,
) {
    val geometry = LocalHawraaGeometry.current
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(geometry.spacing.xs),
        verticalArrangement = Arrangement.spacedBy(geometry.spacing.xs),
    ) {
        choices.forEach { choice ->
            val name = if (persian) choice.labelFa.ifBlank { choice.labelEn } else choice.labelEn.ifBlank { choice.labelFa }
            if (choice.available || onDownload == null) {
                GlassChip(
                    label = name,
                    selected = choice.key == selected,
                    onClick = { onPick(choice.key) },
                    modifier = if (testTagPrefix != null) {
                        Modifier.testTag("${testTagPrefix}_${choice.key}")
                    } else {
                        Modifier
                    },
                )
            } else {
                val busy = busyKey == choice.key
                val label = if (busy) {
                    stringResource(R.string.editor_pack_downloading, name)
                } else {
                    stringResource(R.string.editor_pack_download, name)
                }
                GlassChip(
                    label = label,
                    selected = false,
                    onClick = { if (!busy) onDownload(choice.key) },
                    modifier = Modifier.testTag("editor_download_${choice.key}"),
                )
            }
        }
    }
}

private fun gapLabel(gapMs: Int, persian: Boolean): String {
    val sec = gapMs / 1000
    val tenth = (gapMs % 1000) / 100
    val raw = if (tenth == 0) "$sec" else "$sec.$tenth"
    return raw.toPersianDigits().let { if (persian) it else raw }
}

/**
 * `−  ۲  +` for the repeat count.
 *
 * Text glyphs rather than icons: `material-icons-core` has `Add` but no `Remove`, and pulling in
 * the extended set for one minus sign would add megabytes for one glyph.
 */
@Composable
private fun Stepper(
    value: String,
    decrease: () -> Unit,
    increase: () -> Unit,
    decreaseEnabled: Boolean,
    increaseEnabled: Boolean,
    description: String,
) {
    val geometry = LocalHawraaGeometry.current
    val glass = LocalGlassColors.current

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(geometry.spacing.xs),
        modifier = Modifier.semantics { contentDescription = description },
    ) {
        StepperGlyph("\u2212", decreaseEnabled, glass.icon, decrease)
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = glass.text,
        )
        StepperGlyph("+", increaseEnabled, glass.icon, increase)
    }
}

@Composable
private fun StepperGlyph(glyph: String, enabled: Boolean, tint: Color, onClick: () -> Unit) {
    val geometry = LocalHawraaGeometry.current
    Text(
        text = glyph,
        style = MaterialTheme.typography.titleMedium,
        color = if (enabled) tint else LocalGlassColors.current.textTertiary,
        modifier = Modifier
            .clip(RoundedCornerShape(geometry.radius.pill))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = geometry.spacing.sm, vertical = geometry.spacing.xs),
    )
}

@Composable
internal fun SaveAction(enabled: Boolean, busy: Boolean, onClick: () -> Unit) {
    val geometry = LocalHawraaGeometry.current
    val glass = LocalGlassColors.current
    val shape = RoundedCornerShape(geometry.radius.pill)
    val active = enabled && !busy

    Text(
        text = stringResource(R.string.editor_save),
        style = MaterialTheme.typography.labelLarge,
        color = if (active) glass.accent else glass.textTertiary,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (active) glass.accentSoft else glass.glassFill)
            .border(BorderStroke(1.dp, if (active) glass.accent else glass.glassBorder), shape)
            .clickable(enabled = active, onClick = onClick)
            .padding(vertical = geometry.spacing.md)
            .testTag("editor_save"),
    )
}

private fun digits(value: Int, persian: Boolean): String =
    if (persian) value.toString().toPersianDigits() else value.toString()
