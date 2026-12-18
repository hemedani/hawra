package ir.hawraa.quran.ui.screens.presets

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.hawraa.quran.R
import ir.hawraa.quran.domain.preset.PresetMode
import ir.hawraa.quran.domain.preset.PresetStepKind
import ir.hawraa.quran.ui.components.GlassSheet
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry

/**
 * Create or edit one preset in a glass sheet.
 *
 * The sheet is deliberately editor-only: the full list belongs to the pushed presets page, so
 * Settings can offer "add" without turning its own page into a second manager. [presetId] is
 * null for a new preset; [onDismiss] is called after a successful save, which returns the reader
 * to the page that opened the sheet.
 *
 * Round 26: the sheet is also the reader's "new preset" modal (opened from the selection box's
 * `+`), so the body pins its **Save** action as a footer — the header stays at the top, the
 * fields scroll between them, and the keyboard lifts the footer rather than burying it.
 */
@Composable
fun PresetEditorSheet(
    presetId: String? = null,
    onDismiss: () -> Unit,
) {
    val editor: PresetEditorViewModel = hiltViewModel()
    val state by editor.state.collectAsStateWithLifecycle()

    LaunchedEffect(presetId) {
        editor.open(presetId)
    }

    LaunchedEffect(state.finished) {
        if (state.finished) onDismiss()
    }

    PresetEditorSheetContent(
        state = state,
        onDismiss = onDismiss,
        onName = editor::onName,
        onDescription = editor::onDescription,
        onMode = editor::onMode,
        onAddStep = editor::addStep,
        onAddLayer = editor::addLayer,
        onMoveLayer = editor::moveLayer,
        onRemoveStep = editor::removeStep,
        onChangeRepeat = editor::changeRepeat,
        onChangeKey = editor::changeStepKey,
        onChangeReciter = editor::changeStepReciter,
        onChangeAudio = editor::changeStepAudio,
        onTogglePauseFromVerse = editor::togglePauseFromVerse,
        onChangeGap = editor::changeGap,
        onDownloadPack = editor::downloadPack,
        onRemovePack = editor::removePack,
        onSave = editor::save,
    )
}

/** Stateless sheet body, so screenshot tests can render it without Hilt or a native dialog. */
@Composable
internal fun PresetEditorSheetContent(
    state: PresetEditorUiState,
    onDismiss: () -> Unit,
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
    GlassSheet(
        onDismiss = onDismiss,
        title = stringResource(
            if (state.isNew) R.string.editor_title_new else R.string.editor_title_edit,
        ),
        icon = "preset",
    ) {
        PresetEditorSheetBody(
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
        )
    }
}

/**
 * The editor without the dialog window: a scrolling form between the sheet's header and a
 * **fixed** Save footer.
 *
 * The footer is a sibling of the scroll, not its last child, so Save never scrolls out of reach
 * on a small screen. `imePadding` lives on the container: when the keyboard opens the sheet's own
 * window reports the IME inset, the container pads by it, and the scroll area shrinks — the
 * focused field scrolls into the space above the footer and the footer itself rides above the
 * keyboard instead of being covered by it.
 */
@Composable
internal fun PresetEditorSheetBody(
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
) {
    val geometry = LocalHawraaGeometry.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                // `fill = false`: a short form keeps its natural height; a tall one is capped at
                // the remaining space and scrolls, so the footer is always on screen.
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(bottom = geometry.spacing.md),
        ) {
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
                showSave = false,
            )
        }
        SaveAction(enabled = state.canSave, busy = state.saving, onClick = onSave)
    }
}
