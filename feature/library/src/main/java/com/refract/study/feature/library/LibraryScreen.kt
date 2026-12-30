package com.refract.study.feature.library

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.refract.study.core.RefractApp
import com.refract.study.core.model.BlockKinds
import com.refract.study.core.model.NoteSummary
import com.refract.study.core.model.hasBlockKind
import com.refract.study.core.model.pathsById
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.AnnotatedString
import com.refract.study.designsystem.component.ArchiveDeck
import com.refract.study.designsystem.component.ArchiveDeckItem
import com.refract.study.designsystem.component.BrandMark
import com.refract.study.designsystem.component.ClosePill
import com.refract.study.designsystem.component.GlassPanel
import com.refract.study.designsystem.component.IconLabelButton
import com.refract.study.designsystem.component.LabCrosshair
import com.refract.study.designsystem.component.LabInfinityLogo
import com.refract.study.designsystem.component.LabSectionRule
import com.refract.study.designsystem.component.LimeAction
import com.refract.study.designsystem.component.PrismSpinner
import com.refract.study.designsystem.component.TagChip
import com.refract.study.designsystem.component.TagTone
import com.refract.study.designsystem.component.labGridBackground
import com.refract.study.designsystem.theme.Refract
import com.refract.study.designsystem.theme.RefractDimens
import com.refract.study.designsystem.theme.RefractMotion
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val DossierInk = Color(0xFF0B0C0A)
private val DossierPaper = Color(0xFFF5F4F0)

