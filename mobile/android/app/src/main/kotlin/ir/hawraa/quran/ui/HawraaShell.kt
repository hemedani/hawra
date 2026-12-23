package ir.hawraa.quran.ui

import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import ir.hawraa.quran.R
import ir.hawraa.quran.domain.auth.AuthState
import ir.hawraa.quran.domain.quran.toPersianDigits
import ir.hawraa.quran.ui.components.AmbientCanvas
import ir.hawraa.quran.ui.components.AppDock
import ir.hawraa.quran.ui.components.AppNoticeHost
import ir.hawraa.quran.ui.components.DockPopoverKind
import ir.hawraa.quran.ui.components.DockPopoverLayer
import ir.hawraa.quran.ui.components.DockTab
import ir.hawraa.quran.ui.components.LocalBackdrop
import ir.hawraa.quran.ui.components.LocalSheetPresence
import ir.hawraa.quran.ui.components.LocalShellInsets
import ir.hawraa.quran.ui.components.LocalSupportToast
import ir.hawraa.quran.ui.components.NavWaveKind
import ir.hawraa.quran.ui.components.NowPlayingUi
import ir.hawraa.quran.ui.components.PresetChoice
import ir.hawraa.quran.ui.components.SheetPresence
import ir.hawraa.quran.ui.components.ShellInsets
import ir.hawraa.quran.ui.components.WaveSweep
import ir.hawraa.quran.ui.components.backdropSource
import ir.hawraa.quran.ui.components.rememberBackdrop
import ir.hawraa.quran.ui.navigation.HawraaNavHost
import ir.hawraa.quran.ui.navigation.Routes
import ir.hawraa.quran.ui.navigation.navWaveKind
import ir.hawraa.quran.ui.navigation.navigateTopLevel
import ir.hawraa.quran.ui.screens.auth.AuthScreen
import ir.hawraa.quran.ui.screens.onboarding.OnboardingScreen
import ir.hawraa.quran.ui.screens.player.NowPlayingSheet
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.recitation.labelRes

/**
 * The app shell: an ambient canvas, the navigation graph, and the dock floating over both
 * (`docs/DESIGN.md` §10.4, §11).
 *
 * The dock is drawn **here** rather than by each screen for the same reason the reference app does
 * it: one panel that survives navigation. If every screen drew its own copy, moving between them
 * would tear the player half down and rebuild it, and the two halves would drift apart the moment
 * one screen changed its padding.
 *
 * Screens do not know about the dock; they only owe it [ir.hawraa.quran.ui.theme.DockGeometry.dockInset]
 * of bottom padding so the last row is never hidden behind it.
 *
 * The **gate** lives here too, because it is the one decision that has to be made before any
 * destination exists. While it is closed the dock is not drawn at all: a navigation bar that leads
 * to screens the reader is not allowed to see would be worse than no bar at all. `Restoring` draws
 * the canvas and nothing else — a blink, not a screen.
 */
