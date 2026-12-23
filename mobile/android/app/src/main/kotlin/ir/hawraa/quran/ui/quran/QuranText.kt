package ir.hawraa.quran.ui.quran

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import ir.hawraa.quran.domain.quran.SilentLetters
import ir.hawraa.quran.domain.quran.WaqfHint
import ir.hawraa.quran.domain.quran.WaqfSigns
import ir.hawraa.quran.domain.quran.WaqfWord
import ir.hawraa.quran.domain.search.CharSpan
import ir.hawraa.quran.domain.settings.QuranFace
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalQuranColors
import ir.hawraa.quran.ui.theme.MUTED_LETTER_ALPHA
import kotlin.math.max
import kotlin.math.min

/**
 * How far a waqf clip box is widened past its word, as a fraction of the font size. A sign is
 * printed *above* its word and may lean a little past the last letter's advance; three tenths of an em
 * keeps it whole, even after the sign's own nudge without reaching the next word, because words are separated by a space.
 */
private const val WAQF_CLIP_PAD = 0.3f

/**
 * How far a silent letter's clip box extends past its advance, as a fraction of the font size.
 * Just enough to include the ink at the joins of a cursive letter without reaching its neighbour:
 * the mute is a clip over an *unsplit* layout, so its edges must not steal ink from a letter that
 * is recited.
 */
private const val SILENT_CLIP_PAD = 0.06f

/**
 * How far a search highlight's rounded wash extends past a matched span, as a fraction of the font
 * size. A match may end on a base letter while its vowel mark sits just outside the advance; a
 * tenth of an em keeps the whole matched word under the wash without reaching the next word.
 */
private const val HIGHLIGHT_PAD = 0.10f

/**
 * Renders the mushaf text with **independently colorable letters, diacritics and waqf signs**
 * (product invariant #7) with no custom shaping engine and no clipping tricks.
 *
 * The same string is laid out once per ink layer of the face ([QuranInkLayers]) and the layers are
 * drawn stacked. Because they share every shaping table and metric, the glyph runs are identical
 * and registration is exact; the mark layer carries [diacriticColor], the letter layer
 * [letterColor]. The spacing between a letter and its diacritics is therefore the font's own:
 * nothing repositions a vowel mark, so the page keeps the face's typography exactly. Where the
 * face's signs are zero-advance marks, the waqf layer alone is nudged a fraction of an em clear
 * of its word (`QuranInkLayers.waqfGapEm`); faces whose signs carry their own advance use zero.
 *
 * Three things are painted beyond the two base layers:
 *
 *  * [silentRanges] — letters written but not recited, drawn at lower weight so the orthography
 *    stays complete while the pronunciation is not misled (`SilentLetters`). A clipped second
 *    pass of the **same** layout, never a `SpanStyle`: a span ends the shaping run, and an Arabic
 *    word shaped in two runs is a different word. In `ٱللَّهِ` the split turned the ligature's
 *    medial lām into an initial one and moved it roughly a quarter em into the shadda, so the
 *    mark layer's tashdid sat underneath the letter.
 *  * the **waqf signs** (`WaqfSigns`) — the sajavandi letters the mushaf prints above a word,
 *    in the ink of what they mean: halt ([waqfStop]), carry on ([waqfContinue]), either
 *    ([waqfOpen]), or do-not-stop ([waqfProhibited], the one red in the layer). They ride the
 *    face's dedicated waqf layer, which inks nothing else, so a pass
 *    can be clipped to the words that carry that meaning without touching the diacritics over
 *    them. A span could not do this: a zero-advance mark belongs to its base letter's cluster.
 *  * nothing else. The layer is drawn only when the verse carries a sign, which is 2615 of 6236.
 *
 * The face is [LocalQuranFace] (a reading setting), so every caller draws the same scripture
 * without threading a parameter; [QuranFace.inkLayers] is why a face is bundled three times.
 */
