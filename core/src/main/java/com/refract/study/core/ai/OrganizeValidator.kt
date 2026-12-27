package com.refract.study.core.ai

import com.refract.study.core.database.search.SearchTokenizer
import com.refract.study.core.model.FolderAction
import com.refract.study.core.model.FolderDecisionDto
import com.refract.study.core.model.NewFolderDto
import com.refract.study.core.model.NewFolderSpec
import com.refract.study.core.model.OrganizeItem
import com.refract.study.core.model.OrganizeItemDto
import com.refract.study.core.model.OrganizePlan
import com.refract.study.core.model.OrganizePlanDto
import com.refract.study.core.model.Tag
import com.refract.study.core.model.TagAdd
import com.refract.study.core.model.TagOrigin
import com.refract.study.core.model.TagRef

data class OrganizeNoteInput(
    val id: Long,
    val title: String,
    val folderId: Long?,
    val tags: List<TagRef>,
    val plainText: String,
)

/**
 * Converts untrusted LLM output into a safe, bounded plan. Every ID is checked against the
 * batch/folder/tag sets; invalid actions are dropped rather than guessed.
 */
object OrganizeValidator {
    private const val MAX_NEW_TAGS_PER_NOTE = 3
    private const val MAX_NEW_FOLDERS = 8

    fun validate(
        dto: OrganizePlanDto,
        notes: List<OrganizeNoteInput>,
        folderPaths: Map<Long, String>,
        rootFoldersByName: Map<String, Long>,
        existingTags: List<Tag>,
    ): OrganizePlan {
        val warnings = mutableListOf<String>()
        val notesById = notes.associateBy { it.id }
        val existingTagByNorm = existingTags.associateBy { it.normalizedName }

        val proposedFolders = LinkedHashMap<String, NewFolderSpec>()
        dto.newFolders.forEach { raw ->
            val spec = sanitizeNewFolder(raw) ?: return@forEach
            if (proposedFolders.size >= MAX_NEW_FOLDERS) {
                if (warnings.none { it.contains("新建文件夹过多") }) warnings.add("AI 提议新建的文件夹过多，已忽略超出部分")
                return@forEach
            }
            if (spec.tempId !in proposedFolders) proposedFolders[spec.tempId] = spec
        }

        val items = mutableListOf<OrganizeItem>()
        val seenNotes = mutableSetOf<Long>()
        val referencedFolders = LinkedHashMap<String, NewFolderSpec>()

        dto.items.forEach { raw ->
            val note = notesById[raw.noteId] ?: return@forEach
            if (!seenNotes.add(note.id)) return@forEach

            val (action, targetFolderId, targetPath, tempId, newFolderName) = resolveFolder(
                decision = raw.folder,
                note = note,
                folderPaths = folderPaths,
                rootFoldersByName = rootFoldersByName,
                proposedFolders = proposedFolders,
            )
            if (action == FolderAction.MOVE_NEW && tempId != null) {
                proposedFolders[tempId]?.let { referencedFolders[tempId] = it }
            }

            val removeRefs = raw.tags?.remove.orEmpty().mapNotNull { tagId ->
                note.tags.firstOrNull { it.id == tagId }
            }.distinctBy { it.id }
            val removeNorms = removeRefs.map { SearchTokenizer.normalize(it.name) }.toSet()

            val currentNorms = note.tags.map { SearchTokenizer.normalize(it.name) }.toSet()
            val addSeen = mutableSetOf<String>()
            val adds = mutableListOf<TagAdd>()
            raw.tags?.add.orEmpty().forEach { rawName ->
                if (adds.size >= MAX_NEW_TAGS_PER_NOTE) {
                    if (warnings.none { it.contains("单条笔记最多新增") }) warnings.add("单条笔记最多新增 $MAX_NEW_TAGS_PER_NOTE 个标签，超出部分已忽略")
                    return@forEach
                }
                val cleaned = cleanTagName(rawName) ?: return@forEach
                val norm = SearchTokenizer.normalize(cleaned)
                if (norm in currentNorms || norm in removeNorms || !addSeen.add(norm)) return@forEach
                val existing = existingTagByNorm[norm]
                adds += TagAdd(name = existing?.name ?: cleaned, existingTagId = existing?.id)
            }

            val reason = raw.reason.replace(Regex("\\s+"), " ").trim().take(40)
            val item = OrganizeItem(
                noteId = note.id,
                noteTitle = note.title,
                fromFolderId = note.folderId,
                fromFolderPath = note.folderId?.let { folderPaths[it] } ?: "未分类",
                folderAction = action,
                toFolderId = targetFolderId,
                toFolderPath = targetPath,
                newFolderTempId = tempId.takeIf { action == FolderAction.MOVE_NEW },
                newFolderName = newFolderName.takeIf { action == FolderAction.MOVE_NEW },
                tagsToAdd = adds,
                tagsToRemove = removeRefs,
                reason = reason,
                removesManualTag = removeRefs.any { it.origin == TagOrigin.MANUAL },
            )
            if (item.hasChanges) items += item
        }

        val plan = OrganizePlan(
            items = items,
            newFolders = referencedFolders.values.toList(),
            skipped = (notes.size - items.size).coerceAtLeast(0),
            warnings = warnings.distinct(),
        )
        return plan
    }

