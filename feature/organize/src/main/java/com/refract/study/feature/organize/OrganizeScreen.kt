package com.refract.study.feature.organize

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.refract.study.core.RefractApp
import com.refract.study.core.RefractVmFactory
import com.refract.study.core.model.AiOperationRecord
import com.refract.study.core.model.FolderAction
import com.refract.study.core.model.OrganizeItem
import com.refract.study.core.model.TagOrigin
import com.refract.study.designsystem.component.CheckMark
import com.refract.study.designsystem.component.EditorialHeader
import com.refract.study.designsystem.component.GlassIconButton
import com.refract.study.designsystem.component.GlassPanel
import com.refract.study.designsystem.component.LabArcDial
import com.refract.study.designsystem.component.LabCrosshair
import com.refract.study.designsystem.component.LabSectionRule
import com.refract.study.designsystem.component.LimeAction
import com.refract.study.designsystem.component.PrismSpinner
import com.refract.study.designsystem.component.StatusChip
import com.refract.study.designsystem.component.StatusTone
import com.refract.study.designsystem.component.TickerStrip
import com.refract.study.designsystem.theme.Refract
import com.refract.study.designsystem.theme.RefractMotion
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val DossierInk = Color(0xFF0B0C0A)
private val DossierPaper = Color(0xFFF5F4F0)

@Composable
private fun Modifier.organizeStagger(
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
private fun Modifier.organizePressScale(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
    pressedScale: Float = 0.97f,
): Modifier {
    val motion = Refract.motionEnabled
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && motion && enabled) pressedScale else 1f,
        animationSpec = tween(durationMillis = 200, easing = RefractMotion.Snap),
        label = "organize-press-scale",
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun OrganizeScreen(
    noteIds: List<Long>,
    previewOnly: Boolean,
    onBack: () -> Unit,
    onDone: () -> Unit,
    onOpenAiSettings: () -> Unit,
    onOpenHistory: () -> Unit,
) {
    val context = LocalContext.current
    val container = remember(context) { (context.applicationContext as RefractApp).container }
    val viewModel: OrganizeViewModel = viewModel(
        key = "organize-${previewOnly}-${noteIds.joinToString("-")}",
        factory = RefractVmFactory(container) { OrganizeViewModel(it, noteIds, previewOnly) },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    val c = Refract.colors

    BackHandler {
        when (state) {
            is OrganizeUiState.Preview -> onBack()
            is OrganizeUiState.Applied -> onDone()
            else -> onBack()
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
        ) {
            Column(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlassIconButton(icon = Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回", onClick = onBack, size = 38.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(Modifier.size(5.dp).background(DossierInk))
                            Text("ORGANIZE / AI 整理", style = Refract.type.label, color = c.inkPrimary, maxLines = 1)
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "DeepSeek · 文件夹与标签",
                            style = Refract.type.monoSmall,
                            color = c.inkSecondary,
                            maxLines = 1,
                        )
                    }
                    if (state !is OrganizeUiState.Loading) {
                        GlassIconButton(icon = Icons.Outlined.History, contentDescription = "整理记录", onClick = onOpenHistory, size = 38.dp)
                    }
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(2.dp)) {
                    Box(Modifier.width(48.dp).fillMaxHeight().background(DossierInk))
                    Box(Modifier.width(10.dp).fillMaxHeight().background(c.acid))
                    Box(Modifier.weight(1f).fillMaxHeight().background(c.glassStroke))
                }
            }

            when (val s = state) {
                is OrganizeUiState.Loading -> OrganizeLoading(progress = progress, previewOnly = previewOnly)
                is OrganizeUiState.Preview -> OrganizePreview(
                    state = s,
                    onToggle = viewModel::toggleItem,
                    onSelectAll = { viewModel.setAllSelected(true) },
                    onSelectNone = { viewModel.setAllSelected(false) },
                    onApply = viewModel::applySelected,
                    onCancel = onBack,
                )
                is OrganizeUiState.Applied -> OrganizeApplied(
                    result = s.result,
                    onDone = onDone,
                    onUndo = { viewModel.undo(s.result.opId, onDone) },
                    onHistory = onOpenHistory,
                )
                is OrganizeUiState.NeedsSetup -> OrganizeMessage(
                    overline = "SETUP REQUIRED",
                    title = "先接通 DeepSeek",
                    message = s.message,
                    icon = Icons.Outlined.AutoAwesome,
                    primaryLabel = "去配置 AI",
                    onPrimary = onOpenAiSettings,
                    secondaryLabel = "返回笔记库",
                    onSecondary = onBack,
                )
                is OrganizeUiState.Error -> OrganizeMessage(
                    overline = "SOMETHING BLOCKED THE LIGHT",
                    title = "这次整理没有完成",
                    message = s.message,
                    primaryLabel = "重试",
                    onPrimary = viewModel::retry,
                    secondaryLabel = "返回",
                    onSecondary = onBack,
                )
                is OrganizeUiState.Empty -> OrganizeMessage(
                    overline = "ALL CLEAR",
                    title = "没有需要改动的内容",
                    message = s.message,
                    icon = Icons.Outlined.CheckCircle,
                    primaryLabel = "完成",
                    onPrimary = onDone,
                    secondaryLabel = "整理记录",
                    onSecondary = onOpenHistory,
                )
            }
        }
    }
}

