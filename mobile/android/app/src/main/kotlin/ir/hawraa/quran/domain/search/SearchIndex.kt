package ir.hawraa.quran.domain.search

import ir.hawraa.quran.domain.quran.ContentLayer
import ir.hawraa.quran.domain.quran.LayerKind
import ir.hawraa.quran.domain.quran.QuranContent
import ir.hawraa.quran.domain.quran.SurahInfo
import java.util.concurrent.ConcurrentHashMap

/** The source key the Arabic Quran always has. */
const val ARABIC_SOURCE = "arabic"

/** The source key for the surah-name index. */
const val SURAH_NAMES_SOURCE = "surah-names"

/**
 * The immutable, in-memory search index over one loaded [QuranContent] (plan 29).
 *
 * ## Why in-memory and not SQLite FTS
 *
 * The corpus is fixed and tiny by search-engine standards (6 236 verses, ~700 KB of Uthmani text,
 * two bundled translations). An inverted index built directly from the already-parsed content
 * opens in milliseconds, needs no Room schema or migration, can hold **several normalization
 * profiles** at once, and — the deciding reason — keeps exact offset maps so a highlight lands on
 * the original Uthmani character. SQLite FTS would add a second copy of scripture, a tokenizer we
 * could not teach about Uthmani marks, and a migration for no gain.
 *
 * Arabic indexes are cached per profile; translation indexes are built lazily per (profile, layer)
 * so a newly installed content pack joins on first use without rebuilding anything else.
 */
class SearchIndex(val content: QuranContent) {

    /** One verse with its coordinates and texts. [id] is its reading-order index (0-based). */
    data class IndexedVerse(
        val id: Int,
        val surah: Int,
        val ayah: Int,
        val pageIndex: Int,
        val pageNumber: Int,
        val juz: Int,
        val hizb: Int,
        val textUthmani: String,
        val translations: Map<String, String>,
        val surahNameFa: String,
        val surahNameEn: String,
        val surahNameArabic: String,
    ) {
        fun textFor(sourceKey: String): String? = when (sourceKey) {
            ARABIC_SOURCE -> textUthmani
            else -> translations[sourceKey]
        }
    }

    val surahs: List<SurahInfo> = content.surahs.values.sortedBy { it.number }

    val verses: List<IndexedVerse> = buildList {
        content.pages.forEachIndexed { pageIndex, page ->
            for (verse in page.verses) {
                val surah = content.surahs[verse.surah]
                add(
                    IndexedVerse(
                        id = size,
                        surah = verse.surah,
                        ayah = verse.ayah,
                        pageIndex = pageIndex,
                        pageNumber = page.page,
                        juz = verse.juz,
                        hizb = verse.hizb,
                        textUthmani = verse.textUthmani,
                        translations = verse.translations.associate { it.key to it.text },
                        surahNameFa = surah?.nameFa.orEmpty(),
                        surahNameEn = surah?.nameEn.orEmpty(),
                        surahNameArabic = surah?.nameArabic.orEmpty(),
                    ),
                )
            }
        }
    }

    /** Every translation layer available (bundled + installed), in registry order. */
    val translationLayers: List<SearchLayer> = run {
        val known = LinkedHashMap<String, SearchLayer>()
        for (layer in content.layers) {
            if (layer.kind == LayerKind.TRANSLATION) known[layer.key] = layer.toSearchLayer()
        }
        for (verse in verses) {
            for (key in verse.translations.keys) {
                if (key !in known) {
                    known[key] = SearchLayer(key = key, nameFa = key, nameEn = key, language = "fa")
                }
            }
        }
        known.values.toList()
    }

    private val firstVerseOfSurah: IntArray = IntArray(115) { -1 }.also { table ->
        for (verse in verses) {
            if (table[verse.surah] < 0) table[verse.surah] = verse.id
        }
    }

    private val arabicCache = ConcurrentHashMap<ArabicNormalizationProfile, SourceIndex>()
    private val translationCache = ConcurrentHashMap<String, SourceIndex>()
    private val namesCache = ConcurrentHashMap<ArabicNormalizationProfile, SourceIndex>()

    /** The Arabic Quran index for [profile]; built once and cached. */
    fun arabic(profile: ArabicNormalizationProfile): SourceIndex =
        arabicCache.getOrPut(profile) {
            val texts = Array(verses.size) { verses[it].textUthmani }
            SourceIndex.build(ARABIC_SOURCE, SearchSourceKind.ARABIC, profile, texts)
        }

    /** A translation layer's index for [profile]; built on first use. */
    fun translation(layerKey: String, profile: ArabicNormalizationProfile): SourceIndex =
        translationCache.getOrPut("${profile.key}|$layerKey") {
            val texts = Array(verses.size) { verses[it].translations[layerKey].orEmpty() }
            SourceIndex.build(layerKey, SearchSourceKind.TRANSLATION, profile, texts)
        }

    /** The surah-name index: 114 documents, one per surah, carrying its three names. */
    fun surahNames(profile: ArabicNormalizationProfile): SourceIndex =
        namesCache.getOrPut(profile) {
            val texts = Array(surahs.size) { i ->
                val surah = surahs[i]
                listOf(surah.nameArabic, surah.nameFa, surah.nameEn)
                    .filter { it.isNotBlank() }
                    .joinToString(" ")
            }
            SourceIndex.build(SURAH_NAMES_SOURCE, SearchSourceKind.SURAH_NAMES, profile, texts)
        }

