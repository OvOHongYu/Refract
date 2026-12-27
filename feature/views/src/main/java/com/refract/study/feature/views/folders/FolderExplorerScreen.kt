package com.refract.study.feature.views.folders

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.refract.study.core.RefractApp
import com.refract.study.core.model.BlockKinds
import com.refract.study.core.model.Folder
import com.refract.study.core.model.FolderNode
import com.refract.study.core.model.NoteSummary
import com.refract.study.core.model.buildTree
import com.refract.study.core.model.hasBlockKind
import com.refract.study.core.model.pathsById
import com.refract.study.designsystem.component.ClosePill
import com.refract.study.designsystem.component.GlassIconButton
import com.refract.study.designsystem.component.GlassPanel
import com.refract.study.designsystem.component.LabCrosshair
import com.refract.study.designsystem.component.LabInfinityLogo
import com.refract.study.designsystem.component.LabSectionRule
import com.refract.study.designsystem.component.LimeAction
import com.refract.study.designsystem.component.TagChip
import com.refract.study.designsystem.component.TagTone
import com.refract.study.designsystem.theme.Refract
import com.refract.study.designsystem.theme.RefractDimens
import com.refract.study.designsystem.theme.RefractMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val FolderInk = Color(0xFF0B0C0A)
private val FolderPaper = Color(0xFFF5F4F0)

private const val KEY_ALL = -1L
private const val KEY_UNCLASSIFIED = 0L

private enum class FolderDialogMode { CREATE, RENAME }

private data class FolderNameDialogState(
    val mode: FolderDialogMode,
    val folderId: Long? = null,
    val parentId: Long? = null,
    val initial: String = "",
)

private data class FolderTreeRow(
    val key: Long,
    val depth: Int,
    val title: String,
    val count: Int,
    val isFolder: Boolean,
)

