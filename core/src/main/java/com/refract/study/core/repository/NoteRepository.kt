package com.refract.study.core.repository

import androidx.room.withTransaction
import com.refract.study.core.database.MediaAssetEntity
import com.refract.study.core.database.NoteEntity
import com.refract.study.core.database.NoteRevisionEntity
import com.refract.study.core.database.NoteTagEntity
import com.refract.study.core.database.RefractDatabase
import com.refract.study.core.database.search.NoteIndexer
import com.refract.study.core.database.search.SearchTokenizer
import com.refract.study.core.media.AssetStore
import com.refract.study.core.model.BlockFactory
import com.refract.study.core.model.BlockKinds
import com.refract.study.core.model.BlockType
import com.refract.study.core.model.Folder
import com.refract.study.core.model.MediaAsset
import com.refract.study.core.model.MediaKind
import com.refract.study.core.model.MediaStatus
import com.refract.study.core.model.Note
import com.refract.study.core.model.NoteBlock
import com.refract.study.core.model.NoteContent
import com.refract.study.core.model.NoteDetail
import com.refract.study.core.model.NoteSource
import com.refract.study.core.model.NoteSummary
import com.refract.study.core.model.Tag
import com.refract.study.core.model.TagOrigin
import com.refract.study.core.model.TagRef
import com.refract.study.core.model.deriveTitle
import com.refract.study.core.model.excerpt
import com.refract.study.core.model.headings
import com.refract.study.core.model.plainText
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

