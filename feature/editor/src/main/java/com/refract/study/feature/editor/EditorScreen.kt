package com.refract.study.feature.editor

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.refract.study.core.RefractApp
import com.refract.study.core.RefractVmFactory
import com.refract.study.core.model.BlockType
import com.refract.study.core.model.Tag
import com.refract.study.core.model.TagRef
import com.refract.study.core.model.headingLevel
import com.refract.study.core.model.isTextBearing
import com.refract.study.designsystem.component.ClosePill
import com.refract.study.designsystem.component.GlassIconButton
import com.refract.study.designsystem.component.GlassPanel
import com.refract.study.designsystem.component.LabSectionRule
import com.refract.study.designsystem.component.LimeAction
import com.refract.study.designsystem.component.PrismSpinner
import com.refract.study.designsystem.component.TagChip
import com.refract.study.designsystem.component.TagTone
import com.refract.study.designsystem.component.Waveform
import com.refract.study.designsystem.theme.Refract
import com.refract.study.designsystem.theme.RefractMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal val LabPlateBlack = Color(0xFF0B0C0A)
internal val LabPlatePaper = Color(0xFFF5F4F0)

@Composable
internal fun labTextFieldColors(): TextFieldColors {
    val c = Refract.colors
    return OutlinedTextFieldDefaults.colors(
        focusedTextColor = c.inkPrimary,
        unfocusedTextColor = c.inkPrimary,
        disabledTextColor = c.inkTertiary,
        cursorColor = c.inkPrimary,
        focusedBorderColor = c.inkPrimary,
        unfocusedBorderColor = c.glassStroke,
        disabledBorderColor = c.glassStroke,
        focusedContainerColor = Color.Transparent,
        unfocusedContainerColor = Color.Transparent,
        disabledContainerColor = Color.Transparent,
        focusedPlaceholderColor = c.inkTertiary,
        unfocusedPlaceholderColor = c.inkTertiary,
    )
}

@Composable
internal fun Modifier.labEntrance(
    index: Int = 0,
    stepMs: Int = 50,
    durationMs: Int = 380,
    riseDp: Float = 18f,
): Modifier {
    val motion = Refract.motionEnabled
    val progress = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(motion) {
        if (motion) {
            progress.snapTo(0f)
            val delayMs = (index.coerceIn(0, 10) * stepMs).toLong()
            if (delayMs > 0L) delay(delayMs)
            progress.animateTo(1f, tween(durationMillis = durationMs, easing = RefractMotion.LabPush))
        } else {
            progress.snapTo(1f)
        }
    }
    val density = LocalDensity.current.density
    return this.graphicsLayer {
        val p = progress.value
        alpha = p
        translationY = (1f - p) * riseDp * density
    }
}

@Composable
internal fun Modifier.labDialogEntrance(): Modifier {
    val motion = Refract.motionEnabled
    val progress = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(motion) {
        if (motion) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(durationMillis = 380, easing = RefractMotion.LabPush))
        } else {
            progress.snapTo(1f)
        }
    }
    val density = LocalDensity.current.density
    return this.graphicsLayer {
        val p = progress.value
        alpha = p
        translationY = (1f - p) * 36f * density
    }
}

