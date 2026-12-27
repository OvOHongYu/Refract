package com.refract.study.core.work

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

object WorkerKeys {
    const val NOTE_ID = "noteId"
    const val BLOCK_ID = "blockId"
    const val ASSET_ID = "assetId"
}

class WorkScheduler(context: Context) {
    private val appContext = context.applicationContext
    private val workManager: WorkManager get() = WorkManager.getInstance(appContext)

    fun enqueueOcr(noteId: Long, blockId: String, assetId: Long) {
        val request = OneTimeWorkRequestBuilder<OcrWorker>()
            .setInputData(workDataOf(WorkerKeys.NOTE_ID to noteId, WorkerKeys.BLOCK_ID to blockId, WorkerKeys.ASSET_ID to assetId))
            .addTag("ocr")
            .build()
        workManager.enqueueUniqueWork("ocr-$assetId", ExistingWorkPolicy.REPLACE, request)
    }

    fun enqueueAsr(noteId: Long, blockId: String, assetId: Long) {
        val request = OneTimeWorkRequestBuilder<AsrWorker>()
            .setInputData(workDataOf(WorkerKeys.NOTE_ID to noteId, WorkerKeys.BLOCK_ID to blockId, WorkerKeys.ASSET_ID to assetId))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .addTag("asr")
            .build()
        workManager.enqueueUniqueWork("asr-$assetId", ExistingWorkPolicy.REPLACE, request)
    }
}
