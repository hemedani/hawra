package ir.hawraa.quran.ui.screens.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.foundation.layout.width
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
import ir.hawraa.quran.domain.quran.SelectionPlan
import ir.hawraa.quran.domain.quran.SurahHeaderItem
import ir.hawraa.quran.domain.quran.VerseElement
import ir.hawraa.quran.domain.quran.VerseItem
import ir.hawraa.quran.domain.quran.VerseLayer
import ir.hawraa.quran.domain.preset.PageLayer
import ir.hawraa.quran.domain.preset.PageLayerKind
import ir.hawraa.quran.domain.quran.VerseSelection
import ir.hawraa.quran.domain.quran.playbackPlan
import ir.hawraa.quran.domain.quran.toPersianDigits
import ir.hawraa.quran.domain.settings.ReadingSettings
import ir.hawraa.quran.ui.appLocale
import ir.hawraa.quran.ui.components.BubbleButton
import ir.hawraa.quran.ui.components.GlassHeader
import ir.hawraa.quran.ui.components.GlassSheet
import ir.hawraa.quran.ui.components.ICON_GLYPHS
import ir.hawraa.quran.ui.components.LocalShellInsets
import ir.hawraa.quran.ui.components.ScreenFrame
import ir.hawraa.quran.ui.components.SelectionAction
import ir.hawraa.quran.ui.components.SelectionActionBox
import ir.hawraa.quran.ui.components.TransportIcons
import ir.hawraa.quran.ui.components.playAyahAction
import ir.hawraa.quran.ui.components.playSelectionAction
import ir.hawraa.quran.ui.quran.BoundarySeparator
import ir.hawraa.quran.ui.quran.BoundaryText
import ir.hawraa.quran.ui.quran.LayerMark
import ir.hawraa.quran.ui.quran.PageFrame
import ir.hawraa.quran.ui.quran.VerseDivider
import ir.hawraa.quran.ui.quran.MahiMark
import ir.hawraa.quran.ui.screens.presets.PresetEditorBody
import ir.hawraa.quran.ui.screens.presets.PresetEditorViewModel
import ir.hawraa.quran.ui.quran.MushafBanner
import ir.hawraa.quran.ui.quran.QuranText
import ir.hawraa.quran.ui.quran.displayName
import ir.hawraa.quran.ui.quran.quranLineHeight
import ir.hawraa.quran.ui.theme.Estedad
import ir.hawraa.quran.ui.theme.LocalGlassColors
import ir.hawraa.quran.ui.theme.LocalHawraaDarkTheme
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalQuranColors
import ir.hawraa.quran.ui.theme.useMotionEnabled
import ir.hawraa.quran.ui.theme.withReadingSettings
import kotlin.math.roundToInt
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

    ReaderContent(
        state = state,
        onBack = onBack,
        onPageVisible = viewModel::onPageVisible,
        onReadingActivity = viewModel::onReadingActivity,
        onPlayPause = viewModel::onPlayPause,
        onPlaySelection = viewModel::onPlaySelection,
        onDownloadPage = viewModel::downloadCurrentPage,
        onSetLayout = viewModel::setLayoutPreset,
    )
}

/**
 * Stateless reader body: state in, events out. Kept separate from the ViewModel wiring so the
 * mushaf can be rendered in tests (and previewed) directly.
 */
