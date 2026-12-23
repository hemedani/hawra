package ir.hawraa.quran.ui.screens.reader

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.hawraa.quran.R
import ir.hawraa.quran.core.HapticIntent
import ir.hawraa.quran.core.rememberHaptics
import ir.hawraa.quran.domain.quran.MoveProblem
import ir.hawraa.quran.domain.quran.MoveQuery
import ir.hawraa.quran.domain.quran.MoveTarget
import ir.hawraa.quran.domain.quran.toPersianDigits
import ir.hawraa.quran.ui.components.BubbleButton
import ir.hawraa.quran.ui.components.GlassSegments
import ir.hawraa.quran.ui.components.GlassSheet
import ir.hawraa.quran.ui.components.ICON_GLYPHS
import ir.hawraa.quran.ui.components.Icon
import ir.hawraa.quran.ui.quran.diamond
import ir.hawraa.quran.ui.quran.hairline
import ir.hawraa.quran.ui.theme.Estedad
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalHawraaTokens
import kotlin.math.max
import kotlin.math.min

/**
 * The quick-move sheet: **the atlas of the mushaf**, with a command line on top
 * (`docs/DESIGN.md` §10.9, rounds 5–6 D54/D55).
 *
 * ## The idea
 *
 * Surah, juz, hizb, page and ayah are not five destinations to choose between — they are five
 * scales of *one* position. Every other "go to" in this genre asks the reader to pick a category
 * first (a tab, a dropdown, a segmented control) and then hunt inside it, which means translating
 * "I want al-Kahf 10" into "I want a surah, therefore I tap the surah tab". The atlas removes that
 * step: there is **one thumb on one map of the book**, the map is divided three ways at once, and
 * the coordinates underneath always agree because they are read off the same place.
 *
 * ## The command line (round 6, D55)
 *
 * A map answers "where is it" but not "where is al-Kahf 10", which is something a reader already
 * knows and does not want to hunt for. So the sheet opens with a field that understands what they
 * know — a page number, a surah name with an ayah, a juz or a hizb — and the map **follows the
 * field**: every keystroke moves the needle, so "did it understand me?" is answered before anything
 * is committed. The field never scrolls the reader; only the button does.
 *
 * Typing and dragging are one sentence in two directions, and they meet in [QuickMoveState]:
 * typing sets the position, dragging clears the text (a query that no longer describes the needle
 * would be a lie), and both leave the map and the four coordinates saying the same thing.
 *
 * ## Why it needs no explaining
 *
 * - The map is the book: the top band is the surahs, in order, at their true lengths. Al-Baqarah
 *   is visibly the long one. Nothing has to be labelled for that to be true.
 * - One needle, and it moves when you touch the map. There is nothing else to touch.
 * - The ayah ribbon is the *same* gesture, one level finer, and it only appears where it means
 *   something: inside the surah you have chosen.
 * - A bare number that could mean several things is not guessed at silently: the sheet asks, in one
 *   line, and offers the readings as pills.
 * - The button names the page it will open. There is no "apply".
 *
 * ## Motion
 *
 * Nothing animates: this is a map, and a map that slides under the finger is harder to read than
 * one that stays put. The feedback is the needle, the four readouts, the line under the field, and
 * a haptic tick when the needle crosses into another surah.
 *
 * The body is [QuickMoveBody] so a screenshot test can compose it outside the dialog window
 * (AD25) — `ModalBottomSheet` renders in its own window, which `captureToImage()` never sees.
 */
@Composable
fun QuickMoveSheet(
    atlas: MushafAtlas,
    surah: Int,
    ayah: Int,
    persian: Boolean,
    onDismiss: () -> Unit,
    onGo: (surah: Int, ayah: Int) -> Unit,
    initialTab: MoveTab = MoveTab.MAP,
) {
    GlassSheet(
        onDismiss = onDismiss,
        title = stringResource(R.string.reader_move_title),
        icon = "quickMove",
    ) {
        QuickMoveSheetContent(
            atlas = atlas,
            surah = surah,
            ayah = ayah,
            persian = persian,
            onGo = onGo,
            initialTab = initialTab,
        )
    }
}

/**
 * The sheet's body without the sheet: the three tabs (map · surahs · pages) and whichever
 * panel is selected. Shared by [QuickMoveSheet] and the screenshot harness so a capture of the
 * modal is the real sheet, not a look-alike.
 */
