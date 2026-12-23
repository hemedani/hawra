package ir.hawraa.quran.ui.screens.reader

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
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
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.hawraa.quran.R
import ir.hawraa.quran.domain.quran.BasmalaItem
import ir.hawraa.quran.domain.quran.QuranVerse
import ir.hawraa.quran.domain.quran.MarkerItem
import ir.hawraa.quran.domain.quran.MarkerKind
import ir.hawraa.quran.domain.quran.ReaderItem
import ir.hawraa.quran.domain.quran.ReaderItems
import ir.hawraa.quran.domain.quran.SurahHeaderItem
import ir.hawraa.quran.domain.quran.VerseElement
import ir.hawraa.quran.domain.quran.VerseItem
import ir.hawraa.quran.domain.quran.VerseLayer
import ir.hawraa.quran.domain.preset.PageLayer
import ir.hawraa.quran.domain.preset.PageLayerKind
import ir.hawraa.quran.domain.quran.VerseSelection
import ir.hawraa.quran.domain.quran.toPersianDigits
import ir.hawraa.quran.domain.settings.ReadingSettings
import ir.hawraa.quran.ui.appLocale
import ir.hawraa.quran.ui.components.AudioNoticeHost
import ir.hawraa.quran.ui.components.BubbleButton
import ir.hawraa.quran.ui.components.GlassHeader
import ir.hawraa.quran.ui.components.GlassSheet
import ir.hawraa.quran.ui.components.ICON_GLYPHS
import ir.hawraa.quran.ui.components.LocalShellInsets
import ir.hawraa.quran.ui.components.ScreenFrame
import ir.hawraa.quran.ui.components.SelectionActionBox
import ir.hawraa.quran.ui.components.SelectionPreset
import ir.hawraa.quran.ui.quran.BoundarySeparator
import ir.hawraa.quran.ui.quran.BoundaryText
import ir.hawraa.quran.ui.quran.AyahRule
import ir.hawraa.quran.ui.quran.PageFrame
import ir.hawraa.quran.ui.quran.VerseDivider
import ir.hawraa.quran.ui.screens.presets.PresetEditorSheet
import ir.hawraa.quran.ui.screens.presets.PresetEditorSheetBody
import ir.hawraa.quran.ui.screens.presets.PresetEditorViewModel
import ir.hawraa.quran.ui.quran.MushafBanner
import ir.hawraa.quran.ui.quran.QuranText
import ir.hawraa.quran.ui.quran.displayName
import ir.hawraa.quran.ui.quran.quranLineHeight
import ir.hawraa.quran.ui.quran.translationLineHeight
import ir.hawraa.quran.ui.theme.Estedad
import ir.hawraa.quran.ui.theme.LocalGlassColors
import ir.hawraa.quran.ui.theme.LocalHawraaDarkTheme
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalQuranColors
import ir.hawraa.quran.ui.theme.useMotionEnabled
import ir.hawraa.quran.ui.theme.withReadingSettings
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/**
 * The reader: **one continuous scroll** through the mushaf, with the signature verse + translation
 * layout, in both themes and both locales (`docs/DESIGN.md` §11.1).
 *
 * There is no pager and no page counter. Pages still exist underneath — sessions, recitation queues
 * and the resume point are page-based — but the reader never shows a page number, and scrolling
 * runs straight through page boundaries (see [ReaderItems]).
 *
 * There is also **no bottom bar**. Actions that belong to a selection appear in a floating box over
 * that selection ([SelectionActionBox]); playback and navigation live in the dock, which the app
 * shell draws (`HawraaShell`). The scroll end is padded by the measured shell inset so the last
 * verse clears the dock; the screen owns no dock chrome of its own.
 *
 * Typography goes through [QuranText] only, so letters and diacritics stay independently colorable.
 * The verse and each of its translations are **separately selectable** ([VerseSelection]); session
 * tracking hooks into real scroll events, never a timer.
 */
@Composable
fun ReaderScreen(
    onBack: () -> Unit,
    onSearch: () -> Unit = {},
    viewModel: ReaderViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    // Leaving the app mid-read ends the session; coming back does not silently resume it
    // (the first scroll after returning opens a fresh one).
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) viewModel.onReaderStopped()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Navigating away keeps the activity started, so ON_STOP never fires — but the mushaf is no
    // longer on screen and must not keep accruing reading time.
    DisposableEffect(Unit) {
        onDispose { viewModel.onScreenLeft() }
    }

    // The mushaf is read, not tapped: the screen must not dim or lock while it is open. Scoped to
    // this composable, so leaving the reader releases the flag and every other screen behaves
    // normally. `View.keepScreenOn` is the window's KEEP_SCREEN_ON without a manifest-wide claim.
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    // The mushaf scrolls under the floating header, so a notice has to float above both. It is
    // mounted outside `ReaderContent` on purpose: the body is stateless, and a banner is chrome
    // that belongs to the screen, not to the page.
    Box(modifier = Modifier.fillMaxSize()) {
        ReaderContent(
            state = state,
            onBack = onBack,
            onSearch = onSearch,
            onPageVisible = viewModel::onPageVisible,
            onReadingActivity = viewModel::onReadingActivity,
            onPlayPause = viewModel::onPlayPause,
            onPlayElement = viewModel::onPlayElement,
            onPlayPreset = viewModel::onPlayPreset,
            onStartManualPreset = viewModel::onStartManualPreset,
            onMarkReadUpTo = viewModel::onMarkReadUpTo,
            onCloseManualPreset = viewModel::onCloseManualPreset,
            progressFraction = viewModel::progressFraction,
            onSetLayout = viewModel::setLayoutPreset,
        )
        // Audio that could not be kept gets one line, not a dialog: the verse still plays (it
        // streams), so this is the reason the *next* listen will be slow rather than a failure the
        // reader has to dismiss.
        AudioNoticeHost(
            notices = viewModel.audioNotices,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding(),
        )
    }
}

