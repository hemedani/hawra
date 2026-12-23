package ir.hawraa.quran.ui.screens.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.hawraa.quran.R
import ir.hawraa.quran.core.HapticIntent
import ir.hawraa.quran.core.rememberHaptics
import ir.hawraa.quran.data.search.SavedSearch
import ir.hawraa.quran.domain.search.ArabicNormalizationProfile
import ir.hawraa.quran.domain.search.SearchHit
import ir.hawraa.quran.domain.search.SearchMode
import ir.hawraa.quran.domain.search.SearchSort
import ir.hawraa.quran.ui.components.BubbleButton
import ir.hawraa.quran.ui.components.EmptyState
import ir.hawraa.quran.ui.components.GlassHeader
import ir.hawraa.quran.ui.components.GlassSegments
import ir.hawraa.quran.ui.components.ICON_GLYPHS
import ir.hawraa.quran.ui.components.InlineNotice
import ir.hawraa.quran.ui.components.LocalShellInsets
import ir.hawraa.quran.ui.components.NoticeTone
import ir.hawraa.quran.ui.components.ScreenFrame
import ir.hawraa.quran.ui.components.SkeletonRows
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalHawraaTokens
import ir.hawraa.quran.ui.theme.OceanCascade

/**
 * Search over the whole Quran, its translations and its surah names (plan 29, DESIGN.md §10.14).
 *
 * The screen is stateful only in the sheets it hosts; [SearchContent] is stateless so the initial,
 * loading, error, no-result and result states can be rendered and screenshot-tested directly.
 * A result opens the existing reader at that verse — search never renders its own mushaf page.
 */
@Composable
fun SearchScreen(
    onBack: () -> Unit,
    onOpenVerse: (pageIndex: Int, surah: Int, ayah: Int) -> Unit,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val haptics = rememberHaptics()
    var optionsOpen by remember { mutableStateOf(false) }
    var builderOpen by remember { mutableStateOf(false) }
    var saveOpen by remember { mutableStateOf(false) }
    var helpOpen by remember { mutableStateOf(false) }

    // Examples are query-language expressions, so they are applied in a mode that parses them as
    // one: Phrase and Regex treat the whole field as a single phrase/pattern, so those two switch
    // to Advanced; Simple and Advanced already share the parser and stay as they are.
    val applyExample: (String) -> Unit = { query ->
        haptics.trigger(HapticIntent.Select)
        val mode = if (state.mode == SearchMode.PHRASE || state.mode == SearchMode.REGEX) {
            SearchMode.ADVANCED
        } else {
            null
        }
        viewModel.applyQuery(query, mode = mode)
    }

    SearchContent(
        state = state,
        onBack = onBack,
        onQueryChange = viewModel::onQueryChange,
        onSubmit = viewModel::onSearchNow,
        onClear = viewModel::clearQuery,
        onMode = viewModel::onModeChange,
        onProfile = viewModel::onProfileChange,
        onSort = viewModel::onSortChange,
        onToggleFuzzy = viewModel::onToggleFuzzy,
        onToggleArabic = viewModel::onToggleArabic,
        onToggleTranslation = viewModel::onToggleTranslation,
        onToggleSurahNames = viewModel::onToggleSurahNames,
        onOpenOptions = { optionsOpen = true },
        onOpenBuilder = { builderOpen = true },
        onOpenSave = { saveOpen = true },
        onOpenHelp = { helpOpen = true },
        onApply = applyExample,
        onApplySaved = { saved ->
            haptics.trigger(HapticIntent.Select)
            viewModel.applySaved(saved)
        },
        onRemoveRecent = viewModel::removeRecent,
        onClearRecent = viewModel::clearRecent,
        onDeleteSaved = viewModel::deleteSaved,
        onOpenHit = { hit ->
            haptics.trigger(HapticIntent.Select)
            viewModel.recordCurrent()
            onOpenVerse(hit.pageIndex, hit.surah, hit.ayah)
        },
    )

    if (optionsOpen) {
        SearchOptionsSheet(
            state = state,
            onDismiss = { optionsOpen = false },
            onProfile = viewModel::onProfileChange,
            onSort = viewModel::onSortChange,
            onToggleFuzzy = viewModel::onToggleFuzzy,
            onToggleArabic = viewModel::onToggleArabic,
            onToggleTranslation = viewModel::onToggleTranslation,
            onToggleSurahNames = viewModel::onToggleSurahNames,
        )
    }
    if (builderOpen) {
        QueryBuilderSheet(
            initialQuery = state.query,
            onDismiss = { builderOpen = false },
            onApply = { built ->
                builderOpen = false
                viewModel.applyQuery(built, mode = SearchMode.ADVANCED)
            },
        )
    }
    if (saveOpen) {
        SaveSearchSheet(
            query = state.query,
            onDismiss = { saveOpen = false },
            onSave = { name ->
                viewModel.saveCurrent(name)
                saveOpen = false
            },
        )
    }
    if (helpOpen) {
        SearchHelpSheet(
            onDismiss = { helpOpen = false },
            onApplyExample = { query ->
                helpOpen = false
                applyExample(query)
            },
        )
    }
}

