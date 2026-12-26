package ir.hawraa.quran.ui.screens.history

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.hawraa.quran.R
import ir.hawraa.quran.domain.quran.toPersianDigits
import ir.hawraa.quran.ui.appLocale
import ir.hawraa.quran.ui.components.BubbleButton
import ir.hawraa.quran.ui.components.GlassHeader
import ir.hawraa.quran.ui.components.GlassSurface
import ir.hawraa.quran.ui.components.ICON_GLYPHS
import ir.hawraa.quran.ui.components.HairlineWave
import ir.hawraa.quran.ui.components.LocalShellInsets
import ir.hawraa.quran.ui.components.ScreenFrame
import ir.hawraa.quran.ui.components.rememberWavePhase
import ir.hawraa.quran.ui.theme.Estedad
import ir.hawraa.quran.ui.theme.LocalGlassColors
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalHawraaTokens
import ir.hawraa.quran.ui.theme.OceanCascade
import ir.hawraa.quran.ui.theme.oceanEntrance
import java.text.DateFormat
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date

@Composable
fun HistoryScreen(
    onOpenReader: (page: Int, surah: Int, ayah: Int, presetClientId: String?) -> Unit =
        { _, _, _, _ -> },
    onUser: () -> Unit = {},
    onOpenStats: () -> Unit = {},
    onOpenPresetStats: (presetClientId: String?) -> Unit = {},
    viewModel: HistoryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    HistoryContent(
        state = state,
        onSelect = viewModel::select,
        onOpenRow = viewModel::openDetail,
        onUser = onUser,
        onOpenStats = onOpenStats,
    )

    state.detail?.let { row ->
        HistoryDetailSheet(
            row = row,
            onDismiss = viewModel::dismissDetail,
            onResume = { fromStart -> viewModel.resume(row, fromStart, onOpenReader) },
            onDelete = { viewModel.delete(row) },
            onOpenPresetStats = { presetClientId ->
                // Close the record before leaving for the preset's statistics page, so coming
                // back lands on the list rather than on a stale sheet.
                viewModel.dismissDetail()
                onOpenPresetStats(presetClientId)
            },
        )
    }
}

