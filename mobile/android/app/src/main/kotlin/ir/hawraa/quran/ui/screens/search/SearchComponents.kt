package ir.hawraa.quran.ui.screens.search

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.hawraa.quran.R
import ir.hawraa.quran.core.HapticIntent
import ir.hawraa.quran.core.isRtlText
import ir.hawraa.quran.core.rememberHaptics
import ir.hawraa.quran.data.search.RecentSearch
import ir.hawraa.quran.data.search.SavedSearch
import ir.hawraa.quran.domain.quran.toArabicDigits
import ir.hawraa.quran.domain.quran.toPersianDigits
import ir.hawraa.quran.domain.search.ArabicNormalizationProfile
import ir.hawraa.quran.domain.search.CharSpan
import ir.hawraa.quran.domain.search.MatchKind
import ir.hawraa.quran.domain.search.SearchHit
import ir.hawraa.quran.domain.search.SearchMode
import ir.hawraa.quran.domain.search.SearchParseException
import ir.hawraa.quran.domain.search.SearchResults
import ir.hawraa.quran.domain.search.SearchScope
import ir.hawraa.quran.domain.search.SearchSort
import ir.hawraa.quran.domain.search.SourceMatch
import ir.hawraa.quran.ui.appLocale
import ir.hawraa.quran.ui.components.BubbleButton
import ir.hawraa.quran.ui.components.ChevronIcon
import ir.hawraa.quran.ui.components.EmptyState
import ir.hawraa.quran.ui.components.GlassChip
import ir.hawraa.quran.ui.components.GlassSurface
import ir.hawraa.quran.ui.components.ICON_GLYPHS
import ir.hawraa.quran.ui.components.Icon
import ir.hawraa.quran.ui.components.InlineNotice
import ir.hawraa.quran.ui.components.NoticeTone
import ir.hawraa.quran.ui.quran.QuranText
import ir.hawraa.quran.ui.quran.quranLineHeight
import ir.hawraa.quran.ui.theme.Estedad
import ir.hawraa.quran.ui.theme.LocalGlassColors
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalHawraaTokens
import ir.hawraa.quran.ui.theme.LocalQuranColors

/** Numbers in the language's own digits, like every other screen. */
internal fun digits(value: Int, language: String): String = when (language) {
    "fa" -> value.toPersianDigits()
    "ar" -> value.toArabicDigits()
    else -> value.toString()
}

@Composable
internal fun profileLabel(profile: ArabicNormalizationProfile): String = stringResource(
    when (profile) {
        ArabicNormalizationProfile.STRICT -> R.string.search_profile_strict
        ArabicNormalizationProfile.DIACRITICS -> R.string.search_profile_diacritics
        ArabicNormalizationProfile.ORTHOGRAPHIC -> R.string.search_profile_orthographic
        ArabicNormalizationProfile.EXTENDED -> R.string.search_profile_extended
    },
)

@Composable
internal fun profileHint(profile: ArabicNormalizationProfile): String = stringResource(
    when (profile) {
        ArabicNormalizationProfile.STRICT -> R.string.search_profile_hint_strict
        ArabicNormalizationProfile.DIACRITICS -> R.string.search_profile_hint_diacritics
        ArabicNormalizationProfile.ORTHOGRAPHIC -> R.string.search_profile_hint_orthographic
        ArabicNormalizationProfile.EXTENDED -> R.string.search_profile_hint_extended
    },
)

@Composable
internal fun sortLabel(sort: SearchSort): String = stringResource(
    when (sort) {
        SearchSort.RELEVANCE -> R.string.search_sort_relevance
        SearchSort.QURAN_ORDER -> R.string.search_sort_quran
        SearchSort.FREQUENCY -> R.string.search_sort_frequency
    },
)

@Composable
internal fun modeLabel(mode: SearchMode): String = stringResource(
    when (mode) {
        SearchMode.SIMPLE -> R.string.search_mode_simple
        SearchMode.PHRASE -> R.string.search_mode_phrase
        SearchMode.ADVANCED -> R.string.search_mode_advanced
        SearchMode.REGEX -> R.string.search_mode_regex
    },
)

