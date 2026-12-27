package com.refract.study.feature.pomodoro

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.refract.study.core.AppContainer
import com.refract.study.core.model.BuiltInPresets
import com.refract.study.core.model.BuiltInScenes
import com.refract.study.core.model.ChapterCue
import com.refract.study.core.model.PomodoroPreset
import com.refract.study.core.model.PomodoroScene
import com.refract.study.core.model.SceneConfig
import com.refract.study.core.model.SceneKind
import com.refract.study.core.model.TimerEvent
import com.refract.study.core.model.TimerMode
import com.refract.study.core.model.TimerState
import com.refract.study.core.model.TimerStatus
import com.refract.study.feature.pomodoro.scene.SceneImporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.util.UUID

data class PresetDraft(
    val sourceId: String? = null,
    val builtIn: Boolean = false,
    val name: String = "我的节奏",
    val focusMinutes: Int = 25,
    val shortBreakMinutes: Int = 5,
    val longBreakMinutes: Int = 15,
    val rounds: Int = 4,
    val autoStartBreaks: Boolean = false,
    val autoStartFocus: Boolean = false,
    val chime: Boolean = true,
    val vibration: Boolean = true,
) {
    companion object {
        fun from(preset: PomodoroPreset, copyAsNew: Boolean = false): PresetDraft = PresetDraft(
            sourceId = if (copyAsNew) null else preset.id,
            builtIn = if (copyAsNew) true else preset.builtIn,
            name = if (copyAsNew) preset.name + " · 自定义" else preset.name,
            focusMinutes = preset.focusMinutes,
            shortBreakMinutes = preset.shortBreakMinutes,
            longBreakMinutes = preset.longBreakMinutes,
            rounds = preset.roundsBeforeLongBreak,
            autoStartBreaks = preset.autoStartBreaks,
            autoStartFocus = preset.autoStartFocus,
            chime = preset.chime,
            vibration = preset.vibration,
        )
    }
}

data class PomodoroUiState(
    val timer: TimerState = TimerState(BuiltInPresets.all.first()),
    val presets: List<PomodoroPreset> = BuiltInPresets.all,
    val scenes: List<PomodoroScene> = BuiltInScenes.all,
    val selectedPresetId: String = BuiltInPresets.CLASSIC,
    val selectedSceneId: String = BuiltInScenes.GLASS,
    val sceneConfig: SceneConfig = SceneConfig(),
    val chapter: ChapterCue? = null,
    val importing: Boolean = false,
    val notice: String? = null,
)

class PomodoroViewModel(private val container: AppContainer) : ViewModel() {
    private val engine get() = container.timerEngine
    private val repository get() = container.pomodoroRepository
    private val appContext get() = container.appContext
    private val importer = SceneImporter(appContext, repository, container.assetStore)

    private val _ui = MutableStateFlow(PomodoroUiState())
    val uiState: StateFlow<PomodoroUiState> = _ui.asStateFlow()

    private var persistConfigJob: Job? = null