/** Stateless body, so the layout can be screenshot-tested without Hilt or a database. */
@Composable
internal fun HistoryContent(
    state: HistoryUiState,
    onSelect: (String) -> Unit = {},
    onOpenRow: (HistoryRow) -> Unit = {},
    onUser: () -> Unit = {},
    onOpenStats: () -> Unit = {},
) {
    val geometry = LocalHawraaGeometry.current
    val shellInsets = LocalShellInsets.current
    val persian = LocalConfiguration.current.appLocale().language == "fa"

    ScreenFrame(
        header = { headerModifier ->
            GlassHeader(
                modifier = headerModifier,
                title = stringResource(R.string.history_title),
                overline = stringResource(R.string.history_overline),
                userTitle = true,
                actions = {
                    BubbleButton(
                        icon = ICON_GLYPHS.getValue("insights"),
                        contentDescription = stringResource(R.string.history_stats_open),
                        onClick = onOpenStats,
                    )
                    BubbleButton(
                        icon = ICON_GLYPHS.getValue("person"),
                        contentDescription = stringResource(R.string.home_user),
                        onClick = onUser,
                    )
                },
            )
        },
    ) { topInset ->
        when {
            state.isLoading -> Unit

            state.isEmpty && state.isSyncing -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = topInset, bottom = shellInsets.bottom),
                contentAlignment = Alignment.Center,
            ) {
                SyncWaveIndicator(
                    modifier = Modifier.padding(horizontal = geometry.spacing.xl),
                )
            }

            state.isEmpty -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = topInset, bottom = shellInsets.bottom),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.history_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = LocalHawraaTokens.current.textSecondary,
                )
            }

            else -> OceanCascade {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = geometry.spacing.lg,
                        end = geometry.spacing.lg,
                        top = topInset,
                        bottom = shellInsets.bottom,
                    ),
                    verticalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
                ) {
                    if (state.isSyncing) {
                        item(key = "syncing") {
                            SyncWaveIndicator(modifier = Modifier.oceanEntrance(0))
                        }
                    }
                    item(key = "summary") {
                        SummaryCard(
                            totalSeconds = state.totalSeconds,
                            pages = state.pagesTouched,
                            streak = state.streakDays,
                            persian = persian,
                            onClick = onOpenStats,
                            modifier = Modifier.oceanEntrance(0),
                        )
                    }
                    // The pattern rail (D116): one segment per pattern that has history. It is a
                    // choice, not a filter chip, so it uses the accent fill for the active one.
                    item(key = "segments") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(vertical = geometry.spacing.xs)
                                .testTag("history_segments"),
                            horizontalArrangement = Arrangement.spacedBy(geometry.spacing.xs),
                        ) {
                            state.segments.forEach { segment ->
                                SegmentPill(
                                    segment = segment,
                                    selected = segment.key == state.selected,
                                    persian = persian,
                                    onClick = { onSelect(segment.key) },
                                )
                            }
                        }
                    }
                    state.days.forEachIndexed { dayIndex, day ->
                        item(key = "day-${day.day}") {
                            DayHeader(
                                day = day,
                                persian = persian,
                                modifier = Modifier.oceanEntrance(dayIndex * 8 + 1),
                            )
                        }
                        itemsIndexed(day.rows, key = { _, row -> row.key }) { rowIndex, row ->
                            HistoryRowCard(
                                row = row,
                                persian = persian,
                                onClick = { onOpenRow(row) },
                                modifier = Modifier.oceanEntrance(dayIndex * 8 + rowIndex + 2),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * One segment: the pattern's mode mark, then its name (or «همه»).
 *
 * Selected is a filled accent, exactly like `GlassSegments`; unselected is the glass fill. A
 * preset segment carries the same mark the reader saw when they chose the pattern, so the rail is
 * readable without reading.
 */
@Composable
private fun SegmentPill(
    segment: HistorySegment,
    selected: Boolean,
    persian: Boolean,
    onClick: () -> Unit,
) {
    val glass = LocalGlassColors.current
    val geometry = LocalHawraaGeometry.current
    val shape = RoundedCornerShape(geometry.radius.pill)
    val content = if (selected) glass.onAccent else glass.textSecondary

    Row(
        modifier = Modifier
            .height(geometry.controls.sm)
            .clip(shape)
            .background(if (selected) glass.accent else glass.glassFill)
            .border(geometry.glass.borderWidth, if (selected) glass.accent else glass.glassBorder, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = geometry.spacing.md)
            .testTag("history_segment_${segment.key}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(geometry.spacing.xs),
    ) {
        segment.mode?.let { mode ->
            Icon(
                imageVector = ICON_GLYPHS.getValue(if (mode.isManual) "recite" else "presetAuto"),
                contentDescription = null,
                tint = if (selected) glass.onAccent else glass.accent,
                modifier = Modifier.size(geometry.icons.xs),
            )
        }
        Text(
            text = segment.label ?: stringResource(R.string.history_segment_all),
            style = MaterialTheme.typography.labelMedium.copy(fontFamily = Estedad),
            color = content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = if (persian) segment.count.toString().toPersianDigits() else segment.count.toString(),
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = if (selected) glass.onAccent.copy(alpha = 0.75f) else glass.textTertiary,
        )
    }
}

/** The three numbers the reader actually cares about, above the list; tapping opens the Voyage. */
@Composable
private fun SummaryCard(
    totalSeconds: Int,
    pages: Int,
    streak: Int,
    persian: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("history_summary_open"),
        shape = RoundedCornerShape(geometry.radius.card),
        strong = true,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = geometry.spacing.sm,
                    vertical = geometry.spacing.lg,
                ),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            Stat(
                value = durationLabel(totalSeconds, persian),
                label = stringResource(R.string.history_total_time),
                accent = tokens.accent,
            )
            Stat(
                value = digits(pages, persian),
                label = stringResource(R.string.history_pages),
                accent = tokens.accent,
            )
            Stat(
                value = digits(streak, persian),
                label = stringResource(R.string.history_streak),
                accent = tokens.accent,
            )
        }
    }
}

@Composable
private fun Stat(value: String, label: String, accent: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = accent,
        )
        Spacer(Modifier.height(LocalHawraaGeometry.current.spacing.xxs))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = LocalHawraaTokens.current.textSecondary,
        )
    }
}