@Composable
internal fun modeHint(mode: SearchMode): String = stringResource(
    when (mode) {
        SearchMode.SIMPLE -> R.string.search_mode_hint_simple
        SearchMode.PHRASE -> R.string.search_mode_hint_phrase
        SearchMode.ADVANCED -> R.string.search_mode_hint_advanced
        SearchMode.REGEX -> R.string.search_mode_hint_regex
    },
)

@Composable
internal fun matchKindLabel(kind: MatchKind): String = stringResource(
    when (kind) {
        MatchKind.PHRASE -> R.string.search_match_phrase
        MatchKind.EXACT_WORD -> R.string.search_match_exact_word
        MatchKind.PREFIX -> R.string.search_match_prefix
        MatchKind.WILDCARD -> R.string.search_match_wildcard
        MatchKind.FUZZY -> R.string.search_match_fuzzy
        MatchKind.REGEX -> R.string.search_match_regex
        MatchKind.PROXIMITY -> R.string.search_match_proximity
        MatchKind.SURAH_NAME -> R.string.search_match_surah_name
        MatchKind.FIELD -> R.string.search_match_field
        MatchKind.NOT -> R.string.search_match_not
        MatchKind.REFERENCE -> R.string.search_match_reference
    },
)

/**
 * The query field: a glass pill with the search glyph, an inline text field, a clear bubble once
 * there is text, and a filled search bubble. The keyboard's search key submits too.
 */
@Composable
internal fun SearchQueryField(
    query: String,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    autoFocus: Boolean = true,
) {
    val tokens = LocalHawraaTokens.current
    val geometry = LocalHawraaGeometry.current
    val search = geometry.search
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val haptics = rememberHaptics()

    if (autoFocus) {
        LaunchedEffect(Unit) {
            runCatching { focus.requestFocus() }
        }
    }

    GlassSurface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(geometry.radius.lg),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = search.fieldHeight)
                .padding(horizontal = search.fieldPadding, vertical = geometry.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
        ) {
            Icon(
                name = "search",
                contentDescription = null,
                tint = tokens.textSecondary,
                size = geometry.icons.md,
            )
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = stringResource(R.string.search_input_placeholder),
                        style = MaterialTheme.typography.bodyLarge,
                        color = tokens.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = tokens.text),
                    cursorBrush = SolidColor(tokens.accent),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Search,
                    ),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            haptics.trigger(HapticIntent.Select)
                            onSubmit()
                            keyboard?.hide()
                        },
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focus)
                        .testTag("search_field"),
                )
            }
            if (query.isNotEmpty()) {
                BubbleButton(
                    icon = ICON_GLYPHS.getValue("close"),
                    contentDescription = stringResource(R.string.search_clear),
                    onClick = onClear,
                    size = geometry.controls.sm,
                )
            }
            BubbleButton(
                icon = ICON_GLYPHS.getValue("search"),
                contentDescription = stringResource(R.string.search_submit),
                onClick = {
                    haptics.trigger(HapticIntent.Select)
                    onSubmit()
                },
                size = geometry.controls.sm,
                filled = true,
            )
        }
    }
}

/** The one-line options summary under the mode control: every chip opens the options sheet, but
 * fuzzy is a direct toggle because it is the option a reader flips most while comparing. */
@Composable
internal fun SearchOptionChips(
    state: SearchUiState,
    onOpenOptions: () -> Unit,
    onToggleFuzzy: () -> Unit,
    onOpenBuilder: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassChip(
            label = profileLabel(state.profile),
            selected = state.profile != ArabicNormalizationProfile.DEFAULT,
            onClick = onOpenOptions,
            icon = "language",
        )
        GlassChip(
            label = if (state.scope == SearchScope.ARABIC) {
                stringResource(R.string.search_chip_scope_arabic)
            } else {
                stringResource(R.string.search_chip_scope_custom)
            },
            selected = state.scope != SearchScope.ARABIC,
            onClick = onOpenOptions,
            icon = "book",
        )
        GlassChip(
            label = sortLabel(state.sort),
            selected = state.sort != SearchSort.RELEVANCE,
            onClick = onOpenOptions,
            icon = "sort",
        )
        GlassChip(
            label = stringResource(R.string.search_fuzzy_chip),
            selected = state.fuzzy.enabled,
            onClick = onToggleFuzzy,
            icon = "sparkle",
        )
        if (state.mode == SearchMode.ADVANCED) {
            GlassChip(
                label = stringResource(R.string.search_builder),
                selected = false,
                onClick = onOpenBuilder,
                icon = "edit",
            )
        }
    }
}

