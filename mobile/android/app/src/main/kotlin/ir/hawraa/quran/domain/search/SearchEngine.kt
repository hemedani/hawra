package ir.hawraa.quran.domain.search

/** Thrown when the caller's cancellation check fires mid-search; the repository maps it back to cancellation. */
class SearchCancelledException : RuntimeException("search cancelled")

private data class SpanMatch(val start: Int, val end: Int, val kind: MatchKind, val score: Int)

private class EvalHit {
    val spans = ArrayList<SpanMatch>(4)
    val kinds = LinkedHashSet<MatchKind>(2)
    var score = 0
}

private class VerseAccumulator(val verse: SearchIndex.IndexedVerse) {
    val matches = ArrayList<SourceMatch>(2)
    var occurrences = 0
}

/** Sort and coalesce overlapping or adjacent ranges so a highlight is painted once per span. */
internal fun mergeRanges(ranges: List<CharSpan>): List<CharSpan> {
    if (ranges.size <= 1) return ranges
    val sorted = ranges.sortedWith(compareBy<CharSpan> { it.start }.thenBy { it.end })
    val out = ArrayList<CharSpan>(sorted.size)
    var current = sorted[0]
    for (i in 1 until sorted.size) {
        val next = sorted[i]
        if (next.start <= current.end) {
            current = CharSpan(current.start, maxOf(current.end, next.end))
        } else {
            out.add(current)
            current = next
        }
    }
    out.add(current)
    return out
}

/**
 * Executes a parsed query against a [SearchIndex] (plan 29).
 *
 * Evaluation is per source: the Arabic Quran, each selected translation and the surah-name index
 * are searched separately with the same AST, then merged per verse. Boolean nodes intersect/union
 * verse sets; terms, phrases, proximity and regex produce **normalized** match spans which are
 * mapped back to original offsets before they leave the engine, so the UI never has to know a
 * profile was applied.
 *
 * Pure Kotlin, no Android imports, no coroutines: the repository runs it on a background
 * dispatcher and passes a cancellation predicate that is checked inside every document loop.
 */
class SearchEngine(private val index: SearchIndex) {

    fun search(
        rawQuery: String,
        mode: SearchMode,
        options: SearchOptions,
        cancelled: () -> Boolean = { false },
    ): SearchResults {
        val started = System.nanoTime()
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return emptyResults(rawQuery, started)

        // A verse address is a destination, not a text query — but only outside regex mode.
        if (mode != SearchMode.REGEX) {
            QuranReferenceParser.parse(trimmed, index.surahs)?.let { reference ->
                return referenceResults(rawQuery, reference, started)
            }
        }

        val ast: SearchNode = when (mode) {
            SearchMode.PHRASE -> SearchNode.Phrase(
                words = trimmed.split(WHITESPACE).filter { it.isNotEmpty() },
                pos = 0,
            )
            SearchMode.REGEX -> SearchNode.Regex(trimmed, 0)
            SearchMode.SIMPLE, SearchMode.ADVANCED -> SearchParser.parse(trimmed)
                ?: return emptyResults(rawQuery, started)
        }
        return execute(rawQuery, ast, options, started, cancelled)
    }

    /** Parse a query without running it — used by the UI to validate as the reader types. */
    fun validate(rawQuery: String, mode: SearchMode): SearchNode? {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return null
        return when (mode) {
            SearchMode.PHRASE -> SearchNode.Phrase(trimmed.split(WHITESPACE).filter { it.isNotEmpty() }, 0)
            SearchMode.REGEX -> SearchNode.Regex(trimmed, 0)
            SearchMode.SIMPLE, SearchMode.ADVANCED -> SearchParser.parse(trimmed)
        }
    }