@Composable
internal fun QuickMoveSheetContent(
    atlas: MushafAtlas,
    surah: Int,
    ayah: Int,
    persian: Boolean,
    onGo: (surah: Int, ayah: Int) -> Unit,
    initialTab: MoveTab = MoveTab.MAP,
) {
    val state = rememberQuickMoveState(atlas, surah, ayah)
    val tab = remember(initialTab) { mutableStateOf(initialTab) }
    val geometry = LocalHawraaGeometry.current
    // The keyboard lifts the whole sheet body — including the fixed action footer — the same
    // way the preset editor's sheet does, so the Go button is never buried on a small screen.
    Column(modifier = Modifier.fillMaxWidth().imePadding()) {
        GlassSegments(
            options = MoveTab.entries,
            selected = tab.value,
            onSelect = { tab.value = it },
            label = { stringResource(it.labelRes) },
            modifier = Modifier.padding(bottom = geometry.spacing.md),
            testTagOf = { "move-tab-${it.name.lowercase()}" },
        )
        when (tab.value) {
            MoveTab.MAP -> QuickMoveBody(
                state = state,
                atlas = atlas,
                persian = persian,
                onGo = { onGo(state.surah, state.ayah) },
            )
            MoveTab.SURAHS -> SurahJumpPanel(
                atlas = atlas,
                persian = persian,
                currentSurah = state.surah,
                onGoToSurah = { surah -> onGo(surah, 1) },
            )
            MoveTab.PAGES -> PageJumpPanel(
                atlas = atlas,
                persian = persian,
                currentPage = state.page + 1,
                onGoToPage = { page ->
                    val stop = atlas.stop(atlas.indexOfPage(page))
                    onGo(stop.surah, stop.ayah)
                },
            )
        }
    }
}

/**
 * The one place the field, the map and the readouts meet (round 6, D55).
 *
 * A query, a page and a verse — everything else is derived: [page] is where the needle sits,
 * [surah]/[ayah] are the verse the reader would land on, and [resolution] is what the text means
 * right now. Keeping the derived facts *as* state rather than recomputing them in the body is what
 * lets a keystroke move the map without the map and the field ever disagreeing for a frame.
 *
 * [picked] is the reader's answer to an ambiguous number. It is reset whenever the text changes,
 * because a choice about «۵» means nothing once the text says «۵۳:۱۲».
 */
@Stable
class QuickMoveState internal constructor(
    private val atlas: MushafAtlas,
    surah: Int,
    ayah: Int,
) {
    private val book = atlas.book

    var query by mutableStateOf("")
        private set

    /** The interpretation the reader picked among the pills, or null for "the primary one". */
    var picked by mutableStateOf<MoveTarget?>(null)
        private set

    var resolution by mutableStateOf(MoveQuery.parse("", book, surah))
        private set

    /** Atlas index under the needle. */
    var page by mutableIntStateOf(atlas.pageIndexOf(surah, ayah))
        private set

    /** The surah of the destination verse — not necessarily the page's first surah. */
    var surah by mutableIntStateOf(surah)
        private set

    /** The ayah of the destination verse, which the ribbon scopes to. */
    var ayah by mutableIntStateOf(ayah)
        private set

    val target: MoveTarget? get() = picked ?: resolution.primary

    val options: List<MoveTarget> get() = resolution.options

    val ayahCount: Int get() = atlas.surah(surah)?.ayahCount ?: 1

    /** A keystroke: reparse, then move the needle to whatever the text now means. */
    fun type(value: String) {
        query = value
        picked = null
        resolution = MoveQuery.parse(value, book, surah)
        apply()
    }

    /** A tap on one of the readings offered for an ambiguous number. */
    fun pick(option: MoveTarget) {
        picked = option
        apply()
    }

    /** A drag on the map. The text described the old needle, so it goes. */
    fun scrubPage(index: Int) {
        forgetQuery()
        moveToPage(index)
    }

    /** A drag on the ayah ribbon: the page follows the verse, because the verse is on it. */
    fun scrubAyah(value: Int) {
        forgetQuery()
        ayah = value.coerceIn(1, ayahCount)
        page = atlas.pageIndexOf(surah, ayah)
    }

    private fun forgetQuery() {
        query = ""
        picked = null
        resolution = MoveQuery.parse("", book, surah)
    }

    private fun apply() {
        when (val target = target) {
            is MoveTarget.Page -> moveToPage(atlas.indexOfPage(target.page))
            is MoveTarget.SurahAyah -> {
                page = atlas.pageIndexOf(target.surah, target.ayah)
                surah = target.surah
                ayah = target.ayah
            }
            is MoveTarget.Juz -> moveToPage(atlas.juzStartIndex(target.juz))
            is MoveTarget.Hizb -> moveToPage(atlas.hizbStartIndex(target.hizb))
            null -> Unit
        }
    }

    private fun moveToPage(index: Int) {
        val clamped = index.coerceIn(0, atlas.pageCount - 1)
        val stop = atlas.stop(clamped)
        page = clamped
        surah = stop.surah
        ayah = stop.ayah
    }
}

@Composable
fun rememberQuickMoveState(atlas: MushafAtlas, surah: Int, ayah: Int): QuickMoveState =
    remember(atlas, surah, ayah) { QuickMoveState(atlas, surah, ayah) }

/**
 * The sheet's content without the sheet: the command line, the map, the ayah ribbon, the four
 * coordinates and the one action. Split out so it can be captured and reviewed on its own (AD25).
 */
