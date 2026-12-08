package ir.hawraa.quran.domain.quran

/**
 * The independently stateful parts of a verse block.
 *
 * They are separate because the product needs them separate: three translations and one
 * commentary shown at once, each able to be the one the reader is acting on. The *selection*
 * itself is single (round 8 follow-up): tapping a translation or the verse picks it and drops
 * whatever was picked before, so the floating box always describes exactly one thing.
 */
enum class VerseLayer { VERSE, TRANSLATION, COMMENTARY }

/**
 * One addressable element: this layer of this ayah. [key] distinguishes several
 * translations of the same verse (and, later, several commentaries).
 */
data class VerseElement(
    val surah: Int,
    val ayah: Int,
    val layer: VerseLayer,
    val key: String = "",
) {
    companion object {
        fun verse(surah: Int, ayah: Int) = VerseElement(surah, ayah, VerseLayer.VERSE)

        fun translation(surah: Int, ayah: Int, translationKey: String) =
            VerseElement(surah, ayah, VerseLayer.TRANSLATION, translationKey)

        fun commentary(surah: Int, ayah: Int, commentaryKey: String = "") =
            VerseElement(surah, ayah, VerseLayer.COMMENTARY, commentaryKey)
    }
}

/**
 * A seal's "active" claim survives a pause so the same seal can resume the run, but a run that
 * has finished releases it: the seal is a play button again and its next tap starts a fresh
 * one-verse listen. Without this, an ended one-item queue is still "active" and the tap routes to
 * resume an ExoPlayer that is already at the end of its media item — a silent, dead press.
 */
fun VerseElement?.orNullWhenEnded(ended: Boolean): VerseElement? = if (ended) null else this

/**
 * The one element the reader has picked, if any.
 *
 * A selection is **single** (round 8 follow-up): tapping another verse/layer replaces the
 * current one, and tapping the selected element again clears it. That is all the floating box
 * needs — its presets play *this verse*, and the box must never claim to act on a set the
 * reader cannot see in one place.
 *
 * Pure Kotlin: the reader passes taps in and asks questions; nothing here knows about
 * Compose, pages or playback.
 */
data class VerseSelection(
    val element: VerseElement? = null,
) {
    /** The picked element; kept under this name because the reader anchors its box to it. */
    val active: VerseElement? get() = element

    val isEmpty: Boolean get() = element == null

    fun isSelected(element: VerseElement): Boolean = this.element == element

    /** True when the picked element is this layer of this ayah. */
    fun isSelected(surah: Int, ayah: Int, layer: VerseLayer): Boolean =
        element?.let { it.surah == surah && it.ayah == ayah && it.layer == layer } == true

    /** True when this exact translation/commentary is selected. */
    fun isSelected(surah: Int, ayah: Int, layer: VerseLayer, key: String): Boolean =
        element == VerseElement(surah, ayah, layer, key)

    /**
     * The reader tapped this verse (any layer), so its translations may be peeked at even with
     * translations switched off. This is a lookup, not a mode change: the setting is untouched.
     */
    fun isFocused(surah: Int, ayah: Int): Boolean =
        element?.let { it.surah == surah && it.ayah == ayah } == true

    /**
     * Toggles one element. Tapping a different element **replaces** the selection (single
     * select); tapping the selected element again clears it.
     */
    fun toggle(element: VerseElement): VerseSelection =
        if (element == this.element) VerseSelection() else VerseSelection(element)

    /** Drops the element when it belongs to one ayah (e.g. when the verse scrolls away). */
    fun clearAyah(surah: Int, ayah: Int): VerseSelection =
        if (element?.let { it.surah == surah && it.ayah == ayah } == true) VerseSelection() else this

    fun clear(): VerseSelection = VerseSelection()
}
