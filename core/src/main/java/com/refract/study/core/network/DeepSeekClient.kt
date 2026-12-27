package com.refract.study.core.network

import com.refract.study.core.model.AiRuntimeConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

class AiException(
    message: String,
    val retryable: Boolean = false,
    val needsSetup: Boolean = false,
) : Exception(message)

class DeepSeekClient(
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build(),
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val mediaType = "application/json; charset=utf-8".toMediaType()

    fun validateConfig(config: AiRuntimeConfig) {
        if (!config.consent) throw AiException("请先在设置中同意将笔记文本发送给 AI 服务", needsSetup = true)
        if (config.apiKey.isBlank()) throw AiException("尚未配置 DeepSeek API Key", needsSetup = true)
        if (config.baseUrl.isBlank() || config.model.isBlank()) throw AiException("DeepSeek 接口地址或模型名称为空", needsSetup = true)
        val url = config.baseUrl.trim().lowercase()
        if (!url.startsWith("https://") && !url.startsWith("http://localhost") && !url.startsWith("http://127.0.0.1")) {
            throw AiException("接口地址必须使用 HTTPS", needsSetup = true)
        }
    }

    suspend fun chatJson(
        config: AiRuntimeConfig,
        systemPrompt: String,
        userPrompt: String,
        temperature: Double = 0.2,
        maxTokens: Int = 2048,
    ): String = withContext(Dispatchers.IO) {
        validateConfig(config)
        val body = buildJsonObject {
            put("model", config.model)
            put("temperature", temperature)
            put("max_tokens", maxTokens)
            put("stream", false)
            put("response_format", buildJsonObject { put("type", "json_object") })
            put("messages", buildJsonArray {
                add(buildJsonObject { put("role", "system"); put("content", systemPrompt) })
                add(buildJsonObject { put("role", "user"); put("content", userPrompt) })
            })
        }.toString()
        val url = config.baseUrl.trim().trimEnd('/') + "/chat/completions"
        val request = runCatching {
            Request.Builder()
                .url(url)
                .header("Authorization", "Bearer ${config.apiKey}")
                .header("Content-Type", "application/json")
                .post(body.toRequestBody(mediaType))
                .build()
        }.getOrElse { throw AiException("DeepSeek 接口地址无效，请检查设置", needsSetup = true) }

        val (code, responseBody) = try {
            http.newCall(request).execute().use { response ->
                response.code to response.body?.string().orEmpty()
            }
        } catch (e: IOException) {
            throw AiException("网络连接失败，请检查网络后重试", retryable = true)
        }

        if (code !in 200..299) {
            val apiMessage = runCatching {
                json.parseToJsonElement(responseBody).jsonObject["error"]?.jsonObject?.get("message")?.jsonPrimitive?.content
            }.getOrNull()
            val friendly = when (code) {
                401 -> "DeepSeek API Key 无效或已过期"
                402 -> "DeepSeek 账户余额不足"
                429 -> "请求过于频繁或额度不足，请稍后重试"
                in 500..599 -> "DeepSeek 服务暂时不可用，请稍后重试"
                else -> "DeepSeek 请求失败（$code）" + (apiMessage?.let { "：$it" } ?: "")
            }
            throw AiException(friendly, retryable = code == 429 || code >= 500)
        }

        val content = runCatching {
            json.parseToJsonElement(responseBody).jsonObject["choices"]!!
                .jsonArray[0].jsonObject["message"]!!.jsonObject["content"]!!.jsonPrimitive.content
        }.getOrElse { throw AiException("DeepSeek 返回内容无法解析，请重试", retryable = true) }

        extractJsonObject(content) ?: throw AiException("AI 没有返回有效的 JSON，请重试", retryable = true)
    }

    suspend fun testConnection(config: AiRuntimeConfig): Result<String> = runCatching {
        chatJson(
            config = config,
            systemPrompt = "You are a connectivity probe. Reply with a JSON object only, containing key json.",
            userPrompt = "Return exactly {\"ok\":true} and nothing else in JSON.",
            temperature = 0.0,
            maxTokens = 24,
        )
        "连接成功"
    }.recoverCatching { e -> throw e }

    private fun extractJsonObject(raw: String): String? {
        var text = raw.trim()
        if (text.startsWith("```")) {
            text = text.removePrefix("```json").removePrefix("```JSON").removePrefix("```").removeSuffix("```").trim()
        }
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return text.substring(start, end + 1)
    }
}

class AsrException(
    message: String,
    val retryable: Boolean = false,
) : Exception(message)

class AsrClient(
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(90, TimeUnit.SECONDS)
        .build(),
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    /**
     * OpenAI-compatible transcription endpoint. [baseUrl] is expected to include the version
     * segment, e.g. https://api.example.com/v1. Returns the plain transcript text.
     */
    suspend fun transcribe(
        baseUrl: String,
        apiKey: String,
        model: String,
        language: String,
        file: java.io.File,
        mime: String,
    ): String = withContext(Dispatchers.IO) {
        val root = baseUrl.trim().trimEnd('/')
        if (root.isBlank() || !root.startsWith("https://") && !root.startsWith("http://localhost") && !root.startsWith("http://127.0.0.1")) {
            throw AsrException("转写接口地址无效，请使用 HTTPS 的 OpenAI 兼容地址（含 /v1）", retryable = false)
        }
        if (apiKey.isBlank() || model.isBlank()) throw AsrException("尚未配置音频转写服务", retryable = false)
        val url = root + "/audio/transcriptions"
        val mimeType = runCatching { mime.toMediaType() }.getOrNull()
        val multipart = okhttp3.MultipartBody.Builder()
            .setType(okhttp3.MultipartBody.FORM)
            .addFormDataPart("file", file.name, file.asRequestBody(mimeType))
            .addFormDataPart("model", model)
            .addFormDataPart("response_format", "json")
            .apply {
                val lang = language.trim()
                if (lang.isNotBlank() && lang != "auto") addFormDataPart("language", lang)
            }
            .build()
        val request = runCatching {
            Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $apiKey")
                .post(multipart)
                .build()
        }.getOrElse { throw AsrException("转写接口地址无效，请检查设置", retryable = false) }
        val (code, body) = try {
            http.newCall(request).execute().use { it.code to it.body?.string().orEmpty() }
        } catch (e: IOException) {
            throw AsrException("网络连接失败，音频转写将在恢复网络后重试", retryable = true)
        }
        if (code !in 200..299) {
            val apiMessage = runCatching {
                json.parseToJsonElement(body).jsonObject["error"]?.let { err ->
                    if (err is JsonObject) err["message"]?.jsonPrimitive?.content else err.jsonPrimitive.content
                }
            }.getOrNull()
            val msg = when (code) {
                401, 403 -> "转写服务鉴权失败，请检查 API Key"
                413 -> "音频文件超过转写服务大小限制"
                429 -> "转写请求过于频繁，请稍后重试"
                in 500..599 -> "转写服务暂时不可用，将自动重试"
                else -> "转写请求失败（$code）" + (apiMessage?.let { "：$it" } ?: "")
            }
            throw AsrException(msg, retryable = code == 429 || code >= 500)
        }
        runCatching {
            val element = json.parseToJsonElement(body).jsonObject
            element["text"]?.jsonPrimitive?.content.orEmpty()
        }.getOrElse { throw AsrException("转写服务返回内容无法解析", retryable = false) }
    }
}