@Composable
private fun DayHeader(day: HistoryDay, persian: Boolean, modifier: Modifier = Modifier) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val today = LocalDate.now()
    // The app language, not the device one: a reader on an English phone with the app in
    // Persian should still see Persian dates.
    val locale = LocalConfiguration.current.appLocale()
    val label = when (day.day) {
        today -> stringResource(R.string.history_today)
        today.minusDays(1) -> stringResource(R.string.history_yesterday)
        else -> DateFormat.getDateInstance(DateFormat.MEDIUM, locale).format(
            Date(day.day.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()),
        )
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = geometry.spacing.md, bottom = geometry.spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = tokens.text,
        )
        Spacer(Modifier.width(geometry.spacing.sm))
        Text(
            text = durationLabel(day.durationSec, persian),
            style = MaterialTheme.typography.labelMedium,
            color = tokens.textSecondary,
        )
    }
}

/**
 * One history row: the pattern's mark, what was read, and where it ended.
 *
 * The leading rule carries the outcome — accent for a mark or a finished run, muted for a session
 * that simply stopped — and the trailing line says it in words, because a colour alone is not a
 * status a reader can quote.
 */
@Composable
private fun HistoryRowCard(
    row: HistoryRow,
    persian: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val surahName = if (persian) row.surahNameFa else row.surahNameEn
    val title = row.presetName ?: surahName
    val span = if (persian) row.ayahSpan.toPersianDigits() else row.ayahSpan

    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("history_row_${row.key}"),
        shape = RoundedCornerShape(geometry.radius.md),
        rimLight = false,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(geometry.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Leading rule: accent when the session reached a declared end, muted when it stopped.
            Box(
                modifier = Modifier
                    .width(geometry.glass.rimHeight)
                    .height(geometry.controls.sm)
                    .background(
                        color = if (row.completed) tokens.accent else tokens.glassBorder,
                        shape = RoundedCornerShape(geometry.glass.rimHeight),
                    ),
            )
            Spacer(Modifier.width(geometry.spacing.md))

            Icon(
                imageVector = ICON_GLYPHS.getValue(if (row.mode.isManual) "recite" else "presetAuto"),
                contentDescription = null,
                tint = if (row.completed) tokens.accent else tokens.textTertiary,
                modifier = Modifier.size(geometry.icons.sm),
            )
            Spacer(Modifier.width(geometry.spacing.sm))

            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(geometry.spacing.xxs))
                Text(
                    text = "$surahName · ${stringResource(R.string.history_ayah_span, span)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = durationLabel(row.durationSec, persian),
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    color = tokens.text,
                )
                Spacer(Modifier.height(geometry.spacing.xxs))
                Text(
                    text = stringResource(
                        when {
                            row.marked -> R.string.history_status_marked
                            row.completed -> R.string.history_status_completed
                            else -> R.string.history_status_partial
                        },
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (row.completed) tokens.accent else tokens.textTertiary,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * The quiet "checking the server" strip: a glass pill with an accent hairline wave drifting
 * across it beside the label. Motion-gated by [rememberWavePhase], so reduced motion leaves a
 * resting crest; it is not a progress bar because sync has no measurable percentage.
 */
@Composable
private fun SyncWaveIndicator(modifier: Modifier = Modifier) {
    val geometry = LocalHawraaGeometry.current
    val glass = LocalGlassColors.current
    val phase = rememberWavePhase()
    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("history_syncing"),
        shape = RoundedCornerShape(geometry.radius.pill),
        rimLight = false,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = geometry.spacing.md, vertical = geometry.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
        ) {
            HairlineWave(
                modifier = Modifier.weight(1f),
                color = glass.accent.copy(alpha = 0.75f),
                phase = phase,
            )
            Text(
                text = stringResource(R.string.history_syncing),
                style = MaterialTheme.typography.labelMedium,
                color = glass.textSecondary,
                maxLines = 1,
            )
        }
    }
}