@Composable
fun FolderExplorerPane(
    notes: List<NoteSummary>,
    folders: List<Folder>,
    expanded: Boolean,
    onOpenNote: (Long, String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Refract.colors
    val context = LocalContext.current
    val container = remember(context) { (context.applicationContext as RefractApp).container }
    val scope = rememberCoroutineScope()
    var selectedKey by rememberSaveable { mutableStateOf(KEY_ALL) }
    var nameDialog by remember { mutableStateOf<FolderNameDialogState?>(null) }
    var deleteTarget by remember { mutableStateOf<Folder?>(null) }

    val paths = remember(folders) { folders.pathsById() }
    val rows = remember(notes, folders) { buildFolderTreeRows(notes, folders) }
    val selectedFolder = folders.firstOrNull { it.id == selectedKey }
    val visibleNotes = remember(notes, selectedKey) {
        when (selectedKey) {
            KEY_ALL -> notes
            KEY_UNCLASSIFIED -> notes.filter { it.folderId == null }
            else -> notes.filter { it.folderId == selectedKey }
        }
    }.sortedByDescending { it.updatedAt }
    val selectedTitle = when (selectedKey) {
        KEY_ALL -> "全部笔记"
        KEY_UNCLASSIFIED -> "未分类"
        else -> paths[selectedKey] ?: selectedFolder?.name ?: "文件夹"
    }

    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .widthIn(max = 1320.dp)
                .fillMaxWidth()
                .fillMaxHeight()
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            if (expanded) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    GlassPanel(
                        modifier = Modifier.width(300.dp).fillMaxHeight(),
                        strong = true,
                        radius = RefractDimens.cardRadius,
                        auroraEdge = false,
                        contentPadding = PaddingValues(12.dp),
                    ) {
                        Column(Modifier.fillMaxSize()) {
                            FolderPanelHeader(
                                onCreate = { nameDialog = FolderNameDialogState(FolderDialogMode.CREATE, parentId = selectedFolder?.id) },
                            )
                            Spacer(Modifier.height(6.dp))
                            Box(Modifier.fillMaxWidth().height(1.dp).background(c.glassStroke))
                            Spacer(Modifier.height(6.dp))
                            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                                rows.forEachIndexed { index, row ->
                                    FolderTreeRowView(
                                        row = row,
                                        index = index,
                                        selected = row.key == selectedKey,
                                        onClick = { selectedKey = row.key },
                                    )
                                }
                            }
                            Spacer(Modifier.weight(1f, fill = false))
                            Box(Modifier.fillMaxWidth().height(1.dp).background(c.glassStroke))
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "删除文件夹时：子文件夹上移，笔记进入未分类。",
                                style = Refract.type.monoSmall,
                                color = c.inkTertiary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        FolderContentHeader(
                            title = selectedTitle,
                            count = visibleNotes.size,
                            selectedFolder = selectedFolder,
                            onCreateChild = selectedFolder?.let { folder -> { nameDialog = FolderNameDialogState(FolderDialogMode.CREATE, parentId = folder.id) } },
                            onRename = selectedFolder?.let { folder -> { nameDialog = FolderNameDialogState(FolderDialogMode.RENAME, folderId = folder.id, initial = folder.name) } },
                            onDelete = selectedFolder?.let { folder -> { deleteTarget = folder } },
                        )
                        Spacer(Modifier.height(10.dp))
                        FolderNotesList(
                            notes = visibleNotes,
                            paths = paths,
                            onOpenNote = onOpenNote,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                        )
                    }
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    GlassPanel(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 236.dp),
                        strong = true,
                        radius = RefractDimens.cardRadius,
                        auroraEdge = false,
                        contentPadding = PaddingValues(12.dp),
                    ) {
                        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                            FolderPanelHeader(
                                onCreate = { nameDialog = FolderNameDialogState(FolderDialogMode.CREATE, parentId = selectedFolder?.id) },
                            )
                            Spacer(Modifier.height(4.dp))
                            rows.forEachIndexed { index, row ->
                                FolderTreeRowView(
                                    row = row,
                                    index = index,
                                    selected = row.key == selectedKey,
                                    onClick = { selectedKey = row.key },
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    FolderContentHeader(
                        title = selectedTitle,
                        count = visibleNotes.size,
                        selectedFolder = selectedFolder,
                        onCreateChild = selectedFolder?.let { folder -> { nameDialog = FolderNameDialogState(FolderDialogMode.CREATE, parentId = folder.id) } },
                        onRename = selectedFolder?.let { folder -> { nameDialog = FolderNameDialogState(FolderDialogMode.RENAME, folderId = folder.id, initial = folder.name) } },
                        onDelete = selectedFolder?.let { folder -> { deleteTarget = folder } },
                    )
                    Spacer(Modifier.height(8.dp))
                    FolderNotesList(
                        notes = visibleNotes,
                        paths = paths,
                        onOpenNote = onOpenNote,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
                }
            }
        }
    }

    val dialogState = nameDialog
    if (dialogState != null) {
        FolderNameDialog(
            state = dialogState,
            parentLabel = dialogState.parentId?.let { paths[it] } ?: "根目录",
            onDismiss = { nameDialog = null },
            onConfirm = { name ->
                scope.launch {
                    val result = runCatching {
                        if (dialogState.mode == FolderDialogMode.CREATE) {
                            container.taxonomyRepository.createFolder(name, dialogState.parentId)
                        } else {
                            container.taxonomyRepository.renameFolder(dialogState.folderId ?: error("文件夹不存在"), name)
                        }
                    }
                    result.fold(
                        onSuccess = {
                            nameDialog = null
                            container.messages.show(if (dialogState.mode == FolderDialogMode.CREATE) "已新建文件夹「$name」" else "已重命名为「$name」")
                        },
                        onFailure = { error ->
                            container.messages.show(error.message ?: "操作失败，请重试")
                        },
                    )
                }
            },
        )
    }

    val deleting = deleteTarget
    if (deleting != null) {
        Dialog(onDismissRequest = { deleteTarget = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            GlassPanel(
                modifier = Modifier.padding(24.dp).widthIn(max = 420.dp).fillMaxWidth(),
                strong = true,
                radius = RefractDimens.cardRadius,
                auroraEdge = false,
                contentPadding = PaddingValues(22.dp),
            ) {
                Column(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(6.dp).background(c.danger))
                        Spacer(Modifier.width(8.dp))
                        Text("DELETE FOLDER / 目录移除", style = Refract.type.label, color = c.inkSecondary)
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("删除文件夹「${deleting.name}」？", style = Refract.type.heading.copy(fontSize = 22.sp), color = c.inkPrimary)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "其中的子文件夹会上移一级，直接位于其中的笔记会进入「未分类」。笔记不会被删除。",
                        style = Refract.type.body,
                        color = c.inkSecondary,
                    )
                    Spacer(Modifier.height(10.dp))
                    LabSectionRule(label = null)
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                        FolderOutlineButton(text = "取消", onClick = { deleteTarget = null })
                        Spacer(Modifier.width(8.dp))
                        Row(
                            Modifier
                                .clip(RoundedCornerShape(RefractDimens.cardRadius))
                                .background(c.danger)
                                .clickable {
                                    deleteTarget = null
                                    scope.launch {
                                        runCatching { container.taxonomyRepository.deleteFolder(deleting.id) }
                                            .onSuccess {
                                                if (selectedKey == deleting.id) selectedKey = KEY_UNCLASSIFIED
                                                container.messages.show("已删除文件夹「${deleting.name}」，笔记已移入未分类")
                                            }
                                            .onFailure { container.messages.show(it.message ?: "删除文件夹失败") }
                                    }
                                }
                                .padding(horizontal = 16.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = FolderPaper, modifier = Modifier.size(16.dp))
                            Text("删除文件夹", style = Refract.type.body.copy(fontWeight = FontWeight.Bold), color = FolderPaper)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderPanelHeader(onCreate: () -> Unit) {
    val c = Refract.colors
    Row(
        Modifier.fillMaxWidth().padding(start = 6.dp, end = 2.dp, top = 2.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(7.dp).background(FolderInk))
        Spacer(Modifier.width(8.dp))
        Text("FOLDERS / 文件夹", style = Refract.type.label, color = c.inkPrimary, modifier = Modifier.weight(1f))
        GlassIconButton(Icons.Outlined.CreateNewFolder, "新建文件夹", onCreate, size = 36.dp)
    }
}

@Composable
private fun FolderContentHeader(
    title: String,
    count: Int,
    selectedFolder: Folder?,
    onCreateChild: (() -> Unit)?,
    onRename: (() -> Unit)?,
    onDelete: (() -> Unit)?,
) {
    val c = Refract.colors
    ArchiveSlab(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 13.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LabInfinityLogo(Modifier.size(width = 22.dp, height = 12.dp), color = c.inkPrimary)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "DIR CODE: ${if (selectedFolder != null) "F-${selectedFolder.id.toString().padStart(3, '0')}" else "ROOT"}",
                        style = Refract.type.monoSmall,
                        color = c.inkSecondary,
                    )
                }
                Spacer(Modifier.height(5.dp))
                Text(
                    title,
                    style = Refract.type.display.copy(fontSize = 26.sp, lineHeight = 32.sp),
                    color = c.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(4.dp).background(c.amber))
                    Spacer(Modifier.width(6.dp))
                    Text("$count 条笔记", style = Refract.type.monoSmall, color = c.inkTertiary)
                }
            }
            if (selectedFolder != null) {
                if (onCreateChild != null) GlassIconButton(Icons.Outlined.Add, "新建子文件夹", onCreateChild, size = 38.dp)
                Spacer(Modifier.width(6.dp))
                if (onRename != null) GlassIconButton(Icons.Outlined.DriveFileRenameOutline, "重命名文件夹", onRename, size = 38.dp)
                Spacer(Modifier.width(6.dp))
                if (onDelete != null) GlassIconButton(Icons.Outlined.DeleteOutline, "删除文件夹", onDelete, tint = c.danger, size = 38.dp)
            } else {
                LabCrosshair(size = 20.dp)
            }
        }
    }
}

