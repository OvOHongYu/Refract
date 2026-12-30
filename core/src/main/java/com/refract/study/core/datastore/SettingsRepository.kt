package com.refract.study.core.datastore

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.datastore.preferences.core.stringPreferencesKey
import com.refract.study.core.model.AiConfigView
import com.refract.study.core.model.AiRuntimeConfig
import com.refract.study.core.model.AsrConfigView
import com.refract.study.core.model.AsrRuntimeConfig
import com.refract.study.core.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException

private val Context.refractDataStore by preferencesDataStore(name = "refract_settings")

class SettingsRepository(
    context: Context,
    private val secretStore: SecretStore,
) {
    private val dataStore = context.applicationContext.refractDataStore
    private val secretTick = MutableStateFlow(0)
    private val json = Json { ignoreUnknownKeys = true }

    val preferences: Flow<UserPreferences> = dataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { prefs -> prefs.toUserPreferences() }

    val aiConfig: Flow<AiConfigView> = combine(preferences, secretTick) { prefs, _ ->
        AiConfigView(
            baseUrl = prefs.aiBaseUrl,
            model = prefs.aiModel,
            hasKey = secretStore.has(SecretStore.AI_KEY),
            keyHint = secretStore.hint(SecretStore.AI_KEY),
            consent = prefs.aiConsent,
        )
    }

    val asrConfig: Flow<AsrConfigView> = combine(preferences, secretTick) { prefs, _ ->
        AsrConfigView(
            baseUrl = prefs.asrBaseUrl,
            model = prefs.asrModel,
            hasKey = secretStore.has(SecretStore.ASR_KEY),
            keyHint = secretStore.hint(SecretStore.ASR_KEY),
            language = prefs.asrLanguage,
            maxBytes = prefs.asrMaxBytes,
        )
    }

    suspend fun currentPreferences(): UserPreferences = preferences.first()

    suspend fun aiRuntimeConfig(): AiRuntimeConfig {
        val prefs = currentPreferences()
        return AiRuntimeConfig(
            baseUrl = prefs.aiBaseUrl,
            model = prefs.aiModel,
            apiKey = secretStore.read(SecretStore.AI_KEY),
            consent = prefs.aiConsent,
        )
    }

    suspend fun asrRuntimeConfig(): AsrRuntimeConfig {
        val prefs = currentPreferences()
        return AsrRuntimeConfig(
            baseUrl = prefs.asrBaseUrl,
            model = prefs.asrModel,
            apiKey = secretStore.read(SecretStore.ASR_KEY),
            language = prefs.asrLanguage,
            maxBytes = prefs.asrMaxBytes,
        )
    }

    suspend fun setThemePack(pack: String) = dataStore.edit { it[Keys.THEME_PACK] = pack }

    suspend fun setReduceMotion(value: Boolean) = dataStore.edit { it[Keys.REDUCE_MOTION] = value }

    suspend fun setHaptics(value: Boolean) = dataStore.edit { it[Keys.HAPTICS] = value }

    suspend fun setAiConsent(value: Boolean) = dataStore.edit { it[Keys.AI_CONSENT] = value }

    suspend fun setDemoDone(value: Boolean) = dataStore.edit { it[Keys.DEMO_DONE] = value }

    suspend fun saveAiSettings(
        baseUrl: String,
        model: String,
        apiKey: String?,
        consent: Boolean,
    ) {
        dataStore.edit { prefs ->
            prefs[Keys.AI_BASE_URL] = baseUrl.trim().trimEnd('/')
            prefs[Keys.AI_MODEL] = model.trim()
            prefs[Keys.AI_CONSENT] = consent
        }
        if (apiKey != null) {
            if (apiKey.isBlank()) secretStore.clear(SecretStore.AI_KEY) else secretStore.save(SecretStore.AI_KEY, apiKey.trim())
            secretTick.value++
        }
    }

    suspend fun clearAiKey() {
        secretStore.clear(SecretStore.AI_KEY)
        secretTick.value++
    }

    suspend fun saveAsrSettings(
        baseUrl: String,
        model: String,
        apiKey: String?,
        language: String,
        maxBytes: Long,
    ) {
        dataStore.edit { prefs ->
            prefs[Keys.ASR_BASE_URL] = baseUrl.trim().trimEnd('/')
            prefs[Keys.ASR_MODEL] = model.trim()
            prefs[Keys.ASR_LANGUAGE] = language
            prefs[Keys.ASR_MAX_BYTES] = maxBytes
        }
        if (apiKey != null) {
            if (apiKey.isBlank()) secretStore.clear(SecretStore.ASR_KEY) else secretStore.save(SecretStore.ASR_KEY, apiKey.trim())
            secretTick.value++
        }
    }

    suspend fun clearAsrKey() {
        secretStore.clear(SecretStore.ASR_KEY)
        secretTick.value++
    }

    suspend fun setTransitionEnabled(value: Boolean) = dataStore.edit { it[Keys.TRANSITION_ENABLED] = value }

    suspend fun setBubbleEnabled(value: Boolean) = dataStore.edit { it[Keys.BUBBLE_ENABLED] = value }

    suspend fun setBubbleSuppressDuringFocus(value: Boolean) = dataStore.edit { it[Keys.BUBBLE_SUPPRESS_FOCUS] = value }

    suspend fun setBubbleDock(side: Int, yFraction: Float) = dataStore.edit {
        it[Keys.BUBBLE_SIDE] = side.coerceIn(0, 1)
        it[Keys.BUBBLE_Y] = yFraction.coerceIn(0.05f, 0.95f)
    }

    suspend fun setLastPreset(id: String) = dataStore.edit { it[Keys.LAST_PRESET] = id }

    suspend fun setLastScene(id: String) = dataStore.edit { it[Keys.LAST_SCENE] = id }

    suspend fun addRecentSearch(query: String) {
        val cleaned = query.trim()
        if (cleaned.isEmpty()) return
        dataStore.edit { prefs ->
            val existing = decodeRecent(prefs[Keys.RECENT_SEARCHES])
            val updated = (listOf(cleaned) + existing.filterNot { it.equals(cleaned, ignoreCase = true) }).take(8)
            prefs[Keys.RECENT_SEARCHES] = json.encodeToString(updated)
        }
    }

    suspend fun clearRecentSearches() = dataStore.edit { it.remove(Keys.RECENT_SEARCHES) }

    private fun decodeRecent(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
    }

    private fun androidx.datastore.preferences.core.Preferences.toUserPreferences(): UserPreferences {
        val defaults = UserPreferences()
        return UserPreferences(
            themePack = this[Keys.THEME_PACK] ?: defaults.themePack,
            reduceMotion = this[Keys.REDUCE_MOTION] ?: defaults.reduceMotion,
            transitionEnabled = this[Keys.TRANSITION_ENABLED] ?: defaults.transitionEnabled,
            haptics = this[Keys.HAPTICS] ?: defaults.haptics,
            seedDemoDone = this[Keys.DEMO_DONE] ?: defaults.seedDemoDone,
            aiConsent = this[Keys.AI_CONSENT] ?: defaults.aiConsent,
            aiBaseUrl = this[Keys.AI_BASE_URL] ?: defaults.aiBaseUrl,
            aiModel = this[Keys.AI_MODEL] ?: defaults.aiModel,
            asrBaseUrl = this[Keys.ASR_BASE_URL] ?: defaults.asrBaseUrl,
            asrModel = this[Keys.ASR_MODEL] ?: defaults.asrModel,
            asrLanguage = this[Keys.ASR_LANGUAGE] ?: defaults.asrLanguage,
            asrMaxBytes = this[Keys.ASR_MAX_BYTES] ?: defaults.asrMaxBytes,
            bubbleEnabled = this[Keys.BUBBLE_ENABLED] ?: defaults.bubbleEnabled,
            bubbleSuppressDuringFocus = this[Keys.BUBBLE_SUPPRESS_FOCUS] ?: defaults.bubbleSuppressDuringFocus,
            bubbleSide = this[Keys.BUBBLE_SIDE] ?: defaults.bubbleSide,
            bubbleYFraction = this[Keys.BUBBLE_Y] ?: defaults.bubbleYFraction,
            lastPresetId = this[Keys.LAST_PRESET] ?: defaults.lastPresetId,
            lastSceneId = this[Keys.LAST_SCENE] ?: defaults.lastSceneId,
            recentSearches = decodeRecent(this[Keys.RECENT_SEARCHES]).ifEmpty { defaults.recentSearches },
        )
    }

    private object Keys {
        val THEME_PACK = stringPreferencesKey("theme_pack")
        val REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
        val TRANSITION_ENABLED = booleanPreferencesKey("transition_enabled")
        val HAPTICS = booleanPreferencesKey("haptics")
        val DEMO_DONE = booleanPreferencesKey("demo_done")
        val AI_CONSENT = booleanPreferencesKey("ai_consent")
        val AI_BASE_URL = stringPreferencesKey("ai_base_url")
        val AI_MODEL = stringPreferencesKey("ai_model")
        val ASR_BASE_URL = stringPreferencesKey("asr_base_url")
        val ASR_MODEL = stringPreferencesKey("asr_model")
        val ASR_LANGUAGE = stringPreferencesKey("asr_language")
        val ASR_MAX_BYTES = longPreferencesKey("asr_max_bytes")
        val BUBBLE_ENABLED = booleanPreferencesKey("bubble_enabled")
        val BUBBLE_SUPPRESS_FOCUS = booleanPreferencesKey("bubble_suppress_focus")
        val BUBBLE_SIDE = intPreferencesKey("bubble_side")
        val BUBBLE_Y = floatPreferencesKey("bubble_y")
        val LAST_PRESET = stringPreferencesKey("last_preset")
        val LAST_SCENE = stringPreferencesKey("last_scene")
        val RECENT_SEARCHES = stringPreferencesKey("recent_searches")
    }
}
