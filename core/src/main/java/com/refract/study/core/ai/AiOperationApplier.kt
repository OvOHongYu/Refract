package com.refract.study.core.ai

import androidx.room.withTransaction
import com.refract.study.core.database.FolderEntity
import com.refract.study.core.database.NoteRevisionEntity
import com.refract.study.core.database.NoteTagEntity
import com.refract.study.core.database.OrganizeUndoPayload
import com.refract.study.core.database.OrganizeUndoSnapshot
import com.refract.study.core.database.RefractDatabase
import com.refract.study.core.database.TagEntity
import com.refract.study.core.database.UndoTagRef
import com.refract.study.core.database.search.NoteIndexer
import com.refract.study.core.database.search.SearchTokenizer
import com.refract.study.core.model.FolderAction
import com.refract.study.core.model.OrganizePlan
import com.refract.study.core.model.TagOrigin
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import java.util.UUID

data class AppliedOrganize(
    val opId: String,
    val appliedCount: Int,
    val summary: String,
)

class AiOperationApplier(private val db: RefractDatabase) {
    private val json = NoteIndexer.json

    /**
     * Applies an organize plan transactionally. Only notes in [selectedNoteIds] (or all when
     * null) are touched. Each note receives a revision snapshot and folder/tags before-state
     * is stored so the whole operation can be undone later without overwriting new content.
     */
    suspend fun apply(
        plan: OrganizePlan,
        selectedNoteIds: Set<Long>? = null,
    ): AppliedOrganize? {
        return db.withTransaction {
            val noteDao = db.noteDao()
            val folderDao = db.folderDao()
            val tagDao = db.tagDao()
            val noteTagDao = db.noteTagDao()
            val revisionDao = db.revisionDao()
            val aiDao = db.aiOperationDao()

            val items = plan.items.filter { selectedNoteIds == null || it.noteId in selectedNoteIds }.filter { it.hasChanges }
            if (items.isEmpty()) return@withTransaction null

            val now = System.currentTimeMillis()
            val allFolders = folderDao.getAll().toMutableList()
            val tagsByNorm = tagDao.getAll().associateBy { it.normalizedName }.toMutableMap()
            val folderByTempId = mutableMapOf<String, Long>()
            val createdFolderIds = mutableListOf<Long>()
            val createdTagIds = mutableListOf<Long>()

            // 1. Resolve or create folders proposed by the model (root-level only).
            items.filter { it.folderAction == FolderAction.MOVE_NEW && !it.newFolderTempId.isNullOrBlank() }.forEach { item ->
                val tempId = item.newFolderTempId ?: return@forEach
                if (folderByTempId.containsKey(tempId)) return@forEach
                val name = item.newFolderName?.trim().orEmpty()
                if (name.isBlank()) return@forEach
                val existingRoot = allFolders.firstOrNull { it.parentId == null && it.name.equals(name, ignoreCase = true) }
                if (existingRoot != null) {
                    folderByTempId[tempId] = existingRoot.id
                } else {
                    val sort = (allFolders.filter { it.parentId == null }.maxOfOrNull { it.sortOrder } ?: 0) + 1
                    val entity = FolderEntity(name = name, parentId = null, sortOrder = sort, createdAt = now, updatedAt = now)
                    val id = folderDao.insert(entity)
                    allFolders += entity.copy(id = id)
                    folderByTempId[tempId] = id
                    createdFolderIds += id
                }
            }

            val beforeSnapshots = mutableListOf<OrganizeUndoSnapshot>()
            val afterSnapshots = mutableListOf<OrganizeUndoSnapshot>()
            var folderChanges = 0
            var addedTags = 0
            var removedTags = 0

            items.forEach { item ->
                val entity = noteDao.getById(item.noteId) ?: return@forEach
                val beforeRels = noteTagDao.getForNote(item.noteId)
                beforeSnapshots += OrganizeUndoSnapshot(
                    noteId = item.noteId,
                    folderId = entity.folderId,
                    tags = beforeRels.map { UndoTagRef(it.tagId, it.origin) },
                )
                revisionDao.insert(
                    NoteRevisionEntity(
                        noteId = item.noteId,
                        title = entity.title,
                        blocksJson = entity.blocksJson,
                        reason = "ORGANIZE",
                        createdAt = now,
                    ),
                )
                revisionDao.prune(item.noteId, 10)

                var targetFolderId = entity.folderId
                var folderWillChange = false
                when (item.folderAction) {
                    FolderAction.KEEP -> Unit
                    FolderAction.MOVE_EXISTING -> {
                        val id = item.toFolderId
                        if (id != null && allFolders.any { it.id == id } && id != entity.folderId) {
                            targetFolderId = id
                            folderWillChange = true
                        }
                    }
                    FolderAction.MOVE_NEW -> {
                        val id = item.newFolderTempId?.let { folderByTempId[it] }
                        if (id != null && id != entity.folderId) {
                            targetFolderId = id
                            folderWillChange = true
                        }
                    }
                }
                if (folderWillChange) {
                    noteDao.updateFolder(item.noteId, targetFolderId, now)
                    folderChanges++
                }

                item.tagsToRemove.forEach { ref ->
                    noteTagDao.delete(item.noteId, ref.id)
                    removedTags++
                }
                item.tagsToAdd.forEach { add ->
                    val norm = SearchTokenizer.normalize(add.name)
                    var tag = tagsByNorm[norm]
                    if (tag == null) {
                        val insertedId = tagDao.insert(TagEntity(name = add.name, normalizedName = norm, createdAt = now))
                        if (insertedId > 0) {
                            createdTagIds += insertedId
                            tag = TagEntity(id = insertedId, name = add.name, normalizedName = norm, createdAt = now)
                        } else {
                            tag = tagDao.getByNormalizedName(norm)
                        }
                        if (tag != null) tagsByNorm[norm] = tag
                    }
                    val targetTag = tag
                    if (targetTag != null) {
                        val row = noteTagDao.insert(NoteTagEntity(item.noteId, targetTag.id, TagOrigin.AI.name, now))
                        if (row >= 0L) addedTags++
                    }
                }

                NoteIndexer.reindex(db, item.noteId)
                val afterRels = noteTagDao.getForNote(item.noteId)
                afterSnapshots += OrganizeUndoSnapshot(
                    noteId = item.noteId,
                    folderId = targetFolderId,
                    tags = afterRels.map { UndoTagRef(it.tagId, it.origin) },
                )
            }

            if (afterSnapshots.isEmpty()) return@withTransaction null

            val opId = UUID.randomUUID().toString()
            val beforePayload = OrganizeUndoPayload(beforeSnapshots, createdFolderIds, createdTagIds)
            val afterPayload = OrganizeUndoPayload(afterSnapshots, createdFolderIds, createdTagIds)
            val summary = "整理 ${afterSnapshots.size} 条 · 文件夹变更 $folderChanges · 标签 +$addedTags / −$removedTags"
            aiDao.upsert(
                com.refract.study.core.database.AiOperationEntity(
                    id = opId,
                    type = "ORGANIZE",
                    status = "APPLIED",
                    noteIdsJson = json.encodeToString(
                        ListSerializer(Long.serializer()),
                        afterSnapshots.map { it.noteId },
                    ),
                    beforeJson = json.encodeToString(OrganizeUndoPayload.serializer(), beforePayload),
                    afterJson = json.encodeToString(OrganizeUndoPayload.serializer(), afterPayload),
                    summary = summary,
                    createdAt = now,
                    appliedAt = now,
                    undoneAt = null,
                ),
            )
            AppliedOrganize(opId, afterSnapshots.size, summary)
        }
    }

