package ir.hawraa.quran.ui.screens.presets

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import ir.hawraa.quran.data.media.MediaCatalogueRepository
import ir.hawraa.quran.data.quran.QuranContentRepository
import ir.hawraa.quran.data.quran.RecitationRepository
import ir.hawraa.quran.data.repository.PresetRepository
import ir.hawraa.quran.domain.media.MediaContentType
import ir.hawraa.quran.domain.preset.Preset
import ir.hawraa.quran.domain.preset.PresetStep
import ir.hawraa.quran.domain.preset.PresetStepKind
import ir.hawraa.quran.domain.quran.ContentLayer
import ir.hawraa.quran.domain.quran.LayerKind
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A selectable choice in the editor: a layer key, a reciter key, an audio edition key. */
data class EditorChoice(
    val key: String,
    val labelFa: String,
    val labelEn: String = "",
)

data class PresetEditorUiState(
    val name: String = "",
    val steps: List<PresetStep> = emptyList(),
    val isNew: Boolean = true,
    val loading: Boolean = true,
    val saving: Boolean = false,
    val finished: Boolean = false,
    /** Translation keys the bundled content carries (plan 03 D38). */
    val translations: List<EditorChoice> = emptyList(),
    /** Tafsir keys the bundled content carries; empty until a tafsir is bundled. */
    val tafsirs: List<EditorChoice> = emptyList(),
    /** Per-ayah reciters an ayah step can pin (plan 03 D37). */
    val reciters: List<EditorChoice> = emptyList(),
    /** Verified guya editions a spoken step can pin, keyed by the text they narrate. */
    val audioByTextureKey: Map<String, List<EditorChoice>> = emptyMap(),
    /** Text keys with *any* verified audio — drives the audio/text rail hint. */
    val audioKeys: Set<String> = emptySet(),
) {
    /** A preset with no name or no playable step cannot recite anything, so saving is blocked. */
    val canSave: Boolean
        get() = !loading && !saving && name.isNotBlank() && steps.any { it.isPlayable }

    val playable: List<PresetStep> get() = steps.filter { it.isPlayable }
}

/**
 * The steps the editor can add.
 *
 * TAFSIR joined the list with plan 03: the content registry now carries tafsir text, so a tafsir
 * step is a step that can actually speak. The chips a step shows (which translation, which
 * reciter, which audio) come from [PresetEditorUiState], never from a hardcoded key.
 */
enum class EditorStep(val kind: PresetStepKind) {
    AYAH(PresetStepKind.AYAH),
    TRANSLATION(PresetStepKind.TRANSLATION),
    TAFSIR(PresetStepKind.TAFSIR),
    SILENCE(PresetStepKind.SILENCE),
}

/**
 * Creates or edits one preset — and, since plan 03 D36, one **page layout**: the same ordered
 * steps arrange the reader's page and drive playback, so the editor is the layout editor.
 *
 * Preset v2 made the voice of every step explicit (D37): an ayah step can pin a reciter, a
 * spoken step can pin a guya edition, and a silence step can size itself to the verse's tartil.
 * Steps that pin nothing keep the old behaviour — the preset's default voice, auto audio, TTS.
 */
