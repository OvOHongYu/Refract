package com.refract.study.core.ai

import com.refract.study.core.model.AiRuntimeConfig
import com.refract.study.core.model.FolderDecisionDto
import com.refract.study.core.model.NewFolderDto
import com.refract.study.core.model.OrganizeItemDto
import com.refract.study.core.model.OrganizePlanDto
import com.refract.study.core.model.Tag
import com.refract.study.core.model.TagChangeDto
import com.refract.study.core.network.AiException
import com.refract.study.core.network.DeepSeekClient
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

class OrganizePlanner(private val client: DeepSeekClient) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun planBatch(
        config: AiRuntimeConfig,
        notes: List<OrganizeNoteInput>,
        folders: Map<Long, String>,
        existingTags: List<Tag>,
        batchIndex: Int,
        batchCount: Int,
    ): OrganizePlanDto {
        val raw = client.chatJson(
            config = config,
            systemPrompt = PromptTemplates.organizeSystem(),
            userPrompt = PromptTemplates.organizeUser(notes, folders, existingTags, batchIndex, batchCount),
            temperature = 0.2,
            maxTokens = 2048,
        )
        return parse(raw) ?: throw AiException("AI 返回的整理方案格式不正确，请重试", retryable = true)
    }

    fun parse(raw: String): OrganizePlanDto? {
        val root = runCatching { json.parseToJsonElement(raw) as? JsonObject }.getOrNull() ?: return null
        val newFolders = (root["newFolders"] as? JsonArray).orEmpty().mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val tempId = obj.string("tempId") ?: return@mapNotNull null
            val name = obj.string("name") ?: return@mapNotNull null
            NewFolderDto(tempId = tempId, name = name)
        }
        val items = (root["items"] as? JsonArray).orEmpty().mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val noteId = obj.long("noteId") ?: return@mapNotNull null
            val folder = (obj["folder"] as? JsonObject)?.let { f ->
                FolderDecisionDto(
                    mode = f.string("mode") ?: "keep",
                    folderId = f.long("folderId"),
                    tempId = f.string("tempId"),
                )
            }
            val tags = (obj["tags"] as? JsonObject)?.let { t ->
                val add = (t["add"] as? JsonArray).orEmpty().mapNotNull { it.primitiveString()?.takeIf { s -> s.isNotBlank() } }
                val remove = (t["remove"] as? JsonArray).orEmpty().mapNotNull { it.asLongOrNull() }
                TagChangeDto(add = add, remove = remove)
            }
            OrganizeItemDto(
                noteId = noteId,
                folder = folder,
                tags = tags,
                reason = obj.string("reason").orEmpty(),
            )
        }
        return OrganizePlanDto(newFolders = newFolders, items = items)
    }

    private fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content

    private fun JsonObject.long(key: String): Long? = (this[key] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content?.trim()?.toLongOrNull()

    private fun JsonElement.primitiveString(): String? =
        (this as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content

    private fun JsonElement.asLongOrNull(): Long? {
        val p = this as? JsonPrimitive ?: return null
        if (p is JsonNull) return null
        return p.content.trim().toLongOrNull()
    }
}