@Composable
internal fun Modifier.labPressScale(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
    pressedScale: Float = 0.97f,
): Modifier {
    val motion = Refract.motionEnabled
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && motion && enabled) pressedScale else 1f,
        animationSpec = tween(durationMillis = 200, easing = RefractMotion.Snap),
        label = "lab-press-scale",
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun EditorScreen(
    noteId: Long,
    startRecording: Boolean,
    focusBlockId: String?,
    onBack: () -> Unit,
    onOpenAsrSettings: () -> Unit,
) {
    val context = LocalContext.current
    val container = remember(context) { (context.applicationContext as RefractApp).container }
    val viewModel: EditorViewModel = viewModel(
        key = "editor-$noteId-$startRecording",
        factory = RefractVmFactory(container) { EditorViewModel(it, noteId) },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val playback by viewModel.playback.collectAsStateWithLifecycle()
    val c = Refract.colors
    val motion = Refract.motionEnabled
    val wide = LocalConfiguration.current.screenWidthDp >= 900
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var showTagDialog by rememberSaveable { mutableStateOf(false) }
    var autoRecorded by rememberSaveable { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { uris ->
        uris.forEach { viewModel.addImage(it) }
    }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.addAudioFile(it) }
    }
    val micPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.startRecording() else viewModel.notifyRecordingPermissionDenied()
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

    fun jumpToBlock(blockId: String, closeOutline: Boolean = false) {
        val index = state.blocks.indexOfFirst { it.id == blockId }
        scope.launch {
            if (index >= 0) {
                listState.animateScrollToItem(index + 1)
                viewModel.setFocusedBlock(blockId)
            }
            if (closeOutline && state.outlineOpen) viewModel.toggleOutline()
        }
    }

    LaunchedEffect(state.loading, startRecording) {
        if (state.loading) return@LaunchedEffect
        if (startRecording && !autoRecorded) {
            autoRecorded = true
            requestRecord()
        }
        if (!focusBlockId.isNullOrBlank()) {
            val index = state.blocks.indexOfFirst { it.id == focusBlockId }
            if (index >= 0) {
                listState.animateScrollToItem(index + 1)
                viewModel.setFocusedBlock(focusBlockId)
            }
        }
    }

    BackHandler {
        when {
            state.polish !is PolishUiState.Hidden -> viewModel.dismissPolish()
            state.recording -> viewModel.stopRecording()
            !wide && state.outlineOpen -> viewModel.toggleOutline()
            else -> viewModel.flushAndExit(onBack)
        }
    }

    val notice = state.notice
    LaunchedEffect(notice?.id) {
        if (notice != null) {
            delay(if (notice.actionLabel != null) 8_000 else 3_200)
            viewModel.clearNotice(notice.id)
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
        ) {
            EditorTopBar(
                state = state,
                wide = wide,
                onBack = { viewModel.flushAndExit(onBack) },
                onToggleOutline = { viewModel.toggleOutline() },
                onOpenTags = { showTagDialog = true },
                onPolish = {
                    val focused = state.focusedBlockId?.let { id -> state.blocks.firstOrNull { it.id == id } }
                    val polishScope = if (focused != null && focused.isTextBearing() && focused.text.isNotBlank()) PolishScope.CURRENT else PolishScope.WHOLE
                    viewModel.openPolish(polishScope)
                },
            )

            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (state.loading) {
                    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Box(
                            Modifier
                                .size(76.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(LabPlateBlack),
                            contentAlignment = Alignment.Center,
                        ) {
                            PrismSpinner(size = 42.dp, lineColor = LabPlatePaper, nodeColor = c.acid)
                        }
                        Spacer(Modifier.height(16.dp))
                        Text("正在展开这一页…", style = Refract.type.mono, color = c.inkPrimary)
                        Spacer(Modifier.height(4.dp))
                        Text("LOADING // NOTE FILE", style = Refract.type.monoSmall, color = c.inkSecondary)
                    }
                } else {
                    Row(Modifier.fillMaxSize()) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            contentPadding = PaddingValues(top = 10.dp, bottom = 150.dp),
                        ) {
                            item(key = "editor-header") {
                                EditorHeaderBlock(
                                    state = state,
                                    onTitleChange = viewModel::updateTitle,
                                    onRemoveTag = viewModel::removeTag,
                                    onAddTag = { showTagDialog = true },
                                    modifier = Modifier
                                        .widthIn(max = 860.dp)
                                        .fillMaxWidth()
                                        .labEntrance(index = 0, stepMs = 0, riseDp = 14f)
                                        .padding(horizontal = 20.dp),
                                )
                            }
                            itemsIndexed(state.blocks, key = { _, block -> block.id }) { index, block ->
                                val focused = state.focusedBlockId == block.id
                                val pendingFocus = state.pendingFocusBlockId == block.id
                                BlockItem(
                                    block = block,
                                    index = index,
                                    total = state.blocks.size,
                                    vm = viewModel,
                                    assets = state.assets,
                                    playback = playback,
                                    focused = focused,
                                    pendingFocus = pendingFocus,
                                    onOpenAsrSettings = onOpenAsrSettings,
                                    modifier = Modifier
                                        .widthIn(max = 860.dp)
                                        .fillMaxWidth()
                                        .labEntrance(index = index, stepMs = 45, durationMs = 360, riseDp = 16f)
                                        .padding(horizontal = 20.dp, vertical = 4.dp),
                                )
                            }
                        }
                        if (wide && state.outlineOpen) {
                            EditorOutlinePanel(
                                blocks = state.blocks,
                                onJump = { jumpToBlock(it, closeOutline = false) },
                                modifier = Modifier
                                    .width(304.dp)
                                    .fillMaxHeight()
                                    .labEntrance(index = 0, stepMs = 0, riseDp = 12f)
                                    .padding(top = 8.dp, end = 20.dp, bottom = 132.dp),
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (state.recording) {
                        RecordingBar(
                            elapsedMs = state.recordingElapsedMs,
                            amplitude = state.recordingAmplitude,
                            onStop = viewModel::stopRecording,
                            onCancel = viewModel::cancelRecording,
                        )
                    }
                    EditorToolbar(
                        focusedType = state.focusedBlockId?.let { id -> state.blocks.firstOrNull { it.id == id }?.type },
                        recording = state.recording,
                        enabled = !state.loading && state.noteId > 0,
                        onType = viewModel::applyType,
                        onAddParagraph = { viewModel.addBlockAfter(state.focusedBlockId ?: state.blocks.lastOrNull()?.id, BlockType.PARAGRAPH) },
                        onPickImage = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        onPickAudio = { audioPicker.launch(arrayOf("audio/*")) },
                        onToggleRecord = requestRecord,
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = notice != null,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 20.dp, end = 20.dp, bottom = if (state.recording) 196.dp else 152.dp),
            enter = if (motion) {
                fadeIn(tween(RefractMotion.FastMs)) + slideInVertically(tween(380, easing = RefractMotion.LabPush)) { it / 2 }
            } else {
                EnterTransition.None
            },
            exit = if (motion) {
                fadeOut(tween(180)) + slideOutVertically(tween(220, easing = RefractMotion.LabSharp)) { it / 3 }
            } else {
                ExitTransition.None
            },
        ) {
            val n = notice
            if (n != null) {
                GlassPanel(
                    strong = true,
                    radius = 2.dp,
                    auroraEdge = true,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(6.dp).background(if (n.actionLabel != null) c.amber else c.acid).border(1.dp, LabPlateBlack))
                        Spacer(Modifier.width(10.dp))
                        Text(n.text, style = Refract.type.bodySmall, color = c.inkPrimary, modifier = Modifier.weight(1f, fill = false))
                        if (n.actionLabel != null) {
                            val actionInteraction = remember { MutableInteractionSource() }
                            Spacer(Modifier.width(14.dp))
                            Row(
                                modifier = Modifier
                                    .labPressScale(actionInteraction)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(LabPlateBlack)
                                    .clickable(
                                        interactionSource = actionInteraction,
                                        indication = null,
                                        role = Role.Button,
                                    ) {
                                        if (n.undoPolish) {
                                            viewModel.undoPolish()
                                        } else {
                                            viewModel.clearNotice(n.id)
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(Modifier.size(4.dp).background(c.acid))
                                Text(n.actionLabel, style = Refract.type.monoSmall.copy(fontSize = 11.sp), color = LabPlatePaper, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTagDialog) {
        EditorTagDialog(
            allTags = state.allTags,
            currentTags = state.tags,
            onDismiss = { showTagDialog = false },
            onAdd = { viewModel.addTag(it) },
            onRemove = { viewModel.removeTag(it) },
        )
    }

    if (!wide && state.outlineOpen) {
        Dialog(onDismissRequest = { viewModel.toggleOutline() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            EditorOutlinePanel(
                blocks = state.blocks,
                onJump = { jumpToBlock(it, closeOutline = true) },
                modifier = Modifier
                    .labDialogEntrance()
                    .fillMaxWidth()
                    .padding(24.dp)
                    .heightIn(max = 540.dp),
            )
        }
    }

    PolishDialog(
        polish = state.polish,
        onDismiss = viewModel::dismissPolish,
        onChangeScope = viewModel::changePolishScope,
        onRun = viewModel::runPolish,
        onReopen = viewModel::reopenPolish,
        onToggleItem = viewModel::togglePolishItem,
        onApply = viewModel::applyPolish,
    )
}

@Composable
private fun EditorTopBar(
    state: EditorUiState,
    wide: Boolean,
    onBack: () -> Unit,
    onToggleOutline: () -> Unit,
    onOpenTags: () -> Unit,
    onPolish: () -> Unit,
) {
    val c = Refract.colors
    val hasText = state.blocks.any { it.isTextBearingOrHasContent() }
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassIconButton(
                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = "返回笔记库",
                onClick = onBack,
                size = 38.dp,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(5.dp).background(LabPlateBlack))
                    Text("NOTE FILE // EDITOR", style = Refract.type.label, color = c.inkPrimary, maxLines = 1)
                }
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        Modifier
                            .size(5.dp)
                            .background(if (state.saving) c.amber else if (state.savedAt != null) c.acid else c.inkTertiary),
                    )
                    Text(
                        text = when {
                            state.saving -> "保存中…"
                            state.savedAt != null -> "已保存 " + SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(state.savedAt))
                            else -> "正在编辑…"
                        },
                        style = Refract.type.monoSmall,
                        color = c.inkSecondary,
                        maxLines = 1,
                    )
                }
            }
            if (wide) {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Outlined.FormatListBulleted,
                    contentDescription = if (state.outlineOpen) "收起大纲" else "打开大纲",
                    onClick = onToggleOutline,
                    tint = if (state.outlineOpen) c.inkPrimary else c.inkSecondary,
                    size = 38.dp,
                )
                Spacer(Modifier.width(6.dp))
            }
            GlassIconButton(
                icon = Icons.AutoMirrored.Outlined.Label,
                contentDescription = "编辑标签",
                onClick = onOpenTags,
                size = 38.dp,
            )
            Spacer(Modifier.width(8.dp))
            LimeAction(
                text = "润色",
                icon = Icons.Outlined.AutoAwesome,
                compact = true,
                enabled = hasText,
                onClick = onPolish,
            )
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(2.dp)) {
            Box(Modifier.width(48.dp).fillMaxHeight().background(LabPlateBlack))
            Box(Modifier.width(10.dp).fillMaxHeight().background(c.acid))
            Box(Modifier.weight(1f).fillMaxHeight().background(c.glassStroke))
        }
    }
}

private fun com.refract.study.core.model.NoteBlock.isTextBearingOrHasContent(): Boolean =
    isTextBearing() && text.isNotBlank()

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditorHeaderBlock(
    state: EditorUiState,
    onTitleChange: (String) -> Unit,
    onRemoveTag: (Long) -> Unit,
    onAddTag: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Refract.colors
    var titleValue by remember { mutableStateOf(TextFieldValue(state.title, TextRange(state.title.length))) }
    LaunchedEffect(state.title) {
        if (state.title != titleValue.text && state.titleAuto) {
            titleValue = TextFieldValue(state.title, TextRange(state.title.length))
        }
    }
    val charCount = state.blocks.sumOf { block -> block.text.count { !it.isWhitespace() } }
    val updated = SimpleDateFormat("MM.dd HH:mm", Locale.getDefault()).format(Date(state.savedAt ?: System.currentTimeMillis()))
    val fileCode = "NOTE FILE // " + if (state.noteId > 0L) "X-" + state.noteId.toString().padStart(3, '0') else "X-NEW"
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(2.dp))
                    .background(LabPlateBlack)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Box(Modifier.size(4.dp).background(c.acid))
                Text(fileCode, style = Refract.type.mono.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold), color = LabPlatePaper, maxLines = 1)
            }
            Spacer(Modifier.weight(1f))
            TagChip(
                label = if (state.titleAuto) "自动标题" else "手动标题",
                tone = TagTone.NEUTRAL,
                leadingText = "Aa",
            )
        }
        Spacer(Modifier.height(14.dp))
        BasicTextField(
            value = titleValue,
            onValueChange = { updatedValue ->
                titleValue = updatedValue
                onTitleChange(updatedValue.text)
            },
            textStyle = Refract.type.display.copy(
                fontSize = 40.sp,
                lineHeight = 48.sp,
                color = c.inkPrimary,
                fontWeight = FontWeight.Bold,
            ),
            cursorBrush = SolidColor(c.inkPrimary),
            modifier = Modifier.fillMaxWidth(),
            maxLines = 3,
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (titleValue.text.isEmpty()) {
                        Text("给这束光一个名字…", style = Refract.type.display.copy(fontSize = 40.sp, lineHeight = 48.sp), color = c.inkTertiary)
                    }
                    inner()
                }
            },
        )
        Spacer(Modifier.height(12.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            state.tags.forEach { tag ->
                TagChip(
                    label = tag.name,
                    tone = TagTone.DARK,
                    trailingIcon = Icons.Outlined.Close,
                    onTrailingClick = { onRemoveTag(tag.id) },
                    onClick = { onRemoveTag(tag.id) },
                )
            }
            TagChip(
                label = "添加标签",
                tone = TagTone.NEUTRAL,
                leadingText = "＋",
                onClick = onAddTag,
            )
        }
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(2.dp))
                .background(c.glassFill)
                .border(1.dp, c.glassStroke, RoundedCornerShape(2.dp))
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("UPDATED $updated", style = Refract.type.monoSmall, color = c.inkSecondary, maxLines = 1)
            Spacer(Modifier.width(10.dp))
            Box(Modifier.size(4.dp).background(c.amber))
            Spacer(Modifier.width(10.dp))
            Text("$charCount 字", style = Refract.type.monoSmall, color = c.inkSecondary, maxLines = 1)
            Spacer(Modifier.weight(1f))
            Text("BLOCKS ${state.blocks.size.toString().padStart(2, '0')}", style = Refract.type.monoSmall, color = c.inkSecondary, maxLines = 1)
            Spacer(Modifier.width(6.dp))
            Box(Modifier.size(4.dp).background(c.acid))
        }
        Spacer(Modifier.height(12.dp))
        LabSectionRule(label = "BLOCK SEQUENCE // BODY")
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun EditorToolbar(
    focusedType: BlockType?,
    recording: Boolean,
    enabled: Boolean,
    onType: (BlockType) -> Unit,
    onAddParagraph: () -> Unit,
    onPickImage: () -> Unit,
    onPickAudio: () -> Unit,
    onToggleRecord: () -> Unit,
) {
    GlassPanel(
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp).widthIn(max = 920.dp).fillMaxWidth(),
        strong = true,
        radius = 4.dp,
        auroraEdge = recording,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            ToolbarTextChip("正文", focusedType == BlockType.PARAGRAPH, enabled) { onType(BlockType.PARAGRAPH) }
            ToolbarTextChip("H1", focusedType == BlockType.HEADING1, enabled) { onType(BlockType.HEADING1) }
            ToolbarTextChip("H2", focusedType == BlockType.HEADING2, enabled) { onType(BlockType.HEADING2) }
            ToolbarTextChip("H3", focusedType == BlockType.HEADING3, enabled) { onType(BlockType.HEADING3) }
            ToolbarTextChip("待办", focusedType == BlockType.CHECKLIST, enabled) { onType(BlockType.CHECKLIST) }
            ToolbarTextChip("引用", focusedType == BlockType.QUOTE, enabled) { onType(BlockType.QUOTE) }
            ToolbarTextChip("高亮", focusedType == BlockType.CALLOUT, enabled) { onType(BlockType.CALLOUT) }
            ToolbarTextChip("代码", focusedType == BlockType.CODE, enabled) { onType(BlockType.CODE) }
            ToolbarTextChip("分隔", false, enabled) { onType(BlockType.DIVIDER) }
            ToolbarDivider()
            ToolbarIconChip(Icons.Outlined.Add, "分段", enabled, onClick = onAddParagraph)
            ToolbarIconChip(Icons.Outlined.Image, "图片", enabled, onClick = onPickImage)
            ToolbarIconChip(
                icon = if (recording) Icons.Outlined.Stop else Icons.Outlined.Mic,
                label = if (recording) "结束录音" else "录音",
                enabled = enabled,
                active = recording,
                onClick = onToggleRecord,
            )
            ToolbarIconChip(Icons.Outlined.UploadFile, "导入音频", enabled, onClick = onPickAudio)
        }
    }
}

