package ir.hawraa.quran.ui.screens.search

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import ir.hawraa.quran.R
import ir.hawraa.quran.domain.search.ArabicNormalizationProfile
import ir.hawraa.quran.domain.search.SearchSort
import ir.hawraa.quran.ui.appLocale
import ir.hawraa.quran.ui.components.BubbleButton
import ir.hawraa.quran.ui.components.GlassChip
import ir.hawraa.quran.ui.components.GlassSegments
import ir.hawraa.quran.ui.components.GlassSheet
import ir.hawraa.quran.ui.components.GlassSurface
import ir.hawraa.quran.ui.components.ICON_GLYPHS
import ir.hawraa.quran.ui.components.PrimaryButton
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalHawraaTokens
import kotlinx.coroutines.delay

@Composable
internal fun SectionLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalHawraaTokens.current
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = tokens.textSecondary,
        modifier = modifier,
    )
}

/** A glass-backed single-line field used inside the search sheets. */
@Composable
internal fun SheetField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    height: Dp = LocalHawraaGeometry.current.search.sheetFieldHeight,
    focusRequester: FocusRequester? = null,
    imeAction: ImeAction = ImeAction.Done,
    onIme: (() -> Unit)? = null,
) {
    val tokens = LocalHawraaTokens.current
    val geometry = LocalHawraaGeometry.current
    GlassSurface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(geometry.radius.md),
        rimLight = false,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = height)
                .padding(horizontal = geometry.spacing.md, vertical = geometry.spacing.sm),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = tokens.text),
                cursorBrush = SolidColor(tokens.accent),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    imeAction = imeAction,
                ),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                    onDone = { onIme?.invoke() },
                    onSearch = { onIme?.invoke() },
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier),
            )
        }
    }
}

/**
 * Normalization profile, scope, order and fuzzy matching in one sheet. Scope toggles are chips
 * (many-of-N); profile and order are segmented controls (one-of-N). A scope cannot be emptied:
 * the view model refuses the toggle that would leave nothing selected.
 */
