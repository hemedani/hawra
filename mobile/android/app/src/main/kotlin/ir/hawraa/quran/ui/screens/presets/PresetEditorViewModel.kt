package ir.hawraa.quran.ui.screens.presets

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import ir.hawraa.quran.data.media.MediaCatalogueRepository
import ir.hawraa.quran.data.quran.ContentPackRepository
import ir.hawraa.quran.data.quran.QuranContentRepository
import ir.hawraa.quran.data.quran.RecitationRepository
import ir.hawraa.quran.data.repository.PresetRepository
import ir.hawraa.quran.domain.media.MediaContentType
import ir.hawraa.quran.domain.preset.Preset
import ir.hawraa.quran.domain.preset.PresetMode
import ir.hawraa.quran.domain.preset.PresetStep
import ir.hawraa.quran.domain.preset.PresetStepKind
import ir.hawraa.quran.domain.quran.ContentLayer
import ir.hawraa.quran.domain.quran.ContentPackEntry
import ir.hawraa.quran.domain.quran.LayerKind
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * A selectable choice in the editor: a layer key, a reciter key, an audio edition key.
 *
 * [available] is false for a written pack the device has not installed yet — the editor offers an
 * inline download for it (plan 10 MD5), and a step is never created for it until it becomes available.
 */
data class EditorChoice(
    val key: String,
    val labelFa: String,
    val labelEn: String = "",
    val available: Boolean = true,
)

