package com.refract.study.feature.bubble

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PhotoLibrary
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
import com.refract.study.core.model.Tag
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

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
)

class QuickCaptureViewModel(private val container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(QuickCaptureUiState())
    val state: StateFlow<QuickCaptureUiState> = _state.asStateFlow()

    private val recorder = AudioRecorder(container.appContext)
    private var activeRecordFile: File? = null
    private var pollJob: Job? = null

    init {
        viewModelScope.launch {
            container.taxonomyRepository.tags.collect { tags -> _state.update { it.copy(tags = tags) } }
        }
    }

    fun setText(value: String) {
        _state.update { it.copy(text = value.take(4000), error = null) }
    }

    fun addImages(uris: List<Uri>) {
        if (uris.isEmpty()) return
        _state.update { s -> s.copy(imageUris = (s.imageUris + uris).take(10), error = null) }
    }

    fun removeImage(uri: Uri) {
        _state.update { s -> s.copy(imageUris = s.imageUris.filterNot { it == uri }) }
    }

    fun toggleTag(tagId: Long) {
        _state.update { s ->
            s.copy(selectedTagIds = if (tagId in s.selectedTagIds) s.selectedTagIds - tagId else s.selectedTagIds + tagId)
        }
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
    }

    fun cancelRecording() {
        if (!_state.value.recording) return
        pollJob?.cancel()
        pollJob = null
        recorder.cancel()
        activeRecordFile?.delete()
        activeRecordFile = null
        _state.update { it.copy(recording = false, recordingElapsedMs = 0L) }
    }

    fun removeRecorded() {
        _state.value.recordedFile?.delete()
        _state.update { it.copy(recordedFile = null, recordedDurationMs = null, recordingElapsedMs = 0L) }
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
                    _state.update { it.copy(saving = false, saved = true, recordedFile = null) }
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

    fun discard() {
        if (_state.value.recording) cancelRecording()
        if (!_state.value.saved) {
            _state.value.recordedFile?.delete()
            _state.update { it.copy(recordedFile = null) }
        }
    }

    override fun onCleared() {
        pollJob?.cancel()
        if (_state.value.recording) {
            runCatching { recorder.cancel() }
            activeRecordFile?.delete()
        }
        activeRecordFile = null
        if (!_state.value.saved) _state.value.recordedFile?.delete()
        super.onCleared()
    }
}

@Composable
fun QuickCaptureScreen(
    viewModel: QuickCaptureViewModel,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val c = Refract.colors
    val context = LocalContext.current
    val focusRequester = remember { FocusRequester() }
    var autoFocused by remember { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { uris ->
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
                                viewModel.discard()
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
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(4.dp).background(c.inkPrimary))
                    Spacer(Modifier.width(6.dp))
                    Text("INPUT / 记录内容", style = Refract.type.monoSmall, color = c.inkSecondary)
                    Spacer(Modifier.weight(1f))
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
                            label = "图片",
                            enabled = !state.saving,
                            onClick = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        )
                        IconLabelButton(
                            icon = if (state.recording) Icons.Outlined.Stop else Icons.Outlined.Mic,
                            label = if (state.recording) "结束录音" else "录音",
                            selected = state.recording,
                            enabled = !state.saving,
                            onClick = requestRecord,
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
                                if (intent != null) context.startActivity(intent)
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