@Composable
fun QuranText(
    text: String,
    letterColor: Color,
    diacriticColor: Color,
    modifier: Modifier = Modifier,
    fontSize: TextUnit,
    lineHeight: TextUnit,
    textAlign: TextAlign = TextAlign.Center,
    maxLines: Int = Int.MAX_VALUE,
    /** Silent letters are found from the text; this only switches the muting off. */
    muteSilentLetters: Boolean = true,
    /**
     * Search matches to mark, as half-open ranges in the **original** [text] (plan 29). Painted as
     * a rounded wash behind the ink, per line, so a wrapped match is marked on every line it
     * occupies. Never changes the text, its shaping or its order.
     */
    highlights: List<CharSpan> = emptyList(),
    highlightColor: Color = LocalQuranColors.current.accentSoft,
    face: QuranFace = LocalQuranFace.current,
    waqfStop: Color = LocalQuranColors.current.waqfStop,
    waqfContinue: Color = LocalQuranColors.current.waqfContinue,
    waqfOpen: Color = LocalQuranColors.current.waqfOpen,
    waqfProhibited: Color = LocalQuranColors.current.waqfProhibited,
) {
    val measurer = rememberTextMeasurer(cacheSize = 96)
    // Computed here rather than passed in, so no call site can forget it.
    val silentRanges = remember(text, muteSilentLetters) {
        if (muteSilentLetters) SilentLetters.ranges(text) else emptyList()
    }
    // Scale the ink's own alpha; replacing it would make a transparent (or already translucent)
    // letter ink visible again in the muted pass.
    val silentColor = letterColor.copy(alpha = letterColor.alpha * MUTED_LETTER_ALPHA)
    val density = LocalDensity.current
    val bleed = LocalHawraaGeometry.current.reader.quranTextBleed
    // Quranic marks sit outside a normal ascent/descent box; give the canvas room
    // so the top of a fatha or a small high letter is never clipped.
    val verticalBleed = with(density) { bleed.roundToPx() }

    val baseStyle = remember(fontSize, lineHeight, textAlign) {
        TextStyle(
            fontSize = fontSize,
            lineHeight = lineHeight,
            textAlign = textAlign,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
            lineHeightStyle = LineHeightStyle(
                alignment = LineHeightStyle.Alignment.Center,
                trim = LineHeightStyle.Trim.None,
            ),
        )
    }
    val layers = face.inkLayers
    val letterStyle = remember(baseStyle, letterColor, layers) {
        baseStyle.copy(fontFamily = layers.letters, color = letterColor)
    }
    val markStyle = remember(baseStyle, diacriticColor, layers) {
        baseStyle.copy(fontFamily = layers.marks, color = diacriticColor)
    }
    val waqfStyle = remember(baseStyle, layers) {
        baseStyle.copy(fontFamily = layers.waqf)
    }
    val waqfWords = remember(text) { WaqfSigns.words(text) }
    val waqfHints = remember(waqfWords) {
        waqfWords.mapTo(LinkedHashSet()) { it.hint }
    }
    val waqfInk = remember(waqfStop, waqfContinue, waqfOpen, waqfProhibited) {
        mapOf(
            WaqfHint.STOP to waqfStop,
            WaqfHint.CONTINUE to waqfContinue,
            WaqfHint.OPEN to waqfOpen,
            WaqfHint.PROHIBITED to waqfProhibited,
        )
    }
    val wordPad = with(density) { fontSize.toPx() * WAQF_CLIP_PAD }
    val silentPad = with(density) { fontSize.toPx() * SILENT_CLIP_PAD }
    val highlightPad = with(density) { fontSize.toPx() * HIGHLIGHT_PAD }
    val waqfGap = with(density) { fontSize.toPx() * layers.waqfGapEm }

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val widthPx = constraints.maxWidth
        // Full-width paragraph so the text alignment is meaningful and all layers share the same
        // box. Guard against an unbounded parent (e.g. a Row without weight), where a min-width
        // constraint would be invalid.
        val paragraph = if (constraints.hasBoundedWidth) {
            Constraints(minWidth = widthPx, maxWidth = widthPx)
        } else {
            Constraints()
        }

        // One layout for the whole word. A SpanStyle for a silent letter would terminate the
        // shaping run there: HarfBuzz would ligate "ٱل" and "لَّهُ" separately, so the letters
        // layer and the unspanned marks layer would place the same shadda at different heights.
        val letters = remember(text, letterStyle, widthPx, maxLines) {
            measurer.measure(
                text = text,
                style = letterStyle,
                maxLines = maxLines,
                constraints = paragraph,
                layoutDirection = LayoutDirection.Rtl,
            )
        }
        val silentClips = remember(letters, silentRanges, silentPad, verticalBleed) {
            silentClips(letters, silentRanges, silentPad, verticalBleed.toFloat())
        }
        val highlightRegions = remember(letters, highlights, highlightPad, verticalBleed) {
            highlightRegions(letters, highlights, highlightPad, verticalBleed.toFloat())
        }
        val marks = remember(text, markStyle, widthPx, maxLines) {
            measurer.measure(
                text = text,
                style = markStyle,
                maxLines = maxLines,
                constraints = paragraph,
                layoutDirection = LayoutDirection.Rtl,
            )
        }
        val waqf = remember(text, waqfStyle, widthPx, maxLines, waqfWords) {
            if (waqfWords.isEmpty()) {
                null
            } else {
                measurer.measure(
                    text = text,
                    style = waqfStyle,
                    maxLines = maxLines,
                    constraints = paragraph,
                    layoutDirection = LayoutDirection.Rtl,
                )
            }
        }
        // One clip region per meaning, built from the words that carry it. Only a verse with more
        // than one meaning needs clipping at all — with a single one every sign is that colour.
        val waqfClips: Map<WaqfHint, Path> = remember(waqf, waqfWords, wordPad, verticalBleed) {
            if (waqf == null || waqfHints.size <= 1) {
                emptyMap()
            } else {
                buildMap<WaqfHint, Path> {
                    for (word in waqfWords) {
                        getOrPut(word.hint) { Path() }.addRect(wordBox(waqf, word, wordPad, verticalBleed.toFloat()))
                    }
                }
            }
        }

        val contentHeight = max(
            max(letters.size.height, marks.size.height),
            waqf?.size?.height ?: 0,
        )
        val heightDp = with(density) { (contentHeight + verticalBleed * 2).toDp() }

        Canvas(modifier = Modifier.fillMaxWidth().height(heightDp)) {
            val origin = Offset(0f, verticalBleed.toFloat())
            // Every clip is built in the layout's own coordinates; translating once here keeps
            // the marks, letters and waqf passes in the same space as their clip paths.
            translate(origin.x, origin.y) {
                // Search highlights sit behind every ink layer: they mark the word, never hide it.
                if (highlightRegions != null) {
                    drawPath(highlightRegions, highlightColor)
                }
                drawText(textLayoutResult = marks)
                val clips = silentClips
                if (clips == null) {
                    drawText(textLayoutResult = letters, color = letterColor)
                } else {
                    clipPath(clips.recited) {
                        drawText(textLayoutResult = letters, color = letterColor)
                    }
                    clipPath(clips.silent) {
                        drawText(textLayoutResult = letters, color = silentColor)
                    }
                }
                if (waqf != null) {
                    // RTL: the word's trailing edge is to the left, so a negative x is "past the word".
                    translate(-waqfGap, 0f) {
                        // Declaration order is also painting order: OPEN, CONTINUE, STOP — so where a
                        // word carries two meanings the stricter ink is the one left on top.
                        for (hint in WaqfHint.entries) {
                            if (hint !in waqfHints) continue
                            val ink = waqfInk.getValue(hint)
                            val clip = waqfClips[hint]
                            if (clip == null) {
                                drawText(textLayoutResult = waqf, color = ink)
                            } else {
                                clipPath(clip) { drawText(textLayoutResult = waqf, color = ink) }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * The rounded wash behind every search match in [ranges], in the layout's own coordinates.
 *
 * Built from caret positions rather than bounding boxes for the same reason [silentClips] is: a
 * match may begin or end on a zero-advance mark, where a glyph box collapses, while the two caret
 * edges of a span are always well defined. A span that wraps is split per line so each line gets
 * its own wash instead of one rectangle stretching across the whole paragraph.
 */
private fun highlightRegions(
    layout: TextLayoutResult,
    ranges: List<CharSpan>,
    pad: Float,
    bleed: Float,
): Path? {
    if (ranges.isEmpty()) return null
    val length = layout.layoutInput.text.length
    if (length == 0) return null
    val path = Path()
    var added = false
    for (range in ranges) {
        if (range.isEmpty) continue
        val start = range.start.coerceIn(0, length - 1)
        val end = range.end.coerceIn(start + 1, length)
        val firstLine = layout.getLineForOffset(start)
        val lastLine = layout.getLineForOffset(end - 1)
        for (line in firstLine..lastLine) {
            val lineStart = layout.getLineStart(line)
            val lineEnd = layout.getLineEnd(line, visibleEnd = false)
            val segStart = maxOf(start, lineStart)
            val segEnd = minOf(end, lineEnd)
            if (segEnd <= segStart) continue
            val from = layout.getHorizontalPosition(segStart, usePrimaryDirection = false)
            val to = layout.getHorizontalPosition(segEnd, usePrimaryDirection = false)
            val left = min(from, to)
            val right = max(from, to)
            if (right - left <= 0f) continue
            val box = Rect(
                left = left - pad,
                top = layout.getLineTop(line) - bleed,
                right = right + pad,
                bottom = layout.getLineBottom(line) + bleed,
            )
            path.addRoundRect(RoundRect(box, CornerRadius(pad, pad)))
            added = true
        }
    }
    return if (added) path else null
}

/** Complementary regions of one layout: ink to keep in the letter colour, ink to mute. */
private data class SilentClips(val recited: Path, val silent: Path)

/**
 * Builds the two clip regions for [ranges] from [layout]'s own caret positions.
 *
 * The rectangles use the same line band and horizontal normalisation as [wordBox], so they stay
 * correct for wrapped verses and for RTL. `recited` is the whole canvas with the silent boxes
 * punched out (even-odd), which lets each pixel be painted exactly once: the full letter colour
 * outside them and the translucent mute inside. No `SpanStyle` is involved, so every ink layer
 * measures the same, unsplit shaping run.
 *
 * Returns null when there is nothing to mute — the common case, and then no clipping at all.
 */
private fun silentClips(
    layout: TextLayoutResult,
    ranges: List<IntRange>,
    pad: Float,
    bleed: Float,
): SilentClips? {
    if (ranges.isEmpty()) return null
    val length = layout.layoutInput.text.length
    val silent = Path()
    val recited = Path().apply { addRect(Rect(0f, 0f, layout.size.width.toFloat(), layout.size.height.toFloat())) }
    var added = false
    for (range in ranges) {
        val start = range.first.coerceIn(0, length)
        val end = (range.last + 1).coerceIn(start, length)
        if (end <= start) continue
        val firstLine = layout.getLineForOffset(start)
        val lastLine = layout.getLineForOffset(end - 1)
        val from = layout.getHorizontalPosition(start, usePrimaryDirection = false)
        val to = layout.getHorizontalPosition(end, usePrimaryDirection = false)
        val box = Rect(
            left = min(from, to) - pad,
            top = layout.getLineTop(firstLine) - bleed,
            right = max(from, to) + pad,
            bottom = layout.getLineBottom(lastLine) + bleed,
        )
        silent.addRect(box)
        recited.addRect(box)
        added = true
    }
    if (!added) return null
    recited.fillType = PathFillType.EvenOdd
    return SilentClips(recited, silent)
}

/**
 * The rectangle to clip [word]'s signs to: the band its line occupies, across the word's own
 * advance span, widened by [pad] on each side.
 *
 * Built from caret positions rather than `getBoundingBox`, because a sign is a zero-advance mark
 * and a bounding box for the last character of a word would collapse onto a caret. A word's two
 * *edges* are always well defined, and in RTL they arrive in descending order — hence the
 * normalisation.
 *
 * The line band is widened by [bleed] on both sides because a Quranic mark is drawn **outside** a
 * normal ascent/descent box — the same reason the canvas carries `quranTextBleed`. A clip that
 * stopped at `getLineTop` cut the sajavandi signs off entirely on tight lines.
 */
private fun wordBox(layout: TextLayoutResult, word: WaqfWord, pad: Float, bleed: Float): Rect {
    val length = layout.layoutInput.text.length
    val start = word.start.coerceIn(0, length)
    val end = word.end.coerceIn(start, length)
    if (end <= start) return Rect.Zero
    val firstLine = layout.getLineForOffset(start)
    val lastLine = layout.getLineForOffset(end - 1)
    val from = layout.getHorizontalPosition(start, usePrimaryDirection = false)
    val to = layout.getHorizontalPosition(end, usePrimaryDirection = false)
    val left = min(from, to)
    val right = max(from, to)
    return Rect(
        left = left - pad,
        top = layout.getLineTop(firstLine) - bleed,
        right = right + pad,
        bottom = layout.getLineBottom(lastLine) + bleed,
    )
}
