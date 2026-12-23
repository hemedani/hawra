package ir.hawraa.quran.domain.search

/**
 * Recursive-descent parser for the search query language (plan 29).
 *
 * ## Grammar
 * ```
 * query    := or
 * or       := and ( ("OR" | "||") and )*
 * and      := near ( ("AND" | "&&")? near )*        // juxtaposition is AND
 * near     := not ( "NEAR" ("/" N)? not )*
 * not      := ("NOT" | "!") not | primary
 * primary  := "(" or ")" | phrase | regex | field | term
 * phrase   := '"' ... '"'
 * regex    := '/' ... '/'                            // RE2 syntax
 * field    := name ":" value ("," value)*
 * term     := word ("~" N)?                          // "*" / "?" wildcards allowed in word
 * ```
 *
 * Operators are the ASCII keywords (case-insensitive) so an Arabic word that merely contains
 * «or» is never mistaken for one: a keyword must be bounded by non-letters. Errors are typed and
 * carry the character index where the problem was found.
 */
object SearchParser {

    const val MAX_QUERY_LENGTH = 512
    const val MAX_REGEX_LENGTH = 512
    const val DEFAULT_NEAR = 5
    const val MAX_NEAR = 50

    /** Parse [raw]; null for blank input (an empty field is not an error). */
    fun parse(raw: String): SearchNode? {
        if (raw.isBlank()) return null
        if (raw.length > MAX_QUERY_LENGTH) {
            throw SearchParseException(SearchError.QUERY_TOO_LONG, MAX_QUERY_LENGTH)
        }
        val parser = Parser(raw)
        val node = parser.parseOr()
        parser.skipWs()
        if (!parser.atEnd()) {
            val error = if (raw[parser.pos] == ')') SearchError.UNBALANCED_PAREN else SearchError.UNEXPECTED_TOKEN
            throw SearchParseException(error, parser.pos)
        }
        return node
    }

    private class Parser(private val raw: String) {
        var pos: Int = 0

        fun atEnd(): Boolean = pos >= raw.length
        fun skipWs() {
            while (pos < raw.length && raw[pos].isWhitespace()) pos++
        }

        fun parseOr(): SearchNode {
            var left = parseAnd()
            while (true) {
                skipWs()
                val before = pos
                if (matchKeyword("OR") || matchLiteral("||")) {
                    skipWs()
                    if (atEnd() || raw[pos] == ')') {
                        throw SearchParseException(SearchError.MISSING_OPERAND, pos)
                    }
                    left = SearchNode.Or(left, parseAnd())
                } else {
                    pos = before
                    break
                }
            }
            return left
        }

        fun parseAnd(): SearchNode {
            var left = parseNear()
            while (true) {
                skipWs()
                val before = pos
                if (matchKeyword("AND") || matchLiteral("&&")) {
                    skipWs()
                    if (atEnd() || raw[pos] == ')') {
                        throw SearchParseException(SearchError.MISSING_OPERAND, pos)
                    }
                    left = SearchNode.And(left, parseNear())
                } else if (startsOperand()) {
                    left = SearchNode.And(left, parseNear())
                } else {
                    pos = before
                    break
                }
            }
            return left
        }

        fun parseNear(): SearchNode {
            var left = parseNot()
            while (true) {
                skipWs()
                val before = pos
                if (matchKeyword("NEAR")) {
                    var distance = DEFAULT_NEAR
                    if (!atEnd() && raw[pos] == '/') {
                        pos++
                        val start = pos
                        while (!atEnd() && raw[pos].isDigit()) pos++
                        if (pos == start) throw SearchParseException(SearchError.INVALID_NEAR, pos)
                        val parsed = raw.substring(start, pos).toIntOrNull()
                        if (parsed == null || parsed !in 1..MAX_NEAR) {
                            throw SearchParseException(SearchError.INVALID_NEAR, start)
                        }
                        distance = parsed
                    }
                    skipWs()
                    if (atEnd() || raw[pos] == ')') {
                        throw SearchParseException(SearchError.MISSING_OPERAND, pos)
                    }
                    left = SearchNode.Proximity(left, parseNot(), distance)
                } else {
                    pos = before
                    break
                }
            }
            return left
        }