    init {
        viewModelScope.launch {
            val prefs = container.settings.currentPreferences()
            var presets = repository.presets.first()
            var scenes = repository.scenes.first()
            if (presets.isEmpty() || scenes.isEmpty()) {
                runCatching { repository.ensureSeeded() }
                presets = repository.presets.first()
                scenes = repository.scenes.first()
            }
            val idle = engine.state.value.status == TimerStatus.IDLE || engine.state.value.status == TimerStatus.COMPLETED
            val selectedPreset = if (!idle) {
                engine.state.value.preset
            } else {
                presets.firstOrNull { it.id == prefs.lastPresetId }
                    ?: presets.firstOrNull { it.id == BuiltInPresets.CLASSIC }
                    ?: presets.firstOrNull()
                    ?: BuiltInPresets.all.first()
            }
            if (idle) engine.setPresetIfIdle(selectedPreset)
            val selectedScene = scenes.firstOrNull { it.id == prefs.lastSceneId }
                ?: scenes.firstOrNull { it.id == BuiltInScenes.GLASS }
                ?: scenes.firstOrNull()
                ?: BuiltInScenes.all.first()
            _ui.update { s ->
                s.copy(
                    presets = presets.ifEmpty { BuiltInPresets.all },
                    scenes = scenes.ifEmpty { BuiltInScenes.all },
                    selectedPresetId = selectedPreset.id,
                    selectedSceneId = selectedScene.id,
                    sceneConfig = selectedScene.config,
                    timer = engine.state.value,
                )
            }
            if (engine.state.value.status == TimerStatus.RUNNING) PomodoroTimerService.start(appContext)
        }
        viewModelScope.launch {
            repository.presets.collect { presets ->
                if (presets.isNotEmpty()) _ui.update { it.copy(presets = presets.sortedWith(presetComparator)) }
            }
        }
        viewModelScope.launch {
            repository.scenes.collect { scenes ->
                if (scenes.isNotEmpty()) {
                    _ui.update { current ->
                        val selectedStillThere = scenes.any { it.id == current.selectedSceneId }
                        if (!selectedStillThere) {
                            val fallback = scenes.firstOrNull { it.id == BuiltInScenes.GLASS } ?: scenes.first()
                            current.copy(scenes = scenes, selectedSceneId = fallback.id, sceneConfig = fallback.config)
                        } else {
                            current.copy(scenes = scenes)
                        }
                    }
                }
            }
        }
        viewModelScope.launch {
            engine.state.collect { state ->
                _ui.update { it.copy(timer = state) }
            }
        }
        viewModelScope.launch {
            engine.events.collect { event ->
                when (event) {
                    is TimerEvent.Started -> showChapter(engine.state.value.mode)
                    is TimerEvent.Completed -> showChapter(event.nextMode)
                    is TimerEvent.ModeChanged -> showChapter(event.mode)
                    else -> Unit
                }
            }
        }
    }

    private fun showChapter(mode: TimerMode) {
        _ui.update { it.copy(chapter = ChapterCue(System.nanoTime(), mode)) }
    }

    fun dismissChapter(id: Long) {
        _ui.update { current -> if (current.chapter?.id == id) current.copy(chapter = null) else current }
    }

    fun clearNotice() {
        _ui.update { it.copy(notice = null) }
    }

    // ------------------------------------------------------------------ timer controls

    fun toggleTimer() {
        engine.toggle()
        val state = engine.state.value
        if (state.status == TimerStatus.RUNNING) PomodoroTimerService.start(appContext) else PomodoroTimerService.stop(appContext)
    }

    fun skipTimer() {
        engine.skip()
        PomodoroTimerService.stop(appContext)
    }

    fun resetTimer() {
        engine.reset()
        PomodoroTimerService.stop(appContext)
    }

    fun selectPreset(preset: PomodoroPreset) {
        val status = engine.state.value.status
        if (status == TimerStatus.RUNNING || status == TimerStatus.PAUSED) {
            _ui.update { it.copy(notice = "计时进行中，暂停或重置后再切换节奏") }
            return
        }
        PomodoroTimerService.stop(appContext)
        engine.selectPreset(preset)
        _ui.update { it.copy(selectedPresetId = preset.id, notice = null) }
        viewModelScope.launch { container.settings.setLastPreset(preset.id) }
    }

    fun savePreset(draft: PresetDraft) {
        val needsNewId = draft.builtIn || draft.sourceId == null
        val id = if (needsNewId) UUID.randomUUID().toString() else draft.sourceId!!
        val preset = PomodoroPreset(
            id = id,
            name = draft.name.trim().take(20).ifBlank { "自定义节奏" },
            focusMinutes = draft.focusMinutes.coerceIn(1, 180),
            shortBreakMinutes = draft.shortBreakMinutes.coerceIn(1, 60),
            longBreakMinutes = draft.longBreakMinutes.coerceIn(1, 90),
            roundsBeforeLongBreak = draft.rounds.coerceIn(1, 8),
            autoStartBreaks = draft.autoStartBreaks,
            autoStartFocus = draft.autoStartFocus,
            chime = draft.chime,
            vibration = draft.vibration,
            builtIn = false,
        )
        viewModelScope.launch {
            runCatching { repository.saveCustomPreset(preset) }.fold(
                onSuccess = {
                    _ui.update { s ->
                        val merged = (s.presets.filterNot { it.id == preset.id } + preset).sortedWith(presetComparator)
                        s.copy(presets = merged, notice = "已保存节奏「${preset.name}」")
                    }
                    container.messages.show("已保存节奏「${preset.name}」")
                    val status = engine.state.value.status
                    if (status == TimerStatus.IDLE || status == TimerStatus.COMPLETED) {
                        selectPreset(preset)
                    } else {
                        _ui.update { it.copy(notice = "已保存「${preset.name}」；当前计时结束后可切换") }
                    }
                },
                onFailure = { error ->
                    _ui.update { it.copy(notice = "保存节奏失败：${error.message ?: "未知错误"}") }
                },
            )
        }
    }