/** The small caption that says a search is running (or that one was cancelled). */
@Composable
internal fun SearchStatusRow(
    text: String,
    modifier: Modifier = Modifier,
    busy: Boolean = true,
) {
    val tokens = LocalHawraaTokens.current
    val geometry = LocalHawraaGeometry.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = geometry.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
    ) {
        if (busy) {
            CircularProgressIndicator(
                color = tokens.accentTeal,
                strokeWidth = geometry.controls.spinnerStroke,
                modifier = Modifier.size(geometry.controls.spinner),
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = tokens.textSecondary,
        )
    }
}

/** A typed query error with its character position — never a bare engine string. */
@Composable
internal fun SearchErrorNotice(
    error: SearchParseException,
    modifier: Modifier = Modifier,
) {
    val language = LocalConfiguration.current.appLocale().language
    val message = stringResource(error.messageRes())
    val position = stringResource(
        R.string.search_error_position,
        digits(error.position.coerceAtLeast(0) + 1, language),
    )
    InlineNotice(
        message = "$message · $position",
        tone = NoticeTone.Danger,
        modifier = modifier,
    )
}

/** The result summary and the 114-surah distribution strip. */
@Composable
internal fun SearchSummaryCard(
    results: SearchResults,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalHawraaTokens.current
    val glass = LocalGlassColors.current
    val geometry = LocalHawraaGeometry.current
    val language = LocalConfiguration.current.appLocale().language
    val shape = RoundedCornerShape(geometry.radius.card)

    GlassSurface(modifier = modifier.fillMaxWidth(), shape = shape) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(geometry.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(geometry.spacing.md),
            ) {
                Box(
                    modifier = Modifier
                        .size(geometry.tiles.sm)
                        .clip(RoundedCornerShape(geometry.radius.tile))
                        .background(glass.accentSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        name = "insights",
                        contentDescription = null,
                        tint = tokens.accent,
                        size = geometry.icons.sm,
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(
                            R.string.search_summary,
                            digits(results.totalVerses, language),
                            digits(results.surahCount, language),
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = tokens.text,
                    )
                    Text(
                        text = listOf(
                            stringResource(
                                R.string.search_summary_occurrences,
                                digits(results.totalOccurrences, language),
                            ),
                            stringResource(
                                R.string.search_summary_time,
                                digits(results.elapsedMs.coerceAtLeast(0L).toInt(), language),
                            ),
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textSecondary,
                    )
                }
            }
            Spacer(Modifier.height(geometry.spacing.xs))
            Text(
                text = stringResource(R.string.search_distribution),
                style = MaterialTheme.typography.labelSmall,
                color = tokens.textSecondary,
            )
            SurahDistribution(distribution = results.distribution)
            if (results.truncated) {
                Text(
                    text = stringResource(
                        R.string.search_truncated,
                        digits(results.hits.size, language),
                        digits(results.totalVerses, language),
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textSecondary,
                )
            }
        }
    }
}

/**
 * Matching verses per surah, 1..114, drawn as a row of bars. Height is scaled to the busiest surah
 * and the chart is read-only: it is a summary of where the matches are, not a control.
 */
@Composable
internal fun SurahDistribution(
    distribution: List<Int>,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalHawraaTokens.current
    val geometry = LocalHawraaGeometry.current
    val search = geometry.search
    val description = stringResource(R.string.search_distribution_desc)
    val accent = tokens.accentTeal
    val track = tokens.glassBorder
    val gap = search.distributionBarGap
    val minBar = search.distributionBarMin

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(search.distributionHeight)
            .semantics { contentDescription = description }
            .testTag("search_distribution"),
    ) {
        val count = distribution.size.coerceAtLeast(1)
        val gapPx = gap.toPx()
        val minPx = minBar.toPx()
        val step = size.width / count
        val barWidth = (step - gapPx).coerceAtLeast(minPx)
        val busiest = distribution.maxOrNull()?.coerceAtLeast(1) ?: 1
        val radius = CornerRadius(barWidth / 2f, barWidth / 2f)
        for (i in 0 until count) {
            val value = distribution.getOrElse(i) { 0 }
            val heightPx = if (value <= 0) {
                minPx
            } else {
                (size.height * (value.toFloat() / busiest)).coerceAtLeast(minPx)
            }
            val x = i * step + (step - barWidth) / 2f
            drawRoundRect(
                color = if (value > 0) accent else track,
                topLeft = Offset(x, size.height - heightPx),
                size = Size(barWidth, heightPx),
                cornerRadius = radius,
            )
        }
    }
}

