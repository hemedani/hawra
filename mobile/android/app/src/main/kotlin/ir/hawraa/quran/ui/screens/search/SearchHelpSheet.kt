package ir.hawraa.quran.ui.screens.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import ir.hawraa.quran.R
import ir.hawraa.quran.domain.search.ArabicNormalizationProfile
import ir.hawraa.quran.domain.search.MatchKind
import ir.hawraa.quran.domain.search.SearchMode
import ir.hawraa.quran.ui.components.GlassSheet
import ir.hawraa.quran.ui.components.GlassSurface
import ir.hawraa.quran.ui.components.PrimaryButton
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalHawraaTokens

/** A ready-made example in the help sheet: the technical query and the localized caption. */
internal data class HelpExample(val query: String, val labelRes: Int)

/**
 * Every example the search screen offers, in the order the reader meets them: the six everyday
 * queries of the initial screen, the six advanced ones, then a juz filter. Pinned by
 * `SearchExamplesTest`: every row parses and returns hits on the real corpus, and every chip in
 * [SearchExamples.QUERIES] appears here.
 */
internal object SearchHelpExamples {
    val ROWS: List<HelpExample> = listOf(
        HelpExample("2:255", R.string.search_help_example_reference),
        HelpExample("الرحمن", R.string.search_help_example_word),
        HelpExample("\"الحمد لله رب العالمين\"", R.string.search_help_example_phrase),
        HelpExample("رحم*", R.string.search_help_example_prefix),
        HelpExample("الرحيم~1", R.string.search_help_example_fuzzy),
        HelpExample("/رحيم|غفور/", R.string.search_help_example_regex),
        HelpExample("الله NEAR/2 الرحيم", R.string.search_help_example_near),
        HelpExample("surah:2 إبراهيم", R.string.search_help_example_field),
        HelpExample("surah:2-5 AND إبراهيم", R.string.search_help_example_range),
        HelpExample("جنة AND NOT نار", R.string.search_help_example_not),
        HelpExample("(الله OR الرحمن) AND surah:1", R.string.search_help_example_group),
        HelpExample("surah:البقرة AND ayah:255", R.string.search_help_example_named_surah),
        HelpExample("juz:30 AND الناس", R.string.search_help_example_juz),
    )
}

/** One row of the query-language reference: the token chip, its name and what it does. */
private data class SyntaxRow(val token: String, val titleRes: Int, val bodyRes: Int)

private val SYNTAX_ROWS = listOf(
    SyntaxRow("AND / &&", R.string.search_help_op_and_title, R.string.search_help_op_and_body),
    SyntaxRow("OR / ||", R.string.search_help_op_or_title, R.string.search_help_op_or_body),
    SyntaxRow("NOT / !", R.string.search_help_op_not_title, R.string.search_help_op_not_body),
    SyntaxRow("( … )", R.string.search_help_op_group_title, R.string.search_help_op_group_body),
    SyntaxRow("\"…\"", R.string.search_help_op_phrase_title, R.string.search_help_op_phrase_body),
    SyntaxRow("* / ?", R.string.search_help_op_wildcard_title, R.string.search_help_op_wildcard_body),
    SyntaxRow("~N", R.string.search_help_op_fuzzy_title, R.string.search_help_op_fuzzy_body),
    SyntaxRow("NEAR/N", R.string.search_help_op_near_title, R.string.search_help_op_near_body),
    SyntaxRow("/…/", R.string.search_help_op_regex_title, R.string.search_help_op_regex_body),
    SyntaxRow("surah:2", R.string.search_help_op_field_title, R.string.search_help_op_field_body),
    SyntaxRow("2:255", R.string.search_help_op_reference_title, R.string.search_help_op_reference_body),
)

/**
 * The search manual (plan 29, DESIGN.md §10.14): a modal `GlassSheet` opened from the header's
 * help bubble. It explains the four modes, the whole query language, the options and
 * normalization profiles, how to read a result card and its badges, the visual builder and the
 * engine's limits, and ends with tappable examples that run at once.
 *
 * Every name it lists is read from the same enums and label composables the screen uses
 * ([SearchMode], [ArabicNormalizationProfile], [MatchKind], `modeLabel`, `profileLabel`,
 * `matchKindLabel`), so the guide cannot drift from the controls it describes.
 */