@Composable
fun LibraryCardsPane(
    viewModel: LibraryViewModel,
    onOpenNote: (Long) -> Unit,
    onOrganize: (List<Long>) -> Unit,
    onCreateNote: () -> Unit,
    onAddImages: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val selected by viewModel.selected.collectAsStateWithLifecycle()
    val c = Refract.colors
    val context = LocalContext.current
    val assetStore = remember(context) { (context.applicationContext as RefractApp).container.assetStore }

    var showMoveDialog by remember { mutableStateOf(false) }
    var showTagDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    Column(modifier.fillMaxSize()) {
        AnimatedVisibility(visible = selected.isNotEmpty()) {
            SelectionBar(
                selectedCount = selected.size,
                totalCount = state.notes.size,
                onOrganize = { onOrganize(selected.toList()) },
                onMove = { showMoveDialog = true },
                onTags = { showTagDialog = true },
                onDelete = { showDeleteDialog = true },
                onSelectAll = { viewModel.selectAll(state.notes.map { it.id }) },
                onClose = { viewModel.clearSelection() },
            )
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                state.loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        GlassPanel(
                            modifier = Modifier.widthIn(max = 320.dp),
                            strong = true,
                            radius = RefractDimens.cardRadius,
                            contentPadding = PaddingValues(22.dp),
                        ) {
                            Column(
                                Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                PrismSpinner(size = 40.dp)
                                Spacer(Modifier.height(12.dp))
                                Text("ARCHIVE SCAN / LOADING", style = Refract.type.label, color = c.inkSecondary)
                                Spacer(Modifier.height(4.dp))
                                Text("正在整理书页…", style = Refract.type.mono, color = c.inkPrimary)
                            }
                        }
                    }
                }
                state.notes.isEmpty() -> EmptyLibrary(onCreateNote = onCreateNote, onAddImages = onAddImages)
                else -> {
                    var archiveDeckMode by rememberSaveable { mutableStateOf(true) }
                    Column(Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TagChip(
                                label = "档案翻阅",
                                tone = if (archiveDeckMode) TagTone.SELECTED else TagTone.NEUTRAL,
                                onClick = { archiveDeckMode = true },
                            )
                            TagChip(
                                label = "平面列表",
                                tone = if (!archiveDeckMode) TagTone.SELECTED else TagTone.NEUTRAL,
                                onClick = { archiveDeckMode = false },
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                if (archiveDeckMode) "矩阵滑移 · 原地抽牌" else "GRID INDEX",
                                style = Refract.type.monoSmall.copy(fontSize = 9.sp),
                                color = c.inkTertiary,
                            )
                        }
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            if (archiveDeckMode) {
                                val folderNames = remember(state.folders) { state.folders.associate { it.id to it.name } }
                                val archiveItems = remember(state.notes, folderNames, selected) {
                                    state.notes.map { note ->
                                        val typeCode = when {
                                            note.hasBlockKind(BlockKinds.AUDIO) -> "AUD"
                                            note.hasBlockKind(BlockKinds.IMAGE) -> "IMG"
                                            else -> "DOC"
                                        }
                                        val typeLabel = when (typeCode) {
                                            "AUD" -> "音频档案"
                                            "IMG" -> "图文档案"
                                            else -> "文本档案"
                                        }
                                        val folderName = note.folderId?.let { folderNames[it] } ?: "未分类"
                                        val tagPart = note.tags.take(2).joinToString(" / ") { it.name }
                                        val metaValue = if (tagPart.isNotBlank()) "$folderName · $tagPart" else folderName
                                        ArchiveDeckItem(
                                            id = note.id,
                                            code = "X-" + note.id.toString().padStart(3, '0'),
                                            stickerCode = "NO." + note.id.toString().padStart(3, '0'),
                                            typeCode = typeCode,
                                            typeLabel = typeLabel,
                                            title = note.title.ifBlank { "未命名笔记" },
                                            body = AnnotatedString(note.excerpt.ifBlank { "此档案暂无摘要，打开笔记查看完整正文与批注。" }),
                                            tags = note.tags.map { it.name },
                                            metaLabel = "ARCHIVE INDEX",
                                            metaValue = metaValue,
                                            dateLabel = formatCardDate(note.updatedAt),
                                            pinned = note.pinned,
                                            running = note.mediaRunning,
                                            selected = note.id in selected,
                                        )
                                    }
                                }
                                ArchiveDeck(
                                    items = archiveItems,
                                    modifier = Modifier.fillMaxSize().padding(bottom = 58.dp),
                                    onOpenItem = { id -> onOpenNote(id) },
                                    onToggleSelect = { id -> viewModel.toggleSelect(id) },
                                )
                            } else {
                                LazyVerticalGrid(
                                    columns = GridCells.Adaptive(minSize = 268.dp),
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(top = 8.dp, bottom = 132.dp),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(16.dp),
                                ) {
                                    itemsIndexed(state.notes, key = { _, note -> note.id }) { index, note ->
                                        NoteCard(
                                            note = note,
                                            index = index,
                                            selected = note.id in selected,
                                            selectionMode = selected.isNotEmpty(),
                                            coverFile = note.coverPath?.let { assetStore.fileFor(it) },
                                            onClick = {
                                                if (selected.isNotEmpty()) viewModel.toggleSelect(note.id) else onOpenNote(note.id)
                                            },
                                            onLongClick = { viewModel.toggleSelect(note.id) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showMoveDialog) {
        MoveDialog(
            folders = state.folders,
            selectedCount = selected.size,
            onDismiss = { showMoveDialog = false },
            onPick = { folderId, name ->
                showMoveDialog = false
                viewModel.moveSelected(folderId, name)
            },
        )
    }

    if (showTagDialog) {
        BulkTagDialog(
            state = state,
            selectedIds = selected,
            onDismiss = { showTagDialog = false },
            onAdd = { viewModel.addTagToSelected(it) },
            onAddExisting = { viewModel.addTagToSelected(it) },
            onRemove = { viewModel.removeTagFromSelected(it.id, it.name) },
        )
    }

    if (showDeleteDialog) {
        ConfirmDialog(
            title = "删除 ${selected.size} 条笔记？",
            body = "笔记中的图片与音频文件会一并删除，且无法恢复。",
            confirmText = "删除",
            danger = true,
            onDismiss = { showDeleteDialog = false },
            onConfirm = {
                showDeleteDialog = false
                viewModel.deleteSelected()
            },
        )
    }
}

@Composable
internal fun SelectionBar(
    selectedCount: Int,
    totalCount: Int,
    onOrganize: () -> Unit,
    onMove: () -> Unit,
    onTags: () -> Unit,
    onDelete: () -> Unit,
    onSelectAll: () -> Unit,
    onClose: () -> Unit,
) {
    val c = Refract.colors
    GlassPanel(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        strong = true,
        radius = RefractDimens.cardRadius,
        auroraEdge = false,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                Modifier
                    .clip(RoundedCornerShape(RefractDimens.cardRadius))
                    .background(DossierInk)
                    .padding(horizontal = 11.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.size(5.dp).background(c.acid))
                Text("已选 $selectedCount", style = Refract.type.mono.copy(fontWeight = FontWeight.Bold), color = DossierPaper)
                Text("/ $totalCount", style = Refract.type.monoSmall, color = DossierPaper.copy(alpha = 0.65f))
            }
            VerticalRuleWithLime()
            LimeAction(text = "整理", onClick = onOrganize, icon = Icons.Outlined.AutoAwesome, compact = true)
            IconLabelButton(icon = Icons.Outlined.FolderOpen, label = "移动", onClick = onMove)
            IconLabelButton(icon = Icons.AutoMirrored.Outlined.Label, label = "标签", onClick = onTags)
            if (selectedCount < totalCount) {
                IconLabelButton(icon = Icons.Outlined.SelectAll, label = "全选", onClick = onSelectAll)
            }
            IconLabelButton(icon = Icons.Outlined.DeleteOutline, label = "删除", onClick = onDelete)
            Spacer(Modifier.width(2.dp))
            ClosePill(onClick = onClose, contentDescription = "退出多选")
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun NoteCard(
    note: NoteSummary,
    index: Int,
    selected: Boolean,
    selectionMode: Boolean,
    coverFile: File?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val c = Refract.colors
    val motion = Refract.motionEnabled
    val density = LocalDensity.current
    val entrance = remember { Animatable(if (motion) 0f else 1f) }
    val tagSlide = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(motion, note.id) {
        if (!motion) {
            entrance.snapTo(1f)
            tagSlide.snapTo(1f)
            return@LaunchedEffect
        }
        entrance.snapTo(0f)
        tagSlide.snapTo(0f)
        val stagger = index.coerceAtMost(8) * RefractMotion.NodeStaggerMs
        coroutineScope {
            launch {
                delay(stagger.toLong())
                entrance.animateTo(1f, tween(480, easing = RefractMotion.LabPush))
            }
            launch {
                delay((stagger + 60).toLong())
                tagSlide.animateTo(1f, RefractMotion.wipe(0f, 1f))
            }
        }
    }

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && motion) 0.97f else 1f,
        animationSpec = tween(200, easing = RefractMotion.Snap),
        label = "dossier-press",
    )
    val borderSpec: AnimationSpec<Color> = if (motion) {
        tween(RefractMotion.FastMs, easing = RefractMotion.LabSharp)
    } else {
        snap()
    }
    val borderColor by animateColorAsState(
        targetValue = if (selected) c.amber else c.glassStroke,
        animationSpec = borderSpec,
        label = "dossier-border",
    )
    val markerColor by animateColorAsState(
        targetValue = if (selected) c.amber else c.inkPrimary,
        animationSpec = borderSpec,
        label = "dossier-marker",
    )
    val shape = RoundedCornerShape(RefractDimens.cardRadius)
    val distancePx = with(density) { 44.dp.toPx() }
    val tagShiftPx = with(density) { (-22).dp.toPx() }

    val typeCode = when {
        note.hasBlockKind(BlockKinds.AUDIO) -> "AUD"
        note.hasBlockKind(BlockKinds.IMAGE) -> "IMG"
        else -> "DOC"
    }
    val typeLabel = when (typeCode) {
        "AUD" -> "音频档案"
        "IMG" -> "图文档案"
        else -> "文本档案"
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                val p = entrance.value
                alpha = p.coerceIn(0f, 1f)
                val combinedScale = pressScale * (0.96f + 0.04f * p)
                scaleX = combinedScale
                scaleY = combinedScale
                translationY = (1f - p) * distancePx
                rotationZ = (1f - p) * -6f
            }
            .shadow(if (selected) 8.dp else 4.dp, shape)
            .clip(shape)
            .background(c.glassFillStrong)
            .border(if (selected) 1.5.dp else 1.dp, borderColor, shape)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick,
            ),
    ) {
        Column(Modifier.fillMaxWidth()) {
            // Archival index strip
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(c.inkPrimary.copy(alpha = 0.035f))
                    .padding(horizontal = 13.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(6.dp).background(markerColor))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "NO.${(index + 1).toString().padStart(3, '0')}",
                    style = Refract.type.mono.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                    color = c.inkPrimary,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "FILE NUMBER: X-${note.id.toString().padStart(3, '0')}",
                    style = Refract.type.monoSmall.copy(fontSize = 8.sp),
                    color = c.inkTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(formatCardDate(note.updatedAt), style = Refract.type.monoSmall, color = c.inkSecondary)
                if (note.mediaRunning) {
                    Spacer(Modifier.width(8.dp))
                    PrismSpinner(size = 12.dp, lineColor = c.inkSecondary, nodeColor = c.amber)
                    Spacer(Modifier.width(4.dp))
                    Text("识别中", style = Refract.type.monoSmall, color = c.amber)
                } else if (note.pinned) {
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.Outlined.PushPin, contentDescription = "已置顶", tint = c.amber, modifier = Modifier.size(13.dp))
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.glassStroke))

            if (coverFile != null && coverFile.exists()) {
                Box(Modifier.fillMaxWidth()) {
                    AsyncImage(
                        model = coverFile,
                        contentDescription = "笔记封面图",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(136.dp)
                            .background(c.bgDepth.copy(alpha = 0.45f)),
                    )
                    Row(
                        Modifier
                            .align(Alignment.BottomStart)
                            .background(DossierInk)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LabInfinityLogo(Modifier.size(width = 16.dp, height = 9.dp), color = DossierPaper)
                        Spacer(Modifier.width(6.dp))
                        Text("ATT / 01", style = Refract.type.monoSmall.copy(fontSize = 8.sp), color = DossierPaper)
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(c.glassStroke))
            }

            Column(Modifier.fillMaxWidth().padding(14.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.graphicsLayer {
                        val p = tagSlide.value
                        alpha = p.coerceIn(0f, 1f)
                        translationX = (1f - p) * tagShiftPx
                    },
                ) {
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(RefractDimens.cardRadius))
                            .background(DossierInk)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(Modifier.size(4.dp).background(c.acid))
                        Text(typeCode, style = Refract.type.monoSmall.copy(fontWeight = FontWeight.Bold), color = DossierPaper)
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(typeLabel, style = Refract.type.monoSmall, color = c.inkSecondary)
                    if (note.folderId == null) {
                        Spacer(Modifier.width(8.dp))
                        VerticalRuleWithLime(heightDp = 12)
                        Spacer(Modifier.width(8.dp))
                        Text("未分类", style = Refract.type.monoSmall, color = c.inkTertiary)
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    text = note.title.ifBlank { "未命名笔记" },
                    style = Refract.type.title.copy(fontSize = 21.sp, lineHeight = 26.sp),
                    color = c.inkPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (note.excerpt.isNotBlank()) {
                    Spacer(Modifier.height(7.dp))
                    Text(
                        text = note.excerpt,
                        style = Refract.type.bodySmall.copy(lineHeight = 20.sp),
                        color = c.inkSecondary,
                        maxLines = if (coverFile != null) 2 else 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (note.tags.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        note.tags.take(3).forEach { tag ->
                            TagChip(label = tag.name, tone = TagTone.NEUTRAL)
                        }
                        if (note.tags.size > 3) TagChip(label = "+${note.tags.size - 3}", tone = TagTone.DARK)
                    }
                }
            }

            // Technical footer
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.glassStroke))
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MediaGlyph(visible = note.hasBlockKind(BlockKinds.TEXT), icon = Icons.AutoMirrored.Outlined.Notes, label = "文字")
                if (note.hasBlockKind(BlockKinds.IMAGE)) MediaGlyph(visible = true, icon = Icons.Outlined.Image, label = "图片")
                if (note.hasBlockKind(BlockKinds.AUDIO)) MediaGlyph(visible = true, icon = Icons.Outlined.GraphicEq, label = "音频")
                Spacer(Modifier.weight(1f))
                if (selectionMode) {
                    val chipBg by animateColorAsState(
                        targetValue = if (selected) DossierInk else Color.Transparent,
                        animationSpec = borderSpec,
                        label = "select-chip-bg",
                    )
                    val chipFg by animateColorAsState(
                        targetValue = if (selected) DossierPaper else c.inkSecondary,
                        animationSpec = borderSpec,
                        label = "select-chip-fg",
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(RefractDimens.cardRadius))
                            .background(chipBg)
                            .border(1.dp, if (selected) DossierInk else c.glassStroke, RoundedCornerShape(RefractDimens.cardRadius))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(Modifier.size(5.dp).background(if (selected) c.acid else c.inkTertiary))
                        Text(
                            text = if (selected) "已选择" else "选择",
                            style = Refract.type.monoSmall,
                            color = chipFg,
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(RefractDimens.cardRadius))
                            .background(DossierInk)
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(Modifier.size(4.dp).background(c.acid))
                        Text("OPEN →", style = Refract.type.monoSmall, color = DossierPaper)
                    }
                }
            }
        }
    }
}

