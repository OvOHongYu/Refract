package com.refract.study.core.model

enum class SearchField(val label: String) {
    ALL("全部"),
    TITLE("名称"),
    CONTENT("内容"),
    TAG("标签"),
    TIME("时间"),
}

data class SearchQuery(
    val text: String = "",
    val field: SearchField = SearchField.ALL,
    val fromMillis: Long? = null,
    val toMillis: Long? = null,
    val tagId: Long? = null,
    val folderId: Long? = null,
)

data class SearchResult(
    val noteId: Long,
    val title: String,
    val snippet: String,
    val matchedFields: Set<SearchField>,
    val score: Float,
    val updatedAt: Long,
    val createdAt: Long,
    val folderId: Long?,
    val tags: List<TagRef>,
    val blockKinds: Int,
    val coverPath: String?,
)

data class UserPreferences(
    val themePack: String = "MIST",
    val reduceMotion: Boolean = false,
    val transitionEnabled: Boolean = true,
    val haptics: Boolean = true,
    val seedDemoDone: Boolean = false,
    val aiConsent: Boolean = false,
    val aiBaseUrl: String = "https://api.deepseek.com",
    val aiModel: String = "deepseek-chat",
    val asrBaseUrl: String = "",
    val asrModel: String = "whisper-1",
    val asrLanguage: String = "auto",
    val asrMaxBytes: Long = 20L * 1024L * 1024L,
    val bubbleEnabled: Boolean = true,
    val bubbleSuppressDuringFocus: Boolean = true,
    val bubbleSide: Int = 1,
    val bubbleYFraction: Float = 0.56f,
    val lastPresetId: String = BuiltInPresets.CLASSIC,
    val lastSceneId: String = BuiltInScenes.GLASS,
    val recentSearches: List<String> = emptyList(),
)

data class AiConfigView(
    val baseUrl: String,
    val model: String,
    val hasKey: Boolean,
    val keyHint: String,
    val consent: Boolean,
) {
    val ready: Boolean get() = hasKey && consent && baseUrl.isNotBlank() && model.isNotBlank()
}

data class AsrConfigView(
    val baseUrl: String,
    val model: String,
    val hasKey: Boolean,
    val keyHint: String,
    val language: String,
    val maxBytes: Long,
) {
    val ready: Boolean get() = hasKey && baseUrl.isNotBlank() && model.isNotBlank()
}

data class AiRuntimeConfig(
    val baseUrl: String,
    val model: String,
    val apiKey: String,
    val consent: Boolean,
) {
    val ready: Boolean get() = apiKey.isNotBlank() && consent && baseUrl.isNotBlank() && model.isNotBlank()
}

data class AsrRuntimeConfig(
    val baseUrl: String,
    val model: String,
    val apiKey: String,
    val language: String,
    val maxBytes: Long,
) {
    val ready: Boolean get() = apiKey.isNotBlank() && baseUrl.isNotBlank() && model.isNotBlank()
}
