package com.refract.study.feature.editor

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.refract.study.core.AppContainer
import com.refract.study.core.media.AudioPlayerController
import com.refract.study.core.media.AudioPlaybackState
import com.refract.study.core.media.AudioRecorder
import com.refract.study.core.model.BlockFactory
import com.refract.study.core.model.BlockType
import com.refract.study.core.model.MediaAsset
import com.refract.study.core.model.MediaStatus
import com.refract.study.core.model.NoteBlock
import com.refract.study.core.model.PolishResult
import com.refract.study.core.model.PolishStyle
import com.refract.study.core.model.Tag
import com.refract.study.core.model.TagRef
import com.refract.study.core.model.headingLevel
import com.refract.study.core.model.isTextBearing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

enum class PolishScope(val label: String) { WHOLE("全文"), CURRENT("当前块") }

data class PolishRevisionItem(
    val blockId: String,
    val original: String,
    val revised: String,
    val accepted: Boolean = true,
)

sealed interface PolishUiState {
    data object Hidden : PolishUiState
    data class Configuring(val scope: PolishScope) : PolishUiState
    data class Loading(val scope: PolishScope, val style: PolishStyle) : PolishUiState
    data class Preview(val style: PolishStyle, val scope: PolishScope, val items: List<PolishRevisionItem>) : PolishUiState
    data class Error(val message: String, val scope: PolishScope) : PolishUiState
}

data class EditorNotice(
    val id: Long,
    val text: String,
    val actionLabel: String? = null,
    val undoPolish: Boolean = false,
)

data class EditorUiState(
    val loading: Boolean = true,
    val noteId: Long = 0L,
    val title: String = "",
    val titleAuto: Boolean = true,
    val blocks: List<NoteBlock> = emptyList(),
    val tags: List<TagRef> = emptyList(),
    val allTags: List<Tag> = emptyList(),
    val assets: Map<Long, MediaAsset> = emptyMap(),
    val savedAt: Long? = null,
    val saving: Boolean = false,
    val focusedBlockId: String? = null,
    val pendingFocusBlockId: String? = null,
    val recording: Boolean = false,
    val recordingElapsedMs: Long = 0L,
    val recordingAmplitude: Float = 0f,
    val polish: PolishUiState = PolishUiState.Hidden,
    val notice: EditorNotice? = null,
    val outlineOpen: Boolean = false,
)