/**
 * Stateless reader body: state in, events out. Kept separate from the ViewModel wiring so the
 * mushaf can be rendered in tests (and previewed) directly.
 */
@Composable
internal fun ReaderContent(
    state: ReaderUiState,
    onBack: () -> Unit = {},
    onSearch: () -> Unit = {},
    onPageVisible: (Int) -> Unit = {},
    onReadingActivity: (Int) -> Unit = {},
    onPlayPause: (Pair<Int, Int>?, Int) -> Unit = { _, _ -> },
    onPlayElement: (VerseElement) -> Unit = {},
    onPlayPreset: (String, Pair<Int, Int>) -> Unit = { _, _ -> },
    /** A manual pattern: open the session at this verse; nothing starts playing (D112). */
    onStartManualPreset: (String, Pair<Int, Int>) -> Unit = { _, _ -> },
    /** The verse the manual pattern's rule is crossing — the only honest "read up to here". */
    onMarkReadUpTo: (Int, Int) -> Unit = { _, _ -> },
    /** Ends a manual session. The bar's close button is the only affordance that does. */
    onCloseManualPreset: () -> Unit = {},
    progressFraction: () -> Float = { -1f },
    onSetLayout: (String) -> Unit = {},
) {
    val themeQuran = LocalQuranColors.current
    val dark = LocalHawraaDarkTheme.current
    val geometry = LocalHawraaGeometry.current
    val reader = geometry.reader
    val motion = useMotionEnabled()
    val shellInsets = LocalShellInsets.current
    val persian = LocalConfiguration.current.appLocale().language == "fa"
    val quran = remember(themeQuran, state.settings, dark) {
        themeQuran.withReadingSettings(state.settings, dark)
    }

    CompositionLocalProvider(LocalQuranColors provides quran) {
        val items = remember(state.pages, state.surahs) {
            ReaderItems.build(state.pages, state.surahs)
        }
        // The atlas is derived once per content load: surah/juz/hizb/page are all read off it, so
        // it must not be rebuilt while a finger is on the ribbon (round 5, D54).
        val atlas = remember(state.pages, state.surahs) {
            MushafAtlas.build(state.pages, state.surahs)
        }
        val scope = rememberCoroutineScope()
        val listState = rememberLazyListState()

        // What the reader has highlighted. One entry per tapped element, so the verse and each
        // translation keep independent state — the foundation for showing three translations and a
        // commentary at once, each highlighted on its own.
        var selection by remember { mutableStateOf(VerseSelection()) }

        // The daily verse's one-tap path: open with the landing verse already selected, which is
        // what raises the floating preset box above it. Runs once per content load so closing the
        // box (clearing the selection) is never undone by a recomposition.
        var autoSelected by remember(items) { mutableStateOf(false) }
        LaunchedEffect(items, state.selectVerse, state.focusVerse) {
            if (autoSelected || items.isEmpty()) return@LaunchedEffect
            autoSelected = true
            val focus = state.focusVerse ?: return@LaunchedEffect
            if (state.selectVerse) {
                selection = VerseSelection(VerseElement.verse(focus.first, focus.second))
            }
        }

        // Where the focused verse sits on screen, so the action box can follow it. Null when
        // nothing is selected or the verse has scrolled out of the viewport.
        var focusBounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }

    // The layout picker (plan 03 D36): which preset arranges the page (and the play run).
    var layoutSheetOpen by remember { mutableStateOf(false) }
    var createLayoutOpen by remember { mutableStateOf(false) }
    // Round 26: the selection box's `+` opens the preset editor sheet over the reader.
    var newPresetOpen by remember { mutableStateOf(false) }
    // The atlas (round 5, D54): one thumb on a map of the whole book.
    var moveSheetOpen by remember { mutableStateOf(false) }
    // Which tab the sheet opens on: the quick-move bubble opens the map; tapping the surah name
    // in the header opens straight on the surahs list.
    var moveTab by remember { mutableStateOf(MoveTab.MAP) }

    // The seal's confirmation (D113): a stamp lands, then the seal returns to "mark" — the flash is
    // driven by the view model's mark counter so a recomposition cannot replay an old one.
    var markFlash by remember { mutableStateOf(false) }
    LaunchedEffect(state.recitation.markCount) {
        if (state.recitation.markCount == 0) return@LaunchedEffect
        markFlash = true
        delay(MARK_FLASH_MS)
        markFlash = false
    }

        val visiblePageNumber by remember(items) {
            derivedStateOf {
                items.getOrNull(listState.firstVisibleItemIndex)?.page ?: 0
            }
        }
        val visiblePage = state.pages.firstOrNull { it.page == visiblePageNumber }
            ?: state.pages.firstOrNull()
        // The header names what the reader is actually looking at (plan 03 D39): the first
        // visible *verse* carries both the surah and the juz/hizb the scroll currently sits in.
        val visibleVerse by remember(items) {
            derivedStateOf {
                val info = listState.layoutInfo.visibleItemsInfo
                val first = info.firstOrNull { it.index in items.indices }?.index
                    ?: listState.firstVisibleItemIndex
                (first..items.lastIndex)
                    .asSequence()
                    .mapNotNull { items.getOrNull(it) as? VerseItem }
                    .firstOrNull()
                    ?.verse
            }
        }
        // The title follows the first visible *verse*, never the page's first verse: a page can
        // carry the end of one surah and the start of the next (Mumtahana → Saff on page 551),
        // and the title must cross with the reader rather than lag behind the page boundary.
        val currentSurah = visibleVerse?.surah?.let { state.surahs[it] }
            ?: state.surahOf(visiblePage)

        // A new page at the top of the screen is the session's event source: it opens a session,
        // and scrolling past closes the previous one as completed.
        LaunchedEffect(items) {
            if (items.isEmpty()) return@LaunchedEffect
            snapshotFlow { items.getOrNull(listState.firstVisibleItemIndex)?.page }
                .collect { page -> if (page != null) onPageVisible(page) }
        }

        // Any scroll is the reader's own activity signal — the only thing that advances the
        // reading clock while the mushaf is on screen.
        LaunchedEffect(items) {
            if (items.isEmpty()) return@LaunchedEffect
            snapshotFlow {
                listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
            }
                .drop(1)
                .collect { (index, _) ->
                    items.getOrNull(index)?.let { onReadingActivity(it.page) }
                }
        }

        // Follow-along: bring the reciting ayah into view, but only when it is actually off screen,
        // so a reader who is scrolling is not yanked back on every ayah.
        LaunchedEffect(state.recitation.playingVerse) {
            val playing = state.recitation.playingVerse ?: return@LaunchedEffect
            val index = ReaderItems.indexOfVerse(items, playing.first, playing.second)
            if (index < 0) return@LaunchedEffect
            val visible = listState.layoutInfo.visibleItemsInfo.any { it.index == index }
            if (!visible) listState.animateScrollToItem(index)
        }

        // A selection that scrolls out of view must take its action box with it — a floating box
        // anchored to nothing is worse than no box.
        LaunchedEffect(listState, selection) {
            snapshotFlow { listState.firstVisibleItemIndex }
                .collect {
                    val active = selection.active ?: return@collect
                    val index = ReaderItems.indexOfVerse(items, active.surah, active.ayah)
                    if (index >= 0 && index !in visibleRange(listState)) focusBounds = null
                }
        }

        ScreenFrame(
            header = { headerModifier ->
                GlassHeader(
                    modifier = headerModifier,
                    title = currentSurah?.displayName().orEmpty(),
                    overline = visiblePage?.let { page ->
                        val digits: (Int) -> String = { n ->
                            if (persian) n.toPersianDigits() else n.toString()
                        }
                        val juz = visibleVerse?.juz ?: page.juz
                        val hizb = visibleVerse?.hizb ?: page.verses.firstOrNull()?.hizb ?: 1
                        val pageNumber = visiblePageNumber
                        stringResource(
                            R.string.reader_page_juz_hizb,
                            digits(pageNumber),
                            digits(juz),
                            digits(hizb),
                        )
                    },
                    userTitle = true,
                    // Tapping the surah name is the same door as the quick-move bubble, opened
                    // on the surahs tab: the name is what the reader wants to change.
                    onTitleClick = currentSurah?.let {
                        {
                            moveTab = MoveTab.SURAHS
                            moveSheetOpen = true
                        }
                    },
                    leading = {
                        BubbleButton(
                            icon = ICON_GLYPHS.getValue("back"),
                            contentDescription = stringResource(R.string.back),
                            onClick = onBack,
                            size = geometry.controls.md,
                        )
                    },
                    // Round 2 (item 1, D42): the layout bubble was the header's only action.
                    // Settings live on the dock, downloads on the Downloads screen, and the
                    // player opens from the dock row — none of them belong on the mushaf header.
                    //
                    // Round 5 (D54) adds the atlas: a book this long needs a way to *go
                    // somewhere* that is not scrolling, and it belongs on the mushaf's own header
                    // rather than the dock, because it is a reader's action, not a tab.
                    actions = {
                        // Search (plan 29) sits beside the atlas and the layout picker: the mushaf's
                        // header is the reading surface's own toolbar, and searching is a reader's act.
                        BubbleButton(
                            icon = ICON_GLYPHS.getValue("search"),
                            contentDescription = stringResource(R.string.search_action),
                            onClick = onSearch,
                        )
                        BubbleButton(
                            icon = ICON_GLYPHS.getValue("quickMove"),
                            contentDescription = stringResource(R.string.reader_move_action),
                            onClick = {
                                moveTab = MoveTab.MAP
                                moveSheetOpen = true
                            },
                        )
                        BubbleButton(
                            icon = ICON_GLYPHS.getValue("layout"),
                            contentDescription = stringResource(R.string.reader_layout_action),
                            onClick = {
                                createLayoutOpen = false
                                layoutSheetOpen = true
                            },
                        )
                    },
                )
            },
            // The layout picker and the action box are drawn in the frame's **overlay**, above the
            // body but outside its backdrop source. A frosted pane that is a descendant of the
            // source would composite a copy of the page that already contains it, and blur its own
            // last frame into a halo behind itself (round 5, D53).
            overlay = { topInset ->
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val density = LocalDensity.current
                    val containerHeightPx = constraints.maxHeight.toFloat()
                    val dockInsetPx = with(density) { shellInsets.bottom.toPx() }
                    val topSafePx = with(density) { topInset.toPx() }
                    // A jump lands below the floating header, not under it: scrollToItem places
                    // the target at the viewport's top edge, so a negative offset of the header
                    // inset + breathing room puts the banner/verse in the clear.
                    val jumpOffsetPx = -with(density) {
                        (topInset + geometry.spacing.sm).roundToPx()
                    }

                    // ---- the layout picker (round 8: one sheet, morphed into the editor) ----
                    // The "create new" row used to close this sheet and open a second one, so the
                    // reader saw one modal vanish and another slide in. Now the same sheet stays
                    // mounted and its content **morphs** into the editor — one surface, one motion,
                    // and the close button/scrim dismisses whichever step is showing.
                    if (layoutSheetOpen) {
                        GlassSheet(
                            onDismiss = {
                                layoutSheetOpen = false
                                createLayoutOpen = false
                            },
                            title = stringResource(
                                if (createLayoutOpen) {
                                    R.string.reader_layout_create_new
                                } else {
                                    R.string.reader_layout_title
                                },
                            ),
                            subtitle = if (createLayoutOpen) {
                                null
                            } else {
                                stringResource(R.string.reader_layout_subtitle)
                            },
                            icon = "layout",
                        ) {
                            AnimatedContent(
                                targetState = createLayoutOpen,
                                transitionSpec = { layoutMorphTransition(motion) },
                                label = "layoutMorph",
                            ) { creating ->
                                if (creating) {
                                    val editor = hiltViewModel<PresetEditorViewModel>()
                                    val editorState by editor.state.collectAsStateWithLifecycle()
                                    LaunchedEffect(editorState.finished) {
                                        if (editorState.finished) {
                                            layoutSheetOpen = false
                                            createLayoutOpen = false
                                            editorState.createdClientId?.let { onSetLayout(it) }
                                        }
                                    }
                                    PresetEditorSheetBody(
                                        state = editorState,
                                        onName = editor::onName,
                                        onDescription = editor::onDescription,
                                        onMode = editor::onMode,
                                        onAddStep = editor::addStep,
                                        onAddLayer = editor::addLayer,
                                        onMoveLayer = editor::moveLayer,
                                        onRemoveStep = editor::removeStep,
                                        onChangeRepeat = editor::changeRepeat,
                                        onChangeKey = editor::changeStepKey,
                                        onChangeAudio = editor::changeStepAudio,
                                        onTogglePauseFromVerse = editor::togglePauseFromVerse,
                                        onChangeGap = editor::changeGap,
                                        onDownloadPack = editor::downloadPack,
                                        onRemovePack = editor::removePack,
                                        onSave = editor::save,
                                    )
                                } else {
                                    Column {
                                        // A pattern arranges the page if it has panes to show — an
                                        // automatic one through its recipe, a manual one through
                                        // its arrangement (round 15, D124). A manual pattern that
                                        // arranges nothing is a voice plus the reader's own
                                        // recitation, and choosing it here would blank the
                                        // translations, so it stays out of this list.
                                        state.recitation.presets
                                            .filter { !it.mode.isManual || it.layerCount > 0 }
                                            .forEach { preset ->
                                            LayoutRow(
                                                label = preset.nameFa.ifBlank { preset.clientId },
                                                caption = (if (preset.mode.isManual) {
                                                    preset.layerCount
                                                } else {
                                                    preset.stepCount
                                                }).let { if (persian) it.toPersianDigits() else it.toString() },
                                                selected = state.layoutPresetId == preset.clientId,
                                                onClick = {
                                                    onSetLayout(preset.clientId)
                                                    layoutSheetOpen = false
                                                },
                                            )
                                        }
                                        // Round 7: create a new playback preset right here, with
                                        // every option the dedicated editor offers, then activate it
                                        // as the layout. It now morphs in place instead of reopening.
                                        LayoutRow(
                                            label = stringResource(R.string.reader_layout_create_new),
                                            caption = "+",
                                            selected = false,
                                            onClick = { createLayoutOpen = true },
                                        )                                    }
                                }
                            }
                        }
                    }

                    // ---- the selection box's `+`: the new-preset modal over the verse ----
                    // The editor is the same sheet the presets page opens; the selection stays
                    // put behind it, so the freshly saved preset appears in the box on dismiss.
                    if (newPresetOpen) {
                        PresetEditorSheet(
                            presetId = null,
                            onDismiss = { newPresetOpen = false },
                        )
                    }

                    // ---- the atlas: one thumb on a map of the whole book ----
                    val openAtlas = atlas
                    if (moveSheetOpen && openAtlas != null) {
                        QuickMoveSheet(
                            atlas = openAtlas,
                            // Where the reader is looking, not where the session started: the
                            // atlas opens on the page in front of them.
                            surah = visibleVerse?.surah ?: 1,
                            ayah = visibleVerse?.ayah ?: 1,
                            persian = persian,
                            initialTab = moveTab,
                            onDismiss = { moveSheetOpen = false },
                            onGo = { surah, ayah ->
                                moveSheetOpen = false
                                val index = ReaderItems.indexOfLanding(items, surah, ayah)
                                if (index >= 0) {
                                    scope.launch {
                                        listState.scrollToItem(index, jumpOffsetPx)
                                    }
                                }
                            },
                        )
                    }

                    // ---- the floating action box, anchored to the selection ----
                    val active = selection.active
                    AnimatedVisibility(
                        visible = active != null,
                        enter = if (motion) {
                            fadeIn() + scaleIn(initialScale = 0.94f)
                        } else {
                            EnterTransition.None
                        },
                        exit = if (motion) {
                            fadeOut() + scaleOut(targetScale = 0.94f)
                        } else {
                            ExitTransition.None
                        },
                        modifier = Modifier.align(Alignment.TopCenter),
                    ) {
                        if (active != null) {
                            var boxHeight by remember { mutableStateOf(0) }
                            val gapPx = with(density) { geometry.spacing.sm.toPx() }
                            val bounds = focusBounds
                            val y = when {
                                bounds == null ->
                                    containerHeightPx - dockInsetPx - boxHeight - gapPx

                                // Above the verse when there is room, below it otherwise, and never
                                // over the dock or under the top bar.
                                bounds.top - boxHeight - gapPx >= topSafePx ->
                                    bounds.top - boxHeight - gapPx

                                bounds.bottom + gapPx + boxHeight <= containerHeightPx - dockInsetPx ->
                                    bounds.bottom + gapPx

                                else -> containerHeightPx - dockInsetPx - boxHeight - gapPx
                            }

                            // Round 8 follow-up: a selection is one verse (or one of its layers),
                            // and playing it means **choosing a preset**. The presets are the
                            // actions — tapping one starts that recipe from the selected verse, and
                            // switches the page layout to that preset so the reading surface and the
                            // sound agree.
                            //
                            // Round 14: choosing a preset **dismisses the box**. The reader has
                            // answered the only question it asks, and a row left open over the page
                            // invites a second tap on a pattern that is already running. The
                            // trailing download bubble is gone with it — downloading is a page
                            // task the player owns, and it read as one more thing to do with *this
                            // verse*.
                            val dismiss = { selection = selection.clear() }
                            val presets = state.recitation.presets.map { preset ->
                                SelectionPreset(
                                    key = preset.clientId,
                                    label = preset.nameFa.ifBlank { preset.clientId },
                                    mode = preset.mode,
                                    onClick = {
                                        if (preset.mode.isManual) {
                                            // A manual pattern is a session, not a recipe: it
                                            // does not become the page layout (it has no
                                            // layers), and nothing starts playing (D112).
                                            onStartManualPreset(
                                                preset.clientId,
                                                active.surah to active.ayah,
                                            )
                                        } else {
                                            onSetLayout(preset.clientId)
                                            onPlayPreset(
                                                preset.clientId,
                                                active.surah to active.ayah,
                                            )
                                        }
                                        dismiss()
                                    },
                                )
                            }

                            SelectionActionBox(
                                presets = presets,
                                onClose = dismiss,
                                onNewPreset = { newPresetOpen = true },
                                modifier = Modifier
                                    .offset { IntOffset(0, y.roundToInt().coerceAtLeast(0)) }
                                    .onGloballyPositioned { boxHeight = it.size.height },
                            )
                        }
                    }

                    // ---- the manual pattern's ruler (D120) ----
                    // A hairline held at the middle of the screen and a glass tab at the physical
                    // right edge: the reader scrolls until the verse they finished sits on the
                    // line, then taps. A play or pause tap must never take it away — that is what
                    // the old seal did. It leaves on its own only after a **mark**, because the
                    // recitation it was recording is over (D121), or when its close button is used.
                    AnimatedVisibility(
                        visible = state.recitation.manualPresetActive,
                        // A small slide, not a full-width one: the bar spans the screen but its
                        // content sits at the edge, so a `it / 4` travel would fling the rule
                        // across the page. It only needs to read as "arriving from the rim".
                        enter = if (motion) {
                            fadeIn() + slideInHorizontally { it / 20 }
                        } else {
                            EnterTransition.None
                        },
                        exit = if (motion) {
                            fadeOut() + slideOutHorizontally { it / 20 }
                        } else {
                            ExitTransition.None
                        },
                        modifier = Modifier.align(Alignment.Center),
                    ) {
                        val ruleY = constraints.maxHeight / 2f
                        ReadUpToBar(
                            marked = markFlash,
                            onMark = {
                                // The target is a *position*: whatever verse the rule is crossing
                                // now. Playback state is deliberately not consulted (D120).
                                verseAtRule(items, listState, ruleY)?.let { verse ->
                                    onMarkReadUpTo(verse.verse.surah, verse.verse.ayah)
                                }
                            },
                            onClose = onCloseManualPreset,
                        )
                    }
                }
            },
        ) { topInset ->
            // Restore "continue reading" once: scroll to the first item of the stored page — or to
            // the landing point a history/quick-move target named (D117), which is more precise
            // than its page — and leave it clear of the floating header.
            var restored by remember(items) { mutableStateOf(false) }
            val restoreOffset = -with(LocalDensity.current) {
                (topInset + geometry.spacing.sm).roundToPx()
            }
            LaunchedEffect(items, state.startPageIndex, state.focusVerse) {
                if (restored || items.isEmpty()) return@LaunchedEffect
                val focus = state.focusVerse
                val verseIndex = focus?.let { (surah, ayah) ->
                    ReaderItems.indexOfLanding(items, surah, ayah)
                } ?: -1
                val index = if (verseIndex >= 0) {
                    verseIndex
                } else {
                    val page = state.pages.getOrNull(state.startPageIndex)?.page
                    page?.let { ReaderItems.indexOfPage(items, it) } ?: -1
                }
                if (index > 0) listState.scrollToItem(index, restoreOffset)
                restored = true
            }
            // The mushaf is **full-bleed** (plan 03 D35): the opaque page fills the screen
            // edge-to-edge and the scroll runs under the floating frosted header, whose inset
            // is the list's top padding. Scripture still sits on the most stable field in the
            // app — the reading surface is `quran.page`, never a translucent pane.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(quran.page),
            ) {
                // The page's margin rule sits behind the scroll and stays put (round 4, D51).
                PageFrame(Modifier.fillMaxSize())
                when {
                    state.isLoading -> ReaderMessage(stringResource(R.string.reader_loading))
                    state.failed || items.isEmpty() ->
                        ReaderMessage(stringResource(R.string.reader_error))

                    else -> LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize().testTag("mushaf-scroll"),
                        contentPadding = PaddingValues(
                            start = reader.pageGutter,
                            end = reader.pageGutter,
                            // Under the header: the first item starts below it, but scrolling
                            // carries verses behind the frosted capsule (ScreenFrame keeps the
                            // header outside this backdrop source, so the blur stays live).
                            top = topInset + geometry.spacing.sm,
                            // Room for the dock at its tallest, so the last verse is
                            // never hidden behind it.
                            bottom = shellInsets.bottom,
                        ),
                    ) {
                        items(items = items, key = { it.key }) { item ->
                            when (item) {
                                is SurahHeaderItem -> MushafBanner(
                                    surahNumber = item.surah.number,
                                    surahName = item.surah.displayName(),
                                    juz = item.juz,
                                    modifier = Modifier.padding(top = reader.bannerGap),
                                )

                                is BasmalaItem -> QuranText(
                                    text = state.basmalaUthmani,
                                    letterColor = quran.letter,
                                    diacriticColor = quran.diacritic,
                                    fontSize = state.settings.fontSizeSp.sp,
                                    lineHeight = quranLineHeight(state.settings.fontSizeSp),
                                    modifier = Modifier.padding(
                                        top = reader.basmalaTop,
                                        bottom = reader.basmalaBottom,
                                    ),
                                )

                                is MarkerItem -> {
                                    // Tapping a page boundary is the same door as the header's
                                    // quick-move bubble, opened straight on the pages tab: the
                                    // separator names the page the reader is about to cross.
                                    // Juz/hizb/rub' boundaries stay ornament.
                                    val pageBoundary = item.kind == MarkerKind.PAGE
                                    BoundarySeparator(
                                        text = boundaryText(item, state, persian),
                                        modifier = Modifier
                                            .padding(vertical = reader.boundarySpacing)
                                            .then(
                                                if (pageBoundary) {
                                                    Modifier.testTag("page-boundary-${item.value}")
                                                } else {
                                                    Modifier
                                                },
                                            ),
                                        onClick = if (pageBoundary) {
                                            {
                                                moveTab = MoveTab.PAGES
                                                moveSheetOpen = true
                                            }
                                        } else {
                                            null
                                        },
                                    )
                                }

                                is VerseItem -> VerseBlock(
                                    verse = item.verse,
                                    settings = state.settings,
                                    selection = selection,
                                    playingElement = state.recitation.playingElement,
                                    isPlaying = state.recitation.isPlaying,
                                    canPlayVerse = state.recitation.available,
                                    layoutLayers = state.layoutLayers,
                                    defaultLayer = state.defaultLayer,
                                    persian = persian,
                                    progress = progressFraction,
                                    onToggle = { element ->
                                        selection = selection.toggle(element)
                                    },
                                    onPlayElement = onPlayElement,
                                    onTogglePlayback = {
                                        onPlayPause(null, visiblePageNumber)
                                    },
                                    onFocusBounds = { rect -> focusBounds = rect },
                                )
                            }
                        }
                        item(key = "end") { Spacer(Modifier.height(reader.afterBanner)) }
                    }
                }
            }
        }
    }
}

