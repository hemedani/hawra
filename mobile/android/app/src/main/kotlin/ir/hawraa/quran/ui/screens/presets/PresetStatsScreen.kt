package ir.hawraa.quran.ui.screens.presets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.hawraa.quran.R
import ir.hawraa.quran.domain.paletteIndexFor
import ir.hawraa.quran.domain.preset.JuzRecitation
import ir.hawraa.quran.domain.preset.PresetMode
import ir.hawraa.quran.domain.preset.PresetRecitation
import ir.hawraa.quran.domain.preset.PresetStatistics
import ir.hawraa.quran.domain.preset.RepeatBucket
import ir.hawraa.quran.domain.preset.RepeatTier
import ir.hawraa.quran.domain.preset.RepeatedAyah
import ir.hawraa.quran.domain.preset.SurahRecitation
import ir.hawraa.quran.domain.quran.toPersianDigits
import ir.hawraa.quran.domain.recitation.AyahNumbering
import ir.hawraa.quran.ui.appLocale
import ir.hawraa.quran.ui.components.BubbleButton
import ir.hawraa.quran.ui.components.GlassHeader
import ir.hawraa.quran.ui.components.GlassSurface
import ir.hawraa.quran.ui.components.ICON_GLYPHS
import ir.hawraa.quran.ui.components.Icon
import ir.hawraa.quran.ui.components.LocalShellInsets
import ir.hawraa.quran.ui.components.ScreenFrame
import ir.hawraa.quran.ui.screens.history.durationLabel
import ir.hawraa.quran.ui.theme.AuroraRamps
import ir.hawraa.quran.ui.theme.LocalGlassColors
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalHawraaTokens
import ir.hawraa.quran.ui.theme.OceanCascade
import ir.hawraa.quran.ui.theme.oceanEntrance
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import kotlin.math.roundToInt

/**
 * The presets' statistics page (DESIGN.md §10.6.1), opened from the presets page.
 *
 * One question organises the whole page: *how much of the Quran have my presets recited, and
 * which parts have I gone back to?* The centrepiece is the [RecitationRing] — the entire mushaf
 * as 6,236 radial ticks whose height is the ayah's repeat tier — supported by the repeat
 * distribution (returns), the thirty-juz grid, and each preset's share of the coverage. The hero
 * card condenses the totals, and the footnote says what the figures are derived from, because a
 * statistic without its scope is a rumour.
 *
 * The same page also serves the single-preset view opened from a History item: the route's
 * optional `preset` argument makes the ViewModel fold only that preset's ledger rows, and the
 * page swaps the presets' share plate for two more personal instruments — the verses returned to
 * most often ([EchoesPlate]) and a skyline of all 114 surahs ([SurahsPlate]) — while the hero
 * names the preset and the span of its journey. Every number on the page then answers for that
 * one preset alone.
 *
 * Like every pushed page it uses `GlassSurface` (never `FrostedSurface`) in the body: the body is
 * itself a backdrop source for `ScreenFrame`, and a frosted pane here would sample the layer it is
 * being drawn into.
 */
@Composable
fun PresetStatsScreen(
    onBack: () -> Unit,
    viewModel: PresetStatsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    PresetStatsContent(state = state, onBack = onBack)
}