    private fun execute(
        rawQuery: String,
        ast: SearchNode,
        options: SearchOptions,
        started: Long,
        cancelled: () -> Boolean,
    ): SearchResults {
        val profile = options.profile
        index.trimTranslationCache(profile)
        val merged = HashMap<Int, VerseAccumulator>()
        val scope = options.scope

        if (scope.arabic) {
            val source = index.arabic(profile)
            absorb(Evaluator(source, options, cancelled).evaluate(ast), source, merged)
        }
        if (scope.translations.isNotEmpty()) {
            val available = index.translationLayers.map { it.key }.toSet()
            for (layerKey in scope.translations) {
                if (layerKey !in available) continue
                val source = index.translation(layerKey, profile)
                absorb(Evaluator(source, options, cancelled).evaluate(ast), source, merged)
            }
        }
        if (scope.surahNames) {
            val source = index.surahNames(profile)
            absorb(Evaluator(source, options, cancelled).evaluate(ast), source, merged)
        }

        val allHits = ArrayList<SearchHit>(merged.size)
        val distribution = IntArray(114)
        for ((verseId, acc) in merged) {
            val verse = acc.verse
            val kinds = HashSet<MatchKind>()
            var bestScore = 0
            for (match in acc.matches) {
                kinds.addAll(match.kinds)
                if (match.score > bestScore) bestScore = match.score
            }
            val bestKind = kinds.maxByOrNull { it.weight } ?: MatchKind.FIELD
            if (bestScore <= 0) bestScore = bestKind.weight
            if (acc.matches.size > 1) bestScore += 10
            val hit = SearchHit(
                verseId = verseId,
                surah = verse.surah,
                ayah = verse.ayah,
                pageIndex = verse.pageIndex,
                pageNumber = verse.pageNumber,
                juz = verse.juz,
                hizb = verse.hizb,
                textUthmani = verse.textUthmani,
                surahNameFa = verse.surahNameFa,
                surahNameEn = verse.surahNameEn,
                surahNameArabic = verse.surahNameArabic,
                matches = acc.matches.sortedBy { it.kind.ordinal },
                score = bestScore,
                bestKind = bestKind,
                occurrences = acc.occurrences,
            )
            allHits.add(hit)
            if (verse.surah in 1..114) distribution[verse.surah - 1]++
        }

        val sorted = when (options.sort) {
            SearchSort.RELEVANCE -> allHits.sortedWith(
                compareByDescending<SearchHit> { it.score }.thenBy { it.verseId },
            )
            SearchSort.QURAN_ORDER -> allHits.sortedBy { it.verseId }
            SearchSort.FREQUENCY -> allHits.sortedWith(
                compareByDescending<SearchHit> { it.occurrences }
                    .thenByDescending { it.score }
                    .thenBy { it.verseId },
            )
        }

        val elapsed = (System.nanoTime() - started) / 1_000_000L
        val suggestions = if (allHits.isEmpty()) suggest(ast, options) else emptyList()
        return SearchResults(
            rawQuery = rawQuery,
            hits = if (sorted.size > options.limit) sorted.subList(0, options.limit) else sorted,
            totalVerses = allHits.size,
            totalOccurrences = allHits.sumOf { it.occurrences },
            surahCount = distribution.count { it > 0 },
            distribution = distribution.toList(),
            suggestions = suggestions,
            elapsedMs = elapsed,
            truncated = sorted.size > options.limit,
        )
    }

    private fun absorb(
        eval: Map<Int, EvalHit>,
        source: SourceIndex,
        merged: MutableMap<Int, VerseAccumulator>,
    ) {
        for ((docId, hit) in eval) {
            val verseId = if (source.kind == SearchSourceKind.SURAH_NAMES) {
                index.firstVerseIdOfSurah(docId + 1)
            } else {
                docId
            }
            val verse = index.verse(verseId) ?: continue
            val ranges = if (source.kind == SearchSourceKind.SURAH_NAMES) {
                emptyList()
            } else {
                mapRanges(hit.spans, source.normalized(docId))
            }
            val layer = if (source.kind == SearchSourceKind.TRANSLATION) {
                index.translationLayers.firstOrNull { it.key == source.sourceKey }
            } else {
                null
            }
            // A surah-name match is a name match, whatever operator found the token.
            val kinds = if (source.kind == SearchSourceKind.SURAH_NAMES) {
                setOf(MatchKind.SURAH_NAME)
            } else {
                hit.kinds.toSet()
            }
            val match = SourceMatch(
                sourceKey = source.sourceKey,
                kind = source.kind,
                text = if (source.kind == SearchSourceKind.TRANSLATION) {
                    source.textOf(docId)
                } else {
                    verse.textUthmani
                },
                ranges = ranges,
                kinds = kinds,
                score = if (source.kind == SearchSourceKind.SURAH_NAMES) MatchKind.SURAH_NAME.weight else hit.score,
                layerNameFa = layer?.nameFa,
                layerNameEn = layer?.nameEn,
            )
            val acc = merged.getOrPut(verseId) { VerseAccumulator(verse) }
            acc.matches.add(match)
            acc.occurrences += hit.spans.size
        }
    }