@Composable
fun HawraaShell(
    viewModel: ShellViewModel = hiltViewModel(),
) {
    val navController = rememberNavController()
    val player by viewModel.player.collectAsStateWithLifecycle()
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    val onboardingSeen by viewModel.onboardingSeen.collectAsStateWithLifecycle()
    val guestMode by viewModel.guestMode.collectAsStateWithLifecycle()
    val density = LocalDensity.current
    val backStackEntry by navController.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route
    val geometry = LocalHawraaGeometry.current

    // One recorded current per route change: the ambient canvas surges and the WaveSweep
    // crest crosses in the same direction. The kind is decided from the tab order first,
    // then from the back-stack depth, so a dock tap drifts while a detail screen rises.
    var previousRoute by remember { mutableStateOf<String?>(null) }
    var previousDepth by remember { mutableIntStateOf(0) }
    var navTrigger by remember { mutableIntStateOf(0) }
    var navKind by remember { mutableStateOf<NavWaveKind>(NavWaveKind.Push) }
    LaunchedEffect(backStackEntry?.id) {
        val entry = backStackEntry ?: return@LaunchedEffect
        val toRoute = entry.destination.route
        val depth = navController.currentBackStack.value.size
        if (previousRoute == null) {
            previousRoute = toRoute
            previousDepth = depth
            return@LaunchedEffect
        }
        navKind = navWaveKind(previousRoute, toRoute, previousDepth, depth)
        previousRoute = toRoute
        previousDepth = depth
        navTrigger++
    }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val horizontalSign = if (rtl) -1f else 1f
    val nav = geometry.navMotion
    val (canvasShiftX, canvasShiftY) = when (val kind = navKind) {
        is NavWaveKind.TabDrift -> {
            val x = if (kind.dir >= 0) -nav.canvasTabShift else nav.canvasTabShift
            x * horizontalSign to nav.canvasTabY
        }
        NavWaveKind.Push -> nav.canvasPushX to nav.canvasPushY
        NavWaveKind.Pop -> nav.canvasPopX to nav.canvasPopY
    }

    // The sheet streams its morph progress here so the chrome behind it can frost while the
    // player opens. The radius is computed for both API bands: on 31+ it feeds `Modifier.blur`,
    // and on 29–30 the sheet reads it as its scrim alpha (there is no RenderEffect blur there).
    var morphProgress by remember { mutableFloatStateOf(0f) }
    val sheetPresence = remember { SheetPresence() }
    val backdrop = rememberBackdrop()
    // The dock reports its real height; the token is only the first-frame seed.
    var dockClearance by remember { mutableStateOf(geometry.dock.dockInset) }
    // Which floating chooser the dock is showing, if any. The card is a sibling of the
    // blurred shell, not a modal sheet, so it can float over the page.
    var dockPopover by remember { mutableStateOf<DockPopoverKind?>(null) }
    // Nothing is playing: there is nothing to choose a division or preset for.
    LaunchedEffect(player == null) {
        if (player == null) dockPopover = null
    }
    val shellInsets = ShellInsets(bottom = dockClearance)
    val playerRadius: Dp = geometry.frost.backdrop * morphProgress.coerceIn(0f, 1f)
    val backdropRadius: Dp = when {
        sheetPresence.count > 0 -> geometry.frost.backdrop
        else -> playerRadius
    }
    SideEffect { backdrop.paused = backdropRadius > 0.dp }
    val backdropBlurModifier = if (
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && backdropRadius.value > 0f
    ) {
        Modifier.blur(backdropRadius)
    } else {
        Modifier
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // The first launch belongs to the tutorial, before the gate. `null` means DataStore has
        // not answered yet: the canvas alone, so neither the gate nor the tutorial flashes.
        if (onboardingSeen != true) {
            AmbientCanvas(
                navTrigger = navTrigger,
                navShiftX = canvasShiftX,
                navShiftY = canvasShiftY,
            )
            if (onboardingSeen == false) {
                OnboardingScreen(
                    onDone = viewModel::completeOnboarding,
                    onLanguage = viewModel::setAppLanguage,
                )
            }
        } else when {
            authState is AuthState.Restoring -> AmbientCanvas(
                navTrigger = navTrigger,
                navShiftX = canvasShiftX,
                navShiftY = canvasShiftY,
            )
            appShellVisible(authState, guestMode) -> {
                // The support ask is decided once per process for every reader who enters the
                // shell — signed-in or guest alike (plan 24). The store ignores a repeat call, so
                // navigating back to Home never re-rolls the cadence; dismissing hides it for the
                // running process and the persisted three-day stamp decides when it returns.
                LaunchedEffect(Unit) { viewModel.supportToast.evaluate() }
                CompositionLocalProvider(
                    LocalBackdrop provides backdrop,
                    LocalShellInsets provides shellInsets,
                    LocalSheetPresence provides sheetPresence,
                    LocalSupportToast provides viewModel.supportToast,
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        // The whole shell — canvas, content, dock and crest — frosts while a
                        // modal is open. The sheet is the sibling below, the one surface the
                        // blur exists to reveal.
                        Box(modifier = Modifier.fillMaxSize().then(backdropBlurModifier)) {
                            AmbientCanvas(
                                navTrigger = navTrigger,
                                navShiftX = canvasShiftX,
                                navShiftY = canvasShiftY,
                                modifier = Modifier.backdropSource(backdrop, zIndex = 0f),
                            )
                            HawraaNavHost(navController = navController)
                            // The dock stays composed under the sheet, so its measured row
                            // and wave survive the open/close morph.
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .onGloballyPositioned { coords ->
                                        if (coords.isAttached && coords.size.height > 0) {
                                            dockClearance = with(density) {
                                                coords.size.height.toDp()
                                            }
                                        }
                                    },
                            ) {
                                AppDock(
                                    selectedRoute = route ?: Routes.HOME,
                                    onSelect = { tab ->
                                        navController.navigateTopLevel(tab.navigationRoute())
                                    },
                                    nowPlaying = player?.mini()?.let { it.toUi() },
                                    miniProgress = viewModel.miniProgress,
                                    onPlayPause = viewModel::togglePlayPause,
                                    onExpand = viewModel::openControls,
                                    onClose = viewModel::stop,
                                    onOpenPlayUntil = { dockPopover = DockPopoverKind.UNTIL },
                                    onOpenPreset = { dockPopover = DockPopoverKind.PRESET },
                                    onMiniPlayerRect = viewModel::onMiniPlayerRect,
                                )
                            }
                            // `WaveSweep` mirrors the logical tab direction itself for RTL,
                            // so the shell passes the classifier's kind unchanged.
                            WaveSweep(
                                trigger = navTrigger,
                                kind = navKind,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        // The chooser floats just above the dock, over the page, and samples
                        // the same backdrop the dock does. It is not a modal sheet: the page
                        // stays where it is behind it.
                        if (dockPopover != null) {
                            DockPopoverLayer(
                                kind = dockPopover,
                                nowPlaying = player?.mini()?.let { it.toUi() },
                                bottomInset = dockClearance,
                                onDismiss = { dockPopover = null },
                                onPlayUntil = { scope ->
                                    viewModel.playUntil(scope)
                                    dockPopover = null
                                },
                                onPlayPreset = { clientId ->
                                    viewModel.playPreset(clientId)
                                    dockPopover = null
                                },
                                onExitPreset = {
                                    viewModel.exitPreset()
                                    dockPopover = null
                                },
                            )
                        }
                        // The sheet is a sibling of the blurred shell, drawn above it, so it
                        // survives navigation and morphs out of the dock's own row rather than
                        // appearing as a second surface.
                        NowPlayingSheet(
                            store = viewModel.playerStore,
                            backdropBlur = backdropRadius.value,
                            onExpandProgress = { morphProgress = it },
                            miniProgress = viewModel.miniProgress,
                        )
                    }
                }
            }
            else -> {
                AmbientCanvas(
                    navTrigger = navTrigger,
                    navShiftX = canvasShiftX,
                    navShiftY = canvasShiftY,
                )
                AuthScreen()
            }
        }

        // Outside the gate/tour switch on purpose: a token refusal happens while the gate is
        // drawing, and a server failure while the sign-in form has focus. One host, one place to
        // look, on every screen.
        AppNoticeHost(
            notices = viewModel.appNotices,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding(),
        )
    }
}

