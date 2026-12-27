package com.refract.study.core.ai

import com.refract.study.core.model.AiRuntimeConfig
import com.refract.study.core.model.NoteBlock
import com.refract.study.core.model.PolishStyle
import com.refract.study.core.network.AiException
import com.refract.study.core.network.DeepSeekClient
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

class PolishPlanner(private val client: DeepSeekClient) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun revise(
        config: AiRuntimeConfig,
        blocks: List<NoteBlock>,
        style: PolishStyle,
        instruction: String,
    ): Map<String, String> {
        val raw = client.chatJson(
            config = config,
            systemPrompt = PromptTemplates.polishSystem(),
            userPrompt = PromptTemplates.polishUser(blocks, style, instruction),
            temperature = 0.35,
            maxTokens = 3200,
        )
        return parse(raw, blocks.map { it.id }.toSet())
            ?: throw AiException("AI 返回的润色结果格式不正确，请重试", retryable = true)
    }

    fun parse(raw: String, allowedIds: Set<String>): Map<String, String>? {
        val root = runCatching { json.parseToJsonElement(raw) as? JsonObject }.getOrNull() ?: return null
        val array = root["blocks"] as? JsonArray ?: return null
        val result = LinkedHashMap<String, String>()
        array.forEach { element ->
            val obj = element as? JsonObject ?: return@forEach
            val id = (obj["id"] as? JsonPrimitive)?.content ?: return@forEach
            val text = (obj["text"] as? JsonPrimitive)?.content ?: return@forEach
            if (id in allowedIds && text.isNotBlank()) result[id] = text
        }
        return result
    }
}
