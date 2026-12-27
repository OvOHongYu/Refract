package com.refract.study.core.model

import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
enum class BlockType {
    PARAGRAPH, HEADING1, HEADING2, HEADING3, CHECKLIST, QUOTE, CODE, CALLOUT, DIVIDER, IMAGE, AUDIO
}

@Serializable
enum class MediaStatus { PENDING, RUNNING, SUCCEEDED, FAILED, NEEDS_SETUP }

@Serializable
enum class InlineStyle { BOLD, ITALIC, HIGHLIGHT, CODE }

@Serializable
data class InlineMark(val start: Int, val end: Int, val style: InlineStyle)

@Serializable
data class NoteBlock(
    val id: String,
    val type: BlockType = BlockType.PARAGRAPH,
    val text: String = "",
    val checked: Boolean? = null,
    val assetId: Long? = null,
    val mediaStatus: MediaStatus? = null,
    val error: String? = null,
    val durationMs: Long? = null,
)

@Serializable
data class NoteContent(
    val schema: Int = 1,
    val blocks: List<NoteBlock> = emptyList(),
)

enum class TagOrigin { MANUAL, AI }

enum class MediaKind { IMAGE, AUDIO }

enum class NoteSource { EDITOR, QUICK_CAPTURE, SHARED }

data class TagRef(val id: Long, val name: String, val origin: TagOrigin = TagOrigin.MANUAL)

data class HeadingRef(val blockId: String, val level: Int, val text: String)

data class Folder(
    val id: Long,
    val name: String,
    val parentId: Long?,
    val sortOrder: Int,
    val createdAt: Long,
    val updatedAt: Long,
)

data class Tag(
    val id: Long,
    val name: String,
    val normalizedName: String,
    val createdAt: Long,
)

data class MediaAsset(
    val id: Long,
    val noteId: Long,
    val blockId: String,
    val kind: MediaKind,
    val relativePath: String,
    val mime: String,
    val bytes: Long,
    val durationMs: Long? = null,
    val width: Int? = null,
    val height: Int? = null,
    val originalName: String = "",
    val sha256: String = "",
    val createdAt: Long,
)

data class Note(
    val id: Long,
    val title: String,
    val titleAuto: Boolean,
    val blocks: List<NoteBlock>,
    val plainText: String,
    val excerpt: String,
    val blockKinds: Int,
    val folderId: Long?,
    val source: NoteSource,
    val pinned: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val version: Int,
) {
    val tagIds: List<Long> get() = emptyList()
}

data class NoteSummary(
    val id: Long,
    val title: String,
    val titleAuto: Boolean,
    val excerpt: String,
    val blockKinds: Int,
    val folderId: Long?,
    val source: NoteSource,
    val pinned: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val tags: List<TagRef>,
    val headings: List<HeadingRef>,
    val coverAssetId: Long?,
    val coverPath: String?,
    val hasAudio: Boolean,
    val mediaRunning: Boolean,
)

data class NoteDetail(
    val note: Note,
    val tags: List<TagRef>,
    val assets: Map<Long, MediaAsset>,
)

fun NoteSummary.hasBlockKind(bit: Int): Boolean = (blockKinds and bit) != 0

data class FolderNode(
    val folder: Folder,
    val children: List<FolderNode> = emptyList(),
)

object BlockKinds {
    const val TEXT = 1
    const val CHECKLIST = 2
    const val IMAGE = 4
    const val AUDIO = 8
    const val HEADING = 16

    fun of(blocks: List<NoteBlock>): Int {
        var mask = 0
        blocks.forEach { block ->
            when (block.type) {
                BlockType.PARAGRAPH, BlockType.QUOTE, BlockType.CODE, BlockType.CALLOUT -> mask = mask or TEXT
                BlockType.CHECKLIST -> mask = mask or TEXT or CHECKLIST
                BlockType.DIVIDER -> Unit
                BlockType.IMAGE -> mask = mask or IMAGE
                BlockType.AUDIO -> mask = mask or AUDIO
                BlockType.HEADING1, BlockType.HEADING2, BlockType.HEADING3 -> mask = mask or TEXT or HEADING
            }
        }
        return mask
    }
}

