package com.refract.study.core.database.search

import java.text.Normalizer
import java.util.Locale

/**
 * Chinese-friendly tokenizer for the FTS4 index.
 *
 * CJK runs are emitted as an interleaved sequence of unigrams and bigrams, e.g.
 *   磨砂玻璃 -> "磨 磨砂 砂 砂玻 玻 玻璃 璃"
 * so that a phrase query matches exact runs, a single character still matches, and Latin
 * words support prefix search. No external native tokenizer is required.
 */
object SearchTokenizer {
    data class Run(val text: String, val cjk: Boolean)

    fun normalize(input: String): String =
        Normalizer.normalize(input, Normalizer.Form.NFKC)
            .lowercase(Locale.ROOT)
            .replace(Regex("\\s+"), " ")
            .trim()

    fun indexTokens(input: String): String {
        val normalized = normalize(input)
        if (normalized.isBlank()) return ""
        return splitRuns(normalized).joinToString(" ") { run ->
            if (run.cjk) cjkSequence(run.text).joinToString(" ") else run.text
        }
    }

    fun queryTerms(query: String): List<String> =
        normalize(query).split(' ').map { it.trim() }.filter { it.isNotEmpty() }

    fun queryToFtsExpression(query: String): String? {
        val normalized = normalize(query)
        if (normalized.isBlank()) return null
        val terms = normalized.split(' ').filter { it.isNotBlank() }
        val expressions = terms.mapNotNull { termExpression(it) }
        if (expressions.isEmpty()) return null
        // FTS4's default (standard) query syntax uses whitespace between terms as implicit AND.
        // The explicit "AND" operator is only recognized by the enhanced syntax, so avoid it.
        return expressions.joinToString(" ")
    }

    private fun termExpression(term: String): String? {
        val runs = splitRuns(term)
        if (runs.isEmpty()) return null
        val pieces = runs.mapNotNull { run ->
            if (run.cjk) {
                if (run.text.length == 1) {
                    escapeToken(run.text)
                } else {
                    "\"" + cjkSequence(run.text).joinToString(" ") { escapeToken(it) } + "\""
                }
            } else {
                val cleaned = run.text.filter { it.isLetterOrDigit() || it == '_' }
                if (cleaned.isBlank()) null else cleaned + "*"
            }
        }
        if (pieces.isEmpty()) return null
        return pieces.joinToString(" ")
    }

    private fun escapeToken(token: String): String =
        if (token.any { it.isWhitespace() || it == '"' || it == '*' || it == '(' || it == ')' || it == ':' }) {
            "\"" + token.replace("\"", "\"\"") + "\""
        } else {
            token
        }

    private fun cjkSequence(text: String): List<String> {
        val chars = text.toList()
        if (chars.isEmpty()) return emptyList()
        val out = ArrayList<String>(chars.size * 2 - 1)
        for (i in chars.indices) {
            out.add(chars[i].toString())
            if (i + 1 < chars.size) out.add(chars[i].toString() + chars[i + 1].toString())
        }
        return out
    }

    fun splitRuns(input: String): List<Run> {
        if (input.isEmpty()) return emptyList()
        val runs = mutableListOf<Run>()
        val current = StringBuilder()
        var currentCjk: Boolean? = null
        fun flush() {
            if (current.isNotEmpty() && currentCjk != null) {
                runs.add(Run(current.toString(), currentCjk == true))
                current.clear()
            }
        }
        var i = 0
        while (i < input.length) {
            val cp = input.codePointAt(i)
            val charCount = Character.charCount(cp)
            val piece = input.substring(i, i + charCount)
            val isCjk = isCjk(cp)
            val isSpace = Character.isWhitespace(cp)
            val isWord = Character.isLetterOrDigit(cp) || cp == '_'.code
            when {
                isSpace -> flush().also { currentCjk = null }
                isCjk -> {
                    if (currentCjk == false) flush()
                    currentCjk = true
                    current.append(piece)
                }
                isWord -> {
                    if (currentCjk == true) flush()
                    currentCjk = false
                    current.append(piece)
                }
                else -> {
                    flush()
                    currentCjk = null
                }
            }
            i += charCount
        }
        flush()
        return runs
    }

    private fun isCjk(codePoint: Int): Boolean {
        val script = Character.UnicodeScript.of(codePoint)
        return script == Character.UnicodeScript.HAN ||
            script == Character.UnicodeScript.HIRAGANA ||
            script == Character.UnicodeScript.KATAKANA ||
            script == Character.UnicodeScript.HANGUL
    }

    /** Substring-based field matcher used after FTS candidate retrieval and as fallback. */
    fun matchesText(fieldText: String, terms: List<String>): Boolean {
        if (terms.isEmpty()) return true
        val haystack = normalize(fieldText)
        return terms.all { term -> haystack.contains(normalize(term)) }
    }

    fun matchCount(fieldText: String, terms: List<String>): Int {
        if (terms.isEmpty()) return 0
        val haystack = normalize(fieldText)
        return terms.sumOf { term -> countOccurrences(haystack, normalize(term)) }
    }

    private fun countOccurrences(haystack: String, needle: String): Int {
        if (needle.isEmpty()) return 0
        var count = 0
        var index = haystack.indexOf(needle)
        while (index >= 0) {
            count++
            index = haystack.indexOf(needle, index + needle.length)
        }
        return count
    }
}
