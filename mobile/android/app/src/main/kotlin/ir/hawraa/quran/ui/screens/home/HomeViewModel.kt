package ir.hawraa.quran.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import ir.hawraa.quran.data.quran.QuranContentRepository
import ir.hawraa.quran.data.repository.PresetRepository
import ir.hawraa.quran.data.repository.PresetSittingRepository
import ir.hawraa.quran.data.repository.SessionResumer
import ir.hawraa.quran.data.repository.SettingsRepository
import ir.hawraa.quran.domain.preset.Preset
import ir.hawraa.quran.domain.quran.QuranContent
import ir.hawraa.quran.domain.quran.VerseOfDay
import ir.hawraa.quran.ui.screens.history.HistoryRow
import ir.hawraa.quran.ui.screens.history.toHistoryRow
import ir.hawraa.quran.ui.screens.reader.MushafAtlas
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * One verse as Home draws it: the scripture itself, where it sits, and how to open it.
 *
 * [page] is the **printed** mushaf page for the label; [pageIndex] is the 0-based list index the
 * reader route takes. Keeping both means neither call site has to remember the off-by-one.
 */
data class HomeVerse(
    val surah: Int,
    val ayah: Int,
    val surahNameFa: String,
    val surahNameEn: String,
    val page: Int,
    val pageIndex: Int,
    val textUthmani: String,
)

/**
 * One line under a pattern: the verse the reader stopped on.
 *
 * [row] is the sitting behind it, which is what the detail sheet is built from; it is **null** for
 * the first-run fallback, because a fresh install has no sitting to open — tapping that line starts
 * the pattern at the beginning of the book instead.
 */
data class RecentReading(
    val key: String,
    val verse: HomeVerse,
    val startedAt: Long,
    val row: HistoryRow?,
)

/** A pattern and the one or two verses it was last used on. */
data class PresetSection(
    val preset: Preset,
    val readings: List<RecentReading>,
)

data class HomeUiState(
    val isLoading: Boolean = true,
    val sections: List<PresetSection> = emptyList(),
    /** «آیهٔ روز» — the same verse for the whole day, a different one tomorrow. */
    val daily: HomeVerse? = null,
    /** The live deep-sea scene (plan 23); the setting defaults on. */
    val liveBackgroundEnabled: Boolean = true,
    /** The book indexed for Home's quick-move sheet; null until content loads. */
    val atlas: MushafAtlas? = null,
    /** The sitting whose detail sheet is open, if any. */
    val detail: HistoryRow? = null,
)

/**
 * The landing page: **one card per recitation pattern**, each carrying the verse the reader last
 * reached with it.
 *
 * This replaced a single "continue reading" card. The old card answered "where did I stop?" for
 * whoever stopped last, which on a device with three patterns is the wrong question: a reader who
 * recited by ear in the morning and by eye at night has two places to return to, and only one of
 * them was ever offered. The sections are the presets in the list's own order (default first), so
 * the card order is the reader's own order, not a second ranking invented here.
 *
 * Before anything has been recited every pattern falls back to the **basmala** — the first verse
 * of the book — so a fresh install shows a page of the Quran rather than three empty cards.
 *
 * The daily verse is a pure function of the date ([VerseOfDay]), so it survives recomposition,
 * rotation and a re-open unchanged.
 */
