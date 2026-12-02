package ir.hawraa.quran

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import ir.hawraa.quran.ui.navigation.navigateTopLevel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The dock's navigation contract ([navigateTopLevel]), pinned on a stub graph.
 *
 * The bug this exists for: from the reader, tapping **Home** sometimes reopened the reader instead
 * of opening Home. The cause was the saved-state handshake — `popUpTo(start) { saveState = true }`
 * files the popped stack under the **`popUpTo` destination** (Home), and `restoreState = true` then
 * restores whatever is filed under the destination being navigated to. Since Home is both the floor
 * and a tab, the next Home tap found the reader filed under Home's own key and restored it. It was
 * intermittent because a saved stack is consumed by its first restore: a Home tap straight after
 * arriving in the reader worked, while one after any detour through another tab did not.
 *
 * [navigateTopLevel] now pops to the floor **unsaved** and then opens the tab, so the assertions
 * below are on the whole stack, not just the top route — "landed on Home" and "Home on top of the
 * reader" are the two states that looked identical to the reader's eye and are not the same thing.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "fa-rIR-w411dp-h891dp-xxhdpi")
class DockNavigationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var nav: NavHostController

    private fun graph() {
        composeRule.setContent {
            nav = rememberNavController()
            NavHost(navController = nav, startDestination = HOME) {
                composable(HOME) { Screen("home") }
                composable(
                    route = READER,
                    arguments = listOf(
                        navArgument("page") {
                            type = NavType.IntType
                            defaultValue = 0
                        },
                    ),
                ) { Screen("reader") }
                composable(HISTORY) { Screen("history") }
            }
        }
        composeRule.waitForIdle()
    }

    @Composable
    private fun Screen(name: String) = Text(name)

    /** A dock tap, through the shell's own implementation. */
    private fun select(route: String) {
        composeRule.runOnUiThread { nav.navigateTopLevel(route) }
        composeRule.waitForIdle()
    }

    /** A push the dock does not own — Home's "continue reading" and "start reading". */
    private fun push(route: String) {
        composeRule.runOnUiThread { nav.navigate(route) }
        composeRule.waitForIdle()
    }

    private fun route(): String? = nav.currentBackStackEntry?.destination?.route

    /** The real stack, without the graph root (which has no route of its own). */
    private fun stack(): List<String> =
        nav.currentBackStack.value.mapNotNull { it.destination.route }

    @Test
    fun home_opens_from_a_fresh_reader() {
        graph()
        select("reader?page=0")
        assertEquals(listOf(HOME, READER), stack())
        select(HOME)
        assertEquals(listOf(HOME), stack())
    }

    @Test
    fun home_opens_after_the_reader_stack_was_saved_once() {
        graph()
        // Home → Read → History → Read → Home.
        select("reader?page=0")
        select(HISTORY)
        select("reader?page=0")
        assertEquals(READER, route())
        select(HOME)
        assertEquals("Home must open even after a detour", listOf(HOME), stack())
    }

    @Test
    fun a_repeated_tab_tap_does_not_stack_duplicates() {
        graph()
        select("reader?page=0")
        select("reader?page=0")
        assertEquals(listOf(HOME, READER), stack())
    }

    /**
     * The reader opened by Home's own "continue reading" is a **plain push** — no dock handshake,
     * and it carries a `page` argument the dock would never use.
     */
    @Test
    fun home_opens_after_a_plain_push_from_home() {
        graph()
        push("reader?page=5")
        assertEquals(listOf(HOME, READER), stack())
        select(HOME)
        assertEquals("Home must open from a plainly pushed reader", listOf(HOME), stack())
        // A second tap must not resurrect anything either.
        select(HOME)
        assertEquals(listOf(HOME), stack())
    }

    /** The exact reported shape: read, detour, then ask for Home. */
    @Test
    fun home_stays_home_across_a_reader_round_trip() {
        graph()
        push("reader?page=5")
        select(HISTORY)
        select(HOME)
        assertEquals("Home after a detour must be Home alone", listOf(HOME), stack())
        select("reader?page=0")
        assertEquals(listOf(HOME, READER), stack())
        select(HOME)
        assertEquals(listOf(HOME), stack())
    }

    /**
     * Every dock sequence the reader can walk, including the push from Home's "continue reading"
     * (a reader entry with a *different* argument) and repeated taps on the same tab.
     */
    @Test
    fun every_dock_sequence_keeps_home_reachable() {
        graph()
        val taps = listOf(
            "reader?page=0", HOME,
            "reader?page=3", "reader?page=0", HOME,
            HISTORY, "reader?page=0", HOME,
            "reader?page=0", "reader?page=0", HOME,
            HISTORY, HOME, "reader?page=7", HISTORY, HOME,
        )
        taps.forEach { tap ->
            select(tap)
            if (tap == HOME) {
                assertEquals("Home after $taps must be Home alone", listOf(HOME), stack())
            }
        }
    }

    private companion object {
        const val HOME = "home"
        const val READER = "reader?page={page}"
        const val HISTORY = "history"
    }
}
