package com.refract.study.core.database.search

object SnippetBuilder {
    fun build(text: String, terms: List<String>, maxChars: Int = 88): String {
        val compact = text.replace(Regex("\\s+"), " ").trim()
        if (compact.isEmpty()) return ""
        if (terms.isEmpty()) {
            return if (compact.length <= maxChars) compact else compact.take(maxChars - 1) + "…"
        }
        val lower = compact.lowercase()
        var firstIndex = -1
        var hitLen = 0
        terms.forEach { term ->
            val needle = SearchTokenizer.normalize(term)
            if (needle.isNotEmpty()) {
                val index = lower.indexOf(needle)
                if (index >= 0 && (firstIndex == -1 || index < firstIndex)) {
                    firstIndex = index
                    hitLen = needle.length
                }
            }
        }
        if (firstIndex < 0) {
            return if (compact.length <= maxChars) compact else compact.take(maxChars - 1) + "…"
        }
        val contextBefore = ((maxChars - hitLen).coerceAtLeast(20) / 2)
        var start = (firstIndex - contextBefore).coerceAtLeast(0)
        var end = (start + maxChars).coerceAtMost(compact.length)
        if (end == compact.length) start = (end - maxChars).coerceAtLeast(0)
        val prefix = if (start > 0) "…" else ""
        val suffix = if (end < compact.length) "…" else ""
        return prefix + compact.substring(start, end) + suffix
    }
}
