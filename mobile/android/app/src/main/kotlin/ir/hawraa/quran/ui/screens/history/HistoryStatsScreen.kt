package ir.hawraa.quran.ui.screens.history

import androidx.compose.foundation.background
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.hawraa.quran.R
import ir.hawraa.quran.domain.activity.ReadingVoyage
import ir.hawraa.quran.domain.activity.ReadingVoyageDefaults
import ir.hawraa.quran.domain.paletteIndexFor
import ir.hawraa.quran.domain.quran.toPersianDigits
import ir.hawraa.quran.ui.appLocale
import ir.hawraa.quran.ui.components.BubbleButton
import ir.hawraa.quran.ui.components.GlassHeader
import ir.hawraa.quran.ui.components.GlassSurface
import ir.hawraa.quran.ui.components.ICON_GLYPHS
import ir.hawraa.quran.ui.components.Icon
import ir.hawraa.quran.ui.components.LocalShellInsets
import ir.hawraa.quran.ui.components.ScreenFrame
import ir.hawraa.quran.ui.theme.AuroraRamps
import ir.hawraa.quran.ui.theme.LocalGlassColors
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalHawraaTokens
import ir.hawraa.quran.ui.theme.OceanCascade
import ir.hawraa.quran.ui.theme.oceanEntrance
import java.text.DateFormat
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * The Voyage (سیاحت‌نامه): the statistics page inside History (DESIGN.md §10.3.1).
 *
 * Five instruments, five different questions about the same sittings — *when* (the tide of days),
 * *where* in the mushaf (the ring), *at what hour* (the clock rose), *how long each sitting was*
 * (the pearl strand) and *with which pattern* (the rivers). The hero card condenses the totals,
 * and the footnote says what the numbers are derived from, because a statistic without its scope
 * is a rumour.
 *
 * Like every pushed page it uses `GlassSurface` (never `FrostedSurface`) in the body: the body is
 * itself a backdrop source for `ScreenFrame`, and a frosted pane here would sample the layer it is
 * being drawn into.
 */
@Composable
fun HistoryStatsScreen(
    onBack: () -> Unit,
    viewModel: HistoryStatsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    HistoryStatsContent(state = state, onBack = onBack)
}

/** Stateless body, so the layout can be screenshot-tested without Hilt or a database. */
@Composable
internal fun HistoryStatsContent(
    state: HistoryStatsUiState,
    onBack: () -> Unit = {},
) {
    val geometry = LocalHawraaGeometry.current
    val shellInsets = LocalShellInsets.current
    val persian = LocalConfiguration.current.appLocale().language == "fa"
    val surahNames = if (persian) state.surahNamesFa else state.surahNamesEn

    ScreenFrame(
        header = { headerModifier ->
            GlassHeader(
                modifier = headerModifier,
                title = stringResource(R.string.history_stats_title),
                overline = stringResource(R.string.history_stats_overline),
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

            state.voyage.isEmpty -> EmptyStats(
                modifier = Modifier.padding(top = topInset, bottom = shellInsets.bottom),
            )

            else -> OceanCascade {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("history_stats_screen"),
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
                            voyage = state.voyage,
                            today = state.today,
                            persian = persian,
                            modifier = Modifier.oceanEntrance(0),
                        )
                    }
                    item(key = "tide") {
                        TidePlate(
                            voyage = state.voyage,
                            today = state.today,
                            persian = persian,
                            modifier = Modifier.oceanEntrance(1),
                        )
                    }
                    item(key = "ring") {
                        RingPlate(
                            voyage = state.voyage,
                            surahNames = surahNames,
                            persian = persian,
                            modifier = Modifier.oceanEntrance(2),
                        )
                    }
                    item(key = "clock") {
                        ClockPlate(
                            voyage = state.voyage,
                            persian = persian,
                            modifier = Modifier.oceanEntrance(3),
                        )
                    }
                    item(key = "strand") {
                        StrandPlate(
                            voyage = state.voyage,
                            persian = persian,
                            modifier = Modifier.oceanEntrance(4),
                        )
                    }
                    item(key = "rivers") {
                        RiversPlate(
                            voyage = state.voyage,
                            persian = persian,
                            modifier = Modifier.oceanEntrance(5),
                        )
                    }
                    item(key = "note") {
                        Text(
                            text = stringResource(R.string.stats_scope_note),
                            style = MaterialTheme.typography.labelSmall,
                            color = LocalHawraaTokens.current.textTertiary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = geometry.spacing.sm, start = geometry.spacing.md, end = geometry.spacing.md)
                                .oceanEntrance(6),
                        )
                    }
                }
            }
        }
    }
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