@Composable
private fun VerticalRuleWithLime(modifier: Modifier = Modifier, heightDp: Int = 24) {
    val c = Refract.colors
    Box(
        modifier = modifier.width(7.dp).height(heightDp.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.width(1.dp).fillMaxHeight().background(c.glassStroke))
        Box(Modifier.size(4.dp).background(c.acid).border(1.dp, c.inkPrimary.copy(alpha = 0.4f)))
    }
}

@Composable
private fun MediaGlyph(visible: Boolean, icon: ImageVector, label: String) {
    if (!visible) return
    val c = Refract.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(icon, contentDescription = label, tint = c.inkSecondary, modifier = Modifier.size(14.dp))
        Text(label, style = Refract.type.monoSmall, color = c.inkTertiary)
    }
}

@Composable
private fun SquareOutlineButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    val c = Refract.colors
    val motion = Refract.motionEnabled
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && motion) 0.97f else 1f,
        animationSpec = tween(200, easing = RefractMotion.Snap),
        label = "square-btn-scale",
    )
    val shape = RoundedCornerShape(RefractDimens.cardRadius)
    Row(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(c.glassFillStrong)
            .border(1.dp, c.inkPrimary.copy(alpha = 0.35f), shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 15.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(5.dp).background(c.amber))
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = c.inkPrimary, modifier = Modifier.size(17.dp))
        }
        Text(text, style = Refract.type.body.copy(fontWeight = FontWeight.Bold, fontSize = 14.sp), color = c.inkPrimary)
    }
}

