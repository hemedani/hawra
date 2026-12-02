package ir.hawraa.quran.ui.screens.reader

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.hawraa.quran.R
import ir.hawraa.quran.core.HapticIntent
import ir.hawraa.quran.core.rememberHaptics
import ir.hawraa.quran.domain.quran.toPersianDigits
import ir.hawraa.quran.ui.components.GlassSheet
import ir.hawraa.quran.ui.quran.diamond
import ir.hawraa.quran.ui.quran.hairline
import ir.hawraa.quran.ui.theme.Estedad
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalHawraaTokens
import kotlin.math.max
import kotlin.math.min

/**
 * The quick-move sheet: **the atlas of the mushaf** (`docs/DESIGN.md` §10.9, round 5 D54).
 *
 * ## The idea
 *
 * Surah, juz, hizb, page and ayah are not five destinations to choose between — they are five
 * scales of *one* position. Every other "go to" in this genre asks the reader to pick a category
 * first (a tab, a dropdown, a segmented control) and then hunt inside it, which means translating
 * "I want al-Kahf 10" into "I want a surah, therefore I tap the surah tab". The atlas removes that
 * step: there is **one thumb on one map of the book**, the map is divided three ways at once, and
 * the four coordinates underneath always agree because they are read off the same place.
 *
 * ## Why it needs no explaining
 *
 * - The map is the book: the top band is the surahs, in order, at their true lengths. Al-Baqarah
 *   is visibly the long one. Nothing has to be labelled for that to be true.
 * - One needle, and it moves when you touch the map. There is nothing else to touch.
 * - The ayah ribbon is the *same* gesture, one level finer, and it only appears where it means
 *   something: inside the surah you have chosen.
 * - The button names the page it will open. There is no "apply".
 *
 * ## Motion
 *
 * Nothing animates: this is a map, and a map that slides under the finger is harder to read than
 * one that stays put. The feedback is the needle, the four readouts, and a haptic tick when the
 * needle crosses into another surah.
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
) {
    // Two pieces of state, not five: the page is where the map's needle sits, the ayah is the
    // finer choice inside the surah that page belongs to. Everything else is read off them.
    var page by remember(atlas) { mutableIntStateOf(atlas.pageIndexOf(surah, ayah)) }
    var chosenAyah by remember(atlas) { mutableIntStateOf(ayah) }

    val stop = atlas.stop(page)
    val span = atlas.surah(stop.surah)
    val ayahCount = span?.ayahCount ?: 1
    val shownAyah = chosenAyah.coerceIn(1, ayahCount)
    val digits: (Int) -> String = { if (persian) it.toPersianDigits() else it.toString() }

    GlassSheet(
        onDismiss = onDismiss,
        title = stringResource(R.string.reader_move_title),
        subtitle = stringResource(
            R.string.reader_move_subtitle,
            span?.name(persian).orEmpty(),
            digits(shownAyah),
        ),
        icon = "quickMove",
    ) {
        QuickMoveBody(
            atlas = atlas,
            page = page,
            ayah = shownAyah,
            persian = persian,
            onPage = { index ->
                page = index
                chosenAyah = atlas.stop(index).ayah
            },
            onAyah = { value ->
                chosenAyah = value
                page = atlas.pageIndexOf(stop.surah, value)
            },
            onGo = { onGo(stop.surah, shownAyah) },
        )
    }
}

/**
 * The sheet's content without the sheet: the map, the ayah ribbon, the four coordinates and the
 * one action. Split out so it can be captured and reviewed on its own (AD25).
 */
@Composable
internal fun QuickMoveBody(
    atlas: MushafAtlas,
    page: Int,
    ayah: Int,
    persian: Boolean,
    onPage: (Int) -> Unit,
    onAyah: (Int) -> Unit,
    onGo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalHawraaTokens.current
    val geo = LocalHawraaGeometry.current
    val digits: (Int) -> String = { if (persian) it.toPersianDigits() else it.toString() }

    val stop = atlas.stop(page)
    val span = atlas.surah(stop.surah)
    val surahName = span?.name(persian).orEmpty()
    val ayahCount = span?.ayahCount ?: 1
    val shownAyah = ayah.coerceIn(1, ayahCount)

    Column(modifier) {
        Spacer(Modifier.height(geo.spacing.xs))

        // ---- the map: surah · juz · hizb, and a ruler of pages ----
        AtlasRibbon(
            atlas = atlas,
            pageIndex = page,
            label = stringResource(R.string.marker_page, digits(stop.page)),
            onScrub = onPage,
        )

        Spacer(Modifier.height(geo.spacing.lg))

        // ---- the same gesture, one level finer: the ayah inside this surah ----
        if (ayahCount > 1) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(
                        R.string.reader_move_ayah_of,
                        digits(shownAyah),
                        digits(ayahCount),
                    ),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = Estedad),
                    color = tokens.textSecondary,
                )
            }
            Spacer(Modifier.height(geo.spacing.xs))
            AyahRibbon(
                ayahCount = ayahCount,
                ayah = shownAyah,
                onScrub = onAyah,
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
                value = surahName,
                modifier = Modifier.weight(1f),
            )
            Coordinate(
                label = stringResource(R.string.reader_move_juz),
                value = digits(stop.juz),
            )
            Coordinate(
                label = stringResource(R.string.reader_move_hizb),
                value = digits(stop.hizb),
            )
            Coordinate(
                label = stringResource(R.string.reader_move_page),
                value = digits(stop.page),
            )
        }

        Spacer(Modifier.height(geo.spacing.lg))

        // ---- the one action, and it says where it goes ----
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(geo.atlas.goHeight)
                .clip(RoundedCornerShape(geo.radius.pill))
                .background(tokens.accent)
                .clickable(onClick = onGo)
                .testTag("quick-move-go"),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.reader_move_go, digits(stop.page)),
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = Estedad),
                color = tokens.onAccent,
            )
        }
        Spacer(Modifier.height(geo.spacing.sm))
    }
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