    fun deleteCustomPreset(preset: PomodoroPreset) {
        if (preset.builtIn) return
        viewModelScope.launch {
            runCatching { repository.deleteCustomPreset(preset.id) }.fold(
                onSuccess = {
                    val remaining = _ui.value.presets.filterNot { it.id == preset.id }.sortedWith(presetComparator)
                    var nextSelected = _ui.value.selectedPresetId
                    if (_ui.value.selectedPresetId == preset.id) {
                        val fallback = remaining.firstOrNull { it.id == BuiltInPresets.CLASSIC } ?: remaining.firstOrNull() ?: BuiltInPresets.all.first()
                        nextSelected = fallback.id
                        val status = engine.state.value.status
                        if (status == TimerStatus.IDLE || status == TimerStatus.COMPLETED) {
                            engine.selectPreset(fallback)
                        }
                        container.settings.setLastPreset(fallback.id)
                    }
                    _ui.update { it.copy(presets = remaining.ifEmpty { BuiltInPresets.all }, selectedPresetId = nextSelected, notice = "已删除节奏「${preset.name}」") }
                    container.messages.show("已删除节奏「${preset.name}」")
                },
                onFailure = { error -> _ui.update { it.copy(notice = "删除失败：${error.message ?: "未知错误"}") } },
            )
        }
    }

    // ------------------------------------------------------------------ scene controls

    fun selectScene(scene: PomodoroScene) {
        val previous = _ui.value
        persistConfigJob?.cancel()
        persistConfigJob = null
        _ui.update { it.copy(selectedSceneId = scene.id, sceneConfig = scene.config, notice = null) }
        viewModelScope.launch {
            if (previous.selectedSceneId != scene.id) {
                runCatching { repository.updateSceneConfig(previous.selectedSceneId, previous.sceneConfig) }
            }
            container.settings.setLastScene(scene.id)
        }
    }

    fun updateSceneConfig(config: SceneConfig) {
        _ui.update { it.copy(sceneConfig = config) }
        schedulePersistConfig()
    }

    private fun schedulePersistConfig() {
        persistConfigJob?.cancel()
        persistConfigJob = viewModelScope.launch {
            delay(220L)
            val snapshot = _ui.value
            runCatching { repository.updateSceneConfig(snapshot.selectedSceneId, snapshot.sceneConfig) }
        }
    }

    fun gestureTransform(zoom: Float, panX: Float, panY: Float, viewWidth: Float, viewHeight: Float) {
        if (viewWidth <= 0f || viewHeight <= 0f) return
        val config = _ui.value.sceneConfig
        val nextScale = (config.scale * zoom).coerceIn(0.5f, 2.0f)
        val next = config.copy(
            scale = nextScale,
            offsetX = (config.offsetX + panX / viewWidth).coerceIn(-0.5f, 0.5f),
            offsetY = (config.offsetY + panY / viewHeight).coerceIn(-0.5f, 0.5f),
        )
        updateSceneConfig(next)
    }

    fun updateTaskLabel(text: String) {
        updateSceneConfig(_ui.value.sceneConfig.copy(taskLabel = text.take(40)))
    }

