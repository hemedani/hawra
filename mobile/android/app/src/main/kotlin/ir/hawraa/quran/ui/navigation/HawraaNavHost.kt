package ir.hawraa.quran.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import ir.hawraa.quran.ui.components.NavWaveKind
import ir.hawraa.quran.ui.screens.downloads.DownloadsScreen
import ir.hawraa.quran.ui.screens.guide.GuideScreen
import ir.hawraa.quran.ui.screens.guide.GuideTopic
import ir.hawraa.quran.ui.screens.glossary.GlossaryScreen
import ir.hawraa.quran.ui.screens.history.HistoryScreen
import ir.hawraa.quran.ui.screens.history.HistoryStatsScreen
import ir.hawraa.quran.ui.screens.home.HomeScreen
import ir.hawraa.quran.ui.screens.presets.PresetStatsScreen
import ir.hawraa.quran.ui.screens.presets.PresetStatsViewModel
import ir.hawraa.quran.ui.screens.presets.PresetsScreen
import ir.hawraa.quran.ui.screens.reader.ReaderScreen
import ir.hawraa.quran.ui.screens.search.SearchScreen
import ir.hawraa.quran.ui.screens.settings.SettingsScreen
import ir.hawraa.quran.ui.screens.user.UserScreen
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.NavMotionGeometry
import ir.hawraa.quran.ui.theme.OceanSwellEasing
import ir.hawraa.quran.ui.theme.useMotionEnabled

object Routes {
    const val HOME = "home"
    /**
     * The reader takes the page **index** (0-based) to open on, so "continue reading" can
     * land on the right page without a second source of truth.
     *
     * A history row also knows the *verse* it stopped at (round 11, D117): resuming a session
     * must land on the verse, not merely somewhere on its page, so `surah`/`ayah` are optional
     * and absent means "just open the page".
     *
     * `preset` is the **pattern to resume** (D121): "continue from here" is not a page open, it is
     * the same recitation again from that point. An automatic pattern starts playing; a manual one
     * opens its session so the reader's bar is there. Empty means a plain open.
     */
    const val READER = "reader?page={page}&surah={surah}&ayah={ayah}&preset={preset}&select={select}"

    fun reader(
        pageIndex: Int = 0,
        surah: Int? = null,
        ayah: Int? = null,
        presetClientId: String? = null,
        select: Boolean = false,
    ): String = "reader?page=$pageIndex&surah=${surah ?: -1}&ayah=${ayah ?: -1}" +
        "&preset=${presetClientId.orEmpty()}&select=${if (select) 1 else 0}"
    const val HISTORY = "history"

    /** The Voyage: activity statistics and hand-drawn charts, opened from History (DESIGN.md §10.3.1). */
    const val HISTORY_STATS = "history/stats"
    const val SETTINGS = "settings"

    /** The user page: account details, reading numbers and the session action. */
    const val USER = "user"

    /** Settings' guide: a local-language reference, opened from the top of Settings. */
    const val GUIDE = "guide"

    /**
     * The guide, opened straight at one chapter.
     *
     * The chapter key is a **query** argument, so the plain [GUIDE] route still matches and the
     * back stack reads the same either way; only the destination's first frame differs.
     */
    fun guide(topic: String? = null): String =
        if (topic == null) GUIDE else "$GUIDE?topic=$topic"

    /** Home's glossary: a pushed page that currently says «به‌زودی». */
    const val GLOSSARY = "glossary"

    /** Offline audio: catalogue, scope picker and the download queue. */
    const val DOWNLOADS = "downloads"

    /** Offline Quran search (plan 29): text, translations, surah names, advanced queries. */
    const val SEARCH = "search"

    /** All presets: coverage, default, edit and delete, with create/edit in one sheet. */
    const val PRESETS = "presets"

    /** The presets' statistics page: the whole Quran as a ring, repeat tiers, juz and preset shares. */
    const val PRESET_STATS = "presets/stats"

    /**
     * The single-preset statistics page, opened from a History (or Home) record. The optional
     * `preset` argument scopes the page's fold to that one preset; absent, the page covers every
     * preset, which is what the presets page's Statistics button opens.
     */
    const val PRESET_STATS_SCOPED = "presets/stats?preset={preset}"

    fun presetStats(presetClientId: String? = null): String =
        if (presetClientId.isNullOrBlank()) {
            PRESET_STATS
        } else {
            "$PRESET_STATS?preset=${android.net.Uri.encode(presetClientId)}"
        }