data class PresetEditorUiState(
    val name: String = "",
    val description: String = "",
    /** Automatic (a recipe) or manual (the reader recites and marks). */
    val mode: PresetMode = PresetMode.AUTOMATIC,
    val steps: List<PresetStep> = emptyList(),
    /**
     * The voice this preset pins for itself (round 15, D124); null = the reader's current voice.
     *
     * Shared by both modes: an automatic run sounds in it (per-step pins still win), and a manual
     * session *becomes* it, because a manual pattern plays nothing of its own and the reader's own
     * play taps must use the voice the pattern names.
     */
    val reciterKey: String? = null,
    val isNew: Boolean = true,
    val loading: Boolean = true,
    val saving: Boolean = false,
    val finished: Boolean = false,
    /** Translations the reader can use or fetch: bundled/installed first, then downloadable packs. */
    val translations: List<EditorChoice> = emptyList(),
    /** Tafsirs, same availability rule as [translations]. */
    val tafsirs: List<EditorChoice> = emptyList(),
    /** Per-ayah reciters an ayah step can pin (plan 03 D37). */
    val reciters: List<EditorChoice> = emptyList(),
    /** Verified guya editions a spoken step can pin, keyed by the text they narrate. */
    val audioByTextureKey: Map<String, List<EditorChoice>> = emptyMap(),
    /** Text keys with *any* verified audio — drives the audio/text rail hint. */
    val audioKeys: Set<String> = emptySet(),
    /** The written pack being installed or removed right now, or null. */
    val busyPack: String? = null,
    /** When a NEW preset was just created, its clientId (so a caller can activate it); null otherwise. */
    val createdClientId: String? = null,
    /** A pack install/remove failed — the screen shows a generic, localized line, not the raw error. */
    val packFailed: Boolean = false,
) {
    /**
     * A preset with no name cannot recite anything. A **manual** preset needs no recipe — the
     * reader recites and the app only records — so the recipe requirement applies to automatic
     * mode alone (D111). Its arrangement is optional too: a pattern that arranges nothing is
     * "recite from the page as it is, in this voice", which is a legitimate way to recite.
     */
    val canSave: Boolean
        get() = !loading && !saving && name.isNotBlank() &&
            (mode.isManual || steps.any { it.isPlayable })

    val playable: List<PresetStep> get() = steps.filter { it.isPlayable }

    /**
     * The **arrangement** the manual editor edits: the indices of the text steps inside [steps]
     * (round 15, D124).
     *
     * Indices, not a copied list, because the arrangement is not a second field — it *is* the text
     * steps of the same list. A manual preset may still carry the ayah/silence steps of the recipe
     * it was switched from (D111: a mode switch is never destructive), and the editor must leave
     * them exactly where they are while the reader reorders the panes around them.
     */
    val arrangementIndices: List<Int>
        get() = steps.indices.filter { steps[it].arrangesPage }

    val arrangement: List<PresetStep> get() = steps.filter { it.arrangesPage }

    /**
     * Appends a **pane** to the arrangement, using the first key of that kind the device can
     * actually show. Returns `this` for a kind that arranges nothing (an ayah, a silence) or when
     * no layer of that kind is available — a new row must never be an empty pane.
     */
    fun withLayer(kind: PresetStepKind): PresetEditorUiState {
        if (kind == PresetStepKind.AYAH || kind == PresetStepKind.SILENCE) return this
        val key = if (kind == PresetStepKind.TAFSIR) {
            tafsirs.firstOrNull { it.available }?.key
        } else {
            translations.firstOrNull { it.available }?.key
        } ?: return this
        val step = if (kind == PresetStepKind.TAFSIR) PresetStep.tafsir(key) else PresetStep.translation(key)
        return copy(steps = steps + step)
    }

    /**
     * Moves one pane one place up or down **among the panes**, not in the raw step list.
     *
     * The two differ whenever the pattern was switched from automatic: its ayah and silence steps
     * stay in the list (D111) but are not rows here. Swapping the two entries in the full list —
     * the pane and its nearest pane neighbour — keeps those untouched steps anchored while the
     * visible order changes, which is the only order the reader can see.
     */
    fun movedLayer(index: Int, delta: Int): PresetEditorUiState {
        val panes = arrangementIndices
        val position = panes.indexOf(index)
        val target = position + delta
        if (position < 0 || target !in panes.indices) return this
        val other = panes[target]
        val reordered = steps.toMutableList()
        val moved = reordered[index]
        reordered[index] = reordered[other]
        reordered[other] = moved
        return copy(steps = reordered)
    }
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
    private val contentRepository: QuranContentRepository,
    private val packs: ContentPackRepository,
    private val recitationRepository: RecitationRepository,
    private val mediaCatalogue: MediaCatalogueRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val clientId: String? = savedStateHandle.get<String>("clientId")?.takeIf { it.isNotBlank() }

    private val _state = MutableStateFlow(PresetEditorUiState(isNew = clientId == null))
    val state: StateFlow<PresetEditorUiState> = _state.asStateFlow()

    /** The catalogue's downloadable written packs, kept so an install can be retried without reload. */
    private var packCatalogue: List<ContentPackEntry> = emptyList()

    init {
        viewModelScope.launch {
            packCatalogue = packs.catalogue()
            loadContent(recitationRepository, mediaCatalogue)
        }
        open(clientId)
    }

    /**
     * (Re)points this editor at a preset without creating a second view model.
     *
     * The Settings preset sheet morphs between its list and its editor in one surface, so the
     * editor has to be reusable: `null` starts a fresh pattern, an id loads that pattern. Keeping
     * the already-loaded choice lists means switching rows does not refetch the whole catalogue.
     */
    fun open(id: String?) {
        viewModelScope.launch {
            if (id == null) {
                _state.update { current ->
                    current.copy(
                        name = "",
                        description = "",
                        mode = PresetMode.AUTOMATIC,
                        steps = emptyList(),
                        reciterKey = null,
                        isNew = true,
                        loading = false,
                        saving = false,
                        finished = false,
                        createdClientId = null,
                        packFailed = false,
                    )
                }
                return@launch
            }
            _state.update { it.copy(loading = true, isNew = false, finished = false) }
            val preset = repository.preset(id)
            _state.update { current ->
                if (preset == null) {
                    current.copy(loading = false, isNew = true, createdClientId = null)
                } else {
                    current.copy(
                        name = preset.name,
                        description = preset.description.orEmpty(),
                        mode = preset.mode,
                        steps = preset.steps,
                        reciterKey = preset.reciterKey,
                        isNew = false,
                        loading = false,
                        saving = false,
                        finished = false,
                        createdClientId = null,
                        packFailed = false,
                    )
                }
            }
        }
    }

    /**
     * (Re)builds the editor's content-derived choices. Called once at start and again after a pack
     * install/remove, so a freshly downloaded translation becomes selectable without leaving the
     * screen — the merged content is the same source the reader and the rail use.
     */
    private suspend fun loadContent(
        recitationRepository: RecitationRepository,
        mediaCatalogue: MediaCatalogueRepository,
    ) {
        val content = contentRepository.content()
        val catalog = recitationRepository.catalog()
        val editions = mediaCatalogue.cached().filter { it.isVerified }
        val installedKeys = packs.installedNow()
        // Bundled + installed layers are available; a catalogue pack that is not installed is offered
        // for inline download (plan 10 MD5), never as a step until it lands.
        val availableKeys = content.layers.map { it.key }.toSet()
        val translations = buildChoices(LayerKind.TRANSLATION, content, availableKeys, installedKeys)
        val tafsirs = buildChoices(LayerKind.TAFSIR, content, availableKeys, installedKeys)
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

    /**
     * The choices for one layer kind: every bundled/installed layer (available) followed by the
     * catalogue packs of that kind the device has not installed (unavailable, downloadable). A key
     * already present as a bundled/installed layer is not repeated from the catalogue.
     */
    private fun buildChoices(
        kind: LayerKind,
        content: ir.hawraa.quran.domain.quran.QuranContent,
        availableKeys: Set<String>,
        installedKeys: Set<String>,
    ): List<EditorChoice> {
        val out = ArrayList<EditorChoice>()
        content.layers.filter { it.kind == kind }.forEach { out += choice(it, available = true) }
        packCatalogue.filter { it.kind == kind }.forEach { entry ->
            if (entry.key in availableKeys || entry.key in installedKeys) return@forEach
            out += EditorChoice(entry.key, entry.nameFa, entry.nameEn, available = false)
        }
        return out
    }

    private fun choice(layer: ContentLayer, available: Boolean = true) =
        EditorChoice(key = layer.key, labelFa = layer.nameFa, labelEn = layer.nameEn, available = available)

    /**
     * Installs a written pack inline (plan 10 MD5). On success the merged content is re-read so the
     * translation becomes a selectable chip; on failure a generic flag is raised — the raw io/HTTP
     * text is English and must not leak into the Persian UI.
     */
    fun downloadPack(key: String) {
        if (_state.value.busyPack != null) return
        val entry = packCatalogue.firstOrNull { it.key == key } ?: return
        _state.update { it.copy(busyPack = key, packFailed = false) }
        viewModelScope.launch {
            val result = packs.download(entry)
            _state.update { it.copy(busyPack = null) }
            if (result.isSuccess) loadContent(recitationRepository, mediaCatalogue)
            else _state.update { it.copy(packFailed = true) }
        }
    }

    fun removePack(key: String) {
        if (_state.value.busyPack != null) return
        _state.update { it.copy(busyPack = key, packFailed = false) }
        viewModelScope.launch {
            packs.remove(key)
            _state.update { it.copy(busyPack = null) }
            loadContent(recitationRepository, mediaCatalogue)
        }
    }

    fun onName(value: String) = _state.update { it.copy(name = value) }

    /** The optional note under the name. */
    fun onDescription(value: String) = _state.update {
        it.copy(description = value.take(MAX_DESCRIPTION))
    }

    /**
     * The voice the pattern pins for itself (round 15, D124); null = "whatever I am using".
     *
     * Offered in **both** modes. In automatic mode it is the run's default voice — a per-step
     * `reciterKey` still overrides it, exactly as [PresetStep] documents. In manual mode it is the
     * only place a voice can come from, because there is no step for the reader's own play taps to
     * inherit one from.
     */
    fun onReciter(key: String?) = _state.update { it.copy(reciterKey = key) }

    /**
     * Switches the pattern's mode. The step list is **kept** when moving to manual: the reader may
     * be trying the other mode, and throwing away a recipe they wrote would make the choice
     * destructive. Playback ignores steps in manual mode, so a kept recipe is never played — and
     * its text steps *become* the arrangement the page shows while the reader recites (D124).
     */
    fun onMode(mode: PresetMode) = _state.update { it.copy(mode = mode) }

    /**
     * Appends a step. A spoken step is created with the first bundled key for its kind so the
     * new step is playable immediately — a step that needs a key nobody has is a step that
     * silently does nothing.
     */
    fun addStep(option: EditorStep) {
        val current = _state.value
        val step = when (option) {
            EditorStep.AYAH -> PresetStep.ayah()
            EditorStep.TRANSLATION -> current.translations.firstOrNull { it.available }
                ?.let { PresetStep.translation(it.key) }
            EditorStep.TAFSIR -> current.tafsirs.firstOrNull { it.available }
                ?.let { PresetStep.tafsir(it.key) }
            EditorStep.SILENCE -> PresetStep.silence(DEFAULT_SILENCE_MS)
        } ?: return
        _state.update { it.copy(steps = it.steps + step) }
    }

    fun removeStep(index: Int) = _state.update { current ->
        if (index !in current.steps.indices) current
        else current.copy(steps = current.steps.filterIndexed { i, _ -> i != index })
    }

    /**
     * Appends a **pane** to a manual pattern's arrangement (round 15, D124).
     *
     * Only the two display kinds are offered: a manual pattern plays nothing, so a "verse" step
     * would say nothing the page does not already show, and a silence has no meaning at all when
     * the reader is the one keeping time. See [PresetEditorUiState.withLayer].
     */
    fun addLayer(kind: PresetStepKind) = _state.update { it.withLayer(kind) }

    /** Moves one pane one place up or down among the panes; see [PresetEditorUiState.movedLayer]. */
    fun moveLayer(index: Int, delta: Int) = _state.update { it.movedLayer(index, delta) }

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
                val created = repository.create(
                    name = current.name.trim(),
                    steps = current.steps,
                    description = current.description.trim().ifBlank { null },
                    mode = current.mode,
                    reciterKey = current.reciterKey,
                )
                _state.update { it.copy(createdClientId = created.clientId) }
            } else {
                // Read back and edit through the repository, which owns the revision bump and the
                // last-write-wins stamp. Building the row here would risk a stale stamp — the
                // one mistake that looks successful locally and then loses to the server.
                val existing: Preset? = repository.preset(clientId)
                if (existing != null) {
                    repository.update(
                        existing.copy(
                            name = current.name.trim().ifBlank { existing.name },
                            description = current.description.trim().ifBlank { null },
                            mode = current.mode,
                            steps = current.steps,
                            reciterKey = current.reciterKey,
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

        /** A description is a note under a name, not a second screen. */
        const val MAX_DESCRIPTION = 200
    }
}