/** The hero: total time as a numeral, the share of the Quran covered, and three quiet facts. */
@Composable
private fun HeroPlate(
    voyage: ReadingVoyage,
    today: LocalDate,
    persian: Boolean,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val geo = geometry.stats
    val hours = voyage.totalSeconds / 3600
    val minutes = (voyage.totalSeconds % 3600) / 60
    val numeral: String
    val unit: String
    val remainder: String?
    when {
        hours > 0 -> {
            numeral = digits(hours, persian)
            unit = stringResource(R.string.stats_unit_hours)
            remainder = if (minutes > 0) {
                stringResource(R.string.stats_hours_remainder, digits(minutes, persian))
            } else {
                null
            }
        }
        voyage.totalSeconds >= 60 -> {
            numeral = digits(voyage.totalSeconds / 60, persian)
            unit = stringResource(R.string.stats_unit_minutes)
            remainder = null
        }
        else -> {
            numeral = digits(voyage.totalSeconds, persian)
            unit = stringResource(R.string.stats_unit_seconds)
            remainder = null
        }
    }
    val best = voyage.bestDay

    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("stats_hero"),
        shape = RoundedCornerShape(geometry.radius.card),
        strong = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(geometry.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(geometry.spacing.lg),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(geometry.spacing.xxs),
                ) {
                    Text(
                        text = stringResource(R.string.stats_sessions_count, digits(voyage.totalSessions, persian)),
                        style = MaterialTheme.typography.labelMedium,
                        color = tokens.textSecondary,
                    )
                    Row {
                        Text(
                            text = numeral,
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
                            text = unit,
                            style = MaterialTheme.typography.titleSmall,
                            color = tokens.textSecondary,
                            modifier = Modifier.alignByBaseline(),
                        )
                    }
                    if (remainder != null) {
                        Text(
                            text = remainder,
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary,
                        )
                    }
                }
                CoverageRing(
                    fraction = voyage.ayahsCoveredShare,
                    centerText = percent(voyage.ayahsCoveredShare, persian),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
            ) {
                FactTile(
                    value = digits(voyage.activeDays, persian),
                    label = stringResource(R.string.stats_active_days),
                    modifier = Modifier.weight(1f),
                )
                FactTile(
                    value = digits(voyage.currentStreak, persian),
                    label = stringResource(R.string.stats_streak),
                    modifier = Modifier.weight(1f),
                    sub = stringResource(R.string.stats_streak_best, digits(voyage.longestStreak, persian)),
                )
                FactTile(
                    value = best?.let { durationLabel(it.seconds, persian) } ?: "—",
                    label = stringResource(R.string.stats_best_day),
                    modifier = Modifier.weight(1f),
                    sub = best?.let { dayLabel(it.day, today) },
                )
            }
        }
    }
}

/**
 * The tide: a scrub-able twelve-week swell. The readout above the chart is the accessible copy
 * of the selected day, so a touch anywhere on the swell is also a number the reader can quote.
 */