class EditorViewModel(
    private val container: AppContainer,
    initialNoteId: Long,
) : ViewModel() {
    private val _state = MutableStateFlow(EditorUiState(noteId = if (initialNoteId > 0) initialNoteId else 0L))
    val state: StateFlow<EditorUiState> = _state.asStateFlow()

    private val audioPlayer = AudioPlayerController()
    val playback: StateFlow<AudioPlaybackState> = audioPlayer.state

    private val recorder = AudioRecorder(container.appContext)
    private var activeNoteId: Long = initialNoteId
    private var observeJob: Job? = null
    private var saveJob: Job? = null
    private var polishJob: Job? = null
    private var recordingPollJob: Job? = null
    private var recordingFile: File? = null
    private var dirty = false
    private var saveInFlight = false
    private var titleDirty = false
    private var editEpoch = 0L
    private val saveMutex = Mutex()
    private var lastPolishBefore: List<NoteBlock>? = null

    init {
        viewModelScope.launch {
            if (activeNoteId <= 0L) {
                val newId = withContext(Dispatchers.IO) {
                    container.noteRepository.createNote(listOf(BlockFactory.text(BlockType.PARAGRAPH, "")))
                }
                activeNoteId = newId
                _state.update { it.copy(noteId = newId) }
            }
            startObserving(activeNoteId)
        }
        viewModelScope.launch {
            container.taxonomyRepository.tags.collect { tags ->
                _state.update { it.copy(allTags = tags) }
            }
        }
    }

    private fun startObserving(noteId: Long) {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            container.noteRepository.observeNote(noteId).collect { detail ->
                if (detail == null) return@collect
                if (detail.note.title == _state.value.title) titleDirty = false
                _state.update { current ->
                    if (!dirty && !saveInFlight) {
                        // Never let a differing DB title overwrite a locally edited, unconfirmed title.
                        val acceptDbTitle = !titleDirty || detail.note.title == current.title
                        current.copy(
                            loading = false,
                            noteId = detail.note.id,
                            title = if (acceptDbTitle) detail.note.title else current.title,
                            titleAuto = if (acceptDbTitle) detail.note.titleAuto else current.titleAuto,
                            blocks = detail.note.blocks,
                            tags = detail.tags,
                            assets = detail.assets,
                        )
                    } else {
                        val dbById = detail.note.blocks.associateBy { it.id }
                        val merged = current.blocks.map { local ->
                            val db = dbById[local.id]
                            if (db == null || local.type !in setOf(BlockType.IMAGE, BlockType.AUDIO)) {
                                local
                            } else if (db.mediaStatus != local.mediaStatus) {
                                local.copy(
                                    mediaStatus = db.mediaStatus,
                                    error = db.error,
                                    durationMs = db.durationMs ?: local.durationMs,
                                    text = if (local.text.isBlank()) db.text else local.text,
                                )
                            } else if (local.text.isBlank() && db.text.isNotBlank() && db.mediaStatus == MediaStatus.SUCCEEDED) {
                                local.copy(text = db.text, error = db.error)
                            } else {
                                local
                            }
                        }
                        current.copy(loading = false, blocks = merged, tags = detail.tags, assets = detail.assets)
                    }
                }
            }
        }
    }

    // ---------------------------------------------------------------- editing

    fun updateTitle(title: String) {
        _state.update { it.copy(title = title.take(120), titleAuto = title.isBlank()) }
        titleDirty = true
        markEdited()
        scheduleSave()
    }

    fun updateBlockText(blockId: String, text: String) {
        _state.update { s ->
            s.copy(blocks = s.blocks.map { if (it.id == blockId) it.copy(text = text) else it })
        }
        markEdited()
        scheduleSave()
    }

    fun setFocusedBlock(blockId: String?) {
        if (_state.value.focusedBlockId == blockId) return
        _state.update { it.copy(focusedBlockId = blockId) }
    }

    fun consumePendingFocus() {
        _state.update { it.copy(pendingFocusBlockId = null) }
    }

    fun toggleCheck(blockId: String) {
        _state.update { s ->
            s.copy(blocks = s.blocks.map { if (it.id == blockId && it.type == BlockType.CHECKLIST) it.copy(checked = !(it.checked ?: false)) else it })
        }
        markEdited()
        scheduleSave(250)
    }

    fun addBlockAfter(blockId: String?, type: BlockType = BlockType.PARAGRAPH) {
        if (type !in TEXT_TYPES) return
        val s = _state.value
        val newBlock = BlockFactory.text(type, "")
        val blocks = s.blocks.toMutableList()
        val index = if (blockId == null) -1 else blocks.indexOfFirst { it.id == blockId }
        val insertAt = if (index < 0) blocks.size else index + 1
        blocks.add(insertAt, newBlock)
        _state.update { it.copy(blocks = blocks, focusedBlockId = newBlock.id, pendingFocusBlockId = newBlock.id) }
        markEdited()
        scheduleSave(300)
    }

    fun applyType(type: BlockType) {
        val s = _state.value
        if (type !in TEXT_TYPES) return
        val focused = s.focusedBlockId?.let { id -> s.blocks.firstOrNull { it.id == id } }
        val target = when {
            focused != null && focused.isTextBearing() -> focused
            else -> s.blocks.lastOrNull { it.isTextBearing() }
        }
        if (target == null) {
            addBlockAfter(s.blocks.lastOrNull()?.id, type)
            return
        }
        _state.update { current ->
            current.copy(
                blocks = current.blocks.map { block ->
                    if (block.id != target.id) block
                    else block.copy(
                        type = type,
                        checked = when (type) {
                            BlockType.CHECKLIST -> block.checked ?: false
                            else -> null
                        },
                    )
                },
                focusedBlockId = target.id,
            )
        }
        markEdited()
        scheduleSave(200)
    }

    fun moveBlock(blockId: String, delta: Int) {
        val list = _state.value.blocks.toMutableList()
        val index = list.indexOfFirst { it.id == blockId }
        if (index < 0) return
        val target = index + delta
        if (target !in list.indices) return
        val item = list.removeAt(index)
        list.add(target, item)
        _state.update { it.copy(blocks = list) }
        markEdited()
        scheduleSave(200)
    }

    fun removeBlock(blockId: String) {
        val list = _state.value.blocks
        val index = list.indexOfFirst { it.id == blockId }
        if (index < 0) return
        val remaining = list.filterNot { it.id == blockId }.toMutableList()
        val newFocus: String?
        if (remaining.isEmpty()) {
            val paragraph = BlockFactory.text(BlockType.PARAGRAPH, "")
            remaining += paragraph
            newFocus = paragraph.id
        } else {
            val neighbor = remaining.getOrNull((index - 1).coerceAtLeast(0)) ?: remaining.first()
            newFocus = neighbor.id
        }
        _state.update { it.copy(blocks = remaining, focusedBlockId = newFocus, pendingFocusBlockId = if (remaining.size == 1) newFocus else null) }
        markEdited()
        scheduleSave(200)
    }

    // ---------------------------------------------------------------- media

    fun addImage(uri: Uri) {
        val noteId = activeNoteId
        if (noteId <= 0) return
        viewModelScope.launch {
            val blockId = BlockFactory.newId()
            val asset = runCatching {
                withContext(Dispatchers.IO) { container.mediaRepository.importImage(noteId, blockId, uri) }
            }.getOrElse {
                showNotice("图片导入失败：${it.message ?: "无法读取"}")
                return@launch
            }
            val block = NoteBlock(
                id = blockId,
                type = BlockType.IMAGE,
                assetId = asset.id,
                mediaStatus = MediaStatus.PENDING,
            )
            insertAfterFocus(block)
            markEdited()
            saveJob?.cancel()
            saveNow()
            container.mediaRepository.enqueueOcr(noteId, blockId, asset.id)
        }
    }

    fun addAudioFile(uri: Uri) {
        val noteId = activeNoteId
        if (noteId <= 0) return
        viewModelScope.launch {
            val blockId = BlockFactory.newId()
            val asset = runCatching {
                withContext(Dispatchers.IO) { container.mediaRepository.importAudio(noteId, blockId, uri) }
            }.getOrElse {
                showNotice("音频导入失败：${it.message ?: "无法读取"}")
                return@launch
            }
            val block = NoteBlock(
                id = blockId,
                type = BlockType.AUDIO,
                assetId = asset.id,
                mediaStatus = MediaStatus.PENDING,
                durationMs = asset.durationMs,
            )
            insertAfterFocus(block)
            markEdited()
            saveJob?.cancel()
            saveNow()
            container.mediaRepository.enqueueAsr(noteId, blockId, asset.id)
        }
    }

    private fun insertAfterFocus(block: NoteBlock) {
        _state.update { s ->
            val list = s.blocks.toMutableList()
            val index = s.focusedBlockId?.let { id -> list.indexOfFirst { it.id == id } } ?: -1
            val insertAt = if (index < 0) list.size else index + 1
            list.add(insertAt, block)
            s.copy(blocks = list, focusedBlockId = block.id, pendingFocusBlockId = null)
        }
    }

    fun retryBlock(block: NoteBlock) {
        val assetId = block.assetId ?: return
        _state.update { s ->
            s.copy(blocks = s.blocks.map { if (it.id == block.id) it.copy(mediaStatus = MediaStatus.PENDING, error = null) else it })
        }
        viewModelScope.launch {
            if (block.type == BlockType.IMAGE) {
                container.mediaRepository.retryOcr(activeNoteId, block.id, assetId)
            } else {
                container.mediaRepository.retryAsr(activeNoteId, block.id, assetId)
            }
        }
    }

    fun takeoverBlock(blockId: String) {
        _state.update { s ->
            s.copy(blocks = s.blocks.map {
                if (it.id == blockId && it.type in setOf(BlockType.IMAGE, BlockType.AUDIO)) {
                    it.copy(mediaStatus = MediaStatus.SUCCEEDED, error = null)
                } else it
            })
        }
        markEdited()
        scheduleSave(200)
    }

    fun toggleAudio(block: NoteBlock) {
        val assetId = block.assetId ?: return
        val asset = _state.value.assets[assetId] ?: return
        val file = container.assetStore.fileFor(asset.relativePath)
        if (!file.exists()) {
            showNotice("音频文件不存在")
            return
        }
        audioPlayer.toggle(file, key = assetId)
    }

    // ---------------------------------------------------------------- recording

    fun startRecording() {
        if (_state.value.recording || activeNoteId <= 0) return
        val file = container.assetStore.newTempAudioFile()
        val started = recorder.start(file)
        if (started.isFailure) {
            file.delete()
            showNotice("无法开始录音：${started.exceptionOrNull()?.message ?: "麦克风不可用"}")
            return
        }
        recordingFile = file
        _state.update { it.copy(recording = true, recordingElapsedMs = 0L, recordingAmplitude = 0f) }
        recordingPollJob?.cancel()
        recordingPollJob = viewModelScope.launch {
            while (_state.value.recording) {
                _state.update {
                    it.copy(
                        recordingElapsedMs = recorder.elapsedMs(),
                        recordingAmplitude = (recorder.amplitude() / 32768f).coerceIn(0f, 1f),
                    )
                }
                delay(80)
            }
        }
    }

    fun stopRecording() {
        if (!_state.value.recording) return
        recordingPollJob?.cancel()
        recordingPollJob = null
        val file = recordingFile
        recordingFile = null
        val duration = recorder.stop()
        _state.update { it.copy(recording = false, recordingElapsedMs = 0L, recordingAmplitude = 0f) }
        if (file == null || !file.exists() || duration == null || file.length() < 1024L) {
            file?.delete()
            showNotice("录音太短，未保存")
            return
        }
        viewModelScope.launch {
            val blockId = BlockFactory.newId()
            val asset = runCatching {
                withContext(Dispatchers.IO) { container.mediaRepository.importRecordedAudio(activeNoteId, blockId, file, duration) }
            }.getOrElse {
                file.delete()
                showNotice("录音保存失败：${it.message ?: "未知错误"}")
                return@launch
            }
            val block = NoteBlock(
                id = blockId,
                type = BlockType.AUDIO,
                assetId = asset.id,
                mediaStatus = MediaStatus.PENDING,
                durationMs = asset.durationMs ?: duration,
            )
            insertAfterFocus(block)
            markEdited()
            saveJob?.cancel()
            saveNow()
            container.mediaRepository.enqueueAsr(activeNoteId, blockId, asset.id)
        }
    }

    fun cancelRecording() {
        if (!_state.value.recording) return
        recordingPollJob?.cancel()
        recordingPollJob = null
        recorder.cancel()
        recordingFile?.delete()
        recordingFile = null
        _state.update { it.copy(recording = false, recordingElapsedMs = 0L, recordingAmplitude = 0f) }
    }

    fun notifyRecordingPermissionDenied() {
        showNotice("需要麦克风权限才能录音，可在系统设置中开启")
    }

    // ---------------------------------------------------------------- tags

    fun addTag(rawName: String) {
        if (rawName.trim().length < 2) {
            showNotice("标签需为 2–16 个字符")
            return
        }
        viewModelScope.launch {
            runCatching { container.noteRepository.addTag(activeNoteId, rawName) }
                .onFailure { showNotice(it.message ?: "添加标签失败") }
        }
    }

    fun removeTag(tagId: Long) {
        viewModelScope.launch {
            runCatching { container.noteRepository.removeTag(activeNoteId, tagId) }
                .onFailure { showNotice(it.message ?: "移除标签失败") }
        }
    }

    // ---------------------------------------------------------------- polish

    fun openPolish(initialScope: PolishScope) {
        val s = _state.value
        val hasText = s.blocks.any { it.isTextBearing() && it.text.isNotBlank() }
        if (!hasText) {
            showNotice("还没有可润色的文字")
            return
        }
        val focused = s.focusedBlockId?.let { id -> s.blocks.firstOrNull { it.id == id } }
        val scope = if (initialScope == PolishScope.CURRENT && (focused == null || !focused.isTextBearing() || focused.text.isBlank())) {
            PolishScope.WHOLE
        } else {
            initialScope
        }
        _state.update { it.copy(polish = PolishUiState.Configuring(scope)) }
    }

    fun changePolishScope(scope: PolishScope) {
        _state.update { current ->
            val p = current.polish
            if (p is PolishUiState.Configuring) current.copy(polish = PolishUiState.Configuring(scope)) else current
        }
    }

    fun reopenPolish(scope: PolishScope) {
        polishJob?.cancel()
        _state.update { it.copy(polish = PolishUiState.Configuring(scope)) }
    }

    fun runPolish(style: PolishStyle, instruction: String) {
        val currentPolish = _state.value.polish
        val scope = when (currentPolish) {
            is PolishUiState.Configuring -> currentPolish.scope
            is PolishUiState.Error -> currentPolish.scope
            is PolishUiState.Preview -> currentPolish.scope
            else -> PolishScope.WHOLE
        }
        val snapshot = _state.value
        val ids = when (scope) {
            PolishScope.WHOLE -> snapshot.blocks.filter { it.isTextBearing() && it.text.isNotBlank() }.map { it.id }
            PolishScope.CURRENT -> listOfNotNull(snapshot.focusedBlockId)
                .filter { id -> snapshot.blocks.any { it.id == id && it.isTextBearing() && it.text.isNotBlank() } }
        }.ifEmpty { snapshot.blocks.filter { it.isTextBearing() && it.text.isNotBlank() }.map { it.id } }
        if (ids.isEmpty()) {
            _state.update { it.copy(polish = PolishUiState.Error("没有可润色的文本", scope)) }
            return
        }
        _state.update { it.copy(polish = PolishUiState.Loading(scope, style)) }
        polishJob?.cancel()
        polishJob = viewModelScope.launch {
            val result = runCatching { container.aiRepository.polish(activeNoteId, ids, style, instruction) }
                .getOrElse { PolishResult.Error(it.message ?: "AI 润色失败，请重试") }
            val blocksNow = _state.value.blocks
            when (result) {
                is PolishResult.Success -> {
                    val items = ids.mapNotNull { id ->
                        val original = blocksNow.firstOrNull { it.id == id }?.text ?: return@mapNotNull null
                        val revised = result.revisions[id]?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                        if (revised == original) null else PolishRevisionItem(id, original, revised, accepted = true)
                    }
                    if (items.isEmpty()) {
                        _state.update { it.copy(polish = PolishUiState.Error("AI 认为这些文字已经很好了，没有给出修改。", scope)) }
                    } else {
                        _state.update { it.copy(polish = PolishUiState.Preview(style, scope, items)) }
                    }
                }
                is PolishResult.NeedsSetup -> _state.update { it.copy(polish = PolishUiState.Error(result.message, scope)) }
                is PolishResult.Error -> _state.update { it.copy(polish = PolishUiState.Error(result.message, scope)) }
            }
        }
    }

    fun togglePolishItem(blockId: String) {
        _state.update { s ->
            val p = s.polish
            if (p is PolishUiState.Preview) {
                s.copy(polish = p.copy(items = p.items.map { if (it.blockId == blockId) it.copy(accepted = !it.accepted) else it }))
            } else s
        }
    }

    fun applyPolish() {
        val p = _state.value.polish as? PolishUiState.Preview ?: return
        val accepted = p.items.filter { it.accepted }
        if (accepted.isEmpty()) {
            showNotice("请至少保留一处修改")
            return
        }
        val before = _state.value.blocks
        val replacements = accepted.associate { it.blockId to it.revised }
        val updated = before.map { block -> replacements[block.id]?.let { block.copy(text = it) } ?: block }
        val snapshot = _state.value
        saveJob?.cancel()
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching { container.noteRepository.saveNote(snapshot.noteId, snapshot.title, snapshot.titleAuto, updated, revisionReason = "POLISH") }
                    .getOrDefault(false)
            }
            if (ok) {
                lastPolishBefore = before
                dirty = false
                _state.update {
                    it.copy(
                        blocks = updated,
                        polish = PolishUiState.Hidden,
                        savedAt = System.currentTimeMillis(),
                        notice = EditorNotice(System.nanoTime(), "已润色 ${accepted.size} 处", actionLabel = "撤销", undoPolish = true),
                    )
                }
            } else {
                _state.update { it.copy(polish = PolishUiState.Hidden) }
                showNotice("润色保存失败，请重试")
            }
        }
    }

    fun undoPolish() {
        val before = lastPolishBefore ?: return
        val snapshot = _state.value
        saveJob?.cancel()
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching { container.noteRepository.saveNote(snapshot.noteId, snapshot.title, snapshot.titleAuto, before) }.getOrDefault(false)
            }
            if (ok) {
                dirty = false
                lastPolishBefore = null
                _state.update {
                    it.copy(blocks = before, savedAt = System.currentTimeMillis(), notice = EditorNotice(System.nanoTime(), "已撤销润色"))
                }
            } else {
                showNotice("撤销失败，请重试")
            }
        }
    }

    fun dismissPolish() {
        polishJob?.cancel()
        _state.update { it.copy(polish = PolishUiState.Hidden) }
    }

    // ---------------------------------------------------------------- misc

    fun toggleOutline() {
        _state.update { it.copy(outlineOpen = !it.outlineOpen) }
    }

    fun clearNotice(id: Long) {
        _state.update { s -> if (s.notice?.id == id) s.copy(notice = null) else s }
    }

    fun showNotice(text: String) {
        _state.update { it.copy(notice = EditorNotice(System.nanoTime(), text)) }
    }

    fun flushAndExit(onDone: () -> Unit) {
        viewModelScope.launch {
            if (_state.value.recording) {
                showNotice("请先结束录音，再离开编辑页")
                return@launch
            }
            saveJob?.cancel()
            // Only on exiting the editor: restore persisted/derived title if the user left the title blank.
            if (_state.value.title.isBlank() && _state.value.noteId > 0) {
                val fallback = withContext(Dispatchers.IO) {
                    runCatching { container.noteRepository.observeNote(_state.value.noteId).first()?.note?.title }.getOrNull()
                }
                if (!fallback.isNullOrBlank()) {
                    titleDirty = true
                    dirty = true
                    _state.update { it.copy(title = fallback, titleAuto = true) }
                }
            }
            saveNow()
            onDone()
        }
    }

    private fun markEdited() {
        dirty = true
        editEpoch++
    }

    private fun scheduleSave(delayMs: Long = 600) {
        dirty = true
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(delayMs)
            saveNow()
        }
    }

    private suspend fun saveNow() {
        saveMutex.withLock {
            if (!dirty) return
            val snapshot = _state.value
            if (snapshot.noteId <= 0) return
            val epochAtStart = editEpoch
            saveInFlight = true
            // Keep dirty=true across the DB write: clearing it early lets stale Room emissions revert local edits.
            _state.update { it.copy(saving = true) }
            val ok = withContext(Dispatchers.IO) {
                runCatching { container.noteRepository.saveNote(snapshot.noteId, snapshot.title, snapshot.titleAuto, snapshot.blocks) }
                    .getOrDefault(false)
            }
            saveInFlight = false
            if (ok) {
                if (editEpoch == epochAtStart) {
                    dirty = false
                    // Blank title must stay blank while editing (DB stores a fallback title only); restore on exit.
                    if (snapshot.title.isNotBlank()) titleDirty = false
                } else {
                    dirty = true
                }
                _state.update { it.copy(saving = false, savedAt = System.currentTimeMillis()) }
            } else {
                dirty = true
                _state.update { it.copy(saving = false) }
                showNotice("保存失败，请重试")
            }
            // If the user kept typing during the IO save, schedule a follow-up save (not just a bare dirty flag).
            if (dirty && editEpoch != epochAtStart) {
                viewModelScope.launch {
                    delay(250)
                    saveNow()
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        if (recordingPollJob != null || _state.value.recording) {
            runCatching { recorder.cancel() }
            recordingFile?.delete()
            recordingFile = null
        }
        audioPlayer.stop()
        if (dirty) {
            val snapshot = _state.value
            if (snapshot.noteId > 0) {
                runCatching {
                    runBlocking(Dispatchers.IO) {
                        container.noteRepository.saveNote(snapshot.noteId, snapshot.title, snapshot.titleAuto, snapshot.blocks)
                    }
                }
            }
        }
        // If we still hold a temp recording, clean it up.
        recordingFile?.delete()
    }

    companion object {
        val TEXT_TYPES = setOf(
            BlockType.PARAGRAPH,
            BlockType.HEADING1,
            BlockType.HEADING2,
            BlockType.HEADING3,
            BlockType.CHECKLIST,
            BlockType.QUOTE,
            BlockType.CALLOUT,
            BlockType.CODE,
        )
    }
}
