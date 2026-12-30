package com.refract.study.feature.views.tags

import com.refract.study.feature.views.SelectionMark
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Image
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.refract.study.core.RefractApp
import com.refract.study.core.model.BlockKinds
import com.refract.study.core.model.NoteSummary
import com.refract.study.core.model.Tag
import com.refract.study.core.model.hasBlockKind
import com.refract.study.designsystem.component.ClosePill
import com.refract.study.designsystem.component.GlassPanel
import com.refract.study.designsystem.component.LabCrosshair
import com.refract.study.designsystem.component.LabSectionRule
import com.refract.study.designsystem.component.PrismSpinner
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

private val TagInk = Color(0xFF0B0C0A)
private val TagPaper = Color(0xFFF5F4F0)

@Composable
fun TagWallPane(
    notes: List<NoteSummary>,
    tags: List<Tag>,
    expanded: Boolean,
    onOpenNote: (Long, String?) -> Unit,
    modifier: Modifier = Modifier,
    selectedIds: Set<Long> = emptySet(),
    selectionMode: Boolean = false,
    onToggleSelect: ((Long) -> Unit)? = null,
    onEnterSelection: ((Long) -> Unit)? = null,
) {
    val c = Refract.colors
    val context = LocalContext.current
    val container = remember(context) { (context.applicationContext as RefractApp).container }
    val scope = rememberCoroutineScope()
    var selectedTagId by rememberSaveable { mutableStateOf<Long?>(null) }
    var tagToDelete by remember { mutableStateOf<Tag?>(null) }
    val counts = remember(notes, tags) {
        val map = HashMap<Long, Int>()
        notes.forEach { note -> note.tags.forEach { tag -> map[tag.id] = (map[tag.id] ?: 0) + 1 } }
        map
    }
    val selectedTag = tags.firstOrNull { it.id == selectedTagId }
    val selectedNotes = remember(notes, selectedTagId) {
        if (selectedTagId == null) emptyList() else notes.filter { note -> note.tags.any { it.id == selectedTagId } }.sortedByDescending { it.updatedAt }
    }

    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 1320.dp).fillMaxWidth().fillMaxHeight().padding(horizontal = 20.dp, vertical = 8.dp)) {
            if (expanded) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    GlassPanel(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        strong = true,
                        radius = RefractDimens.cardRadius,
                        auroraEdge = false,
                        contentPadding = PaddingValues(20.dp),
                    ) {
                        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                            TagCloudContent(
                                tags = tags,
                                counts = counts,
                                selectedTagId = selectedTagId,
                                onSelect = { tagId -> selectedTagId = if (selectedTagId == tagId) null else tagId },
                            )
                        }
                    }
                    GlassPanel(
                        modifier = Modifier.width(370.dp).fillMaxHeight(),
                        strong = true,
                        radius = RefractDimens.cardRadius,
                        auroraEdge = false,
                        contentPadding = PaddingValues(18.dp),
                    ) {
                        Column(Modifier.fillMaxSize()) {
                            if (selectedTag == null) {
                                TagDetailPlaceholder()
                            } else {
                                Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
                                    TagDetailContent(
                                        tag = selectedTag,
                                        notes = selectedNotes,
                                        onOpenNote = onOpenNote,
                                        onDelete = { tagToDelete = selectedTag },
                                        onClose = { selectedTagId = null },
                                        selectedIds = selectedIds,
                                        selectionMode = selectionMode,
                                        onToggleSelect = onToggleSelect,
                                        onEnterSelection = onEnterSelection,
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    GlassPanel(
                        modifier = Modifier.fillMaxWidth(),
                        strong = true,
                        radius = RefractDimens.cardRadius,
                        auroraEdge = false,
                        contentPadding = PaddingValues(18.dp),
                    ) {
                        TagCloudContent(
                            tags = tags,
                            counts = counts,
                            selectedTagId = selectedTagId,
                            onSelect = { tagId -> selectedTagId = if (selectedTagId == tagId) null else tagId },
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    GlassPanel(
                        modifier = Modifier.fillMaxWidth(),
                        strong = true,
                        radius = RefractDimens.cardRadius,
                        auroraEdge = false,
                        contentPadding = PaddingValues(18.dp),
                    ) {
                        if (selectedTag == null) {
                            TagDetailPlaceholder()
                        } else {
                            TagDetailContent(
                                tag = selectedTag,
                                notes = selectedNotes,
                                onOpenNote = onOpenNote,
                                onDelete = { tagToDelete = selectedTag },
                                onClose = { selectedTagId = null },
                                selectedIds = selectedIds,
                                selectionMode = selectionMode,
                                onToggleSelect = onToggleSelect,
                                onEnterSelection = onEnterSelection,
                            )
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }

    val deleting = tagToDelete
    if (deleting != null) {
        Dialog(onDismissRequest = { tagToDelete = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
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
                        Text("REMOVE TAG / 解除关联", style = Refract.type.label, color = c.inkSecondary)
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("删除标签「${deleting.name}」？", style = Refract.type.heading.copy(fontSize = 22.sp), color = c.inkPrimary)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "只会解除它与 ${counts[deleting.id] ?: 0} 条笔记的关联，不会删除任何笔记。",
                        style = Refract.type.body,
                        color = c.inkSecondary,
                    )
                    Spacer(Modifier.height(10.dp))
                    LabSectionRule(label = null)
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                        TagSquareButton(text = "取消", onClick = { tagToDelete = null }, danger = false)
                        Spacer(Modifier.width(8.dp))
                        TagSquareButton(
                            text = "删除标签",
                            onClick = {
                                val target = deleting
                                tagToDelete = null
                                selectedTagId = null
                                scope.launch {
                                    runCatching { container.taxonomyRepository.deleteTag(target.id) }
                                        .onSuccess { container.messages.show("已删除标签「${target.name}」，笔记保留") }
                                        .onFailure { container.messages.show(it.message ?: "删除标签失败") }
                                }
                            },
                            danger = true,
                            icon = Icons.Outlined.DeleteOutline,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagCloudContent(
    tags: List<Tag>,
    counts: Map<Long, Int>,
    selectedTagId: Long?,
    onSelect: (Long) -> Unit,
) {
    val c = Refract.colors
    val sortedTags = remember(tags, counts) {
        tags.sortedWith(compareByDescending<Tag> { counts[it.id] ?: 0 }.thenBy { it.name.lowercase() })
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(6.dp).background(TagInk))
        Spacer(Modifier.width(8.dp))
        Text("TAG WALL / 标签墙", style = Refract.type.label, color = c.inkPrimary, modifier = Modifier.weight(1f))
        Text("${tags.size} 个标签 · 字号随使用频次变化", style = Refract.type.monoSmall, color = c.inkSecondary)
    }
    Spacer(Modifier.height(8.dp))
    LabSectionRule(label = "KEYWORD MATRIX")
    Spacer(Modifier.height(10.dp))
    if (tags.isEmpty()) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PrismSpinner(size = 42.dp)
            Spacer(Modifier.height(12.dp))
            Text("还没有标签", style = Refract.type.display.copy(fontSize = 28.sp, lineHeight = 36.sp), color = c.inkPrimary)
            Spacer(Modifier.height(6.dp))
            Text("在编辑器或笔记库多选中给笔记加上标签，它们会在这里长成一面关键词墙。", style = Refract.type.body, color = c.inkSecondary)
        }
    } else {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            sortedTags.forEachIndexed { index, tag ->
                val count = counts[tag.id] ?: 0
                TagTile(
                    tag = tag,
                    count = count,
                    index = index,
                    selected = selectedTagId == tag.id,
                    onClick = { onSelect(tag.id) },
                )
            }
        }
        if (counts.values.any { it == 0 }) {
            Spacer(Modifier.height(12.dp))
            Text("计数为 00 的标签暂时没有关联笔记；删除标签只会解除关联。", style = Refract.type.monoSmall, color = c.inkTertiary)
        }
    }
}

@Composable
private fun TagTile(
    tag: Tag,
    count: Int,
    index: Int,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val c = Refract.colors
    val motion = Refract.motionEnabled
    val entrance = remember(tag.id) { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(tag.id, motion) {
        if (motion) {
            entrance.snapTo(0f)
            delay((index.coerceAtMost(14) * 35L))
            entrance.animateTo(1f, tween(RefractMotion.BaseMs, easing = RefractMotion.LabPush))
        } else {
            entrance.snapTo(1f)
        }
    }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && motion) 0.97f else 1f,
        animationSpec = tween(200, easing = RefractMotion.Snap),
        label = "tag-tile-press",
    )
    val colorSpec: AnimationSpec<Color> = if (motion) {
        tween(RefractMotion.FastMs, easing = RefractMotion.LabSharp)
    } else {
        snap()
    }
    val bg by animateColorAsState(
        targetValue = if (selected) TagInk else c.glassFillStrong,
        animationSpec = colorSpec,
        label = "tag-tile-bg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) c.amber else c.glassStroke,
        animationSpec = colorSpec,
        label = "tag-tile-border",
    )
    val shape = RoundedCornerShape(RefractDimens.cardRadius)
    Row(
        modifier = Modifier
            .graphicsLayer {
                val p = entrance.value
                alpha = p.coerceIn(0f, 1f)
                translationY = (1f - p) * 36.dp.toPx()
                translationX = (1f - p) * 18.dp.toPx()
                rotationZ = (1f - p) * -4f
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(bg)
            .border(if (selected) 1.5.dp else 1.dp, borderColor, shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(5.dp).background(if (selected) c.acid else c.amber))
        Text(
            "#",
            style = Refract.type.mono.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
            color = if (selected) TagPaper.copy(alpha = 0.72f) else c.amber,
        )
        Text(
            tag.name,
            style = Refract.type.heading.copy(
                fontSize = (16 + count.coerceAtMost(6) * 1.4f).sp,
                lineHeight = (22 + count.coerceAtMost(6) * 1.2f).sp,
            ),
            color = if (selected) TagPaper else c.inkPrimary,
            maxLines = 1,
        )
        Text(
            count.toString().padStart(2, '0'),
            style = Refract.type.monoSmall,
            color = if (selected) TagPaper.copy(alpha = 0.72f) else c.inkTertiary,
            modifier = Modifier
                .border(
                    1.dp,
                    if (selected) TagPaper.copy(alpha = 0.25f) else c.glassStroke,
                    RoundedCornerShape(RefractDimens.cardRadius),
                )
                .padding(horizontal = 4.dp, vertical = 1.dp),
        )
    }
}

@Composable
private fun TagDetailPlaceholder() {
    val c = Refract.colors
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(6.dp).background(TagInk))
            Spacer(Modifier.width(8.dp))
            Text("TAG DETAIL / 标签详情", style = Refract.type.label, color = c.inkSecondary, modifier = Modifier.weight(1f))
            LabCrosshair(size = 18.dp)
        }
        Spacer(Modifier.height(10.dp))
        LabSectionRule(label = "STANDBY")
        Spacer(Modifier.height(20.dp))
        Text("选一个标签", style = Refract.type.display.copy(fontSize = 30.sp, lineHeight = 38.sp), color = c.inkPrimary)
        Spacer(Modifier.height(8.dp))
        Text(
            "点按任意标签，查看它连接了哪些笔记。再次点按可取消选择。",
            style = Refract.type.body,
            color = c.inkSecondary,
        )
        Spacer(Modifier.height(10.dp))
        Text("标签是横向的线索；文件夹是纵向的收纳。", style = Refract.type.monoSmall, color = c.inkTertiary)
    }
}

@Composable
private fun TagDetailContent(
    tag: Tag,
    notes: List<NoteSummary>,
    onOpenNote: (Long, String?) -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit,
    selectedIds: Set<Long> = emptySet(),
    selectionMode: Boolean = false,
    onToggleSelect: ((Long) -> Unit)? = null,
    onEnterSelection: ((Long) -> Unit)? = null,
) {
    val c = Refract.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(6.dp).background(TagInk))
        Spacer(Modifier.width(8.dp))
        Text("TAG DETAIL / 标签详情", style = Refract.type.label, color = c.inkSecondary, modifier = Modifier.weight(1f))
        ClosePill(onClick = onClose, contentDescription = "取消选择标签", modifier = Modifier.size(34.dp))
    }
    Spacer(Modifier.height(12.dp))
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(RefractDimens.cardRadius))
            .background(TagInk)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(5.dp).background(c.acid))
        Text(
            "#${tag.name}",
            style = Refract.type.title.copy(fontSize = 24.sp, lineHeight = 28.sp),
            color = TagPaper,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
    Spacer(Modifier.height(10.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("${notes.size} 条笔记", style = Refract.type.mono, color = c.inkSecondary, modifier = Modifier.weight(1f))
        TagSquareButton(text = "删除标签", onClick = onDelete, danger = true, compact = true, icon = Icons.Outlined.DeleteOutline)
    }
    Spacer(Modifier.height(10.dp))
    LabSectionRule(label = "LINKED NOTES")
    Spacer(Modifier.height(10.dp))
    if (notes.isEmpty()) {
        Text("这个标签下暂时没有笔记。", style = Refract.type.bodySmall, color = c.inkSecondary)
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            notes.forEachIndexed { index, note ->
                TagNoteRow(index = index, note = note, selected = note.id in selectedIds, selectionMode = selectionMode, onClick = { onOpenNote(note.id, null) }, onToggleSelect = { onToggleSelect?.invoke(note.id) }, onLongClick = { onEnterSelection?.invoke(note.id) })
            }
        }
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun TagNoteRow(index: Int, note: NoteSummary, selected: Boolean = false, selectionMode: Boolean = false, onClick: () -> Unit, onToggleSelect: () -> Unit = {}, onLongClick: (() -> Unit)? = null) {
    val c = Refract.colors
    val motion = Refract.motionEnabled
    val entrance = remember(note.id) { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(note.id, motion) {
        if (motion) {
            entrance.snapTo(0f)
            delay((index.coerceAtMost(8) * RefractMotion.NodeStaggerMs / 2).toLong())
            entrance.animateTo(1f, tween(RefractMotion.BaseMs, easing = RefractMotion.LabPush))
        } else {
            entrance.snapTo(1f)
        }
    }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && motion) 0.97f else 1f,
        animationSpec = tween(200, easing = RefractMotion.Snap),
        label = "tag-note-press",
    )
    val shape = RoundedCornerShape(RefractDimens.cardRadius)
    Column(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                val p = entrance.value
                alpha = p.coerceIn(0f, 1f)
                translationX = (1f - p) * 32.dp.toPx()
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(if (selected) c.acid.copy(alpha = 0.12f) else c.glassFillStrong)
            .border(if (selected) 1.5.dp else 1.dp, if (selected) c.amber else c.glassStroke, shape)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = { if (selectionMode) onToggleSelect() else onClick() },
                onLongClick = onLongClick,
            )
            .padding(horizontal = 13.dp, vertical = 11.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (selectionMode) {
                SelectionMark(selected = selected)
                Spacer(Modifier.width(8.dp))
            }
            Text(
                "NO.${(index + 1).toString().padStart(3, '0')}",
                style = Refract.type.monoSmall.copy(fontWeight = FontWeight.Bold),
                color = c.amber,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = note.title.ifBlank { "未命名笔记" },
                style = Refract.type.body.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 21.sp),
                color = c.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Text(formatTagDate(note.updatedAt), style = Refract.type.monoSmall, color = c.inkTertiary)
        }
        if (note.excerpt.isNotBlank()) {
            Spacer(Modifier.height(5.dp))
            Text(note.excerpt, style = Refract.type.bodySmall, color = c.inkSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(9.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.glassStroke))
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            if (note.hasBlockKind(BlockKinds.IMAGE)) {
                Icon(Icons.Outlined.Image, contentDescription = "含图片", tint = c.inkSecondary, modifier = Modifier.size(14.dp))
            }
            if (note.hasBlockKind(BlockKinds.AUDIO)) {
                Icon(Icons.Outlined.GraphicEq, contentDescription = "含音频", tint = c.inkSecondary, modifier = Modifier.size(14.dp))
            }
            note.tags.take(2).forEach { tag ->
                TagChip(label = tag.name, tone = TagTone.NEUTRAL)
            }
            Spacer(Modifier.weight(1f))
            Text("打开 →", style = Refract.type.monoSmall, color = c.inkPrimary)
        }
    }
}

