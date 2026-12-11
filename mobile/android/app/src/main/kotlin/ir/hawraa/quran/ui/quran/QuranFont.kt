package ir.hawraa.quran.ui.quran

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import ir.hawraa.quran.R
import ir.hawraa.quran.domain.settings.QuranFace

/**
 * The mushaf typefaces, each bundled in **three derived ink layers** instead of one face, which is
 * what makes letters (حروف), diacritics (اعراب) and the waqf signs (علامات الوقف) independently
 * colorable:
 *
 *  * `quran_<face>_letters.ttf` — the same face with every mark's outline emptied;
 *  * `quran_<face>_marks.ttf`   — the same face with every letter's outline emptied;
 *  * `quran_<face>_waqf.ttf`    — the same face with everything emptied **except** the seven waqf
 *    signs (U+06D6…U+06DC).
 *
 * All three keep identical GSUB/GPOS/cmap/hmtx tables, so they shape the same string to the same
 * glyph run at the same positions; stacking them registers exactly. The derivation is
 * reproducible: `tools/build-quran-fonts.py` (the unmodified source faces live in `tools/fonts/`,
 * the licences in `assets/licenses/`).
 *
 * The waqf layer exists because those seven signs are not decoration: **ج** means "either way",
 * **لا** "do not stop", **صلى** "carry on", **قلى** "better to stop". They need their own ink, and
 * a `SpanStyle` cannot give it to them — a zero-advance mark belongs to its base letter's cluster,
 * so styling it would split the run and re-shape the word. A separate layer can be drawn once per
 * meaning, each pass clipped to the words that carry it.
 *
 * **The dagger alef is a letter, not a mark.** U+0670, U+06E5 and U+06E6 are rasm written small —
 * the alef of وَلَٰيَتِهِم and ٱلرَّحْمَٰن, the waw of إِنَّهُۥ. The splitter keeps them in the
 * letters layer, so they print in ink like the letters around them, as the Madinah mushaf prints
 * them; colouring them as diacritics is what makes the word read as "وليتهم".
 *
 * A face is never drawn as shipped: it is always drawn as its ink layers, so a face that forbids
 * modification (KFGQPC) cannot be bundled at all.
 *
 * «واضح» and «واضح ۲» are the two settings Ketab Mobien offers. They use the same Vazeh outline;
 * the builder prunes `jalt`, `dlig` and `kern` from the second before splitting it, matching that
 * setting's `font-feature-settings`. Everything else — text, ink colours, waqf hints — is
 * identical, and each variant still has all three registered layers. Unlike the OFL faces,
 * Vazeh's sajavandi signs have their own advance, so [waqfGapEm] is zero: nudging them would
 * drift them off the word.
 */
class QuranInkLayers(
    val letters: FontFamily,
    val marks: FontFamily,
    val waqf: FontFamily,
    /**
     * How far the waqf pass is nudged past its word, in em. The default compensates for faces
     * whose sajavandi signs are zero-advance marks hung on the last letter; Vazeh's signs are
     * *spacing* marks with their own advance, so it must stay at zero or they drift off the word.
     */
    val waqfGapEm: Float = DEFAULT_WAQF_GAP_EM,
)

const val DEFAULT_WAQF_GAP_EM = 0.22f

private val Scheherazade = QuranInkLayers(
    letters = FontFamily(Font(resId = R.font.quran_scheherazade_letters, weight = FontWeight.Normal)),
    marks = FontFamily(Font(resId = R.font.quran_scheherazade_marks, weight = FontWeight.Normal)),
    waqf = FontFamily(Font(resId = R.font.quran_scheherazade_waqf, weight = FontWeight.Normal)),
)

private val Noto = QuranInkLayers(
    letters = FontFamily(Font(resId = R.font.quran_noto_letters, weight = FontWeight.Normal)),
    marks = FontFamily(Font(resId = R.font.quran_noto_marks, weight = FontWeight.Normal)),
    waqf = FontFamily(Font(resId = R.font.quran_noto_waqf, weight = FontWeight.Normal)),
)

private val Lateef = QuranInkLayers(
    letters = FontFamily(Font(resId = R.font.quran_lateef_letters, weight = FontWeight.Normal)),
    marks = FontFamily(Font(resId = R.font.quran_lateef_marks, weight = FontWeight.Normal)),
    waqf = FontFamily(Font(resId = R.font.quran_lateef_waqf, weight = FontWeight.Normal)),
)

private val Harmattan = QuranInkLayers(
    letters = FontFamily(Font(resId = R.font.quran_harmattan_letters, weight = FontWeight.Normal)),
    marks = FontFamily(Font(resId = R.font.quran_harmattan_marks, weight = FontWeight.Normal)),
    waqf = FontFamily(Font(resId = R.font.quran_harmattan_waqf, weight = FontWeight.Normal)),
)

private val Vazeh = QuranInkLayers(
    letters = FontFamily(Font(resId = R.font.quran_vazeh_letters, weight = FontWeight.Normal)),
    marks = FontFamily(Font(resId = R.font.quran_vazeh_marks, weight = FontWeight.Normal)),
    waqf = FontFamily(Font(resId = R.font.quran_vazeh_waqf, weight = FontWeight.Normal)),
    waqfGapEm = 0f,
)

private val Vazeh2 = QuranInkLayers(
    letters = FontFamily(Font(resId = R.font.quran_vazeh2_letters, weight = FontWeight.Normal)),
    marks = FontFamily(Font(resId = R.font.quran_vazeh2_marks, weight = FontWeight.Normal)),
    waqf = FontFamily(Font(resId = R.font.quran_vazeh2_waqf, weight = FontWeight.Normal)),
    waqfGapEm = 0f,
)

/** The three ink layers of [this] face. */
val QuranFace.inkLayers: QuranInkLayers
    get() = when (this) {
        QuranFace.SCHEHERAZADE -> Scheherazade
        QuranFace.NOTO -> Noto
        QuranFace.LATEEF -> Lateef
        QuranFace.HARMATTAN -> Harmattan
        QuranFace.VAZEH -> Vazeh
        QuranFace.VAZEH2 -> Vazeh2
    }

/**
 * The face the reader draws scripture with. Provided once at the shell (from the persisted
 * reading setting) so every `QuranText` — reader, home card, player, settings preview — agrees
 * without threading a parameter through five call sites.
 */
val LocalQuranFace = staticCompositionLocalOf { QuranFace.DEFAULT }
