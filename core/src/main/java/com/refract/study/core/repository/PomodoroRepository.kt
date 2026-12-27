package com.refract.study.core.repository

import android.content.Context
import androidx.room.withTransaction
import com.refract.study.core.database.PomodoroPresetEntity
import com.refract.study.core.database.RefractDatabase
import com.refract.study.core.database.SceneEntity
import com.refract.study.core.database.search.NoteIndexer
import com.refract.study.core.model.BuiltInPresets
import com.refract.study.core.model.BuiltInScenes
import com.refract.study.core.model.PomodoroPreset
import com.refract.study.core.model.PomodoroScene
import com.refract.study.core.model.SceneConfig
import com.refract.study.core.model.SceneKind
import com.refract.study.core.model.SceneManifest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.File

class PomodoroRepository(
    private val db: RefractDatabase,
    context: Context,
) {
    private val appContext = context.applicationContext
    private val dao = db.pomodoroDao()
    private val json = NoteIndexer.json

    val presets: Flow<List<PomodoroPreset>> = dao.observePresets().map { list -> list.map { it.toModel() } }
    val scenes: Flow<List<PomodoroScene>> = dao.observeScenes().map { list -> list.map { it.toModel() } }

    suspend fun ensureSeeded() {
        db.withTransaction {
            BuiltInPresets.all.forEachIndexed { index, preset ->
                if (dao.getPreset(preset.id) == null) {
                    dao.upsertPreset(preset.toEntity(index))
                }
            }
            val existingScenes = dao.getScenes().map { it.id }.toSet()
            BuiltInScenes.all.forEach { scene ->
                if (scene.id !in existingScenes) {
                    val now = System.currentTimeMillis()
                    dao.upsertScene(scene.copy(config = defaultConfigFor(scene.id), createdAt = now, updatedAt = now).toEntity())
                }
            }
        }
    }

    suspend fun getPreset(id: String): PomodoroPreset? = dao.getPreset(id)?.toModel()

    suspend fun getScene(id: String): PomodoroScene? = dao.getScene(id)?.toModel()

    suspend fun saveCustomPreset(preset: PomodoroPreset) {
        require(preset.name.isNotBlank()) { "预设名称不能为空" }
        val sanitized = preset.copy(
            id = if (preset.builtIn) java.util.UUID.randomUUID().toString() else preset.id,
            builtIn = false,
            focusMinutes = preset.focusMinutes.coerceIn(1, 180),
            shortBreakMinutes = preset.shortBreakMinutes.coerceIn(1, 60),
            longBreakMinutes = preset.longBreakMinutes.coerceIn(1, 90),
            roundsBeforeLongBreak = preset.roundsBeforeLongBreak.coerceIn(1, 8),
        )
        dao.upsertPreset(sanitized.toEntity(100))
    }

    suspend fun deleteCustomPreset(id: String) {
        dao.deletePreset(id)
    }

    suspend fun updateSceneConfig(sceneId: String, config: SceneConfig) {
        val entity = dao.getScene(sceneId) ?: return
        dao.upsertScene(entity.copy(configJson = json.encodeToString(SceneConfig.serializer(), config), updatedAt = System.currentTimeMillis()))
    }

    suspend fun upsertScene(scene: PomodoroScene) {
        dao.upsertScene(scene.toEntity())
    }

    suspend fun deleteScene(sceneId: String) {
        val entity = dao.getScene(sceneId) ?: return
        if (entity.builtIn) return
        dao.deleteScene(sceneId)
        entity.assetPath?.let { path ->
            runCatching { File(File(appContext.filesDir, "scenes"), path).deleteRecursively() }
        }
    }

    private fun defaultConfigFor(sceneId: String): SceneConfig = when (sceneId) {
        BuiltInScenes.PRISM -> SceneConfig(scrim = 0.18f, vignette = 0.28f, grain = 0.035f, vertical = com.refract.study.core.model.VerticalAnchor.CENTER)
        BuiltInScenes.PAPER -> SceneConfig(scrim = 0.06f, vignette = 0.10f, grain = 0.02f, accentHex = 0xFFD6DC24, vertical = com.refract.study.core.model.VerticalAnchor.CENTER)
        BuiltInScenes.OBSIDIAN -> SceneConfig(scrim = 0.22f, vignette = 0.42f, grain = 0.05f, accentHex = 0xFFD7E22E)
        else -> SceneConfig()
    }

    private fun PomodoroPreset.toEntity(sortOrder: Int): PomodoroPresetEntity = PomodoroPresetEntity(
        id = id,
        name = name,
        focusMinutes = focusMinutes,
        shortBreakMinutes = shortBreakMinutes,
        longBreakMinutes = longBreakMinutes,
        roundsBeforeLongBreak = roundsBeforeLongBreak,
        autoStartBreaks = autoStartBreaks,
        autoStartFocus = autoStartFocus,
        chime = chime,
        vibration = vibration,
        builtIn = builtIn,
        sortOrder = sortOrder,
    )

    private fun PomodoroPresetEntity.toModel(): PomodoroPreset = PomodoroPreset(
        id = id,
        name = name,
        focusMinutes = focusMinutes,
        shortBreakMinutes = shortBreakMinutes,
        longBreakMinutes = longBreakMinutes,
        roundsBeforeLongBreak = roundsBeforeLongBreak,
        autoStartBreaks = autoStartBreaks,
        autoStartFocus = autoStartFocus,
        chime = chime,
        vibration = vibration,
        builtIn = builtIn,
    )

    private fun PomodoroScene.toEntity(): SceneEntity = SceneEntity(
        id = id,
        name = name,
        kind = kind.name,
        builtIn = builtIn,
        assetPath = assetPath,
        manifestJson = manifest?.let { json.encodeToString(SceneManifest.serializer(), it) },
        configJson = json.encodeToString(SceneConfig.serializer(), config),
        thumbnailPath = thumbnailPath,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

    private fun SceneEntity.toModel(): PomodoroScene = PomodoroScene(
        id = id,
        name = name,
        kind = runCatching { SceneKind.valueOf(kind) }.getOrDefault(SceneKind.BUILTIN),
        builtIn = builtIn,
        assetPath = assetPath,
        manifest = manifestJson?.let { runCatching { json.decodeFromString(SceneManifest.serializer(), it) }.getOrNull() },
        config = runCatching { json.decodeFromString(SceneConfig.serializer(), configJson) }.getOrDefault(SceneConfig()),
        thumbnailPath = thumbnailPath,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )
}