    suspend fun undo(opId: String): Result<Int> = runCatching {
        db.withTransaction {
            val aiDao = db.aiOperationDao()
            val noteDao = db.noteDao()
            val folderDao = db.folderDao()
            val tagDao = db.tagDao()
            val noteTagDao = db.noteTagDao()

            val op = aiDao.getById(opId) ?: error("整理记录不存在")
            if (op.type != "ORGANIZE") error("该记录不可撤销")
            if (op.status != "APPLIED") error("这次整理已经撤销或不可撤销")
            val payload = runCatching { json.decodeFromString(OrganizeUndoPayload.serializer(), op.beforeJson) }
                .getOrElse { error("整理快照损坏，无法撤销") }
            val now = System.currentTimeMillis()
            var restored = 0

            payload.notes.forEach { snapshot ->
                val note = noteDao.getById(snapshot.noteId) ?: return@forEach
                val targetFolder = snapshot.folderId?.takeIf { folderDao.getById(it) != null }
                if (note.folderId != targetFolder) {
                    noteDao.updateFolder(snapshot.noteId, targetFolder, now)
                }
                noteTagDao.deleteAllForNote(snapshot.noteId)
                snapshot.tags.forEach { tag ->
                    if (tagDao.getById(tag.tagId) != null) {
                        noteTagDao.insert(NoteTagEntity(snapshot.noteId, tag.tagId, tag.origin, now))
                    }
                }
                NoteIndexer.reindex(db, snapshot.noteId)
                restored++
            }

            // Remove folders that this operation created and that are still empty.
            payload.createdFolderIds.forEach { folderId ->
                val folder = folderDao.getById(folderId) ?: return@forEach
                val hasNotes = noteDao.getByFolder(folderId).isNotEmpty()
                val hasChildren = folderDao.getAll().any { it.parentId == folderId }
                if (!hasNotes && !hasChildren) folderDao.delete(folder)
            }
            // Remove newly created tags only when nothing references them anymore.
            payload.createdTagIds.forEach { tagId ->
                val tag = tagDao.getById(tagId) ?: return@forEach
                if (noteTagDao.noteIdsForTag(tagId).isEmpty()) tagDao.delete(tag)
            }

            aiDao.update(op.copy(status = "UNDONE", undoneAt = now))
            restored
        }
    }
}
