package com.refract.study.core.repository

import android.content.Context
import android.net.Uri
import com.refract.study.core.database.MediaAssetEntity
import com.refract.study.core.database.RefractDatabase
import com.refract.study.core.media.AssetStore
import com.refract.study.core.model.BlockFactory
import com.refract.study.core.model.BlockType
import com.refract.study.core.model.MediaAsset
import com.refract.study.core.model.MediaKind
import com.refract.study.core.model.MediaStatus
import com.refract.study.core.model.NoteBlock
import com.refract.study.core.model.NoteSource
import com.refract.study.core.work.WorkScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class MediaRepository(
    context: Context,
    private val db: RefractDatabase,
    private val assetStore: AssetStore,
    private val workScheduler: WorkScheduler,
    private val noteRepository: NoteRepository,
) {
    private val appContext = context.applicationContext
    private val mediaDao = db.mediaAssetDao()

    suspend fun importImage(noteId: Long, blockId: String, uri: Uri): MediaAsset {
        val stored = withContext(Dispatchers.IO) { assetStore.importImage(noteId, uri) }
        return insertAsset(noteId, blockId, MediaKind.IMAGE, stored)
    }

    suspend fun importAudio(noteId: Long, blockId: String, uri: Uri): MediaAsset {
        val stored = withContext(Dispatchers.IO) { assetStore.importAudio(noteId, uri) }
        return insertAsset(noteId, blockId, MediaKind.AUDIO, stored)
    }

    suspend fun importRecordedAudio(noteId: Long, blockId: String, tempFile: File, durationMs: Long?): MediaAsset {
        val stored = withContext(Dispatchers.IO) { assetStore.acceptRecordedAudio(noteId, tempFile, durationMs) }
        return insertAsset(noteId, blockId, MediaKind.AUDIO, stored)
    }

    private suspend fun insertAsset(noteId: Long, blockId: String, kind: MediaKind, stored: com.refract.study.core.media.StoredFile): MediaAsset {
        val entity = MediaAssetEntity(
            noteId = noteId,
            blockId = blockId,
            kind = kind.name,
            relativePath = stored.relativePath,
            mime = stored.mime,
            bytes = stored.bytes,
            durationMs = stored.durationMs,
            width = stored.width,
            height = stored.height,
            originalName = stored.originalName,
            sha256 = stored.sha256,
            createdAt = System.currentTimeMillis(),
        )
        val id = mediaDao.insert(entity)
        return entity.copy(id = id).toModel()
    }

    fun enqueueOcr(noteId: Long, blockId: String, assetId: Long) = workScheduler.enqueueOcr(noteId, blockId, assetId)

    fun enqueueAsr(noteId: Long, blockId: String, assetId: Long) = workScheduler.enqueueAsr(noteId, blockId, assetId)

    suspend fun retryOcr(noteId: Long, blockId: String, assetId: Long) {
        noteRepository.applyMediaResult(noteId, blockId, null, MediaStatus.PENDING)
        workScheduler.enqueueOcr(noteId, blockId, assetId)
    }

    suspend fun retryAsr(noteId: Long, blockId: String, assetId: Long) {
        noteRepository.applyMediaResult(noteId, blockId, null, MediaStatus.PENDING)
        workScheduler.enqueueAsr(noteId, blockId, assetId)
    }

    /** Convenience flow used by the library "add images" shortcut. */
    suspend fun createImageNote(uris: List<Uri>, folderId: Long? = null): Long {
        require(uris.isNotEmpty()) { "请选择图片" }
        val noteId = noteRepository.createNote(listOf(BlockFactory.text(BlockType.PARAGRAPH, "")), folderId, NoteSource.EDITOR)
        val blocks = mutableListOf<NoteBlock>()
        uris.forEach { uri ->
            val blockId = BlockFactory.newId()
            val asset = importImage(noteId, blockId, uri)
            blocks += NoteBlock(
                id = blockId,
                type = BlockType.IMAGE,
                assetId = asset.id,
                mediaStatus = MediaStatus.PENDING,
            )
            enqueueOcr(noteId, blockId, asset.id)
        }
        noteRepository.saveNote(noteId, "", true, blocks)
        return noteId
    }

    suspend fun createAudioNote(uri: Uri, folderId: Long? = null): Long {
        val noteId = noteRepository.createNote(listOf(BlockFactory.text(BlockType.PARAGRAPH, "")), folderId, NoteSource.EDITOR)
        val blockId = BlockFactory.newId()
        val asset = importAudio(noteId, blockId, uri)
        val block = NoteBlock(
            id = blockId,
            type = BlockType.AUDIO,
            assetId = asset.id,
            mediaStatus = MediaStatus.PENDING,
            durationMs = asset.durationMs,
        )
        noteRepository.saveNote(noteId, "", true, listOf(block))
        enqueueAsr(noteId, blockId, asset.id)
        return noteId
    }

    /** Used by QuickCaptureActivity: creates an unclassified note from text/images/recorded audio. */
    suspend fun saveQuickCapture(
        text: String,
        imageUris: List<Uri>,
        recordedTemp: File?,
        recordedDurationMs: Long?,
        tags: List<String>,
    ): Long {
        val cleaned = text.trim()
        val textBlock = BlockFactory.text(BlockType.PARAGRAPH, cleaned)
        val noteId = noteRepository.createNote(listOf(textBlock), folderId = null, source = NoteSource.QUICK_CAPTURE)
        val blocks = mutableListOf<NoteBlock>()
        if (cleaned.isNotEmpty()) blocks += textBlock
        imageUris.forEach { uri ->
            val blockId = BlockFactory.newId()
            val asset = importImage(noteId, blockId, uri)
            blocks += NoteBlock(
                id = blockId,
                type = BlockType.IMAGE,
                assetId = asset.id,
                mediaStatus = MediaStatus.PENDING,
                durationMs = null,
            )
            enqueueOcr(noteId, blockId, asset.id)
        }
        if (recordedTemp != null && recordedTemp.exists()) {
            val blockId = BlockFactory.newId()
            val asset = importRecordedAudio(noteId, blockId, recordedTemp, recordedDurationMs)
            blocks += NoteBlock(
                id = blockId,
                type = BlockType.AUDIO,
                assetId = asset.id,
                mediaStatus = MediaStatus.PENDING,
                durationMs = asset.durationMs,
            )
            enqueueAsr(noteId, blockId, asset.id)
        }
        if (blocks.isEmpty()) blocks += BlockFactory.text(BlockType.PARAGRAPH, "")
        noteRepository.saveNote(noteId, "", true, blocks)
        tags.forEach { tag ->
            runCatching { noteRepository.addTag(noteId, tag) }
        }
        return noteId
    }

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