@Composable
private fun TidePlate(
    voyage: ReadingVoyage,
    today: LocalDate,
    persian: Boolean,
    modifier: Modifier = Modifier,
) {
    val days = voyage.days
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val glass = LocalGlassColors.current
    val geo = geometry.stats
    var selected by rememberSaveable(days.size) { mutableIntStateOf(days.lastIndex.coerceAtLeast(0)) }
    val index = selected.coerceIn(0, days.lastIndex.coerceAtLeast(0))
    val day = days.getOrNull(index)

    StatsPlate(
        title = stringResource(R.string.stats_tide_title),
        hint = stringResource(R.string.stats_tide_hint),
        tag = "stats_tide",
        modifier = modifier,
    ) {
        if (day != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("stats_tide_readout")
                    .semantics(mergeDescendants = true) {},
                verticalArrangement = Arrangement.spacedBy(geometry.spacing.xxs),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = dayLabel(day.day, today),
                        style = MaterialTheme.typography.labelMedium,
                        color = tokens.textSecondary,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = stringResource(R.string.stats_sessions_count, digits(day.sessions, persian)),
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textTertiary,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
                ) {
                    Text(
                        text = durationLabel(day.seconds, persian),
                        style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = tokens.accent,
                    )
                    if (day.marked) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(geometry.spacing.xxs),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(geo.legendDot)
                                    .background(glass.mark, CircleShape),
                            )
                            Text(
                                text = stringResource(R.string.stats_day_marked),
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.mark,
                            )
                        }
                    }
                }
            }
            TideChart(
                days = days,
                selected = index,
                onSelect = { selected = it },
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.stats_tide_weeks_ago),
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textTertiary,
                )
                Text(
                    text = stringResource(R.string.stats_tide_today),
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textTertiary,
                )
            }
            Text(
                text = stringResource(R.string.stats_tide_tap_hint),
                style = MaterialTheme.typography.labelSmall,
                color = tokens.textTertiary,
            )
        }
    }
}