@Composable
private fun FolderTreeRowView(row: FolderTreeRow, index: Int, selected: Boolean, onClick: () -> Unit) {
    val c = Refract.colors
    val motion = Refract.motionEnabled
    val entrance = remember(row.key) { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(row.key, motion) {
        if (motion) {
            entrance.snapTo(0f)
            delay((index.coerceAtMost(10) * (RefractMotion.NodeStaggerMs / 2)).toLong())
            entrance.animateTo(1f, tween(RefractMotion.BaseMs, easing = RefractMotion.LabPush))
        } else {
            entrance.snapTo(1f)
        }
    }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && motion) 0.97f else 1f,
        animationSpec = tween(200, easing = RefractMotion.Snap),
        label = "folder-tree-press",
    )
    val colorSpec: AnimationSpec<Color> = if (motion) {
        tween(RefractMotion.FastMs, easing = RefractMotion.LabSharp)
    } else {
        snap()
    }
    val bg by animateColorAsState(
        targetValue = if (selected) FolderInk else Color.Transparent,
        animationSpec = colorSpec,
        label = "folder-row-bg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) c.amber else Color.Transparent,
        animationSpec = colorSpec,
        label = "folder-row-border",
    )
    val shape = RoundedCornerShape(RefractDimens.cardRadius)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                val p = entrance.value
                alpha = p.coerceIn(0f, 1f)
                translationX = (1f - p) * 28.dp.toPx()
                scaleX = pressScale
                scaleY = pressScale
            }
            .padding(vertical = 2.dp)
            .clip(shape)
            .background(bg)
            .border(1.dp, borderColor, shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(start = (8 + row.depth.coerceAtMost(6) * 16).dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selected) {
            Box(Modifier.size(6.dp).background(c.acid))
            Spacer(Modifier.width(7.dp))
        }
        Icon(
            imageVector = if (row.isFolder) Icons.Outlined.FolderOpen else Icons.AutoMirrored.Outlined.Notes,
            contentDescription = null,
            tint = if (selected) FolderPaper else c.inkSecondary,
            modifier = Modifier.size(17.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = row.title,
            style = Refract.type.bodySmall.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, fontSize = 14.sp),
            color = if (selected) FolderPaper else c.inkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            "${row.count}",
            style = Refract.type.monoSmall,
            color = if (selected) FolderPaper.copy(alpha = 0.78f) else c.inkTertiary,
        )
    }
}

