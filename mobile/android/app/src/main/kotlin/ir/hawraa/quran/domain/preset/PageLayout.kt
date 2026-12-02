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
 * set (server catalogue) answers the rail's audio/text icon. Nothing here knows Compose or IO.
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
     * the verse). Drives the rail's audio-vs-text icon (plan 03 D40); false means "text only —
     * a spoken step falls back to TTS".
     */
    val hasAudio: Boolean,
) {
    fun displayName(persian: Boolean): String =
        if (persian) nameFa.ifBlank { nameEn } else nameEn.ifBlank { nameFa }

    /**
     * The name **without its kind word** — «ترجمه انصاریان» → «انصاریان», «Tafsir Muyassar
     * (Arabic)» → «Muyassar» (round 4, D49).
     *
     * On the page the kind is carried by the mark beside the name (a book, a book with a lamp),
     * so spelling it out again would print the same fact twice on one line — and the old label
     * had to wrap to two rotated columns to fit "ترجمه انصاریان" into a 26 dp strip.
     *
     * Falls back to [displayName] when stripping would leave nothing (a layer named only
     * «ترجمه»), so a label is never blank.
     */
    fun shortName(persian: Boolean): String {
        var text = displayName(persian).trim()
        KIND_WORDS.firstOrNull { text.startsWith(it, ignoreCase = true) }?.let { word ->
            // substring, not removePrefix: the match is case-insensitive, removePrefix is not.
            text = text.substring(word.length).trim()
        }
        PAREN_SUFFIX.find(text)?.let { match ->
            val tag = match.groupValues[1].trim().lowercase()
            if (tag in LANGUAGE_TAGS) text = text.removeRange(match.range).trim()
        }
        return text.ifBlank { displayName(persian).trim() }
    }

    private companion object {
        /** The kind word each catalogue name opens with, longest first. */
        val KIND_WORDS = listOf(
            "ترجمهٔ ", "ترجمه ", "تفسیر ", "Translation ", "Tafsir ", "Tarjomeh ",
        )
        val PAREN_SUFFIX = Regex("""\(([^)]*)\)\s*$""")
        val LANGUAGE_TAGS = setOf("persian", "arabic", "english", "farsi", "عربی", "فارسی", "انگلیسی")
    }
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
