package ir.hawraa.quran.domain.preset

import ir.hawraa.quran.domain.quran.ContentLayer
import ir.hawraa.quran.domain.quran.LayerKind

/**
 * What the arranged page shows, in display order (plan 03 D36).
 *
 * A **preset is a page layout**: its ordered steps say both what the reader sees under each
 * verse and what play says after it. This is the *display projection* of the same recipe —
 * repeats collapse to one pane, silence displays nothing, and the verse itself always leads,
 * because scripture is never optional on the page.
 *
 * Pure Kotlin: the registry (bundled content) answers names and kinds; the audio-verified key
 * set (server catalogue) answers the divider label's audio/text glyph. Nothing here knows Compose or IO.
 */
enum class PageLayerKind { VERSE, TRANSLATION, TAFSIR }

data class PageLayer(
    val kind: PageLayerKind,
    /** Content-registry key (`fa.ansarian`, `ar.muyassar`); empty for the verse itself. */
    val key: String,
    val nameFa: String,
    val nameEn: String,
    /**
     * Whether this layer has a narrated audio version (guya for spoken layers, the reciter for
     * the verse). Drives the divider label's audio-vs-text glyph (plan 03 D40); false means
     * "text only — a spoken step falls back to TTS".
     */
    val hasAudio: Boolean,
) {
    fun displayName(persian: Boolean): String =
        if (persian) nameFa.ifBlank { nameEn } else nameEn.ifBlank { nameFa }

    /**
     * The short name the page carries (plan 03 D49): the kind word is dropped, so
     * «ترجمه انصاریان» reads «انصاریان» and "Ansarian (Persian)" reads "Ansarian".
     * The full registry name stays the identity; this is display only.
     */
    fun shortName(persian: Boolean): String {
        val full = displayName(persian)
        return shortLayerName(full).ifBlank { full }
    }
}

/**
 * Drops the kind word — and a trailing parenthetical — from a layer name (plan 03 D49).
 *
 * Both scripts, both ends: «ترجمه انصاریان» → «انصاریان», "Ansarian (Persian)" → "Ansarian",
 * "Al-Mizan Tafsir" → "Al-Mizan", "Tafsir Muyassar (Arabic)" → "Muyassar". A name that is only a
 * kind word (or would strip to nothing) is returned unchanged — the caller falls back to the
 * full name rather than showing a blank label.
 */
fun shortLayerName(name: String): String {
    var s = name.trim()
    if (s.endsWith(")")) {
        val open = s.lastIndexOf('(')
        if (open > 0) s = s.substring(0, open).trim()
    }
    fun isKindWord(token: String): Boolean {
        // «ترجمهٔ» carries a hamza above (U+0654); ZWNJ (U+200C) joins the same word in
        // «ترجمه‌». Neither changes what the token is.
        val t = token.replace("\u200C", "").replace("\u0654", "").replace("\u0655", "")
        return t.equals("ترجمه", ignoreCase = true) ||
            t.equals("تفسیر", ignoreCase = true) ||
            t.equals("Translation", ignoreCase = true) ||
            t.equals("Tafsir", ignoreCase = true)
    }
    var tokens = s.split(" ").filter { it.isNotEmpty() }
    while (tokens.size > 1 && isKindWord(tokens.first())) tokens = tokens.drop(1)
    while (tokens.size > 1 && isKindWord(tokens.last())) tokens = tokens.dropLast(1)
    return tokens.joinToString(" ").trim()
}

object PageLayout {

    /**
     * The display projection of [preset] against the bundled layer [registry].
     *
     * - The verse (Arabic) is always the first layer, even if the recipe starts on a translation.
     * - A step naming a key the bundle does not carry is **dropped from the page** (it would be
     *   an empty pane); playback still reports it via `missingTextKeys`, so nothing is silent
     *   without a reason.
     * - Repeats and silence steps do not add panes: order comes from first appearance.
     */
    fun fromPreset(
        preset: Preset?,
        registry: List<ContentLayer>,
        audioKeys: Set<String> = emptySet(),
    ): List<PageLayer> {
        if (preset == null) return emptyList()
        val byKey = registry.associateBy { it.key }
        val layers = ArrayList<PageLayer>(preset.steps.size + 1)
        layers += PageLayer(
            kind = PageLayerKind.VERSE,
            key = "",
            nameFa = "",
            nameEn = "",
            hasAudio = true, // the reciter catalogue is what gates play at all, not this flag
        )
        preset.playableSteps.forEach { step ->
            val key = step.textKey ?: return@forEach
            if (layers.any { it.key == key }) return@forEach
            val layer = byKey[key] ?: return@forEach
            val kind = when (layer.kind) {
                LayerKind.TRANSLATION -> PageLayerKind.TRANSLATION
                LayerKind.TAFSIR -> PageLayerKind.TAFSIR
            }
            layers += PageLayer(
                kind = kind,
                key = key,
                nameFa = layer.nameFa,
                nameEn = layer.nameEn,
                hasAudio = key in audioKeys || !step.audioEditionKey.isNullOrBlank(),
            )
        }
        return layers
    }
}