/** Indices currently laid out, so "is the selected verse still on screen" is a cheap lookup. */
private fun visibleRange(state: androidx.compose.foundation.lazy.LazyListState): IntRange {
    val info = state.layoutInfo.visibleItemsInfo
    if (info.isEmpty()) return IntRange.EMPTY
    return info.first().index..info.last().index
}

/**
 * The verse the manual pattern's rule is crossing, at [y] in the scroll's own coordinates.
 *
 * The rule is a fixed line at the middle of the screen and the page moves under it, so the target
 * is a **position**, never a playback fact (D120). When the line lands on furniture — a surah
 * plate, a juz band, the basmala — the nearest verse wins, so a tap always names a verse instead
 * of quietly doing nothing.
 */
private fun verseAtRule(
    items: List<ReaderItem>,
    state: androidx.compose.foundation.lazy.LazyListState,
    y: Float,
): VerseItem? {
    val visible = state.layoutInfo.visibleItemsInfo
    val crossed = visible
        .firstOrNull { y >= it.offset && y < it.offset + it.size }
        ?.let { items.getOrNull(it.index) as? VerseItem }
    if (crossed != null) return crossed
    return visible
        .mapNotNull { info ->
            val verse = items.getOrNull(info.index) as? VerseItem ?: return@mapNotNull null
            val centre = info.offset + info.size / 2f
            verse to kotlin.math.abs(centre - y)
        }
        .minByOrNull { it.second }
        ?.first
}