@Composable
internal fun QuickMoveBody(
    state: QuickMoveState,
    atlas: MushafAtlas,
    persian: Boolean,
    onGo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalHawraaTokens.current
    val geo = LocalHawraaGeometry.current
    val digits: (Int) -> String = { if (persian) it.toPersianDigits() else it.toString() }

    Column(modifier.fillMaxWidth()) {
        // The fields, map and readouts scroll between the tabs and the action footer. `fill =
        // false` keeps a short body at its natural height while a tall one (or one squeezed by
        // the keyboard) is capped at the remaining space and scrolls, so the footer never leaves
        // the screen — the same contract as the preset editor sheet.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
        ) {
            Spacer(Modifier.height(geo.spacing.xs))

            // ---- the command line ----
            MoveSearchField(
                query = state.query,
                onQuery = state::type,
                onGo = onGo,
            )

            // ---- what it meant, in one line: the rule, stated live ----
            Spacer(Modifier.height(geo.spacing.sm))
            MoveNote(state = state, atlas = atlas, persian = persian)

            // ---- the readings of an ambiguous number ----
            if (state.options.size > 1) {
                Spacer(Modifier.height(geo.spacing.sm))
                MoveOptions(
                    options = state.options,
                    selected = state.target,
                    atlas = atlas,
                    persian = persian,
                    onPick = state::pick,
                )
            }

            Spacer(Modifier.height(geo.spacing.lg))

            // ---- the map: surah · juz · hizb, and a ruler of pages ----
            AtlasRibbon(
                atlas = atlas,
                pageIndex = state.page,
                label = stringResource(R.string.marker_page, digits(atlas.stop(state.page).page)),
                onScrub = state::scrubPage,
            )

            Spacer(Modifier.height(geo.spacing.lg))

            // ---- the same gesture, one level finer: the ayah inside this surah ----
            if (state.ayahCount > 1) {
                Text(
                    text = stringResource(
                        R.string.reader_move_ayah_of,
                        digits(state.ayah),
                        digits(state.ayahCount),
                    ),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = Estedad),
                    color = tokens.textSecondary,
                )
                Spacer(Modifier.height(geo.spacing.xs))
                AyahRibbon(
                    ayahCount = state.ayahCount,
                    ayah = state.ayah,
                    onScrub = state::scrubAyah,
                )
                Spacer(Modifier.height(geo.spacing.lg))
            }

            // ---- the four coordinates, read off the same place ----
            Row(
                modifier = Modifier.fillMaxWidth().testTag("quick-move-readout"),
                horizontalArrangement = Arrangement.spacedBy(geo.atlas.readoutGap),
                verticalAlignment = Alignment.Bottom,
            ) {
                Coordinate(
                    label = stringResource(R.string.reader_move_surah),
                    value = atlas.book.nameOf(state.surah, persian),
                    modifier = Modifier.weight(1f),
                )
                Coordinate(
                    label = stringResource(R.string.reader_move_juz),
                    value = digits(atlas.stop(state.page).juz),
                )
                Coordinate(
                    label = stringResource(R.string.reader_move_hizb),
                    value = digits(atlas.stop(state.page).hizb),
                )
                Coordinate(
                    label = stringResource(R.string.reader_move_page),
                    value = digits(atlas.stop(state.page).page),
                )
            }

            Spacer(Modifier.height(geo.spacing.lg))
        }

        // ---- the one action, pinned above the keyboard and it says where it goes ----
        //
        // A query the sheet could not read dims it rather than letting it through: the button's
        // own label is a page number, and a page number that answers a question nobody could
        // answer is worse than a button that visibly has nothing to do.
        val blocked = state.resolution.problem != null
        MoveGoAction(
            blocked = blocked,
            label = stringResource(
                R.string.reader_move_go,
                digits(atlas.stop(state.page).page),
            ),
            onClick = onGo,
        )
        Spacer(Modifier.height(geo.spacing.sm))
    }
}

/** The destination-naming action, pinned as the sheet's footer so the keyboard cannot bury it. */
@Composable
private fun MoveGoAction(
    blocked: Boolean,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalHawraaTokens.current
    val geo = LocalHawraaGeometry.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(geo.atlas.goHeight)
            .clip(RoundedCornerShape(geo.radius.pill))
            .background(if (blocked) tokens.glassFill else tokens.accent)
            .clickable(enabled = !blocked, onClick = onClick)
            .testTag("quick-move-go"),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = Estedad),
            color = if (blocked) tokens.textTertiary else tokens.onAccent,
        )
    }
}

/**
 * The command line: a glass capsule that reads like a search box and behaves like one.
 *
 * `KeyboardType.Text` rather than `Number`, because half of what it accepts is a surah name, and
 * `ImeAction.Go` because a reader who has typed a destination has finished — making them reach for
 * the button under the map would be a second gesture for one intent.
 */
@Composable
private fun MoveSearchField(
    query: String,
    onQuery: (String) -> Unit,
    onGo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalHawraaTokens.current
    val geo = LocalHawraaGeometry.current
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(geo.radius.pill)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(geo.atlas.searchHeight)
            .clip(shape)
            .background(tokens.glassFill)
            .border(
                BorderStroke(
                    geo.glass.borderWidth,
                    if (focused) tokens.accent.copy(alpha = 0.7f) else tokens.glassBorder,
                ),
                shape,
            )
            .padding(start = geo.spacing.md, end = geo.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(geo.spacing.sm),
    ) {
        Icon(
            name = "search",
            contentDescription = null,
            tint = if (focused) tokens.text else tokens.textSecondary,
            size = geo.icons.md,
        )
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(
                    text = stringResource(R.string.reader_move_search_placeholder),
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = Estedad),
                    color = tokens.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQuery,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = Estedad,
                    color = tokens.text,
                ),
                cursorBrush = SolidColor(tokens.accent),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Go,
                ),
                keyboardActions = KeyboardActions(onGo = { onGo() }),
                interactionSource = interaction,
                modifier = Modifier.fillMaxWidth().testTag("quick-move-search"),
            )
        }
        if (query.isNotEmpty()) {
            BubbleButton(
                icon = ICON_GLYPHS.getValue("close"),
                contentDescription = stringResource(R.string.reader_move_search_clear),
                onClick = { onQuery("") },
                size = geo.controls.sm,
            )
        }
    }
}