    /** Legacy editor route kept for restoring an old back stack; edits now open in a sheet. */
    const val PRESET_EDITOR = "presets/edit?clientId={clientId}"

    fun presetEditor(clientId: String? = null): String =
        "presets/edit?clientId=${clientId.orEmpty()}"
}

@Composable
fun HawraaNavHost(navController: NavHostController = rememberNavController()) {
    val motion = useMotionEnabled()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val nav = LocalHawraaGeometry.current.navMotion
    NavHost(
        navController = navController,
        startDestination = Routes.HOME,
        enterTransition = {
            oceanEnter(motion, rtl, nav, initialState.destination.route, targetState.destination.route)
        },
        exitTransition = {
            oceanExit(motion, rtl, nav, initialState.destination.route, targetState.destination.route)
        },
        popEnterTransition = {
            oceanPopEnter(motion, rtl, nav, initialState.destination.route, targetState.destination.route)
        },
        popExitTransition = {
            oceanPopExit(motion, rtl, nav, initialState.destination.route, targetState.destination.route)
        },
    ) {
        composable(Routes.HOME) {
            HomeScreen(
                // One door for every way Home opens the reader: a preset's verse, the daily verse,
                // or a resumed sitting. The page index and the verse travel together, so the reader
                // lands on the verse rather than merely near it.
                onOpenVerse = { page, surah, ayah, presetClientId ->
                    navController.navigate(Routes.reader(page, surah, ayah, presetClientId)) {
                        launchSingleTop = true
                    }
                },
                // The daily verse opens *selected*: the reader lands on it and the floating
                // preset box is already above it, so "verse of the day" is one tap from play.
                onOpenSelectedVerse = { page, surah, ayah ->
                    navController.navigate(Routes.reader(page, surah, ayah, select = true)) {
                        launchSingleTop = true
                    }
                },
                onGuide = { navController.navigate(Routes.GUIDE) },
                onGlossary = { navController.navigate(Routes.GLOSSARY) },
                onUser = { navController.navigate(Routes.USER) },
                onSearch = { navController.navigate(Routes.SEARCH) },
                onOpenPresetStats = { presetClientId ->
                    navController.navigate(Routes.presetStats(presetClientId))
                },
            )
        }
        composable(
            route = Routes.READER,
            arguments = listOf(
                navArgument("page") {
                    type = NavType.IntType
                    defaultValue = 0
                },
                navArgument("surah") {
                    type = NavType.IntType
                    defaultValue = -1
                },
                navArgument("ayah") {
                    type = NavType.IntType
                    defaultValue = -1
                },
                navArgument("preset") {
                    type = NavType.StringType
                    defaultValue = ""
                },
                navArgument("select") {
                    type = NavType.IntType
                    defaultValue = 0
                },
            ),
        ) {
            ReaderScreen(
                onBack = { navController.popBackStack() },
                onSearch = { navController.navigate(Routes.SEARCH) },
            )
        }
        composable(Routes.SEARCH) {
            SearchScreen(
                onBack = { navController.popBackStack() },
                onOpenVerse = { page, surah, ayah ->
                    // Search never renders its own mushaf: a result opens the reader on its page at
                    // the verse, with the same route every other door into the reader uses.
                    navController.navigate(Routes.reader(page, surah, ayah)) {
                        launchSingleTop = true
                    }
                },
            )
        }
        composable(Routes.HISTORY) {
            HistoryScreen(
                onOpenReader = { page, surah, ayah, presetClientId ->
                    // A new reading of the same place: the old row stays history (D117), and the
                    // pattern comes back with it so "continue" resumes the recitation, not the page.
                    navController.navigate(Routes.reader(page, surah, ayah, presetClientId)) {
                        launchSingleTop = true
                    }
                },
                onUser = { navController.navigate(Routes.USER) },
                onOpenStats = { navController.navigate(Routes.HISTORY_STATS) },
                onOpenPresetStats = { presetClientId ->
                    navController.navigate(Routes.presetStats(presetClientId))
                },
            )
        }
        composable(Routes.HISTORY_STATS) {
            HistoryStatsScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                onBack = { navController.popBackStack() },
                onDownloads = { navController.navigate(Routes.DOWNLOADS) },
                onPresets = { navController.navigate(Routes.PRESETS) },
                onGuide = { navController.navigate(Routes.GUIDE) },
                // Settings advertises the manual itself, not only the guide hub: "how does this
                // app work" is a settings-page question, and burying it one tap deeper would make
                // the row a signpost to a signpost.
                onAppGuide = { navController.navigate(Routes.guide(GuideTopic.APP.key)) },
                onUser = { navController.navigate(Routes.USER) },
            )
        }
        composable(Routes.PRESETS) {
            PresetsScreen(
                onBack = { navController.popBackStack() },
                onOpenStats = { navController.navigate(Routes.PRESET_STATS) },
            )
        }
        composable(
            route = Routes.PRESET_STATS_SCOPED,
            arguments = listOf(
                navArgument(PresetStatsViewModel.PRESET_ARG) {
                    nullable = true
                    defaultValue = null
                },
            ),
        ) {
            PresetStatsScreen(onBack = { navController.popBackStack() })
        }
        composable(
            route = "${Routes.GUIDE}?topic={topic}",
            arguments = listOf(navArgument("topic") { nullable = true; defaultValue = null }),
        ) { entry ->
            // The route carries the chapter, so the guide can be opened *at* the manual from
            // Settings and at the chapter list from everywhere else.
            val key = entry.arguments?.getString("topic")
            GuideScreen(
                initialTopic = GuideTopic.entries.firstOrNull { it.key == key },
                onBack = { navController.popBackStack() },
            )
        }
        composable(Routes.GLOSSARY) {
            GlossaryScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.USER) {
            UserScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.DOWNLOADS) {
            DownloadsScreen(onBack = { navController.popBackStack() })
        }
    }
}

