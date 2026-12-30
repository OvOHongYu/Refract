package com.refract.study.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.refract.study.core.RefractApp
import com.refract.study.core.RefractVmFactory
import com.refract.study.designsystem.component.BrandMark
import com.refract.study.designsystem.component.ClosePill
import com.refract.study.designsystem.component.GlassPanel
import com.refract.study.designsystem.component.LabCrosshair
import com.refract.study.designsystem.component.LabSectionRule
import com.refract.study.designsystem.component.LimeAction
import com.refract.study.designsystem.component.MultiImagePickerContract
import com.refract.study.designsystem.component.PrismSpinner
import com.refract.study.designsystem.component.SegmentedLens
import com.refract.study.designsystem.theme.LabCondensed
import com.refract.study.designsystem.theme.Refract
import com.refract.study.designsystem.theme.RefractMotion
import com.refract.study.feature.library.LibraryMultiSelectControls
import com.refract.study.feature.library.LibraryViewModel
import com.refract.study.feature.views.folders.FolderExplorerPane
import com.refract.study.feature.views.graph.GenealogyPane
import com.refract.study.feature.views.outline.OutlinePane
import com.refract.study.feature.views.tags.TagWallPane
import kotlinx.coroutines.launch

private val HubBlack = Color(0xFF0B0C0A)
private val HubPaper = Color(0xFFF5F4F0)

// 原「卡片」与「文件夹」页合并为统一的「文件夹」页（置顶并默认选中），内部切换档案翻阅 / 平面列表。
private enum class LibraryLens(val label: String) {
    FOLDERS("文件夹"),
    OUTLINE("大纲"),
    GRAPH("谱系"),
    TAGS("标签"),
}