@Composable
internal fun SearchHelpSheet(
    onDismiss: () -> Unit,
    onApplyExample: (String) -> Unit,
) {
    GlassSheet(
        onDismiss = onDismiss,
        title = stringResource(R.string.search_help_title),
        subtitle = stringResource(R.string.search_help_subtitle),
        icon = "help",
    ) {
        SearchHelpContent(
            onDismiss = onDismiss,
            onApplyExample = onApplyExample,
        )
    }
}

/**
 * The help sheet's body without the modal window. [SearchHelpSheet] wraps it in a `GlassSheet`;
 * the screenshot suite composes it inside `GlassSheetSurface` over the real screen, because a
 * dialog window cannot be captured.
 */
@Composable
internal fun SearchHelpContent(
    onDismiss: () -> Unit,
    onApplyExample: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .testTag("search_help_sheet"),
        verticalArrangement = Arrangement.spacedBy(geometry.spacing.lg),
    ) {
        Text(
            text = stringResource(R.string.search_help_intro_body),
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.textSecondary,
        )

        // ---- the four modes ----
        HelpSection(title = stringResource(R.string.search_help_modes_title)) {
            HelpCard {
                SearchMode.entries.forEachIndexed { index, mode ->
                    if (index > 0) HelpDivider()
                    HelpRow(title = modeLabel(mode), body = modeHelpBody(mode))
                }
            }
        }

        // ---- the query language ----
        HelpSection(
            title = stringResource(R.string.search_help_syntax_title),
            hint = stringResource(R.string.search_help_syntax_hint),
        ) {
            HelpCard {
                SYNTAX_ROWS.forEachIndexed { index, row ->
                    if (index > 0) HelpDivider()
                    HelpRow(
                        title = stringResource(row.titleRes),
                        body = stringResource(row.bodyRes),
                        token = row.token,
                    )
                }
            }
        }

        // ---- options & normalization ----
        HelpSection(
            title = stringResource(R.string.search_help_options_title),
            hint = stringResource(R.string.search_help_options_hint),
        ) {
            HelpCard {
                HelpRow(
                    title = stringResource(R.string.search_option_profile),
                    body = stringResource(R.string.search_help_profiles_hint),
                )
                ArabicNormalizationProfile.entries.forEach { profile ->
                    HelpDivider()
                    HelpRow(title = profileLabel(profile), body = profileHint(profile))
                }
                HelpDivider()
                HelpRow(
                    title = stringResource(R.string.search_option_scope),
                    body = stringResource(R.string.search_help_scope_body),
                )
                HelpDivider()
                HelpRow(
                    title = stringResource(R.string.search_option_sort),
                    body = stringResource(R.string.search_help_sort_body),
                )
                HelpDivider()
                HelpRow(
                    title = stringResource(R.string.search_fuzzy_chip),
                    body = stringResource(R.string.search_help_fuzzy_body),
                )
            }
        }

        // ---- reading a result ----
        HelpSection(
            title = stringResource(R.string.search_help_results_title),
            hint = stringResource(R.string.search_help_results_body),
        ) {
            HelpCard {
                MatchKind.entries.forEachIndexed { index, kind ->
                    if (index > 0) HelpDivider()
                    HelpRow(title = matchKindLabel(kind), body = matchHelpBody(kind))
                }
            }
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
            ) {
                HelpNote(stringResource(R.string.search_help_summary_body))
                HelpNote(stringResource(R.string.search_help_open_body))
                HelpNote(stringResource(R.string.search_help_empty_body))
                HelpNote(stringResource(R.string.search_help_history_body))
            }
        }

        // ---- the visual builder ----
        HelpSection(
            title = stringResource(R.string.search_help_builder_title),
            hint = stringResource(R.string.search_help_builder_body),
        ) {}

        // ---- notes & limits ----
        HelpSection(
            title = stringResource(R.string.search_help_limits_title),
            hint = stringResource(R.string.search_help_limits_body),
        ) {}

        // ---- tappable examples ----
        HelpSection(
            title = stringResource(R.string.search_help_examples_title),
            hint = stringResource(R.string.search_help_examples_hint),
        ) {
            HelpCard {
                SearchHelpExamples.ROWS.forEachIndexed { index, example ->
                    if (index > 0) HelpDivider()
                    HelpExampleRow(
                        example = example,
                        index = index,
                        onApply = onApplyExample,
                    )
                }
            }
        }

        Spacer(Modifier.height(geometry.spacing.xs))
        PrimaryButton(
            label = stringResource(R.string.search_help_done),
            onClick = onDismiss,
        )
}
}

