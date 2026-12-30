package com.refract.study.feature.bubble

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CropFree
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.refract.study.core.AppContainer
import com.refract.study.core.RefractApp
import com.refract.study.core.media.AudioRecorder
import com.refract.study.core.model.SearchQuery
import com.refract.study.core.model.SearchResult
import com.refract.study.core.model.Tag
import com.refract.study.designsystem.component.MultiImagePickerContract
import com.refract.study.designsystem.component.GlassPanel
import com.refract.study.designsystem.component.IconLabelButton
import com.refract.study.designsystem.component.LabInfinityLogo
import com.refract.study.designsystem.component.LimeAction
import com.refract.study.designsystem.component.TagChip
import com.refract.study.designsystem.component.TagTone
import com.refract.study.designsystem.component.Waveform
import com.refract.study.designsystem.theme.Refract
import com.refract.study.designsystem.theme.RefractMotion
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

data class QuickCaptureUiState(
    val text: String = "",
    val imageUris: List<Uri> = emptyList(),
    val recording: Boolean = false,
    val recordingElapsedMs: Long = 0L,
    val recordedFile: File? = null,
    val recordedDurationMs: Long? = null,
    val saving: Boolean = false,
    val saved: Boolean = false,
    val error: String? = null,
    val tags: List<Tag> = emptyList(),
    val selectedTagIds: Set<Long> = emptySet(),
    val searchQuery: String = "",
    val searchResults: List<SearchResult> = emptyList(),
    val searching: Boolean = false,
)