@Composable
fun LibraryHubScreen(
    onOpenNote: (Long, String?) -> Unit,
    onOpenNewNote: (Boolean) -> Unit,
    onOpenSearch: () -> Unit,
    onOrganize: (List<Long>, Boolean) -> Unit,
    onOpenHistory: () -> Unit,
) {
    val context = LocalContext.current
    val container = remember(context) { (context.applicationContext as RefractApp).container }
    val viewModel: LibraryViewModel = viewModel(
        key = "library-hub",
        factory = RefractVmFactory(container) { LibraryViewModel(it) },
    )
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    val selectedIds by viewModel.selected.collectAsStateWithLifecycle()
    var selectionMode by rememberSaveable { mutableStateOf(false) }
    val effectiveSelectionMode = selectionMode || selectedIds.isNotEmpty()
    val c = Refract.colors
    val scope = rememberCoroutineScope()
    val widthDp = LocalConfiguration.current.screenWidthDp
    val wide = widthDp >= 840
    var lensName by rememberSaveable { mutableStateOf(LibraryLens.FOLDERS.name) }
    val lens = runCatching { LibraryLens.valueOf(lensName) }.getOrDefault(LibraryLens.FOLDERS)
    var showCapture by remember { mutableStateOf(false) }
    var captureBusy by remember { mutableStateOf(false) }
    val unclassified = remember(ui.notes) { ui.notes.filter { it.folderId == null } }
    val motion = Refract.motionEnabled

    val imagePicker = rememberLauncherForActivityResult(MultiImagePickerContract()) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                captureBusy = true
                runCatching { container.mediaRepository.createImageNote(uris) }
                    .onSuccess { noteId -> onOpenNote(noteId, null) }
                    .onFailure { error -> container.messages.show("创建图片笔记失败：${error.message ?: "无法读取图片"}") }
                captureBusy = false
            }
        }
    }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                captureBusy = true
                runCatching { container.mediaRepository.createAudioNote(uri) }
                    .onSuccess { noteId -> onOpenNote(noteId, null) }
                    .onFailure { error -> container.messages.show("创建音频笔记失败：${error.message ?: "无法读取音频"}") }
                captureBusy = false
            }
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
    ) {
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxWidth().padding(horizontal = if (wide) 28.dp else 20.dp)) {
                Spacer(Modifier.height(if (wide) 16.dp else 10.dp))
                if (wide) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Column(Modifier.weight(1f)) {
                            HubHeader(ui.notes.size, unclassified.size, ui.folders.size, wide = true)
                        }
                        Spacer(Modifier.width(24.dp))
                        Column(Modifier.width(370.dp)) {
                            SearchEntryPill(onClick = onOpenSearch, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(12.dp))
                            LabSectionRule(Modifier.fillMaxWidth(), label = "QUERY INDEX")
                        }
                    }
                } else {
                    HubHeader(ui.notes.size, unclassified.size, ui.folders.size, wide = false)
                    Spacer(Modifier.height(12.dp))
                    SearchEntryPill(onClick = onOpenSearch, modifier = Modifier.fillMaxWidth())
                }
                Spacer(Modifier.height(12.dp))
                Box(Modifier.fillMaxWidth()) {
                    SegmentedLens(
                        options = LibraryLens.values().toList(),
                        selected = lens,
                        label = { it.label },
                        onSelect = { lensName = it.name },
                        modifier = Modifier.align(Alignment.CenterStart),
                    )
                    if (wide) {
                        Text(
                            "SECTION INDEX // 04 VIEWS",
                            style = Refract.type.monoSmall,
                            color = c.inkTertiary,
                            modifier = Modifier.align(Alignment.CenterEnd),
                        )
                    }
                }
                // Multi-select is available on 文件夹(3D/列表)、大纲、标签; excluded on 谱系 (GRAPH).
                if (lens != LibraryLens.GRAPH) {
                    Spacer(Modifier.height(4.dp))
                    LibraryMultiSelectControls(
                        viewModel = viewModel,
                        notesInScope = ui.notes,
                        selectionMode = effectiveSelectionMode,
                        onSelectionModeChange = { mode ->
                            selectionMode = mode
                            if (!mode) viewModel.clearSelection()
                        },
                        onOrganize = { ids -> onOrganize(ids, true) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (effectiveSelectionMode) {
                        Text(
                            if (lens == LibraryLens.FOLDERS) "长按条目进入多选，3D 视图可点底部「选择」按钮"
                            else "点按条目勾选多选，或长按条目快速进入多选",
                            style = Refract.type.monoSmall.copy(fontSize = 8.5.sp),
                            color = c.inkTertiary,
                            maxLines = 1,
                        )
                    }
                }
                LaunchedEffect(lens) {
                    if (lens == LibraryLens.GRAPH) {
                        selectionMode = false
                        viewModel.clearSelection()
                    }
                }
                AnimatedVisibility(visible = unclassified.isNotEmpty() && !ui.loading) {
                    Column {
                        Spacer(Modifier.height(10.dp))
                        InboxBanner(
                            count = unclassified.size,
                            wide = wide,
                            onOrganize = { onOrganize(unclassified.map { it.id }, false) },
                            onOpenHistory = onOpenHistory,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            Box(Modifier.weight(1f).fillMaxWidth()) {
                AnimatedContent(
                    targetState = lens,
                    transitionSpec = {
                        if (motion) {
                            (slideInHorizontally(
                                initialOffsetX = { it / 5 },
                                animationSpec = tween(RefractMotion.BaseMs, easing = RefractMotion.LabPush),
                            ) + fadeIn(tween(RefractMotion.FastMs))) togetherWith
                                (slideOutHorizontally(
                                    targetOffsetX = { -it / 6 },
                                    animationSpec = tween(RefractMotion.BaseMs, easing = RefractMotion.LabPush),
                                ) + fadeOut(tween(RefractMotion.FastMs)))
                        } else {
                            EnterTransition.None togetherWith ExitTransition.None
                        }
                    },
                    label = "library-lens-track",
                ) { targetLens ->
                    when (targetLens) {
                        LibraryLens.OUTLINE -> OutlinePane(
                            notes = ui.notes,
                            folders = ui.folders,
                            expandedWidth = wide,
                            onOpenNote = { id, blockId -> onOpenNote(id, blockId) },
                            selectedIds = selectedIds,
                            selectionMode = effectiveSelectionMode,
                            onToggleSelect = { id -> viewModel.toggleSelect(id) },
                            onEnterSelection = { id ->
                                selectionMode = true
                                viewModel.toggleSelect(id)
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                        LibraryLens.GRAPH -> GenealogyPane(
                            notes = ui.notes,
                            folders = ui.folders,
                            tags = ui.tags,
                            expanded = wide,
                            onOpenNote = { id, blockId -> onOpenNote(id, blockId) },
                            modifier = Modifier.fillMaxSize(),
                        )
                        LibraryLens.TAGS -> TagWallPane(
                            notes = ui.notes,
                            tags = ui.tags,
                            expanded = wide,
                            onOpenNote = { id, _ -> onOpenNote(id, null) },
                            selectedIds = selectedIds,
                            selectionMode = effectiveSelectionMode,
                            onToggleSelect = { id -> viewModel.toggleSelect(id) },
                            onEnterSelection = { id ->
                                selectionMode = true
                                viewModel.toggleSelect(id)
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                        LibraryLens.FOLDERS -> FolderExplorerPane(
                            notes = ui.notes,
                            folders = ui.folders,
                            expanded = wide,
                            onOpenNote = { id, _ -> onOpenNote(id, null) },
                            onCreateNote = { onOpenNewNote(false) },
                            bottomContentPadding = 64.dp,
                            selectedIds = selectedIds,
                            selectionMode = effectiveSelectionMode,
                            onToggleSelect = { id ->
                                selectionMode = true
                                viewModel.toggleSelect(id)
                            },
                            onEnterSelection = { id ->
                                selectionMode = true
                                viewModel.toggleSelect(id)
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }

        if (lens == LibraryLens.FOLDERS) {
            Box(Modifier.align(Alignment.BottomEnd).padding(end = if (wide) 32.dp else 20.dp, bottom = 18.dp)) {
                LimeAction(text = "速记", icon = Icons.Outlined.Add, onClick = { showCapture = true })
            }
        }
    }

    if (showCapture) {
        CaptureSheet(
            busy = captureBusy,
            wide = wide,
            onDismiss = { if (!captureBusy) showCapture = false },
            onText = {
                showCapture = false
                onOpenNewNote(false)
            },
            onImages = {
                showCapture = false
                imagePicker.launch(Unit)
            },
            onRecord = {
                showCapture = false
                onOpenNewNote(true)
            },
            onAudioFile = {
                showCapture = false
                audioPicker.launch(arrayOf("audio/*"))
            },
        )
    }
}

@Composable
private fun HubHeader(count: Int, unclassified: Int, folders: Int, wide: Boolean) {
    val c = Refract.colors
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f)) {
            Text("REFRACT LAB", fontFamily = LabCondensed, fontWeight = FontWeight.Black, fontSize = 17.sp, lineHeight = 18.sp, letterSpacing = 0.8.sp, color = c.inkPrimary)
            Text("SYNTHESIZE INFORMATION", style = Refract.type.monoSmall.copy(fontSize = 8.sp), color = c.inkSecondary)
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("ANALYSIS", style = Refract.type.mono.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp), color = c.inkPrimary)
                Spacer(Modifier.width(5.dp))
                Box(Modifier.background(HubBlack).padding(horizontal = 4.dp, vertical = 1.dp)) {
                    Text("OS", style = Refract.type.monoSmall.copy(color = HubPaper, fontSize = 10.sp), color = HubPaper)
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("笔记库", style = Refract.type.display.copy(fontSize = if (wide) 40.sp else 34.sp), color = c.inkPrimary)
                Spacer(Modifier.width(12.dp))
                Row(
                    Modifier.border(1.dp, c.glassStroke).background(c.glassFillStrong).padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(Modifier.size(5.dp).background(c.amber))
                    Text("INTERNAL DATABASE", style = Refract.type.monoSmall, color = c.inkSecondary)
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "$count 条笔记 · $unclassified 条待整理" + if (wide) " · $folders 个文件夹" else "",
                style = Refract.type.mono,
                color = c.inkSecondary,
            )
        }
        if (!wide) {
            Column(horizontalAlignment = Alignment.End) {
                BrandMark(size = 36.dp)
                Spacer(Modifier.height(6.dp))
                LabCrosshair(size = 12.dp)
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    LabSectionRule(Modifier.fillMaxWidth())
}

@Composable
private fun SearchEntryPill(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = Refract.colors
    val shape = RoundedCornerShape(2.dp)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.985f else 1f, label = "search-entry-scale")
    GlassPanel(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        strong = true,
        radius = 2.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 2.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(6.dp).background(c.acid))
            Spacer(Modifier.width(9.dp))
            Icon(Icons.Outlined.Search, contentDescription = null, tint = c.inkPrimary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                "搜索名称、内容、标签或时间…",
                style = Refract.type.bodySmall.copy(fontSize = 13.sp),
                color = c.inkSecondary,
                modifier = Modifier.weight(1f),
                maxLines = 1,
            )
            Box(Modifier.background(HubBlack).padding(horizontal = 5.dp, vertical = 2.dp)) {
                Text("⌘F", style = Refract.type.monoSmall.copy(color = HubPaper), color = HubPaper)
            }
        }
    }
}

@Composable
private fun InboxBanner(
    count: Int,
    wide: Boolean,
    onOrganize: () -> Unit,
    onOpenHistory: () -> Unit,
) {
    val c = Refract.colors
    GlassPanel(
        modifier = Modifier.fillMaxWidth(),
        strong = true,
        radius = 2.dp,
        auroraEdge = true,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(7.dp).background(c.amber))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("待整理 $count 条", style = Refract.type.title.copy(fontSize = 15.sp, lineHeight = 20.sp), color = c.inkPrimary)
                    if (wide) {
                        Spacer(Modifier.width(10.dp))
                        Text("INBOX // DEEPSEEK · 可撤销", style = Refract.type.monoSmall, color = c.inkSecondary)
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    if (wide) "一键交给 DeepSeek 归类并调整标签；只自动应用非破坏性变更，涉及移除手动标签时会先请你确认。"
                    else "交给 DeepSeek 归类并调整标签，可撤销。",
                    style = Refract.type.bodySmall,
                    color = c.inkSecondary,
                    maxLines = if (wide) 2 else 1,
                )
            }
            Spacer(Modifier.width(10.dp))
            if (wide) {
                Text(
                    "记录",
                    style = Refract.type.monoSmall,
                    color = c.inkPrimary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(2.dp))
                        .border(1.dp, c.glassStroke, RoundedCornerShape(2.dp))
                        .clickable(onClick = onOpenHistory)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                )
                Spacer(Modifier.width(8.dp))
            }
            LimeAction(
                text = "一键整理",
                icon = Icons.Outlined.AutoAwesome,
                compact = true,
                onClick = onOrganize,
            )
        }
    }
}

@Composable
private fun CaptureSheet(
    busy: Boolean,
    wide: Boolean,
    onDismiss: () -> Unit,
    onText: () -> Unit,
    onImages: () -> Unit,
    onRecord: () -> Unit,
    onAudioFile: () -> Unit,
) {
    val c = Refract.colors
    val motion = Refract.motionEnabled
    val entrance = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(motion) {
        if (motion) {
            entrance.snapTo(0f)
            entrance.animateTo(1f, tween(360, easing = RefractMotion.LabPush))
        } else {
            entrance.snapTo(1f)
        }
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(HubBlack.copy(alpha = 0.28f * entrance.value))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = !busy,
                    onClick = onDismiss,
                )
                .padding(horizontal = 20.dp, vertical = 24.dp),
            contentAlignment = if (wide) Alignment.CenterEnd else Alignment.BottomCenter,
        ) {
            GlassPanel(
                modifier = Modifier
                    .widthIn(max = 470.dp)
                    .fillMaxWidth()
                    .graphicsLayer {
                        val p = entrance.value
                        alpha = p
                        translationY = (1f - p) * 44.dp.toPx()
                        scaleX = 0.97f + 0.03f * p
                        scaleY = 0.97f + 0.03f * p
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
                strong = true,
                radius = 4.dp,
                auroraEdge = true,
                contentPadding = PaddingValues(20.dp),
            ) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BrandMark(size = 40.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("CAPTURE / NEW FILE", style = Refract.type.label, color = c.inkSecondary)
                            Spacer(Modifier.height(3.dp))
                            Text("收进哪一束光？", style = Refract.type.display.copy(fontSize = 25.sp, lineHeight = 29.sp), color = c.inkPrimary)
                        }
                        ClosePill(onClick = onDismiss, contentDescription = "关闭新建菜单")
                    }
                    Spacer(Modifier.height(14.dp))
                    LabSectionRule(Modifier.fillMaxWidth(), label = "INPUT CHANNEL")
                    Spacer(Modifier.height(12.dp))
                    if (busy) {
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(2.dp)).background(c.inkPrimary.copy(alpha = 0.05f)).border(1.dp, c.glassStroke, RoundedCornerShape(2.dp)).padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PrismSpinner(size = 22.dp)
                            Spacer(Modifier.width(10.dp))
                            Text("正在准备笔记并加入识别队列…", style = Refract.type.bodySmall, color = c.inkSecondary)
                        }
                    } else {
                        CaptureOption(
                            icon = Icons.Outlined.EditNote,
                            code = "TXT",
                            title = "文字笔记",
                            subtitle = "打开编辑器，写下文字、插入图片或录音",
                            onClick = onText,
                        )
                        Spacer(Modifier.height(8.dp))
                        CaptureOption(
                            icon = Icons.Outlined.PhotoLibrary,
                            code = "IMG",
                            title = "图片",
                            subtitle = "从相册选择最多 10 张，本机自动提取文字",
                            onClick = onImages,
                        )
                        Spacer(Modifier.height(8.dp))
                        CaptureOption(
                            icon = Icons.Outlined.Mic,
                            code = "REC",
                            title = "录音",
                            subtitle = "打开编辑器并开始录音，结束后自动转写",
                            onClick = onRecord,
                        )
                        Spacer(Modifier.height(8.dp))
                        CaptureOption(
                            icon = Icons.Outlined.GraphicEq,
                            code = "AUD",
                            title = "导入音频",
                            subtitle = "选择本地音频文件，后台自动转写",
                            onClick = onAudioFile,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "新建的笔记会进入编辑器；也可以按 Home 离开应用，用后台悬浮球随时速记。",
                        style = Refract.type.monoSmall,
                        color = c.inkTertiary,
                    )
                }
            }
        }
    }
}

@Composable
private fun CaptureOption(icon: ImageVector, code: String, title: String, subtitle: String, onClick: () -> Unit) {
    val c = Refract.colors
    val shape = RoundedCornerShape(2.dp)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.98f else 1f, label = "capture-option-scale")
    Row(
        Modifier
            .fillMaxWidth()
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(if (pressed) c.acidSoft.copy(alpha = 0.6f) else c.glassFillStrong)
            .border(1.dp, if (pressed) c.inkPrimary else c.glassStroke, shape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(42.dp).clip(RoundedCornerShape(2.dp)).background(HubBlack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = HubPaper, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = Refract.type.body.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp), color = c.inkPrimary)
                Spacer(Modifier.width(8.dp))
                Text(code, style = Refract.type.monoSmall, color = c.inkTertiary)
            }
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = Refract.type.bodySmall, color = c.inkSecondary)
        }
        Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = c.inkTertiary, modifier = Modifier.size(19.dp))
    }
}