@Composable
private fun modeHelpBody(mode: SearchMode): String = stringResource(
    when (mode) {
        SearchMode.SIMPLE -> R.string.search_help_mode_simple_body
        SearchMode.PHRASE -> R.string.search_help_mode_phrase_body
        SearchMode.ADVANCED -> R.string.search_help_mode_advanced_body
        SearchMode.REGEX -> R.string.search_help_mode_regex_body
    },
)

@Composable
private fun matchHelpBody(kind: MatchKind): String = stringResource(
    when (kind) {
        MatchKind.PHRASE -> R.string.search_help_match_phrase
        MatchKind.EXACT_WORD -> R.string.search_help_match_exact_word
        MatchKind.PREFIX -> R.string.search_help_match_prefix
        MatchKind.WILDCARD -> R.string.search_help_match_wildcard
        MatchKind.FUZZY -> R.string.search_help_match_fuzzy
        MatchKind.REGEX -> R.string.search_help_match_regex
        MatchKind.PROXIMITY -> R.string.search_help_match_proximity
        MatchKind.SURAH_NAME -> R.string.search_help_match_surah_name
        MatchKind.FIELD -> R.string.search_help_match_field
        MatchKind.NOT -> R.string.search_help_match_not
        MatchKind.REFERENCE -> R.string.search_help_match_reference
    },
)

@Composable
private fun HelpSection(
    title: String,
    hint: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
    ) {
        SectionLabel(title)
        if (hint != null) {
            Text(
                text = hint,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary,
            )
        }
        content()
    }
}

@Composable
private fun HelpCard(content: @Composable ColumnScope.() -> Unit) {
    val geometry = LocalHawraaGeometry.current
    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(geometry.radius.lg),
        rimLight = false,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            content = content,
        )
    }
}

@Composable
private fun HelpDivider() {
    val tokens = LocalHawraaTokens.current
    val geometry = LocalHawraaGeometry.current
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = geometry.spacing.lg)
            .height(geometry.glass.hairline)
            .background(tokens.glassBorder.copy(alpha = 0.6f)),
    )
}

/** One reference row: optional LTR syntax token, a short name and the explanation. */
@Composable
private fun HelpRow(
    title: String,
    body: String,
    token: String? = null,
) {
    val tokens = LocalHawraaTokens.current
    val geometry = LocalHawraaGeometry.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = geometry.spacing.lg, vertical = geometry.spacing.md),
        verticalArrangement = Arrangement.spacedBy(geometry.spacing.xs),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
        ) {
            if (token != null) HelpToken(text = token)
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = tokens.text,
            )
        }
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = tokens.textSecondary,
        )
    }
}

/** A technical token (operator, field, example) — always LTR, whatever the UI language. */
@Composable
private fun HelpToken(text: String) {
    val tokens = LocalHawraaTokens.current
    val geometry = LocalHawraaGeometry.current
    GlassSurface(
        shape = RoundedCornerShape(geometry.radius.sm),
        rimLight = false,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(textDirection = TextDirection.Ltr),
            fontWeight = FontWeight.SemiBold,
            color = tokens.accent,
            maxLines = 1,
            modifier = Modifier.padding(
                horizontal = geometry.spacing.sm,
                vertical = geometry.spacing.xs,
            ),
        )
    }
}

@Composable
private fun HelpNote(text: String) {
    val tokens = LocalHawraaTokens.current
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = tokens.textSecondary,
    )
}

/** A tappable example: the query in accent ink, its caption below, the whole row is the target. */
@Composable
private fun HelpExampleRow(
    example: HelpExample,
    index: Int,
    onApply: (String) -> Unit,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button) { onApply(example.query) }
            .testTag("search_help_example_$index")
            .padding(horizontal = geometry.spacing.lg, vertical = geometry.spacing.md),
        verticalArrangement = Arrangement.spacedBy(geometry.spacing.xs),
    ) {
        Text(
            text = example.query,
            style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr),
            fontWeight = FontWeight.SemiBold,
            color = tokens.accent,
        )
        Text(
            text = stringResource(example.labelRes),
            style = MaterialTheme.typography.bodySmall,
            color = tokens.textSecondary,
        )
    }
}