/**
 * The line under the field. It is the sheet's whole explanation, and it never lies:
 *
 * - nothing typed → how it works, plus three examples that fill the field when tapped;
 * - understood → what it read, and where that lands;
 * - ambiguous → the question, whose answers are the pills below it;
 * - impossible → why, in the terms the reader typed.
 *
 * The examples are the documentation, so there is no other documentation.
 */
@Composable
private fun MoveNote(
    state: QuickMoveState,
    atlas: MushafAtlas,
    persian: Boolean,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalHawraaTokens.current
    val geo = LocalHawraaGeometry.current
    val digits: (Int) -> String = { if (persian) it.toPersianDigits() else it.toString() }
    val style = MaterialTheme.typography.labelSmall.copy(fontFamily = Estedad)

    Column(modifier.fillMaxWidth()) {
        val problem = state.resolution.problem
        val target = state.target
        when {
            state.query.isBlank() -> {
                Text(
                    text = stringResource(R.string.reader_move_hint),
                    style = style,
                    color = tokens.textTertiary,
                )
                Spacer(Modifier.height(geo.spacing.sm))
                Row(horizontalArrangement = Arrangement.spacedBy(geo.spacing.sm)) {
                    Example(stringResource(R.string.reader_move_example_page)) { state.type(it) }
                    Example(stringResource(R.string.reader_move_example_verse)) { state.type(it) }
                    Example(stringResource(R.string.reader_move_example_juz)) { state.type(it) }
                }
            }
            problem != null -> Text(
                text = problemText(problem, atlas, digits),
                style = style,
                color = tokens.danger,
            )
            state.options.size > 1 -> Text(
                text = stringResource(
                    R.string.reader_move_ambiguous,
                    digits(state.options.firstValue()),
                ),
                style = style,
                color = tokens.textSecondary,
            )
            target != null -> Text(
                text = targetText(target, atlas, persian, digits),
                style = style,
                color = tokens.textSecondary,
            )
        }
    }
}

/** One tappable example: documentation that fills the field instead of describing it. */
@Composable
private fun Example(text: String, onClick: (String) -> Unit) {
    val tokens = LocalHawraaTokens.current
    val geo = LocalHawraaGeometry.current
    val shape = RoundedCornerShape(geo.radius.pill)
    Box(
        modifier = Modifier
            .height(geo.atlas.optionHeight)
            .clip(shape)
            .border(BorderStroke(geo.glass.borderWidth, tokens.glassBorder), shape)
            .clickable { onClick(text) }
            .padding(horizontal = geo.spacing.md),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = Estedad),
            color = tokens.textSecondary,
            maxLines = 1,
        )
    }
}

/**
 * The readings of an ambiguous number, as pills.
 *
 * «صفحه ۵» · «جزء ۵» · «حزب ۵» · «سورۀ مائده» — the kind word quiet, the value bright, and the one
 * currently previewed marked in the accent, which is the same "accent means current" rule the dock
 * and the play bubble follow. The surah reading shows a **name** rather than a number, because that
 * is what tells the reader it is a different kind of answer.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MoveOptions(
    options: List<MoveTarget>,
    selected: MoveTarget?,
    atlas: MushafAtlas,
    persian: Boolean,
    onPick: (MoveTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalHawraaTokens.current
    val geo = LocalHawraaGeometry.current
    val digits: (Int) -> String = { if (persian) it.toPersianDigits() else it.toString() }
    val shape = RoundedCornerShape(geo.radius.pill)

    FlowRow(
        modifier = modifier.fillMaxWidth().testTag("quick-move-options"),
        horizontalArrangement = Arrangement.spacedBy(geo.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(geo.spacing.sm),
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            val ink = if (isSelected) tokens.accent else tokens.text
            val quiet = if (isSelected) tokens.accent.copy(alpha = 0.8f) else tokens.textTertiary
            val (kind, value) = optionParts(option, atlas, persian, digits)
            Row(
                modifier = Modifier
                    .height(geo.atlas.optionHeight)
                    .clip(shape)
                    .background(if (isSelected) tokens.accent.copy(alpha = 0.14f) else tokens.glassFill)
                    .border(
                        BorderStroke(
                            geo.glass.borderWidth,
                            if (isSelected) tokens.accent.copy(alpha = 0.6f) else tokens.glassBorder,
                        ),
                        shape,
                    )
                    .clickable { onPick(option) }
                    .padding(horizontal = geo.spacing.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(geo.spacing.xs),
            ) {
                Text(
                    text = kind,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = Estedad),
                    color = quiet,
                    maxLines = 1,
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = Estedad,
                        letterSpacing = 0.sp,
                    ),
                    color = ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** The kind word and the value of one reading, ready to be set side by side. */
