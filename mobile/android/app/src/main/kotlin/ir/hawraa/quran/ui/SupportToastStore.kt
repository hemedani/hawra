package ir.hawraa.quran.ui

import ir.hawraa.quran.data.repository.SettingsRepository
import ir.hawraa.quran.di.ApplicationScope
import ir.hawraa.quran.domain.Clock
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * The periodic support ask (plan 24).
 *
 * The shell owns it — one decision per process, the same way [ir.hawraa.quran.ui.recitation.NowPlayingStore]
 * owns the player — because the cadence is about the *app*, not about any screen. `ScreenFrame` only
 * observes [visible] and calls [dismiss]; it never reads the clock or the store itself.
 *
 * The cadence is a single persisted stamp (D1): [evaluate] shows the ask when it has never been shown or
 * the last appearance is older than [INTERVAL], and stamps *now* at that moment. Dismissing only hides it
 * for the running process, so the ask returns on a clean three-day rhythm whether or not the reader closes
 * it. The shell evaluates it for **every** reader who enters the app — signed-in and guest alike — so a
 * guest install is asked on the same cadence.
 */
@Singleton
class SupportToastStore @Inject constructor(
    private val settings: SettingsRepository,
    private val clock: Clock,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val _visible = MutableStateFlow(false)

    /** Whether the support banner is on screen. Every [ir.hawraa.quran.ui.components.ScreenFrame] shares this one flow. */
    val visible: StateFlow<Boolean> = _visible.asStateFlow()

    /** Guard so a launch decides once, even if the shell branch recomposes across navigation. */
    private var evaluated = false

    /**
     * Read the stamp and, if the window has elapsed, show the ask and record the appearance. Safe to call
     * repeatedly; only the first call per process acts.
     */
    fun evaluate() {
        if (evaluated) return
        evaluated = true
        scope.launch {
            val lastShown = settings.supportToastLastShown()
            val now = clock.nowMillis()
            if (lastShown == null || now - lastShown >= INTERVAL_MILLIS) {
                settings.setSupportToastLastShown(now)
                // A beat of air before the banner descends, so it reads as an arrival rather than a
                // first frame already sitting there. The entrance animation does the rest.
                delay(ENTER_DELAY_MILLIS)
                _visible.value = true
            }
        }
    }

    /** Hide the ask for the rest of this process. The three-day clock is untouched (D1). */
    fun dismiss() {
        _visible.value = false
    }

    companion object {
        /** The ask recurs at most once per three days. */
        const val INTERVAL_MILLIS = 3L * 24L * 60L * 60L * 1000L

        /** Air between the launch and the banner's descent. */
        const val ENTER_DELAY_MILLIS = 600L
    }
}
