package ir.hawraa.quran.ui.screens.user

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import ir.hawraa.quran.data.repository.AuthRepository
import ir.hawraa.quran.data.repository.PresetRepository
import ir.hawraa.quran.data.repository.PresetSittingRepository
import ir.hawraa.quran.data.repository.SettingsRepository
import ir.hawraa.quran.domain.auth.Account
import ir.hawraa.quran.domain.auth.AuthState
import ir.hawraa.quran.domain.preset.PresetSitting
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Everything the user page draws: the account and the reader's own numbers. */
data class UserUiState(
    val auth: AuthState = AuthState.Restoring,
    val totalSessions: Int = 0,
    val totalSeconds: Int = 0,
    val pagesTouched: Int = 0,
    val streakDays: Int = 0,
    val presetsCount: Int = 0,
    val signingOut: Boolean = false,
) {
    val account: Account? get() = (auth as? AuthState.SignedIn)?.account
}

/**
 * The user page: who is signed in, and what the device knows about their reading.
 *
 * The account itself comes from [AuthRepository] (the same single owner the gate and the shell
 * read); the numbers come from the finished pattern sittings and the preset list, so the page
 * cannot drift from History. Signing out goes through the repository, which clears the session
 * and flips the shell back to the gate.
 */
@HiltViewModel
class UserViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    presetSittings: PresetSittingRepository,
    presetRepository: PresetRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val signingOut = MutableStateFlow(false)

    val state: StateFlow<UserUiState> = combine(
        authRepository.state,
        presetSittings.observeHistory(),
        presetRepository.observePresets(),
        signingOut,
    ) { auth, sittings, presets, out ->
        UserUiState(
            auth = auth,
            totalSessions = sittings.size,
            totalSeconds = sittings.sumOf { it.activeSec },
            pagesTouched = sittings.sumOf(::pagesOf),
            streakDays = streakDays(sittings.map { it.startedAt }),
            presetsCount = presets.size,
            signingOut = out,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UserUiState(),
    )

    fun signOut() {
        if (signingOut.value) return
        viewModelScope.launch {
            signingOut.value = true
            settingsRepository.setGuestMode(false)
            authRepository.signOut()
            signingOut.value = false
        }
    }

    private companion object {
        fun pagesOf(sitting: PresetSitting): Int {
            val from = sitting.fromPage ?: return 0
            val to = sitting.toPage ?: return 1
            return (to - from + 1).coerceAtLeast(1)
        }

        /** Consecutive days with history, ending today (or yesterday, before today's first sitting). */
        fun streakDays(startedAt: List<Long>): Int {
            if (startedAt.isEmpty()) return 0
            val zone = ZoneId.systemDefault()
            val days = startedAt.mapTo(HashSet()) {
                Instant.ofEpochMilli(it).atZone(zone).toLocalDate()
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
}