/**
 * A dock tap: **Home is the floor of the stack**, so switching tabs is "return to the floor,
 * then open the tab".
 *
 * ## Why not the usual bottom-bar recipe
 *
 * The recipe everyone reaches for is
 * `popUpTo(start) { saveState = true }` + `launchSingleTop` + `restoreState = true`. Both
 * `saveState` and `restoreState` are keyed by the **`popUpTo` destination**, not by the entry that
 * was popped — so every tab popped on the way to History filed its stack under *Home*. The next
 * Home tap then found a saved stack under Home's own key and restored it, which is exactly the
 * reported bug: from the Quran page, tapping Home sometimes reopened the Quran page instead of
 * Home. It only happened *sometimes* because a saved stack is consumed by the first restore, so a
 * Home tap right after arriving in the reader worked while the one after a detour did not.
 *
 * Popping **unsaved** makes Home unconditional and keeps exactly one entry per tab. Nothing is
 * lost by dropping `restoreState`: the reader reopens on its own resume point
 * ([ir.hawraa.quran.ui.screens.reader.ReaderViewModel] start page), and the other destinations
 * reload from the database or DataStore, so the saved nav state was never what carried them.
 */
internal fun NavHostController.navigateTopLevel(route: String) {
    popBackStack(Routes.HOME, inclusive = false)
    navigate(route) { launchSingleTop = true }
}

/**
 * The dock's four peers in display order. Tab switches drift laterally along this
 * list; every other route is a push or a pop.
 */
internal val tabOrder: List<String> = listOf(
    Routes.HOME,
    Routes.READER,
    Routes.HISTORY,
    Routes.SETTINGS,
)

internal fun tabOrderIndex(route: String?): Int = tabOrder.indexOf(route)

/**
 * Logical tab-order direction, mirrored for RTL so a dock that reads right-to-left
 * glides the other way on screen.
 */
internal fun tabDriftDirection(fromTab: Int, toTab: Int, rtl: Boolean): Int {
    val logical = if (toTab > fromTab) 1 else -1
    return if (rtl) -logical else logical
}

/**
 * Classify a route change for the shell: a switch between dock peers drifts along the
 * tab order, a deeper stack rises (push), and a shallower one reverses (pop).
 */
internal fun navWaveKind(
    fromRoute: String?,
    toRoute: String?,
    fromDepth: Int,
    toDepth: Int,
): NavWaveKind {
    val fromTab = tabOrderIndex(fromRoute)
    val toTab = tabOrderIndex(toRoute)
    if (fromTab >= 0 && toTab >= 0 && fromTab != toTab) {
        return NavWaveKind.TabDrift(if (toTab > fromTab) 1 else -1)
    }
    return if (toDepth > fromDepth) NavWaveKind.Push else NavWaveKind.Pop
}