@Composable
private fun ToolbarTextChip(label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val c = Refract.colors
    val motion = Refract.motionEnabled
    val shape = RoundedCornerShape(2.dp)
    val interaction = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        targetValue = if (selected) LabPlateBlack else Color.Transparent,
        animationSpec = if (motion) tween(RefractMotion.FastMs, easing = RefractMotion.LabSharp) else snap(),
        label = "toolbar-chip-bg",
    )
    val fg = if (selected) LabPlatePaper else c.inkSecondary
    Row(
        modifier = Modifier
            .labPressScale(interaction, enabled = enabled, pressedScale = 0.96f)
            .clip(shape)
            .background(bg)
            .then(if (selected) Modifier else Modifier.border(1.dp, c.glassStroke, shape))
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = if (selected) 9.dp else 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (selected) Box(Modifier.size(4.dp).background(c.acid))
        Text(
            label,
            style = Refract.type.bodySmall.copy(fontSize = 13.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
            color = fg.copy(alpha = if (enabled) 1f else 0.4f),
            maxLines = 1,
        )
    }
}

@Composable
private fun ToolbarIconChip(icon: ImageVector, label: String, enabled: Boolean, active: Boolean = false, onClick: () -> Unit) {
    val c = Refract.colors
    val shape = RoundedCornerShape(2.dp)
    val interaction = remember { MutableInteractionSource() }
    val bg = if (active) LabPlateBlack else Color.Transparent
    val fg = if (active) LabPlatePaper else c.inkPrimary
    Row(
        modifier = Modifier
            .labPressScale(interaction, enabled = enabled, pressedScale = 0.96f)
            .clip(shape)
            .background(bg)
            .border(1.dp, if (active) LabPlateBlack else c.glassStroke, shape)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = (if (active) c.acid else fg).copy(alpha = if (enabled) 1f else 0.4f),
            modifier = Modifier.size(16.dp),
        )
        Text(
            label,
            style = Refract.type.bodySmall.copy(fontSize = 13.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium),
            color = fg.copy(alpha = if (enabled) 1f else 0.4f),
            maxLines = 1,
        )
    }
}

