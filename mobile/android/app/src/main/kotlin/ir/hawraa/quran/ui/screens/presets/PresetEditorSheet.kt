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
        onReciter = editor::onReciter,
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
    onReciter: (String?) -> Unit = {},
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
            onReciter = onReciter,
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

/** The editor's scrollable content without the dialog window. */
@Composable
internal fun PresetEditorSheetBody(
    state: PresetEditorUiState,
    onName: (String) -> Unit = {},
    onDescription: (String) -> Unit = {},
    onMode: (PresetMode) -> Unit = {},
    onReciter: (String?) -> Unit = {},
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
            .verticalScroll(rememberScrollState())
            // A modal sheet opens its own window; padding the scrollable body itself keeps the
            // selection buttons and Save reachable while the keyboard is open.
            .imePadding()
            .padding(bottom = geometry.spacing.xxxl),
    ) {
        PresetEditorBody(
            state = state,
            onName = onName,
            onDescription = onDescription,
            onMode = onMode,
            onReciter = onReciter,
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
