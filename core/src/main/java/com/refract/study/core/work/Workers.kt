package com.refract.study.core.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.refract.study.core.RefractApp
import com.refract.study.core.media.OcrMode
import com.refract.study.core.model.MediaStatus
import com.refract.study.core.network.AsrException
import kotlinx.coroutines.CancellationException

class OcrWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val noteId = inputData.getLong(WorkerKeys.NOTE_ID, -1L)
        val blockId = inputData.getString(WorkerKeys.BLOCK_ID).orEmpty()
        val assetId = inputData.getLong(WorkerKeys.ASSET_ID, -1L)
        if (noteId <= 0L || blockId.isBlank() || assetId <= 0L) return Result.failure()
        val container = (applicationContext as RefractApp).container
        val asset = container.database.mediaAssetDao().getById(assetId) ?: return Result.failure()
        val file = container.assetStore.fileFor(asset.relativePath)
        if (!file.exists()) {
            container.noteRepository.applyMediaResult(noteId, blockId, null, MediaStatus.FAILED, "图片文件不存在")
            return Result.success()
        }
        container.noteRepository.applyMediaResult(noteId, blockId, null, MediaStatus.RUNNING)
        return try {
            val result = container.ocrEngine.recognize(file, OcrMode.AUTO)
            val text = result.text.trim()
            container.noteRepository.applyMediaResult(
                noteId = noteId,
                blockId = blockId,
                newText = text,
                status = MediaStatus.SUCCEEDED,
            )
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            container.noteRepository.applyMediaResult(
                noteId = noteId,
                blockId = blockId,
                newText = null,
                status = MediaStatus.FAILED,
                error = e.message?.take(120) ?: "文字识别失败",
            )
            Result.success()
        }
    }
}

class AsrWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val noteId = inputData.getLong(WorkerKeys.NOTE_ID, -1L)
        val blockId = inputData.getString(WorkerKeys.BLOCK_ID).orEmpty()
        val assetId = inputData.getLong(WorkerKeys.ASSET_ID, -1L)
        if (noteId <= 0L || blockId.isBlank() || assetId <= 0L) return Result.failure()
        val container = (applicationContext as RefractApp).container
        val config = container.settings.asrRuntimeConfig()
        if (!config.ready) {
            container.noteRepository.applyMediaResult(noteId, blockId, null, MediaStatus.NEEDS_SETUP)
            return Result.success()
        }
        val asset = container.database.mediaAssetDao().getById(assetId) ?: return Result.failure()
        val file = container.assetStore.fileFor(asset.relativePath)
        if (!file.exists()) {
            container.noteRepository.applyMediaResult(noteId, blockId, null, MediaStatus.FAILED, "音频文件不存在")
            return Result.success()
        }
        if (file.length() > config.maxBytes) {
            val limitMb = config.maxBytes / (1024 * 1024)
            container.noteRepository.applyMediaResult(
                noteId, blockId, null, MediaStatus.FAILED, "音频超过 $limitMb MB 上限，请压缩文件或在设置中调大上限",
            )
            return Result.success()
        }
        container.noteRepository.applyMediaResult(noteId, blockId, null, MediaStatus.RUNNING)
        return try {
            val text = container.asrProvider.transcribe(config, file, asset.mime).trim()
            container.noteRepository.applyMediaResult(noteId, blockId, text, MediaStatus.SUCCEEDED)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: AsrException) {
            if (e.retryable && runAttemptCount < 3) {
                container.noteRepository.applyMediaResult(noteId, blockId, null, MediaStatus.PENDING)
                Result.retry()
            } else {
                container.noteRepository.applyMediaResult(noteId, blockId, null, MediaStatus.FAILED, e.message?.take(160) ?: "音频转写失败")
                Result.success()
            }
        } catch (e: Exception) {
            container.noteRepository.applyMediaResult(noteId, blockId, null, MediaStatus.FAILED, e.message?.take(160) ?: "音频转写失败")
            Result.success()
        }
    }
}
