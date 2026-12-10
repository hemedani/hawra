package ir.hawraa.quran.ui.screens.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import ir.hawraa.quran.data.audio.AudioEffectsRepository
import ir.hawraa.quran.data.quran.QuranContentRepository
import ir.hawraa.quran.data.repository.PresetRepository
import ir.hawraa.quran.data.repository.PresetSittingRepository
import ir.hawraa.quran.data.repository.SettingsRepository
import ir.hawraa.quran.domain.audio.PlaybackConditions
import ir.hawraa.quran.domain.preset.PresetMode
import ir.hawraa.quran.domain.preset.PresetSitting
import ir.hawraa.quran.domain.recitation.PlaybackSpeed
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The unfiltered segment: every row, whatever pattern produced it. */
const val ALL_SEGMENT = "all"

/**
 * One pattern the history can be filtered by (round 11, D116).
 *
 * [key] is `all` for the unfiltered list and otherwise the preset's client id; [mode] is null for
 * `all` and for a preset that no longer exists (its rows still show under its snapshot name).
 */
data class HistorySegment(
    val key: String,
    val label: String?,
    val mode: PresetMode?,
    val count: Int,
)

/** One row of the history list, already resolved for display. */
data class HistoryRow(
    val key: String,
    val surahNameFa: String,
    val surahNameEn: String,
    val ayahSpan: String,
    val startedAt: Long,
    val durationSec: Int,
    val completed: Boolean,
    val marked: Boolean,
    val mode: PresetMode,
    val presetName: String?,
    val conditions: PlaybackConditions?,
    val reciterName: String?,
    val speed: Float,
    val fromSurah: Int,
    val fromAyah: Int,
    val toSurah: Int,
    val toAyah: Int,
    val fromPage: Int?,
    val toPage: Int?,
    val pages: Int,
    /** The full sitting, for resume/delete. */
    val sitting: PresetSitting,
)

data class HistoryDay(
    val day: LocalDate,
    val durationSec: Int,
    val rows: List<HistoryRow>,
)

data class HistoryUiState(
    val isLoading: Boolean = true,
    val segments: List<HistorySegment> = emptyList(),
    val selected: String = ALL_SEGMENT,
    val days: List<HistoryDay> = emptyList(),
    val totalSeconds: Int = 0,
    val pagesTouched: Int = 0,
    val streakDays: Int = 0,
    val totalSessions: Int = 0,
    /** The row whose detail sheet is open, if any. */
    val detail: HistoryRow? = null,
) {
    val isEmpty: Boolean get() = !isLoading && days.isEmpty()
}

/**
 * History, segmented by **recitation pattern** (round 11, D116).
 *
 * It reads **one** stream: pattern sittings (`preset_sessions`). Browsing the mushaf is not
 * history — opening a page is not a recitation, and filing a row for it is what filled the list
 * with items nobody asked for (D121). A row exists only where a pattern was actually used to its
 * end: an automatic recipe played through, or a manual session the reader closed with a mark.
 *
 * The segments are the patterns that actually have history — an empty preset is not offered as a
 * filter, because a filter that answers "nothing" is a dead end.
 *
 * The row is a *snapshot*: name, mode and sound are what they were when it was heard, so renaming
 * a preset or changing the ambient bed never rewrites the past.
 */