    private fun mapRanges(spans: List<SpanMatch>, normalized: NormalizedText): List<CharSpan> {
        if (spans.isEmpty()) return emptyList()
        val mapped = ArrayList<CharSpan>(spans.size)
        for (span in spans) {
            normalized.originalSpan(span.start, span.end)?.let { mapped.add(it) }
        }
        return mergeRanges(mapped)
    }

    private fun suggest(ast: SearchNode, options: SearchOptions): List<String> {
        val terms = ast.plainTerms().take(2)
        if (terms.isEmpty()) return emptyList()
        val vocabularySource = index.arabic(options.profile)
        val out = LinkedHashSet<String>()
        for (term in terms) {
            val normalized = ArabicNormalizer.normalizeTerm(term.raw, options.profile)
            if (normalized.isEmpty()) continue
            val max = if (normalized.length >= 5) 2 else 1
            for (candidate in vocabularySource.fuzzyTokens(normalized, max, 6)) {
                // Never suggest the spelling the reader already typed.
                if (candidate.term != normalized) out.add(candidate.term)
            }
            if (out.size >= 6) break
        }
        return out.take(6)
    }

    private fun referenceResults(rawQuery: String, reference: QuranReference.Verse, started: Long): SearchResults {
        val verse = index.verses.firstOrNull { it.surah == reference.surah && it.ayah == reference.ayah }
            ?: return emptyResults(rawQuery, started)
        val distribution = IntArray(114)
        if (verse.surah in 1..114) distribution[verse.surah - 1] = 1
        val match = SourceMatch(
            sourceKey = ARABIC_SOURCE,
            kind = SearchSourceKind.ARABIC,
            text = verse.textUthmani,
            ranges = emptyList(),
            kinds = setOf(MatchKind.REFERENCE),
            score = MatchKind.REFERENCE.weight,
        )
        val hit = SearchHit(
            verseId = verse.id,
            surah = verse.surah,
            ayah = verse.ayah,
            pageIndex = verse.pageIndex,
            pageNumber = verse.pageNumber,
            juz = verse.juz,
            hizb = verse.hizb,
            textUthmani = verse.textUthmani,
            surahNameFa = verse.surahNameFa,
            surahNameEn = verse.surahNameEn,
            surahNameArabic = verse.surahNameArabic,
            matches = listOf(match),
            score = MatchKind.REFERENCE.weight,
            bestKind = MatchKind.REFERENCE,
            occurrences = 1,
        )
        return SearchResults(
            rawQuery = rawQuery,
            hits = listOf(hit),
            totalVerses = 1,
            totalOccurrences = 1,
            surahCount = 1,
            distribution = distribution.toList(),
            reference = reference,
            elapsedMs = (System.nanoTime() - started) / 1_000_000L,
        )
    }

    private fun emptyResults(rawQuery: String, started: Long): SearchResults = SearchResults(
        rawQuery = rawQuery,
        hits = emptyList(),
        totalVerses = 0,
        totalOccurrences = 0,
        surahCount = 0,
        distribution = List(114) { 0 },
        elapsedMs = (System.nanoTime() - started) / 1_000_000L,
    )

    // ---- per-source evaluation -----------------------------------------------------------------