@HiltViewModel
class PresetEditorViewModel @Inject constructor(
    private val repository: PresetRepository,
    contentRepository: QuranContentRepository,
    recitationRepository: RecitationRepository,
    mediaCatalogue: MediaCatalogueRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val clientId: String? = savedStateHandle.get<String>("clientId")?.takeIf { it.isNotBlank() }

    private val _state = MutableStateFlow(PresetEditorUiState(isNew = clientId == null))
    val state: StateFlow<PresetEditorUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val content = contentRepository.content()
            val catalog = recitationRepository.catalog()
            val editions = mediaCatalogue.cached().filter { it.isVerified }
            val translations = content.layers.filter { it.kind == LayerKind.TRANSLATION }.map(::choice)
            val tafsirs = content.layers.filter { it.kind == LayerKind.TAFSIR }.map(::choice)
            _state.update {
                it.copy(
                    translations = translations,
                    tafsirs = tafsirs,
                    reciters = catalog.reciters
                        .filter { r -> r.servesPerAyahPlayback }
                        .map { EditorChoice(key = it.key, labelFa = it.nameFa, labelEn = it.nameEn) },
                    audioByTextureKey = editions
                        .filter { it.contentType != MediaContentType.RECITATION }
                        .groupBy(
                            { it.textKey ?: "" },
                            { EditorChoice(key = it.key, labelFa = it.labelFa, labelEn = it.labelEn) },
                        )
                        .filterKeys { it.isNotEmpty() },
                    audioKeys = editions.mapNotNull { it.textKey }.filter { it.isNotBlank() }.toSet(),
                )
            }
        }
        if (clientId == null) {
            _state.update { it.copy(loading = false) }
        } else {
            viewModelScope.launch {
                val preset = repository.preset(clientId)
                _state.update { current ->
                    if (preset == null) {
                        current.copy(loading = false, isNew = true)
                    } else {
                        current.copy(
                            name = preset.name,
                            steps = preset.steps,
                            isNew = false,
                            loading = false,
                        )
                    }
                }
            }
        }
    }

    private fun choice(layer: ContentLayer) =
        EditorChoice(key = layer.key, labelFa = layer.nameFa, labelEn = layer.nameEn)

    fun onName(value: String) = _state.update { it.copy(name = value) }

    /**
     * Appends a step. A spoken step is created with the first bundled key for its kind so the
     * new step is playable immediately — a step that needs a key nobody has is a step that
     * silently does nothing.
     */
    fun addStep(option: EditorStep) {
        val current = _state.value
        val step = when (option) {
            EditorStep.AYAH -> PresetStep.ayah()
            EditorStep.TRANSLATION -> current.translations.firstOrNull()
                ?.let { PresetStep.translation(it.key) }
            EditorStep.TAFSIR -> current.tafsirs.firstOrNull()
                ?.let { PresetStep.tafsir(it.key) }
            EditorStep.SILENCE -> PresetStep.silence(DEFAULT_SILENCE_MS)
        } ?: return
        _state.update { it.copy(steps = it.steps + step) }
    }

    fun removeStep(index: Int) = _state.update { current ->
        if (index !in current.steps.indices) current
        else current.copy(steps = current.steps.filterIndexed { i, _ -> i != index })
    }

    /** One more or one fewer repetition, clamped to what the player can honour. */
    fun changeRepeat(index: Int, delta: Int) = _state.update { current ->
        if (index !in current.steps.indices) {
            current
        } else {
            current.copy(
                steps = current.steps.mapIndexed { i, step ->
                    if (i != index) step
                    else step.copy(repeat = (step.repeat + delta).coerceIn(1, PresetStep.MAX_REPEAT))
                },
            )
        }
    }

    /** Which translation/tafsir this spoken step reads (the step's *content* choice). */
    fun changeStepKey(index: Int, key: String) = updateStep(index) { it.copy(textKey = key) }

    /** Which reciter performs this ayah step; null restores the run's default voice (D37). */
    fun changeStepReciter(index: Int, key: String?) =
        updateStep(index) { it.copy(reciterKey = key) }

    /** Which guya edition narrates this spoken step; null = auto-select, then TTS (D37). */
    fun changeStepAudio(index: Int, key: String?) =
        updateStep(index) { it.copy(audioEditionKey = key) }

    /** A silence sized to the verse's own tartil (D37); the declared gap stays the fallback. */
    fun togglePauseFromVerse(index: Int) =
        updateStep(index) { it.copy(pauseFromVerse = !it.pauseFromVerse) }

    /** Fixed gap of a silence step, in 250 ms steps, clamped to what the model allows. */
    fun changeGap(index: Int, delta: Int) = updateStep(index) {
        it.copy(gapMs = (it.gapMs + delta * 250).coerceIn(0, Preset.MAX_GAP_MS))
    }

    private fun updateStep(index: Int, edit: (PresetStep) -> PresetStep) = _state.update { current ->
        if (index !in current.steps.indices) current
        else current.copy(steps = current.steps.mapIndexed { i, step ->
            if (i == index) edit(step) else step
        })
    }

    fun save() {
        val current = _state.value
        if (!current.canSave) return
        _state.update { it.copy(saving = true) }

        viewModelScope.launch {
            if (clientId == null) {
                repository.create(name = current.name.trim(), steps = current.steps)
            } else {
                // Read back and edit through the repository, which owns the revision bump and the
                // last-write-wins stamp. Building the row here would risk a stale stamp — the
                // one mistake that looks successful locally and then loses to the server.
                val existing: Preset? = repository.preset(clientId)
                if (existing != null) {
                    repository.update(
                        existing.copy(
                            name = current.name.trim().ifBlank { existing.name },
                            steps = current.steps,
                        ),
                    )
                }
            }
            _state.update { it.copy(saving = false, finished = true) }
        }
    }

    private companion object {
        /** Long enough to hear as a pause, short enough not to feel like a hang. */
        const val DEFAULT_SILENCE_MS = 1_000
    }
}