class QuickCaptureViewModel(private val container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(QuickCaptureUiState())
    val state: StateFlow<QuickCaptureUiState> = _state.asStateFlow()

    private val recorder = AudioRecorder(container.appContext)
    private var activeRecordFile: File? = null
    private var pollJob: Job? = null
    private var searchJob: Job? = null

    private val draftFile = File(container.appContext.filesDir, "quick_capture_draft.json")
    private val draftAssetDir = File(container.appContext.filesDir, "draft_assets").apply { mkdirs() }
    private val draftLock = Any()

    init {
        restoreDraft()
        viewModelScope.launch {
            container.taxonomyRepository.tags.collect { tags -> _state.update { it.copy(tags = tags) } }
        }
    }

    fun setText(value: String) {
        _state.update { it.copy(text = value.take(4000), error = null) }
        persistDraft()
    }

    fun addImages(uris: List<Uri>) {
        if (uris.isEmpty()) return
        _state.update { s -> s.copy(imageUris = (s.imageUris + uris).distinct().take(20), error = null) }
        persistDraft()
        // Copy external gallery URIs into app-private storage immediately so draft images never expire.
        viewModelScope.launch(Dispatchers.IO) {
            val mapping = HashMap<Uri, Uri>()
            for (u in uris) {
                val local = copyIntoDraftAssets(u) ?: continue
                mapping[u] = Uri.fromFile(local)
            }
            if (mapping.isNotEmpty()) {
                _state.update { s -> s.copy(imageUris = s.imageUris.map { mapping[it] ?: it }.distinct().take(20)) }
                persistDraft()
            }
        }
    }

    fun updateSearchQuery(query: String) {
        val cleaned = query.take(80)
        searchJob?.cancel()
        _state.update { it.copy(searchQuery = cleaned) }
        if (cleaned.isBlank()) {
            _state.update { it.copy(searchResults = emptyList(), searching = false) }
            return
        }
        _state.update { it.copy(searching = true) }
        searchJob = viewModelScope.launch {
            delay(150)
            val results = runCatching {
                container.searchRepository.search(SearchQuery(text = cleaned))
            }.getOrDefault(emptyList())
            _state.update { it.copy(searchResults = results.take(5), searching = false) }
        }
    }

    fun removeImage(uri: Uri) {
        _state.update { s -> s.copy(imageUris = s.imageUris.filterNot { it == uri }) }
        persistDraft()
    }

    fun toggleTag(tagId: Long) {
        _state.update { s ->
            s.copy(selectedTagIds = if (tagId in s.selectedTagIds) s.selectedTagIds - tagId else s.selectedTagIds + tagId)
        }
        persistDraft()
    }

    fun startRecording() {
        if (_state.value.recording || _state.value.saving) return
        val file = container.assetStore.newTempAudioFile()
        val started = recorder.start(file)
        if (started.isFailure) {
            file.delete()
            _state.update { it.copy(error = "无法开始录音：${started.exceptionOrNull()?.message ?: "麦克风不可用"}") }
            return
        }
        activeRecordFile = file
        _state.update { it.copy(recording = true, recordingElapsedMs = 0L, error = null) }
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            while (_state.value.recording) {
                _state.update { it.copy(recordingElapsedMs = recorder.elapsedMs()) }
                delay(90)
            }
        }
    }

    fun stopRecording() {
        if (!_state.value.recording) return
        pollJob?.cancel()
        pollJob = null
        val file = activeRecordFile
        activeRecordFile = null
        val duration = recorder.stop()
        if (file == null || !file.exists() || duration == null || file.length() < 1024L) {
            file?.delete()
            _state.update { it.copy(recording = false, recordingElapsedMs = 0L, error = "录音太短，未保存") }
            persistDraft()
            return
        }
        val previous = _state.value.recordedFile
        if (previous != null && previous.absolutePath != file.absolutePath) previous.delete()
        _state.update {
            it.copy(
                recording = false,
                recordingElapsedMs = duration,
                recordedFile = file,
                recordedDurationMs = duration,
                error = null,
            )
        }
        persistDraft()
    }

    fun cancelRecording() {
        if (!_state.value.recording) return
        pollJob?.cancel()
        pollJob = null
        recorder.cancel()
        activeRecordFile?.delete()
        activeRecordFile = null
        _state.update { it.copy(recording = false, recordingElapsedMs = 0L) }
        persistDraft()
    }

    fun removeRecorded() {
        _state.value.recordedFile?.delete()
        _state.update { it.copy(recordedFile = null, recordedDurationMs = null, recordingElapsedMs = 0L) }
        persistDraft()
    }

    fun save() {
        val s = _state.value
        if (s.saving || s.recording || s.saved) return
        if (s.text.isBlank() && s.imageUris.isEmpty() && s.recordedFile == null) {
            _state.update { it.copy(error = "写点什么，或添加图片 / 录音后再保存") }
            return
        }
        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            val result = runCatching {
                container.mediaRepository.saveQuickCapture(
                    text = s.text,
                    imageUris = s.imageUris,
                    recordedTemp = s.recordedFile,
                    recordedDurationMs = s.recordedDurationMs,
                    tags = s.tags.filter { it.id in s.selectedTagIds }.map { it.name },
                )
            }
            result.fold(
                onSuccess = {
                    clearPersistedDraftAndTempAssets()
                    _state.update {
                        it.copy(
                            saving = false,
                            saved = true,
                            text = "",
                            imageUris = emptyList(),
                            selectedTagIds = emptySet(),
                            recordedFile = null,
                            recordingElapsedMs = 0L,
                        )
                    }
                    container.messages.show("已保存到待整理，识别将在后台继续")
                },
                onFailure = { error ->
                    _state.update { it.copy(saving = false, error = error.message ?: "保存失败，请重试") }
                },
            )
        }
    }

    fun showError(message: String) {
        _state.update { it.copy(error = message) }
    }

    /** Called on panel close (X button, outside tap, or ViewModel cleared): keeps text/images/tags/audio draft. */
    fun persistDraftOnClose() {
        if (_state.value.recording) stopRecording()
        persistDraft()
    }

    /** Explicit user-triggered draft clear. */
    fun clearDraft() {
        if (_state.value.recording) cancelRecording()
        if (!_state.value.saved) {
            _state.value.recordedFile?.delete()
        }
        clearPersistedDraftAndTempAssets()
        _state.update {
            it.copy(
                text = "",
                imageUris = emptyList(),
                selectedTagIds = emptySet(),
                recordedFile = null,
                recordedDurationMs = null,
                recordingElapsedMs = 0L,
                error = null,
                saved = false,
            )
        }
        persistDraft()
    }

    private fun persistDraft() {
        synchronized(draftLock) {
            runCatching { writeDraftJsonLocked() }
        }
    }

    private fun writeDraftJsonLocked() {
        val s = _state.value
        if (s.text.isBlank() && s.imageUris.isEmpty() && s.recordedFile == null && s.selectedTagIds.isEmpty()) {
            draftFile.delete()
            return
        }
        val imgArr = JSONArray()
        s.imageUris.forEach { imgArr.put(it.toString()) }
        val tagArr = JSONArray()
        s.selectedTagIds.sorted().forEach { tagArr.put(it) }
        val root = JSONObject()
            .put("text", s.text)
            .put("imageUris", imgArr)
            .put("tagIds", tagArr)
            .put("recordedPath", s.recordedFile?.absolutePath ?: JSONObject.NULL)
            .put("recordedDurationMs", s.recordedDurationMs ?: JSONObject.NULL)
        val tmp = File(draftFile.parentFile, "quick_capture_draft.tmp")
        tmp.writeText(root.toString(), Charsets.UTF_8)
        if (!tmp.renameTo(draftFile)) {
            draftFile.writeText(root.toString(), Charsets.UTF_8)
            tmp.delete()
        }
    }

    private fun restoreDraft() {
        if (!draftFile.exists()) return
        runCatching {
            val root = JSONObject(draftFile.readText(Charsets.UTF_8))
            val imgs = ArrayList<Uri>()
            root.optJSONArray("imageUris")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val u = Uri.parse(arr.optString(i))
                    if (u.scheme != "file" || File(u.path.orEmpty()).exists()) imgs.add(u)
                }
            }
            val ids = LinkedHashSet<Long>()
            root.optJSONArray("tagIds")?.let { arr ->
                for (i in 0 until arr.length()) ids.add(arr.optLong(i))
            }
            val recFile = if (!root.isNull("recordedPath")) {
                root.optString("recordedPath", null)?.let(::File)?.takeIf { it.exists() && it.length() > 0L }
            } else {
                null
            }
            val dur = if (!root.isNull("recordedDurationMs")) root.optLong("recordedDurationMs") else null
            _state.update {
                it.copy(
                    text = root.optString("text", "").take(4000),
                    imageUris = imgs,
                    selectedTagIds = ids,
                    recordedFile = recFile,
                    recordedDurationMs = recFile?.let { dur },
                    recordingElapsedMs = recFile?.let { dur ?: 0L } ?: 0L,
                )
            }
        }
    }

    private fun clearPersistedDraftAndTempAssets() {
        synchronized(draftLock) { runCatching { draftFile.delete() } }
        draftAssetDir.listFiles()?.forEach { f -> runCatching { f.delete() } }
    }

    private fun copyIntoDraftAssets(source: Uri): File? {
        return runCatching {
            if (source.scheme == "file") {
                val existing = File(source.path.orEmpty())
                if (existing.exists() && existing.canonicalPath.startsWith(draftAssetDir.canonicalPath)) return existing
            }
            val mime = runCatching { container.appContext.contentResolver.getType(source) }.getOrNull()
            val ext = when {
                mime?.contains("png") == true -> "png"
                mime?.contains("webp") == true -> "webp"
                mime?.contains("gif") == true -> "gif"
                else -> "jpg"
            }
            val outFile = File(draftAssetDir, "draft-${UUID.randomUUID()}.$ext")
            container.appContext.contentResolver.openInputStream(source)?.use { input ->
                outFile.outputStream().use { output -> input.copyTo(output) }
            } ?: return null
            if (outFile.length() <= 0L) {
                outFile.delete()
                null
            } else {
                outFile
            }
        }.getOrNull()
    }

    override fun onCleared() {
        pollJob?.cancel()
        if (_state.value.recording) {
            runCatching { recorder.cancel() }
            activeRecordFile?.delete()
        }
        activeRecordFile = null
        // Persist rather than delete: closing/reopening the panel must restore the draft.
        persistDraftOnClose()
        super.onCleared()
    }
}
@Composable
fun QuickCaptureScreen(
    viewModel: QuickCaptureViewModel,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
    onStartCropScreenshot: (() -> Unit)? = null,
    onOpenNote: (Long) -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val c = Refract.colors
    val context = LocalContext.current
    val focusRequester = remember { FocusRequester() }
    var autoFocused by remember { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(MultiImagePickerContract()) { uris ->
        viewModel.addImages(uris)
    }
    val micPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.startRecording() else viewModel.showError("需要麦克风权限才能录音")
    }
    val requestRecord: () -> Unit = {
        if (state.recording) {
            viewModel.stopRecording()
        } else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            viewModel.startRecording()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(state.saved) {
        if (state.saved) onFinish()
    }
    LaunchedEffect(Unit) {
        if (!autoFocused) {
            autoFocused = true
            if (!state.recording) runCatching { focusRequester.requestFocus() }
        }
    }

    val motion = Refract.motionEnabled
    val entrance = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(motion) {
        if (motion) {
            entrance.snapTo(0f)
            entrance.animateTo(1f, tween(durationMillis = 360, easing = RefractMotion.Emphasized))
        } else {
            entrance.snapTo(1f)
        }
    }

    val labBlack = Color(0xFF0B0C0A)
    val labPaper = Color(0xFFF5F4F0)
    val squareShape = RoundedCornerShape(2.dp)

    GlassPanel(
        modifier = modifier
            .widthIn(max = 540.dp)
            .fillMaxWidth()
            .heightIn(max = 660.dp)
            .graphicsLayer {
                val p = entrance.value.coerceIn(0f, 1f)
                alpha = p
                translationY = (1f - p) * 32.dp.toPx()
            },
        strong = true,
        radius = 4.dp,
        contentPadding = PaddingValues(0.dp),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(labBlack)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(44.dp)
                            .clip(squareShape)
                            .background(Color(0xFF161815))
                            .border(1.dp, labPaper.copy(alpha = 0.24f), squareShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        LabInfinityLogo(Modifier.size(width = 30.dp, height = 20.dp), color = labPaper)
                        Box(Modifier.align(Alignment.BottomStart).padding(3.dp).size(4.dp).background(c.acid))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("QUICK CAPTURE / 速记", style = Refract.type.label, color = labPaper.copy(alpha = 0.72f))
                        Spacer(Modifier.height(3.dp))
                        Text("收进一束光", style = Refract.type.display.copy(fontSize = 24.sp, lineHeight = 28.sp, color = labPaper), color = labPaper)
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(
                        Modifier
                            .size(36.dp)
                            .clip(squareShape)
                            .border(1.dp, labPaper.copy(alpha = 0.28f), squareShape)
                            .clickable(role = Role.Button) {
                                viewModel.persistDraftOnClose()
                                onFinish()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = "关闭速记", tint = labPaper, modifier = Modifier.size(18.dp))
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(2.dp).background(c.acid))

            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                // Quick search across titles / body / tags -> jump straight into note browse & edit.
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(4.dp).background(c.acid))
                    Spacer(Modifier.width(6.dp))
                    Text("SEARCH / 快捷搜索笔记", style = Refract.type.monoSmall, color = c.inkSecondary, modifier = Modifier.weight(1f))
                    Text("点击结果跳转浏览与编辑", style = Refract.type.monoSmall.copy(fontSize = 8.5.sp), color = c.inkTertiary)
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .clip(squareShape)
                        .background(c.glassFill)
                        .border(1.dp, c.glassStroke, squareShape)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.Search, contentDescription = null, tint = c.inkSecondary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    BasicTextField(
                        value = state.searchQuery,
                        onValueChange = viewModel::updateSearchQuery,
                        singleLine = true,
                        textStyle = Refract.type.bodySmall.copy(color = c.inkPrimary, fontSize = 13.sp),
                        cursorBrush = SolidColor(c.inkPrimary),
                        modifier = Modifier.weight(1f),
                        decorationBox = { inner ->
                            if (state.searchQuery.isEmpty()) {
                                Text("输入标题、正文或标签关键词…", style = Refract.type.bodySmall, color = c.inkTertiary)
                            }
                            inner()
                        },
                    )
                    if (state.searchQuery.isNotEmpty()) {
                        Icon(
                            Icons.Outlined.Close,
                            contentDescription = "清空搜索",
                            tint = c.inkSecondary,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable(role = Role.Button) { viewModel.updateSearchQuery("") },
                        )
                    }
                }
                if (state.searchQuery.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(squareShape)
                            .background(c.glassFillStrong)
                            .border(1.dp, c.glassStroke, squareShape),
                    ) {
                        if (state.searchResults.isEmpty()) {
                            Text(
                                if (state.searching) "正在检索档案…" else "未找到匹配「${state.searchQuery}」的笔记",
                                style = Refract.type.bodySmall,
                                color = c.inkTertiary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            )
                        } else {
                            state.searchResults.forEachIndexed { index, item ->
                                if (index > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(c.glassStroke))
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable(role = Role.Button) { onOpenNote(item.noteId) }
                                        .padding(horizontal = 10.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(item.title.ifBlank { "未命名笔记" }, style = Refract.type.bodySmall.copy(fontWeight = FontWeight.Bold), color = c.inkPrimary, maxLines = 1)
                                        if (item.snippet.isNotBlank()) {
                                            Text(item.snippet.replace('\n', ' '), style = Refract.type.monoSmall.copy(fontSize = 9.sp), color = c.inkSecondary, maxLines = 1)
                                        }
                                    }
                                    Icon(Icons.Outlined.ChevronRight, contentDescription = "打开笔记", tint = c.inkSecondary, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(c.glassStroke))
                Spacer(Modifier.height(12.dp))

                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(4.dp).background(c.inkPrimary))
                    Spacer(Modifier.width(6.dp))
                    Text("INPUT / 记录内容", style = Refract.type.monoSmall, color = c.inkSecondary)
                    Spacer(Modifier.weight(1f))
                    val hasDraft = state.text.isNotBlank() || state.imageUris.isNotEmpty() || state.recordedFile != null || state.selectedTagIds.isNotEmpty()
                    if (hasDraft) {
                        Text(
                            "清空草稿",
                            style = Refract.type.monoSmall.copy(fontSize = 9.sp),
                            color = c.inkSecondary,
                            modifier = Modifier
                                .clickable(role = Role.Button) { viewModel.clearDraft() }
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    Text("${state.text.length} / 4000", style = Refract.type.monoSmall, color = c.inkTertiary)
                }
                Spacer(Modifier.height(6.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 104.dp, max = 176.dp)
                        .clip(squareShape)
                        .background(c.bgBase.copy(alpha = if (c.isDark) 0.65f else 0.48f))
                        .border(1.dp, c.glassStroke, squareShape)
                        .padding(12.dp),
                ) {
                    BasicTextField(
                        value = state.text,
                        onValueChange = viewModel::setText,
                        textStyle = Refract.type.bodyLarge.copy(color = c.inkPrimary),
                        cursorBrush = SolidColor(c.amber),
                        modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                        decorationBox = { inner ->
                            Box {
                                if (state.text.isEmpty()) {
                                    Text("记下此刻的想法…", style = Refract.type.bodyLarge, color = c.inkTertiary.copy(alpha = 0.85f))
                                }
                                inner()
                            }
                        },
                    )
                }

                if (state.imageUris.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        state.imageUris.forEach { uri ->
                            Box(Modifier.size(72.dp)) {
                                AsyncImage(
                                    model = uri,
                                    contentDescription = "待保存图片",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(squareShape)
                                        .background(c.bgDepth.copy(alpha = 0.4f))
                                        .border(1.dp, c.glassStroke, squareShape),
                                )
                                Box(
                                    Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(3.dp)
                                        .size(22.dp)
                                        .clip(squareShape)
                                        .background(labBlack.copy(alpha = 0.88f))
                                        .clickable(role = Role.Button) { viewModel.removeImage(uri) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Outlined.Close, contentDescription = "移除图片", tint = labPaper, modifier = Modifier.size(13.dp))
                                }
                            }
                        }
                    }
                }

                state.recordedFile?.let { file ->
                    Spacer(Modifier.height(10.dp))
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(squareShape)
                            .background(c.glassFill)
                            .border(1.dp, c.glassStroke, squareShape)
                            .padding(horizontal = 11.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier.size(32.dp).clip(squareShape).background(labBlack),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Outlined.GraphicEq, contentDescription = null, tint = labPaper, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("录音已就绪", style = Refract.type.bodySmall.copy(fontWeight = FontWeight.Bold), color = c.inkPrimary)
                            Text(
                                "${formatQuickDuration(state.recordedDurationMs ?: 0L)} · ${file.name}",
                                style = Refract.type.monoSmall,
                                color = c.inkSecondary,
                                maxLines = 1,
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Box(
                            Modifier
                                .clip(squareShape)
                                .border(1.dp, c.danger.copy(alpha = 0.42f), squareShape)
                                .clickable(role = Role.Button) { viewModel.removeRecorded() }
                                .padding(horizontal = 9.dp, vertical = 5.dp),
                        ) {
                            Text("删除", style = Refract.type.bodySmall.copy(fontWeight = FontWeight.Medium, fontSize = 12.sp), color = c.danger)
                        }
                    }
                }

                if (state.recording) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(squareShape)
                            .background(c.glassFill)
                            .border(1.dp, c.glassStroke, squareShape)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(8.dp).background(c.amber))
                        Spacer(Modifier.width(7.dp))
                        Text(formatQuickDuration(state.recordingElapsedMs), style = Refract.type.mono.copy(fontWeight = FontWeight.Bold), color = c.inkPrimary)
                        Spacer(Modifier.width(8.dp))
                        Waveform(Modifier.weight(1f).height(28.dp), active = true, progress = 1f)
                        Spacer(Modifier.width(8.dp))
                        LimeAction(text = "完成", icon = Icons.Outlined.Stop, compact = true, onClick = viewModel::stopRecording)
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "取消",
                            style = Refract.type.bodySmall.copy(fontSize = 12.sp),
                            color = c.inkSecondary,
                            modifier = Modifier
                                .clip(squareShape)
                                .border(1.dp, c.glassStroke, squareShape)
                                .clickable(role = Role.Button) { viewModel.cancelRecording() }
                                .padding(horizontal = 8.dp, vertical = 7.dp),
                        )
                    }
                }

                if (state.tags.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(4.dp).background(c.amber))
                        Spacer(Modifier.width(6.dp))
                        Text("标签（可选）", style = Refract.type.monoSmall, color = c.inkSecondary, modifier = Modifier.weight(1f))
                        Text("TAGS", style = Refract.type.monoSmall, color = c.inkTertiary)
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        state.tags.sortedBy { it.name.lowercase() }.take(14).forEach { tag ->
                            val selected = tag.id in state.selectedTagIds
                            TagChip(
                                label = tag.name,
                                tone = if (selected) TagTone.SELECTED else TagTone.NEUTRAL,
                                leadingText = if (selected) "✓" else "#",
                                onClick = { viewModel.toggleTag(tag.id) },
                            )
                        }
                    }
                }

                if (state.error != null) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(squareShape)
                            .background(c.danger.copy(alpha = 0.08f))
                            .border(1.dp, c.danger.copy(alpha = 0.38f), squareShape)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(5.dp).background(c.danger))
                        Spacer(Modifier.width(8.dp))
                        Text(state.error!!, style = Refract.type.bodySmall, color = c.danger, modifier = Modifier.weight(1f))
                    }
                }

                Spacer(Modifier.height(14.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(c.glassStroke))
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconLabelButton(
                            icon = Icons.Outlined.PhotoLibrary,
                            label = "图片(多选)",
                            enabled = !state.saving,
                            onClick = { imagePicker.launch(Unit) },
                        )
                        IconLabelButton(
                            icon = if (state.recording) Icons.Outlined.Stop else Icons.Outlined.Mic,
                            label = if (state.recording) "结束录音" else "录音",
                            selected = state.recording,
                            enabled = !state.saving,
                            onClick = requestRecord,
                        )
                        IconLabelButton(
                            icon = Icons.Outlined.CropFree,
                            label = "框选截图",
                            enabled = !state.saving && onStartCropScreenshot != null,
                            onClick = { onStartCropScreenshot?.invoke() },
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    LimeAction(
                        text = "保存",
                        icon = Icons.Outlined.Check,
                        enabled = !state.saving && !state.recording && (state.text.isNotBlank() || state.imageUris.isNotEmpty() || state.recordedFile != null),
                        loading = state.saving,
                        onClick = viewModel::save,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "保存到未分类收件箱，识别在后台继续",
                        style = Refract.type.monoSmall.copy(fontSize = 8.5.sp),
                        color = c.inkTertiary,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(6.dp))
                    Row(
                        modifier = Modifier
                            .clip(squareShape)
                            .background(labBlack)
                            .clickable(role = Role.Button) {
                                val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                                }
                                if (intent != null) {
                                    context.startActivity(intent)
                                    onFinish()
                                }
                            }
                            .padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(Modifier.size(4.dp).background(c.acid))
                        Text(
                            "打开折光 →",
                            style = Refract.type.monoSmall.copy(fontWeight = FontWeight.Bold, color = labPaper),
                            color = labPaper,
                        )
                    }
                }
            }
        }
    }
}

fun formatQuickDuration(ms: Long): String {
    val total = (ms.coerceAtLeast(0L) / 1000L)
    return String.format(java.util.Locale.getDefault(), "%02d:%02d", total / 60, total % 60)
}
