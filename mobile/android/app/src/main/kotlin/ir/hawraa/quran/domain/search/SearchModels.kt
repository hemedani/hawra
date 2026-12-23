package ir.hawraa.quran.domain.search

/** How a piece of text matched a query — carried into the result so the reader knows why. */
enum class MatchKind {
    /** An exact quoted phrase (or a single word searched as a phrase). */
    PHRASE,

    /** One whole normalized word. */
    EXACT_WORD,

    /** A prefix wildcard such as `رحم*`. */
    PREFIX,

    /** A pattern with `*` / `?` wildcards. */
    WILDCARD,

    /** Approximate (edit-distance) match. */
    FUZZY,

    /** A regular expression (`/.../` or regex mode). */
    REGEX,

    /** Two expressions within `NEAR/N` tokens of each other. */
    PROXIMITY,

    /** A surah name matched (surah-name scope). */
    SURAH_NAME,

    /** A verse selected only by a field (`surah:2`, `juz:3`). */
    FIELD,

    /** A verse kept because it does **not** contain the excluded expression (`NOT`). */
    NOT,

    /** A direct Quran reference (`2:255`). */
    REFERENCE,
    ;

    /** Higher is more specific; used only to pick the badge, never as a religious judgement. */
    val weight: Int
        get() = when (this) {
            PHRASE -> 1000
            EXACT_WORD -> 600
            REGEX -> 520
            WILDCARD -> 450
            PREFIX -> 420
            PROXIMITY -> 380
            FUZZY -> 300
            SURAH_NAME -> 280
            REFERENCE -> 2000
            FIELD -> 150
            NOT -> 100
        }
}

/** How the reader's input is interpreted. */
enum class SearchMode { SIMPLE, PHRASE, ADVANCED, REGEX }

/** Which text a match came from. */
enum class SearchSourceKind { ARABIC, TRANSLATION, SURAH_NAMES }

/**
 * What to search. The Arabic Quran is always the primary source; translations are opt-in so a
 * reader who only wants scripture is not shown Persian matches they did not ask for.
 */
data class SearchScope(
    val arabic: Boolean = true,
    val translations: Set<String> = emptySet(),
    val surahNames: Boolean = false,
) {
    val isEmpty: Boolean get() = !arabic && translations.isEmpty() && !surahNames

    companion object {
        val ARABIC = SearchScope(arabic = true)
        val ALL = SearchScope(arabic = true, surahNames = true)
        fun translations(keys: Set<String>) = SearchScope(arabic = false, translations = keys)
    }
}

/** Result ordering. Never a claim of religious importance — only of textual closeness. */
enum class SearchSort { RELEVANCE, QURAN_ORDER, FREQUENCY }

data class FuzzyOptions(
    /** When true, plain terms without an explicit `~N` also match approximately. */
    val enabled: Boolean = false,
    /** 0 = automatic (1 for short words, 2 for five letters and longer). */
    val maxDistance: Int = 0,
) {
    fun distanceFor(wordLength: Int): Int =
        if (maxDistance > 0) maxDistance.coerceIn(1, 3) else if (wordLength >= 5) 2 else 1
}

data class SearchOptions(
    val profile: ArabicNormalizationProfile = ArabicNormalizationProfile.DEFAULT,
    val scope: SearchScope = SearchScope.ARABIC,
    val sort: SearchSort = SearchSort.RELEVANCE,
    val fuzzy: FuzzyOptions = FuzzyOptions(),
    /** Maximum hits returned to the UI; totals are computed over every match. */
    val limit: Int = 300,
)

/** A translation layer offered to the scope selector. */
data class SearchLayer(
    val key: String,
    val nameFa: String,
    val nameEn: String,
    val language: String,
) {
    fun displayName(persian: Boolean): String =
        if (persian) nameFa.ifBlank { nameEn } else nameEn.ifBlank { nameFa }
}

/** A match inside one source text, with ranges already mapped to the **original** text. */
data class SourceMatch(
    val sourceKey: String,
    val kind: SearchSourceKind,
    /** Original text of the source (the verse itself for Arabic; the layer's text for a translation). */
    val text: String,
    /** Half-open ranges in [text] (original offsets). Empty when there is nothing to highlight. */
    val ranges: List<CharSpan>,
    val kinds: Set<MatchKind>,
    val score: Int,
    val layerNameFa: String? = null,
    val layerNameEn: String? = null,
)

/** One matching verse, with everything the result card needs. */
data class SearchHit(
    val verseId: Int,
    val surah: Int,
    val ayah: Int,
    val pageIndex: Int,
    val pageNumber: Int,
    val juz: Int,
    val hizb: Int,
    val textUthmani: String,
    val surahNameFa: String,
    val surahNameEn: String,
    val surahNameArabic: String,
    val matches: List<SourceMatch>,
    val score: Int,
    val bestKind: MatchKind,
    val occurrences: Int,
) {
    val arabicRanges: List<CharSpan>
        get() = matches.firstOrNull { it.kind == SearchSourceKind.ARABIC }?.ranges.orEmpty()

    val translationMatches: List<SourceMatch>
        get() = matches.filter { it.kind == SearchSourceKind.TRANSLATION }
}

/**
 * The outcome of one search. [totalVerses] and [totalOccurrences] are counted over the **whole**
 * match set, not the capped [hits], so the summary never lies when the result list is truncated.
 */
data class SearchResults(
    val rawQuery: String,
    val hits: List<SearchHit>,
    val totalVerses: Int,
    val totalOccurrences: Int,
    val surahCount: Int,
    /** Matching **verses** per surah (1..114), for the distribution strip. */
    val distribution: List<Int>,
    /** Spelling suggestions when nothing matched (empty otherwise). */
    val suggestions: List<String> = emptyList(),
    val reference: QuranReference? = null,
    val elapsedMs: Long = 0,
    val truncated: Boolean = false,
) {
    val isEmpty: Boolean get() = totalVerses == 0
}

/** Typed query errors. The UI localizes them; the engine never builds sentences. */
enum class SearchError {
    EMPTY_GROUP,
    UNTERMINATED_QUOTE,
    UNTERMINATED_REGEX,
    EMPTY_PHRASE,
    EMPTY_REGEX,
    UNBALANCED_PAREN,
    UNEXPECTED_TOKEN,
    MISSING_OPERAND,
    MISSING_FIELD_VALUE,
    UNKNOWN_FIELD,
    INVALID_FIELD_VALUE,
    INVALID_NEAR,
    INVALID_FUZZY,
    INVALID_REGEX,
    REGEX_TOO_LONG,
    REGEX_TIMEOUT,
    QUERY_TOO_LONG,
    EMPTY_QUERY,
}

/**
 * A query the parser refused, with the character index in the raw query where the problem was
 * found so the UI can point at it (0-based, clamped to the query length).
 */
class SearchParseException(
    val error: SearchError,
    val position: Int,
    val detail: String? = null,
) : Exception("$error at $position${detail?.let { ": $it" }.orEmpty()}")