object BlockFactory {
    fun newId(): String = UUID.randomUUID().toString()

    fun text(
        type: BlockType = BlockType.PARAGRAPH,
        text: String = "",
        checked: Boolean? = if (type == BlockType.CHECKLIST) false else null,
    ): NoteBlock = NoteBlock(id = newId(), type = type, text = text, checked = checked)

    fun image(assetId: Long, text: String = "", status: MediaStatus = MediaStatus.PENDING): NoteBlock =
        NoteBlock(id = newId(), type = BlockType.IMAGE, assetId = assetId, mediaStatus = status, text = text)

    fun audio(assetId: Long, durationMs: Long? = null, status: MediaStatus = MediaStatus.PENDING): NoteBlock =
        NoteBlock(id = newId(), type = BlockType.AUDIO, assetId = assetId, durationMs = durationMs, mediaStatus = status)
}

fun NoteBlock.isTextBearing(): Boolean = type in setOf(
    BlockType.PARAGRAPH, BlockType.HEADING1, BlockType.HEADING2, BlockType.HEADING3,
    BlockType.CHECKLIST, BlockType.QUOTE, BlockType.CODE, BlockType.CALLOUT,
)

fun NoteBlock.isHeading(): Boolean = type in setOf(BlockType.HEADING1, BlockType.HEADING2, BlockType.HEADING3)

fun BlockType.headingLevel(): Int? = when (this) {
    BlockType.HEADING1 -> 1
    BlockType.HEADING2 -> 2
    BlockType.HEADING3 -> 3
    else -> null
}

fun NoteContent.plainText(): String = blocks.joinToString("\n") { block ->
    when (block.type) {
        BlockType.DIVIDER -> ""
        else -> block.text.trim()
    }
}.replace(Regex("\\n{3,}"), "\n\n").trim()

fun NoteContent.excerpt(maxChars: Int = 140): String {
    val base = blocks.firstOrNull { it.type != BlockType.DIVIDER && it.text.isNotBlank() }?.text?.trim().orEmpty()
    val compact = base.replace(Regex("\\s+"), " ")
    return if (compact.length <= maxChars) compact else compact.take(maxChars - 1) + "…"
}

fun NoteContent.headings(): List<HeadingRef> = blocks.mapNotNull { block ->
    val level = block.type.headingLevel()
    if (level != null && block.text.isNotBlank()) HeadingRef(block.id, level, block.text.trim()) else null
}

fun NoteContent.deriveTitle(): String? {
    val heading = blocks.firstOrNull { it.isHeading() && it.text.isNotBlank() }?.text?.trim()
    val firstText = blocks.firstOrNull { it.isTextBearing() && it.text.isNotBlank() }?.text?.trim()
        ?: blocks.firstOrNull { it.text.isNotBlank() }?.text?.trim()
    val firstLine = firstText?.lineSequence()?.firstOrNull()?.trim()
    val raw = (heading ?: firstLine).orEmpty()
    if (raw.isBlank()) return null
    return if (raw.length <= 36) raw else raw.take(35) + "…"
}

fun List<Folder>.buildTree(): List<FolderNode> {
    val byParent = groupBy { it.parentId }
    fun build(parentId: Long?): List<FolderNode> =
        byParent[parentId].orEmpty().sortedWith(compareBy<Folder> { it.sortOrder }.thenBy { it.name })
            .map { folder -> FolderNode(folder, build(folder.id)) }
    return build(null)
}

fun List<Folder>.pathsById(): Map<Long, String> {
    val byId = associateBy { it.id }
    fun path(folder: Folder, guard: Int = 0): String {
        if (guard > 32) return folder.name
        val parent = folder.parentId?.let { byId[it] }
        return if (parent == null) folder.name else path(parent, guard + 1) + " / " + folder.name
    }
    return map { it.id to path(it) }.toMap()
}

fun List<Folder>.descendantIds(rootId: Long): Set<Long> {
    val result = mutableSetOf(rootId)
    var changed = true
    while (changed) {
        changed = false
        forEach { folder ->
            if (folder.parentId != null && folder.parentId in result && result.add(folder.id)) changed = true
        }
    }
    return result
}
