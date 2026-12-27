package com.refract.study.core.database.search

import com.refract.study.core.database.NoteFtsEntity
import com.refract.study.core.database.RefractDatabase
import com.refract.study.core.model.NoteContent
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object NoteIndexer {
    val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    fun decodeContent(raw: String?): NoteContent {
        if (raw.isNullOrBlank()) return NoteContent()
        return runCatching { json.decodeFromString<NoteContent>(raw) }.getOrDefault(NoteContent())
    }

    fun encodeContent(content: NoteContent): String = json.encodeToString(content)

    suspend fun reindex(db: RefractDatabase, noteId: Long) {
        val note = db.noteDao().getById(noteId) ?: run {
            db.ftsDao().delete(noteId)
            return
        }
        val tagIds = db.noteTagDao().getForNote(noteId).map { it.tagId }.toSet()
        val tags = if (tagIds.isEmpty()) emptyList() else db.tagDao().getAll().filter { it.id in tagIds }
        val entity = NoteFtsEntity(
            noteId = noteId,
            titleTokens = SearchTokenizer.indexTokens(note.title),
            tagTokens = SearchTokenizer.indexTokens(tags.joinToString(" ") { it.name }),
            contentTokens = SearchTokenizer.indexTokens(note.plainText),
        )
        db.ftsDao().upsert(entity)
    }
}