/** The badge that says *why* a verse matched. */
@Composable
internal fun MatchKindBadge(
    kind: MatchKind,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalHawraaTokens.current
    val geometry = LocalHawraaGeometry.current
    val search = geometry.search
    Text(
        text = matchKindLabel(kind),
        style = MaterialTheme.typography.labelSmall,
        color = tokens.accent,
        maxLines = 1,
        modifier = modifier
            .clip(RoundedCornerShape(search.badgeRadius))
            .background(tokens.accent.copy(alpha = search.badgeAlpha))
            .padding(horizontal = search.badgePaddingH, vertical = search.badgePaddingV),
    )
}

/**
 * One result: where it sits, the full Uthmani verse with its matches highlighted, any matched
 * translations, and the way into the reader. Tapping the card opens the verse; the text itself is
 * never edited — highlights are painted from the engine's original-offset ranges.
 */
@Composable
internal fun SearchResultCard(
    hit: SearchHit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val quran = LocalQuranColors.current
    val search = geometry.search
    val language = LocalConfiguration.current.appLocale().language
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val surahName = when (language) {
        "fa" -> hit.surahNameFa
        "ar" -> hit.surahNameArabic.ifBlank { hit.surahNameFa }
        else -> hit.surahNameEn
    }
    val shape = RoundedCornerShape(geometry.radius.card)

    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(role = Role.Button, onClick = onOpen)
            .testTag("search_hit_${hit.surah}_${hit.ayah}"),
        shape = shape,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(geometry.spacing.lg),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
            ) {
                Text(
                    text = listOf(
                        surahName,
                        stringResource(R.string.history_ayah_span, digits(hit.ayah, language)),
                        stringResource(R.string.home_page, digits(hit.pageNumber, language)),
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (hit.occurrences > 1) {
                    Text(
                        text = stringResource(
                            R.string.search_occurrences,
                            digits(hit.occurrences, language),
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textTertiary,
                        maxLines = 1,
                    )
                }
                MatchKindBadge(kind = hit.bestKind)
            }
            Spacer(Modifier.height(geometry.spacing.sm))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(geometry.radius.sm))
                    .background(quran.page)
                    .padding(horizontal = geometry.spacing.md, vertical = geometry.spacing.sm),
            ) {
                QuranText(
                    text = hit.textUthmani,
                    letterColor = quran.letter,
                    diacriticColor = quran.diacritic,
                    fontSize = search.verseSizeSp.sp,
                    lineHeight = quranLineHeight(search.verseSizeSp.toInt()),
                    textAlign = TextAlign.Start,
                    maxLines = search.verseMaxLines,
                    highlights = hit.arabicRanges,
                    highlightColor = quran.accentSoft,
                )
            }
            hit.translationMatches.forEach { match ->
                Spacer(Modifier.height(geometry.spacing.sm))
                TranslationMatchBlock(match = match, language = language)
            }
            Spacer(Modifier.height(geometry.spacing.sm))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.search_open_verse),
                    style = MaterialTheme.typography.labelLarge,
                    color = tokens.accent,
                    modifier = Modifier.weight(1f),
                )
                ChevronIcon(
                    pointsLeft = rtl,
                    tint = tokens.textTertiary,
                    size = geometry.icons.md,
                    strokeWidth = geometry.glass.borderWidth,
                )
            }
        }
    }
}