@Composable
private fun FolderNotesList(
    notes: List<NoteSummary>,
    paths: Map<Long, String>,
    onOpenNote: (Long, String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Refract.colors
    if (notes.isEmpty()) {
        Box(modifier, contentAlignment = Alignment.TopCenter) {
            ArchiveSlab(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(24.dp),
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(6.dp).background(c.amber))
                        Spacer(Modifier.width(8.dp))
                        Text("EMPTY ARCHIVE / 空目录", style = Refract.type.label, color = c.inkSecondary)
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("这里还是空的", style = Refract.type.heading, color = c.inkPrimary)
                    Spacer(Modifier.height(6.dp))
                    Text("在笔记库长按笔记选择「移动」，或新建笔记后把它放进这个文件夹。", style = Refract.type.body, color = c.inkSecondary)
                }
            }
        }
    } else {
        LazyColumn(
            modifier = modifier,
            contentPadding = PaddingValues(top = 2.dp, bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(notes, key = { _, note -> note.id }) { index, note ->
                FolderNoteRow(
                    index = index,
                    note = note,
                    folderLabel = note.folderId?.let { paths[it] } ?: "未分类",
                    onClick = { onOpenNote(note.id, null) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FolderNoteRow(index: Int, note: NoteSummary, folderLabel: String, onClick: () -> Unit) {
    val c = Refract.colors
    val typeCode = when {
        note.hasBlockKind(BlockKinds.AUDIO) -> "AUD"
        note.hasBlockKind(BlockKinds.IMAGE) -> "IMG"
        else -> "TXT"
    }
    ArchiveSlab(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        entranceKey = note.id,
        entranceIndex = index,
        contentPadding = PaddingValues(15.dp),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LabInfinityLogo(Modifier.size(width = 20.dp, height = 11.dp), color = c.inkSecondary)
                Spacer(Modifier.width(7.dp))
                Text(folderLabel, style = Refract.type.monoSmall, color = c.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(formatFolderDate(note.updatedAt), style = Refract.type.monoSmall, color = c.inkTertiary)
                Spacer(Modifier.width(8.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(RefractDimens.cardRadius))
                        .background(FolderInk)
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(Modifier.size(3.dp).background(c.acid))
                    Text(typeCode, style = Refract.type.monoSmall.copy(fontSize = 8.sp, color = FolderPaper))
                }
            }
            Spacer(Modifier.height(9.dp))
            Text(
                note.title.ifBlank { "未命名笔记" },
                style = Refract.type.title.copy(fontSize = 19.sp, lineHeight = 25.sp),
                color = c.inkPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (note.excerpt.isNotBlank()) {
                Spacer(Modifier.height(5.dp))
                Text(note.excerpt, style = Refract.type.bodySmall, color = c.inkSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (note.tags.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    note.tags.take(4).forEach { tag -> TagChip(label = tag.name, tone = TagTone.NEUTRAL) }
                }
            }
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.glassStroke))
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (note.hasBlockKind(BlockKinds.IMAGE)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Outlined.Image, contentDescription = "图片", tint = c.inkSecondary, modifier = Modifier.size(14.dp))
                        Text("图片", style = Refract.type.monoSmall, color = c.inkTertiary)
                    }
                }
                if (note.hasBlockKind(BlockKinds.AUDIO)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Outlined.GraphicEq, contentDescription = "音频", tint = c.inkSecondary, modifier = Modifier.size(14.dp))
                        Text("音频", style = Refract.type.monoSmall, color = c.inkTertiary)
                    }
                }
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(4.dp).background(c.amber))
                Spacer(Modifier.width(6.dp))
                Text("打开 →", style = Refract.type.monoSmall.copy(fontWeight = FontWeight.Bold), color = c.inkPrimary)
            }
        }
    }
}