    /**
     * Drop translation indexes built for other profiles so switching the normalization profile
     * never keeps several megabytes of a translation resident at once.
     */
    fun trimTranslationCache(profile: ArabicNormalizationProfile) {
        val prefix = "${profile.key}|"
        val iterator = translationCache.keys.iterator()
        while (iterator.hasNext()) {
            if (!iterator.next().startsWith(prefix)) iterator.remove()
        }
    }

    fun firstVerseIdOfSurah(surah: Int): Int =
        if (surah in firstVerseOfSurah.indices) firstVerseOfSurah[surah] else -1

    fun verse(verseId: Int): IndexedVerse? = verses.getOrNull(verseId)

    fun surahOf(verse: IndexedVerse): SurahInfo? = surahs.firstOrNull { it.number == verse.surah }
}

private fun ContentLayer.toSearchLayer(): SearchLayer =
    SearchLayer(key = key, nameFa = nameFa, nameEn = nameEn, language = language)

/**
 * The inverted index of one source (the Arabic Quran, one translation layer, or surah names) under
 * one normalization profile.
 *
 * [texts] keeps the **original** strings by reference — never a copy of normalized text — so the
 * normalized form and its offset map are produced on demand for the documents that actually need
 * them. That keeps memory proportional to the raw corpus, not to corpus × profile.
 */
class SourceIndex private constructor(
    val sourceKey: String,
    val kind: SearchSourceKind,
    val profile: ArabicNormalizationProfile,
    val texts: Array<String>,
    private val postings: Map<String, IntArray>,
    val vocabulary: List<String>,
) {
    val docCount: Int get() = texts.size

    fun textOf(docId: Int): String = texts.getOrElse(docId) { "" }

    fun normalized(docId: Int): NormalizedText =
        ArabicNormalizer.normalize(textOf(docId), profile)

    fun tokensOf(docId: Int): List<SearchToken> = SearchTokenizer.tokenize(normalized(docId))

    fun tokenVariantsOf(docId: Int): List<TokenVariants> = SearchTokenizer.tokenVariants(normalized(docId))

    fun postingsFor(token: String): IntArray? = postings[token]

    /** Vocabulary words starting with [prefix], in lexicographic order. */
    fun prefixTokens(prefix: String): List<String> {
        if (prefix.isEmpty()) return vocabulary
        var low = 0
        var high = vocabulary.size
        while (low < high) {
            val mid = (low + high) ushr 1
            if (vocabulary[mid] < prefix) low = mid + 1 else high = mid
        }
        val out = ArrayList<String>(8)
        var i = low
        while (i < vocabulary.size && vocabulary[i].startsWith(prefix)) {
            out.add(vocabulary[i])
            i++
        }
        return out
    }

    /**
     * Vocabulary words matching a normalized glob pattern (`*` = any run, `?` = one character).
     * A lone trailing `*` is answered by the prefix scan instead of walking the vocabulary.
     */
    fun globTokens(pattern: String): List<String> {
        val firstWildcard = pattern.indexOfFirst { it == '*' || it == '?' }
        if (firstWildcard < 0) return if (pattern in postings) listOf(pattern) else emptyList()
        if (firstWildcard == pattern.length - 1 && pattern[firstWildcard] == '*' && pattern.indexOf('*', firstWildcard + 1) < 0) {
            return prefixTokens(pattern.substring(0, firstWildcard))
        }
        return vocabulary.filter { globMatch(pattern, it) }
    }

    fun fuzzyTokens(query: String, max: Int, limit: Int = FuzzyMatcher.MAX_CANDIDATES): List<FuzzyCandidate> =
        FuzzyMatcher.matches(query, vocabulary, max, limit)

    companion object {
        fun build(
            sourceKey: String,
            kind: SearchSourceKind,
            profile: ArabicNormalizationProfile,
            texts: Array<String>,
        ): SourceIndex {
            val map = HashMap<String, MutableList<Int>>(4096)
            val vocab = HashSet<String>(8192)
            val seen = HashSet<String>(32)
            for (docId in texts.indices) {
                val raw = texts[docId]
                if (raw.isEmpty()) continue
                val normalized = ArabicNormalizer.normalize(raw, profile)
                if (normalized.isEmpty) continue
                seen.clear()
                for (variant in SearchTokenizer.tokenVariants(normalized)) {
                    for (key in variant.keys) {
                        if (seen.add(key)) {
                            map.getOrPut(key) { ArrayList(4) }.add(docId)
                            vocab.add(key)
                        }
                    }
                }
            }
            val frozen = HashMap<String, IntArray>(map.size)
            for ((token, docs) in map) frozen[token] = docs.toIntArray()
            return SourceIndex(
                sourceKey = sourceKey,
                kind = kind,
                profile = profile,
                texts = texts,
                postings = frozen,
                vocabulary = vocab.sorted(),
            )
        }

        /** Glob matching with `*` and `?`, iterative over the pattern (no regex, no backtracking). */
        fun globMatch(pattern: String, text: String): Boolean {
            var p = 0
            var t = 0
            var star = -1
            var mark = 0
            while (t < text.length) {
                if (p < pattern.length && (pattern[p] == '?' || pattern[p] == text[t])) {
                    p++
                    t++
                } else if (p < pattern.length && pattern[p] == '*') {
                    star = p
                    mark = t
                    p++
                } else if (star >= 0) {
                    p = star + 1
                    mark++
                    t = mark
                } else {
                    return false
                }
            }
            while (p < pattern.length && pattern[p] == '*') p++
            return p == pattern.length
        }
    }
}
