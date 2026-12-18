package ir.hawraa.quran

import android.app.Application
import ir.hawraa.quran.domain.auth.Account
import ir.hawraa.quran.domain.auth.AuthState
import ir.hawraa.quran.ui.appShellVisible
import ir.hawraa.quran.ui.screens.history.shouldShowHistorySync
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class GuestModeTest {
    private val account = Account(userId = "u", email = "a@b.co", displayName = null)

    @Test fun restoring_never_opens_the_app() {
        assertFalse(appShellVisible(AuthState.Restoring, guestMode = true))
        assertFalse(appShellVisible(AuthState.Restoring, guestMode = false))
    }

    @Test fun signed_out_opens_only_as_guest() {
        assertFalse(appShellVisible(AuthState.SignedOut, guestMode = false))
        assertTrue(appShellVisible(AuthState.SignedOut, guestMode = true))
    }

    @Test fun signed_in_always_opens() {
        assertTrue(appShellVisible(AuthState.SignedIn(account), guestMode = false))
        assertTrue(appShellVisible(AuthState.SignedIn(account), guestMode = true))
    }

    @Test fun a_guest_never_shows_the_history_sync_loader() {
        assertFalse(shouldShowHistorySync(isSyncing = true, auth = AuthState.SignedOut))
        assertTrue(shouldShowHistorySync(isSyncing = true, auth = AuthState.SignedIn(account)))
        assertFalse(shouldShowHistorySync(isSyncing = false, auth = AuthState.SignedIn(account)))
    }
}