/**
 * Page transitions in Pejvak's ocean vocabulary (DESIGN.md §9):
 * - dock peers glide laterally along [tabOrder] with a subtle buoyant crest;
 * - a push rises into clarity while the parent recedes deeper;
 * - a pop mirrors the dive smoothly.
 * Scale stays intentionally subtle so typography never swims while settling.
 */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.oceanEnter(
    motion: Boolean,
    rtl: Boolean,
    nav: NavMotionGeometry,
    fromRoute: String?,
    toRoute: String?,
): EnterTransition {
    if (!motion) return EnterTransition.None
    val fromTab = tabOrderIndex(fromRoute)
    val toTab = tabOrderIndex(toRoute)
    if (fromTab >= 0 && toTab >= 0 && fromTab != toTab) {
        val dir = tabDriftDirection(fromTab, toTab, rtl)
        return fadeIn(tween(nav.tabFadeInMs, easing = OceanSwellEasing)) +
            slideInHorizontally(
                tween(nav.tabEnterMs, easing = OceanSwellEasing),
            ) { dir * it / nav.tabEnterHorizontalDivisor } +
            slideInVertically(
                tween(nav.tabEnterMs, easing = OceanSwellEasing),
            ) { it / nav.tabEnterVerticalDivisor } +
            scaleIn(
                tween(nav.tabEnterMs, easing = OceanSwellEasing),
                initialScale = nav.tabEnterScale,
            )
    }
    return fadeIn(tween(nav.pushFadeInMs, easing = OceanSwellEasing)) +
        slideInVertically(
            tween(nav.pushEnterMs, easing = OceanSwellEasing),
        ) { it / nav.pushEnterVerticalDivisor } +
        scaleIn(
            tween(nav.pushEnterMs, easing = OceanSwellEasing),
            initialScale = nav.pushEnterScale,
        )
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.oceanExit(
    motion: Boolean,
    rtl: Boolean,
    nav: NavMotionGeometry,
    fromRoute: String?,
    toRoute: String?,
): ExitTransition {
    if (!motion) return ExitTransition.None
    val fromTab = tabOrderIndex(fromRoute)
    val toTab = tabOrderIndex(toRoute)
    if (fromTab >= 0 && toTab >= 0 && fromTab != toTab) {
        val dir = tabDriftDirection(fromTab, toTab, rtl)
        return fadeOut(tween(nav.tabFadeOutMs)) +
            slideOutHorizontally(
                tween(nav.tabExitMs, easing = OceanSwellEasing),
            ) { -dir * it / nav.tabExitHorizontalDivisor } +
            scaleOut(
                tween(nav.tabExitMs, easing = OceanSwellEasing),
                targetScale = nav.tabExitScale,
            )
    }
    return fadeOut(tween(nav.pushFadeOutMs)) +
        slideOutVertically(
            tween(nav.pushExitMs, easing = OceanSwellEasing),
        ) { -it / nav.pushExitVerticalDivisor } +
        scaleOut(
            tween(nav.pushExitMs, easing = OceanSwellEasing),
            targetScale = nav.pushExitScale,
        )
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.oceanPopEnter(
    motion: Boolean,
    rtl: Boolean,
    nav: NavMotionGeometry,
    fromRoute: String?,
    toRoute: String?,
): EnterTransition {
    if (!motion) return EnterTransition.None
    val fromTab = tabOrderIndex(fromRoute)
    val toTab = tabOrderIndex(toRoute)
    if (fromTab >= 0 && toTab >= 0 && fromTab != toTab) {
        return oceanEnter(motion, rtl, nav, fromRoute, toRoute)
    }
    return fadeIn(tween(nav.popFadeInMs, easing = OceanSwellEasing)) +
        slideInVertically(
            tween(nav.popEnterMs, easing = OceanSwellEasing),
        ) { -it / nav.popEnterVerticalDivisor } +
        scaleIn(
            tween(nav.popEnterMs, easing = OceanSwellEasing),
            initialScale = nav.popEnterScale,
        )
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.oceanPopExit(
    motion: Boolean,
    rtl: Boolean,
    nav: NavMotionGeometry,
    fromRoute: String?,
    toRoute: String?,
): ExitTransition {
    if (!motion) return ExitTransition.None
    val fromTab = tabOrderIndex(fromRoute)
    val toTab = tabOrderIndex(toRoute)
    if (fromTab >= 0 && toTab >= 0 && fromTab != toTab) {
        return oceanExit(motion, rtl, nav, fromRoute, toRoute)
    }
    return fadeOut(tween(nav.popFadeOutMs)) +
        slideOutVertically(
            tween(nav.popExitMs, easing = OceanSwellEasing),
        ) { it / nav.popExitVerticalDivisor } +
        scaleOut(
            tween(nav.popExitMs, easing = OceanSwellEasing),
            targetScale = nav.popExitScale,
        )
}