/** The ring: the whole mushaf as a circle, with coverage totals and the five longest surahs. */
@Composable
private fun RingPlate(
    voyage: ReadingVoyage,
    surahNames: Map<Int, String>,
    persian: Boolean,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val glass = LocalGlassColors.current
    val geo = geometry.stats
    val topSurahs = voyage.surahs.filter { it.seconds > 0 }.sortedByDescending { it.seconds }.take(5)
    val maxSurahSeconds = topSurahs.firstOrNull()?.seconds?.coerceAtLeast(1) ?: 1

    StatsPlate(
        title = stringResource(R.string.stats_ring_title),
        hint = stringResource(R.string.stats_ring_hint),
        tag = "stats_ring",
        modifier = modifier,
    ) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            MushafRing(voyage = voyage)
            Column(
                modifier = Modifier.width(geo.ringCenterWidth),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(geometry.spacing.xxs),
            ) {
                Text(
                    text = percent(voyage.ayahsCoveredShare, persian),
                    style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.accent,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = stringResource(R.string.stats_coverage_of_quran),
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textSecondary,
                    textAlign = TextAlign.Center,
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LegendItem(
                color = tokens.accent,
                label = stringResource(R.string.stats_ring_legend_auto),
            )
            LegendItem(
                color = glass.mark,
                label = stringResource(R.string.stats_ring_legend_manual),
            )
            LegendItem(
                color = tokens.textTertiary,
                label = stringResource(R.string.stats_ring_legend_untouched),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
        ) {
            FactTile(
                value = digits(voyage.surahsTouched, persian),
                label = stringResource(R.string.stats_ring_surahs),
                modifier = Modifier.weight(1f),
                sub = stringResource(R.string.stats_ring_of, digits(114, persian)),
            )
            FactTile(
                value = digits(voyage.juzTouched, persian),
                label = stringResource(R.string.stats_ring_juz),
                modifier = Modifier.weight(1f),
                sub = stringResource(R.string.stats_ring_of, digits(30, persian)),
            )
            FactTile(
                value = digits(voyage.pagesCovered, persian),
                label = stringResource(R.string.stats_ring_pages),
                modifier = Modifier.weight(1f),
                sub = stringResource(R.string.stats_ring_of, digits(ReadingVoyageDefaults.MUSHAF_PAGE_COUNT, persian)),
            )
        }
        if (topSurahs.isNotEmpty()) {
            Text(
                text = stringResource(R.string.stats_ring_top),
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
                                text = durationLabel(surah.seconds, persian),
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = tokens.textSecondary,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(geo.miniBarHeight)
                                .clip(RoundedCornerShape(geometry.radius.pill))
                                .background(tokens.accent.copy(alpha = 0.12f)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth((surah.seconds.toFloat() / maxSurahSeconds).coerceIn(0.04f, 1f))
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

/** The clock rose: which hours the reader recites in, and how the day splits into four quarters. */
@Composable
private fun ClockPlate(
    voyage: ReadingVoyage,
    persian: Boolean,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val geo = geometry.stats
    val peak = voyage.peakHour
    val partLabels = listOf(
        R.string.stats_part_night,
        R.string.stats_part_morning,
        R.string.stats_part_afternoon,
        R.string.stats_part_evening,
    )
    val maxPart = voyage.dayParts.maxOrNull()?.coerceAtLeast(1) ?: 1

    StatsPlate(
        title = stringResource(R.string.stats_clock_title),
        hint = stringResource(R.string.stats_clock_hint),
        tag = "stats_clock",
        modifier = modifier,
    ) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            ClockRose(
                hours = voyage.hours,
                peakHour = peak,
                hourLabels = listOf(0, 6, 12, 18).map { digits(it, persian) },
            )
            Column(
                modifier = Modifier.width(geo.clockCenterWidth),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(geometry.spacing.xxs),
            ) {
                if (peak != null) {
                    Text(
                        text = stringResource(R.string.stats_clock_peak_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textSecondary,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = stringResource(
                            R.string.stats_clock_peak_range,
                            hourText(peak, persian),
                            hourText((peak + 1) % 24, persian),
                        ),
                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = tokens.accent,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                    Text(
                        text = stringResource(
                            R.string.stats_clock_peak_share,
                            percent(voyage.peakHourShare, persian),
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textTertiary,
                        textAlign = TextAlign.Center,
                    )
                } else {
                    Text(
                        text = "—",
                        style = MaterialTheme.typography.titleSmall,
                        color = tokens.textTertiary,
                    )
                }
            }
        }
        if (voyage.dayParts.size == 4) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(geometry.spacing.xs),
            ) {
                voyage.dayParts.forEachIndexed { index, seconds ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
                    ) {
                        Text(
                            text = stringResource(partLabels[index]),
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textSecondary,
                            maxLines = 1,
                            modifier = Modifier.weight(0.28f),
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(geo.miniBarHeight)
                                .clip(RoundedCornerShape(geometry.radius.pill))
                                .background(tokens.accent.copy(alpha = 0.12f)),
                        ) {
                            if (seconds > 0) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth((seconds.toFloat() / maxPart).coerceIn(0.04f, 1f))
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(geometry.radius.pill))
                                        .background(tokens.accent.copy(alpha = 0.88f)),
                                )
                            }
                        }
                        Text(
                            text = durationLabel(seconds, persian),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = tokens.textTertiary,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            modifier = Modifier.weight(0.34f),
                        )
                    }
                }
            }
        }
    }
}

/** The strand: one pearl per sitting, sized by its length, gold when the reader sealed it. */
@Composable
private fun StrandPlate(
    voyage: ReadingVoyage,
    persian: Boolean,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val geo = geometry.stats

    StatsPlate(
        title = stringResource(R.string.stats_strand_title),
        hint = stringResource(R.string.stats_strand_hint),
        tag = "stats_strand",
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(geo.strandHeight),
        ) {
            PearlStrand(beads = voyage.beads)
        }
        Text(
            text = stringResource(R.string.stats_strand_legend),
            style = MaterialTheme.typography.labelSmall,
            color = tokens.textTertiary,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
        ) {
            FactTile(
                value = durationLabel(voyage.longestSessionSec, persian),
                label = stringResource(R.string.stats_strand_longest),
                modifier = Modifier.weight(1f),
            )
            FactTile(
                value = durationLabel(voyage.medianSessionSec, persian),
                label = stringResource(R.string.stats_strand_typical),
                modifier = Modifier.weight(1f),
            )
            FactTile(
                value = digits(voyage.totalAyahs, persian),
                label = stringResource(R.string.stats_strand_ayahs),
                modifier = Modifier.weight(1f),
            )
        }
        Text(
            text = stringResource(R.string.stats_strand_focus, percent(voyage.uninterruptedShare, persian)),
            style = MaterialTheme.typography.bodySmall,
            color = tokens.textSecondary,
        )
        if (voyage.beads.size < voyage.beadsTotal) {
            Text(
                text = stringResource(R.string.stats_strand_recent, digits(voyage.beads.size, persian)),
                style = MaterialTheme.typography.labelSmall,
                color = tokens.textTertiary,
            )
        }
    }
}

