package ir.hawraa.quran.ui.screens.history

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import ir.hawraa.quran.R
import ir.hawraa.quran.domain.audio.PlaybackConditions
import ir.hawraa.quran.domain.audio.describeGainDb
import ir.hawraa.quran.domain.audio.findTone
import ir.hawraa.quran.domain.quran.toPersianDigits
import ir.hawraa.quran.ui.appLocale
import ir.hawraa.quran.ui.components.BubbleButton
import ir.hawraa.quran.ui.components.GlassSheet
import ir.hawraa.quran.ui.components.ICON_GLYPHS
import ir.hawraa.quran.ui.components.PrimaryButton
import ir.hawraa.quran.ui.components.StatsPill
import ir.hawraa.quran.ui.theme.LocalGlassColors
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalHawraaTokens
import java.util.Locale

/**
 * The record of one sitting, opened from a History row **or from a preset card on Home**.
 *
 * It is a *record*, not a paragraph: icon-labelled [Fact] rows for the pattern, its mode, the
 * start and end page, the listened time, the speed, the reciter, the ambient bed, the volume,
 * the enhancer curve and the status, then one accent **resume** action, a delete bubble and a
 * quiet «از ابتدا» text action. Every value is the **snapshot** the row was heard with (D115) —
 * renaming a preset or changing the ambient bed never rewrites the past. Every record also
 * carries a soft-accent [StatsPill] above the actions: the way into that preset's statistics page
 * (DESIGN.md §10.6.1). Manual records are included — their preset has no coverage ledger, so the
 * page is built from the preset's recorded sittings; a record whose preset was deleted while the
 * session was open (no client id) opens the all-presets page rather than a dead end.
 *
 * Round 26: the facts scroll between the header and a **fixed** action footer. On a small screen
 * the record is taller than the sheet, and the resume action must stay reachable without hunting
 * for it at the end of the scroll.
 *
 * Shared on purpose: two screens open this sheet, and a resume that restored the sound in one and
 * not the other would be the same defect reported twice.
 */
@Composable
internal fun HistoryDetailSheet(
    row: HistoryRow,
    onDismiss: () -> Unit,
    onResume: (fromStart: Boolean) -> Unit,
    onDelete: () -> Unit,
    onOpenPresetStats: (presetClientId: String?) -> Unit = {},
) {
    val persian = LocalConfiguration.current.appLocale().language == "fa"
    val surahName = if (persian) row.surahNameFa else row.surahNameEn
    val span = if (persian) row.ayahSpan.toPersianDigits() else row.ayahSpan
    val title = row.presetName ?: surahName
    val geometry = LocalHawraaGeometry.current

    GlassSheet(
        onDismiss = onDismiss,
        title = title,
        subtitle = "$surahName · ${stringResource(R.string.history_ayah_span, span)}",
        icon = "history",
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                // `fill = false`: a short record keeps its natural height; a tall one is capped
                // at the sheet's remaining space so the footer stays pinned on screen.
                .weight(1f, fill = false),
        ) {
            Column(
                // The scrolling record body: the facts only, without the sheet's own header or
                // the pinned actions. Tagged so a plate can start at the record instead of
                // guessing a pixel offset into the header.
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .testTag("history_detail_body"),
                verticalArrangement = Arrangement.spacedBy(geometry.spacing.md),
            ) {
                Fact("presetAuto", stringResource(R.string.history_detail_pattern), row.presetName ?: title)
                Fact(
                    if (row.mode.isManual) "recite" else "presetAuto",
                    stringResource(R.string.history_detail_mode),
                    stringResource(
                        if (row.mode.isManual) R.string.preset_mode_manual else R.string.preset_mode_auto,
                    ),
                )
                row.fromPage?.let { from ->
                    Fact(
                        "book",
                        stringResource(R.string.history_detail_from_page),
                        digits(from, persian),
                        modifier = Modifier.testTag("history_detail_from_page"),
                    )
                }
                row.toPage?.let { to ->
                    Fact(
                        "book",
                        stringResource(R.string.history_detail_to_page),
                        digits(to, persian),
                        modifier = Modifier.testTag("history_detail_to_page"),
                    )
                }
                Fact("time", stringResource(R.string.history_detail_listened), durationLabel(row.durationSec, persian))
                Fact("speed", stringResource(R.string.history_detail_speed), speedLabel(row.speed, persian))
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
            }

            // The action footer: pinned below the scroll, never scrolled out of reach.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = geometry.spacing.md)
                    .testTag("history_detail_footer"),
                verticalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
            ) {
                // The door to this preset's statistics (DESIGN.md §10.6.1). Every record has
                // it: a manual preset's page is built from its sittings, and a record whose
                // preset was deleted while the session was open (a null id) opens the all-presets
                // page, so the pill is never a dead end and never missing.
                StatsPill(
                    label = stringResource(R.string.history_detail_stats),
                    onClick = { onOpenPresetStats(row.sitting.presetClientId?.takeIf { it.isNotBlank() }) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("history_detail_stats"),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
                ) {
                    Box(Modifier.weight(1f)) {
                        PrimaryButton(
                            label = stringResource(R.string.history_resume),
                            onClick = { onResume(false) },
                        )
                    }
                    BubbleButton(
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
                        .clip(RoundedCornerShape(geometry.radius.pill))
                        .clickable { onResume(true) }
                        .padding(
                            horizontal = geometry.spacing.sm,
                            vertical = geometry.spacing.xs,
                        ),
                )
            }
        }
    }
}

/** A labelled fact with a leading mark, so the sheet reads as a record rather than a paragraph. */
@Composable
private fun Fact(icon: String, label: String, value: String, modifier: Modifier = Modifier) {
    val tokens = LocalHawraaTokens.current
    val geometry = LocalHawraaGeometry.current
    Row(
        modifier = modifier.fillMaxWidth(),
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
            textAlign = TextAlign.End,
        )
    }
}

/** "1.25×" in the reader's digits. Shared with the Voyage page's speed tile. */
@Composable
internal fun speedLabel(speed: Float, persian: Boolean): String {
    val raw = if (speed == speed.toInt().toFloat()) {
        "${speed.toInt()}\u00d7"
    } else {
        String.format(Locale.US, "%.2f\u00d7", speed).trimEnd('0').trimEnd('.')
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
        if (conditions.enhancerBassDb != 0.0) {
            add("${stringResource(R.string.history_enhancer_bass)} ${describeGainDb(conditions.enhancerBassDb)}")
        }
        if (conditions.enhancerTrebleDb != 0.0) {
            add("${stringResource(R.string.history_enhancer_treble)} ${describeGainDb(conditions.enhancerTrebleDb)}")
        }
    }
    val text = parts.joinToString(" · ")
    return if (persian) text.toPersianDigits() else text
}

/** "45 s" / "12 min" / "1 h 20 min", in the reader's own digits. */
@Composable
internal fun durationLabel(totalSeconds: Int, persian: Boolean): String {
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
internal fun digits(value: Int, persian: Boolean): String =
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