@Composable
internal fun ReaderContent(
    state: ReaderUiState,
    onBack: () -> Unit = {},
    onPageVisible: (Int) -> Unit = {},
    onReadingActivity: (Int) -> Unit = {},
    onPlayPause: (Pair<Int, Int>?, Int) -> Unit = { _, _ -> },
    onPlaySelection: (SelectionPlan) -> Unit = {},
    onDownloadPage: () -> Unit = {},
    onSetLayout: (String?) -> Unit = {},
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

        // Where the focused verse sits on screen, so the action box can follow it. Null when
        // nothing is selected or the verse has scrolled out of the viewport.
        var focusBounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }

    // The layout picker (plan 03 D36): which preset arranges the page (and the play run).
    var layoutSheetOpen by remember { mutableStateOf(false) }
    var createLayoutOpen by remember { mutableStateOf(false) }
    // The atlas (round 5, D54): one thumb on a map of the whole book.
    var moveSheetOpen by remember { mutableStateOf(false) }

        val visiblePageNumber by remember(items) {
            derivedStateOf {
                items.getOrNull(listState.firstVisibleItemIndex)?.page ?: 0
            }
        }
        val visiblePage = state.pages.firstOrNull { it.page == visiblePageNumber }
            ?: state.pages.firstOrNull()
        val currentSurah = state.surahOf(visiblePage)
        // The header names what the reader is actually looking at (plan 03 D39): the first
        // visible *verse* carries the juz/hizb the scroll currently sits in.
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

        // Restore "continue reading" once: scroll to the first item of the stored page.
        var restored by remember(items) { mutableStateOf(false) }
        LaunchedEffect(items, state.startPageIndex) {
            if (restored || items.isEmpty()) return@LaunchedEffect
            val page = state.pages.getOrNull(state.startPageIndex)?.page
            val index = page?.let { ReaderItems.indexOfPage(items, it) } ?: -1
            if (index > 0) listState.scrollToItem(index)
            restored = true
        }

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
                        val hizb = visibleVerse?.hizb ?: 1
                        stringResource(
                            R.string.reader_page_juz_hizb,
                            digits(page.page),
                            digits(visibleVerse?.juz ?: page.juz),
                            digits(hizb),
                        )
                    },
                    userTitle = true,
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
                        BubbleButton(
                            icon = ICON_GLYPHS.getValue("quickMove"),
                            contentDescription = stringResource(R.string.reader_move_action),
                            onClick = { moveSheetOpen = true },
                        )
                        BubbleButton(
                            icon = ICON_GLYPHS.getValue("layout"),
                            contentDescription = stringResource(R.string.reader_layout_action),
                            onClick = { layoutSheetOpen = true },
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

                    // ---- the layout picker ----
                    if (layoutSheetOpen) {
                        GlassSheet(
                            onDismiss = { layoutSheetOpen = false },
                            title = stringResource(R.string.reader_layout_title),
                            subtitle = stringResource(R.string.reader_layout_subtitle),
                            icon = "layout",
                        ) {
                            LayoutRow(
                                label = stringResource(R.string.reader_layout_default),
                                selected = state.layoutPresetId == null,
                                onClick = {
                                    onSetLayout(null)
                                    layoutSheetOpen = false
                                },
                            )
                            state.recitation.presets.forEach { preset ->
                                LayoutRow(
                                    label = preset.nameFa.ifBlank { preset.clientId },
                                    caption = if (preset.stepCount > 0) {
                                        preset.stepCount.toString().toPersianDigits()
                                    } else {
                                        ""
                                    },
                                    selected = state.layoutPresetId == preset.clientId,
                                    onClick = {
                                        onSetLayout(preset.clientId)
                                        layoutSheetOpen = false
                                    },
                                )
                            }
                            // Round 7: create a new playback preset right here, with every option
                            // the dedicated editor offers, then activate it as the layout.
                            LayoutRow(
                                label = stringResource(R.string.reader_layout_create_new),
                                caption = "+",
                                selected = false,
                                onClick = {
                                    layoutSheetOpen = false
                                    createLayoutOpen = true
                                },
                            )
                        }
                    }

                    // ---- create a new layout (preset) from the Quran page ----
                    if (createLayoutOpen) {
                        val editor = hiltViewModel<PresetEditorViewModel>()
                        val editorState by editor.state.collectAsStateWithLifecycle()
                        LaunchedEffect(editorState.finished) {
                            if (editorState.finished) {
                                createLayoutOpen = false
                                editorState.createdClientId?.let { onSetLayout(it) }
                            }
                        }
                        GlassSheet(
                            onDismiss = { createLayoutOpen = false },
                            title = stringResource(R.string.reader_layout_create_new),
                            icon = "layout",
                        ) {
                            PresetEditorBody(
                                state = editorState,
                                onName = editor::onName,
                                onAddStep = editor::addStep,
                                onRemoveStep = editor::removeStep,
                                onChangeRepeat = editor::changeRepeat,
                                onChangeKey = editor::changeStepKey,
                                onChangeReciter = editor::changeStepReciter,
                                onChangeAudio = editor::changeStepAudio,
                                onTogglePauseFromVerse = editor::togglePauseFromVerse,
                                onChangeGap = editor::changeGap,
                                onDownloadPack = editor::downloadPack,
                                onRemovePack = editor::removePack,
                                onSave = editor::save,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .padding(
                                        start = geometry.spacing.lg,
                                        end = geometry.spacing.lg,
                                        bottom = geometry.spacing.xxxl,
                                    ),
                            )
                        }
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
                            onDismiss = { moveSheetOpen = false },
                            onGo = { surah, ayah ->
                                moveSheetOpen = false
                                val index = ReaderItems.indexOfVerse(items, surah, ayah)
                                if (index >= 0) scope.launch { listState.scrollToItem(index) }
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

                            // Only the actions that can actually do something. With no recitation
                            // catalogue there is no play button, rather than a dead one. The play
                            // action says what it will do: a plain single-verse pick plays from that
                            // ayah to the end of the surah (D31) and is labelled "Play ayah N"; a
                            // selection that narrows the scope — two or more verses, or any
                            // translation/tafsir — becomes "Play selection" and plays only what was
                            // picked (D32). Download is the explicit half of "keep this offline":
                            // the same page scope the player and the silent auto-cache use, so the
                            // three can never disagree.
                            val plan = selection.playbackPlan()
                            val actions = buildList {
                                if (state.recitation.available) {
                                    if (plan != null && plan.isSelectionRun) {
                                        add(playSelectionAction { onPlaySelection(plan) })
                                    } else if (state.layoutPresetId != null) {
                                        // With a layout active, play runs the layout's recipe from
                                        // the tapped verse (plan 03 D41) — the label says so.
                                        add(
                                            SelectionAction(
                                                key = "play",
                                                label = stringResource(
                                                    R.string.selection_play_layout,
                                                ),
                                                icon = TransportIcons.Play,
                                                primary = true,
                                                onClick = {
                                                    onPlayPause(
                                                        active.surah to active.ayah,
                                                        visiblePage?.page ?: visiblePageNumber,
                                                    )
                                                },
                                            ),
                                        )
                                    } else {
                                        add(
                                            playAyahAction(active.ayah) {
                                                onPlayPause(
                                                    active.surah to active.ayah,
                                                    visiblePage?.page ?: visiblePageNumber,
                                                )
                                            },
                                        )
                                    }
                                    add(
                                        SelectionAction(
                                            key = "download",
                                            label = stringResource(R.string.player_download_page),
                                            icon = TransportIcons.Download,
                                            onClick = onDownloadPage,
                                        ),
                                    )
                                }
                            }

                            SelectionActionBox(
                                actions = actions,
                                modifier = Modifier
                                    .offset { IntOffset(0, y.roundToInt().coerceAtLeast(0)) }
                                    .onGloballyPositioned { boxHeight = it.size.height },
                            )
                        }
                    }
                }
            },
        ) { topInset ->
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

                                is MarkerItem -> BoundarySeparator(
                                    text = boundaryText(item, state, persian),
                                )

                                is VerseItem -> VerseBlock(
                                    verse = item.verse,
                                    settings = state.settings,
                                    selection = selection,
                                    playing = state.recitation.playingVerse ==
                                        (item.verse.surah to item.verse.ayah),
                                    layoutLayers = state.layoutLayers,
                                    defaultLayer = state.defaultLayer,
                                    persian = persian,
                                    onToggle = { element ->
                                        selection = selection.toggle(element)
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
 */
@Composable
private fun VerseBlock(
    verse: QuranVerse,
    settings: ReadingSettings,
    selection: VerseSelection,
    playing: Boolean,
    layoutLayers: List<PageLayer>,
    defaultLayer: PageLayer?,
    persian: Boolean,
    onToggle: (VerseElement) -> Unit,
    onFocusBounds: (androidx.compose.ui.geometry.Rect?) -> Unit,
) {
    val quran = LocalQuranColors.current
    val geometry = LocalHawraaGeometry.current
    val reader = geometry.reader
    val verseSelected = selection.isSelected(verse.surah, verse.ayah, VerseLayer.VERSE)
    val focused = selection.isFocused(verse.surah, verse.ayah)
    // Tapping the Arabic peeks at its translations even with translations switched off — a
    // lookup, not a mode change: nothing is selected and the setting is untouched.
    val showTranslations = settings.showTranslation || focused

    // The arranged layers that actually have text in the bundle: a layer the content lacks gets
    // neither a pane nor a rule — the run reports the miss, the page never shows an empty pane.
    val arranged = layoutLayers
        .filter { it.kind != PageLayerKind.VERSE }
        .mapNotNull { layer -> verse.layerText(layer.key)?.let { layer to it } }
    val defaultTranslation = if (arranged.isEmpty() && showTranslations) {
        verse.translations.firstOrNull()
    } else {
        null
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = geometry.spacing.xs)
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
            // Round 7 (D58 revised): the verse frame wraps the Arabic pane AND the verse-number
            // marker; the marker is vertically centred against the Arabic. The number is no longer
            // a bare sibling — scripture + its number are one framed unit. Translation layers are
            // unframed; the rule above each names it.
            val verseShape = RoundedCornerShape(geometry.radius.lg)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = geometry.spacing.xs)
                    .clip(verseShape)
                    .border(geometry.glass.borderWidth, quran.hairline, verseShape)
                    .padding(horizontal = geometry.spacing.xxs, vertical = geometry.spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Pane(
                        selected = verseSelected,
                        playing = playing,
                        tag = "verse-${verse.key}",
                        onClick = { onToggle(VerseElement.verse(verse.surah, verse.ayah)) },
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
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
                }
                Spacer(Modifier.width(reader.ornamentGap))
                MahiMark(
                    number = verse.ayah,
                    size = reader.ornamentSize,
                    highlight = when {
                        verseSelected -> quran.mark
                        playing -> quran.accent
                        else -> null
                    },
                    playing = playing,
                )
            }

            arranged.forEach { (layer, text) ->
                val layerKind = if (layer.kind == PageLayerKind.TAFSIR) {
                    VerseLayer.COMMENTARY
                } else {
                    VerseLayer.TRANSLATION
                }
                Spacer(Modifier.height(reader.layerSpacing))
                VerseDivider(
                    modifier = Modifier.padding(
                        start = reader.translationIndent,
                        end = geometry.spacing.xs,
                    ),
                    label = layer.shortName(persian),
                    kind = if (layer.kind == PageLayerKind.TAFSIR) {
                        LayerMark.TAFSIR
                    } else {
                        LayerMark.TRANSLATION
                    },
                    narrated = layer.hasAudio,
                )
                Pane(
                    selected = selection.isSelected(verse.surah, verse.ayah, layerKind, layer.key),
                    playing = false,
                    tag = "layer-${layer.key}",
                    modifier = Modifier.padding(
                        start = reader.translationIndent,
                        end = geometry.spacing.xs,
                    ),
                    onClick = {
                        onToggle(VerseElement(verse.surah, verse.ayah, layerKind, layer.key))
                    },
                ) {
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = Estedad),
                        color = quran.translation,
                        textAlign = TextAlign.Start,
                        lineHeight = 22.sp,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            defaultTranslation?.let { translation ->
                // The rule names the layer only when the state actually knows it — a key the
                // default arrangement does not carry gets the plain ornament, never a wrong name.
                val layer = defaultLayer?.takeIf { it.key == translation.key }
                Spacer(Modifier.height(reader.layerSpacing))
                VerseDivider(
                    modifier = Modifier.padding(
                        start = reader.translationIndent,
                        end = geometry.spacing.xs,
                    ),
                    label = layer?.shortName(persian),
                    kind = LayerMark.TRANSLATION,
                    narrated = layer?.hasAudio == true,
                )
                Pane(
                    selected = selection.isSelected(
                        verse.surah,
                        verse.ayah,
                        VerseLayer.TRANSLATION,
                        translation.key,
                    ),
                    playing = false,
                    tag = "translation-${verse.key}-${translation.key}",
                    modifier = Modifier.padding(
                        start = reader.translationIndent,
                        end = geometry.spacing.xs,
                    ),
                    onClick = {
                        onToggle(
                            VerseElement.translation(verse.surah, verse.ayah, translation.key),
                        )
                    },
                ) {
                    Text(
                        text = translation.text,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = Estedad),
                        color = quran.translation,
                        textAlign = TextAlign.Start,
                        lineHeight = 22.sp,
                        modifier = Modifier.fillMaxWidth(),
                    )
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

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(geometry.radius.lg))
            .background(wash)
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
            .padding(horizontal = geometry.spacing.sm, vertical = geometry.reader.panePaddingV),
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
