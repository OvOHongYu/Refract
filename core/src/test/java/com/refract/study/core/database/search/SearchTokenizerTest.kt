package com.refract.study.core.database.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchTokenizerTest {
    @Test
    fun cjkRunIndexesInterleavedUnigramsAndBigrams() {
        assertEquals("磨 磨砂 砂 砂玻 玻 玻璃 璃", SearchTokenizer.indexTokens("磨砂玻璃"))
    }

    @Test
    fun singleChineseCharacterUsesUnigram() {
        assertEquals("玻", SearchTokenizer.queryToFtsExpression("玻"))
    }

    @Test
    fun multiCharacterChineseTermUsesExactPhrase() {
        assertEquals("\"磨 磨砂 砂 砂玻 玻 玻璃 璃\"", SearchTokenizer.queryToFtsExpression("磨砂玻璃"))
    }

    @Test
    fun multipleTermsAreCombinedWithImplicitAndUsingWhitespace() {
        val expression = SearchTokenizer.queryToFtsExpression("磨砂 玻璃")
        // FTS4 standard query syntax: whitespace means AND; the literal "AND" keyword is not parsed.
        assertEquals("\"磨 磨砂 砂\" \"玻 玻璃 璃\"", expression)
        assertFalse(expression!!.contains("AND"))
    }

    @Test
    fun latinTermsUsePrefixSearchAndMixWithCjkPhrases() {
        val expression = SearchTokenizer.queryToFtsExpression("ML 模型")
        assertEquals("ml* \"模 模型 型\"", expression)
    }

    @Test
    fun normalizationHandlesFullWidthAndWhitespace() {
        assertEquals("deepseek 模型", SearchTokenizer.normalize("  ＤｅｅｐＳｅｅｋ   模型  "))
        assertEquals("", SearchTokenizer.indexTokens("   ，。！  "))
        assertNull(SearchTokenizer.queryToFtsExpression("   "))
        assertNull(SearchTokenizer.queryToFtsExpression("，。！"))
    }

    @Test
    fun fieldMatcherRequiresEveryTerm() {
        val text = "贝叶斯方法与期末复习"
        assertTrue(SearchTokenizer.matchesText(text, listOf("贝叶斯", "复习")))
        assertFalse(SearchTokenizer.matchesText(text, listOf("贝叶斯", "线性代数")))
        assertTrue(SearchTokenizer.matchesText("DeepSeek API 笔记", listOf("deepseek", "api")))
    }

    @Test
    fun matchCountCountsOverlappingOccurrences() {
        assertEquals(2, SearchTokenizer.matchCount("复习 复习", listOf("复习")))
        assertEquals(0, SearchTokenizer.matchCount("线性代数", listOf("复习")))
    }
}