        fun parseNot(): SearchNode {
            skipWs()
            if (atEnd()) throw SearchParseException(SearchError.MISSING_OPERAND, pos)
            if (raw[pos] == '!') {
                pos++
                skipWs()
                if (atEnd() || raw[pos] == ')') {
                    throw SearchParseException(SearchError.MISSING_OPERAND, pos)
                }
                return SearchNode.Not(parseNot())
            }
            if (matchKeyword("NOT")) {
                skipWs()
                if (atEnd() || raw[pos] == ')') {
                    throw SearchParseException(SearchError.MISSING_OPERAND, pos)
                }
                return SearchNode.Not(parseNot())
            }
            return parsePrimary()
        }

        fun parsePrimary(): SearchNode {
            skipWs()
            if (atEnd()) throw SearchParseException(SearchError.MISSING_OPERAND, pos)
            return when (raw[pos]) {
                '(' -> parseGroup()
                '"' -> parsePhrase()
                '/' -> parseRegex()
                ')' -> throw SearchParseException(SearchError.UNEXPECTED_TOKEN, pos)
                else -> parseFieldOrTerm()
            }
        }

        private fun parseGroup(): SearchNode {
            val open = pos
            pos++
            skipWs()
            if (atEnd()) throw SearchParseException(SearchError.UNBALANCED_PAREN, open)
            if (raw[pos] == ')') throw SearchParseException(SearchError.EMPTY_GROUP, open)
            val inner = parseOr()
            skipWs()
            if (atEnd() || raw[pos] != ')') {
                throw SearchParseException(SearchError.UNBALANCED_PAREN, open)
            }
            pos++
            return inner
        }

        private fun parsePhrase(): SearchNode {
            val start = pos
            pos++ // opening quote
            val content = StringBuilder()
            var closed = false
            while (!atEnd()) {
                val ch = raw[pos]
                if (ch == '\\' && pos + 1 < raw.length) {
                    content.append(raw[pos + 1])
                    pos += 2
                    continue
                }
                if (ch == '"') {
                    pos++
                    closed = true
                    break
                }
                content.append(ch)
                pos++
            }
            if (!closed) throw SearchParseException(SearchError.UNTERMINATED_QUOTE, start)
            val words = content.trim().split(WHITESPACE).filter { it.isNotEmpty() }
            if (words.isEmpty()) throw SearchParseException(SearchError.EMPTY_PHRASE, start)
            return SearchNode.Phrase(words, start)
        }

        private fun parseRegex(): SearchNode {
            val start = pos
            pos++ // opening slash
            val pattern = StringBuilder()
            var closed = false
            while (!atEnd()) {
                val ch = raw[pos]
                if (ch == '\\' && pos + 1 < raw.length) {
                    val next = raw[pos + 1]
                    if (next == '/') pattern.append('/') else pattern.append('\\').append(next)
                    pos += 2
                    continue
                }
                if (ch == '/') {
                    pos++
                    closed = true
                    break
                }
                pattern.append(ch)
                pos++
            }
            if (!closed) throw SearchParseException(SearchError.UNTERMINATED_REGEX, start)
            if (pattern.isEmpty()) throw SearchParseException(SearchError.EMPTY_REGEX, start)
            if (pattern.length > MAX_REGEX_LENGTH) {
                throw SearchParseException(SearchError.REGEX_TOO_LONG, start)
            }
            return SearchNode.Regex(pattern.toString(), start)
        }

        private fun parseFieldOrTerm(): SearchNode {
            val start = pos
            val field = fieldAt(pos)
            if (field != null) {
                // Consume the field name and its colon (fieldAt only inspected them).
                while (pos < raw.length && raw[pos].isLetter()) pos++
                pos++ // colon
                val valueStart = pos
                while (!atEnd() && !raw[pos].isWhitespace() && raw[pos] != ')' && raw[pos] != '(' && raw[pos] != '"') {
                    pos++
                }
                val valueText = raw.substring(valueStart, pos)
                if (valueText.isEmpty()) {
                    throw SearchParseException(SearchError.MISSING_FIELD_VALUE, valueStart)
                }
                val values = valueText.split(',', '،').map { normalizeDigits(it.trim()) }
                if (values.any { it.isEmpty() }) {
                    throw SearchParseException(SearchError.MISSING_FIELD_VALUE, valueStart)
                }
                for (value in values) validateFieldValue(field, value, valueStart)
                return SearchNode.Field(field, values, start)
            }
            return parseTerm()
        }