@Composable
private fun OrganizeLoading(progress: OrganizeProgress, previewOnly: Boolean) {
    val c = Refract.colors
    Column(
        Modifier.fillMaxSize().padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(18.dp))
        Column(Modifier.widthIn(max = 980.dp).fillMaxWidth()) {
            EditorialHeader(
                title = if (previewOnly) "生成整理方案" else "整理未分类笔记",
                overline = "AI ANALYSIS // BATCH",
                ghost = "SORT",
                subtitle = "正在阅读笔记、匹配文件夹与标签；结果会先经过校验，再应用到笔记库。",
                compact = true,
            )
        }
        Spacer(Modifier.height(28.dp))
        GlassPanel(
            modifier = Modifier.widthIn(max = 620.dp).fillMaxWidth().organizeStagger(index = 0, stepMs = 0),
            strong = true,
            radius = 4.dp,
            auroraEdge = true,
            contentPadding = PaddingValues(24.dp),
        ) {
            val frac = if (progress.total <= 1) 0.42f else ((progress.done + 0.4f) / progress.total).coerceIn(0.08f, 1f)
            val dialProgress = if (progress.total <= 1) 0.36f else (progress.done.toFloat() / progress.total.toFloat()).coerceIn(0.05f, 1f)
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(108.dp), contentAlignment = Alignment.Center) {
                    LabArcDial(progress = dialProgress, modifier = Modifier.size(108.dp))
                    Box(
                        Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(DossierInk),
                        contentAlignment = Alignment.Center,
                    ) {
                        PrismSpinner(size = 38.dp, lineColor = DossierPaper, nodeColor = c.acid)
                    }
                }
                Spacer(Modifier.height(22.dp))
                Text(
                    text = if (progress.total > 1) "正在分析第 ${progress.done + 1}/${progress.total} 批" else "正在分析笔记语义",
                    style = Refract.type.heading.copy(fontSize = 22.sp, lineHeight = 28.sp),
                    color = c.inkPrimary,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "只发送完成分类所需的标题、正文节选与标签，不会上传图片和音频文件。",
                    style = Refract.type.bodySmall,
                    color = c.inkSecondary,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(20.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .background(c.inkPrimary.copy(alpha = 0.08f))
                        .border(1.dp, c.glassStroke)
                        .drawBehind {
                            val barW = size.width * frac
                            drawRect(color = DossierInk, topLeft = Offset.Zero, size = Size(barW, size.height))
                            val sq = 6.dp.toPx()
                            drawRect(color = c.acid, topLeft = Offset((barW - sq).coerceAtLeast(0f), (size.height - sq) / 2f), size = Size(sq, sq))
                        },
                )
                Spacer(Modifier.height(14.dp))
                Box(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                    TickerStrip(items = listOf("VALIDATING IDS", "BOUNDING TAGS", "PREPARING DIFF"))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OrganizePreview(
    state: OrganizeUiState.Preview,
    onToggle: (Long) -> Unit,
    onSelectAll: () -> Unit,
    onSelectNone: () -> Unit,
    onApply: () -> Unit,
    onCancel: () -> Unit,
) {
    val c = Refract.colors
    val plan = state.plan
    val selectedCount = state.selected.size
    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            contentPadding = PaddingValues(top = 14.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "header") {
                Column(Modifier.widthIn(max = 1040.dp).fillMaxWidth().padding(horizontal = 20.dp)) {
                    EditorialHeader(
                        title = "整理方案",
                        overline = "REVIEW BEFORE APPLY",
                        ghost = "SORT",
                        subtitle = "共 ${plan.items.size} 条建议 · 文件夹变更 ${plan.items.count { it.changesFolder }} 条 · 新增标签 ${plan.addedTagCount} 个 · 移除标签 ${plan.removedTagCount} 个",
                        compact = true,
                    )
                    Spacer(Modifier.height(12.dp))
                    if (plan.requiresManualTagConfirm) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(2.dp))
                                .background(c.glassFillStrong)
                                .border(1.dp, c.amber, RoundedCornerShape(2.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(8.dp).background(c.amber).border(1.dp, DossierInk))
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "方案包含移除你手动添加的标签，因此不会自动应用。请逐项确认后再应用。",
                                style = Refract.type.bodySmall,
                                color = c.inkPrimary,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    if (plan.warnings.isNotEmpty()) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(2.dp))
                                .background(c.glassFill)
                                .border(1.dp, c.glassStroke, RoundedCornerShape(2.dp))
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(5.dp).background(c.amber))
                            Spacer(Modifier.width(7.dp))
                            Text(
                                plan.warnings.joinToString(" · "),
                                style = Refract.type.monoSmall,
                                color = c.inkSecondary,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(4.dp).background(DossierInk))
                        Spacer(Modifier.width(6.dp))
                        Text("逐项确认", style = Refract.type.monoSmall, color = c.inkSecondary, modifier = Modifier.weight(1f))
                        SquareMiniButton("全选", onClick = onSelectAll)
                        Spacer(Modifier.width(6.dp))
                        SquareMiniButton("全不选", onClick = onSelectNone)
                    }
                    Spacer(Modifier.height(4.dp))
                    LabSectionRule(label = "DOSSIER ITEMS")
                }
            }
            itemsIndexed(plan.items, key = { _, item -> item.noteId }) { index, item ->
                Box(Modifier.widthIn(max = 1040.dp).fillMaxWidth().padding(horizontal = 20.dp)) {
                    OrganizeItemCard(
                        item = item,
                        selected = item.noteId in state.selected,
                        onClick = { onToggle(item.noteId) },
                        index = index,
                    )
                }
            }
            if (state.applyError != null) {
                item(key = "apply-error") {
                    Box(Modifier.widthIn(max = 1040.dp).fillMaxWidth().padding(horizontal = 20.dp)) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(2.dp))
                                .background(c.glassFillStrong)
                                .border(1.dp, c.danger, RoundedCornerShape(2.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(6.dp).background(c.danger))
                            Spacer(Modifier.width(8.dp))
                            Text(state.applyError, style = Refract.type.bodySmall, color = c.inkPrimary)
                        }
                    }
                }
            }
        }
        Box(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            GlassPanel(
                modifier = Modifier.widthIn(max = 1040.dp).fillMaxWidth(),
                strong = true,
                radius = 2.dp,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(2.dp))
                            .background(DossierInk)
                            .padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(Modifier.size(4.dp).background(c.acid))
                        Text(
                            "已选 $selectedCount / ${plan.items.size}",
                            style = Refract.type.mono.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                            color = DossierPaper,
                            maxLines = 1,
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    SquareOutlineAction(text = "放弃", compact = true, enabled = !state.applying, onClick = onCancel)
                    Spacer(Modifier.width(8.dp))
                    LimeAction(
                        text = if (state.applying) "正在应用…" else "应用所选（$selectedCount 条）",
                        icon = Icons.Outlined.AutoAwesome,
                        enabled = selectedCount > 0,
                        loading = state.applying,
                        onClick = onApply,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OrganizeItemCard(item: OrganizeItem, selected: Boolean, onClick: () -> Unit, index: Int = 0) {
    val c = Refract.colors
    val motion = Refract.motionEnabled
    val alpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0.56f,
        animationSpec = if (motion) tween(RefractMotion.FastMs, easing = RefractMotion.Snap) else snap(),
        label = "organize-item-alpha",
    )
    val shape = RoundedCornerShape(2.dp)
    val cardInteraction = remember { MutableInteractionSource() }
    GlassPanel(
        modifier = Modifier
            .fillMaxWidth()
            .organizeStagger(index = index, stepMs = 45, durationMs = 380, riseDp = 18f)
            .graphicsLayer { this.alpha = alpha }
            .organizePressScale(cardInteraction, pressedScale = 0.99f)
            .clip(shape)
            .then(if (selected) Modifier.border(1.dp, DossierInk, shape) else Modifier)
            .clickable(interactionSource = cardInteraction, indication = null, role = Role.Button, onClick = onClick),
        strong = true,
        radius = 2.dp,
        auroraEdge = false,
        contentPadding = PaddingValues(14.dp),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CheckMark(checked = selected)
                Spacer(Modifier.width(10.dp))
                Box(
                    Modifier
                        .clip(RoundedCornerShape(2.dp))
                        .background(DossierInk)
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                ) {
                    Text(String.format(Locale.getDefault(), "#%02d", index + 1), style = Refract.type.monoSmall, color = DossierPaper)
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = item.noteTitle.ifBlank { "未命名笔记" },
                    style = Refract.type.title.copy(fontSize = 18.sp, lineHeight = 24.sp),
                    color = c.inkPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Text("NOTE #${item.noteId}", style = Refract.type.monoSmall, color = c.inkSecondary, maxLines = 1)
            }
            if (item.reason.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text("“${item.reason}”", style = Refract.type.bodySmall, color = c.inkSecondary)
            }
            Spacer(Modifier.height(12.dp))
            if (item.changesFolder) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(2.dp))
                        .background(c.glassFill)
                        .border(1.dp, c.glassStroke, RoundedCornerShape(2.dp))
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.FolderOpen, contentDescription = null, tint = c.inkSecondary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = item.fromFolderPath,
                        style = Refract.type.bodySmall.copy(textDecoration = TextDecoration.LineThrough),
                        color = c.inkTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Icon(
                        Icons.AutoMirrored.Outlined.ArrowForward,
                        contentDescription = "移动到",
                        tint = c.inkPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp).size(16.dp),
                    )
                    Row(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clip(RoundedCornerShape(2.dp))
                            .background(DossierInk)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(Modifier.size(4.dp).background(c.acid))
                        Text(
                            text = item.toFolderPath,
                            style = Refract.type.bodySmall.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp),
                            color = DossierPaper,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (item.folderAction == FolderAction.MOVE_NEW) {
                        Spacer(Modifier.width(6.dp))
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color.Transparent)
                                .border(1.dp, c.amber, RoundedCornerShape(2.dp))
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Box(Modifier.size(5.dp).background(c.amber))
                            Text("新建文件夹", style = Refract.type.monoSmall, color = c.inkPrimary, maxLines = 1)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            if (item.tagsToAdd.isNotEmpty() || item.tagsToRemove.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    item.tagsToRemove.forEach { tag ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            RemovedTag(tag = tag.name)
                            if (tag.origin == TagOrigin.MANUAL) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(c.amber)
                                        .padding(horizontal = 7.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Box(Modifier.size(4.dp).background(DossierInk))
                                    Text(
                                        "手动标签",
                                        style = Refract.type.bodySmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                        color = DossierInk,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                    item.tagsToAdd.forEach { add ->
                        AddedTagBlock(tag = add.name)
                    }
                }
            } else if (!item.changesFolder) {
                Text("无变更", style = Refract.type.monoSmall, color = c.inkTertiary)
            }
        }
    }
}

@Composable
private fun RemovedTag(tag: String) {
    val c = Refract.colors
    val shape = RoundedCornerShape(2.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(Color.Transparent)
            .border(1.dp, c.danger.copy(alpha = 0.6f), shape)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text("−", style = Refract.type.mono.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold), color = c.danger)
        Text(
            tag,
            style = Refract.type.bodySmall.copy(fontSize = 12.sp, textDecoration = TextDecoration.LineThrough),
            color = c.inkSecondary,
            maxLines = 1,
        )
    }
}

@Composable
private fun AddedTagBlock(tag: String) {
    val c = Refract.colors
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(2.dp))
            .background(DossierInk)
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(4.dp).background(c.acid))
        Text(tag, style = Refract.type.bodySmall.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium), color = DossierPaper, maxLines = 1)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OrganizeApplied(
    result: com.refract.study.core.model.AppliedOrganizeResult,
    onDone: () -> Unit,
    onUndo: () -> Unit,
    onHistory: () -> Unit,
) {
    val c = Refract.colors
    Box(Modifier.fillMaxSize().padding(horizontal = 20.dp), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 860.dp).fillMaxWidth().verticalScroll(rememberScrollState())) {
            Spacer(Modifier.height(16.dp))
            EditorialHeader(
                title = "整理完成",
                overline = "APPLIED / ${result.appliedCount} NOTES",
                ghost = "SORTED",
                subtitle = result.summary,
                compact = true,
            )
            Spacer(Modifier.height(20.dp))
            GlassPanel(
                modifier = Modifier.fillMaxWidth().organizeStagger(index = 0, stepMs = 0),
                strong = true,
                radius = 4.dp,
                auroraEdge = true,
                contentPadding = PaddingValues(22.dp),
            ) {
                Column(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(2.dp))
                                .background(DossierInk)
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text("${result.appliedCount}", style = Refract.type.displayBlack.copy(fontSize = 54.sp, lineHeight = 54.sp), color = DossierPaper)
                            Spacer(Modifier.height(4.dp))
                            Box(Modifier.width(28.dp).height(4.dp).background(c.acid))
                        }
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            Text("条笔记已更新", style = Refract.type.title, color = c.inkPrimary)
                            Spacer(Modifier.height(4.dp))
                            Text("文件夹与标签已在事务中写入，索引已同步。", style = Refract.type.bodySmall, color = c.inkSecondary)
                        }
                    }
                    Spacer(Modifier.height(22.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        LimeAction(text = "完成，返回笔记库", icon = Icons.Outlined.CheckCircle, onClick = onDone)
                        OutlineAction("撤销本次整理", Icons.AutoMirrored.Outlined.Undo, onUndo)
                        OutlineAction("整理记录", Icons.Outlined.History, onHistory)
                    }
                    Spacer(Modifier.height(14.dp))
                    Text("撤销只恢复分类与标签，不会覆盖应用后你继续编辑的正文。", style = Refract.type.monoSmall, color = c.inkSecondary)
                }
            }
        }
    }
}