@Composable
private fun TranslationMatchBlock(
    match: SourceMatch,
    language: String,
) {
    val tokens = LocalHawraaTokens.current
    val geometry = LocalHawraaGeometry.current
    val search = geometry.search
    val rtlText = isRtlText(match.text)
    val layerName = when (language) {
        "fa" -> match.layerNameFa ?: match.layerNameEn
        "ar" -> match.layerNameFa ?: match.layerNameEn
        else -> match.layerNameEn ?: match.layerNameFa
    }.orEmpty()
    val base = MaterialTheme.typography.bodyMedium
    Column(verticalArrangement = Arrangement.spacedBy(geometry.spacing.xs)) {
        if (layerName.isNotBlank()) {
            Text(
                text = layerName,
                style = MaterialTheme.typography.labelSmall,
                color = tokens.accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        HighlightedText(
            text = match.text,
            ranges = match.ranges,
            highlightColor = tokens.accent.copy(alpha = search.highlightAlpha),
            color = tokens.text,
            style = base.copy(
                fontSize = search.translationSizeSp.sp,
                fontFamily = if (rtlText) Estedad else base.fontFamily,
            ),
            maxLines = search.translationMaxLines,
        )
    }
}

/** Chrome text with highlighted ranges, for translation matches (the mushaf uses [QuranText]). */
@Composable
internal fun HighlightedText(
    text: String,
    ranges: List<CharSpan>,
    highlightColor: Color,
    color: Color,
    style: TextStyle,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    textAlign: TextAlign = TextAlign.Start,
) {
    val annotated = remember(text, ranges, highlightColor) {
        buildAnnotatedString {
            append(text)
            for (range in ranges) {
                val start = range.start.coerceIn(0, text.length)
                val end = range.end.coerceIn(start, text.length)
                if (end > start) {
                    addStyle(SpanStyle(background = highlightColor), start, end)
                }
            }
        }
    }
    Text(
        text = annotated,
        color = color,
        style = style,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        textAlign = textAlign,
        modifier = modifier,
    )
}

@Composable
internal fun SearchSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    hint: String? = null,
    action: (@Composable () -> Unit)? = null,
) {
    val tokens = LocalHawraaTokens.current
    val geometry = LocalHawraaGeometry.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = geometry.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = tokens.text,
            )
            if (hint != null) {
                Text(
                    text = hint,
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textSecondary,
                )
            }
        }
        if (action != null) action()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipFlow(
    labels: List<String>,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
    ) {
        labels.forEach { label ->
            GlassChip(label = label, selected = false, onClick = { onPick(label) })
        }
    }
}

@Composable
internal fun SearchSuggestionChips(
    words: List<String>,
    onApply: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val search = geometry.search
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
    ) {
        SearchSectionHeader(title = stringResource(R.string.search_suggestions_title))
        ChipFlow(labels = words.take(search.maxSuggestions), onPick = onApply)
    }
}

/**
 * What the screen shows before a query is typed: a short invitation, example queries, recent
 * searches (removable one by one or cleared together) and named saved searches.
 */
