package ir.hawraa.quran.ui.screens.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import ir.hawraa.quran.data.quran.QuranContentRepository
import ir.hawraa.quran.data.repository.PresetSittingRepository
import ir.hawraa.quran.domain.Clock
import ir.hawraa.quran.domain.activity.ReadingVoyage
import ir.hawraa.quran.domain.activity.ReadingVoyageCalculator
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

/**
 * Everything the Voyage page draws (DESIGN.md §10.3.1).
 *
 * [voyage] is derived from the same sittings the History list draws, so the two can never
 * disagree; [surahNamesFa]/[surahNamesEn] resolve the top-surah list's names in the app language
 * without the screen touching the content repository.
 */
data class HistoryStatsUiState(
    val isLoading: Boolean = true,
    val voyage: ReadingVoyage = ReadingVoyage.Empty,
    val surahNamesFa: Map<Int, String> = emptyMap(),
    val surahNamesEn: Map<Int, String> = emptyMap(),
    val today: LocalDate = LocalDate.now(),
)

/**
 * The Voyage's ViewModel.
 *
 * It reads one stream — pattern sittings — and runs the pure [ReadingVoyageCalculator] on it. The
 * "today" it passes is taken from the injected [Clock] (not `LocalDate.now()`), so a test or a
 * screenshot fixture can pin the window and get a reproducible voyage.
 */
@HiltViewModel
class HistoryStatsViewModel @Inject constructor(
    presetSittings: PresetSittingRepository,
    contentRepository: QuranContentRepository,
    private val clock: Clock,
) : ViewModel() {

    // The content repository caches its parse, so re-emitting on each collection is cheap.
    private val content = flow { emit(contentRepository.content()) }

    val state: StateFlow<HistoryStatsUiState> = combine(
        presetSittings.observeHistory(),
        content,
    ) { sittings, quran ->
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(clock.nowMillis()).atZone(zone).toLocalDate()
        HistoryStatsUiState(
            isLoading = false,
            voyage = ReadingVoyageCalculator.of(sittings, today, zone),
            surahNamesFa = quran.surahs.mapValues { it.value.nameFa },
            surahNamesEn = quran.surahs.mapValues { it.value.nameEn },
            today = today,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HistoryStatsUiState(),
    )
}