@Composable
private fun ArchiveSlab(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    entranceKey: Any? = null,
    entranceIndex: Int? = null,
    contentPadding: PaddingValues = PaddingValues(14.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val c = Refract.colors
    val motion = Refract.motionEnabled
    val animateIn = entranceIndex != null
    val entrance = remember(entranceKey, animateIn) { Animatable(if (motion && animateIn) 0f else 1f) }
    LaunchedEffect(entranceKey, motion, entranceIndex) {
        if (motion && entranceIndex != null) {
            entrance.snapTo(0f)
            delay((entranceIndex.coerceAtMost(8) * (RefractMotion.NodeStaggerMs / 2)).toLong())
            entrance.animateTo(1f, tween(RefractMotion.BaseMs, easing = RefractMotion.LabPush))
        } else {
            entrance.snapTo(1f)
        }
    }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && motion && onClick != null) 0.97f else 1f,
        animationSpec = tween(200, easing = RefractMotion.Snap),
        label = "slab-press",
    )
    val shape = RoundedCornerShape(RefractDimens.cardRadius)
    val clickableModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interaction,
            indication = null,
            onClick = onClick,
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(end = 8.dp, bottom = 8.dp)
            .graphicsLayer {
                val p = entrance.value
                alpha = p.coerceIn(0f, 1f)
                translationY = (1f - p) * 40.dp.toPx()
                rotationZ = (1f - p) * -4f
                scaleX = pressScale
                scaleY = pressScale
            },
    ) {
        // Subtle layered archive sheet edges behind the milky front plate.
        Box(
            Modifier
                .matchParentSize()
                .offset(x = 6.dp, y = 6.dp)
                .clip(shape)
                .background(c.glassFill)
                .border(1.dp, c.glassStroke, shape),
        )
        Box(
            Modifier
                .matchParentSize()
                .offset(x = 3.dp, y = 3.dp)
                .clip(shape)
                .background(c.glassFill)
                .border(1.dp, c.glassStroke, shape),
        )
        Box(
            Modifier
                .fillMaxWidth()
                .shadow(4.dp, shape)
                .clip(shape)
                .background(c.glassFillStrong)
                .border(1.dp, c.glassStroke, shape)
                .then(clickableModifier)
                .padding(contentPadding),
            content = content,
        )
    }
}