    private inner class Evaluator(
        private val source: SourceIndex,
        private val options: SearchOptions,
        private val cancelled: () -> Boolean,
    ) {
        private val profile = options.profile

        fun evaluate(node: SearchNode): Map<Int, EvalHit> {
            checkCancelled()
            return when (node) {
                is SearchNode.And -> evalAnd(node)
                is SearchNode.Or -> evalOr(node)
                is SearchNode.Not -> evalNot(node)
                is SearchNode.Term -> evalTerm(node)
                is SearchNode.Phrase -> evalPhrase(node)
                is SearchNode.Proximity -> evalProximity(node)
                is SearchNode.Field -> evalField(node)
                is SearchNode.Regex -> evalRegex(node)
            }
        }

        private fun checkCancelled() {
            if (cancelled()) throw SearchCancelledException()
        }

        private fun add(result: MutableMap<Int, EvalHit>, docId: Int, span: SpanMatch) {
            val hit = result.getOrPut(docId) { EvalHit() }
            if (hit.spans.size >= MAX_SPANS_PER_DOC) return
            hit.spans.add(span)
            hit.kinds.add(span.kind)
            if (span.score > hit.score) hit.score = span.score
        }

        private fun unionPostings(tokens: Collection<String>): List<Int> {
            val mark = BooleanArray(source.docCount)
            for (token in tokens) {
                source.postingsFor(token)?.forEach { mark[it] = true }
            }
            val out = ArrayList<Int>()
            for (i in mark.indices) if (mark[i]) out.add(i)
            return out
        }

        private fun evalTerm(node: SearchNode.Term): Map<Int, EvalHit> {
            if (node.wildcard) return evalWildcard(node)
            val term = ArabicNormalizer.normalizeTerm(node.raw, profile)
            if (term.isEmpty()) return emptyMap()
            val fuzzy = node.fuzzy ?: if (options.fuzzy.enabled) 0 else null
            if (fuzzy != null) return evalFuzzy(term, fuzzy)
            return exactWord(term, MatchKind.EXACT_WORD)
        }

        private fun exactWord(term: String, kind: MatchKind): Map<Int, EvalHit> {
            val docs = source.postingsFor(term) ?: return emptyMap()
            val result = HashMap<Int, EvalHit>(docs.size)
            for (docId in docs) {
                checkCancelled()
                for (variant in source.tokenVariantsOf(docId)) {
                    if (term in variant.keys) {
                        add(result, docId, SpanMatch(variant.token.start, variant.token.end, kind, kind.weight))
                    }
                }
            }
            return result
        }

        private fun evalWildcard(node: SearchNode.Term): Map<Int, EvalHit> {
            val pattern = normalizePattern(node.raw)
            if (pattern.isEmpty() || pattern.all { it == '*' || it == '?' }) return emptyMap()
            val tokens = source.globTokens(pattern)
            if (tokens.isEmpty()) return emptyMap()
            val tokenSet = tokens.toHashSet()
            val onlyTrailingStar = pattern.endsWith('*') &&
                pattern.indexOf('*') == pattern.length - 1 &&
                pattern.indexOf('?') < 0 &&
                pattern.length > 1
            val kind = if (onlyTrailingStar) MatchKind.PREFIX else MatchKind.WILDCARD
            val result = HashMap<Int, EvalHit>()
            for (docId in unionPostings(tokens)) {
                checkCancelled()
                for (variant in source.tokenVariantsOf(docId)) {
                    if (variant.keys.any { it in tokenSet }) {
                        add(result, docId, SpanMatch(variant.token.start, variant.token.end, kind, kind.weight))
                    }
                }
            }
            return result
        }

        private fun normalizePattern(raw: String): String {
            val out = StringBuilder(raw.length)
            val literal = StringBuilder()
            fun flush() {
                if (literal.isNotEmpty()) {
                    out.append(ArabicNormalizer.normalizeTerm(literal.toString(), profile))
                    literal.clear()
                }
            }
            for (ch in raw) {
                if (ch == '*' || ch == '?') {
                    flush()
                    out.append(ch)
                } else {
                    literal.append(ch)
                }
            }
            flush()
            return out.toString()
        }

        private fun evalFuzzy(term: String, explicitDistance: Int): Map<Int, EvalHit> {
            val max = if (explicitDistance > 0) explicitDistance else options.fuzzy.distanceFor(term.length)
            val candidates = source.fuzzyTokens(term, max, FuzzyMatcher.MAX_CANDIDATES)
            if (candidates.isEmpty()) return emptyMap()
            val distanceByToken = HashMap<String, Int>(candidates.size * 2)
            for (candidate in candidates) distanceByToken[candidate.term] = candidate.distance
            val result = HashMap<Int, EvalHit>()
            for (docId in unionPostings(distanceByToken.keys)) {
                checkCancelled()
                for (variant in source.tokenVariantsOf(docId)) {
                    if (variant.keys.any { it == term }) {
                        add(result, docId, SpanMatch(variant.token.start, variant.token.end, MatchKind.EXACT_WORD, MatchKind.EXACT_WORD.weight))
                        continue
                    }
                    val distance = variant.keys.mapNotNull { distanceByToken[it] }.minOrNull() ?: continue
                    val score = (MatchKind.FUZZY.weight - distance * 70).coerceAtLeast(50)
                    add(result, docId, SpanMatch(variant.token.start, variant.token.end, MatchKind.FUZZY, score))
                }
            }
            return result
        }

        private fun evalPhrase(node: SearchNode.Phrase): Map<Int, EvalHit> {
            val words = ArabicNormalizer.normalizeWords(node.words, profile)
            if (words.isEmpty()) return emptyMap()
            if (words.size == 1) return exactWord(words[0], MatchKind.PHRASE)
            var candidates: MutableSet<Int>? = null
            for (word in words.toSet()) {
                val postings = source.postingsFor(word) ?: return emptyMap()
                if (candidates == null) {
                    candidates = postings.toHashSet()
                } else {
                    candidates.retainAll(postings.toSet())
                }
                if (candidates.isEmpty()) return emptyMap()
            }
            val result = HashMap<Int, EvalHit>()
            val score = MatchKind.PHRASE.weight + words.size * 10
            for (docId in candidates!!.sorted()) {
                checkCancelled()
                val tokens = source.tokenVariantsOf(docId)
                if (tokens.size < words.size) continue
                for (i in 0..(tokens.size - words.size)) {
                    var matched = true
                    for (k in words.indices) {
                        if (words[k] !in tokens[i + k].keys) {
                            matched = false
                            break
                        }
                    }
                    if (matched) {
                        add(
                            result,
                            docId,
                            SpanMatch(
                                tokens[i].token.start,
                                tokens[i + words.size - 1].token.end,
                                MatchKind.PHRASE,
                                score,
                            ),
                        )
                    }
                }
            }
            return result
        }

        private fun evalProximity(node: SearchNode.Proximity): Map<Int, EvalHit> {
            val left = evaluate(node.left)
            val right = evaluate(node.right)
            if (left.isEmpty() || right.isEmpty()) return emptyMap()
            val result = HashMap<Int, EvalHit>()
            for ((docId, leftHit) in left) {
                val rightHit = right[docId] ?: continue
                checkCancelled()
                if (leftHit.spans.isEmpty() || rightHit.spans.isEmpty()) {
                    val only = if (leftHit.spans.isEmpty()) rightHit.spans else leftHit.spans
                    for (span in only.take(4)) {
                        add(result, docId, SpanMatch(span.start, span.end, MatchKind.PROXIMITY, MatchKind.PROXIMITY.weight))
                    }
                    continue
                }
                val tokens = source.tokensOf(docId)
                val leftPositions = tokenPositions(tokens, leftHit.spans)
                val rightPositions = tokenPositions(tokens, rightHit.spans)
                var added = 0
                for ((leftIndex, leftSpan) in leftPositions) {
                    var bestIndex = -1
                    var bestDistance = Int.MAX_VALUE
                    var bestSpan: SpanMatch? = null
                    for ((rightIndex, rightSpan) in rightPositions) {
                        val distance = kotlin.math.abs(leftIndex - rightIndex)
                        if (distance <= node.distance && distance < bestDistance) {
                            bestDistance = distance
                            bestIndex = rightIndex
                            bestSpan = rightSpan
                        }
                    }
                    if (bestSpan != null && bestIndex >= 0) {
                        add(
                            result,
                            docId,
                            SpanMatch(
                                start = minOf(leftSpan.start, bestSpan.start),
                                end = maxOf(leftSpan.end, bestSpan.end),
                                kind = MatchKind.PROXIMITY,
                                score = MatchKind.PROXIMITY.weight,
                            ),
                        )
                        added++
                        if (added >= MAX_PROXIMITY_SPANS_PER_DOC) break
                    }
                }
            }
            return result
        }

        private fun tokenPositions(tokens: List<SearchToken>, spans: List<SpanMatch>): List<Pair<Int, SpanMatch>> {
            if (spans.isEmpty()) return emptyList()
            val out = ArrayList<Pair<Int, SpanMatch>>(spans.size)
            for (span in spans) {
                var index = 0
                while (index < tokens.size && tokens[index].end <= span.start) index++
                if (index < tokens.size && tokens[index].start < span.end) out.add(index to span)
            }
            return out
        }

        private fun evalField(node: SearchNode.Field): Map<Int, EvalHit> {
            val docs = resolveFieldDocs(node) ?: return emptyMap()
            val result = HashMap<Int, EvalHit>(docs.size)
            for (docId in docs) {
                val hit = EvalHit()
                hit.kinds.add(MatchKind.FIELD)
                result[docId] = hit
            }
            return result
        }

        private fun resolveFieldDocs(node: SearchNode.Field): List<Int>? {
            val numbers = HashSet<Int>()
            for (raw in node.values) {
                val value = SearchParser.normalizeDigits(raw)
                if (node.field == FieldName.SURAH) {
                    val resolved = SurahNames.resolveField(value, index.surahs) ?: return emptyList()
                    numbers.addAll(resolved)
                } else {
                    val range = NUMBER_RANGE.matchEntire(value)
                    if (range != null) {
                        val from = range.groupValues[1].toIntOrNull() ?: return emptyList()
                        val to = range.groupValues[2].toIntOrNull() ?: return emptyList()
                        for (n in from..to) numbers.add(n)
                    } else {
                        val n = value.toIntOrNull() ?: return emptyList()
                        numbers.add(n)
                    }
                }
            }
            val out = ArrayList<Int>()
            for (docId in 0 until source.docCount) {
                val matches = if (source.kind == SearchSourceKind.SURAH_NAMES) {
                    (docId + 1) in numbers
                } else {
                    val verse = index.verses[docId]
                    when (node.field) {
                        FieldName.SURAH -> verse.surah in numbers
                        FieldName.AYAH -> verse.ayah in numbers
                        FieldName.JUZ -> verse.juz in numbers
                        FieldName.HIZB -> verse.hizb in numbers
                        FieldName.PAGE -> verse.pageNumber in numbers
                    }
                }
                if (matches) out.add(docId)
            }
            return out
        }

        private fun evalAnd(node: SearchNode.And): Map<Int, EvalHit> {
            val left = evaluate(node.left)
            val right = evaluate(node.right)
            if (left.isEmpty() || right.isEmpty()) return emptyMap()
            val (small, large) = if (left.size <= right.size) left to right else right to left
            val result = HashMap<Int, EvalHit>(small.size)
            for ((docId, a) in small) {
                val b = large[docId] ?: continue
                val hit = EvalHit()
                hit.spans.addAll(a.spans)
                hit.spans.addAll(b.spans)
                hit.kinds.addAll(a.kinds)
                hit.kinds.addAll(b.kinds)
                hit.score = when {
                    a.score <= 0 -> b.score
                    b.score <= 0 -> a.score
                    else -> minOf(a.score, b.score)
                }
                result[docId] = hit
            }
            return result
        }

        private fun evalOr(node: SearchNode.Or): Map<Int, EvalHit> {
            val left = evaluate(node.left)
            val right = evaluate(node.right)
            val result = HashMap<Int, EvalHit>(left.size + right.size)
            fun absorbInto(map: Map<Int, EvalHit>) {
                for ((docId, source) in map) {
                    val existing = result[docId]
                    if (existing == null) {
                        val copy = EvalHit()
                        copy.spans.addAll(source.spans)
                        copy.kinds.addAll(source.kinds)
                        copy.score = source.score
                        result[docId] = copy
                    } else {
                        existing.spans.addAll(source.spans)
                        existing.kinds.addAll(source.kinds)
                        if (source.score > existing.score) existing.score = source.score
                    }
                }
            }
            absorbInto(left)
            absorbInto(right)
            return result
        }

        private fun evalNot(node: SearchNode.Not): Map<Int, EvalHit> {
            val child = evaluate(node.child)
            val result = HashMap<Int, EvalHit>(source.docCount - child.size)
            for (docId in 0 until source.docCount) {
                if (docId in child) continue
                val hit = EvalHit()
                hit.kinds.add(MatchKind.NOT)
                result[docId] = hit
            }
            return result
        }

        private fun evalRegex(node: SearchNode.Regex): Map<Int, EvalHit> {
            val pattern = RegexMatcher.compile(node.pattern, node.pos)
            val deadline = System.nanoTime() + RegexMatcher.BUDGET_MILLIS * 1_000_000L
            val result = HashMap<Int, EvalHit>()
            for (docId in 0 until source.docCount) {
                checkCancelled()
                if (System.nanoTime() > deadline) {
                    throw SearchParseException(SearchError.REGEX_TIMEOUT, node.pos)
                }
                val raw = source.textOf(docId)
                if (raw.isEmpty()) continue
                val normalized = source.normalized(docId)
                if (normalized.isEmpty) continue
                val spans = RegexMatcher.findAll(pattern, normalized.text, deadline)
                for (span in spans) {
                    add(result, docId, SpanMatch(span.start, span.end, MatchKind.REGEX, MatchKind.REGEX.weight))
                }
            }
            return result
        }
    }

    private companion object {
        const val MAX_SPANS_PER_DOC = 64
        const val MAX_PROXIMITY_SPANS_PER_DOC = 8
        val WHITESPACE = Regex("\\s+")
        val NUMBER_RANGE = Regex("(\\d+)-(\\d+)")
    }
}