@Composable
private fun TagSquareButton(
    text: String,
    onClick: () -> Unit,
    danger: Boolean,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
) {
    val c = Refract.colors
    val motion = Refract.motionEnabled
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && motion) 0.97f else 1f,
        animationSpec = tween(200, easing = RefractMotion.Snap),
        label = "tag-btn-press",
    )
    val shape = RoundedCornerShape(RefractDimens.cardRadius)
    val bg = if (danger) c.danger else c.glassFillStrong
    val fg = if (danger) TagPaper else c.inkPrimary
    Row(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(bg)
            .border(1.dp, if (danger) c.danger else c.inkPrimary.copy(alpha = 0.35f), shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = if (compact) 10.dp else 14.dp, vertical = if (compact) 6.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(if (compact) 14.dp else 16.dp))
        }
        Text(text, style = if (compact) Refract.type.monoSmall else Refract.type.body.copy(fontWeight = FontWeight.Medium, fontSize = 14.sp), color = fg)
    }
}

private fun formatTagDate(timestamp: Long): String {
    val now = System.currentTimeMillis()
    val sameYear = SimpleDateFormat("yyyy", Locale.getDefault()).format(Date(now)) ==
        SimpleDateFormat("yyyy", Locale.getDefault()).format(Date(timestamp))
    return SimpleDateFormat(if (sameYear) "MM.dd" else "yyyy.MM.dd", Locale.getDefault()).format(Date(timestamp))
}