class NoteRepository(
    private val db: RefractDatabase,
    private val assetStore: AssetStore,
) {
    private val noteDao = db.noteDao()
    private val ftsDao = db.ftsDao()
    private val noteTagDao = db.noteTagDao()
    private val tagDao = db.tagDao()
    private val mediaDao = db.mediaAssetDao()
    private val revisionDao = db.revisionDao()

    /** All notes projected for library / views, automatically kept in sync with tags and media. */
    val summaries: Flow<List<NoteSummary>> = combine(
        noteDao.observeAll(),
        noteTagDao.observeAll(),
        tagDao.observeAll(),
        mediaDao.observeAll(),
    ) { notes, noteTags, tags, assets ->
        val tagsById = tags.associateBy { it.id }
        val noteTagsByNote = noteTags.groupBy { it.noteId }
        val assetsByNote = assets.groupBy { it.noteId }
        notes.map { entity ->
            val content = NoteIndexer.decodeContent(entity.blocksJson)
            val refs = noteTagsByNote[entity.id].orEmpty().mapNotNull { rel ->
                tagsById[rel.tagId]?.let { TagRef(it.id, it.name, runCatching { TagOrigin.valueOf(rel.origin) }.getOrDefault(TagOrigin.MANUAL)) }
            }.sortedBy { it.name.lowercase() }
            val noteAssets = assetsByNote[entity.id].orEmpty()
            val cover = noteAssets.firstOrNull { it.kind == MediaKind.IMAGE.name }
            NoteSummary(
                id = entity.id,
                title = entity.title,
                titleAuto = entity.titleAuto,
                excerpt = entity.excerpt,
                blockKinds = entity.blockKinds,
                folderId = entity.folderId,
                source = runCatching { NoteSource.valueOf(entity.source) }.getOrDefault(NoteSource.EDITOR),
                pinned = entity.pinned,
                createdAt = entity.createdAt,
                updatedAt = entity.updatedAt,
                tags = refs,
                headings = content.headings(),
                coverAssetId = cover?.id,
                coverPath = cover?.relativePath,
                hasAudio = noteAssets.any { it.kind == MediaKind.AUDIO.name },
                mediaRunning = content.blocks.any {
                    it.type in setOf(BlockType.IMAGE, BlockType.AUDIO) &&
                        (it.mediaStatus == MediaStatus.PENDING || it.mediaStatus == MediaStatus.RUNNING)
                },
            )
        }
    }

    fun observeNote(noteId: Long): Flow<NoteDetail?> = combine(
        noteDao.observeById(noteId),
        noteTagDao.observeAll(),
        tagDao.observeAll(),
        mediaDao.observeAll(),
    ) { note, noteTags, tags, assets ->
        if (note == null) return@combine null
        val tagsById = tags.associateBy { it.id }
        val refs = noteTags.filter { it.noteId == noteId }.mapNotNull { rel ->
            tagsById[rel.tagId]?.let { TagRef(it.id, it.name, runCatching { TagOrigin.valueOf(rel.origin) }.getOrDefault(TagOrigin.MANUAL)) }
        }.sortedBy { it.name.lowercase() }
        NoteDetail(
            note = note.toModel(),
            tags = refs,
            assets = assets.filter { it.noteId == noteId }.associate { it.id to it.toModel() },
        )
    }

    suspend fun createNote(
        initialBlocks: List<NoteBlock> = listOf(BlockFactory.text()),
        folderId: Long? = null,
        source: NoteSource = NoteSource.EDITOR,
        manualTitle: String? = null,
    ): Long {
        val blocks = initialBlocks.ifEmpty { listOf(BlockFactory.text()) }
        val content = NoteContent(blocks = blocks)
        val auto = manualTitle.isNullOrBlank()
        val title = manualTitle?.trim()?.takeIf { it.isNotEmpty() } ?: content.deriveTitle() ?: "未命名笔记"
        val now = System.currentTimeMillis()
        val entity = NoteEntity(
            title = title,
            titleAuto = auto,
            blocksJson = NoteIndexer.encodeContent(content),
            plainText = content.plainText(),
            excerpt = content.excerpt(),
            blockKinds = BlockKinds.of(blocks),
            folderId = folderId,
            source = source.name,
            pinned = false,
            createdAt = now,
            updatedAt = now,
            version = 1,
        )
        return db.withTransaction {
            val id = noteDao.insert(entity)
            NoteIndexer.reindex(db, id)
            id
        }
    }

    suspend fun saveNote(
        noteId: Long,
        title: String,
        titleAuto: Boolean,
        blocks: List<NoteBlock>,
        revisionReason: String? = null,
    ): Boolean {
        return db.withTransaction {
            val existing = noteDao.getById(noteId) ?: return@withTransaction false
            val now = System.currentTimeMillis()
            val content = NoteContent(blocks = blocks)
            if (revisionReason != null) {
                revisionDao.insert(
                    NoteRevisionEntity(
                        noteId = noteId,
                        title = existing.title,
                        blocksJson = existing.blocksJson,
                        reason = revisionReason,
                        createdAt = now,
                    ),
                )
                revisionDao.prune(noteId, 10)
            }
            val fallbackTitle = if (existing.source == NoteSource.QUICK_CAPTURE.name) {
                "速记 · " + java.text.SimpleDateFormat("MM-dd", java.util.Locale.getDefault()).format(java.util.Date(existing.createdAt))
            } else {
                "未命名笔记"
            }
            val finalTitle = title.trim().takeIf { it.isNotEmpty() } ?: content.deriveTitle() ?: when {
                existing.title.isNotBlank() && existing.title != "未命名笔记" -> existing.title
                else -> fallbackTitle
            }
            val updated = existing.copy(
                title = finalTitle,
                titleAuto = titleAuto,
                blocksJson = NoteIndexer.encodeContent(content),
                plainText = content.plainText(),
                excerpt = content.excerpt(),
                blockKinds = BlockKinds.of(blocks),
                updatedAt = now,
                version = existing.version + 1,
            )
            noteDao.update(updated)
            NoteIndexer.reindex(db, noteId)
            true
        }
    }

    /**
     * Applies an OCR/ASR result without clobbering concurrent user edits. Generated text is only
     * written while the block is still empty, so "改为手写" or earlier manual input always wins.
     */
    suspend fun applyMediaResult(
        noteId: Long,
        blockId: String,
        newText: String?,
        status: MediaStatus,
        error: String? = null,
        durationMs: Long? = null,
        updateText: Boolean = true,
    ) {
        db.withTransaction {
            val entity = noteDao.getById(noteId) ?: return@withTransaction
            val content = NoteIndexer.decodeContent(entity.blocksJson)
            var changed = false
            val blocks = content.blocks.map { block ->
                if (block.id != blockId || (block.type != BlockType.IMAGE && block.type != BlockType.AUDIO)) {
                    block
                } else {
                    changed = true
                    val shouldWrite = updateText && newText != null && block.text.isBlank()
                    block.copy(
                        text = if (shouldWrite) newText!! else block.text,
                        mediaStatus = status,
                        error = error?.takeIf { status == MediaStatus.FAILED || status == MediaStatus.NEEDS_SETUP },
                        durationMs = durationMs ?: block.durationMs,
                    )
                }
            }
            if (!changed) return@withTransaction
            val updatedContent = content.copy(blocks = blocks)
            var title = entity.title
            val titleAuto = entity.titleAuto
            if (titleAuto) {
                updatedContent.deriveTitle()?.let { title = it }
            }
            val now = System.currentTimeMillis()
            val updated = entity.copy(
                title = title,
                titleAuto = titleAuto,
                blocksJson = NoteIndexer.encodeContent(updatedContent),
                plainText = updatedContent.plainText(),
                excerpt = updatedContent.excerpt(),
                blockKinds = BlockKinds.of(blocks),
                updatedAt = now,
                version = entity.version + 1,
            )
            noteDao.update(updated)
            NoteIndexer.reindex(db, noteId)
        }
    }

    suspend fun moveNotes(noteIds: Collection<Long>, folderId: Long?) {
        if (noteIds.isEmpty()) return
        val now = System.currentTimeMillis()
        db.withTransaction {
            noteIds.forEach { noteId ->
                noteDao.updateFolder(noteId, folderId, now)
                NoteIndexer.reindex(db, noteId)
            }
        }
    }

    suspend fun deleteNotes(noteIds: Collection<Long>) {
        if (noteIds.isEmpty()) return
        val ids = noteIds.toList()
        val assets = db.withTransaction {
            val collected = mediaDao.getForNotes(ids)
            ids.forEach { id ->
                ftsDao.delete(id)
                noteDao.deleteById(id)
            }
            collected
        }
        assets.forEach { assetStore.delete(it.relativePath) }
        ids.forEach { assetStore.deleteNoteDirectory(it) }
    }

    suspend fun addTag(noteId: Long, rawName: String, origin: TagOrigin = TagOrigin.MANUAL): TagRef? {
        val cleaned = cleanTagName(rawName) ?: return null
        return db.withTransaction {
            val note = noteDao.getById(noteId) ?: return@withTransaction null
            val tag = ensureTag(cleaned)
            val existing = noteTagDao.getForNote(noteId).firstOrNull { it.tagId == tag.id }
            if (existing != null) {
                if (origin == TagOrigin.MANUAL && existing.origin != TagOrigin.MANUAL.name) {
                    noteTagDao.delete(noteId, tag.id)
                    noteTagDao.insert(NoteTagEntity(noteId, tag.id, origin.name, System.currentTimeMillis()))
                }
            } else {
                noteTagDao.insert(NoteTagEntity(noteId, tag.id, origin.name, System.currentTimeMillis()))
            }
            NoteIndexer.reindex(db, noteId)
            TagRef(tag.id, tag.name, origin)
        }.also {
            // Keep the note's updatedAt untouched by tag-only operations inside editor.
            if (it == null) Unit
        }
    }

    suspend fun removeTag(noteId: Long, tagId: Long) {
        db.withTransaction {
            noteTagDao.delete(noteId, tagId)
            NoteIndexer.reindex(db, noteId)
        }
    }

    suspend fun addTagToNotes(noteIds: Collection<Long>, rawName: String) {
        val cleaned = cleanTagName(rawName) ?: return
        db.withTransaction {
            val tag = ensureTag(cleaned)
            val now = System.currentTimeMillis()
            noteIds.forEach { noteId ->
                noteTagDao.insert(NoteTagEntity(noteId, tag.id, TagOrigin.MANUAL.name, now))
                NoteIndexer.reindex(db, noteId)
            }
        }
    }

    suspend fun removeTagFromNotes(noteIds: Collection<Long>, tagId: Long) {
        db.withTransaction {
            noteIds.forEach { noteId ->
                noteTagDao.delete(noteId, tagId)
                NoteIndexer.reindex(db, noteId)
            }
        }
    }

    suspend fun rebuildAllFts() {
        db.withTransaction {
            ftsDao.clear()
            noteDao.observeAll().first().forEach { NoteIndexer.reindex(db, it.id) }
        }
    }

    suspend fun ensureTag(rawName: String): com.refract.study.core.database.TagEntity {
        val cleaned = cleanTagName(rawName) ?: error("标签需为 2–16 个字符")
        val normalized = SearchTokenizer.normalize(cleaned)
        tagDao.getByNormalizedName(normalized)?.let { return it }
        val now = System.currentTimeMillis()
        val id = tagDao.insert(com.refract.study.core.database.TagEntity(name = cleaned, normalizedName = normalized, createdAt = now))
        if (id > 0) return tagDao.getById(id)!!
        return tagDao.getByNormalizedName(normalized) ?: error("无法创建标签")
    }

    suspend fun seedWelcome(folderId: Long?, tagNames: List<String>) {
        val blocks = listOf(
            BlockFactory.text(BlockType.HEADING1, "欢迎来到折光"),
            BlockFactory.text(BlockType.PARAGRAPH, "把零散的想法收进同一束光里。写下文字、插入图片或录一段音频，剩下的交给本地 OCR 与 AI 整理。"),
            BlockFactory.text(BlockType.CALLOUT, "小提示：所有笔记默认只保存在这台设备上；AI 与音频转写仅在你主动触发时，发送完成任务所需的文本或音频。"),
            BlockFactory.text(BlockType.HEADING2, "可以试试"),
            BlockFactory.text(BlockType.CHECKLIST, "插入一张图片，自动提取图片里的文字", false),
            BlockFactory.text(BlockType.CHECKLIST, "长按任意笔记多选，使用「整理」让 AI 归类并调整标签", false),
            BlockFactory.text(BlockType.CHECKLIST, "在设置中配置 DeepSeek 与音频转写", false),
            BlockFactory.text(BlockType.CHECKLIST, "按 Home 离开应用，从贴边悬浮球快速记录", false),
            BlockFactory.text(BlockType.CHECKLIST, "进入「专注」，导入视频、Live2D 或 Spine 作为循环背景", false),
            BlockFactory.text(BlockType.QUOTE, "光穿过棱镜，才看见它原本包含的所有颜色。"),
        )
        val id = createNote(blocks, folderId = folderId, source = NoteSource.EDITOR)
        tagNames.forEach { addTag(id, it, TagOrigin.MANUAL) }
        // Re-saving keeps the auto title aligned with the first heading.
        saveNote(id, "欢迎来到折光", titleAuto = true, blocks = blocks)
    }

    fun cleanTagName(raw: String): String? {
        val cleaned = raw.trim().trimStart('#').replace(Regex("\\s+"), " ").trim()
        if (cleaned.length !in 2..16) return null
        return cleaned
    }

    private fun NoteEntity.toModel(): Note = Note(
        id = id,
        title = title,
        titleAuto = titleAuto,
        blocks = NoteIndexer.decodeContent(blocksJson).blocks,
        plainText = plainText,
        excerpt = excerpt,
        blockKinds = blockKinds,
        folderId = folderId,
        source = runCatching { NoteSource.valueOf(source) }.getOrDefault(NoteSource.EDITOR),
        pinned = pinned,
        createdAt = createdAt,
        updatedAt = updatedAt,
        version = version,
    )

    private fun MediaAssetEntity.toModel(): MediaAsset = MediaAsset(
        id = id,
        noteId = noteId,
        blockId = blockId,
        kind = runCatching { MediaKind.valueOf(kind) }.getOrDefault(MediaKind.IMAGE),
        relativePath = relativePath,
        mime = mime,
        bytes = bytes,
        durationMs = durationMs,
        width = width,
        height = height,
        originalName = originalName,
        sha256 = sha256,
        createdAt = createdAt,
    )
}