    fun resetSceneConfig() {
        val current = _ui.value
        val scene = current.scenes.firstOrNull { it.id == current.selectedSceneId }
        val defaults = when {
            scene?.id == BuiltInScenes.PRISM -> SceneConfig(scrim = 0.18f, vignette = 0.28f, grain = 0.035f)
            scene?.id == BuiltInScenes.PAPER -> SceneConfig(scrim = 0.06f, vignette = 0.10f, grain = 0.02f, accentHex = 0xFFD6DC24)
            scene?.id == BuiltInScenes.OBSIDIAN -> SceneConfig(scrim = 0.22f, vignette = 0.42f, grain = 0.05f, accentHex = 0xFFD7E22E)
            scene?.kind == SceneKind.VIDEO -> SceneConfig(scrim = 0.22f, vignette = 0.32f, grain = 0.035f)
            scene?.kind == SceneKind.LIVE2D || scene?.kind == SceneKind.SPINE -> SceneConfig(scrim = 0.14f, vignette = 0.24f, grain = 0.035f)
            else -> SceneConfig()
        }
        updateSceneConfig(defaults.copy(taskLabel = current.sceneConfig.taskLabel))
    }

    // ------------------------------------------------------------------ import / delete scenes

    fun importVideo(uri: Uri) = runImport { importer.importVideo(uri) }

    fun importLive2D(treeUri: Uri) = runImport { importer.importLive2D(treeUri) }

    fun importSpine(treeUri: Uri) = runImport { importer.importSpine(treeUri) }

    private fun runImport(block: suspend () -> Result<PomodoroScene>) {
        if (_ui.value.importing) return
        _ui.update { it.copy(importing = true, notice = null) }
        viewModelScope.launch {
            val result = try {
                block()
            } catch (e: Exception) {
                Result.failure(e)
            }
            result.fold(
                onSuccess = { scene ->
                    persistConfigJob?.cancel()
                    _ui.update { s ->
                        val merged = (s.scenes.filterNot { it.id == scene.id } + scene)
                        s.copy(
                            importing = false,
                            scenes = merged,
                            selectedSceneId = scene.id,
                            sceneConfig = scene.config,
                            notice = "已导入场景「${scene.name}」",
                        )
                    }
                    container.settings.setLastScene(scene.id)
                    container.messages.show("已导入场景「${scene.name}」")
                },
                onFailure = { error ->
                    _ui.update { it.copy(importing = false, notice = "导入失败：${error.message ?: "请检查资源是否完整"}") }
                },
            )
        }
    }

    fun deleteScene(scene: PomodoroScene) {
        if (scene.builtIn || scene.kind == SceneKind.BUILTIN) return
        viewModelScope.launch {
            runCatching { repository.deleteScene(scene.id) }.fold(
                onSuccess = {
                    val remaining = _ui.value.scenes.filterNot { it.id == scene.id }
                    var nextSelected = _ui.value.selectedSceneId
                    var nextConfig = _ui.value.sceneConfig
                    if (_ui.value.selectedSceneId == scene.id) {
                        val fallback = remaining.firstOrNull { it.id == BuiltInScenes.GLASS } ?: remaining.firstOrNull() ?: BuiltInScenes.all.first()
                        nextSelected = fallback.id
                        nextConfig = fallback.config
                        container.settings.setLastScene(fallback.id)
                    }
                    _ui.update { it.copy(scenes = remaining.ifEmpty { BuiltInScenes.all }, selectedSceneId = nextSelected, sceneConfig = nextConfig, notice = "已删除场景「${scene.name}」") }
                    container.messages.show("已删除场景「${scene.name}」")
                },
                onFailure = { error -> _ui.update { it.copy(notice = "删除场景失败：${error.message ?: "未知错误"}") } },
            )
        }
    }

    override fun onCleared() {
        persistConfigJob?.cancel()
        val snapshot = _ui.value
        runCatching {
            runBlocking(Dispatchers.IO) {
                repository.updateSceneConfig(snapshot.selectedSceneId, snapshot.sceneConfig)
            }
        }
        super.onCleared()
    }

    companion object {
        val presetComparator: Comparator<PomodoroPreset> = compareBy<PomodoroPreset> { preset ->
            if (!preset.builtIn) 100 else BuiltInPresets.all.indexOfFirst { it.id == preset.id }.let { if (it < 0) 50 else it }
        }.thenBy { it.name.lowercase() }
    }
}