/** One translation/commentary row inside the verse's single layers frame (round 8, D72). */
private data class ReaderLayerRow(
    val element: VerseElement,
    val label: String?,
    val text: String,
    val selected: Boolean,
    val tag: String,
)

/**
 * One verse: the Arabic pane and one pane per arranged layer, each with its **own** tap state.
 *
 * Tapping the Arabic highlights only the Arabic; tapping a translation highlights only that
 * translation. The block is a stack of independent panes, so a layout can show three
 * translations and a commentary and let the reader point at any one of them.
 *
 * **The block is always RTL, and its left gutter carries the ayah's identity** (plan 03 D44):
 * the number sits **inside the shamsa**, at the end edge in both locales. The old rotated
 * name strips are gone (round 4, D49) — a layer's name now rides the rule above its own pane,
 * horizontally, so it cannot be misaligned with the text it names and the translation gets the
 * full width of the page instead of the width left over by a 26 dp column.
 *
 * Only chrome follows the locale.
 *
 * **Every element carries its own play seal** (round 8, D68): the recitation seal sits under the
 * ayah's number marker, and each layer's seal closes its rule. A seal starts exactly its element
 * and nothing else — the code is [onPlayElement], not the selection's run.
 */
@Composable
private fun VerseBlock(
    verse: QuranVerse,
    settings: ReadingSettings,
    selection: VerseSelection,
    playingElement: VerseElement?,
    isPlaying: Boolean,
    canPlayVerse: Boolean,
    layoutLayers: List<PageLayer>,
    defaultLayer: PageLayer?,
    persian: Boolean,
    progress: () -> Float,
    onToggle: (VerseElement) -> Unit,
    onPlayElement: (VerseElement) -> Unit,
    onTogglePlayback: () -> Unit,
    onFocusBounds: (androidx.compose.ui.geometry.Rect?) -> Unit,
) {
    val quran = LocalQuranColors.current
    val geometry = LocalHawraaGeometry.current
    val reader = geometry.reader
    val verseSelected = selection.isSelected(verse.surah, verse.ayah, VerseLayer.VERSE)
    val focused = selection.isFocused(verse.surah, verse.ayah)
    // The arranged layers that actually have text in the bundle: a layer the content lacks gets
    // neither a pane nor a rule — the run reports the miss, the page never shows an empty pane.
    val arranged = layoutLayers
        .filter { it.kind != PageLayerKind.VERSE }
        .mapNotNull { layer -> verse.layerText(layer.key)?.let { layer to it } }
    // Only an unarranged fallback page shows a translation on its own: once a preset arranges
    // layers, that arrangement is authoritative. There is no separate visibility switch.
    val defaultTranslation = if (arranged.isEmpty()) {
        verse.translations.firstOrNull()
    } else {
        null
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = reader.unitGap / 2)
                // Only the focused verse reports its bounds, so there is one callback per selection
                // rather than one per pane.
                .then(
                    if (focused) {
                        Modifier.onGloballyPositioned { onFocusBounds(it.boundsInRoot()) }
                    } else {
                        Modifier
                    },
                ),
        ) {
            val verseElement = VerseElement.verse(verse.surah, verse.ayah)
            val verseActive = playingElement == verseElement
            val versePlaying = verseActive && isPlaying
            val rows = buildList {
                arranged.forEach { (layer, text) ->
                    val layerKind = if (layer.kind == PageLayerKind.TAFSIR) {
                        VerseLayer.COMMENTARY
                    } else {
                        VerseLayer.TRANSLATION
                    }
                    val element = VerseElement(verse.surah, verse.ayah, layerKind, layer.key)
                    add(
                        ReaderLayerRow(
                            element = element,
                            label = layer.shortName(persian),
                            text = text,
                            selected = selection.isSelected(
                                verse.surah, verse.ayah, layerKind, layer.key,
                            ),
                            tag = "layer-${layer.key}",
                        ),
                    )
                }
                defaultTranslation?.let { translation ->
                    // The rule names the layer only when the state actually knows it — a key the
                    // default arrangement does not carry gets the plain ornament, never a wrong name.
                    val layer = defaultLayer?.takeIf { it.key == translation.key }
                    add(
                        ReaderLayerRow(
                            element = VerseElement.translation(
                                verse.surah, verse.ayah, translation.key,
                            ),
                            label = layer?.shortName(persian),
                            text = translation.text,
                            selected = selection.isSelected(
                                verse.surah, verse.ayah, VerseLayer.TRANSLATION, translation.key,
                            ),
                            tag = "translation-${verse.key}-${translation.key}",
                        ),
                    )
                }
            }
            // Round 8, D72: two frames per verse — the Arabic frame, and one frame around **all**
            // translations/tafsirs. The layer rules are dividers inside that second frame, so the
            // page no longer stacks one frame per layer. Both frames share `radius.lg` (round 8
            // follow-up), so the verse and its layers read as one unit rather than two shapes.
            // The live animation lives on the play seal's own border (D71), never on the frames.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = reader.layerInset)
                    .clip(RoundedCornerShape(geometry.radius.lg))
                    .border(
                        reader.frameStroke,
                        quran.frameEdge,
                        RoundedCornerShape(geometry.radius.lg),
                    ),
            ) {
                // The ayah's number marker and play seal ride a horizontal rule **above** the Arabic,
                // exactly as a translation's name + seal ride the rule above their pane (round 19,
                // D127; placement above set by the owner's review, D128). The Arabic pane then spans
                // the full frame width; the rule carries the same horizontal inset as the Arabic, so
                // the number lines up with the verse it names.
                AyahRule(
                    number = verse.ayah,
                    modifier = Modifier.padding(
                        start = reader.verseFramePaddingH + reader.panePaddingH,
                        end = reader.verseFramePaddingH + reader.panePaddingH,
                        top = reader.verseFramePaddingV,
                    ),
                    highlight = when {
                        verseSelected -> quran.mark
                        verseActive -> quran.accent
                        else -> null
                    },
                    playing = versePlaying,
                    canPlay = canPlayVerse,
                    onPlay = {
                        if (verseActive) onTogglePlayback() else onPlayElement(verseElement)
                    },
                    progress = progress,
                    ayahLabel = if (persian) verse.ayah.toPersianDigits() else verse.ayah.toString(),
                )
                Pane(
                    selected = verseSelected,
                    playing = verseActive,
                    tag = "verse-${verse.key}",
                    onClick = { onToggle(verseElement) },
                    modifier = Modifier.padding(
                        start = reader.verseFramePaddingH,
                        end = reader.verseFramePaddingH,
                        bottom = reader.verseFramePaddingV,
                    ),
                ) {
                    QuranText(
                        text = verse.textUthmani,
                        letterColor = quran.letter,
                        diacriticColor = quran.diacritic,
                        fontSize = settings.fontSizeSp.sp,
                        lineHeight = quranLineHeight(settings.fontSizeSp),
                    )
                }
            }

            if (rows.isNotEmpty()) {
                Spacer(Modifier.height(reader.layerSpacing))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = reader.layerInset)
                        .clip(RoundedCornerShape(geometry.radius.lg))
                        .background(quran.pageVariant)
                        .border(
                            reader.frameStroke,
                            quran.frameEdge,
                            RoundedCornerShape(geometry.radius.lg),
                        ),
                ) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = reader.panePaddingV),
                    ) {
                        rows.forEach { row ->
                            val rowActive = row.element == playingElement
                            val rowPlaying = rowActive && isPlaying
                            VerseDivider(
                                modifier = Modifier.padding(horizontal = reader.panePaddingH),
                                label = row.label,
                                onPlay = {
                                    if (rowActive) onTogglePlayback() else onPlayElement(row.element)
                                },
                                playing = rowPlaying,
                                progress = progress,
                            )
                            Spacer(Modifier.height(reader.ruleToPane))
                            Pane(
                                selected = row.selected,
                                playing = rowActive,
                                tag = row.tag,
                                // The group frame is the pane now; the row carries only its wash.
                                framed = false,
                                onClick = { onToggle(row.element) },
                            ) {
                                Text(
                                    text = row.text,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = Estedad,
                                    ),
                                    color = quran.translation,
                                    textAlign = TextAlign.Start,
                                    lineHeight = translationLineHeight(
                                        MaterialTheme.typography.bodyMedium.fontSize.value,
                                    ).sp,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * A tappable pane: a wash when selected, a bar on the leading edge, and an accent wash when it is
 * the ayah being recited. Selection outranks playback, so a tapped verse keeps its mark while the
 * recitation moves past it.
 */
@Composable
private fun Pane(
    selected: Boolean,
    playing: Boolean,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    framed: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val quran = LocalQuranColors.current
    val geometry = LocalHawraaGeometry.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val wash = when {
        selected -> quran.selection
        playing -> quran.playing
        else -> Color.Transparent
    }
    val edge = if (selected) quran.selectionEdge else quran.playingEdge
    // A framed layer is content, not chrome: a quiet 8 dp corner keeps it a pane,
    // never the capsule that `md` becomes at a one-line pane's height (D65).
    val shape = RoundedCornerShape(geometry.radius.xs)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (framed) quran.pageVariant else Color.Transparent)
            .background(wash)
            .then(
                if (framed) {
                    Modifier.border(geometry.reader.frameStroke, quran.frameEdge, shape)
                } else {
                    Modifier
                },
            )
            .clickable(onClick = onClick)
            .testTag(tag)
            .drawBehind {
                if (!selected && !playing) return@drawBehind
                val bar = geometry.reader.selectionBar.toPx()
                // Leading edge: right in RTL, left in LTR.
                val x = if (rtl) size.width - bar else 0f
                drawRoundRect(
                    color = edge,
                    topLeft = Offset(x, 0f),
                    size = Size(bar, size.height),
                    cornerRadius = CornerRadius(bar),
                )
            }
            .padding(
                horizontal = geometry.reader.panePaddingH,
                vertical = geometry.reader.panePaddingV,
            ),
        verticalAlignment = Alignment.Top,
        content = content,
    )
}

/**
 * The full text a boundary separator carries (round 3, restructured round 5): a page names the
 * transition and its context, a juz or hizb boundary names the end and the start, a rub' names
 * the quarter.
 *
 * The two ends of a transition are returned **separately** ([BoundaryText]) rather than glued
 * together with a `‖`: the separator draws the crossing between them, so it can point the way the
 * reader reads and does not depend on a font carrying the right symbol. Composed here, where the
 * bundled page data lives; the separator itself is dumb furniture.
 */
@Composable
private fun boundaryText(item: MarkerItem, state: ReaderUiState, persian: Boolean): BoundaryText {
    val digits: (Int) -> String = { if (persian) it.toPersianDigits() else it.toString() }
    return when (item.kind) {
        MarkerKind.PAGE -> {
            val page = state.pages.firstOrNull { it.page == item.value }
            val juz = page?.juz ?: 1
            val hizb = page?.verses?.firstOrNull()?.hizb ?: 1
            BoundaryText(
                from = if (item.value > 1) {
                    stringResource(R.string.marker_page, digits(item.value - 1))
                } else {
                    null
                },
                to = stringResource(R.string.marker_page, digits(item.value)),
                context = stringResource(R.string.banner_juz, digits(juz)) +
                    " · " + stringResource(R.string.label_hizb, digits(hizb)),
            )
        }
        MarkerKind.JUZ_START -> BoundaryText(
            from = item.endValue?.let { stringResource(R.string.marker_juz_end, digits(it)) },
            to = stringResource(R.string.marker_juz_start, digits(item.value)),
        )
        MarkerKind.HIZB_START -> BoundaryText(
            from = item.endValue?.let { stringResource(R.string.marker_hizb_end, digits(it)) },
            to = stringResource(R.string.marker_hizb_start, digits(item.value)),
        )
        MarkerKind.RUB_START -> BoundaryText(
            from = null,
            to = stringResource(R.string.marker_rub_start, digits(item.value)),
        )
    }
}

/**
 * The layout sheet's in-place morph: the list glides up and out as the editor settles in from
 * below, both on a short fade, so switching steps reads as **one surface changing** rather than one
 * dialog vanishing and another appearing. Reduced motion substitutes an instant swap.
 */
private fun layoutMorphTransition(motion: Boolean): ContentTransform {
    if (!motion) return EnterTransition.None togetherWith ExitTransition.None
    val enter = fadeIn(tween(durationMillis = 220)) +
        slideInVertically(tween(durationMillis = 260)) { height -> height / 14 }
    val exit = fadeOut(tween(durationMillis = 150)) +
        slideOutVertically(tween(durationMillis = 150)) { height -> -height / 14 }
    return enter togetherWith exit
}

/** One row of the layout picker: a preset name, or the default. */
@Composable
private fun LayoutRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    caption: String = "",
) {
    val geometry = LocalHawraaGeometry.current
    val glass = LocalGlassColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(geometry.radius.md))
            .background(if (selected) glass.accentSoft else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = geometry.spacing.lg, vertical = geometry.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(fontFamily = Estedad),
            color = if (selected) glass.accent else glass.text,
            modifier = Modifier.weight(1f),
        )
        if (caption.isNotEmpty()) {
            Text(
                text = caption,
                style = MaterialTheme.typography.labelSmall,
                color = glass.textTertiary,
            )
        }
    }
}

@Composable
private fun ReaderMessage(text: String) {
    val glass = LocalGlassColors.current
    val geometry = LocalHawraaGeometry.current
    Box(
        modifier = Modifier.fillMaxSize().padding(geometry.spacing.xxxl),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = glass.textSecondary,
            textAlign = TextAlign.Center,
        )
    }
}

/** How long the seal says "marked" before it invites the next mark. */
/**
 * How long the tab reads "saved" after a mark.
 *
 * Deliberately **longer** than the view model's hold (`MARK_HOLD_MS`), which is when the bar
 * leaves: the confirmation has to still be on the tab while it animates out, or the last frame the
 * reader sees is the action label coming back after they already acted (D121).
 */
private const val MARK_FLASH_MS = 2_400L