@Composable
private fun optionParts(
    target: MoveTarget,
    atlas: MushafAtlas,
    persian: Boolean,
    digits: (Int) -> String,
): Pair<String, String> = when (target) {
    is MoveTarget.Page -> stringResource(R.string.reader_move_page) to digits(target.page)
    is MoveTarget.Juz -> stringResource(R.string.reader_move_juz) to digits(target.juz)
    is MoveTarget.Hizb -> stringResource(R.string.reader_move_hizb) to digits(target.hizb)
    is MoveTarget.SurahAyah -> stringResource(R.string.reader_move_surah) to
        atlas.book.nameOf(target.surah, persian)
}

/** The reading the note states: «کهف ۱۲ · صفحۀ ۲۹۳», or just «صفحۀ ۱۱۵». */
@Composable
private fun targetText(
    target: MoveTarget,
    atlas: MushafAtlas,
    persian: Boolean,
    digits: (Int) -> String,
): String = when (target) {
    is MoveTarget.Page -> stringResource(R.string.reader_move_page_only, digits(target.page))
    is MoveTarget.Juz -> stringResource(
        R.string.reader_move_resolved,
        "${stringResource(R.string.reader_move_juz)} ${digits(target.juz)}",
        digits(atlas.stop(atlas.juzStartIndex(target.juz)).page),
    )
    is MoveTarget.Hizb -> stringResource(
        R.string.reader_move_resolved,
        "${stringResource(R.string.reader_move_hizb)} ${digits(target.hizb)}",
        digits(atlas.stop(atlas.hizbStartIndex(target.hizb)).page),
    )
    is MoveTarget.SurahAyah -> stringResource(
        R.string.reader_move_resolved,
        stringResource(
            R.string.reader_move_verse_label,
            atlas.book.nameOf(target.surah, persian),
            digits(target.ayah),
        ),
        digits(atlas.stop(atlas.pageIndexOf(target.surah, target.ayah)).page),
    )
}

/** Why nothing matched, said in the terms the reader used. */
@Composable
private fun problemText(
    problem: MoveProblem,
    atlas: MushafAtlas,
    digits: (Int) -> String,
): String = when (problem) {
    MoveProblem.NoMatch -> stringResource(R.string.reader_move_not_found)
    MoveProblem.PageOutOfRange ->
        stringResource(R.string.reader_move_page_range, digits(atlas.pageCount))
    MoveProblem.SurahOutOfRange ->
        stringResource(R.string.reader_move_surah_range, digits(atlas.surahCount))
    MoveProblem.JuzOutOfRange ->
        stringResource(R.string.reader_move_juz_range, digits(atlas.juzCount))
    MoveProblem.HizbOutOfRange ->
        stringResource(R.string.reader_move_hizb_range, digits(atlas.hizbCount))
    is MoveProblem.AyahOutOfRange -> stringResource(
        R.string.reader_move_ayah_range,
        atlas.book.nameOf(problem.surah, persian = true),
        digits(problem.max),
    )
}

/** The number an ambiguous query was typed as, so the question can be asked in the reader's digits. */
private fun List<MoveTarget>.firstValue(): Int = when (val first = first()) {
    is MoveTarget.Page -> first.page
    is MoveTarget.Juz -> first.juz
    is MoveTarget.Hizb -> first.hizb
    is MoveTarget.SurahAyah -> first.surah
}

/**
 * The map: three bands of the book's own divisions, one needle, one ruler.
 *
 * The bands are drawn from the atlas boundaries, so they are **true to the book** — a band is as
 * wide as its surah is long. That is what makes the map legible without a legend: the reader
 * recognises the shape of the mushaf they already know.
 *
 * Direction is honoured by mirroring the *coordinate*, not the drawing: page one sits at the
 * leading edge in both locales, which in Persian is the right edge.
 */
