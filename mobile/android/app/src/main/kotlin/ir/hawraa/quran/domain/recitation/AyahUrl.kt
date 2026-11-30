package ir.hawraa.quran.domain.recitation

/**
 * The placeholder vocabulary a verse-tied audio (or media) URL template may use, and the one
 * function that fills it.
 *
 * Two catalogues — `recitationEdition` and `mediaEdition` — both carry a `urlTemplate`, and both
 * resolve against the same upstream and mirrored file layouts. Before this existed the set was
 * declared once on [Reciter] and re-declared as a private `{ayah}`-only constant in
 * `MediaGuyaAudioSource`, which meant a translation recorded as `002005.mp3` could not be addressed
 * at all without touching two files and remembering they had to agree.
 *
 * A template only substitutes the placeholders it contains, so several unrelated naming schemes
 * coexist on one field:
 *
 * | placeholder | value | who uses it |
 * |---|---|---|
 * | `{ayah}` | global ayah, 1…6236 | AlQuran Cloud CDN, the guya drop-file contract |
 * | `{surah3}{ayah3}` | padded surah + padded in-surah ayah, e.g. `002005` | Inoor, the KetabMobin archive |
 * | `{surah}` / `{surah3}` | surah 1…114 | whole-surah files |
 * | `{juz}` / `{juz2}` | juz 1…30 | whole-juz files |
 *
 * The backend's `src/recitationEditions/buildManifest.ts` implements the identical set; a template
 * that resolves here and there is the contract, and the two must not drift.
 */
object AyahUrl {
    const val AYAH_PLACEHOLDER = "{ayah}"
    const val AYAH3_PLACEHOLDER = "{ayah3}"
    const val SURAH_PLACEHOLDER = "{surah}"
    const val SURAH3_PLACEHOLDER = "{surah3}"
    const val JUZ_PLACEHOLDER = "{juz}"
    /** Zero-padded form, because the upstream archives name files `Juz-01.mp3`. */
    const val JUZ2_PLACEHOLDER = "{juz2}"

    /** Every placeholder a *verse-tied* template may still contain after filling. */
    private val VERSE_PLACEHOLDERS = arrayOf(
        AYAH_PLACEHOLDER,
        AYAH3_PLACEHOLDER,
        SURAH_PLACEHOLDER,
        SURAH3_PLACEHOLDER,
    )

    /**
     * Fills the verse-addressing placeholders of [template] for one ayah.
     *
     * [globalAyah] is 1…6236, [surah] and [ayah] are the in-surah coordinates. Unknown or absent
     * placeholders are left alone, so the caller can detect an unfilled template with
     * [isUnresolved].
     */
    fun fillForVerse(template: String, surah: Int, ayah: Int, globalAyah: Int): String = template
        .replace(AYAH_PLACEHOLDER, globalAyah.toString())
        .replace(AYAH3_PLACEHOLDER, ayah.toString().padStart(3, '0'))
        .replace(SURAH3_PLACEHOLDER, surah.toString().padStart(3, '0'))
        .replace(SURAH_PLACEHOLDER, surah.toString())

    /**
     * Fills every template in [templates] for one verse and returns the ones that resolved.
     *
     * This is the origin chain: index 0 is what the app tries first, and each later entry is what it
     * falls back to when the earlier one is unreachable. Blank, unresolved and duplicate results are
     * dropped rather than kept as placeholders, because a URL containing a literal `{ayah3}` 404s in a
     * way that looks like a dead archive — and a chain that repeats a URL wastes the one retry the
     * listener is waiting on.
     */
    fun fillAll(
        templates: List<String>,
        surah: Int,
        ayah: Int,
        globalAyah: Int,
    ): List<String> = templates
        .map { fillForVerse(it, surah, ayah, globalAyah) }
        .filter { it.isNotBlank() && !hasLeftoverPlaceholder(it) }
        .distinct()

    /** Fills the juz placeholders of [template] for juz [juz] (1…30). */
    fun fillForJuz(template: String, juz: Int): String = template
        .replace(JUZ2_PLACEHOLDER, juz.toString().padStart(2, '0'))
        .replace(JUZ_PLACEHOLDER, juz.toString())

    /**
     * Whether [url] still carries a **verse** placeholder, i.e. the template asked for a coordinate
     * this fill knows about but did not receive.
     *
     * Returning an empty result from a resolver is the honest answer: a URL with a literal `{ayah3}`
     * in it produces a 404 that looks like a dead source rather than a shape the app never learned to
     * build.
     */
    fun isUnresolved(url: String): Boolean = VERSE_PLACEHOLDERS.any { it in url }

    /**
     * Whether [url] carries **any** leftover placeholder, verse-addressed or not.
     *
     * [fillAll] uses this rather than [isUnresolved]: a whole-juz template (`{juz}`) handed to a
     * per-verse fill would survive a verse-only check and come back as `https://x/{juz}.mp3`. That is
     * not a dead source, it is a template this code path cannot answer, and shipping it would make the
     * engine burn a fallback attempt on a URL that was never going to exist.
     */
    fun hasLeftoverPlaceholder(url: String): Boolean = '{' in url
}