@Composable
private fun EmptyLibrary(onCreateNote: () -> Unit, onAddImages: () -> Unit) {
    val c = Refract.colors
    val motion = Refract.motionEnabled
    val entrance = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(motion) {
        if (motion) {
            entrance.snapTo(0f)
            entrance.animateTo(1f, tween(520, easing = RefractMotion.LabPush))
        } else {
            entrance.snapTo(1f)
        }
    }
    Box(
        Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 12.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        GlassPanel(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .graphicsLayer {
                    val p = entrance.value
                    alpha = p.coerceIn(0f, 1f)
                    translationY = (1f - p) * 48.dp.toPx()
                    rotationZ = (1f - p) * -4f
                },
            strong = true,
            radius = RefractDimens.cardRadius,
            auroraEdge = false,
            contentPadding = PaddingValues(0.dp),
        ) {
            Column(Modifier.fillMaxWidth()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .labGridBackground(gridSize = 24.dp, color = c.inkPrimary)
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BrandMark(size = 52.dp)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text("START HERE", style = Refract.type.label, color = c.inkPrimary)
                        Spacer(Modifier.height(3.dp))
                        Text("空白也是一种可能", style = Refract.type.mono, color = c.inkSecondary)
                        Text("FILE NUMBER: X-001", style = Refract.type.monoSmall, color = c.inkTertiary)
                    }
                    LabCrosshair(size = 22.dp)
                }
                LabSectionRule(Modifier.padding(horizontal = 24.dp), label = "SECTION 01 / INITIALIZE")
                Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 26.dp)) {
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "从一点光开始",
                        style = Refract.type.display.copy(fontSize = 38.sp, lineHeight = 44.sp),
                        color = c.inkPrimary,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "写下一段文字，插入一张图片，或录一段声音。折光会替你提取文字、整理分类，并在需要时重新照亮它们。",
                        style = Refract.type.body,
                        color = c.inkSecondary,
                    )
                    Spacer(Modifier.height(24.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LimeAction(text = "写一条笔记", onClick = onCreateNote, icon = Icons.Outlined.EditNote)
                        SquareOutlineButton(
                            text = "插入图片",
                            onClick = onAddImages,
                            icon = Icons.Outlined.PhotoLibrary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun MoveDialog(
    folders: List<com.refract.study.core.model.Folder>,
    selectedCount: Int,
    onDismiss: () -> Unit,
    onPick: (Long?, String) -> Unit,
) {
    val c = Refract.colors
    val paths = remember(folders) { folders.pathsById() }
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
                        Text("MOVE NOTES", style = Refract.type.label, color = c.inkSecondary)
                        Text("移动到文件夹", style = Refract.type.heading, color = c.inkPrimary)
                    }
                    ClosePill(onClick = onDismiss)
                }
                Spacer(Modifier.height(10.dp))
                LabSectionRule(label = "TARGET DIRECTORY")
                Spacer(Modifier.height(8.dp))
                Text("将 $selectedCount 条笔记移动到：", style = Refract.type.bodySmall, color = c.inkSecondary)
                Spacer(Modifier.height(10.dp))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    FolderOptionRow("未分类", "没有文件夹的收件箱", selected = false, onClick = { onPick(null, "未分类") })
                    paths.toSortedMap(compareBy { paths[it] }).forEach { (id, path) ->
                        FolderOptionRow(path, "文件夹", selected = false, onClick = { onPick(id, path) })
                    }
                }
                if (paths.isEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text("还没有文件夹，可在「文件夹」视图或笔记库中新建。", style = Refract.type.monoSmall, color = c.inkTertiary)
                }
            }
        }
    }
}

