package com.refract.study.feature.views.outline

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FolderOpen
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.refract.study.core.model.Folder
import com.refract.study.core.model.FolderNode
import com.refract.study.core.model.NoteSummary
import com.refract.study.feature.views.SelectionMark
import com.refract.study.core.model.buildTree
import com.refract.study.designsystem.component.GlassPanel
import com.refract.study.designsystem.component.LabCrosshair
import com.refract.study.designsystem.component.PrismSpinner
import com.refract.study.designsystem.theme.Refract
import com.refract.study.designsystem.theme.RefractDimens
import com.refract.study.designsystem.theme.RefractMotion
import kotlinx.coroutines.delay

private val OutlineInk = Color(0xFF0B0C0A)
private val OutlinePaper = Color(0xFFF5F4F0)

private enum class RowKind { FOLDER, NOTE, HEADING }

private data class OutlineRow(
    val key: String,
    val kind: RowKind,
    val depth: Int,
    val title: String,
    val noteId: Long,
    val blockId: String? = null,
    val count: Int = 0,
    val hasChildren: Boolean = false,
    val expanded: Boolean = false,
    val sectionKey: String? = null,
    val level: Int = 0,
)

@Composable
fun OutlinePane(
    notes: List<NoteSummary>,
    folders: List<Folder>,
    expandedWidth: Boolean = true,
    onOpenNote: (Long, String?) -> Unit,
    modifier: Modifier = Modifier,
    selectedIds: Set<Long> = emptySet(),
    selectionMode: Boolean = false,
    onToggleSelect: ((Long) -> Unit)? = null,
    onEnterSelection: ((Long) -> Unit)? = null,
) {
    val c = Refract.colors
    val motion = Refract.motionEnabled
    var collapsed by remember { mutableStateOf(setOf<String>()) }
    val rows = remember(notes, folders, collapsed) { buildOutlineRows(notes, folders, collapsed) }
    val panelEntrance = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(motion) {
        if (motion) {
            panelEntrance.snapTo(0f)
            panelEntrance.animateTo(1f, tween(RefractMotion.BaseMs, easing = RefractMotion.LabPush))
        } else {
            panelEntrance.snapTo(1f)
        }
    }

    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .widthIn(max = 1040.dp)
                .fillMaxWidth()
                .fillMaxHeight()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .graphicsLayer {
                    val p = panelEntrance.value
                    alpha = p.coerceIn(0f, 1f)
                    translationY = (1f - p) * 36.dp.toPx()
                },
        ) {
            GlassPanel(
                modifier = Modifier.fillMaxSize(),
                strong = true,
                radius = RefractDimens.cardRadius,
                auroraEdge = false,
                contentPadding = PaddingValues(0.dp),
            ) {
                if (rows.isEmpty()) {
                    Column(
                        Modifier.fillMaxSize().padding(28.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        PrismSpinner(size = 42.dp)
                        Spacer(Modifier.height(14.dp))
                        Text("TREE INDEX / EMPTY", style = Refract.type.label, color = c.inkSecondary)
                        Spacer(Modifier.height(8.dp))
                        Text("大纲还是空的", style = Refract.type.display.copy(fontSize = 28.sp, lineHeight = 36.sp), color = c.inkPrimary)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "在笔记编辑器里把段落设为 H1 / H2 / H3，或用文件夹收纳笔记，这里就会自动生成层级大纲。",
                            style = Refract.type.body,
                            color = c.inkSecondary,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 16.dp),
                    ) {
                        item(key = "outline-caption") {
                            Column {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        Modifier
                                            .size(10.dp)
                                            .background(OutlineInk),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Box(Modifier.size(4.dp).background(c.acid))
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        "OUTLINE / 文件夹 → 笔记 → 标题",
                                        style = Refract.type.label,
                                        color = c.inkPrimary,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text("点按标题可直接跳转", style = Refract.type.monoSmall, color = c.inkSecondary)
                                    Spacer(Modifier.width(10.dp))
                                    LabCrosshair(size = 16.dp)
                                }
                                Box(Modifier.fillMaxWidth().height(1.dp).background(c.glassStroke))
                            }
                        }
                        itemsIndexed(rows, key = { _, row -> row.key }) { rowIndex, row ->
                            OutlineRowView(
                                row = row,
                                index = rowIndex,
                                onToggle = { key ->
                                    collapsed = if (key in collapsed) collapsed - key else collapsed + key
                                },
                                onOpenNote = onOpenNote,
                                selected = row.noteId in selectedIds,
                                selectionMode = selectionMode,
                                onToggleSelect = onToggleSelect,
                                onEnterSelection = onEnterSelection,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun OutlineRowView(
    row: OutlineRow,
    index: Int,
    onToggle: (String) -> Unit,
    onOpenNote: (Long, String?) -> Unit,
    selected: Boolean = false,
    selectionMode: Boolean = false,
    onToggleSelect: ((Long) -> Unit)? = null,
    onEnterSelection: ((Long) -> Unit)? = null,
) {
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
        label = "outline-row-press",
    )
    val startPadding = 14.dp + (row.depth.coerceAtMost(8) * 18).dp
    val shape = RoundedCornerShape(RefractDimens.cardRadius)
    val rowModifier = Modifier
        .fillMaxWidth()
        .graphicsLayer {
            val p = entrance.value
            alpha = p.coerceIn(0f, 1f)
            translationX = (1f - p) * 32.dp.toPx()
            translationY = (1f - p) * 14.dp.toPx()
            rotationZ = (1f - p) * -3f
            scaleX = pressScale
            scaleY = pressScale
        }

    when (row.kind) {
        RowKind.FOLDER -> {
            val isSection = row.depth == 0
            val bg = if (isSection) OutlineInk else c.glassFill
            val fg = if (isSection) OutlinePaper else c.inkPrimary
            val muted = if (isSection) OutlinePaper.copy(alpha = 0.72f) else c.inkTertiary
            Row(
                modifier = rowModifier
                    .padding(horizontal = 8.dp, vertical = if (isSection) 3.dp else 2.dp)
                    .clip(shape)
                    .background(bg)
                    .border(1.dp, if (isSection) OutlineInk else c.glassStroke, shape)
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        enabled = row.hasChildren,
                    ) { onToggle(row.key) }
                    .padding(start = startPadding, end = 12.dp, top = if (isSection) 11.dp else 9.dp, bottom = if (isSection) 11.dp else 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isSection) {
                    Box(Modifier.size(7.dp).background(c.acid))
                    Spacer(Modifier.width(8.dp))
                }
                Icon(
                    Icons.Outlined.FolderOpen,
                    contentDescription = null,
                    tint = if (isSection) OutlinePaper else c.inkSecondary,
                    modifier = Modifier.size(if (isSection) 17.dp else 16.dp),
                )
                Spacer(Modifier.width(9.dp))
                Text(
                    text = row.title,
                    style = if (isSection) {
                        Refract.type.title.copy(fontSize = 17.sp, lineHeight = 22.sp)
                    } else {
                        Refract.type.body.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    },
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "${row.count}",
                    style = Refract.type.monoSmall,
                    color = muted,
                    modifier = Modifier
                        .border(1.dp, if (isSection) OutlinePaper.copy(alpha = 0.28f) else c.glassStroke, RoundedCornerShape(RefractDimens.cardRadius))
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                )
                if (row.hasChildren) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = if (row.expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = if (row.expanded) "收起" else "展开",
                        tint = if (isSection) OutlinePaper else c.inkSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        RowKind.NOTE -> Row(
            modifier = rowModifier
                .padding(horizontal = 8.dp, vertical = 1.dp)
                .clip(shape)
                .background(if (selected) c.acid.copy(alpha = 0.14f) else c.glassFillStrong)
                .border(if (selected) 1.5.dp else 1.dp, if (selected) c.amber else c.glassStroke, shape)
                .combinedClickable(
                    interactionSource = interaction,
                    indication = null,
                    onClick = {
                        if (selectionMode && onToggleSelect != null) onToggleSelect.invoke(row.noteId)
                        else onOpenNote(row.noteId, null)
                    },
                    onLongClick = { onEnterSelection?.invoke(row.noteId) },
                )
                .padding(start = startPadding, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selectionMode) {
                SelectionMark(selected = selected)
                Spacer(Modifier.width(8.dp))
            }
            Box(
                Modifier.width(2.dp).height(20.dp).background(c.inkPrimary.copy(alpha = 0.28f)),
            )
            Spacer(Modifier.width(4.dp))
            if (row.hasChildren) {
                Box(Modifier.size(4.dp).background(c.amber))
                Spacer(Modifier.width(5.dp))
            } else {
                Spacer(Modifier.width(9.dp))
            }
            Icon(Icons.AutoMirrored.Outlined.Article, contentDescription = null, tint = c.inkSecondary, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(7.dp))
            Text(
                text = row.title.ifBlank { "未命名笔记" },
                style = Refract.type.bodySmall.copy(fontWeight = FontWeight.Medium, fontSize = 14.sp),
                color = c.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (row.blockId != null) {
                Text("${row.count} 个标题", style = Refract.type.monoSmall, color = c.inkTertiary)
            }
            Spacer(Modifier.width(4.dp))
            if (row.hasChildren) {
                val toggleShape = RoundedCornerShape(RefractDimens.cardRadius)
                Box(
                    Modifier
                        .size(30.dp)
                        .clip(toggleShape)
                        .background(if (row.expanded) c.glassFillStrong else Color.Transparent)
                        .border(1.dp, if (row.expanded) c.amber else c.glassStroke, toggleShape)
                        .clickable { onToggle(row.key) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (row.expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = if (row.expanded) "收起笔记标题" else "展开笔记标题",
                        tint = c.inkPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        RowKind.HEADING -> {
            val isH1 = row.level == 1
            Row(
                modifier = rowModifier
                    .padding(horizontal = 8.dp, vertical = 0.5.dp)
                    .clip(shape)
                    .then(if (isH1) Modifier.background(c.inkPrimary.copy(alpha = 0.03f)) else Modifier)
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        onClick = { onOpenNote(row.noteId, row.blockId) },
                    )
                    .padding(start = startPadding, end = 14.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.width(1.dp).height(16.dp).background(c.inkPrimary.copy(alpha = 0.22f)))
                Spacer(Modifier.width(10.dp))
                val badgeBg = when {
                    isH1 -> OutlineInk
                    row.level == 2 -> c.glassFillStrong
                    else -> Color.Transparent
                }
                val badgeFg = if (isH1) OutlinePaper else if (row.level == 2) c.inkPrimary else c.inkSecondary
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(RefractDimens.cardRadius))
                        .background(badgeBg)
                        .border(
                            1.dp,
                            if (isH1) OutlineInk else if (row.level == 2) c.inkPrimary.copy(alpha = 0.35f) else c.glassStroke,
                            RoundedCornerShape(RefractDimens.cardRadius),
                        )
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (isH1) {
                        Box(Modifier.size(3.dp).background(c.acid))
                    } else if (row.level == 2) {
                        Box(Modifier.size(3.dp).background(c.amber))
                    }
                    Text(
                        "H${row.level}",
                        style = Refract.type.monoSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                        color = badgeFg,
                    )
                }
                Spacer(Modifier.width(9.dp))
                Text(
                    text = row.title,
                    style = when (row.level) {
                        1 -> Refract.type.body.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        2 -> Refract.type.bodySmall.copy(fontWeight = FontWeight.Medium)
                        else -> Refract.type.bodySmall
                    },
                    color = if (row.level == 1) c.inkPrimary else c.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

private fun buildOutlineRows(
    notes: List<NoteSummary>,
    folders: List<Folder>,
    collapsed: Set<String>,
): List<OutlineRow> {
    val rows = mutableListOf<OutlineRow>()

    fun addNotesInFolder(folderId: Long?, depth: Int, sectionKey: String) {
        notes.filter { it.folderId == folderId }
            .sortedByDescending { it.updatedAt }
            .forEach { note ->
                val noteKey = "n:${note.id}"
                val expanded = noteKey !in collapsed
                rows += OutlineRow(
                    key = noteKey,
                    kind = RowKind.NOTE,
                    depth = depth,
                    title = note.title,
                    noteId = note.id,
                    hasChildren = note.headings.isNotEmpty(),
                    expanded = expanded,
                    sectionKey = sectionKey,
                    count = note.headings.size,
                    blockId = if (note.headings.isNotEmpty()) "" else null,
                )
                if (expanded) {
                    note.headings.forEach { heading ->
                        rows += OutlineRow(
                            key = "h:${note.id}:${heading.blockId}",
                            kind = RowKind.HEADING,
                            depth = depth + 1,
                            title = heading.text,
                            noteId = note.id,
                            blockId = heading.blockId,
                            sectionKey = sectionKey,
                            level = heading.level,
                        )
                    }
                }
            }
    }

    fun totalNotesInSubtree(node: FolderNode): Int =
        notes.count { it.folderId == node.folder.id } + node.children.sumOf { totalNotesInSubtree(it) }

    fun addFolder(node: FolderNode, depth: Int) {
        val key = "f:${node.folder.id}"
        val expanded = key !in collapsed
        val direct = notes.count { it.folderId == node.folder.id }
        val hasChildren = node.children.isNotEmpty() || direct > 0
        rows += OutlineRow(
            key = key,
            kind = RowKind.FOLDER,
            depth = depth,
            title = node.folder.name,
            noteId = 0L,
            count = totalNotesInSubtree(node),
            hasChildren = hasChildren,
            expanded = expanded,
            sectionKey = key,
        )
        if (expanded) {
            node.children.forEach { addFolder(it, depth + 1) }
            addNotesInFolder(node.folder.id, depth + 1, key)
        }
    }

    val unclassified = notes.filter { it.folderId == null }
    if (unclassified.isNotEmpty()) {
        val key = "f:unclassified"
        val expanded = key !in collapsed
        rows += OutlineRow(
            key = key,
            kind = RowKind.FOLDER,
            depth = 0,
            title = "未分类",
            noteId = 0L,
            count = unclassified.size,
            hasChildren = true,
            expanded = expanded,
            sectionKey = key,
        )
        if (expanded) addNotesInFolder(null, 1, key)
    }
    folders.buildTree().forEach { addFolder(it, 0) }
    return rows
}