@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val presetSittings: PresetSittingRepository,
    private val presetRepository: PresetRepository,
    private val settings: SettingsRepository,
    private val audioEffects: AudioEffectsRepository,
    contentRepository: QuranContentRepository,
) : ViewModel() {

    // The content repository caches its parse, so re-emitting on each collection is cheap.
    private val content = flow { emit(contentRepository.content()) }

    /** UI choices that are not derived from the database: the active segment and the open sheet. */
    private data class Controls(val selected: String = ALL_SEGMENT, val detail: HistoryRow? = null)

    private val controls = kotlinx.coroutines.flow.MutableStateFlow(Controls())

    private val rows = combine(
        presetSittings.observeHistory(),
        content,
    ) { sittings, quran ->
        sittings.map { it.toRow(quran) }.sortedByDescending { it.startedAt }
    }

    val state: StateFlow<HistoryUiState> = combine(
        rows,
        presetRepository.observePresets(),
        controls,
    ) { all, presets, control ->
        // A pattern is offered when it has history. The name and mode come from the newest sitting
        // that used it, so a deleted preset still names its segment; a live preset's current name
        // wins, because a rename should be reflected in the filter.
        val byId = presets.associateBy { it.clientId }
        val segments = buildList {
            add(HistorySegment(ALL_SEGMENT, null, null, all.size))
            all.filter { it.sitting.presetClientId != null }
                .groupBy { it.sitting.presetClientId!! }
                .map { (id, list) ->
                    val newest = list.maxBy { it.startedAt }
                    val live = byId[id]
                    HistorySegment(
                        key = id,
                        label = live?.name ?: newest.presetName ?: id,
                        mode = live?.mode ?: newest.mode,
                        count = list.size,
                    )
                }
                .sortedByDescending { segment ->
                    all.first { it.sitting.presetClientId == segment.key }.startedAt
                }
                .forEach(::add)
        }
        // A segment that lost its last row (the reader deleted it) falls back to "all" rather than
        // showing an empty screen under a filter that no longer exists.
        val selected = control.selected.takeIf { key -> segments.any { it.key == key } } ?: ALL_SEGMENT
        val visible = if (selected == ALL_SEGMENT) {
            all
        } else {
            all.filter { it.sitting.presetClientId == selected }
        }
        HistoryUiState(
            isLoading = false,
            segments = segments,
            selected = selected,
            days = byDay(visible),
            totalSeconds = visible.sumOf { it.durationSec },
            pagesTouched = visible.sumOf { it.pages },
            streakDays = streakDays(visible),
            totalSessions = visible.size,
            detail = control.detail,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HistoryUiState(),
    )

    fun select(segment: String) {
        controls.value = controls.value.copy(selected = segment)
    }

    fun openDetail(row: HistoryRow) {
        controls.value = controls.value.copy(detail = row)
    }

    fun dismissDetail() {
        controls.value = controls.value.copy(detail = null)
    }

    /**
     * Continues [row]: restores the sound it was heard in and the pattern that produced it, then
     * reports where the reader should land — and **which pattern to resume**.
     *
     * [fromStart] replays the session's opening verse; otherwise it resumes at the point it
     * reached. Both are a **new** sitting — the old row is history and is never mutated, which is
     * the same rule that keeps play/pause from creating rows.
     *
     * The reader does the rest: an automatic pattern starts playing from the verse, a manual one
     * opens a session and offers its bar. That is the whole point of "continue from here" — landing
     * on the page without the pattern would just be reading.
     */
    fun resume(
        row: HistoryRow,
        fromStart: Boolean,
        onTarget: (page: Int, surah: Int, ayah: Int, presetClientId: String?) -> Unit,
    ) {
        viewModelScope.launch {
            val sitting = row.sitting
            val conditions = sitting.conditions
            audioEffects.setVolume(conditions.volume)
            if (conditions.ambientTone == PlaybackConditions.NO_TONE) {
                audioEffects.setToneLevel(0)
            } else {
                audioEffects.setTone(conditions.ambientTone)
                audioEffects.setToneLevel(conditions.ambientLevel)
            }
            audioEffects.setEnhancer(
                enabled = conditions.enhancerEnabled,
                boostDb = conditions.enhancerBoostDb,
                bassDb = conditions.enhancerBassDb,
                trebleDb = conditions.enhancerTrebleDb,
            )
            settings.setReciter(sitting.reciterKey)
            settings.setPlaybackSpeed(PlaybackSpeed.fromValue(sitting.speed))
            val preset = sitting.presetClientId?.let { id -> presetRepository.preset(id) }
            // Both modes arrange the page (round 15, D124): an automatic pattern through its
            // recipe, a manual one through its arrangement. A pattern that arranges nothing is
            // skipped — restoring it would blank the translations the reader is reading.
            if (preset != null && (!preset.mode.isManual || preset.hasArrangement)) {
                settings.setLayoutPreset(preset.clientId)
            }

            val surah = if (fromStart) row.fromSurah else row.toSurah
            val ayah = if (fromStart) row.fromAyah else row.toAyah
            val page = if (fromStart) row.fromPage else row.toPage
            // A deleted pattern cannot be resumed: it has no recipe any more, so the reader is
            // taken to the place and the pattern is simply not re-activated.
            onTarget(page ?: 0, surah, ayah, preset?.clientId)
            controls.value = controls.value.copy(detail = null)
        }
    }

    fun delete(row: HistoryRow) {
        viewModelScope.launch {
            presetSittings.delete(row.sitting.clientId)
            controls.value = controls.value.copy(detail = null)
        }
    }

    // ---- mapping ---------------------------------------------------------------

    private fun PresetSitting.toRow(quran: ir.hawraa.quran.domain.quran.QuranContent): HistoryRow {
        val span = ayahSpan(fromSurah, fromAyah, toSurah, toAyah)
        return HistoryRow(
            key = clientId,
            surahNameFa = quran.surahs[fromSurah]?.nameFa ?: fromSurah.toString(),
            surahNameEn = quran.surahs[fromSurah]?.nameEn ?: fromSurah.toString(),
            ayahSpan = span,
            startedAt = startedAt,
            durationSec = activeSec,
            completed = completed,
            marked = markedManually,
            mode = mode,
            presetName = presetName,
            conditions = conditions,
            reciterName = reciterName,
            speed = speed,
            fromSurah = fromSurah,
            fromAyah = fromAyah,
            toSurah = toSurah,
            toAyah = toAyah,
            fromPage = fromPage,
            toPage = toPage,
            pages = pageCount(fromPage, toPage),
            sitting = this,
        )
    }

    /** `۵–۷` inside one surah, `۱:۱–۲:۵` across two, a single verse as `۵`. */
    private fun ayahSpan(fromSurah: Int, fromAyah: Int, toSurah: Int, toAyah: Int): String = when {
        fromSurah == toSurah && fromAyah == toAyah -> "$toAyah"
        fromSurah == toSurah -> "$fromAyah\u2013$toAyah"
        else -> "$fromSurah:$fromAyah\u2013$toSurah:$toAyah"
    }

    private fun pageCount(fromPage: Int?, toPage: Int?): Int {
        val a = fromPage ?: return 0
        val b = toPage ?: return 1
        return (b - a + 1).coerceAtLeast(1)
    }

    private fun byDay(rows: List<HistoryRow>): List<HistoryDay> {
        val zone = ZoneId.systemDefault()
        return rows.groupBy { row ->
            Instant.ofEpochMilli(row.startedAt).atZone(zone).toLocalDate()
        }.entries
            .sortedByDescending { it.key }
            .map { (day, list) ->
                HistoryDay(
                    day = day,
                    durationSec = list.sumOf { it.durationSec },
                    rows = list.sortedByDescending { it.startedAt },
                )
            }
    }

    /** Consecutive days with history, ending today (or yesterday, before today's first session). */
    private fun streakDays(rows: List<HistoryRow>): Int {
        if (rows.isEmpty()) return 0
        val zone = ZoneId.systemDefault()
        val days = rows.mapTo(HashSet()) {
            Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate()
        }
        val today = LocalDate.now(zone)
        var cursor = if (today in days) today else today.minusDays(1)
        if (cursor !in days) return 0
        var streak = 0
        while (cursor in days) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }
}