@Composable
private fun FolderOptionRow(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
    val c = Refract.colors
    val bg = if (selected) DossierInk else c.glassFillStrong
    val fg = if (selected) DossierPaper else c.inkPrimary
    val subFg = if (selected) DossierPaper.copy(alpha = 0.7f) else c.inkTertiary
    val shape = RoundedCornerShape(RefractDimens.cardRadius)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(shape)
            .background(bg)
            .border(1.dp, if (selected) DossierInk else c.glassStroke, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(5.dp).background(if (selected) c.acid else c.amber))
        Spacer(Modifier.width(8.dp))
        Icon(Icons.Outlined.FolderOpen, contentDescription = null, tint = fg, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = Refract.type.body.copy(fontWeight = FontWeight.Medium), color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = Refract.type.monoSmall, color = subFg, maxLines = 1)
        }
        Text("→", style = Refract.type.mono, color = if (selected) c.acid else c.inkSecondary)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BulkTagDialog(
    state: LibraryUiState,
    selectedIds: Set<Long>,
    onDismiss: () -> Unit,
    onAdd: (String) -> Unit,
    onAddExisting: (com.refract.study.core.model.Tag) -> Unit,
    onRemove: (com.refract.study.core.model.Tag) -> Unit,
) {
    val c = Refract.colors
    var input by remember { mutableStateOf("") }
    val selectedNotes = state.notes.filter { it.id in selectedIds }
    val countById = HashMap<Long, Int>()
    selectedNotes.forEach { note -> note.tags.forEach { tag -> countById[tag.id] = (countById[tag.id] ?: 0) + 1 } }
    val total = selectedNotes.size.coerceAtLeast(1)

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        GlassPanel(
            modifier = Modifier.padding(24.dp).widthIn(max = 520.dp).fillMaxWidth(),
            strong = true,
            radius = RefractDimens.cardRadius,
            auroraEdge = false,
            contentPadding = PaddingValues(22.dp),
        ) {
            Column(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("TAG NOTES", style = Refract.type.label, color = c.inkSecondary)
                        Text("批量调整标签", style = Refract.type.heading, color = c.inkPrimary)
                    }
                    ClosePill(onClick = onDismiss)
                }
                Spacer(Modifier.height(10.dp))
                LabSectionRule(label = "TAG OPERATION")
                Spacer(Modifier.height(8.dp))
                Text("点击标签：已有则从全部所选笔记移除，未全有则补全到全部笔记。", style = Refract.type.bodySmall, color = c.inkSecondary)
                Spacer(Modifier.height(12.dp))
                if (state.tags.isEmpty()) {
                    Text("还没有标签，在下方输入第一个。", style = Refract.type.mono, color = c.inkTertiary)
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(max = 200.dp).verticalScroll(rememberScrollState()),
                    ) {
                        state.tags.forEach { tag ->
                            val count = countById[tag.id] ?: 0
                            val tone = when (count) {
                                total -> TagTone.SELECTED
                                0 -> TagTone.NEUTRAL
                                else -> TagTone.ADDED
                            }
                            TagChip(
                                label = if (count == 0) tag.name else "${tag.name} · $count/$total",
                                tone = tone,
                                onClick = {
                                    if (count > 0) onRemove(tag) else onAddExisting(tag)
                                },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it.take(16) },
                        singleLine = true,
                        placeholder = { Text("新标签（2–16 字）", style = Refract.type.bodySmall, color = c.inkTertiary) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(RefractDimens.cardRadius),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = c.inkPrimary,
                            unfocusedBorderColor = c.glassStroke,
                            cursorColor = c.amber,
                            focusedContainerColor = c.glassFillStrong,
                            unfocusedContainerColor = c.glassFillStrong,
                        ),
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

@Composable
fun ConfirmDialog(
    title: String,
    body: String,
    confirmText: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    danger: Boolean = false,
) {
    val c = Refract.colors
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        GlassPanel(
            modifier = Modifier.padding(24.dp).widthIn(max = 420.dp).fillMaxWidth(),
            strong = true,
            radius = RefractDimens.cardRadius,
            auroraEdge = false,
            contentPadding = PaddingValues(22.dp),
        ) {
            Column(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(6.dp).background(if (danger) c.danger else c.amber))
                    Spacer(Modifier.width(8.dp))
                    Text("CONFIRM / 操作确认", style = Refract.type.label, color = c.inkSecondary)
                }
                Spacer(Modifier.height(12.dp))
                Text(title, style = Refract.type.heading.copy(fontSize = 23.sp), color = c.inkPrimary)
                Spacer(Modifier.height(8.dp))
                Text(body, style = Refract.type.body, color = c.inkSecondary)
                Spacer(Modifier.height(12.dp))
                LabSectionRule(label = null)
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    SquareOutlineButton(text = "取消", onClick = onDismiss)
                    Spacer(Modifier.width(8.dp))
                    if (danger) {
                        val shape = RoundedCornerShape(RefractDimens.cardRadius)
                        Row(
                            modifier = Modifier
                                .clip(shape)
                                .background(c.danger)
                                .clickable(onClick = onConfirm)
                                .padding(horizontal = 16.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Box(Modifier.size(5.dp).background(DossierPaper))
                            Text(confirmText, style = Refract.type.body.copy(fontWeight = FontWeight.Bold), color = DossierPaper)
                        }
                    } else {
                        LimeAction(text = confirmText, onClick = onConfirm, compact = true)
                    }
                }
            }
        }
    }
}

private fun formatCardDate(timestamp: Long): String {
    val now = System.currentTimeMillis()
    val sameYear = SimpleDateFormat("yyyy", Locale.getDefault()).format(Date(now)) ==
        SimpleDateFormat("yyyy", Locale.getDefault()).format(Date(timestamp))
    val pattern = if (sameYear) "MM.dd" else "yyyy.MM.dd"
    return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(timestamp))
}