@Composable
internal fun SearchInitialContent(
    state: SearchUiState,
    onApply: (String) -> Unit,
    onRemoveRecent: (String) -> Unit,
    onClearRecent: () -> Unit,
    onApplySaved: (SavedSearch) -> Unit,
    onDeleteSaved: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalHawraaTokens.current
    val glass = LocalGlassColors.current
    val geometry = LocalHawraaGeometry.current
    val search = geometry.search
    val shape = RoundedCornerShape(geometry.radius.card)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(geometry.spacing.md),
    ) {
        GlassSurface(modifier = Modifier.fillMaxWidth(), shape = shape) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(geometry.spacing.lg),
                verticalArrangement = Arrangement.spacedBy(geometry.spacing.md),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(geometry.spacing.md),
                ) {
                    Box(
                        modifier = Modifier
                            .size(geometry.tiles.md)
                            .clip(RoundedCornerShape(geometry.radius.tile))
                            .background(glass.accentSoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            name = "search",
                            contentDescription = null,
                            tint = tokens.accent,
                            size = geometry.icons.lg,
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.search_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = tokens.text,
                        )
                        Text(
                            text = stringResource(R.string.search_empty_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary,
                        )
                    }
                }
            }
        }

        SearchSectionHeader(
            title = stringResource(R.string.search_examples),
            hint = stringResource(R.string.search_examples_hint),
        )
        ChipFlow(labels = SearchExamples.SIMPLE.take(search.maxExamples), onPick = onApply)

        SearchSectionHeader(
            title = stringResource(R.string.search_examples_advanced),
            hint = stringResource(R.string.search_examples_advanced_hint),
        )
        ChipFlow(labels = SearchExamples.ADVANCED.take(search.maxExamples), onPick = onApply)

        if (state.recent.isNotEmpty()) {
            SearchSectionHeader(
                title = stringResource(R.string.search_history_title),
                action = {
                    TextButton(onClick = onClearRecent) {
                        Text(
                            text = stringResource(R.string.search_history_clear),
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.accent,
                        )
                    }
                },
            )
            GlassSurface(modifier = Modifier.fillMaxWidth(), shape = shape) {
                Column(Modifier.fillMaxWidth()) {
                    state.recent.forEachIndexed { index, recent ->
                        if (index > 0) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = geometry.spacing.lg)
                                    .height(geometry.glass.hairline)
                                    .background(tokens.glassBorder.copy(alpha = 0.6f)),
                            )
                        }
                        RecentRow(
                            recent = recent,
                            onOpen = { onApply(recent.query) },
                            onRemove = { onRemoveRecent(recent.query) },
                        )
                    }
                }
            }
        }

        SearchSectionHeader(title = stringResource(R.string.search_saved_title))
        if (state.saved.isEmpty()) {
            Text(
                text = stringResource(R.string.search_saved_empty),
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary,
                modifier = Modifier.padding(vertical = geometry.spacing.xs),
            )
        } else {
            GlassSurface(modifier = Modifier.fillMaxWidth(), shape = shape) {
                Column(Modifier.fillMaxWidth()) {
                    state.saved.forEachIndexed { index, saved ->
                        if (index > 0) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = geometry.spacing.lg)
                                    .height(geometry.glass.hairline)
                                    .background(tokens.glassBorder.copy(alpha = 0.6f)),
                            )
                        }
                        SavedRow(
                            saved = saved,
                            onOpen = { onApplySaved(saved) },
                            onDelete = { onDeleteSaved(saved.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentRow(
    recent: RecentSearch,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
) {
    val tokens = LocalHawraaTokens.current
    val geometry = LocalHawraaGeometry.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(start = geometry.spacing.lg, end = geometry.spacing.sm, top = geometry.spacing.xs, bottom = geometry.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
    ) {
        Icon(
            name = "history",
            contentDescription = null,
            tint = tokens.textTertiary,
            size = geometry.icons.sm,
        )
        Text(
            text = recent.query,
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        BubbleButton(
            icon = ICON_GLYPHS.getValue("close"),
            contentDescription = stringResource(R.string.search_history_remove),
            onClick = onRemove,
            size = geometry.controls.sm,
        )
    }
}

@Composable
private fun SavedRow(
    saved: SavedSearch,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    val tokens = LocalHawraaTokens.current
    val geometry = LocalHawraaGeometry.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(start = geometry.spacing.lg, end = geometry.spacing.sm, top = geometry.spacing.xs, bottom = geometry.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
    ) {
        Icon(
            name = "favorite",
            contentDescription = null,
            tint = tokens.accent,
            size = geometry.icons.sm,
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = saved.name,
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = saved.query,
                style = MaterialTheme.typography.labelSmall,
                color = tokens.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        BubbleButton(
            icon = ICON_GLYPHS.getValue("trash"),
            contentDescription = stringResource(R.string.search_saved_delete),
            onClick = onDelete,
            size = geometry.controls.sm,
        )
    }
}

/**
 * Query-syntax examples. These are technical tokens, not UI copy — the same in every language —
 * and each one exercises a different engine capability. Every entry is pinned by
 * `SearchExamplesTest` to parse and return hits on the real corpus.
 */
internal object SearchExamples {
    /** Everyday queries: a verse address, a word, a phrase, a prefix, a fuzzy word and a regex. */
    val SIMPLE: List<String> = listOf(
        "2:255",
        "الرحمن",
        "\"الحمد لله رب العالمين\"",
        "رحم*",
        "الرحيم~1",
        "/رحيم|غفور/",
    )

    /** The query language at work: proximity, fields, ranges, boolean logic and grouping. */
    val ADVANCED: List<String> = listOf(
        "الله NEAR/2 الرحيم",
        "surah:2 إبراهيم",
        "surah:2-5 AND إبراهيم",
        "جنة AND NOT نار",
        "(الله OR الرحمن) AND surah:1",
        "surah:البقرة AND ayah:255",
    )

    val QUERIES: List<String> = SIMPLE + ADVANCED
}