    private data class FolderResolution(
        val action: FolderAction,
        val targetFolderId: Long?,
        val targetPath: String,
        val tempId: String?,
        val newFolderName: String?,
    )

    private fun resolveFolder(
        decision: FolderDecisionDto?,
        note: OrganizeNoteInput,
        folderPaths: Map<Long, String>,
        rootFoldersByName: Map<String, Long>,
        proposedFolders: Map<String, NewFolderSpec>,
    ): FolderResolution {
        val currentPath = note.folderId?.let { folderPaths[it] } ?: "未分类"
        if (decision == null) return FolderResolution(FolderAction.KEEP, null, currentPath, null, null)
        return when (decision.mode.lowercase()) {
            "existing" -> {
                val id = decision.folderId
                if (id == null || id !in folderPaths) {
                    FolderResolution(FolderAction.KEEP, null, currentPath, null, null)
                } else if (id == note.folderId) {
                    FolderResolution(FolderAction.KEEP, null, currentPath, null, null)
                } else {
                    FolderResolution(FolderAction.MOVE_EXISTING, id, folderPaths.getValue(id), null, null)
                }
            }
            "new" -> {
                val tempId = decision.tempId
                val spec = tempId?.let { proposedFolders[it] } ?: proposedFolders.values.firstOrNull { it.tempId == tempId }
                if (spec == null) {
                    FolderResolution(FolderAction.KEEP, null, currentPath, null, null)
                } else {
                    val existingRootId = rootFoldersByName[SearchTokenizer.normalize(spec.name)]
                    if (existingRootId != null) {
                        if (existingRootId == note.folderId) FolderResolution(FolderAction.KEEP, null, currentPath, null, null)
                        else FolderResolution(FolderAction.MOVE_EXISTING, existingRootId, folderPaths[existingRootId] ?: spec.name, null, null)
                    } else {
                        FolderResolution(FolderAction.MOVE_NEW, null, spec.name, spec.tempId, spec.name)
                    }
                }
            }
            else -> FolderResolution(FolderAction.KEEP, null, currentPath, null, null)
        }
    }

    private fun sanitizeNewFolder(raw: NewFolderDto): NewFolderSpec? {
        val tempId = raw.tempId.trim()
        val name = raw.name.trim().replace(Regex("\\s+"), " ")
        if (tempId.isBlank() || tempId.length > 24) return null
        if (name.length !in 1..12) return null
        if (name.contains('/') || name.contains('\\')) return null
        return NewFolderSpec(tempId, name)
    }

    fun cleanTagName(raw: String): String? {
        val cleaned = raw.trim().trimStart('#').replace(Regex("\\s+"), " ").trim()
        if (cleaned.length !in 2..16) return null
        return cleaned
    }
}
