package ir.hawraa.quran.ui.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import ir.hawraa.quran.R

/**
 * The bundled Persian face for UI chrome, reader content (translations/commentaries) and the
 * ayah numerals (plan 03 D33, DESIGN.md §4.1). **Estedad** (SIL OFL 1.1 — licence in
 * `assets/licenses/Estedad-OFL.txt`, sources in `tools/fonts/`) supersedes Estedad by the
 * owner's explicit choice. Scripture never uses it — the mushaf face stays the split
 * Scheherazade layers (`ui/quran/QuranFont.kt`).
 */
val Estedad = FontFamily(
    Font(R.font.estedad_regular, FontWeight.Normal),
    Font(R.font.estedad_medium, FontWeight.Medium),
    Font(R.font.estedad_semibold, FontWeight.SemiBold),
    Font(R.font.estedad_bold, FontWeight.Bold),
)
