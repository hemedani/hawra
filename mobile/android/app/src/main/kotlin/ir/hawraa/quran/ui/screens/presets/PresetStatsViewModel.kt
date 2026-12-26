package ir.hawraa.quran.ui.screens.presets

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import ir.hawraa.quran.data.quran.QuranContentRepository
import ir.hawraa.quran.data.repository.PresetProgressRepository
import ir.hawraa.quran.data.repository.PresetRepository
import ir.hawraa.quran.data.repository.PresetSittingRepository
import ir.hawraa.quran.domain.preset.PresetMode
import ir.hawraa.quran.domain.preset.PresetStatistics
import ir.hawraa.quran.domain.preset.PresetStatisticsCalculator
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

/**
 * The preset a statistics page is scoped to (DESIGN.md §10.6.1).
 *
 * Null on the all-presets page (opened from the presets page). Present on the single-preset page
 * opened from a History item, where every chart shows only that preset's own numbers.
 */
data class PresetStatsScope(
    val clientId: String,
    val name: String,
    val mode: PresetMode,
    val archived: Boolean,
)

/**
 * Everything the preset statistics page draws (DESIGN.md §10.6.1).
 *
 * [stats] is folded from the coverage ledger — or, for a manual preset, which never writes the
 * ledger, from its recorded sittings ([derivedFromSittings]) — so the page and the presets page
 * can never disagree; [surahNamesFa]/[surahNamesEn] resolve the top-surah, verse and juz labels
 * without the screen touching the content repository. [scope] is the preset the page is limited
 * to, or null when the page covers every preset.
 */
data class PresetStatsUiState(
    val isLoading: Boolean = true,
    val stats: PresetStatistics = PresetStatistics.Empty,
    val surahNamesFa: Map<Int, String> = emptyMap(),
    val surahNamesEn: Map<Int, String> = emptyMap(),
    val scope: PresetStatsScope? = null,
    /** True when [stats] was built from the preset's sittings because it has no ledger rows. */
    val derivedFromSittings: Boolean = false,
)

/**
 * The statistics page's ViewModel.
 *
 * It reads four streams — every preset (archived ones included, so old coverage keeps its
 * name), the whole per-ayah coverage ledger, the history sittings, and the bundled Quran content
 * for surah names — and runs the pure [PresetStatisticsCalculator] on each emission. Nothing is
 * stored; the statistics are derived on every change, exactly like the Voyage page inside History.
 *
 * The route's optional `preset` argument ([PRESET_ARG]) scopes the fold to one preset: the
 * single-preset page opened from a History item reads only that preset's rows, so its ring,
 * repeat tiers, verse list and surah skyline are that preset's own numbers and never another
 * preset's coverage. A manual preset never writes the ledger (nothing plays, so no cue finishes),
 * so when a scoped preset has **no ledger rows** its statistics are built from its completed
 * sittings instead ([PresetStatisticsCalculator.fromSittings]) — the History records are the only
 * record of a manual recitation, and every History item is entitled to its statistics page.
 */
@HiltViewModel
class PresetStatsViewModel @Inject constructor(
    presets: PresetRepository,
    progress: PresetProgressRepository,
    sittings: PresetSittingRepository,
    contentRepository: QuranContentRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val scopedId: String? = savedStateHandle.get<String>(PRESET_ARG)?.takeIf { it.isNotBlank() }

    // The content repository caches its parse, so re-emitting on each collection is cheap.
    private val content = flow { emit(contentRepository.content()) }

    val state: StateFlow<PresetStatsUiState> = combine(
        presets.observeAllPresets(),
        progress.observeLedger(),
        sittings.observeHistory(),
        content,
    ) { allPresets, ledger, history, quran ->
        val scopedId = this.scopedId
        val stats: PresetStatistics
        var derivedFromSittings = false
        val scopedPreset = scopedId?.let { id -> allPresets.firstOrNull { it.clientId == id } }
        val scopedSittings = scopedId?.let { id -> history.filter { it.presetClientId == id } }.orEmpty()
        val snapshot = scopedSittings.maxByOrNull { it.startedAt }

        if (scopedId == null) {
            stats = PresetStatisticsCalculator.of(allPresets, ledger)
        } else if (ledger.any { it.presetClientId == scopedId }) {
            stats = PresetStatisticsCalculator.forPreset(allPresets, ledger, scopedId)
        } else if (scopedSittings.isNotEmpty()) {
            // No ledger rows for this preset (a manual preset, or one that never had a coverage
            // sync): its completed sittings are the record of what was recited with it.
            derivedFromSittings = true
            stats = PresetStatisticsCalculator.fromSittings(scopedPreset, scopedSittings, scopedId)
        } else {
            stats = PresetStatisticsCalculator.forPreset(allPresets, ledger, scopedId)
        }

        PresetStatsUiState(
            isLoading = false,
            stats = stats,
            surahNamesFa = quran.surahs.mapValues { it.value.nameFa },
            surahNamesEn = quran.surahs.mapValues { it.value.nameEn },
            scope = scopedId?.let { id ->
                PresetStatsScope(
                    clientId = id,
                    // A deleted preset (gone from the table) still names itself from its newest
                    // sitting's snapshot, so the page never reads "Untitled preset" for a record
                    // the reader is looking at.
                    name = scopedPreset?.name ?: snapshot?.presetName.orEmpty(),
                    mode = scopedPreset?.mode ?: snapshot?.mode ?: PresetMode.AUTOMATIC,
                    archived = scopedPreset?.isArchived ?: (snapshot != null),
                )
            },
            derivedFromSittings = derivedFromSittings,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PresetStatsUiState(),
    )

    companion object {
        /** The optional navigation argument that scopes the page to one preset. */
        const val PRESET_ARG = "preset"
    }
}
