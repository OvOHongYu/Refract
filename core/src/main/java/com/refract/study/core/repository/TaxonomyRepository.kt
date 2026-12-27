package com.refract.study.core.repository

import androidx.room.withTransaction
import com.refract.study.core.database.FolderEntity
import com.refract.study.core.database.RefractDatabase
import com.refract.study.core.database.TagEntity
import com.refract.study.core.database.search.NoteIndexer
import com.refract.study.core.database.search.SearchTokenizer
import com.refract.study.core.model.Folder
import com.refract.study.core.model.Tag
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class TaxonomyRepository(private val db: RefractDatabase) {
    private val folderDao = db.folderDao()
    private val tagDao = db.tagDao()
    private val noteDao = db.noteDao()
    private val noteTagDao = db.noteTagDao()

    val folders: Flow<List<Folder>> = folderDao.observeAll().map { list -> list.map { it.toModel() } }
    val tags: Flow<List<Tag>> = tagDao.observeAll().map { list -> list.map { it.toModel() } }

    suspend fun createFolder(rawName: String, parentId: Long? = null): Long {
        val name = validateFolderName(rawName)
        return db.withTransaction {
            val siblings = folderDao.getAll().filter { it.parentId == parentId }
            require(siblings.none { it.name.equals(name, ignoreCase = true) }) { "同级已存在同名文件夹" }
            val now = System.currentTimeMillis()
            val sort = (siblings.maxOfOrNull { it.sortOrder } ?: 0) + 1
            folderDao.insert(FolderEntity(name = name, parentId = parentId, sortOrder = sort, createdAt = now, updatedAt = now))
        }
    }

    suspend fun renameFolder(folderId: Long, rawName: String) {
        val name = validateFolderName(rawName)
        db.withTransaction {
            val folder = folderDao.getById(folderId) ?: return@withTransaction
            val siblings = folderDao.getAll().filter { it.parentId == folder.parentId && it.id != folderId }
            require(siblings.none { it.name.equals(name, ignoreCase = true) }) { "同级已存在同名文件夹" }
            folderDao.update(folder.copy(name = name, updatedAt = System.currentTimeMillis()))
        }
    }

    suspend fun deleteFolder(folderId: Long) {
        db.withTransaction {
            val folder = folderDao.getById(folderId) ?: return@withTransaction
            val now = System.currentTimeMillis()
            // Child folders move up one level; notes become unclassified.
            folderDao.getAll().filter { it.parentId == folderId }.forEach { child ->
                folderDao.update(child.copy(parentId = folder.parentId, updatedAt = now))
            }
            noteDao.getByFolder(folderId).forEach { note ->
                noteDao.updateFolder(note.id, null, now)
                NoteIndexer.reindex(db, note.id)
            }
            folderDao.delete(folder)
        }
    }

    suspend fun deleteTag(tagId: Long) {
        db.withTransaction {
            val tag = tagDao.getById(tagId) ?: return@withTransaction
            val affectedNotes = noteTagDao.noteIdsForTag(tagId)
            tagDao.delete(tag) // note_tags rows cascade
            affectedNotes.forEach { NoteIndexer.reindex(db, it) }
        }
    }

    suspend fun renameTag(tagId: Long, rawName: String) {
        val cleaned = rawName.trim().trimStart('#').replace(Regex("\\s+"), " ").trim()
        require(cleaned.length in 2..16) { "标签需为 2–16 个字符" }
        val normalized = SearchTokenizer.normalize(cleaned)
        db.withTransaction {
            val tag = tagDao.getById(tagId) ?: return@withTransaction
            val duplicate = tagDao.getByNormalizedName(normalized)
            require(duplicate == null || duplicate.id == tagId) { "已存在同名标签" }
            val affectedNotes = noteTagDao.noteIdsForTag(tagId)
            tagDao.delete(tag)
            val newId = tagDao.insert(tag.copy(id = 0L, name = cleaned, normalizedName = normalized))
            val newTag = if (newId > 0) tagDao.getById(newId) else tagDao.getByNormalizedName(normalized)
            if (newTag != null) {
                affectedNotes.forEach { noteId ->
                    noteTagDao.insert(com.refract.study.core.database.NoteTagEntity(noteId, newTag.id, "MANUAL", System.currentTimeMillis()))
                    NoteIndexer.reindex(db, noteId)
                }
            }
        }
    }

    private fun validateFolderName(raw: String): String {
        val name = raw.trim().replace(Regex("\\s+"), " ")
        require(name.length in 1..20) { "文件夹名称需为 1–20 个字符" }
        return name
    }

    private fun FolderEntity.toModel(): Folder = Folder(id, name, parentId, sortOrder, createdAt, updatedAt)
    private fun TagEntity.toModel(): Tag = Tag(id, name, normalizedName, createdAt)
}
