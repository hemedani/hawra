package ir.hawraa.quran.ui

import androidx.compose.ui.geometry.Rect
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import ir.hawraa.quran.core.AppNotice
import ir.hawraa.quran.core.AppNotices
import ir.hawraa.quran.data.repository.AuthRepository
import ir.hawraa.quran.data.repository.SettingsRepository
import ir.hawraa.quran.domain.AppLanguage
import ir.hawraa.quran.domain.auth.AuthState
import ir.hawraa.quran.domain.quran.PlayUntilScope
import ir.hawraa.quran.ui.recitation.NowPlayingStore
import ir.hawraa.quran.ui.recitation.PlayerUi
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * The shell's only job is to hand the dock what it draws, forward what it presses, and say whether
 * the gate is open.
 *
 * It holds no state of its own: the player half is published by the reader, the transport commands
 * are bound by the reader, and the session belongs to [AuthRepository]. This is a thin, disposable
 * adapter — not a second owner of playback, and not a second owner of identity.
 */
@HiltViewModel
class ShellViewModel @Inject constructor(
    private val store: NowPlayingStore,
    authRepository: AuthRepository,
    private val settingsRepository: SettingsRepository,
    /** The periodic support ask (plan 24): the shell evaluates it once and hands it down to every frame. */
    val supportToast: SupportToastStore,
    notices: AppNotices = AppNotices(),
) : ViewModel() {

    /** Account/connection toasts, published from auth and mounted once by the shell. */
    val appNotices: Flow<AppNotice> = notices.messages

    val player: StateFlow<PlayerUi?> = store.state

    /** The app-wide player store, so the shell can mount the morphing sheet over its chrome. */
    val playerStore: NowPlayingStore get() = store

    /** Whether the full-screen player is open; the shell hides the dock while it is true. */
    val playerExpanded: StateFlow<Boolean> = store.expanded

    /** The mini-player's measured rect, published by the dock and consumed by the player morph. */
    val miniPlayerRect: StateFlow<Rect?> = store.miniPlayerRect

    /**
     * The dock's wave, separated from [player] so a once-a-second position tick never recomposes
     * the title row: only the wave leaf collects this flow.
     *
     * The position is a pull (the engine exposes no reactive clock), so this samples the store's
     * provider while subscribed. `WhileSubscribed` stops it as soon as the wave leaves composition.
     */
    val miniProgress: StateFlow<Float> = flow {
        while (true) {
            val (positionMs, durationMs) = store.positionProvider()
            emit(
                if (durationMs > 0) {
                    (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                },
            )
            delay(PROGRESS_TICK_MS)
        }
    }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), 0f)

    /** `Restoring` until the cached session is read, so the gate never flashes for a known user. */
    val authState: StateFlow<AuthState> = authRepository.state

    /**
     * Whether the first-launch tutorial has been dismissed.
     *
     * `null` is the pre-read state: the shell draws the canvas and nothing else rather than
     * flashing the gate (or the tutorial) before DataStore answers. `false` shows the tutorial
     * once; `true` is the ordinary app.
     */
    val onboardingSeen: StateFlow<Boolean?> = settingsRepository.onboardingSeen.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = null,
    )

    /** Whether the reader entered without an account; the gate stays open for a guest. */
    val guestMode: StateFlow<Boolean> = settingsRepository.guestMode.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = false,
    )

    /** The tutorial finished or was skipped: remember it so it never opens again. */
    fun completeOnboarding() {
        viewModelScope.launch { settingsRepository.setOnboardingSeen() }
    }

    /**
     * The tutorial's language pills also set the app's language: a reader who chose English in the
     * first minute should not be handed a Persian app a moment later.
     */
    fun setAppLanguage(language: AppLanguage) {
        viewModelScope.launch { settingsRepository.setAppLanguage(language) }
    }

    fun togglePlayPause() = store.toggle()

    fun nextAyah() = store.next()

    /** The mini-player's close: stop the sound, not just collapse the sheet. */
    fun stop() = store.stop()

    fun playUntil(scope: PlayUntilScope) = store.playUntil(scope)

    fun playPreset(clientId: String) = store.playPreset(clientId)

    fun exitPreset() = store.exitPreset()

    /** Tapping the mini-player asks the reader to show its full controls. */
    fun openControls() = store.openControls()

    /** The dock publishes its measured player half here so the sheet can morph out of it. */
    fun onMiniPlayerRect(rect: Rect) = store.setMiniPlayerRect(rect)

    private companion object {
        const val PROGRESS_TICK_MS = 1_000L
    }
}
