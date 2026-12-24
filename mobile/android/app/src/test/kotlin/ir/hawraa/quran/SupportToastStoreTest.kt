package ir.hawraa.quran

import android.app.Application
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.test.core.app.ApplicationProvider
import ir.hawraa.quran.data.repository.SettingsRepository
import ir.hawraa.quran.domain.Clock
import ir.hawraa.quran.ui.SupportToastStore
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The periodic support ask's cadence (plan 24, D1/D12): one persisted stamp, written when the ask
 * *appears*; dismissing hides it for the running process; the next process shows it again only once
 * three days have passed since that appearance. The shell evaluates it for guests as well as
 * signed-in readers (pinned in `AuthGateLaunchTest`), so this store has no identity input at all.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class SupportToastStoreTest {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** A fixed clock the tests can move forward a day at a time. */
    private var now = 1_700_000_000_000L
    private val clock = Clock { now }

    private fun dataStore(): DataStore<Preferences> {
        val context = ApplicationProvider.getApplicationContext<Application>()
        return PreferenceDataStoreFactory.create(
            scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
        ) {
            File(context.cacheDir, "support-toast-${System.nanoTime()}.preferences_pb")
        }
    }

    private suspend fun awaitVisible(store: SupportToastStore) {
        withTimeout(3_000L) { store.visible.first { it } }
    }

    /** Gives the store its full enter beat, then asserts the ask never arrived. */
    private suspend fun assertStaysHidden(store: SupportToastStore) {
        delay(SupportToastStore.ENTER_DELAY_MILLIS + 250L)
        assertFalse("the ask must stay hidden inside the three-day window", store.visible.value)
    }

    @Test
    fun first_launch_shows_the_ask_after_the_enter_delay_and_stamps_the_appearance() = runBlocking {
        val settings = SettingsRepository(dataStore(), ApplicationProvider.getApplicationContext())
        val store = SupportToastStore(settings, clock, scope)
        assertNull("a fresh install has no stamp", settings.supportToastLastShown())

        store.evaluate()
        awaitVisible(store)

        assertTrue(store.visible.value)
        assertEquals(now, settings.supportToastLastShown())
    }

    @Test
    fun dismiss_hides_it_for_the_process_and_a_second_evaluate_does_nothing() = runBlocking {
        val settings = SettingsRepository(dataStore(), ApplicationProvider.getApplicationContext())
        val store = SupportToastStore(settings, clock, scope)
        store.evaluate()
        awaitVisible(store)

        store.dismiss()
        assertFalse(store.visible.value)

        // A recomposition or navigation calls evaluate() again; the store decides once per process.
        store.evaluate()
        assertStaysHidden(store)
        assertEquals(now, settings.supportToastLastShown())
    }

    @Test
    fun it_stays_away_inside_three_days_and_returns_once_three_days_have_passed() = runBlocking {
        val settings = SettingsRepository(dataStore(), ApplicationProvider.getApplicationContext())
        val first = SupportToastStore(settings, clock, scope)
        first.evaluate()
        awaitVisible(first)
        first.dismiss()

        // Two days after the last appearance: the window has not elapsed, so the next launch stays quiet.
        now += 2L * 24L * 60L * 60L * 1000L
        val second = SupportToastStore(settings, clock, scope)
        second.evaluate()
        assertStaysHidden(second)
        assertEquals(now - 2L * 24L * 60L * 60L * 1000L, settings.supportToastLastShown())

        // Three days after the last appearance: the ask returns and re-stamps the new appearance.
        now += 24L * 60L * 60L * 1000L
        val third = SupportToastStore(settings, clock, scope)
        third.evaluate()
        awaitVisible(third)
        assertTrue(third.visible.value)
        assertEquals(now, settings.supportToastLastShown())
    }
}