@Composable
private fun FolderOutlineButton(text: String, onClick: () -> Unit) {
    val c = Refract.colors
    val shape = RoundedCornerShape(RefractDimens.cardRadius)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(c.glassFillStrong)
            .border(1.dp, c.inkPrimary.copy(alpha = 0.35f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
    ) {
        Text(text, style = Refract.type.body.copy(fontWeight = FontWeight.Medium, fontSize = 14.sp), color = c.inkPrimary)
    }
}

@Composable
private fun FolderNameDialog(
    state: FolderNameDialogState,
    parentLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val c = Refract.colors
    var value by remember(state) { mutableStateOf(state.initial) }
    var error by remember(state) { mutableStateOf<String?>(null) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        GlassPanel(
            modifier = Modifier.padding(24.dp).widthIn(max = 460.dp).fillMaxWidth(),
            strong = true,
            radius = RefractDimens.cardRadius,
            auroraEdge = false,
            contentPadding = PaddingValues(22.dp),
        ) {
            Column(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (state.mode == FolderDialogMode.CREATE) "NEW FOLDER" else "RENAME FOLDER", style = Refract.type.label, color = c.inkSecondary)
                        Text(
                            if (state.mode == FolderDialogMode.CREATE) "新建文件夹" else "重命名文件夹",
                            style = Refract.type.heading.copy(fontSize = 22.sp),
                            color = c.inkPrimary,
                        )
                    }
                    ClosePill(onClick = onDismiss)
                }
                Spacer(Modifier.height(10.dp))
                LabSectionRule(label = "FOLDER SPEC")
                Spacer(Modifier.height(8.dp))
                if (state.mode == FolderDialogMode.CREATE) {
                    Text("位置：$parentLabel", style = Refract.type.monoSmall, color = c.inkTertiary)
                    Spacer(Modifier.height(10.dp))
                }
                OutlinedTextField(
                    value = value,
                    onValueChange = {
                        value = it.take(20)
                        error = null
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(RefractDimens.cardRadius),
                    placeholder = { Text("文件夹名称（1–20 字）", style = Refract.type.bodySmall, color = c.inkTertiary) },
                    isError = error != null,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = c.inkPrimary,
                        unfocusedBorderColor = c.glassStroke,
                        cursorColor = c.amber,
                        focusedContainerColor = c.glassFillStrong,
                        unfocusedContainerColor = c.glassFillStrong,
                    ),
                )
                if (error != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(error!!, style = Refract.type.bodySmall, color = c.danger)
                }
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    FolderOutlineButton(text = "取消", onClick = onDismiss)
                    Spacer(Modifier.width(8.dp))
                    LimeAction(
                        text = if (state.mode == FolderDialogMode.CREATE) "创建" else "保存",
                        compact = true,
                        enabled = value.trim().isNotEmpty(),
                        onClick = {
                            val name = value.trim()
                            if (name.length !in 1..20) {
                                error = "文件夹名称需为 1–20 个字符"
                            } else {
                                onConfirm(name)
                            }
                        },
                    )
                }
            }
        }
    }
}

private fun buildFolderTreeRows(notes: List<NoteSummary>, folders: List<Folder>): List<FolderTreeRow> {
    val rows = mutableListOf<FolderTreeRow>()
    val directCounts = notes.groupingBy { it.folderId }.eachCount()
    rows += FolderTreeRow(KEY_ALL, 0, "全部笔记", notes.size, isFolder = false)
    rows += FolderTreeRow(KEY_UNCLASSIFIED, 0, "未分类", directCounts[null] ?: 0, isFolder = false)

    fun totalNotes(node: FolderNode): Int {
        val direct = notes.count { it.folderId == node.folder.id }
        return direct + node.children.sumOf { totalNotes(it) }
    }

    fun add(node: FolderNode, depth: Int) {
        rows += FolderTreeRow(node.folder.id, depth, node.folder.name, totalNotes(node), isFolder = true)
        node.children.forEach { add(it, depth + 1) }
    }
    folders.buildTree().forEach { add(it, 1) }
    return rows
}

private fun formatFolderDate(timestamp: Long): String {
    val now = System.currentTimeMillis()
    val sameYear = SimpleDateFormat("yyyy", Locale.getDefault()).format(Date(now)) ==
        SimpleDateFormat("yyyy", Locale.getDefault()).format(Date(timestamp))
    return SimpleDateFormat(if (sameYear) "MM.dd" else "yyyy.MM.dd", Locale.getDefault()).format(Date(timestamp))
}
