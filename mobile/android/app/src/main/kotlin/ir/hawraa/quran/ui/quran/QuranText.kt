package ir.hawraa.quran.ui.quran

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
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
 * How far the waqf ink is nudged away from the word it follows, as a fraction of the font size.
 * A sajavandi sign is a zero-advance mark, so the font hangs it on the last letter; above a
 * dense word like `ٱللَّهِ` it lands on top of the shadda and the two inks read as one blob.
 * Moving **only the waqf layer** a fraction of an em toward the word's trailing edge leaves a
 * gap the eye can see without disturbing the letter/diacritic registration.
 */
private const val WAQF_SIGN_GAP = 0.22f

/**
 * Renders the mushaf text with **independently colorable letters, diacritics and waqf signs**
 * (product invariant #7) with no custom shaping engine and no clipping tricks.
 *
 * The same string is laid out once per ink layer of the face ([QuranInkLayers]) and the layers are
 * drawn stacked. Because they share every shaping table and metric, the glyph runs are identical
 * and registration is exact; the mark layer carries [diacriticColor], the letter layer
 * [letterColor]. The spacing between a letter and its diacritics is therefore the font's own:
 * nothing repositions a vowel mark, so the page keeps the face's typography exactly. The waqf
 * layer alone is nudged a fraction of an em clear of its word ([WAQF_SIGN_GAP]).
 *
 * Three things are painted beyond the two base layers:
 *
 *  * [silentRanges] — letters written but not recited, drawn at lower weight so the orthography
 *    stays complete while the pronunciation is not misled (`SilentLetters`). A span, because a
 *    letter does have width.
 *  * the **waqf signs** (`WaqfSigns`) — the sajavandi letters the mushaf prints above a word,
 *    in the ink of what they mean: halt ([waqfStop]), carry on ([waqfContinue]), or either
 *    ([waqfOpen]). They ride the face's dedicated waqf layer, which inks nothing else, so a pass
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
    face: QuranFace = LocalQuranFace.current,
    waqfStop: Color = LocalQuranColors.current.waqfStop,
    waqfContinue: Color = LocalQuranColors.current.waqfContinue,
    waqfOpen: Color = LocalQuranColors.current.waqfOpen,
) {
    val measurer = rememberTextMeasurer(cacheSize = 96)
    // Computed here rather than passed in, so no call site can forget it.
    val silentRanges = remember(text, muteSilentLetters) {
        if (muteSilentLetters) SilentLetters.ranges(text) else emptyList()
    }
    val silentColor = letterColor.copy(alpha = MUTED_LETTER_ALPHA)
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
    val waqfInk = remember(waqfStop, waqfContinue, waqfOpen) {
        mapOf(
            WaqfHint.STOP to waqfStop,
            WaqfHint.CONTINUE to waqfContinue,
            WaqfHint.OPEN to waqfOpen,
        )
    }
    val wordPad = with(density) { fontSize.toPx() * WAQF_CLIP_PAD }
    val waqfGap = with(density) { fontSize.toPx() * WAQF_SIGN_GAP }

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

        val letters = remember(text, letterStyle, widthPx, maxLines, silentRanges, silentColor) {
            val annotated = buildAnnotatedString {
                append(text)
                for (range in silentRanges) {
                    // Clamp: a range computed for a different string must never throw
                    // inside a text pass.
                    val start = range.first.coerceIn(0, text.length)
                    val end = (range.last + 1).coerceIn(start, text.length)
                    if (end > start) addStyle(SpanStyle(color = silentColor), start, end)
                }
            }
            measurer.measure(
                text = annotated,
                style = letterStyle,
                maxLines = maxLines,
                constraints = paragraph,
                layoutDirection = LayoutDirection.Rtl,
            )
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
            // Colours live in the styles, so nothing here overrides the muted spans.
            drawText(textLayoutResult = marks, topLeft = origin)
            drawText(textLayoutResult = letters, topLeft = origin)
            if (waqf != null) {
                // RTL: the word's trailing edge is to the left, so a negative x is "past the word".
                translate(origin.x - waqfGap, origin.y) {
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
