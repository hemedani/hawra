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
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.hawraa.quran.R
import ir.hawraa.quran.domain.audio.PlaybackConditions
import ir.hawraa.quran.domain.audio.describeGainDb
import ir.hawraa.quran.domain.audio.findTone
import ir.hawraa.quran.domain.preset.PresetMode
import ir.hawraa.quran.domain.quran.toPersianDigits
import ir.hawraa.quran.ui.appLocale
import ir.hawraa.quran.ui.components.GlassHeader
import ir.hawraa.quran.ui.components.GlassSurface
import ir.hawraa.quran.ui.components.ICON_GLYPHS
import ir.hawraa.quran.ui.components.LocalShellInsets
import ir.hawraa.quran.ui.components.ScreenFrame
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
    viewModel: HistoryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    HistoryContent(
        state = state,
        onSelect = viewModel::select,
        onOpenRow = viewModel::openDetail,
    )

    state.detail?.let { row ->
        HistoryDetailSheet(
            row = row,
            onDismiss = viewModel::dismissDetail,
            onResume = { fromStart -> viewModel.resume(row, fromStart, onOpenReader) },
            onDelete = { viewModel.delete(row) },
        )
    }
}

/** Stateless body, so the layout can be screenshot-tested without Hilt or a database. */
@Composable
internal fun HistoryContent(
    state: HistoryUiState,
    onSelect: (String) -> Unit = {},
    onOpenRow: (HistoryRow) -> Unit = {},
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
            )
        },
    ) { topInset ->
        when {
            state.isLoading -> Unit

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
                    item(key = "summary") {
                        SummaryCard(
                            totalSeconds = state.totalSeconds,
                            pages = state.pagesTouched,
                            streak = state.streakDays,
                            persian = persian,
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

/** The three numbers the reader actually cares about, above the list. */
@Composable
private fun SummaryCard(
    totalSeconds: Int,
    pages: Int,
    streak: Int,
    persian: Boolean,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    GlassSurface(
        modifier = modifier.fillMaxWidth(),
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
 * The detail sheet: what this session was, in what sound, and the two ways to continue it.
 *
 * The facts are grouped in one list with leading marks (a Pejvak borrow): a reader scanning for
 * "what volume was this at" finds a labelled line rather than a paragraph. The pattern, its mode,
 * the ambient bed, the volume and the enhancer are all here because a resume that restores only the
 * verse is a different session.
 */
@Composable
private fun HistoryDetailSheet(
    row: HistoryRow,
    onDismiss: () -> Unit,
    onResume: (fromStart: Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    val persian = LocalConfiguration.current.appLocale().language == "fa"
    val surahName = if (persian) row.surahNameFa else row.surahNameEn
    val span = if (persian) row.ayahSpan.toPersianDigits() else row.ayahSpan
    val title = row.presetName ?: surahName

    ir.hawraa.quran.ui.components.GlassSheet(
        onDismiss = onDismiss,
        title = title,
        subtitle = "$surahName · ${stringResource(R.string.history_ayah_span, span)}",
        icon = "history",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(LocalHawraaGeometry.current.spacing.md)) {
            Fact("presetAuto", stringResource(R.string.history_detail_pattern), row.presetName ?: title)
            Fact(
                if (row.mode.isManual) "recite" else "presetAuto",
                stringResource(R.string.history_detail_mode),
                stringResource(if (row.mode.isManual) R.string.preset_mode_manual else R.string.preset_mode_auto),
            )
            Fact("time", stringResource(R.string.history_detail_listened), durationLabel(row.durationSec, persian))
            Fact(
                "speed",
                stringResource(R.string.history_detail_speed),
                speedLabel(row.speed, persian),
            )
            row.reciterName?.takeIf { it.isNotBlank() }?.let {
                Fact("person", stringResource(R.string.history_detail_reciter), it)
            }
            row.conditions?.let { conditions ->
                Fact("music", stringResource(R.string.history_detail_ambience), ambienceLabel(conditions, persian))
                Fact(
                    "volume",
                    stringResource(R.string.history_detail_volume),
                    if (persian) "${conditions.volume.toPersianDigits()}٪" else "${conditions.volume}%",
                )
                Fact("enhancer", stringResource(R.string.history_detail_enhancer), enhancerLabel(conditions, persian))
            }
            Fact(
                "check",
                stringResource(R.string.history_detail_status),
                stringResource(
                    when {
                        row.marked -> R.string.history_status_marked
                        row.completed -> R.string.history_status_completed
                        else -> R.string.history_status_partial
                    },
                ),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(LocalHawraaGeometry.current.spacing.sm),
            ) {
                Box(Modifier.weight(1f)) {
                    ir.hawraa.quran.ui.components.PrimaryButton(
                        label = stringResource(R.string.history_resume),
                        onClick = { onResume(false) },
                    )
                }
                ir.hawraa.quran.ui.components.BubbleButton(
                    icon = ICON_GLYPHS.getValue("delete"),
                    contentDescription = stringResource(R.string.history_delete),
                    onClick = onDelete,
                )
            }
            Text(
                text = stringResource(R.string.history_replay),
                style = MaterialTheme.typography.labelMedium,
                color = LocalGlassColors.current.accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(LocalHawraaGeometry.current.radius.pill))
                    .clickable { onResume(true) }
                    .padding(
                        horizontal = LocalHawraaGeometry.current.spacing.sm,
                        vertical = LocalHawraaGeometry.current.spacing.xs,
                    ),
            )
        }
    }
}

/** A labelled fact with a leading mark, so the sheet reads as a record rather than a paragraph. */
@Composable
private fun Fact(icon: String, label: String, value: String) {
    val tokens = LocalHawraaTokens.current
    val geometry = LocalHawraaGeometry.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(geometry.spacing.md),
    ) {
        Box(
            modifier = Modifier
                .size(geometry.tiles.sm)
                .clip(RoundedCornerShape(geometry.radius.pill))
                .background(tokens.glassFill),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = ICON_GLYPHS.getValue(icon),
                contentDescription = null,
                tint = tokens.textSecondary,
                modifier = Modifier.size(geometry.icons.xs),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.text,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1.4f),
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
        )
    }
}

/** "1.25×" in the reader's digits. */
@Composable
private fun speedLabel(speed: Float, persian: Boolean): String {
    val raw = if (speed == speed.toInt().toFloat()) {
        "${speed.toInt()}\u00d7"
    } else {
        String.format(java.util.Locale.US, "%.2f\u00d7", speed).trimEnd('0').trimEnd('.')
    }
    return if (persian) raw.toPersianDigits() else raw
}

/** The bed's name and level, or «خاموش» — a level without a bed is silence, not ambience. */
@Composable
private fun ambienceLabel(conditions: PlaybackConditions, persian: Boolean): String {
    if (!conditions.ambientActive) return stringResource(R.string.history_ambience_off)
    val tone = findTone(conditions.ambientTone)?.id ?: PlaybackConditions.NO_TONE
    val name = TONE_LABELS[tone]?.let { stringResource(it) } ?: tone
    val level = if (persian) conditions.ambientLevel.toPersianDigits() else conditions.ambientLevel.toString()
    return "$name · $level"
}

/** The curve in the reader's words: a boost and two shelves, skipping the bands left at zero. */
@Composable
private fun enhancerLabel(conditions: PlaybackConditions, persian: Boolean): String {
    if (!conditions.enhancerActive) return stringResource(R.string.history_enhancer_off)
    val parts = buildList {
        if (conditions.enhancerBoostDb != 0.0) add(describeGainDb(conditions.enhancerBoostDb))
        if (conditions.enhancerBassDb != 0.0) add("${stringResource(R.string.history_enhancer_bass)} ${describeGainDb(conditions.enhancerBassDb)}")
        if (conditions.enhancerTrebleDb != 0.0) add("${stringResource(R.string.history_enhancer_treble)} ${describeGainDb(conditions.enhancerTrebleDb)}")
    }
    val text = parts.joinToString(" · ")
    return if (persian) text.toPersianDigits() else text
}

/** "45 s" / "12 min" / "1 h 20 min", in the reader's own digits. */
@Composable
private fun durationLabel(totalSeconds: Int, persian: Boolean): String {
    val minutes = totalSeconds / 60
    val hours = minutes / 60
    return when {
        totalSeconds < 60 -> stringResource(
            R.string.history_duration_seconds,
            digits(totalSeconds, persian),
        )
        hours < 1 -> stringResource(
            R.string.history_duration_minutes,
            digits(minutes, persian),
        )
        else -> stringResource(
            R.string.history_duration_hours,
            digits(hours, persian),
            digits(minutes % 60, persian),
        )
    }
}

/**
 * A number in the language's own digits.
 *
 * The Persian UI writes ۱۲ and the English one 12: mixing them (a Persian ۴ beside the word "min")
 * is the giveaway of a string table that was only ever checked in one language.
 */
private fun digits(value: Int, persian: Boolean): String =
    if (persian) value.toPersianDigits() else value.toString()

/** The bed ids the catalogue ships, so a stored snapshot can be named in either language. */
private val TONE_LABELS: Map<String, Int> = mapOf(
    "room" to R.string.tone_room,
    "rain" to R.string.tone_rain,
    "forest" to R.string.tone_forest,
    "river" to R.string.tone_river,
    "wind" to R.string.tone_wind,
    "ocean" to R.string.tone_ocean,
    "birds" to R.string.tone_birds,
)