@Composable
private fun OutlineAction(label: String, icon: ImageVector? = null, onClick: () -> Unit) {
    val c = Refract.colors
    val shape = RoundedCornerShape(2.dp)
    val interaction = remember { MutableInteractionSource() }
    Row(
        Modifier
            .organizePressScale(interaction)
            .clip(shape)
            .background(c.glassFillStrong)
            .border(1.dp, c.glassStroke, shape)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .heightIn(min = 46.dp)
            .padding(horizontal = 13.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = c.inkPrimary, modifier = Modifier.size(16.dp))
        } else {
            Box(Modifier.size(4.dp).background(c.inkPrimary))
        }
        Text(label, style = Refract.type.bodySmall.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp), color = c.inkPrimary, maxLines = 1)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OrganizeMessage(
    overline: String,
    title: String,
    message: String,
    primaryLabel: String,
    onPrimary: () -> Unit,
    secondaryLabel: String,
    onSecondary: () -> Unit,
    icon: ImageVector? = null,
) {
    val c = Refract.colors
    Box(Modifier.fillMaxSize().padding(horizontal = 20.dp), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 760.dp).fillMaxWidth().verticalScroll(rememberScrollState())) {
            Spacer(Modifier.height(16.dp))
            EditorialHeader(title = title, overline = overline, ghost = "AI", compact = true)
            Spacer(Modifier.height(20.dp))
            GlassPanel(
                modifier = Modifier.fillMaxWidth().organizeStagger(index = 0, stepMs = 0),
                strong = true,
                radius = 4.dp,
                auroraEdge = true,
                contentPadding = PaddingValues(24.dp),
            ) {
                Column(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        if (icon != null) {
                            Box(
                                Modifier
                                    .size(50.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(DossierInk),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(icon, contentDescription = null, tint = DossierPaper, modifier = Modifier.size(25.dp))
                                Box(Modifier.align(Alignment.TopEnd).padding(4.dp).size(4.dp).background(c.acid))
                            }
                            Spacer(Modifier.width(12.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text("MODULE // STATUS", style = Refract.type.monoSmall, color = c.inkSecondary)
                            Spacer(Modifier.height(4.dp))
                            LabSectionRule()
                        }
                        Spacer(Modifier.width(8.dp))
                        LabCrosshair(color = c.inkPrimary, size = 20.dp)
                    }
                    Spacer(Modifier.height(18.dp))
                    Text(message, style = Refract.type.bodyLarge, color = c.inkPrimary)
                    Spacer(Modifier.height(22.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        LimeAction(text = primaryLabel, onClick = onPrimary)
                        OutlineAction(label = secondaryLabel, onClick = onSecondary)
                    }
                }
            }
        }
    }
}

@Composable
fun OrganizeHistoryScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val container = remember(context) { (context.applicationContext as RefractApp).container }
    val viewModel: OrganizeHistoryViewModel = viewModel(
        key = "organize-history",
        factory = RefractVmFactory(container) { OrganizeHistoryViewModel(it) },
    )
    val history by viewModel.history.collectAsStateWithLifecycle()
    val c = Refract.colors
    BackHandler(onBack = onBack)
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
        ) {
            Column(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlassIconButton(icon = Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回", onClick = onBack, size = 38.dp)
                    Spacer(Modifier.width(12.dp))
                    Box(Modifier.size(5.dp).background(DossierInk))
                    Spacer(Modifier.width(7.dp))
                    Text("ORGANIZE LOG / 整理记录", style = Refract.type.label, color = c.inkPrimary, modifier = Modifier.weight(1f), maxLines = 1)
                    Text("${history.size} 条记录", style = Refract.type.monoSmall, color = c.inkSecondary, maxLines = 1)
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(2.dp)) {
                    Box(Modifier.width(48.dp).fillMaxHeight().background(DossierInk))
                    Box(Modifier.width(10.dp).fillMaxHeight().background(c.acid))
                    Box(Modifier.weight(1f).fillMaxHeight().background(c.glassStroke))
                }
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                contentPadding = PaddingValues(top = 14.dp, bottom = 50.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "history-header") {
                    Column(Modifier.widthIn(max = 860.dp).fillMaxWidth().padding(horizontal = 20.dp)) {
                        EditorialHeader(
                            title = "整理记录",
                            overline = "EVERY SORT CAN BE UNDONE",
                            ghost = "LOG",
                            subtitle = "每次 AI 整理都会保存变更前快照。撤销只恢复文件夹与标签，不覆盖之后继续编辑的正文。",
                            compact = true,
                        )
                        Spacer(Modifier.height(6.dp))
                    }
                }
                if (history.isEmpty()) {
                    item(key = "history-empty") {
                        Box(Modifier.widthIn(max = 860.dp).fillMaxWidth().padding(horizontal = 20.dp)) {
                            GlassPanel(
                                modifier = Modifier.organizeStagger(index = 0, stepMs = 0),
                                strong = true,
                                radius = 2.dp,
                                contentPadding = PaddingValues(22.dp),
                            ) {
                                Column(Modifier.fillMaxWidth()) {
                                    Box(
                                        Modifier
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(DossierInk)
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                    ) {
                                        Text("EMPTY LOG // 0", style = Refract.type.monoSmall, color = DossierPaper)
                                    }
                                    Spacer(Modifier.height(12.dp))
                                    Text("还没有整理记录", style = Refract.type.heading.copy(fontSize = 23.sp, lineHeight = 29.sp), color = c.inkPrimary)
                                    Spacer(Modifier.height(6.dp))
                                    Text("在笔记库点击「一键整理」，或长按多选后选择「整理」，操作会记录在这里。", style = Refract.type.body, color = c.inkSecondary)
                                }
                            }
                        }
                    }
                } else {
                    itemsIndexed(history, key = { _, record -> record.id }) { index, record ->
                        Box(Modifier.widthIn(max = 860.dp).fillMaxWidth().padding(horizontal = 20.dp)) {
                            HistoryCard(record = record, onUndo = { viewModel.undo(record.id) }, index = index)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryCard(record: AiOperationRecord, onUndo: () -> Unit, index: Int = 0) {
    val c = Refract.colors
    val applied = record.status == "APPLIED"
    val undoInteraction = remember { MutableInteractionSource() }
    GlassPanel(
        modifier = Modifier
            .fillMaxWidth()
            .organizeStagger(index = index, stepMs = 45, durationMs = 360, riseDp = 16f),
        strong = true,
        radius = 2.dp,
        contentPadding = PaddingValues(14.dp),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusChip(
                    text = if (applied) "已应用" else "已撤销",
                    tone = if (applied) StatusTone.ACCENT else StatusTone.NEUTRAL,
                )
                Spacer(Modifier.width(10.dp))
                Text(formatHistoryTime(record.createdAt), style = Refract.type.monoSmall, color = c.inkSecondary, modifier = Modifier.weight(1f), maxLines = 1)
                Text("OP/${record.id.take(4).uppercase()}", style = Refract.type.monoSmall, color = c.inkTertiary, maxLines = 1)
                if (applied) {
                    Spacer(Modifier.width(10.dp))
                    Row(
                        Modifier
                            .organizePressScale(undoInteraction, pressedScale = 0.95f)
                            .clip(RoundedCornerShape(2.dp))
                            .background(DossierInk)
                            .clickable(interactionSource = undoInteraction, indication = null, role = Role.Button, onClick = onUndo)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = null, tint = c.acid, modifier = Modifier.size(14.dp))
                        Text("撤销", style = Refract.type.monoSmall, color = DossierPaper)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.glassStroke))
            Spacer(Modifier.height(10.dp))
            Text(record.summary, style = Refract.type.title.copy(fontSize = 18.sp, lineHeight = 25.sp), color = c.inkPrimary)
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (applied) "涉及 ${record.noteCount} 条笔记；可恢复分类与标签。" else "撤销于 " + (record.undoneAt?.let { formatHistoryTime(it) } ?: "—"),
                style = Refract.type.bodySmall,
                color = c.inkSecondary,
            )
        }
    }
}

@Composable
private fun SquareMiniButton(text: String, onClick: () -> Unit) {
    val c = Refract.colors
    val shape = RoundedCornerShape(2.dp)
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier
            .organizePressScale(interaction, pressedScale = 0.95f)
            .clip(shape)
            .background(c.glassFillStrong)
            .border(1.dp, c.glassStroke, shape)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(text, style = Refract.type.monoSmall, color = c.inkPrimary, maxLines = 1)
    }
}

@Composable
private fun SquareOutlineAction(text: String, compact: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    val c = Refract.colors
    val shape = RoundedCornerShape(2.dp)
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier
            .organizePressScale(interaction, enabled = enabled)
            .graphicsLayer { alpha = if (enabled) 1f else 0.4f }
            .clip(shape)
            .background(c.glassFillStrong)
            .border(1.dp, c.glassStroke, shape)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = if (compact) 11.dp else 14.dp, vertical = if (compact) 9.dp else 11.dp),
    ) {
        Text(text, style = Refract.type.bodySmall.copy(fontWeight = FontWeight.Medium), color = c.inkPrimary, maxLines = 1)
    }
}

private fun formatHistoryTime(timestamp: Long): String =
    SimpleDateFormat("yyyy.MM.dd HH:mm", Locale.getDefault()).format(Date(timestamp))