@Composable
private fun AtlasRibbon(
    atlas: MushafAtlas,
    pageIndex: Int,
    label: String,
    onScrub: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalHawraaTokens.current
    val geo = LocalHawraaGeometry.current.atlas
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val haptics = rememberHaptics()
    val count = atlas.pageCount
    val surahBounds = remember(atlas) { atlas.surahBoundaries() }
    val juzBounds = remember(atlas) { atlas.juzBoundaries() }
    val hizbBounds = remember(atlas) { atlas.hizbBoundaries() }
    val stop = atlas.stop(pageIndex)
    val surahIndex = remember(atlas, stop.surah) {
        atlas.surahs.indexOfFirst { it.number == stop.surah }.coerceAtLeast(0)
    }

    // The scrub lambda outlives the composition that created it, so it reads the live page and
    // callback through updated state rather than capturing a stale frame.
    val livePage by rememberUpdatedState(pageIndex)
    val liveOnScrub by rememberUpdatedState(onScrub)
    val liveSurah by rememberUpdatedState(stop.surah)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(geo.height)
            .testTag("quick-move-atlas")
            .semantics { contentDescription = label }
            .scrub(rtl) { fraction ->
                val index = (fraction * count).toInt().coerceIn(0, count - 1)
                if (index != livePage) {
                    val crossed = atlas.stop(index).surah != liveSurah
                    liveOnScrub(index)
                    if (crossed) haptics.trigger(HapticIntent.Select)
                }
            },
    ) {
        val w = size.width
        val gap = geo.bandGap.toPx()
        val surahH = geo.surahBand.toPx()
        val juzTop = surahH + gap
        val juzH = geo.juzBand.toPx()
        val hizbTop = juzTop + juzH + gap
        val hizbH = geo.hizbBand.toPx()
        val rulerTop = hizbTop + hizbH + gap
        val rulerH = geo.ruler.toPx()
        val rulerY = rulerTop + rulerH

        fun xOf(index: Int): Float {
            val f = index.toFloat() / count
            return if (rtl) w * (1f - f) else w * f
        }

        val track = tokens.glassFill
        val divider = tokens.textTertiary.copy(alpha = 0.45f)
        val activeFill = tokens.accent.copy(alpha = 0.34f)
        val activeEdge = tokens.accent.copy(alpha = 0.7f)

        fun band(bounds: IntArray, active: Int, top: Float, height: Float, knots: Boolean) {
            drawRoundRect(
                color = track,
                topLeft = Offset(0f, top),
                size = Size(w, height),
                cornerRadius = CornerRadius(height / 2f),
            )
            // The active division, filled: the reader's own place in this band.
            if (active in bounds.indices) {
                val from = bounds[active]
                val to = if (active + 1 < bounds.size) bounds[active + 1] else count
                val a = xOf(from)
                val b = xOf(to)
                val left = min(a, b)
                val right = max(a, b)
                if (right - left > 0.5f) {
                    drawRoundRect(
                        color = activeFill,
                        topLeft = Offset(left, top),
                        size = Size(right - left, height),
                        cornerRadius = CornerRadius(height / 2f),
                    )
                }
            }
            // Division boundaries: a hairline where two surahs meet, a knot where two juz do —
            // the juz are the coarse milestones of a recitation and deserve the heavier mark.
            bounds.forEachIndexed { i, at ->
                if (i == 0 || i == bounds.lastIndex) return@forEachIndexed
                val x = xOf(at)
                if (knots) {
                    diamond(x, top + height / 2f, height * 0.26f, activeEdge)
                } else {
                    drawRect(
                        color = divider,
                        topLeft = Offset(x - 0.5f, top + height * 0.22f),
                        size = Size(1f, height * 0.56f),
                    )
                }
            }
        }

        band(surahBounds, surahIndex, 0f, surahH, knots = false)
        band(juzBounds, stop.juz - 1, juzTop, juzH, knots = true)
        band(hizbBounds, stop.hizb - 1, hizbTop, hizbH, knots = false)

        // The page ruler: a tick every twenty pages, a taller one every hundred. This is the only
        // place the map states a number, and it is what turns "somewhere in the book" into "about
        // a third of the way in".
        drawRect(
            color = tokens.textTertiary.copy(alpha = 0.6f),
            topLeft = Offset(0f, rulerY - 1f),
            size = Size(w, 1f),
        )
        var at = 0
        while (at <= count) {
            val x = xOf(at)
            val tall = at % 100 == 0
            val tick = if (tall) rulerH else rulerH * 0.45f
            drawRect(
                color = if (tall) tokens.accent.copy(alpha = 0.85f) else divider,
                topLeft = Offset(x - 0.5f, rulerY - tick),
                size = Size(1f, tick),
            )
            at += 20
        }

        // The needle: the one thing the finger holds. A halo so it stays findable on a busy map,
        // then the line, then a diamond pin at each end in the page's own knot vocabulary.
        val nx = xOf(pageIndex)
        val halo = geo.halo.toPx()
        drawRoundRect(
            color = tokens.accent.copy(alpha = 0.12f),
            topLeft = Offset(nx - halo / 2f, 0f),
            size = Size(halo, rulerY),
            cornerRadius = CornerRadius(halo / 2f),
        )
        drawRect(
            color = tokens.accent,
            topLeft = Offset(nx - geo.needle.toPx() / 2f, 0f),
            size = Size(geo.needle.toPx(), rulerY),
        )
        val pin = geo.knot.toPx() / 2f
        diamond(nx, pin * 0.7f, pin, tokens.accent)
        diamond(nx, rulerY - pin * 0.7f, pin, tokens.accent)
    }
}

/**
 * The ayah ribbon: the same scrub, scoped to the surah the reader has chosen.
 *
 * It only exists inside a surah because that is the only place an ayah number means anything —
 * "ayah 10" alone is not a position, and a picker that offered it would be offering a riddle.
 */
