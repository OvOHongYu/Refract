package com.refract.study.core.model

import kotlinx.serialization.Serializable

enum class FolderAction { KEEP, MOVE_EXISTING, MOVE_NEW }

data class TagAdd(val name: String, val existingTagId: Long?)

data class NewFolderSpec(val tempId: String, val name: String)

data class OrganizeItem(
    val noteId: Long,
    val noteTitle: String,
    val fromFolderId: Long?,
    val fromFolderPath: String,
    val folderAction: FolderAction,
    val toFolderId: Long?,
    val toFolderPath: String,
    val newFolderTempId: String?,
    val newFolderName: String?,
    val tagsToAdd: List<TagAdd>,
    val tagsToRemove: List<TagRef>,
    val reason: String,
    val removesManualTag: Boolean,
) {
    val changesFolder: Boolean get() = folderAction != FolderAction.KEEP
    val hasChanges: Boolean get() = changesFolder || tagsToAdd.isNotEmpty() || tagsToRemove.isNotEmpty()
}

data class OrganizePlan(
    val items: List<OrganizeItem>,
    val newFolders: List<NewFolderSpec> = emptyList(),
    val skipped: Int = 0,
    val warnings: List<String> = emptyList(),
) {
    val requiresManualTagConfirm: Boolean = items.any { it.removesManualTag }
    val changedNoteCount: Int get() = items.size
    val addedTagCount: Int get() = items.sumOf { it.tagsToAdd.size }
    val removedTagCount: Int get() = items.sumOf { it.tagsToRemove.size }
}

sealed interface OrganizeRunResult {
    data class Applied(val opId: String, val plan: OrganizePlan) : OrganizeRunResult
    data class Preview(val plan: OrganizePlan) : OrganizeRunResult
    data class NeedsSetup(val message: String) : OrganizeRunResult
    data class Error(val message: String) : OrganizeRunResult
    data class Empty(val message: String) : OrganizeRunResult
}

data class PendingOrganizeResult(
    val plan: OrganizePlan,
    val noteIds: List<Long>,
)

data class AppliedOrganizeResult(
    val opId: String,
    val appliedCount: Int,
    val summary: String,
)

enum class PolishStyle(val label: String, val hint: String) {
    LIGHT("轻润色", "保持原意与语气，只修正语病、标点与不通顺表达"),
    CONCISE("精简", "压缩冗余表达，保留关键信息与逻辑关系"),
    ACADEMIC("学术", "改为严谨、客观的学术书面语，术语准确、句式清晰"),
    RESTRUCTURE("逻辑重组", "重组句间与段内逻辑，使论证顺序更清晰，可调整句子顺序"),
}

sealed interface PolishResult {
    data class Success(val revisions: Map<String, String>, val usageText: String = "") : PolishResult
    data class NeedsSetup(val message: String) : PolishResult
    data class Error(val message: String) : PolishResult
}

data class AiOperationRecord(
    val id: String,
    val type: String,
    val status: String,
    val noteCount: Int,
    val summary: String,
    val createdAt: Long,
    val appliedAt: Long?,
    val undoneAt: Long?,
)

@Serializable
data class OrganizePlanDto(
    val newFolders: List<NewFolderDto> = emptyList(),
    val items: List<OrganizeItemDto> = emptyList(),
)

@Serializable
data class NewFolderDto(
    val tempId: String = "",
    val name: String = "",
)

@Serializable
data class OrganizeItemDto(
    val noteId: Long = 0L,
    val folder: FolderDecisionDto? = null,
    val tags: TagChangeDto? = null,
    val reason: String = "",
)

@Serializable
data class FolderDecisionDto(
    val mode: String = "keep",
    val folderId: Long? = null,
    val tempId: String? = null,
)

@Serializable
data class TagChangeDto(
    val add: List<String> = emptyList(),
    val remove: List<Long> = emptyList(),
)

@Serializable
data class PolishResponseDto(
    val blocks: List<RevisedBlockDto> = emptyList(),
)

@Serializable
data class RevisedBlockDto(
    val id: String = "",
    val text: String = "",
)
