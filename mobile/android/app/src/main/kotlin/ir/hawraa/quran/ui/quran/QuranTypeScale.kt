package ir.hawraa.quran.ui.quran

import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * Mushaf type scale. The line height is deliberately generous: Uthmani marks stack
 * above and below the letters (shadda + haraka, dagger alef, small high letters), so
 * a tight leading would collide the marks of consecutive lines.
 *
 * Kept in one place so the reader and the settings preview can never disagree.
 */
private const val LINE_HEIGHT_RATIO = 1.85f

fun quranLineHeight(fontSizeSp: Int): TextUnit = (fontSizeSp * LINE_HEIGHT_RATIO).sp

/**
 * Line height for a translation/commentary pane, relative to its body size.
 *
 * The layer text is read, not recited, so it gets a little more than half again its own size —
 * enough for the Persian descenders and Estedad's counters, without the loose leading that would
 * make two translations bleed into one another.
 */
private const val TRANSLATION_LINE_HEIGHT_RATIO = 1.55f

fun translationLineHeight(bodySizeSp: Float): Float = bodySizeSp * TRANSLATION_LINE_HEIGHT_RATIO