@Composable
private fun AyahRibbon(
    ayahCount: Int,
    ayah: Int,
    onScrub: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalHawraaTokens.current
    val geo = LocalHawraaGeometry.current.atlas
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val liveAyah by rememberUpdatedState(ayah)
    val liveOnScrub by rememberUpdatedState(onScrub)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(geo.ayahHeight)
            .testTag("quick-move-ayah")
            .scrub(rtl) { fraction ->
                val value = (fraction * ayahCount).toInt().coerceIn(0, ayahCount - 1) + 1
                if (value != liveAyah) liveOnScrub(value)
            },
    ) {
        val w = size.width
        val h = size.height
        val cy = h / 2f

        fun xOf(index: Int): Float {
            // Ayahs are 1-based: the ribbon's ends are the first and the last ayah, so the thumb
            // can reach both without overshooting the track.
            val f = if (ayahCount <= 1) 0.5f else (index - 1).toFloat() / (ayahCount - 1)
            return if (rtl) w * (1f - f) else w * f
        }

        hairline(0f, w, cy, tokens.textTertiary.copy(alpha = 0.45f), 1.dp.toPx())
        // One tick per ayah: at 286 ayahs this reads as a comb, which is honest — the reader is
        // looking at the rhythm of the surah, not at individual numbers.
        val tick = geo.ayahTick.toPx()
        for (i in 1..ayahCount) {
            val x = xOf(i)
            drawRect(
                color = tokens.textTertiary.copy(alpha = 0.62f),
                topLeft = Offset(x - 0.5f, cy - tick / 2f),
                size = Size(1f, tick),
            )
        }
        val x = xOf(ayah)
        val glow = geo.halo.toPx()
        drawRoundRect(
            color = tokens.accent.copy(alpha = 0.14f),
            topLeft = Offset(x - glow / 2f, 0f),
            size = Size(glow, h),
            cornerRadius = CornerRadius(glow / 2f),
        )
        val active = geo.ayahTickActive.toPx()
        drawRect(
            color = tokens.accent,
            topLeft = Offset(x - geo.needle.toPx() / 2f, cy - active / 2f),
            size = Size(geo.needle.toPx(), active),
        )
        diamond(x, cy, geo.knot.toPx() / 2.6f, tokens.accent)
    }
}

/** One of the four coordinates: a quiet label over a value the reader is actually reading. */
@Composable
private fun Coordinate(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalHawraaTokens.current
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = Estedad),
            color = tokens.textTertiary,
            maxLines = 1,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = Estedad,
                letterSpacing = 0.sp,
            ),
            color = tokens.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Turns a whole strip into a scrubber: a tap places the thumb, a drag moves it, and the fraction
 * is reported **in reading order** so callers never have to think about RTL.
 *
 * One detector rather than a tap detector plus a drag detector: two gesture detectors on one node
 * race each other, and the loser is decided by slop thresholds the reader cannot see.
 */
private fun Modifier.scrub(rtl: Boolean, onFraction: (Float) -> Unit): Modifier =
    pointerInput(rtl) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val width = size.width.toFloat().coerceAtLeast(1f)
            fun report(x: Float) {
                val raw = (x / width).coerceIn(0f, 1f)
                onFraction(if (rtl) 1f - raw else raw)
            }
            report(down.position.x)
            down.consume()
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                report(change.position.x)
                change.consume()
            }
        }
    }

/** The quick-move modes, as a dedicated tab choice (round 7, surahs added with the home sheet). */
enum class MoveTab(val labelRes: Int) {
    /** The atlas map + command line. */
    MAP(R.string.reader_move_tab_map),

    /** A focused surah-navigator: pick a surah name and jump straight to its opening. */
    SURAHS(R.string.reader_move_tab_surahs),

    /** A focused page-navigator: pick a page number and jump straight to it. */
    PAGES(R.string.reader_move_tab_pages),
}

/**
 * **Surah mode**: the focused surah navigator, the peer of [PageJumpPanel].
 *
 * Every surah is a button showing its number and name; tapping one jumps to that surah's opening
 * (its banner and first verse). The grid opens at the surah the reader is already in, so the
 * current position is visible without hunting for it.
 */
@Composable
fun SurahJumpPanel(
    atlas: MushafAtlas,
    persian: Boolean,
    currentSurah: Int,
    onGoToSurah: (surah: Int) -> Unit,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val surahs = atlas.surahs
    val digits: (Int) -> String = { if (persian) it.toPersianDigits() else it.toString() }
    val startIndex = remember(atlas, currentSurah) {
        surahs.indexOfFirst { it.number == currentSurah }.coerceAtLeast(0)
    }
    val gridState = rememberLazyGridState(initialFirstVisibleItemIndex = startIndex)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = geometry.spacing.sm)
            .testTag("quick-move-surahs-panel"),
    ) {
        Text(
            text = stringResource(
                R.string.reader_move_surah_of,
                digits(currentSurah),
                digits(atlas.surahCount),
            ),
            style = MaterialTheme.typography.headlineSmall.copy(fontFamily = Estedad),
            color = tokens.text,
        )
        Spacer(Modifier.height(geometry.spacing.md))
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = geometry.atlas.surahCellMin),
            state = gridState,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = geometry.atlas.pagesGridMax),
            horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
            contentPadding = PaddingValues(bottom = geometry.spacing.md),
        ) {
            items(surahs.size) { index ->
                val span = surahs[index]
                SurahJumpButton(
                    number = span.number,
                    name = span.name(persian),
                    current = span.number == currentSurah,
                    persian = persian,
                    onClick = { onGoToSurah(span.number) },
                )
            }
        }
    }
}