/**
 * Whether the gate should open straight into the app for this identity state.
 *
 * A signed-in reader always enters; a signed-out reader enters only when they chose guest mode.
 * `Restoring` never opens it — the canvas alone is shown until the cached session answers.
 */
internal fun appShellVisible(authState: AuthState, guestMode: Boolean): Boolean =
    authState is AuthState.SignedIn || (authState is AuthState.SignedOut && guestMode)

/** The navigable route for a dock peer. The reader is opened at its saved/start page. */
internal fun DockTab.navigationRoute(): String = when (this) {
    DockTab.Home -> Routes.HOME
    DockTab.Read -> Routes.reader()
    DockTab.History -> Routes.HISTORY
    DockTab.Settings -> Routes.SETTINGS
}

/** Localises the store's model for the dock. Both scripts are carried; the view decides. */
@Composable
private fun ir.hawraa.quran.ui.recitation.NowPlaying.toUi(): NowPlayingUi {
    val persian = LocalConfiguration.current.appLocale().language == "fa"
    val surahName = if (persian) surahNameFa else surahNameEn
    val reciter = if (persian) reciterNameFa else reciterNameEn
    val juz = juzNumber
    if (juz != null) {
        // A juz file has no verse position, so the row says what is actually sounding. Showing
        // "ayah 1" here would be the juz's first verse, which is not where playback started.
        //
        // The tile carries the **juz** number, not the juz's starting surah: the title already
        // reads «جزء ۵», and a tile reading «۴» beside it would put two different numbers in one
        // 58 dp row with nothing to say which is which.
        val number = if (persian) juz.toPersianDigits() else juz.toString()
        return NowPlayingUi(
            title = stringResource(R.string.dock_juz_title, number),
            subtitle = stringResource(R.string.dock_juz_subtitle, reciter),
            number = number,
            isPlaying = isPlaying,
            waiting = busy,
            juzNumber = juz,
            presets = presets.map { PresetChoice(it.clientId, it.nameFa) },
            activePresetId = activePresetId,
            playUntilScope = playUntilScope,
        )
    }
    val base = stringResource(
        R.string.dock_now_playing,
        if (persian) ayah.toPersianDigits() else ayah.toString(),
        reciter,
    )
    return NowPlayingUi(
        title = surahName,
        // Plan 06: only a fallback origin changes this line. Our own server and a kept file are what
        // the reader expects, so naming them would be noise; naming the archive that actually delivered
        // the audio is the one honest thing to add, and it costs a few characters, not a layout.
        subtitle = origin?.takeIf { it.isFallback }
            ?.let { stringResource(it.labelRes(), base) } ?: base,
        number = if (persian) surahNumber.toPersianDigits() else surahNumber.toString(),
        isPlaying = isPlaying,
        waiting = busy,
        presets = presets.map { PresetChoice(it.clientId, it.nameFa) },
        activePresetId = activePresetId,
        playUntilScope = playUntilScope,
    )
}
