package com.refract.study.core.repository

import com.refract.study.core.database.RefractDatabase
import com.refract.study.core.database.search.NoteIndexer
import com.refract.study.core.database.search.SearchTokenizer
import com.refract.study.core.database.search.SnippetBuilder
import com.refract.study.core.model.MediaKind
import com.refract.study.core.model.SearchField
import com.refract.study.core.model.SearchQuery
import com.refract.study.core.model.SearchResult
import com.refract.study.core.model.TagOrigin
import com.refract.study.core.model.TagRef
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.exp

class SearchRepository(private val db: RefractDatabase) {
    suspend fun search(query: SearchQuery): List<SearchResult> = withContext(Dispatchers.IO) {
        val rawQuery = query.text.trim()
        val terms = SearchTokenizer.queryTerms(rawQuery)
        val textSearchActive = rawQuery.isNotEmpty() && query.field != SearchField.TIME

        val allNotes = db.noteDao().getAll()
        val allNoteTags = db.noteTagDao().getAll().groupBy { it.noteId }
        val tagsById = db.tagDao().getAll().associateBy { it.id }
        val assetsByNote = db.mediaAssetDao().getAll().filter { it.kind == MediaKind.IMAGE.name }.groupBy { it.noteId }

        // Use FTS to narrow candidates, but always fall back to the full set when FTS yields
        // nothing so substring search stays correct even for edge-case tokenization.
        val ftsIds: Set<Long>? = if (textSearchActive) {
            val expression = SearchTokenizer.queryToFtsExpression(rawQuery)
            if (expression == null) null else {
                val hits = runCatching { db.ftsDao().search(expression, 240) }.getOrDefault(emptyList())
                hits.takeIf { it.isNotEmpty() }?.toSet()
            }
        } else {
            null
        }

        val now = System.currentTimeMillis()
        val results = mutableListOf<SearchResult>()
        allNotes.forEach { entity ->
            if (ftsIds != null && entity.id !in ftsIds) return@forEach
            if (query.folderId != null && entity.folderId != query.folderId) return@forEach
            if (query.fromMillis != null && entity.updatedAt < query.fromMillis) return@forEach
            if (query.toMillis != null && entity.updatedAt > query.toMillis) return@forEach

            val relTags = allNoteTags[entity.id].orEmpty()
            val tagRefs = relTags.mapNotNull { rel ->
                tagsById[rel.tagId]?.let { t ->
                    TagRef(t.id, t.name, runCatching { TagOrigin.valueOf(rel.origin) }.getOrDefault(TagOrigin.MANUAL))
                }
            }
            if (query.tagId != null && tagRefs.none { it.id == query.tagId }) return@forEach

            val tagText = tagRefs.joinToString(" ") { it.name }
            val content = NoteIndexer.decodeContent(entity.blocksJson)
            val plain = entity.plainText
            val title = entity.title

            val titleMatch = terms.isNotEmpty() && SearchTokenizer.matchesText(title, terms)
            val contentMatch = terms.isNotEmpty() && SearchTokenizer.matchesText(plain, terms)
            val tagMatch = terms.isNotEmpty() && SearchTokenizer.matchesText(tagText, terms)
            val allMatch = terms.isNotEmpty() && SearchTokenizer.matchesText("$title\n$tagText\n$plain", terms)

            val matched = mutableSetOf<SearchField>()
            val passes = when {
                query.field == SearchField.TIME -> true
                !textSearchActive -> true
                query.field == SearchField.TITLE -> titleMatch.also { if (it) matched.add(SearchField.TITLE) }
                query.field == SearchField.CONTENT -> contentMatch.also { if (it) matched.add(SearchField.CONTENT) }
                query.field == SearchField.TAG -> tagMatch.also { if (it) matched.add(SearchField.TAG) }
                else -> allMatch.also {
                    if (it) {
                        if (titleMatch) matched.add(SearchField.TITLE)
                        if (contentMatch) matched.add(SearchField.CONTENT)
                        if (tagMatch) matched.add(SearchField.TAG)
                        if (matched.isEmpty()) matched.add(SearchField.CONTENT)
                    }
                }
            }
            if (!passes) return@forEach
            if (query.field == SearchField.TIME || query.fromMillis != null || query.toMillis != null) {
                matched.add(SearchField.TIME)
            }

            val titleCount = SearchTokenizer.matchCount(title, terms)
            val tagCount = SearchTokenizer.matchCount(tagText, terms)
            val contentCount = SearchTokenizer.matchCount(plain, terms)
            var score = titleCount * 5f + tagCount * 3f + contentCount * 1.4f
            if (terms.isNotEmpty() && SearchTokenizer.normalize(title) == SearchTokenizer.normalize(rawQuery)) score += 8f
            val ageDays = ((now - entity.updatedAt).coerceAtLeast(0L)) / 86_400_000.0
            score += (exp(-ageDays / 30.0) * 0.9).toFloat()

            val baseForSnippet = when {
                plain.isNotBlank() -> plain
                tagText.isNotBlank() -> "标签：" + tagRefs.joinToString(" · ") { it.name }
                else -> title
            }
            val snippet = SnippetBuilder.build(baseForSnippet, if (textSearchActive) terms else emptyList())
            val cover = assetsByNote[entity.id]?.firstOrNull()
            results.add(
                SearchResult(
                    noteId = entity.id,
                    title = title,
                    snippet = snippet,
                    matchedFields = matched,
                    score = score,
                    updatedAt = entity.updatedAt,
                    createdAt = entity.createdAt,
                    folderId = entity.folderId,
                    tags = tagRefs,
                    blockKinds = entity.blockKinds,
                    coverPath = cover?.relativePath,
                )
            )
        }
        results.sortedWith(compareByDescending<SearchResult> { it.score }.thenByDescending { it.updatedAt })
    }
}