/** Stateless body, so the layout can be screenshot-tested without Hilt or a database. */
@Composable
internal fun PresetStatsContent(
    state: PresetStatsUiState,
    onBack: () -> Unit = {},
) {
    val geometry = LocalHawraaGeometry.current
    val shellInsets = LocalShellInsets.current
    val persian = LocalConfiguration.current.appLocale().language == "fa"
    val surahNames = if (persian) state.surahNamesFa else state.surahNamesEn
    val scope = state.scope

    ScreenFrame(
        header = { headerModifier ->
            GlassHeader(
                modifier = headerModifier,
                title = stringResource(R.string.preset_stats_title),
                overline = stringResource(
                    if (scope != null) R.string.preset_stats_preset_overline else R.string.preset_stats_overline,
                ),
                userTitle = true,
                leading = {
                    BubbleButton(
                        icon = ICON_GLYPHS.getValue("back"),
                        contentDescription = stringResource(R.string.back),
                        onClick = onBack,
                        size = geometry.controls.md,
                    )
                },
            )
        },
    ) { topInset ->
        when {
            state.isLoading -> Unit

            state.stats.isEmpty -> EmptyStats(
                scope = scope,
                modifier = Modifier.padding(top = topInset, bottom = shellInsets.bottom),
            )

            else -> OceanCascade {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("preset_stats_screen"),
                    contentPadding = PaddingValues(
                        start = geometry.spacing.lg,
                        end = geometry.spacing.lg,
                        top = topInset,
                        bottom = shellInsets.bottom + geometry.spacing.xl,
                    ),
                    verticalArrangement = Arrangement.spacedBy(geometry.spacing.md),
                ) {
                    item(key = "hero") {
                        HeroPlate(
                            stats = state.stats,
                            scope = scope,
                            persian = persian,
                            modifier = Modifier.oceanEntrance(0),
                        )
                    }
                    item(key = "ring") {
                        RingPlate(
                            stats = state.stats,
                            surahNames = surahNames,
                            persian = persian,
                            modifier = Modifier.oceanEntrance(1),
                        )
                    }
                    if (scope != null) {
                        // The single-preset page: the reader's own returns and a skyline of all
                        // 114 surahs, in place of the cross-preset share plate.
                        item(key = "echoes") {
                            EchoesPlate(
                                stats = state.stats,
                                surahNames = surahNames,
                                persian = persian,
                                modifier = Modifier.oceanEntrance(2),
                            )
                        }
                        item(key = "echo") {
                            EchoPlate(
                                stats = state.stats,
                                persian = persian,
                                modifier = Modifier.oceanEntrance(3),
                            )
                        }
                        item(key = "surahs") {
                            SurahsPlate(
                                stats = state.stats,
                                persian = persian,
                                modifier = Modifier.oceanEntrance(4),
                            )
                        }
                        item(key = "juz") {
                            JuzPlate(
                                stats = state.stats,
                                persian = persian,
                                modifier = Modifier.oceanEntrance(5),
                            )
                        }
                        item(key = "note") {
                            ScopeNote(
                                derivedFromSittings = state.derivedFromSittings,
                                modifier = Modifier.oceanEntrance(6),
                            )
                        }
                    } else {
                        item(key = "echo") {
                            EchoPlate(
                                stats = state.stats,
                                persian = persian,
                                modifier = Modifier.oceanEntrance(2),
                            )
                        }
                        item(key = "juz") {
                            JuzPlate(
                                stats = state.stats,
                                persian = persian,
                                modifier = Modifier.oceanEntrance(3),
                            )
                        }
                        item(key = "presets") {
                            PresetsPlate(
                                stats = state.stats,
                                persian = persian,
                                modifier = Modifier.oceanEntrance(4),
                            )
                        }
                        item(key = "note") {
                            ScopeNote(
                                derivedFromSittings = state.derivedFromSittings,
                                modifier = Modifier.oceanEntrance(5),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * The footnote under the last plate: what the figures are derived from. A manual preset has no
 * ledger rows, so its page is built from its sittings and says so; every other page names the
 * coverage ledger.
 */
@Composable
private fun ScopeNote(
    derivedFromSittings: Boolean,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    Text(
        text = stringResource(
            if (derivedFromSittings) R.string.preset_stats_manual_note else R.string.preset_stats_scope_note,
        ),
        style = MaterialTheme.typography.labelSmall,
        color = LocalHawraaTokens.current.textTertiary,
        textAlign = TextAlign.Center,
        modifier = modifier
            .fillMaxWidth()
            .padding(top = geometry.spacing.sm, start = geometry.spacing.md, end = geometry.spacing.md),
    )
}

/**
 * One glass plate with a title and a one-line question under it. The plates are the page's
 * chapters: the title names the instrument, the hint names the question it answers.
 */
@Composable
private fun StatsPlate(
    title: String,
    hint: String,
    tag: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .testTag(tag),
        shape = RoundedCornerShape(geometry.radius.card),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(geometry.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(geometry.spacing.md),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(geometry.spacing.xxs)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.text,
                )
                Text(
                    text = hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary,
                )
            }
            content()
        }
    }
}

/** The hero: verses covered as a numeral, the share of the Quran, and three quiet facts. */
@Composable
private fun HeroPlate(
    stats: PresetStatistics,
    scope: PresetStatsScope?,
    persian: Boolean,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val geo = geometry.presetStats
    val untitled = stringResource(R.string.preset_stats_presets_untitled)
    val archived = stringResource(R.string.preset_stats_presets_archived)

    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("preset_stats_hero"),
        shape = RoundedCornerShape(geometry.radius.card),
        strong = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(geometry.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(geometry.spacing.lg),
        ) {
            if (scope != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(geometry.spacing.xs),
                ) {
                    Text(
                        text = scope.name.takeIf { it.isNotBlank() } ?: untitled,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = tokens.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("preset_stats_scope_name"),
                    )
                    if (scope.archived) {
                        Text(
                            text = archived,
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textTertiary,
                            maxLines = 1,
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(geometry.spacing.xxs),
                ) {
                    Text(
                        text = stringResource(
                            if (scope != null) R.string.preset_stats_hero_label_one else R.string.preset_stats_hero_label,
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = tokens.textSecondary,
                    )
                    Row {
                        Text(
                            text = digits(stats.coveredAyahs, persian),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = geo.heroNumeralSp.sp,
                                lineHeight = geo.heroNumeralSp.sp,
                                fontFeatureSettings = "tnum",
                            ),
                            fontWeight = FontWeight.Bold,
                            color = tokens.accent,
                            modifier = Modifier.alignByBaseline(),
                        )
                        Spacer(Modifier.width(geometry.spacing.xs))
                        Text(
                            text = stringResource(R.string.preset_stats_unit_ayahs),
                            style = MaterialTheme.typography.titleSmall,
                            color = tokens.textSecondary,
                            modifier = Modifier.alignByBaseline(),
                        )
                    }
                    Text(
                        text = stringResource(
                            R.string.preset_stats_of_total_ayahs,
                            digits(stats.totalAyahs, persian),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary,
                    )
                    if (scope != null) {
                        JourneyLine(stats = stats, persian = persian)
                    }
                }
                PresetCoverageRing(
                    fraction = stats.fraction,
                    centerText = percent(stats.fraction, persian),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
            ) {
                FactTile(
                    value = digits(stats.surahsCompleted, persian),
                    label = stringResource(R.string.preset_stats_surahs_done),
                    modifier = Modifier.weight(1f),
                    sub = stringResource(R.string.preset_stats_of_total, digits(AyahNumbering.SURAH_COUNT, persian)),
                )
                FactTile(
                    value = digits(stats.juzCompleted, persian),
                    label = stringResource(R.string.preset_stats_juz_done),
                    modifier = Modifier.weight(1f),
                    sub = stringResource(R.string.preset_stats_of_total, digits(AyahNumbering.JUZ_COUNT, persian)),
                )
                FactTile(
                    value = durationLabel(stats.listenedSec, persian),
                    label = stringResource(R.string.preset_stats_time),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** The ring: the whole Quran as a circle of tiers, its legend, the headline facts and top surahs. */
@Composable
private fun RingPlate(
    stats: PresetStatistics,
    surahNames: Map<Int, String>,
    persian: Boolean,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val geo = geometry.presetStats
    val topSurahs = stats.surahs
        .filter { it.totalPlays > 0 }
        .sortedWith(compareByDescending<SurahRecitation> { it.totalPlays }.thenBy { it.number })
        .take(TOP_SURAHS)
    val maxSurahPlays = topSurahs.firstOrNull()?.totalPlays?.coerceAtLeast(1) ?: 1

    StatsPlate(
        title = stringResource(R.string.preset_stats_ring_title),
        hint = stringResource(R.string.preset_stats_ring_hint),
        tag = "preset_stats_ring",
        modifier = modifier,
    ) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            RecitationRing(playsByAyah = stats.playsByAyah)
            Column(
                modifier = Modifier.width(geo.ringCenterWidth),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(geometry.spacing.xxs),
            ) {
                Text(
                    text = percent(stats.fraction, persian),
                    style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.accent,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = stringResource(R.string.preset_stats_of_quran),
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textSecondary,
                    textAlign = TextAlign.Center,
                )
            }
        }
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(geometry.spacing.xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LegendItem(
                    alpha = geo.ringUntouchedAlpha,
                    label = stringResource(R.string.preset_stats_legend_untouched),
                    outlined = true,
                )
                LegendItem(
                    alpha = geo.ringOnceAlpha,
                    label = stringResource(R.string.preset_stats_legend_once),
                )
                LegendItem(
                    alpha = geo.ringTwiceAlpha,
                    label = stringResource(R.string.preset_stats_legend_twice),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LegendItem(
                    alpha = geo.ringThriceAlpha,
                    label = stringResource(R.string.preset_stats_legend_thrice),
                )
                LegendItem(
                    alpha = geo.ringManyAlpha,
                    label = stringResource(R.string.preset_stats_legend_many),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
        ) {
            FactTile(
                value = digits(stats.coveredAyahs, persian),
                label = stringResource(R.string.preset_stats_covered),
                modifier = Modifier.weight(1f),
            )
            FactTile(
                value = digits(stats.repeatedAyahs, persian),
                label = stringResource(R.string.preset_stats_repeated),
                modifier = Modifier.weight(1f),
            )
            FactTile(
                value = if (stats.maxPlays > 0) {
                    stringResource(R.string.preset_stats_times, digits(stats.maxPlays, persian))
                } else {
                    "—"
                },
                label = stringResource(R.string.preset_stats_most_repeated),
                modifier = Modifier.weight(1f),
            )
        }
        if (topSurahs.isNotEmpty()) {
            Text(
                text = stringResource(R.string.preset_stats_echo_top),
                style = MaterialTheme.typography.labelMedium,
                color = tokens.textSecondary,
            )
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
            ) {
                topSurahs.forEach { surah ->
                    val name = surahNames[surah.number] ?: digits(surah.number, persian)
                    val ramp = AuroraRamps[paletteIndexFor("surah:${surah.number}")]
                    Column(verticalArrangement = Arrangement.spacedBy(geometry.spacing.xxs)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = stringResource(
                                    R.string.preset_stats_times,
                                    digits(surah.totalPlays, persian),
                                ),
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = tokens.textSecondary,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(geo.miniBarHeight)
                                .clip(RoundedCornerShape(geometry.radius.pill))
                                .background(tokens.accent.copy(alpha = geo.barTrackAlpha)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth((surah.totalPlays.toFloat() / maxSurahPlays).coerceIn(0.04f, 1f))
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(geometry.radius.pill))
                                    .background(ramp.third),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** The returns: how many verses sit in each repeat tier, and the effort those returns cost. */
@Composable
private fun EchoPlate(
    stats: PresetStatistics,
    persian: Boolean,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val geo = geometry.presetStats
    val maxBucket = stats.buckets.maxOfOrNull { it.ayahs }?.coerceAtLeast(1) ?: 1
    val a11y = stringResource(R.string.preset_stats_echo_a11y)

    StatsPlate(
        title = stringResource(R.string.preset_stats_echo_title),
        hint = stringResource(R.string.preset_stats_echo_hint),
        tag = "preset_stats_echo",
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = a11y },
            verticalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
        ) {
            stats.buckets.forEach { bucket ->
                BucketRow(
                    bucket = bucket,
                    maxAyahs = maxBucket,
                    persian = persian,
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
        ) {
            FactTile(
                value = digits(stats.extraPlays, persian),
                label = stringResource(R.string.preset_stats_extra_passes),
                modifier = Modifier.weight(1f),
            )
            FactTile(
                value = digits(stats.khatms, persian),
                label = stringResource(R.string.preset_stats_khatms),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun BucketRow(
    bucket: RepeatBucket,
    maxAyahs: Int,
    persian: Boolean,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val geo = geometry.presetStats
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
    ) {
        Text(
            text = tierLabel(bucket.tier),
            style = MaterialTheme.typography.labelSmall,
            color = tokens.textSecondary,
            maxLines = 1,
            modifier = Modifier.width(geo.bucketLabelWidth),
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(geo.bucketBarHeight)
                .clip(RoundedCornerShape(geometry.radius.pill))
                .background(tokens.accent.copy(alpha = geo.bucketTrackAlpha)),
        ) {
            if (bucket.ayahs > 0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth((bucket.ayahs.toFloat() / maxAyahs).coerceIn(0.02f, 1f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(geometry.radius.pill))
                        .background(tokens.accent.copy(alpha = tierAlpha(bucket.tier, geo))),
                )
            }
        }
        Text(
            text = digits(bucket.ayahs, persian),
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = tokens.textTertiary,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.width(geo.bucketCountWidth),
        )
    }
}

/**
 * The verses this preset has returned to most (single-preset page): a ranked list where each
 * verse carries a row of beads, one per recitation (capped at `echoMaxBeads`, with a "+n" tail
 * when the count runs past the cap) and its count in the accent colour.
 *
 * The bead row is the creative hook: a verse read five times shows five beads at the tier's
 * brightness, so the reader sees the *rhythm* of their returns rather than a bare number.
 */
@Composable
private fun EchoesPlate(
    stats: PresetStatistics,
    surahNames: Map<Int, String>,
    persian: Boolean,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val a11y = stringResource(R.string.preset_stats_echoes_a11y)

    StatsPlate(
        title = stringResource(R.string.preset_stats_echoes_title),
        hint = stringResource(R.string.preset_stats_echoes_hint),
        tag = "preset_stats_echoes",
        modifier = modifier,
    ) {
        if (stats.topRepeated.isEmpty()) {
            Text(
                text = stringResource(R.string.preset_stats_echoes_empty),
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary,
                modifier = Modifier.testTag("preset_stats_echoes_empty"),
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = a11y },
                verticalArrangement = Arrangement.spacedBy(geometry.spacing.md),
            ) {
                stats.topRepeated.forEach { verse ->
                    RepeatedVerseRow(
                        verse = verse,
                        surahName = surahNames[verse.surah] ?: digits(verse.surah, persian),
                        persian = persian,
                    )
                }
            }
        }
    }
}

@Composable
private fun RepeatedVerseRow(
    verse: RepeatedAyah,
    surahName: String,
    persian: Boolean,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val geo = geometry.presetStats
    val tier = RepeatTier.of(verse.plays) ?: RepeatTier.ONCE
    val beads = verse.plays.coerceAtMost(geo.echoMaxBeads)
    val overflow = verse.plays - beads
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("preset_stats_echoes_${verse.globalAyah}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(geometry.spacing.xxs),
        ) {
            Text(
                text = stringResource(
                    R.string.preset_stats_verse_label,
                    surahName,
                    digits(verse.ayah, persian),
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(geo.echoBeadGap),
            ) {
                repeat(beads) {
                    Box(
                        modifier = Modifier
                            .size(geo.echoBead)
                            .clip(CircleShape)
                            .background(tokens.accent.copy(alpha = tierAlpha(tier, geo))),
                    )
                }
                if (overflow > 0) {
                    Text(
                        text = "+${digits(overflow, persian)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textTertiary,
                        maxLines = 1,
                    )
                }
            }
        }
        Text(
            text = stringResource(R.string.preset_stats_times, digits(verse.plays, persian)),
            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = tokens.accent,
            maxLines = 1,
        )
    }
}

/**
 * The surah skyline (single-preset page): all 114 surahs as one bar each, in mushaf order, with
 * the completed count beneath. Height is coverage of the surah, brightness is its highest repeat
 * tier — so the chart answers "how far through the book, and where did I go back?" in one glance.
 */
@Composable
private fun SurahsPlate(
    stats: PresetStatistics,
    persian: Boolean,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalHawraaTokens.current
    val completed = stats.surahsCompleted

    StatsPlate(
        title = stringResource(R.string.preset_stats_surahs_title),
        hint = stringResource(R.string.preset_stats_surahs_hint),
        tag = "preset_stats_surahs",
        modifier = modifier,
    ) {
        SurahConstellation(surahs = stats.surahs)
        Text(
            text = if (completed > 0) {
                stringResource(R.string.preset_stats_surahs_completed, digits(completed, persian))
            } else {
                stringResource(R.string.preset_stats_surahs_none)
            },
            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
            color = tokens.textSecondary,
            modifier = Modifier.testTag("preset_stats_surahs_completed"),
        )
    }
}

/** The thirty juz as a grid of tiles: fill is coverage, a dot means repeated verses. */
@Composable
private fun JuzPlate(
    stats: PresetStatistics,
    persian: Boolean,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val geo = geometry.presetStats
    val a11y = stringResource(R.string.preset_stats_juz_a11y)

    StatsPlate(
        title = stringResource(R.string.preset_stats_juz_title),
        hint = stringResource(R.string.preset_stats_juz_hint),
        tag = "preset_stats_juz",
        modifier = modifier,
    ) {
        Text(
            text = stringResource(
                R.string.preset_stats_juz_summary,
                digits(stats.juzCompleted, persian),
                digits(AyahNumbering.JUZ_COUNT, persian),
            ),
            style = MaterialTheme.typography.bodySmall,
            color = tokens.textSecondary,
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = a11y },
            verticalArrangement = Arrangement.spacedBy(geo.juzTileGap),
        ) {
            stats.juz.chunked(geo.juzColumns).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(geo.juzTileGap),
                ) {
                    row.forEach { juz ->
                        JuzTile(
                            juz = juz,
                            persian = persian,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    // Keep the last row's tiles the same width as every other row.
                    repeat(geo.juzColumns - row.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(geometry.spacing.xs),
        ) {
            Box(
                modifier = Modifier
                    .size(geo.juzDot)
                    .clip(CircleShape)
                    .background(tokens.accent),
            )
            Text(
                text = stringResource(R.string.preset_stats_juz_legend_repeat),
                style = MaterialTheme.typography.labelSmall,
                color = tokens.textTertiary,
            )
        }
    }
}

@Composable
private fun JuzTile(
    juz: JuzRecitation,
    persian: Boolean,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val geo = geometry.presetStats
    val shape = RoundedCornerShape(geometry.radius.tile)
    val description = stringResource(
        R.string.preset_stats_juz_tile,
        digits(juz.number, persian),
        digits(juz.coveredAyahs, persian),
        digits(juz.ayahCount, persian),
    )
    val fill = (geo.juzTileTrackAlpha + geo.juzTileFillAlpha * juz.fraction).coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .height(geo.juzTileHeight)
            .testTag("preset_stats_juz_${juz.number}")
            .semantics { contentDescription = description }
            .clip(shape)
            .background(tokens.accent.copy(alpha = fill))
            .then(
                if (juz.completed) {
                    Modifier.border(
                        BorderStroke(geometry.glass.borderWidth, tokens.accent.copy(alpha = geo.juzTileBorderAlpha)),
                        shape,
                    )
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (juz.repeatedAyahs > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(geo.juzDotInset)
                    .size(geo.juzDot)
                    .clip(CircleShape)
                    .background(tokens.accent),
            )
        }
        Text(
            text = digits(juz.number, persian),
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = if (juz.coveredAyahs > 0) FontWeight.SemiBold else FontWeight.Normal,
            color = if (juz.coveredAyahs > 0) tokens.text else tokens.textTertiary,
            maxLines = 1,
        )
    }
}

/** The presets: which recipe carried the reader furthest, and how each one's coverage adds up. */
@Composable
private fun PresetsPlate(
    stats: PresetStatistics,
    persian: Boolean,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val geo = geometry.presetStats
    val a11y = stringResource(R.string.preset_stats_presets_a11y)
    val untitled = stringResource(R.string.preset_stats_presets_untitled)

    StatsPlate(
        title = stringResource(R.string.preset_stats_presets_title),
        hint = stringResource(R.string.preset_stats_presets_hint),
        tag = "preset_stats_presets",
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = a11y },
            verticalArrangement = Arrangement.spacedBy(geometry.spacing.md),
        ) {
            stats.presets.forEach { preset ->
                PresetShareRow(
                    preset = preset,
                    untitled = untitled,
                    persian = persian,
                )
            }
        }
    }
}

@Composable
private fun PresetShareRow(
    preset: PresetRecitation,
    untitled: String,
    persian: Boolean,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val geo = geometry.presetStats
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("preset_stats_preset_${preset.clientId}"),
        verticalArrangement = Arrangement.spacedBy(geometry.spacing.xxs),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(geometry.spacing.xs),
        ) {
            Text(
                text = preset.name.takeIf { it.isNotBlank() } ?: untitled,
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (preset.archived) {
                Text(
                    text = stringResource(R.string.preset_stats_presets_archived),
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textTertiary,
                    maxLines = 1,
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(geo.presetBarHeight)
                .clip(RoundedCornerShape(geometry.radius.pill))
                .background(tokens.accent.copy(alpha = geo.presetBarTrackAlpha)),
        ) {
            if (preset.coveredAyahs > 0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(preset.fraction.coerceIn(0.02f, 1f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(geometry.radius.pill))
                        .background(tokens.accent.copy(alpha = geo.barFillAlpha)),
                )
            }
        }
        Text(
            text = stringResource(
                R.string.preset_stats_preset_line,
                percent(preset.fraction, persian),
                digits(preset.coveredAyahs, persian),
            ),
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = tokens.textSecondary,
        )
    }
}

/**
 * One legend entry. [outlined] draws a hollow ring instead of a filled dot: the untouched verses
 * on the chart are the base circle itself (6,236 overlapping stubs read as one solid ring), so a
 * faint filled dot at the stub alpha would misdescribe them.
 */
@Composable
private fun LegendItem(
    alpha: Float,
    label: String,
    modifier: Modifier = Modifier,
    outlined: Boolean = false,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val shape = CircleShape
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(geometry.spacing.xxs),
    ) {
        Box(
            modifier = Modifier
                .size(geometry.presetStats.legendSwatch)
                .clip(shape)
                .then(
                    if (outlined) {
                        Modifier.border(
                            BorderStroke(geometry.glass.hairline, tokens.accent.copy(alpha = geometry.presetStats.legendRingAlpha)),
                            shape,
                        )
                    } else {
                        Modifier.background(tokens.accent.copy(alpha = alpha))
                    },
                ),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tokens.textSecondary,
            maxLines = 1,
        )
    }
}

@Composable
private fun FactTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    sub: String? = null,
    accent: Color? = null,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = accent ?: tokens.accent,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(geometry.spacing.xxs))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tokens.textSecondary,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (sub != null) {
            Spacer(Modifier.height(geometry.spacing.xxs))
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall,
                color = tokens.textTertiary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun EmptyStats(
    scope: PresetStatsScope?,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val glass = LocalGlassColors.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = geometry.spacing.xl),
        contentAlignment = Alignment.Center,
    ) {
        GlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = geometry.maxContentWidth)
                .testTag("preset_stats_empty"),
            shape = RoundedCornerShape(geometry.radius.card),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = geometry.spacing.lg, vertical = geometry.spacing.xxl),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(geometry.tiles.lg)
                        .clip(RoundedCornerShape(geometry.radius.tile))
                        .background(glass.accentSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        name = "insights",
                        contentDescription = null,
                        tint = tokens.accent,
                        size = geometry.icons.lg,
                    )
                }
                Spacer(Modifier.height(geometry.spacing.md))
                Text(
                    text = stringResource(R.string.preset_stats_empty_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.text,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(geometry.spacing.sm))
                Text(
                    text = stringResource(
                        if (scope?.mode == PresetMode.MANUAL) {
                            R.string.preset_stats_empty_manual_body
                        } else {
                            R.string.preset_stats_empty_body
                        },
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.textSecondary,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun tierLabel(tier: RepeatTier): String = stringResource(
    when (tier) {
        RepeatTier.ONCE -> R.string.preset_stats_legend_once
        RepeatTier.TWICE -> R.string.preset_stats_legend_twice
        RepeatTier.THRICE -> R.string.preset_stats_legend_thrice
        RepeatTier.MANY -> R.string.preset_stats_legend_many
    },
)

/** A ledger stamp as `yyyy/MM/dd` in the reader's digits: locale-independent and easy to scan. */
private fun formatDate(epochMillis: Long, persian: Boolean): String {
    val date = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).toLocalDate()
    val raw = String.format(Locale.ROOT, "%04d/%02d/%02d", date.year, date.monthValue, date.dayOfMonth)
    return if (persian) raw.toPersianDigits() else raw
}

/**
 * The span of the preset's journey: first recitation to last, from the ledger's stamps. Shown
 * only when the preset has at least one stamped row, so a legacy ledger without stamps never
 * prints an epoch date.
 */
@Composable
private fun JourneyLine(
    stats: PresetStatistics,
    persian: Boolean,
) {
    val first = stats.firstAt ?: return
    val last = stats.lastAt ?: first
    val text = if (last > first) {
        stringResource(
            R.string.preset_stats_journey,
            formatDate(first, persian),
            formatDate(last, persian),
        )
    } else {
        formatDate(first, persian)
    }
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
        color = LocalHawraaTokens.current.textTertiary,
        maxLines = 1,
        modifier = Modifier.testTag("preset_stats_journey"),
    )
}

/** A share of the Quran in the reader's digits: one decimal below 1 %, whole numbers above. */
private fun percent(fraction: Float, persian: Boolean): String {
    val value = fraction.coerceIn(0f, 1f) * 100f
    val raw = if (value < 1f && value > 0f) {
        String.format(Locale.ROOT, "%.1f", value)
    } else {
        value.roundToInt().toString()
    }
    return if (persian) "${raw.replace(".", "\u066B").toPersianDigits()}\u066A" else "$raw%"
}

private fun digits(value: Int, persian: Boolean): String =
    if (persian) value.toString().toPersianDigits() else value.toString()

private const val TOP_SURAHS = 5