@Composable
private fun ToolbarDivider() {
    val c = Refract.colors
    Box(Modifier.padding(horizontal = 5.dp).width(1.dp).height(24.dp).background(c.glassStroke))
}

@Composable
private fun RecordingBar(elapsedMs: Long, amplitude: Float, onStop: () -> Unit, onCancel: () -> Unit) {
    val c = Refract.colors
    val cancelInteraction = remember { MutableInteractionSource() }
    GlassPanel(
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp).widthIn(max = 920.dp).fillMaxWidth(),
        strong = true,
        radius = 4.dp,
        auroraEdge = true,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).background(c.amber).border(1.dp, LabPlateBlack))
            Spacer(Modifier.width(10.dp))
            Column {
                Text("REC // 正在录音", style = Refract.type.monoSmall, color = c.inkSecondary)
                Text(formatDuration(elapsedMs), style = Refract.type.title.copy(fontSize = 20.sp), color = c.inkPrimary)
            }
            Spacer(Modifier.width(14.dp))
            Waveform(
                modifier = Modifier.weight(1f).height(34.dp),
                active = true,
                progress = 1f,
                barColor = c.inkTertiary.copy(alpha = 0.4f),
                progressColor = c.inkPrimary,
            )
            Spacer(Modifier.width(12.dp))
            LimeAction(text = "完成", icon = Icons.Outlined.Stop, compact = true, onClick = onStop)
            Spacer(Modifier.width(6.dp))
            Box(
                Modifier
                    .labPressScale(cancelInteraction)
                    .clip(RoundedCornerShape(2.dp))
                    .background(c.glassFillStrong)
                    .border(1.dp, c.glassStroke, RoundedCornerShape(2.dp))
                    .clickable(interactionSource = cancelInteraction, indication = null, role = Role.Button, onClick = onCancel)
                    .padding(horizontal = 11.dp, vertical = 9.dp),
            ) {
                Text(
                    "取消",
                    style = Refract.type.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = c.inkSecondary,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun EditorOutlinePanel(
    blocks: List<com.refract.study.core.model.NoteBlock>,
    onJump: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Refract.colors
    val headings = blocks.mapIndexedNotNull { index, block ->
        val level = block.type.headingLevel()
        if (level != null && block.text.isNotBlank()) Triple(block.id, level, block.text) else null
    }
    GlassPanel(modifier = modifier, strong = true, radius = 4.dp, auroraEdge = headings.isNotEmpty(), contentPadding = PaddingValues(16.dp)) {
        Column(Modifier.fillMaxSize()) {
            LabSectionRule(label = "OUTLINE / 大纲")
            Spacer(Modifier.height(10.dp))
            if (headings.isEmpty()) {
                Text(
                    "把段落的类型设为 H1 / H2 / H3，标题会在这里组成可跳转的大纲。",
                    style = Refract.type.bodySmall,
                    color = c.inkSecondary,
                )
            } else {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                    headings.forEachIndexed { idx, (id, level, text) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (level == 1) c.glassFill else Color.Transparent)
                                .clickable(role = Role.Button) { onJump(id) }
                                .padding(start = ((level - 1) * 12).dp, top = 9.dp, bottom = 9.dp, end = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(if (level == 1) LabPlateBlack else c.glassFillStrong)
                                    .border(1.dp, if (level == 1) LabPlateBlack else c.glassStroke, RoundedCornerShape(2.dp))
                                    .padding(horizontal = 5.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    "H$level",
                                    style = Refract.type.mono.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                    color = if (level == 1) LabPlatePaper else c.inkSecondary,
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = text,
                                style = if (level == 1) Refract.type.body.copy(fontWeight = FontWeight.Bold) else Refract.type.bodySmall,
                                color = if (level == 1) c.inkPrimary else c.inkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (idx % 4 == 0) {
                                Spacer(Modifier.width(6.dp))
                                Box(Modifier.size(4.dp).background(c.acid))
                            }
                        }
                        Box(Modifier.fillMaxWidth().height(1.dp).background(c.glassStroke))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditorTagDialog(
    allTags: List<Tag>,
    currentTags: List<TagRef>,
    onDismiss: () -> Unit,
    onAdd: (String) -> Unit,
    onRemove: (Long) -> Unit,
) {
    val c = Refract.colors
    val currentIds = currentTags.map { it.id }.toSet()
    var input by remember { mutableStateOf("") }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        GlassPanel(
            modifier = Modifier.labDialogEntrance().padding(24.dp).widthIn(max = 520.dp).fillMaxWidth(),
            strong = true,
            radius = 4.dp,
            auroraEdge = true,
            contentPadding = PaddingValues(20.dp),
        ) {
            Column(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("TAGS // INDEX", style = Refract.type.label, color = c.inkSecondary)
                        Spacer(Modifier.height(4.dp))
                        Text("给这页笔记贴上关键词", style = Refract.type.heading.copy(fontSize = 24.sp, lineHeight = 30.sp), color = c.inkPrimary)
                    }
                    ClosePill(onClick = onDismiss)
                }
                Spacer(Modifier.height(12.dp))
                LabSectionRule()
                Spacer(Modifier.height(12.dp))
                if (allTags.isEmpty()) {
                    Text("还没有标签，在下方创建第一个。", style = Refract.type.bodySmall, color = c.inkSecondary)
                } else {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp).verticalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        allTags.forEach { tag ->
                            val present = tag.id in currentIds
                            TagChip(
                                label = tag.name,
                                tone = if (present) TagTone.SELECTED else TagTone.NEUTRAL,
                                leadingText = if (present) null else "＋",
                                onClick = { if (present) onRemove(tag.id) else onAdd(tag.name) },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(c.glassStroke))
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it.take(16) },
                        singleLine = true,
                        placeholder = { Text("新标签（2–16 字）", style = Refract.type.bodySmall, color = c.inkTertiary) },
                        textStyle = Refract.type.body.copy(color = c.inkPrimary),
                        colors = labTextFieldColors(),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(2.dp),
                    )
                    LimeAction(
                        text = "添加",
                        icon = Icons.Outlined.Add,
                        compact = true,
                        enabled = input.trim().length >= 2,
                        onClick = {
                            onAdd(input)
                            input = ""
                        },
                    )
                }
            }
        }
    }
}