@Composable
internal fun SearchContent(
    state: SearchUiState,
    onBack: () -> Unit = {},
    onQueryChange: (String) -> Unit = {},
    onSubmit: () -> Unit = {},
    onClear: () -> Unit = {},
    onMode: (SearchMode) -> Unit = {},
    onProfile: (ArabicNormalizationProfile) -> Unit = {},
    onSort: (SearchSort) -> Unit = {},
    onToggleFuzzy: () -> Unit = {},
    onToggleArabic: () -> Unit = {},
    onToggleTranslation: (String) -> Unit = {},
    onToggleSurahNames: () -> Unit = {},
    onOpenOptions: () -> Unit = {},
    onOpenBuilder: () -> Unit = {},
    onOpenSave: () -> Unit = {},
    onOpenHelp: () -> Unit = {},
    onApply: (String) -> Unit = {},
    onApplySaved: (SavedSearch) -> Unit = {},
    onRemoveRecent: (String) -> Unit = {},
    onClearRecent: () -> Unit = {},
    onDeleteSaved: (String) -> Unit = {},
    onOpenHit: (SearchHit) -> Unit = {},
    autoFocus: Boolean = true,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val shellInsets = LocalShellInsets.current

    ScreenFrame(
        header = { headerModifier ->
            GlassHeader(
                modifier = headerModifier,
                title = stringResource(R.string.search_title),
                overline = stringResource(R.string.search_overline),
                userTitle = true,
                leading = {
                    BubbleButton(
                        icon = ICON_GLYPHS.getValue("back"),
                        contentDescription = stringResource(R.string.back),
                        onClick = onBack,
                        size = geometry.controls.md,
                    )
                },
                actions = {
                    if (state.query.isNotBlank()) {
                        BubbleButton(
                            icon = ICON_GLYPHS.getValue("favoriteBorder"),
                            contentDescription = stringResource(R.string.search_save),
                            onClick = onOpenSave,
                        )
                    }
                    BubbleButton(
                        icon = ICON_GLYPHS.getValue("help"),
                        contentDescription = stringResource(R.string.search_help),
                        onClick = onOpenHelp,
                    )
                },
            )
        },
    ) { topInset ->
        OceanCascade {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter,
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = geometry.maxContentWidth),
                    contentPadding = PaddingValues(
                        start = geometry.spacing.xl,
                        end = geometry.spacing.xl,
                        top = topInset + geometry.spacing.sm,
                        bottom = shellInsets.bottom + geometry.spacing.xl,
                    ),
                    verticalArrangement = Arrangement.spacedBy(geometry.spacing.md),
                ) {
                    item(key = "field") {
                        SearchQueryField(
                            query = state.query,
                            onQueryChange = onQueryChange,
                            onSubmit = onSubmit,
                            onClear = onClear,
                            autoFocus = autoFocus,
                        )
                    }
                    item(key = "modes") {
                        Column(verticalArrangement = Arrangement.spacedBy(geometry.spacing.sm)) {
                            GlassSegments(
                                options = SearchMode.entries.toList(),
                                selected = state.mode,
                                onSelect = onMode,
                                label = { mode -> modeLabel(mode) },
                                testTagOf = { mode -> "search_mode_${mode.name.lowercase()}" },
                            )
                            Text(
                                text = modeHint(state.mode),
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.textSecondary,
                            )
                        }
                    }
                    item(key = "chips") {
                        SearchOptionChips(
                            state = state,
                            onOpenOptions = onOpenOptions,
                            onToggleFuzzy = onToggleFuzzy,
                            onOpenBuilder = onOpenBuilder,
                        )
                    }

                    if (state.query.isBlank()) {
                        item(key = "initial") {
                            SearchInitialContent(
                                state = state,
                                onApply = onApply,
                                onRemoveRecent = onRemoveRecent,
                                onClearRecent = onClearRecent,
                                onApplySaved = onApplySaved,
                                onDeleteSaved = onDeleteSaved,
                            )
                        }
                    } else {
                        val error = state.error
                        val results = state.results
                        when {
                            state.status == SearchStatus.SEARCHING && results == null -> {
                                item(key = "loading") {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
                                    ) {
                                        SearchStatusRow(text = stringResource(R.string.search_searching))
                                        SkeletonRows(count = 3)
                                    }
                                }
                            }
                            state.status == SearchStatus.ERROR && error != null -> {
                                item(key = "error") { SearchErrorNotice(error = error) }
                            }
                            state.status == SearchStatus.CANCELLED -> {
                                item(key = "cancelled") {
                                    InlineNotice(
                                        message = stringResource(R.string.search_cancelled),
                                        tone = NoticeTone.Info,
                                    )
                                }
                            }
                            results != null -> {
                                if (state.status == SearchStatus.SEARCHING) {
                                    item(key = "refreshing") {
                                        SearchStatusRow(text = stringResource(R.string.search_searching))
                                    }
                                }
                                if (results.isEmpty) {
                                    item(key = "no_results") {
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(geometry.spacing.md),
                                        ) {
                                            EmptyState(
                                                icon = "search",
                                                title = stringResource(R.string.search_no_results_title),
                                                body = stringResource(R.string.search_no_results_body),
                                            )
                                            if (results.suggestions.isNotEmpty()) {
                                                SearchSuggestionChips(
                                                    words = results.suggestions,
                                                    onApply = onApply,
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    item(key = "summary") {
                                        SearchSummaryCard(results = results)
                                    }
                                    itemsIndexed(
                                        items = results.hits,
                                        key = { _, hit -> hit.verseId },
                                    ) { _, hit ->
                                        SearchResultCard(
                                            hit = hit,
                                            onOpen = { onOpenHit(hit) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