/** One surah in the all-surahs grid: number and name, filled with the accent when current. */
@Composable
private fun SurahJumpButton(
    number: Int,
    name: String,
    current: Boolean,
    persian: Boolean,
    onClick: () -> Unit,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val shape = RoundedCornerShape(geometry.radius.sm)
    val numberText = if (persian) number.toPersianDigits() else number.toString()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (current) tokens.accent else tokens.canvasBase.copy(alpha = 0.5f))
            .border(
                BorderStroke(
                    geometry.glass.borderWidth,
                    if (current) tokens.accent else tokens.glassBorder,
                ),
                shape,
            )
            .clickable(
                onClickLabel = name,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = name }
            .padding(horizontal = geometry.spacing.sm, vertical = geometry.spacing.sm),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(geometry.spacing.xs),
        ) {
            Text(
                text = numberText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = Estedad,
                    fontFeatureSettings = "tnum",
                ),
                color = if (current) tokens.onAccent.copy(alpha = 0.8f) else tokens.textTertiary,
                maxLines = 1,
            )
            Text(
                text = name,
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = Estedad),
                color = if (current) tokens.onAccent else tokens.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * **Page mode** (round 7, revised round 8): the focused page navigator, separate from the atlas map.
 *
 * The reader who knows the page they want should not have to step there. A numeric field jumps to
 * the typed page, and beneath it the whole book is laid out as a scrollable grid of **every page as
 * its own button** — see it, tap it, land on it. The grid is the only scrollable part and is capped
 * ([MushafAtlas.pageCount]-ceilings aside) so the field stays in place above it. Every page resolves
 * through the same atlas index the map uses, so the two modes can never disagree.
 */
@Composable
fun PageJumpPanel(
    atlas: MushafAtlas,
    persian: Boolean,
    currentPage: Int,
    onGoToPage: (page: Int) -> Unit,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val pageCount = atlas.pageCount
    var page by remember { mutableIntStateOf(currentPage.coerceIn(1, pageCount)) }
    val digits: (Int) -> String = { if (persian) it.toPersianDigits() else it.toString() }
    // Open the grid at the page the reader is on, not at page one: the whole point of the grid is
    // to see where you are and what is nearby.
    val gridState = rememberLazyGridState(
        initialFirstVisibleItemIndex = (currentPage - 1).coerceAtLeast(0),
    )

    fun setPage(value: Int) { page = value.coerceIn(1, pageCount) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = geometry.spacing.sm)
            .testTag("quick-move-pages-panel"),
    ) {
        Text(
            text = stringResource(R.string.reader_move_page_of, digits(page), digits(pageCount)),
            style = MaterialTheme.typography.headlineSmall.copy(fontFamily = Estedad),
            color = tokens.text,
        )
        Spacer(Modifier.height(geometry.spacing.md))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(geometry.spacing.md),
        ) {
            BasicTextField(
                value = page.toString(),
                onValueChange = { raw -> setPage(raw.filter { it.isDigit() }.toIntOrNull() ?: page) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { onGoToPage(page) }),
                textStyle = MaterialTheme.typography.titleMedium.copy(fontFamily = Estedad, color = tokens.text),
                cursorBrush = SolidColor(tokens.accent),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(geometry.radius.pill))
                    .background(tokens.canvasBase.copy(alpha = 0.5f))
                    .border(BorderStroke(geometry.glass.borderWidth, tokens.glassBorder), RoundedCornerShape(geometry.radius.pill))
                    .padding(horizontal = geometry.spacing.lg, vertical = geometry.spacing.md),
            )
            BubbleButton(
                icon = ICON_GLYPHS.getValue("quickMove"),
                contentDescription = stringResource(R.string.reader_move_page_go),
                onClick = { onGoToPage(page) },
                size = geometry.controls.lg,
            )
        }
        Spacer(Modifier.height(geometry.spacing.md))
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = geometry.atlas.pageCellMin),
            state = gridState,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = geometry.atlas.pagesGridMax),
            horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
            contentPadding = PaddingValues(bottom = geometry.spacing.md),
        ) {
            items(pageCount) { index ->
                PageJumpButton(
                    page = index + 1,
                    current = index + 1 == page,
                    persian = persian,
                    onClick = { onGoToPage(index + 1) },
                )
            }
        }
    }
}

/** One page in the all-pages grid: a real button, filled with the accent when it is the pending page. */
@Composable
private fun PageJumpButton(
    page: Int,
    current: Boolean,
    persian: Boolean,
    onClick: () -> Unit,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val shape = RoundedCornerShape(geometry.radius.sm)
    val label = stringResource(
        R.string.reader_move_page_only,
        if (persian) page.toPersianDigits() else page.toString(),
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (current) tokens.accent else tokens.canvasBase.copy(alpha = 0.5f))
            .border(
                BorderStroke(
                    geometry.glass.borderWidth,
                    if (current) tokens.accent else tokens.glassBorder,
                ),
                shape,
            )
            .clickable(
                onClickLabel = label,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = label }
            .padding(vertical = geometry.spacing.sm),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (persian) page.toPersianDigits() else page.toString(),
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = Estedad),
            color = if (current) tokens.onAccent else tokens.text,
            maxLines = 1,
        )
    }
}