@Composable
internal fun SearchOptionsSheet(
    state: SearchUiState,
    onDismiss: () -> Unit,
    onProfile: (ArabicNormalizationProfile) -> Unit,
    onSort: (SearchSort) -> Unit,
    onToggleFuzzy: () -> Unit,
    onToggleArabic: () -> Unit,
    onToggleTranslation: (String) -> Unit,
    onToggleSurahNames: () -> Unit,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val persian = LocalConfiguration.current.appLocale().language == "fa"

    GlassSheet(
        onDismiss = onDismiss,
        title = stringResource(R.string.search_options),
        subtitle = stringResource(R.string.search_overline),
        icon = "tune",
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(geometry.spacing.md),
        ) {
            SectionLabel(stringResource(R.string.search_option_profile))
            GlassSegments(
                options = ArabicNormalizationProfile.entries.toList(),
                selected = state.profile,
                onSelect = onProfile,
                label = { profileLabel(it) },
                testTagOf = { "search_profile_${it.key}" },
            )
            Text(
                text = profileHint(state.profile),
                style = MaterialTheme.typography.labelSmall,
                color = tokens.textSecondary,
            )

            SectionLabel(stringResource(R.string.search_option_scope))
            ScopeChips(
                state = state,
                persian = persian,
                onToggleArabic = onToggleArabic,
                onToggleSurahNames = onToggleSurahNames,
                onToggleTranslation = onToggleTranslation,
            )
            if (state.layers.isEmpty()) {
                Text(
                    text = stringResource(R.string.search_no_translation_layers),
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textSecondary,
                )
            }

            SectionLabel(stringResource(R.string.search_option_sort))
            GlassSegments(
                options = SearchSort.entries.toList(),
                selected = state.sort,
                onSelect = onSort,
                label = { sortLabel(it) },
                testTagOf = { "search_sort_${it.name.lowercase()}" },
            )

            SectionLabel(stringResource(R.string.search_option_fuzzy))
            GlassChip(
                label = stringResource(R.string.search_fuzzy_chip),
                selected = state.fuzzy.enabled,
                onClick = onToggleFuzzy,
                icon = "sparkle",
            )
            Text(
                text = stringResource(R.string.search_fuzzy_hint),
                style = MaterialTheme.typography.labelSmall,
                color = tokens.textSecondary,
            )

            Spacer(Modifier.height(geometry.spacing.sm))
            PrimaryButton(
                label = stringResource(R.string.search_options_done),
                onClick = onDismiss,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScopeChips(
    state: SearchUiState,
    persian: Boolean,
    onToggleArabic: () -> Unit,
    onToggleSurahNames: () -> Unit,
    onToggleTranslation: (String) -> Unit,
) {
    val geometry = LocalHawraaGeometry.current
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
    ) {
        GlassChip(
            label = stringResource(R.string.search_scope_arabic),
            selected = state.scope.arabic,
            onClick = onToggleArabic,
            icon = "book",
        )
        GlassChip(
            label = stringResource(R.string.search_scope_surahs),
            selected = state.scope.surahNames,
            onClick = onToggleSurahNames,
            icon = "glossary",
        )
        state.layers.forEach { layer ->
            GlassChip(
                label = layer.displayName(persian),
                selected = layer.key in state.scope.translations,
                onClick = { onToggleTranslation(layer.key) },
                icon = "translate",
            )
        }
    }
}

// ---- visual query builder ----------------------------------------------------------------

internal enum class BuilderFilter(val field: String?, val labelRes: Int) {
    NONE(null, R.string.search_builder_filter_none),
    SURAH("surah", R.string.search_builder_filter_surah),
    JUZ("juz", R.string.search_builder_filter_juz),
    PAGE("page", R.string.search_builder_filter_page),
    HIZB("hizb", R.string.search_builder_filter_hizb),
}

internal enum class BuilderConnector(val token: String, val labelRes: Int) {
    AND("AND", R.string.search_builder_connector_and),
    OR("OR", R.string.search_builder_connector_or),
    NOT("NOT", R.string.search_builder_connector_not),
}

internal data class BuilderClause(
    val id: Int,
    val connector: BuilderConnector = BuilderConnector.AND,
    val value: String = "",
    val filter: BuilderFilter = BuilderFilter.NONE,
    val filterValue: String = "",
)

/**
 * Turns builder clauses into the engine's query syntax. Pure function so it is unit-tested without
 * Compose: a value with spaces becomes a quoted phrase, a filter with a value joins its term with
 * AND, and a NOT over a compound body is parenthesized so precedence is what the reader built.
 */
internal fun buildQuery(clauses: List<BuilderClause>): String {
    val parts = ArrayList<String>()
    for (clause in clauses) {
        val value = clause.value.trim()
        val valuePart = if (value.isEmpty()) null else quoteBuilderValue(value)
        val fieldPart = clause.filter.field?.let { field ->
            val filterValue = clause.filterValue.trim()
            if (filterValue.isEmpty()) null else "$field:$filterValue"
        }
        val body = when {
            fieldPart != null && valuePart != null -> "$fieldPart AND $valuePart"
            fieldPart != null -> fieldPart
            valuePart != null -> valuePart
            else -> null
        } ?: continue
        parts += if (parts.isEmpty()) {
            if (clause.connector == BuilderConnector.NOT) {
                if (" AND " in body) "NOT ($body)" else "NOT $body"
            } else {
                body
            }
        } else {
            when (clause.connector) {
                BuilderConnector.AND -> "AND $body"
                BuilderConnector.OR -> "OR $body"
                // The grammar has no binary NOT: an exclusion is `AND NOT ...` (NOT is a unary
                // prefix on the next operand). A compound body is parenthesized so the negation
                // applies to the whole clause, not only its first term.
                BuilderConnector.NOT -> if (" AND " in body) "AND NOT ($body)" else "AND NOT $body"
            }
        }
    }
    return parts.joinToString(" ")
}

private fun quoteBuilderValue(value: String): String {
    if (value.length >= 2 && value.startsWith("\"") && value.endsWith("\"")) return value
    if (value.length >= 2 && value.startsWith("/") && value.endsWith("/")) return value
    return if (value.any { it.isWhitespace() }) {
        "\"" + value.replace("\"", "\\\"") + "\""
    } else {
        value
    }
}

private fun initialBuilderClauses(query: String): List<BuilderClause> {
    val trimmed = query.trim()
    val simple = trimmed.isNotEmpty() &&
        trimmed.none { it == '*' || it == '?' } &&
        !trimmed.startsWith("/") &&
        !trimmed.startsWith("\"") &&
        !trimmed.contains(':') &&
        !trimmed.contains(" AND ", ignoreCase = true) &&
        !trimmed.contains(" OR ", ignoreCase = true) &&
        !trimmed.contains(" NOT ", ignoreCase = true) &&
        !trimmed.contains("NEAR", ignoreCase = true)
    return listOf(
        BuilderClause(
            id = 0,
            value = if (simple) trimmed else "",
        ),
    )
}

@Composable
internal fun QueryBuilderSheet(
    initialQuery: String,
    onDismiss: () -> Unit,
    onApply: (String) -> Unit,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    var nextId by remember { mutableStateOf(1) }
    var clauses by remember { mutableStateOf(initialBuilderClauses(initialQuery)) }
    val preview = remember(clauses) { buildQuery(clauses) }

    GlassSheet(
        onDismiss = onDismiss,
        title = stringResource(R.string.search_builder_title),
        subtitle = stringResource(R.string.search_builder_subtitle),
        icon = "edit",
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(geometry.spacing.md),
        ) {
            clauses.forEachIndexed { index, clause ->
                BuilderClauseCard(
                    index = index,
                    clause = clause,
                    canRemove = clauses.size > 1,
                    onChange = { updated ->
                        clauses = clauses.map { if (it.id == clause.id) updated else it }
                    },
                    onRemove = { clauses = clauses.filterNot { it.id == clause.id } },
                )
            }
            GlassChip(
                label = stringResource(R.string.search_builder_add),
                selected = false,
                onClick = { clauses = clauses + BuilderClause(id = nextId++) },
                icon = "add",
            )
            SectionLabel(stringResource(R.string.search_builder_preview))
            GlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(geometry.radius.md),
                rimLight = false,
            ) {
                Text(
                    text = preview.ifBlank { stringResource(R.string.search_builder_empty) },
                    style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr),
                    color = if (preview.isBlank()) tokens.textTertiary else tokens.text,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(geometry.spacing.md)
                        .testTag("search_builder_preview"),
                )
            }
            PrimaryButton(
                label = stringResource(R.string.search_builder_apply),
                onClick = { onApply(preview) },
                enabled = preview.isNotBlank(),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BuilderClauseCard(
    index: Int,
    clause: BuilderClause,
    canRemove: Boolean,
    onChange: (BuilderClause) -> Unit,
    onRemove: () -> Unit,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val language = LocalConfiguration.current.appLocale().language
    val shape = RoundedCornerShape(geometry.radius.lg)

    GlassSurface(modifier = Modifier.fillMaxWidth(), shape = shape, rimLight = false) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(geometry.spacing.md),
            verticalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(
                        R.string.search_builder_clause,
                        digits(index + 1, language),
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.text,
                    modifier = Modifier.weight(1f),
                )
                if (canRemove) {
                    BubbleButton(
                        icon = ICON_GLYPHS.getValue("close"),
                        contentDescription = stringResource(R.string.search_builder_remove),
                        onClick = onRemove,
                        size = geometry.controls.sm,
                    )
                }
            }
            if (index > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
                ) {
                    BuilderConnector.entries.forEach { connector ->
                        GlassChip(
                            label = stringResource(connector.labelRes),
                            selected = clause.connector == connector,
                            onClick = { onChange(clause.copy(connector = connector)) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            SheetField(
                value = clause.value,
                onValueChange = { onChange(clause.copy(value = it)) },
                placeholder = stringResource(R.string.search_builder_value),
                height = geometry.search.builderFieldHeight,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
                verticalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
            ) {
                BuilderFilter.entries.forEach { filter ->
                    GlassChip(
                        label = stringResource(filter.labelRes),
                        selected = clause.filter == filter,
                        onClick = {
                            onChange(
                                clause.copy(
                                    filter = filter,
                                    filterValue = if (filter == BuilderFilter.NONE) "" else clause.filterValue,
                                ),
                            )
                        },
                    )
                }
            }
            if (clause.filter != BuilderFilter.NONE) {
                SheetField(
                    value = clause.filterValue,
                    onValueChange = { onChange(clause.copy(filterValue = it)) },
                    placeholder = stringResource(R.string.search_builder_filter_value),
                    height = geometry.search.builderFieldHeight,
                )
            }
        }
    }
}

/** The name-and-save sheet, opened from the header's bookmark bubble once a query exists. */
@Composable
internal fun SaveSearchSheet(
    query: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    var name by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) {
        delay(220)
        runCatching { focus.requestFocus() }
        keyboard?.show()
    }

    GlassSheet(
        onDismiss = onDismiss,
        title = stringResource(R.string.search_save_title),
        subtitle = stringResource(R.string.search_save_subtitle),
        icon = "favoriteBorder",
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(geometry.spacing.md),
        ) {
            SectionLabel(stringResource(R.string.search_save_name))
            SheetField(
                value = name,
                onValueChange = { name = it },
                placeholder = stringResource(R.string.search_save_name_hint),
                focusRequester = focus,
                imeAction = ImeAction.Done,
                onIme = {
                    onSave(name)
                    keyboard?.hide()
                },
            )
            GlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(geometry.radius.md),
                rimLight = false,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(geometry.spacing.md),
                    verticalArrangement = Arrangement.spacedBy(geometry.spacing.xs),
                ) {
                    Text(
                        text = query,
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(geometry.spacing.xs))
            PrimaryButton(
                label = stringResource(R.string.search_save),
                onClick = {
                    onSave(name)
                    keyboard?.hide()
                },
                enabled = query.isNotBlank(),
            )
        }
    }
}
