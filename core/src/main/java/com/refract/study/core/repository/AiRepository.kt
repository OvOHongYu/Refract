package com.refract.study.core.repository

import com.refract.study.core.AppMessages
import com.refract.study.core.ai.AiOperationApplier
import com.refract.study.core.ai.OrganizeNoteInput
import com.refract.study.core.ai.OrganizePlanner
import com.refract.study.core.ai.OrganizeValidator
import com.refract.study.core.ai.PolishPlanner
import com.refract.study.core.database.AiOperationEntity
import com.refract.study.core.database.RefractDatabase
import com.refract.study.core.database.search.NoteIndexer
import com.refract.study.core.database.search.SearchTokenizer
import com.refract.study.core.datastore.SettingsRepository
import com.refract.study.core.model.AiOperationRecord
import com.refract.study.core.model.AiRuntimeConfig
import com.refract.study.core.model.AppliedOrganizeResult
import com.refract.study.core.model.NoteBlock
import com.refract.study.core.model.OrganizePlan
import com.refract.study.core.model.OrganizeRunResult
import com.refract.study.core.model.PolishResult
import com.refract.study.core.model.PolishStyle
import com.refract.study.core.model.TagOrigin
import com.refract.study.core.model.TagRef
import com.refract.study.core.model.isTextBearing
import com.refract.study.core.model.pathsById
import com.refract.study.core.network.AiException
import com.refract.study.core.network.DeepSeekClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer

class AiRepository(
    private val db: RefractDatabase,
    private val settings: SettingsRepository,
    private val client: DeepSeekClient,
    private val planner: OrganizePlanner,
    private val polisher: PolishPlanner,
    private val applier: AiOperationApplier,
    private val messages: AppMessages,
) {
    private val json = NoteIndexer.json

    val organizeHistory: Flow<List<AiOperationRecord>> =
        db.aiOperationDao().observeByType("ORGANIZE").map { list -> list.map { it.toRecord() } }

    val allHistory: Flow<List<AiOperationRecord>> =
        db.aiOperationDao().observeAll().map { list -> list.map { it.toRecord() } }

    suspend fun runOrganize(
        noteIds: Collection<Long>,
        autoApply: Boolean,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): OrganizeRunResult {
        val config = settings.aiRuntimeConfig()
        if (!config.ready) {
            return OrganizeRunResult.NeedsSetup("请先在设置中配置 DeepSeek API Key 并同意发送笔记文本")
        }
        val ids = noteIds.distinct()
        if (ids.isEmpty()) return OrganizeRunResult.Empty("没有需要整理的笔记")

        val noteDao = db.noteDao()
        val folderModels = db.folderDao().getAll().map { com.refract.study.core.model.Folder(it.id, it.name, it.parentId, it.sortOrder, it.createdAt, it.updatedAt) }
        val folderPaths = folderModels.pathsById()
        val rootFoldersByName = folderModels.filter { it.parentId == null }.associate { SearchTokenizer.normalize(it.name) to it.id }
        val existingTags = db.tagDao().getAll().map { com.refract.study.core.model.Tag(it.id, it.name, it.normalizedName, it.createdAt) }
        val tagsById = existingTags.associateBy { it.id }
        val relsByNote = db.noteTagDao().getAll().groupBy { it.noteId }

        val inputs = ids.mapNotNull { id ->
            val entity = noteDao.getById(id) ?: return@mapNotNull null
            val refs = relsByNote[id].orEmpty().mapNotNull { rel ->
                tagsById[rel.tagId]?.let { t ->
                    TagRef(t.id, t.name, runCatching { TagOrigin.valueOf(rel.origin) }.getOrDefault(TagOrigin.MANUAL))
                }
            }
            OrganizeNoteInput(
                id = entity.id,
                title = entity.title,
                folderId = entity.folderId,
                tags = refs,
                plainText = entity.plainText,
            )
        }
        if (inputs.isEmpty()) return OrganizeRunResult.Empty("没有需要整理的笔记")

        val chunks = inputs.chunked(8)
        val mergedItems = mutableListOf<com.refract.study.core.model.OrganizeItem>()
        val mergedNewFolders = LinkedHashMap<String, com.refract.study.core.model.NewFolderSpec>()
        val warnings = mutableListOf<String>()
        var totalSkipped = 0
        var failedBatches = 0
        var firstError = ""
        var needsSetupMessage: String? = null

        for ((index, chunk) in chunks.withIndex()) {
            if (needsSetupMessage != null) break
            onProgress(index, chunks.size)
            var dto: com.refract.study.core.model.OrganizePlanDto? = null
            var lastError: Throwable? = null
            for (attempt in 0 until 2) {
                try {
                    dto = planner.planBatch(config, chunk, folderPaths, existingTags, index, chunks.size)
                    break
                } catch (e: CancellationException) {
                    throw e
                } catch (e: AiException) {
                    lastError = e
                    if (e.needsSetup) {
                        needsSetupMessage = e.message ?: "请先配置 DeepSeek"
                        break
                    }
                    if (!e.retryable) break
                } catch (e: Exception) {
                    lastError = e
                }
            }
            if (needsSetupMessage != null) break
            val parsed = dto
            if (parsed == null) {
                failedBatches++
                if (firstError.isBlank()) firstError = lastError?.message ?: "AI 整理失败，请重试"
                continue
            }
            val batchPlan = OrganizeValidator.validate(parsed, chunk, folderPaths, rootFoldersByName, existingTags)
            mergedItems += batchPlan.items
            batchPlan.newFolders.forEach { spec -> mergedNewFolders.putIfAbsent(spec.tempId, spec) }
            warnings += batchPlan.warnings
            totalSkipped += batchPlan.skipped
        }

        onProgress(chunks.size, chunks.size)
        if (needsSetupMessage != null) return OrganizeRunResult.NeedsSetup(needsSetupMessage!!)
        if (failedBatches >= chunks.size) {
            return OrganizeRunResult.Error(firstError.ifBlank { "AI 整理失败，请检查网络或配置后重试" })
        }
        if (failedBatches > 0) warnings.add("$failedBatches 个批次请求失败，已保留其余批次结果")
        if (mergedItems.isEmpty()) {
            return OrganizeRunResult.Empty("AI 没有找到需要调整的内容" + if (warnings.isNotEmpty()) "（${warnings.first()}）" else "")
        }

        val plan = OrganizePlan(
            items = mergedItems,
            newFolders = mergedNewFolders.values.filter { spec -> mergedItems.any { it.folderAction == com.refract.study.core.model.FolderAction.MOVE_NEW && it.newFolderTempId == spec.tempId } },
            skipped = totalSkipped,
            warnings = warnings.distinct(),
        )

        if (autoApply && !plan.requiresManualTagConfirm) {
            val applied = applier.apply(plan, null)
                ?: return OrganizeRunResult.Empty("没有需要应用的变更")
            messages.show("已整理 ${applied.appliedCount} 条笔记", undoOpId = applied.opId)
            return OrganizeRunResult.Applied(applied.opId, plan)
        }
        return OrganizeRunResult.Preview(plan)
    }

    suspend fun applyPreview(plan: OrganizePlan, selectedNoteIds: Set<Long>): Result<AppliedOrganizeResult> = runCatching {
        val applied = applier.apply(plan, selectedNoteIds) ?: error("所选笔记没有可应用的变更")
        messages.show("已整理 ${applied.appliedCount} 条笔记", undoOpId = applied.opId)
        AppliedOrganizeResult(applied.opId, applied.appliedCount, applied.summary)
    }

    suspend fun undo(opId: String): Result<Int> = applier.undo(opId)

    suspend fun polish(
        noteId: Long,
        blockIds: Collection<String>?,
        style: PolishStyle,
        instruction: String,
    ): PolishResult {
        val config = settings.aiRuntimeConfig()
        if (!config.ready) {
            return PolishResult.NeedsSetup("请先在设置中配置 DeepSeek API Key 并同意发送笔记文本")
        }
        val entity = db.noteDao().getById(noteId) ?: return PolishResult.Error("笔记不存在")
        val blocks = NoteIndexer.decodeContent(entity.blocksJson).blocks
        val wanted = blockIds?.toSet()
        val candidates = blocks.filter { block ->
            block.isTextBearing() && block.text.isNotBlank() && (wanted.isNullOrEmpty() || block.id in wanted)
        }
        if (candidates.isEmpty()) return PolishResult.Error("没有可润色的文本")

        val chunks = mutableListOf<MutableList<NoteBlock>>()
        var current = mutableListOf<NoteBlock>()
        var chars = 0
        candidates.forEach { block ->
            if (current.isNotEmpty() && chars + block.text.length > 3500) {
                chunks += current
                current = mutableListOf()
                chars = 0
            }
            current += block
            chars += block.text.length
        }
        if (current.isNotEmpty()) chunks += current

        val revisions = LinkedHashMap<String, String>()
        chunks.forEachIndexed { index, chunk ->
            val result = reviseChunkWithRetry(config, chunk, style, instruction, index + 1, chunks.size)
            when (result) {
                is PolishResult.Success -> revisions.putAll(result.revisions)
                is PolishResult.NeedsSetup -> return result
                is PolishResult.Error -> return result
            }
        }
        if (revisions.isEmpty()) return PolishResult.Error("AI 没有返回可用的润色结果，请重试")
        return PolishResult.Success(revisions)
    }

    private suspend fun reviseChunkWithRetry(
        config: AiRuntimeConfig,
        chunk: List<NoteBlock>,
        style: PolishStyle,
        instruction: String,
        index: Int,
        total: Int,
    ): PolishResult {
        var lastError: Throwable? = null
        for (attempt in 0 until 2) {
            try {
                val revised = polisher.revise(config, chunk, style, instruction)
                if (revised.isNotEmpty()) return PolishResult.Success(revised)
                lastError = AiException("AI 返回的润色结果为空", retryable = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: AiException) {
                if (e.needsSetup) return PolishResult.NeedsSetup(e.message ?: "请先配置 DeepSeek")
                lastError = e
                if (!e.retryable) break
            } catch (e: Exception) {
                lastError = e
            }
        }
        val prefix = if (total > 1) "第 $index/$total 段润色失败：" else ""
        return PolishResult.Error(prefix + (lastError?.message ?: "AI 润色失败，请重试"))
    }

    suspend fun testAiConnection(baseUrl: String, model: String, apiKeyInput: String?, consent: Boolean): Result<String> {
        val stored = settings.aiRuntimeConfig().apiKey
        val key = apiKeyInput?.trim()?.takeIf { it.isNotEmpty() } ?: stored
        val config = AiRuntimeConfig(baseUrl = baseUrl.trim(), model = model.trim(), apiKey = key, consent = consent)
        return client.testConnection(config)
    }

    suspend fun operation(id: String): AiOperationRecord? = db.aiOperationDao().getById(id)?.toRecord()

    private fun AiOperationEntity.toRecord(): AiOperationRecord {
        val count = runCatching {
            json.decodeFromString(ListSerializer(Long.serializer()), noteIdsJson).size
        }.getOrDefault(0)
        return AiOperationRecord(
            id = id,
            type = type,
            status = status,
            noteCount = count,
            summary = summary,
            createdAt = createdAt,
            appliedAt = appliedAt,
            undoneAt = undoneAt,
        )
    }
}
