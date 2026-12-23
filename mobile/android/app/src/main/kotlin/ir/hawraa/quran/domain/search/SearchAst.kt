package ir.hawraa.quran.domain.search

/** The fields a query can constrain by. */
enum class FieldName(val wire: String) {
    SURAH("surah"),
    AYAH("ayah"),
    JUZ("juz"),
    HIZB("hizb"),
    PAGE("page"),
    ;

    companion object {
        fun fromAlias(alias: String): FieldName? {
            val folded = foldKeyword(alias)
            return when (folded) {
                "surah", "sura", "sureh", "sورة", "سوره", "سورة" -> SURAH
                "ayah", "aya", "ayat", "verse", "ایه", "ايه" -> AYAH
                "juz", "juze", "juzs", "جزء", "جزو" -> JUZ
                "hizb", "hezb", "حزب" -> HIZB
                "page", "pages", "p", "صفحه", "صفحة" -> PAGE
                else -> null
            }
        }

        /** Lower-case, fold Arabic/Persian letter variants, drop diacritics and tatweel. */
        private fun foldKeyword(raw: String): String {
            val sb = StringBuilder(raw.length)
            for (ch in raw.trim()) {
                val mapped = when (ch) {
                    'ي', 'ئ', 'ى', 'ی' -> 'ي'
                    'ك', 'ک' -> 'ك'
                    'أ', 'إ', 'آ', 'ٱ' -> 'ا'
                    'ة', 'ۀ' -> 'ه'
                    else -> ch
                }
                if (mapped.isLetterOrDigit()) sb.append(mapped.lowercaseChar())
            }
            return sb.toString()
        }
    }
}

/**
 * The query language's abstract syntax tree (plan 29).
 *
 * The parser is the only producer and the engine the only consumer, so the two can agree on
 * semantics without either touching Compose or Android. Raw words are kept **as typed**;
 * normalization happens at execution because the reader can switch the profile without re-parsing.
 */
sealed interface SearchNode {
    data class And(val left: SearchNode, val right: SearchNode) : SearchNode
    data class Or(val left: SearchNode, val right: SearchNode) : SearchNode
    data class Not(val child: SearchNode) : SearchNode

    /** A single word; [wildcard] means it contains `*`/`?`; [fuzzy] is `~N` (0 = automatic). */
    data class Term(
        val raw: String,
        val wildcard: Boolean = false,
        val fuzzy: Int? = null,
        val pos: Int = 0,
    ) : SearchNode

    /** An exact phrase: the words are normalized and matched consecutively, in order. */
    data class Phrase(val words: List<String>, val pos: Int = 0) : SearchNode

    /** `left NEAR/N right`: both sides match and their tokens are at most [distance] apart. */
    data class Proximity(val left: SearchNode, val right: SearchNode, val distance: Int) : SearchNode

    /** `field:value[,value]` where each value is a number, a range `a-b`, or a surah name. */
    data class Field(val field: FieldName, val values: List<String>, val pos: Int = 0) : SearchNode

    /** `/pattern/` — linear-time RE2 syntax, executed over normalized text. */
    data class Regex(val pattern: String, val pos: Int = 0) : SearchNode

    /** All words in the tree that are plain (non-wildcard, non-fuzzy) terms, for suggestions. */
    fun plainTerms(): List<Term> = when (this) {
        is Term -> if (!wildcard) listOf(this) else emptyList()
        is And -> left.plainTerms() + right.plainTerms()
        is Or -> left.plainTerms() + right.plainTerms()
        is Not -> emptyList()
        is Phrase -> emptyList()
        is Proximity -> left.plainTerms() + right.plainTerms()
        is Field -> emptyList()
        is Regex -> emptyList()
    }
}