/** The rivers: each pattern as a current whose thickness is its share of the reader's time. */
@Composable
private fun RiversPlate(
    voyage: ReadingVoyage,
    persian: Boolean,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val geo = geometry.stats
    val otherLabel = stringResource(R.string.stats_rivers_other)
    val patterns = voyage.patterns
    val totalPatternSeconds = patterns.sumOf { it.seconds }.coerceAtLeast(1)
    val top = patterns.take(RIVER_BANDS)
    val rest = patterns.drop(RIVER_BANDS)
    val entries = buildList {
        top.forEach { pattern ->
            add(
                RiverEntry(
                    key = pattern.key,
                    name = pattern.name,
                    seconds = pattern.seconds,
                    ramp = AuroraRamps[paletteIndexFor(pattern.key)],
                ),
            )
        }
        if (rest.isNotEmpty()) {
            add(
                RiverEntry(
                    key = "other",
                    name = otherLabel,
                    seconds = rest.sumOf { it.seconds },
                    ramp = AuroraRamps[paletteIndexFor("other")],
                ),
            )
        }
    }

    StatsPlate(
        title = stringResource(R.string.stats_rivers_title),
        hint = stringResource(R.string.stats_rivers_hint),
        tag = "stats_rivers",
        modifier = modifier,
    ) {
        if (entries.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(geo.riverHeight),
            ) {
                RiverBands(
                    bands = entries.map { entry ->
                        RiverBand(
                            key = entry.key,
                            weight = entry.seconds.toFloat(),
                            start = entry.ramp.second,
                            end = entry.ramp.third,
                        )
                    },
                )
            }
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(geometry.spacing.xs),
            ) {
                entries.forEach { entry ->
                    val share = entry.seconds.toFloat() / totalPatternSeconds
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(geometry.spacing.xs),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(geo.legendDot)
                                .clip(CircleShape)
                                .background(entry.ramp.third),
                        )
                        Text(
                            text = entry.name,
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "${percent(share, persian)} · ${durationLabel(entry.seconds, persian)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = tokens.textSecondary,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
        ) {
            FactTile(
                value = voyage.reciters.firstOrNull()?.name ?: "—",
                label = stringResource(R.string.stats_sound_reciter),
                modifier = Modifier.weight(1f),
            )
            FactTile(
                value = if (voyage.averageSpeed > 0f) speedLabel(voyage.averageSpeed, persian) else "—",
                label = stringResource(R.string.stats_sound_speed),
                modifier = Modifier.weight(1f),
            )
            FactTile(
                value = percent(voyage.ambientShare, persian),
                label = stringResource(R.string.stats_sound_ambience),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

private const val RIVER_BANDS = 5

private data class RiverEntry(
    val key: String,
    val name: String,
    val seconds: Int,
    val ramp: Triple<Color, Color, Color>,
)

@Composable
private fun LegendItem(
    color: Color,
    label: String,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(geometry.spacing.xxs),
    ) {
        Box(
            modifier = Modifier
                .size(geometry.stats.legendDot)
                .clip(CircleShape)
                .background(color),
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
private fun EmptyStats(modifier: Modifier = Modifier) {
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
                .testTag("stats_empty"),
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
                    text = stringResource(R.string.stats_empty_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.text,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(geometry.spacing.sm))
                Text(
                    text = stringResource(R.string.stats_empty_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.textSecondary,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** The app language, not the device one: a reader on an English phone with a Persian app sees Persian dates. */
@Composable
private fun dayLabel(day: LocalDate, today: LocalDate): String {
    val locale = LocalConfiguration.current.appLocale()
    return when (day) {
        today -> stringResource(R.string.history_today)
        today.minusDays(1) -> stringResource(R.string.history_yesterday)
        else -> DateFormat.getDateInstance(DateFormat.MEDIUM, locale).format(
            Date(day.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()),
        )
    }
}

/** "21:00" in the reader's digits. */
private fun hourText(hour: Int, persian: Boolean): String {
    val raw = String.format(Locale.US, "%02d:00", hour)
    return if (persian) raw.toPersianDigits() else raw
}

/** A whole-number percentage in the reader's digits; Persian uses its own percent sign. */
private fun percent(fraction: Float, persian: Boolean): String {
    val value = (fraction * 100f).roundToInt().coerceIn(0, 100)
    return if (persian) "${value.toPersianDigits()}\u066A" else "$value%"
}
