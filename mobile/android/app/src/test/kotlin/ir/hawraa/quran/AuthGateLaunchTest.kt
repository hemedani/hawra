package ir.hawraa.quran

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import java.util.Collections
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The real app — Hilt graph, Room, DataStore, navigation, `LocalizedApp` — opens on a fresh
 * install into the first-launch tour, in the app's default language (Persian) whatever the phone
 * speaks; dismissing the tour lands on the gate, and nothing thrown off the main thread kills the
 * process.
 *
 * The tour sits **before** the gate (DESIGN.md §10.13), so a fresh install never shows the sign-in
 * form first: the first assertion is the tutorial's own title and plate, and the gate is asserted
 * only after the skip button has written `onboarding_seen`. That ordering is the contract — a
 * returning reader never sees the tour again, and a new one always does.
 *
 * This replaces the old "switch to Persian from Settings" test, which the gate made unreachable:
 * Settings now lives behind a session, and a session cannot be faked without either a server or a
 * Hilt test binding, neither of which a JVM test has. What the old test actually guarded was the
 * launch crash — `hiltViewModel()` throwing once `LocalContext` became a bare configuration context
 * — and that crash surface is the gate itself: it is the first `hiltViewModel()` screen under
 * [ir.hawraa.quran.ui.LocalizedApp]. Re-translation on a *live* switch is covered by
 * `LocalizedAppTest`, which drives the same recomposition without needing a signed-in app.
 *
 * The device locale is pinned per test rather than persisted, so the launch is deterministic and
 * needs no server. Because the install default language is now Persian, an English device still
 * launches the tour and the gate in Persian — the first test pins that (the app's language, not the
 * phone's, decides), the second confirms the same on a Persian device.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HawraaApp::class, qualifiers = "en-rUS-w411dp-h891dp-xxhdpi", sdk = [34])
class AuthGateLaunchTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun a_fresh_install_opens_on_the_persian_tour_then_the_gate_and_does_not_crash() {
        val errors = collectUncaught()
        try {
            // The first launch belongs to the tour, in the install default (Persian), not the
            // phone's English locale.
            awaitText("قلم، اعراب و نشانه‌ها")
            composeRule.onNodeWithText("قلم، اعراب و نشانه‌ها").assertIsDisplayed()
            composeRule.onNodeWithTag("onboarding-plate-0").assertIsDisplayed()
            assertTrue(
                "the gate must wait behind the tour",
                composeRule.onAllNodesWithText("خوش آمدید").fetchSemanticsNodes().isEmpty(),
            )
            // Skipping writes the flag; the shell then shows the gate in the same language. The
            // write lands on DataStore's IO dispatcher, so wait for the emission rather than just
            // for Compose idleness.
            composeRule.onNodeWithTag("onboarding-skip").performClick()
            awaitText("خوش آمدید")
            composeRule.onNodeWithText("خوش آمدید").assertIsDisplayed()
            composeRule.onNodeWithTag("auth-email").assertIsDisplayed()
            // No dock: there is nowhere to go until the gate is answered.
            assertTrue(
                "the gate must not show navigation",
                composeRule.onAllNodesWithText("تاریخچه").fetchSemanticsNodes().isEmpty(),
            )
        } finally {
            restoreHandler()
        }
        assertTrue("the app threw: ${errors.firstOrNull()}", errors.isEmpty())
    }

    @Test
    @Config(qualifiers = "fa-rIR-w411dp-h891dp-xxhdpi")
    fun the_tour_and_gate_open_in_persian_and_the_app_does_not_crash() {
        val errors = collectUncaught()
        try {
            awaitText("قلم، اعراب و نشانه‌ها")
            composeRule.onNodeWithText("قلم، اعراب و نشانه‌ها").assertIsDisplayed()
            composeRule.onNodeWithTag("onboarding-skip").performClick()
            awaitText("خوش آمدید")
            composeRule.onNodeWithText("خوش آمدید").assertIsDisplayed()
            composeRule.onNodeWithText("ثبت‌نام").assertIsDisplayed()
        } finally {
            restoreHandler()
        }
        assertTrue("the app threw: ${errors.firstOrNull()}", errors.isEmpty())
    }

    @Test
    fun the_guest_action_enters_the_app_without_an_account() {
        val errors = collectUncaught()
        try {
            awaitText("قلم، اعراب و نشانه‌ها")
            composeRule.onNodeWithTag("onboarding-skip").performClick()
            awaitText("خوش آمدید")
            composeRule.onNodeWithTag("auth-guest").performClick()
            composeRule.waitUntil(5_000) {
                composeRule.onAllNodesWithText("خوش آمدید").fetchSemanticsNodes().isEmpty()
            }
            composeRule.waitForIdle()
            assertTrue(
                "the dock must show once the guest enters",
                composeRule.onAllNodesWithContentDescription("تاریخچه").fetchSemanticsNodes()
                    .isNotEmpty(),
            )
        } finally {
            restoreHandler()
        }
        assertTrue("the app threw: ${errors.firstOrNull()}", errors.isEmpty())
    }

    @Test
    fun a_guest_entering_the_app_sees_the_support_ask_under_the_header() {
        val errors = collectUncaught()
        try {
            awaitText("قلم، اعراب و نشانه‌ها")
            composeRule.onNodeWithTag("onboarding-skip").performClick()
            awaitText("خوش آمدید")
            composeRule.onNodeWithTag("auth-guest").performClick()
            composeRule.waitUntil(5_000) {
                composeRule.onAllNodesWithContentDescription("تاریخچه").fetchSemanticsNodes()
                    .isNotEmpty()
            }
            // The ask is evaluated for guests too (plan 24): after its 600 ms beat the banner
            // slides out under the header with its close bubble.
            composeRule.waitUntil(5_000) {
                composeRule.onAllNodesWithContentDescription("بستن پیام حمایت")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithContentDescription("بستن پیام حمایت").assertIsDisplayed()
            // Dismissing hides it for the running process; the persisted stamp carries the
            // three-day cadence (pinned in SupportToastStoreTest).
            composeRule.onNodeWithContentDescription("بستن پیام حمایت").performClick()
            composeRule.waitUntil(5_000) {
                composeRule.onAllNodesWithContentDescription("بستن پیام حمایت")
                    .fetchSemanticsNodes().isEmpty()
            }
        } finally {
            restoreHandler()
        }
        assertTrue("the app threw: ${errors.firstOrNull()}", errors.isEmpty())
    }

    @Test
    fun a_guest_relaunch_stays_in_the_app_without_the_gate() {
        val errors = collectUncaught()
        try {
            awaitText("قلم، اعراب و نشانه‌ها")
            composeRule.onNodeWithTag("onboarding-skip").performClick()
            awaitText("خوش آمدید")
            composeRule.onNodeWithTag("auth-guest").performClick()
            composeRule.waitUntil(5_000) {
                composeRule.onAllNodesWithContentDescription("تاریخچه").fetchSemanticsNodes()
                    .isNotEmpty()
            }
            composeRule.activityRule.scenario.recreate()
            composeRule.waitForIdle()
            composeRule.waitUntil(5_000) {
                composeRule.onAllNodesWithContentDescription("تاریخچه").fetchSemanticsNodes()
                    .isNotEmpty()
            }
            assertTrue(
                "guest mode must persist across a relaunch",
                composeRule.onAllNodesWithText("خوش آمدید").fetchSemanticsNodes().isEmpty(),
            )
        } finally {
            restoreHandler()
        }
        assertTrue("the app threw: ${errors.firstOrNull()}", errors.isEmpty())
    }

    /** Waits for text that arrives through a DataStore write rather than a click. */
    private fun awaitText(text: String) {
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
    }

    private var previousHandler: Thread.UncaughtExceptionHandler? = null

    /**
     * Catches what would close the app a moment after it opens.
     *
     * Startup work runs on background coroutines; without this the test would pass while the
     * process was already dying — which is exactly how the original launch bug hid.
     */
    private fun collectUncaught(): List<Throwable> {
        val errors = Collections.synchronizedList(mutableListOf<Throwable>())
        previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { _, error -> errors += error }
        return errors
    }

    private fun restoreHandler() {
        Thread.setDefaultUncaughtExceptionHandler(previousHandler)
    }
}