@HiltViewModel
class HomeViewModel @Inject constructor(
    presetRepository: PresetRepository,
    private val sittings: PresetSittingRepository,
    contentRepository: QuranContentRepository,
    settings: SettingsRepository,
    private val resumer: SessionResumer,
) : ViewModel() {

    /** The bundled content plus its quick-move index, built once per content load. */
    private data class LoadedContent(val quran: QuranContent, val atlas: MushafAtlas?)

    // The content repository caches its parse, so re-emitting on each collection is cheap.
    private val content = flow {
        val quran = contentRepository.content()
        emit(LoadedContent(quran, MushafAtlas.build(quran.pages, quran.surahs)))
    }

    /** The open sheet is UI state, not database state. */
    private val detail = MutableStateFlow<HistoryRow?>(null)

    init {
        // Seed the two shipped presets as soon as the app's first screen opens, so a fresh
        // install shows them on Home without having to visit the reader or the presets page first.
        viewModelScope.launch { presetRepository.ensureBuiltins() }
    }

    val state: StateFlow<HomeUiState> = combine(
        presetRepository.observePresets(),
        sittings.observeHistory(),
        content,
        settings.liveBackgroundEnabled,
        detail,
    ) { presets, history, loaded, liveBackground, openDetail ->
        val quran = loaded.quran
        val byPreset = history
            .filter { it.presetClientId != null }
            .groupBy { it.presetClientId!! }
        val firstVerse = quran.homeVerse(FIRST_SURAH, FIRST_AYAH)

        val sections = presets.map { preset ->
            val readings = byPreset[preset.clientId].orEmpty()
                .sortedByDescending { it.startedAt }
                .mapNotNull { sitting ->
                    quran.homeVerse(sitting.toSurah, sitting.toAyah)?.let { verse ->
                        RecentReading(
                            key = sitting.clientId,
                            verse = verse,
                            startedAt = sitting.startedAt,
                            row = sitting.toHistoryRow(quran),
                        )
                    }
                }
                .take(RECENT_PER_PRESET)
            // Nothing recited yet with this pattern: show the book's first verse, which is a real
            // page of scripture and a better invitation than an empty state.
            val filled = readings.ifEmpty {
                firstVerse?.let {
                    listOf(RecentReading("$FALLBACK_KEY${preset.clientId}", it, 0L, row = null))
                }.orEmpty()
            }
            PresetSection(preset = preset, readings = filled)
        }

        HomeUiState(
            isLoading = false,
            sections = sections,
            daily = VerseOfDay.pick(quran, LocalDate.now())?.let { quran.homeVerse(it.surah, it.ayah) },
            liveBackgroundEnabled = liveBackground,
            atlas = loaded.atlas,
            detail = openDetail,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(),
    )

    fun openDetail(row: HistoryRow) {
        detail.value = row
    }

    fun dismissDetail() {
        detail.value = null
    }

    /**
     * Continues [row] — the same contract History's sheet has, through the same resumer: the sound
     * it was heard in, the pattern that produced it, and the verse it reached.
     */
    fun resume(
        row: HistoryRow,
        fromStart: Boolean,
        onTarget: (page: Int, surah: Int, ayah: Int, presetClientId: String?) -> Unit,
    ) {
        viewModelScope.launch {
            val target = resumer.prepare(row.sitting, fromStart)
            onTarget(target.pageIndex, target.surah, target.ayah, target.presetClientId)
            detail.value = null
        }
    }

    /** Forgets one sitting the reader asked to drop from a card. */
    fun delete(row: HistoryRow) {
        viewModelScope.launch {
            sittings.delete(row.sitting.clientId)
            detail.value = null
        }
    }

    private companion object {
        /** A pattern shows its two newest sittings; three lines is a list, not an invitation. */
        const val RECENT_PER_PRESET = 2

        /** Al-Fātiḥa 1 — the basmala, and the first verse of the book. */
        const val FIRST_SURAH = 1
        const val FIRST_AYAH = 1

        /** Distinguishes a fallback line's key from a real sitting id in the same list. */
        const val FALLBACK_KEY = "first-verse:"
    }
}

/**
 * A verse with the names and page a card needs, or null when this book does not have it.
 *
 * The surah names come from the content, not from a table here, so a pack that renames a surah
 * renames it everywhere.
 */
private fun QuranContent.homeVerse(surah: Int, ayah: Int): HomeVerse? {
    val verse = verseAt(surah, ayah) ?: return null
    val index = pageIndexOf(surah, ayah) ?: return null
    return HomeVerse(
        surah = verse.surah,
        ayah = verse.ayah,
        surahNameFa = surahs[verse.surah]?.nameFa.orEmpty(),
        surahNameEn = surahs[verse.surah]?.nameEn.orEmpty(),
        page = pages[index].page,
        pageIndex = index,
        textUthmani = verse.textUthmani,
    )
}