        private fun fieldAt(from: Int): FieldName? {
            var end = from
            while (end < raw.length && raw[end].isLetter()) end++
            if (end == from || end >= raw.length || raw[end] != ':') return null
            val alias = raw.substring(from, end)
            return FieldName.fromAlias(alias)
                ?: throw SearchParseException(SearchError.UNKNOWN_FIELD, from, alias)
        }

        private fun validateFieldValue(field: FieldName, value: String, at: Int) {
            val range = NUMBER_RANGE.matchEntire(value)
            if (range != null) {
                val from = range.groupValues[1].toIntOrNull()
                val to = range.groupValues[2].toIntOrNull()
                if (from == null || to == null || from > to) {
                    throw SearchParseException(SearchError.INVALID_FIELD_VALUE, at, value)
                }
                return
            }
            if (value.all { it.isDigit() }) return
            if (field == FieldName.SURAH && value.any { it.isLetter() }) return
            throw SearchParseException(SearchError.INVALID_FIELD_VALUE, at, value)
        }

        private fun parseTerm(): SearchNode {
            val start = pos
            while (!atEnd()) {
                val ch = raw[pos]
                if (ch.isWhitespace() || ch == '(' || ch == ')' || ch == '"') break
                pos++
            }
            var text = raw.substring(start, pos)
            if (text.isEmpty()) throw SearchParseException(SearchError.UNEXPECTED_TOKEN, start)
            if (isOperatorWord(text)) throw SearchParseException(SearchError.UNEXPECTED_TOKEN, start)

            var fuzzy: Int? = null
            val tilde = text.lastIndexOf('~')
            if (tilde >= 0) {
                val suffix = text.substring(tilde + 1)
                if (suffix.isEmpty()) {
                    fuzzy = 0
                    text = text.substring(0, tilde)
                } else if (suffix.all { it.isDigit() }) {
                    val n = suffix.toIntOrNull()
                    if (n == null || n !in 1..3) {
                        throw SearchParseException(SearchError.INVALID_FUZZY, start + tilde)
                    }
                    fuzzy = n
                    text = text.substring(0, tilde)
                } else {
                    throw SearchParseException(SearchError.INVALID_FUZZY, start + tilde)
                }
            }
            if (text.isEmpty()) throw SearchParseException(SearchError.MISSING_OPERAND, start)
            val wildcard = text.any { it == '*' || it == '?' }
            return SearchNode.Term(raw = text, wildcard = wildcard, fuzzy = fuzzy, pos = start)
        }

        /** True when the next token can begin an operand (used for implicit AND). */
        private fun startsOperand(): Boolean {
            skipWs()
            if (atEnd()) return false
            val ch = raw[pos]
            if (ch == ')') return false
            if (ch == '(' || ch == '"' || ch == '/' || ch == '!') return true
            if (atKeyword("AND") || atKeyword("OR") || atKeyword("NEAR") || atKeyword("NOT")) return false
            return true
        }

        private fun atKeyword(word: String): Boolean =
            raw.regionMatches(pos, word, 0, word.length, ignoreCase = true) &&
                (pos + word.length >= raw.length || !raw[pos + word.length].isLetterOrDigit())

        fun matchKeyword(word: String): Boolean {
            if (!atKeyword(word)) return false
            pos += word.length
            return true
        }

        private fun matchLiteral(literal: String): Boolean {
            if (!raw.startsWith(literal, pos)) return false
            pos += literal.length
            return true
        }

        private fun isOperatorWord(text: String): Boolean {
            val upper = text.uppercase()
            return upper == "AND" || upper == "OR" || upper == "NEAR"
        }
    }

    private val WHITESPACE = Regex("\\s+")
    private val NUMBER_RANGE = Regex("(\\d+)-(\\d+)")

    /** Persian (۰–۹) and Arabic-Indic (٠–٩) digits → ASCII. */
    fun normalizeDigits(text: String): String {
        if (text.none { it in '\u06F0'..'\u06F9' || it in '\u0660'..'\u0669' }) return text
        val out = StringBuilder(text.length)
        for (ch in text) {
            when (ch) {
                in '\u06F0'..'\u06F9' -> out.append('0' + (ch - '\u06F0'))
                in '\u0660'..'\u0669' -> out.append('0' + (ch - '\u0660'))
                else -> out.append(ch)
            }
        }
        return out.toString()
    }
}
