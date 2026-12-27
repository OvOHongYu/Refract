package com.refract.study.feature.views.graph

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.refract.study.core.model.Folder
import com.refract.study.core.model.NoteSummary
import com.refract.study.core.model.Tag
import com.refract.study.core.model.descendantIds
import com.refract.study.core.model.hasBlockKind
import com.refract.study.core.model.pathsById
import com.refract.study.designsystem.component.ClosePill
import com.refract.study.designsystem.component.GlassIconButton
import com.refract.study.designsystem.component.GlassPanel
import com.refract.study.designsystem.component.IconLabelButton
import com.refract.study.designsystem.component.LabCrosshair
import com.refract.study.designsystem.component.LabInfinityLogo
import com.refract.study.designsystem.component.LabSectionRule
import com.refract.study.designsystem.component.LimeAction
import com.refract.study.designsystem.component.PrismSpinner
import com.refract.study.designsystem.component.SegmentedLens
import com.refract.study.designsystem.component.TagChip
import com.refract.study.designsystem.component.TagTone
import com.refract.study.designsystem.theme.LabCondensed
import com.refract.study.designsystem.theme.Refract
import com.refract.study.designsystem.theme.RefractDimens
import com.refract.study.designsystem.theme.RefractMotion
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.hypot

private val GraphInk = Color(0xFF0B0C0A)
private val GraphPaper = Color(0xFFF5F4F0)

@Composable
fun GenealogyPane(
    notes: List<NoteSummary>,
    folders: List<Folder>,
    tags: List<Tag>,
    expanded: Boolean,
    onOpenNote: (Long, String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Refract.colors
    var lens by remember { mutableStateOf(GraphLens.TAGS) }
    var selectedNodeId by remember { mutableStateOf<String?>(null) }
    var showList by remember { mutableStateOf(false) }
    var scale by remember { mutableStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    val graph = remember(notes, folders, tags, lens) { GraphLayout.build(lens, notes, folders, tags) }
    LaunchedEffect(lens) {
        selectedNodeId = null
        scale = 1f
        offset = Offset.Zero
    }
    LaunchedEffect(graph.nodes) {
        if (selectedNodeId != null && graph.nodes.none { it.id == selectedNodeId }) selectedNodeId = null
    }
    val selectedNode = graph.nodes.firstOrNull { it.id == selectedNodeId }

    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 1440.dp).fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SegmentedLens(
                    options = GraphLens.values().toList(),
                    selected = lens,
                    label = { it.label },
                    onSelect = { lens = it },
                )
                Spacer(Modifier.weight(1f))
                if (!showList && (scale != 1f || offset != Offset.Zero)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .clip(RoundedCornerShape(RefractDimens.cardRadius))
                            .background(c.glassFillStrong)
                            .border(1.dp, c.amber, RoundedCornerShape(RefractDimens.cardRadius))
                            .clickable {
                                scale = 1f
                                offset = Offset.Zero
                            }
                            .padding(horizontal = 9.dp, vertical = 7.dp),
                    ) {
                        Box(Modifier.size(5.dp).background(c.amber))
                        Text("复位视图", style = Refract.type.monoSmall, color = c.inkPrimary)
                    }
                }
                IconLabelButton(
                    icon = if (showList) Icons.Outlined.AccountTree else Icons.AutoMirrored.Outlined.FormatListBulleted,
                    label = if (showList) "图谱" else "关系列表",
                    onClick = { showList = !showList },
                )
            }
            Spacer(Modifier.height(10.dp))

            when {
                graph.nodes.isEmpty() -> {
                    GlassPanel(
                        modifier = Modifier.fillMaxWidth(),
                        strong = true,
                        radius = RefractDimens.cardRadius,
                        auroraEdge = false,
                        contentPadding = PaddingValues(26.dp),
                    ) {
                        Column(Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                PrismSpinner(size = 40.dp)
                                Spacer(Modifier.width(16.dp))
                                Column {
                                    Text("RELATIONS / 谱系", style = Refract.type.label, color = c.inkSecondary)
                                    Text("FILE NUMBER: G-000", style = Refract.type.monoSmall, color = c.inkTertiary)
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            LabSectionRule(label = "NETWORK STANDBY")
                            Spacer(Modifier.height(12.dp))
                            Text("关系尚未成形", style = Refract.type.display.copy(fontSize = 30.sp, lineHeight = 38.sp), color = c.inkPrimary)
                            Spacer(Modifier.height(8.dp))
                            Text(graph.emptyMessage, style = Refract.type.body, color = c.inkSecondary)
                            Spacer(Modifier.height(8.dp))
                            Text("切换上方的「标签谱系 / 文件夹谱系」可以查看另一种关系。", style = Refract.type.monoSmall, color = c.inkTertiary)
                        }
                    }
                }
                showList -> {
                    RelationList(
                        graph = graph,
                        onSelect = { selectedNodeId = it },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 360.dp, max = 640.dp),
                    )
                }
                else -> {
                    Box(Modifier.fillMaxWidth().heightIn(min = 420.dp)) {
                        Row(
                            Modifier.fillMaxSize().heightIn(min = 420.dp, max = if (expanded) 700.dp else 560.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            GraphStage(
                                graph = graph,
                                lens = lens,
                                selectedNodeId = selectedNodeId,
                                scale = scale,
                                offset = offset,
                                onTransform = { newScale, newOffset ->
                                    scale = newScale
                                    offset = newOffset
                                },
                                onSelect = { selectedNodeId = it },
                                onZoomIn = { scale = (scale * 1.25f).coerceAtMost(3.2f) },
                                onZoomOut = { scale = (scale / 1.25f).coerceAtLeast(0.65f) },
                                onReset = {
                                    scale = 1f
                                    offset = Offset.Zero
                                },
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                            )
                            if (expanded) {
                                NodeDetailPanel(
                                    node = selectedNode,
                                    notes = notes,
                                    folders = folders,
                                    tags = tags,
                                    onOpenNote = onOpenNote,
                                    onClose = { selectedNodeId = null },
                                    modifier = Modifier.width(326.dp).fillMaxHeight(),
                                )
                            }
                        }
                        if (!expanded && selectedNode != null) {
                            NodeDetailPanel(
                                node = selectedNode,
                                notes = notes,
                                folders = folders,
                                tags = tags,
                                onOpenNote = onOpenNote,
                                onClose = { selectedNodeId = null },
                                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().heightIn(max = 330.dp),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun GraphStage(
    graph: GraphData,
    lens: GraphLens,
    selectedNodeId: String?,
    scale: Float,
    offset: Offset,
    onTransform: (Float, Offset) -> Unit,
    onSelect: (String?) -> Unit,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Refract.colors
    val shape = RoundedCornerShape(RefractDimens.cardRadius)
    Box(
        modifier
            .shadow(4.dp, shape)
            .clip(shape)
            .background(c.glassFillStrong)
            .border(1.dp, c.glassStroke, shape),
    ) {
        GraphCanvas(
            graph = graph,
            lens = lens,
            selectedNodeId = selectedNodeId,
            scale = scale,
            offset = offset,
            onTransform = onTransform,
            onSelect = onSelect,
            modifier = Modifier.fillMaxSize(),
        )

        // Top-left black instrument nameplate
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp)
                .clip(RoundedCornerShape(RefractDimens.cardRadius))
                .background(GraphInk)
                .padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Box(Modifier.size(4.dp).background(c.acid))
            Text(
                if (lens == GraphLens.TAGS) "CMPT-CTRL / TAG NET" else "CMPT-CTRL / FOLDER TREE",
                style = Refract.type.monoSmall,
                color = GraphPaper,
            )
        }
        Row(
            modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(RefractDimens.cardRadius))
                    .background(c.glassFillStrong)
                    .border(1.dp, c.glassStroke, RoundedCornerShape(RefractDimens.cardRadius))
                    .padding(horizontal = 7.dp, vertical = 4.dp),
            ) {
                Text("${(scale * 100).toInt()}%", style = Refract.type.monoSmall, color = c.inkSecondary)
            }
            LabCrosshair(size = 18.dp)
        }

        Column(
            Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp)
                .widthIn(max = 300.dp)
                .clip(RoundedCornerShape(RefractDimens.cardRadius))
                .background(c.glassFillStrong.copy(alpha = 0.92f))
                .border(1.dp, c.glassStroke, RoundedCornerShape(RefractDimens.cardRadius))
                .padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            Text(
                text = if (graph.aggregated) {
                    "已聚合 ${graph.nodes.size} 个簇 · 隐藏 ${graph.hiddenNoteCount} 条笔记"
                } else {
                    "节点 ${graph.nodes.size} · 连接 ${graph.edges.size}"
                },
                style = Refract.type.monoSmall.copy(fontWeight = FontWeight.Bold),
                color = c.inkPrimary,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = if (lens == GraphLens.TAGS) "点按节点查看 · 双指缩放 · 拖动画布" else "文件夹 → 笔记 · 点按节点查看 · 双击视觉",
                style = Refract.type.monoSmall,
                color = c.inkSecondary,
            )
        }
        Row(
            Modifier.align(Alignment.BottomEnd).padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassIconButton(Icons.Outlined.Remove, "缩小", onZoomOut, size = 36.dp)
            GlassIconButton(Icons.Outlined.Add, "放大", onZoomIn, size = 36.dp)
            GlassIconButton(Icons.Outlined.CenterFocusStrong, "复位视图", onReset, size = 36.dp)
        }
    }
}

private class NodeLabelCache(
    val text: TextLayoutResult,
    val acronym: TextLayoutResult?,
)

@Composable
private fun GraphCanvas(
    graph: GraphData,
    lens: GraphLens,
    selectedNodeId: String?,
    scale: Float,
    offset: Offset,
    onTransform: (Float, Offset) -> Unit,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Refract.colors
    val motion = Refract.motionEnabled
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val nodesById = remember(graph) { graph.nodes.associateBy { it.id } }
    val neighbors = remember(graph, selectedNodeId) {
        if (selectedNodeId == null) emptySet() else buildSet {
            add(selectedNodeId)
            graph.edges.forEach { edge ->
                if (edge.from == selectedNodeId) add(edge.to)
                if (edge.to == selectedNodeId) add(edge.from)
            }
        }
    }
    val currentScale by rememberUpdatedState(scale)
    val currentOffset by rememberUpdatedState(offset)
    val transformCallback by rememberUpdatedState(onTransform)
    val selectCallback by rememberUpdatedState(onSelect)

    // Pre-measure text layouts once per graph/palette so draw frames never measure text.
    val labelCache = remember(graph, c, textMeasurer) {
        val noteStyle = TextStyle(
            fontFamily = LabCondensed,
            fontWeight = FontWeight.Medium,
            fontSize = 10.sp,
            lineHeight = 13.sp,
            color = c.inkSecondary,
        )
        val tagStyle = TextStyle(
            fontFamily = LabCondensed,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            color = c.inkPrimary,
        )
        val folderStyle = TextStyle(
            fontFamily = LabCondensed,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            lineHeight = 15.sp,
            color = c.inkPrimary,
        )
        val acronymDarkStyle = TextStyle(
            fontFamily = LabCondensed,
            fontWeight = FontWeight.Black,
            fontSize = 16.sp,
            lineHeight = 18.sp,
            color = GraphPaper,
        )
        val acronymLightStyle = acronymDarkStyle.copy(color = GraphInk)
        graph.nodes.associate { node ->
            val label = truncateLabel(node.label.ifBlank { "未命名笔记" }, if (node.kind == GraphNodeKind.NOTE) 12 else 15)
            val style = when (node.kind) {
                GraphNodeKind.NOTE -> noteStyle
                GraphNodeKind.TAG -> tagStyle
                GraphNodeKind.FOLDER -> folderStyle
            }
            val layout = textMeasurer.measure(
                text = AnnotatedString(label),
                style = style,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                constraints = Constraints(maxWidth = with(density) { (if (node.kind == GraphNodeKind.NOTE) 112.dp else 156.dp).roundToPx() }),
            )
            val acronym = if (node.kind == GraphNodeKind.TAG) {
                textMeasurer.measure(
                    text = AnnotatedString(node.label.take(2)),
                    style = acronymDarkStyle,
                    maxLines = 1,
                    constraints = Constraints(maxWidth = with(density) { 56.dp.roundToPx() }),
                )
            } else null
            node.id to NodeLabelCache(layout, acronym)
        }
    }
    val badgeCodeLayout = remember(lens, textMeasurer) {
        textMeasurer.measure(
            text = AnnotatedString(if (lens == GraphLens.TAGS) "CMPT" else "STRU"),
            style = TextStyle(fontFamily = LabCondensed, fontWeight = FontWeight.Black, fontSize = 20.sp, color = GraphPaper),
            maxLines = 1,
        )
    }
    val badgeSubLayout = remember(lens, textMeasurer) {
        textMeasurer.measure(
            text = AnnotatedString(if (lens == GraphLens.TAGS) "CTRL/TAG" else "CTRL/DIR"),
            style = TextStyle(fontFamily = LabCondensed, fontWeight = FontWeight.Bold, fontSize = 8.sp, color = GraphPaper.copy(alpha = 0.75f)),
            maxLines = 1,
        )
    }

    // Signature motion: staggered node fan-in, then progressive connector draw over 320 ms.
    val nodeCount = graph.nodes.size
    val staggerMs = if (nodeCount <= 1) 0f else minOf(RefractMotion.NodeStaggerMs.toFloat(), 560f / nodeCount)
    val entranceTotalMs = ((nodeCount - 1).coerceAtLeast(0) * staggerMs + 480f).toInt().coerceAtLeast(1)
    val entrance = remember { Animatable(if (motion) 0f else 1f) }
    val connector = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(graph, motion, entranceTotalMs) {
        if (!motion) {
            entrance.snapTo(1f)
            connector.snapTo(1f)
            return@LaunchedEffect
        }
        entrance.snapTo(0f)
        connector.snapTo(0f)
        entrance.animateTo(1f, tween(entranceTotalMs, easing = LinearEasing))
        connector.animateTo(1f, tween(320, easing = RefractMotion.LabPush))
    }

    val amberPulse = if (motion && selectedNodeId != null) {
        val transition = rememberInfiniteTransition(label = "amber-selection-pulse")
        val v by transition.animateFloat(
            initialValue = 0.45f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(780, easing = LinearEasing), RepeatMode.Reverse),
            label = "amber-selection-pulse-alpha",
        )
        v
    } else {
        1f
    }

    BoxWithConstraints(modifier = modifier) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        transformCallback(
                            (currentScale * zoom).coerceIn(0.65f, 3.2f),
                            currentOffset + pan,
                        )
                    }
                }
                .pointerInput(graph) {
                    detectTapGestures { tap ->
                        val sc = currentScale
                        val of = currentOffset
                        var bestId: String? = null
                        var bestDist = Float.MAX_VALUE
                        graph.nodes.forEach { node ->
                            val p = graphPoint(node, size.width.toFloat(), size.height.toFloat(), sc, of)
                            val r = with(density) { node.radiusDp.dp.toPx() } * sc + with(density) { 16.dp.toPx() }
                            val d = hypot(tap.x - p.x, tap.y - p.y)
                            if (d <= r && d < bestDist) {
                                bestDist = d
                                bestId = node.id
                            }
                        }
                        selectCallback(bestId)
                    }
                },
        ) {
            val linePx = 1.dp.toPx()

            // Faint square instrument grid with major rules.
            val gridStep = 36.dp.toPx()
            val minorGrid = c.inkPrimary.copy(alpha = 0.05f)
            val majorGrid = c.inkPrimary.copy(alpha = 0.09f)
            var gx = 0f
            var col = 0
            while (gx <= w) {
                drawLine(if (col % 4 == 0) majorGrid else minorGrid, Offset(gx, 0f), Offset(gx, h), linePx)
                gx += gridStep
                col++
            }
            var gy = 0f
            var row = 0
            while (gy <= h) {
                drawLine(if (row % 4 == 0) majorGrid else minorGrid, Offset(0f, gy), Offset(w, gy), linePx)
                gy += gridStep
                row++
            }

            val hubCenter = mapNormalizedPoint(0.5f, 0.5f, w, h, scale, offset)
            val hubHalf = (33.dp.toPx() * scale.coerceIn(0.75f, 1.35f))

            // Diagonal reference hairlines from hub toward quadrant anchors (trim 0 -> 1).
            val quadAnchors = listOf(
                Offset(0.12f, 0.13f),
                Offset(0.88f, 0.13f),
                Offset(0.12f, 0.87f),
                Offset(0.88f, 0.87f),
            )
            val lineFraction = connector.value
            quadAnchors.forEach { (qx, qy) ->
                val target = mapNormalizedPoint(qx, qy, w, h, scale, offset)
                drawLine(
                    color = c.inkPrimary.copy(alpha = 0.08f),
                    start = hubCenter,
                    end = target,
                    strokeWidth = linePx,
                )
                val trimmed = Offset(
                    hubCenter.x + (target.x - hubCenter.x) * lineFraction,
                    hubCenter.y + (target.y - hubCenter.y) * lineFraction,
                )
                drawLine(
                    color = c.inkPrimary.copy(alpha = 0.24f * lineFraction),
                    start = hubCenter,
                    end = trimmed,
                    strokeWidth = linePx,
                    cap = StrokeCap.Square,
                )
                // Small gray satellite squares along quadrant diagonals.
                if (lineFraction > 0.85f) {
                    val sat = Offset(hubCenter.x + (target.x - hubCenter.x) * 0.62f, hubCenter.y + (target.y - hubCenter.y) * 0.62f)
                    drawRect(
                        color = c.slate.copy(alpha = 0.5f),
                        topLeft = Offset(sat.x - 2.dp.toPx(), sat.y - 2.dp.toPx()),
                        size = Size(4.dp.toPx(), 4.dp.toPx()),
                    )
                }
            }

            // Edges drawn progressively (stroke trim 0 -> 1 after node entrances).
            graph.edges.forEach { edge ->
                val from = nodesById[edge.from] ?: return@forEach
                val to = nodesById[edge.to] ?: return@forEach
                val focused = selectedNodeId != null && (edge.from == selectedNodeId || edge.to == selectedNodeId)
                val start = graphPoint(from, w, h, scale, offset)
                val fullEnd = graphPoint(to, w, h, scale, offset)
                val end = Offset(
                    start.x + (fullEnd.x - start.x) * lineFraction,
                    start.y + (fullEnd.y - start.y) * lineFraction,
                )
                val alpha = when {
                    selectedNodeId == null -> 0.22f
                    focused -> 0.92f
                    else -> 0.05f
                }
                val stroke = (if (focused) 1.7.dp else 1.dp).toPx() * (1f + (edge.weight - 1).coerceAtMost(5) * 0.14f)
                drawLine(
                    color = if (focused) c.amber else c.inkPrimary.copy(alpha = alpha),
                    start = start,
                    end = end,
                    strokeWidth = stroke,
                    cap = StrokeCap.Square,
                )
            }

            // Central black code badge (CMPT-CTRL hub).
            run {
                val side = hubHalf * 2f
                val topLeft = Offset(hubCenter.x - hubHalf, hubCenter.y - hubHalf)
                drawRect(color = GraphInk.copy(alpha = 0.10f), topLeft = Offset(topLeft.x + 5.dp.toPx(), topLeft.y + 5.dp.toPx()), size = Size(side, side))
                drawRect(color = GraphInk, topLeft = topLeft, size = Size(side, side))
                drawRect(
                    color = c.paper.copy(alpha = 0.22f),
                    topLeft = Offset(topLeft.x + 4.dp.toPx(), topLeft.y + 4.dp.toPx()),
                    size = Size(side - 8.dp.toPx(), side - 8.dp.toPx()),
                    style = Stroke(linePx),
                )
                drawRect(
                    color = c.acid,
                    topLeft = Offset(topLeft.x + 7.dp.toPx(), topLeft.y + 7.dp.toPx()),
                    size = Size(5.dp.toPx(), 5.dp.toPx()),
                )
                drawText(
                    textLayoutResult = badgeCodeLayout,
                    topLeft = Offset(hubCenter.x - badgeCodeLayout.size.width / 2f, hubCenter.y - badgeCodeLayout.size.height / 2f - 5.dp.toPx()),
                )
                drawText(
                    textLayoutResult = badgeSubLayout,
                    topLeft = Offset(hubCenter.x - badgeSubLayout.size.width / 2f, hubCenter.y + 11.dp.toPx()),
                )
            }

            // Sparse lime crosshair reticles in viewport corners.
            val reticleInsetX = 26.dp.toPx()
            val reticleInsetY = 56.dp.toPx()
            listOf(
                Offset(reticleInsetX + 28.dp.toPx(), reticleInsetY),
                Offset(w - reticleInsetX, reticleInsetY),
                Offset(reticleInsetX, h - 76.dp.toPx()),
            ).forEach { pt ->
                drawCrosshairMark(pt, armPx = 7.dp.toPx(), color = c.acid.copy(alpha = 0.85f), strokePx = linePx)
            }

            // Nodes: black/white acronym tiles + gray satellite squares, settling upright.
            val nodeFlyPx = 44.dp.toPx()
            graph.nodes.forEachIndexed { index, node ->
                val delayFraction = (index * staggerMs) / entranceTotalMs
                val durationFraction = 480f / entranceTotalMs
                val localT = ((entrance.value - delayFraction) / durationFraction).coerceIn(0f, 1f)
                val p = RefractMotion.LabPush.transform(localT)
                val baseCenter = graphPoint(node, w, h, scale, offset)
                val center = Offset(baseCenter.x, baseCenter.y + (1f - p) * nodeFlyPx)
                val tiltSeed = ((node.id.hashCode() % 7) - 3) * 1.3f
                val angle = (1f - p) * (-8f + tiltSeed)
                val dimmed = neighbors.isNotEmpty() && node.id !in neighbors
                val alpha = (if (dimmed) 0.24f else 1f) * p.coerceIn(0f, 1f)
                val selected = node.id == selectedNodeId
                val side = when (node.kind) {
                    GraphNodeKind.TAG -> (node.radiusDp * 2.05f).dp.toPx() * scale
                    GraphNodeKind.FOLDER -> (node.radiusDp * 1.85f).dp.toPx() * scale
                    GraphNodeKind.NOTE -> (9.dp.toPx() + node.weight.coerceAtMost(4) * 1.1.dp.toPx()) * scale
                }.coerceIn(if (node.kind == GraphNodeKind.NOTE) 6.dp.toPx() else 22.dp.toPx(), 84.dp.toPx())
                val half = side / 2f

                if (selected) {
                    val boxHalf = half + 6.dp.toPx()
                    drawRect(
                        color = c.amber.copy(alpha = 0.14f * amberPulse),
                        topLeft = Offset(center.x - boxHalf - 4.dp.toPx(), center.y - boxHalf - 4.dp.toPx()),
                        size = Size((boxHalf + 4.dp.toPx()) * 2f, (boxHalf + 4.dp.toPx()) * 2f),
                    )
                    drawRect(
                        color = c.amber,
                        topLeft = Offset(center.x - boxHalf, center.y - boxHalf),
                        size = Size(boxHalf * 2f, boxHalf * 2f),
                        style = Stroke(width = 1.8.dp.toPx()),
                    )
                    drawRect(
                        color = c.amber.copy(alpha = amberPulse),
                        topLeft = Offset(center.x + boxHalf - 3.dp.toPx(), center.y - boxHalf - 3.dp.toPx()),
                        size = Size(6.dp.toPx(), 6.dp.toPx()),
                    )
                }

                rotate(angle, pivot = center) {
                    when (node.kind) {
                        GraphNodeKind.TAG -> {
                            val darkTile = index % 2 == 0
                            val bg = if (darkTile) GraphInk.copy(alpha = alpha) else c.glassFillStrong.copy(alpha = alpha)
                            val topLeft = Offset(center.x - half, center.y - half)
                            drawRect(color = GraphInk.copy(alpha = 0.10f * alpha), topLeft = Offset(topLeft.x + 3.dp.toPx(), topLeft.y + 3.dp.toPx()), size = Size(side, side))
                            drawRect(color = bg, topLeft = topLeft, size = Size(side, side))
                            drawRect(
                                color = if (darkTile) GraphInk.copy(alpha = alpha) else c.inkPrimary.copy(alpha = 0.85f * alpha),
                                topLeft = topLeft,
                                size = Size(side, side),
                                style = Stroke(if (darkTile) linePx else 1.2.dp.toPx()),
                            )
                            drawRect(
                                color = (if (darkTile) c.acid else c.amber).copy(alpha = alpha),
                                topLeft = Offset(topLeft.x + 4.dp.toPx(), topLeft.y + 4.dp.toPx()),
                                size = Size(4.dp.toPx(), 4.dp.toPx()),
                            )
                            val acronym = labelCache[node.id]?.acronym
                            if (acronym != null) {
                                drawText(
                                    textLayoutResult = acronym,
                                    color = (if (darkTile) GraphPaper else GraphInk).copy(alpha = alpha),
                                    topLeft = Offset(center.x - acronym.size.width / 2f, center.y - acronym.size.height / 2f + 1.dp.toPx()),
                                )
                            }
                        }
                        GraphNodeKind.FOLDER -> {
                            val isRoot = node.id == "root"
                            val topLeft = Offset(center.x - half, center.y - half)
                            drawRect(color = if (isRoot) GraphInk.copy(alpha = alpha) else c.glassFillStrong.copy(alpha = alpha), topLeft = topLeft, size = Size(side, side))
                            drawRect(
                                color = c.inkPrimary.copy(alpha = 0.85f * alpha),
                                topLeft = topLeft,
                                size = Size(side, side),
                                style = Stroke(1.2.dp.toPx()),
                            )
                            if (isRoot) {
                                drawRect(
                                    color = c.acid.copy(alpha = alpha),
                                    topLeft = Offset(center.x - 4.dp.toPx(), center.y - 4.dp.toPx()),
                                    size = Size(8.dp.toPx(), 8.dp.toPx()),
                                )
                            } else {
                                drawRect(
                                    color = GraphInk.copy(alpha = 0.85f * alpha),
                                    topLeft = Offset(center.x - half * 0.42f, center.y - half * 0.42f),
                                    size = Size(half * 0.84f, half * 0.84f),
                                )
                            }
                        }
                        GraphNodeKind.NOTE -> {
                            val topLeft = Offset(center.x - half, center.y - half)
                            val fill = if (selected || node.id in neighbors) GraphInk else c.slate
                            drawRect(color = fill.copy(alpha = alpha), topLeft = topLeft, size = Size(side, side))
                            if (selected || node.id in neighbors) {
                                drawRect(
                                    color = c.acid.copy(alpha = alpha),
                                    topLeft = Offset(center.x - 2.dp.toPx(), center.y - 2.dp.toPx()),
                                    size = Size(4.dp.toPx(), 4.dp.toPx()),
                                )
                            }
                        }
                    }

                    val shouldLabel = node.kind != GraphNodeKind.NOTE || selected || node.id in neighbors || graph.nodes.size <= 26 || scale > 1.35f
                    val cache = labelCache[node.id]
                    if (shouldLabel && cache != null) {
                        val layout = cache.text
                        val maxX = (w - layout.size.width - 12.dp.toPx()).coerceAtLeast(4.dp.toPx())
                        val lx = (center.x - layout.size.width / 2f).coerceIn(4.dp.toPx(), maxX)
                        val ly = (center.y + half + 4.dp.toPx()).coerceAtMost((h - layout.size.height - 66.dp.toPx()).coerceAtLeast(48.dp.toPx()))
                        if (node.kind != GraphNodeKind.NOTE || selected) {
                            // Square nameplate backing for legibility over hairlines.
                            val padH = 5.dp.toPx()
                            val padV = 2.dp.toPx()
                            val plateColor = if (selected) GraphInk.copy(alpha = alpha) else c.glassFillStrong.copy(alpha = 0.90f * alpha)
                            drawRect(
                                color = plateColor,
                                topLeft = Offset(lx - padH, ly - padV),
                                size = Size(layout.size.width + padH * 2f, layout.size.height + padV * 2f),
                            )
                            drawRect(
                                color = if (selected) c.amber.copy(alpha = alpha) else c.glassStroke.copy(alpha = alpha),
                                topLeft = Offset(lx - padH, ly - padV),
                                size = Size(layout.size.width + padH * 2f, layout.size.height + padV * 2f),
                                style = Stroke(linePx),
                            )
                            drawText(
                                textLayoutResult = layout,
                                color = (if (selected) GraphPaper else c.inkPrimary).copy(alpha = alpha),
                                topLeft = Offset(lx, ly),
                            )
                        } else {
                            drawText(
                                textLayoutResult = layout,
                                color = c.inkSecondary.copy(alpha = alpha),
                                topLeft = Offset(lx, ly),
                            )
                        }
                    }
                }
            }
        }

        // Accessible node semantics overlay: non-blocking to touch gestures, exposes labels & actions.
        graph.nodes.forEach { node ->
            val center = graphPoint(node, w, h, scale, offset)
            val nodeLabel = node.label.ifBlank { "未命名笔记" }
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .size(36.dp)
                    .graphicsLayer {
                        translationX = center.x - size.width / 2f
                        translationY = center.y - size.height / 2f
                    }
                    .semantics {
                        text = AnnotatedString(nodeLabel)
                        contentDescription = nodeLabel
                        role = Role.Button
                        selected = node.id == selectedNodeId
                        onClick(label = "查看节点") {
                            onSelect(node.id)
                            true
                        }
                    },
            )
        }
    }
}

private fun DrawScope.drawCrosshairMark(center: Offset, armPx: Float, color: Color, strokePx: Float) {
    drawLine(color, Offset(center.x - armPx, center.y), Offset(center.x + armPx, center.y), strokePx)
    drawLine(color, Offset(center.x, center.y - armPx), Offset(center.x, center.y + armPx), strokePx)
    val s = 3.dp.toPx()
    drawRect(color, topLeft = Offset(center.x - s / 2f, center.y - s / 2f), size = Size(s, s))
}

private fun mapNormalizedPoint(nx: Float, ny: Float, width: Float, height: Float, scale: Float, offset: Offset): Offset {
    val bx = width * 0.07f + nx * width * 0.86f
    val by = height * 0.08f + ny * height * 0.84f
    return Offset(
        x = width / 2f + (bx - width / 2f) * scale + offset.x,
        y = height / 2f + (by - height / 2f) * scale + offset.y,
    )
}

private fun graphPoint(node: GraphNode, width: Float, height: Float, scale: Float, offset: Offset): Offset =
    mapNormalizedPoint(node.x, node.y, width, height, scale, offset)

private fun truncateLabel(text: String, max: Int): String =
    if (text.length <= max) text else text.take(max - 1) + "…"

@Composable
private fun RelationList(
    graph: GraphData,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Refract.colors
    val nodesById = remember(graph) { graph.nodes.associateBy { it.id } }
    val shape = RoundedCornerShape(RefractDimens.cardRadius)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.glassFillStrong)
            .border(1.dp, c.glassStroke, shape)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(6.dp).background(c.inkPrimary))
            Spacer(Modifier.width(8.dp))
            Text("RELATION LIST / 关系列表", style = Refract.type.label, color = c.inkPrimary, modifier = Modifier.weight(1f))
            LabCrosshair(size = 16.dp)
        }
        Spacer(Modifier.height(6.dp))
        Text("与图谱等价的可读列表，便于快速浏览与读屏。", style = Refract.type.monoSmall, color = c.inkTertiary)
        Spacer(Modifier.height(8.dp))
        LabSectionRule(label = "EDGES")
        Spacer(Modifier.height(8.dp))
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 540.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            itemsIndexed(graph.edges, key = { index, edge -> "${edge.from}->${edge.to}:$index" }) { index, edge ->
                val from = nodesById[edge.from] ?: return@itemsIndexed
                val to = nodesById[edge.to] ?: return@itemsIndexed
                RelationRow(
                    index = index,
                    fromLabel = from.label,
                    toLabel = to.label,
                    weight = edge.weight,
                    onClick = {
                        val focusId = if (from.kind == GraphNodeKind.NOTE) from.id else to.id
                        onSelect(focusId)
                    },
                )
            }
        }
    }
}

@Composable
private fun RelationRow(
    index: Int,
    fromLabel: String,
    toLabel: String,
    weight: Int,
    onClick: () -> Unit,
) {
    val c = Refract.colors
    val motion = Refract.motionEnabled
    val entrance = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(motion, index) {
        if (!motion) {
            entrance.snapTo(1f)
        } else {
            entrance.snapTo(0f)
            kotlinx.coroutines.delay(index.coerceAtMost(8) * 40L)
            entrance.animateTo(1f, tween(RefractMotion.BaseMs, easing = RefractMotion.LabPush))
        }
    }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed && motion) 0.98f else 1f, label = "rel-row-scale")
    val shape = RoundedCornerShape(RefractDimens.cardRadius)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                val p = entrance.value
                alpha = p.coerceIn(0f, 1f)
                translationX = (1f - p) * 36.dp.toPx()
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(c.glassFill)
            .border(1.dp, c.glassStroke, shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(5.dp).background(c.inkPrimary))
        Spacer(Modifier.width(9.dp))
        Text(
            text = fromLabel,
            style = Refract.type.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = c.inkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text("  →  ", style = Refract.type.monoSmall, color = c.amber)
        Text(
            text = toLabel,
            style = Refract.type.bodySmall,
            color = c.inkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (weight > 1) {
            Spacer(Modifier.width(8.dp))
            TagChip(label = "×$weight", tone = TagTone.DARK)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NodeDetailPanel(
    node: GraphNode?,
    notes: List<NoteSummary>,
    folders: List<Folder>,
    tags: List<Tag>,
    onOpenNote: (Long, String?) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Refract.colors
    val motion = Refract.motionEnabled
    val tagSlide = remember { Animatable(if (motion && node != null) 0f else 1f) }
    LaunchedEffect(node?.id, motion) {
        if (motion && node != null) {
            tagSlide.snapTo(0f)
            tagSlide.animateTo(1f, RefractMotion.wipe(0f, 1f))
        } else {
            tagSlide.snapTo(1f)
        }
    }
    GlassPanel(
        modifier = modifier,
        strong = true,
        radius = RefractDimens.cardRadius,
        auroraEdge = false,
        contentPadding = PaddingValues(16.dp),
    ) {
        if (node == null) {
            Column(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("NODE INSPECTOR / 节点详情", style = Refract.type.label, color = c.inkSecondary, modifier = Modifier.weight(1f))
                    LabCrosshair(size = 18.dp)
                }
                Spacer(Modifier.height(10.dp))
                LabSectionRule(label = "INSPECTOR IDLE")
                Spacer(Modifier.height(18.dp))
                Box(
                    Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(RefractDimens.cardRadius))
                        .background(c.glassFill)
                        .border(1.dp, c.glassStroke, RoundedCornerShape(RefractDimens.cardRadius)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.AccountTree, contentDescription = null, tint = c.inkPrimary, modifier = Modifier.size(26.dp))
                }
                Spacer(Modifier.height(12.dp))
                Text("点按任意节点", style = Refract.type.title, color = c.inkPrimary)
                Spacer(Modifier.height(6.dp))
                Text(
                    "标签节点显示相关笔记；笔记节点显示摘要与所属文件夹；文件夹节点可以继续下钻到其中的笔记。",
                    style = Refract.type.bodySmall,
                    color = c.inkSecondary,
                )
            }
        } else {
            val paths = remember(folders) { folders.pathsById() }
            val folderIds = remember(folders, node) {
                if (node.kind == GraphNodeKind.FOLDER && node.refId > 0) folders.descendantIds(node.refId) else emptySet()
            }
            val related: List<NoteSummary> = when (node.kind) {
                GraphNodeKind.TAG -> notes.filter { note -> note.tags.any { it.id == node.refId } }
                GraphNodeKind.FOLDER -> when (node.refId) {
                    -1L -> notes
                    0L -> notes.filter { it.folderId == null }
                    else -> notes.filter { it.folderId != null && it.folderId in folderIds }
                }
                GraphNodeKind.NOTE -> listOfNotNull(notes.firstOrNull { it.id == node.noteId })
            }.sortedByDescending { it.updatedAt }

            Column(Modifier.fillMaxSize()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = when (node.kind) {
                            GraphNodeKind.NOTE -> "NOTE / 笔记"
                            GraphNodeKind.TAG -> "TAG / 标签"
                            GraphNodeKind.FOLDER -> "FOLDER / 文件夹"
                        },
                        style = Refract.type.label,
                        color = c.inkSecondary,
                        modifier = Modifier.weight(1f),
                    )
                    ClosePill(onClick = onClose, contentDescription = "关闭节点详情")
                }
                Spacer(Modifier.height(10.dp))
                // Nameplate black tag horizontal slide-in (240 ms).
                Row(
                    modifier = Modifier
                        .graphicsLayer {
                            val p = tagSlide.value
                            alpha = p.coerceIn(0f, 1f)
                            translationX = (1f - p) * (-28.dp.toPx())
                        }
                        .clip(RoundedCornerShape(RefractDimens.cardRadius))
                        .background(GraphInk)
                        .padding(horizontal = 11.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    LabInfinityLogo(Modifier.size(width = 22.dp, height = 12.dp), color = GraphPaper)
                    Text(
                        text = "${related.size} 条笔记",
                        style = Refract.type.monoSmall.copy(color = GraphPaper),
                    )
                    Box(Modifier.size(4.dp).background(c.acid))
                }
                Spacer(Modifier.height(12.dp))
                when (node.kind) {
                    GraphNodeKind.NOTE -> {
                        val note = related.firstOrNull()
                        Text(
                            text = note?.title ?: node.label,
                            style = Refract.type.display.copy(fontSize = 24.sp, lineHeight = 30.sp),
                            color = c.inkPrimary,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(8.dp))
                        if (note != null) {
                            Text(note.excerpt.ifBlank { "这条笔记还没有正文。" }, style = Refract.type.bodySmall, color = c.inkSecondary, maxLines = 4)
                            Spacer(Modifier.height(10.dp))
                            if (note.tags.isNotEmpty()) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    note.tags.take(6).forEach { tag -> TagChip(label = tag.name, tone = TagTone.NEUTRAL, leadingText = "#") }
                                }
                                Spacer(Modifier.height(10.dp))
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TagChip(label = note.folderId?.let { paths[it] } ?: "未分类", tone = TagTone.NEUTRAL)
                                if (note.hasBlockKind(com.refract.study.core.model.BlockKinds.IMAGE)) TagChip(label = "图片", tone = TagTone.DARK)
                                if (note.hasBlockKind(com.refract.study.core.model.BlockKinds.AUDIO)) TagChip(label = "音频", tone = TagTone.DARK)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(formatNodeDate(note.updatedAt), style = Refract.type.monoSmall, color = c.inkTertiary)
                            Spacer(Modifier.height(14.dp))
                            LimeAction(text = "打开笔记", compact = true, onClick = { onOpenNote(note.id, null) })
                        } else {
                            Text("这条笔记可能已被删除。", style = Refract.type.bodySmall, color = c.inkSecondary)
                        }
                    }
                    GraphNodeKind.TAG, GraphNodeKind.FOLDER -> {
                        val heading = when (node.kind) {
                            GraphNodeKind.TAG -> "#" + (tags.firstOrNull { it.id == node.refId }?.name ?: node.label)
                            else -> when (node.refId) {
                                -1L -> "全部笔记"
                                0L -> "未分类"
                                else -> paths[node.refId] ?: node.label
                            }
                        }
                        Text(
                            text = heading,
                            style = Refract.type.display.copy(fontSize = if (node.kind == GraphNodeKind.TAG) 30.sp else 24.sp, lineHeight = 36.sp),
                            color = c.inkPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text("${related.size} 条笔记", style = Refract.type.mono, color = c.inkSecondary)
                        Spacer(Modifier.height(10.dp))
                        LabSectionRule(label = "LINKED FILES")
                        Spacer(Modifier.height(8.dp))
                        Column(
                            Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            related.take(10).forEachIndexed { rowIndex, relatedNote ->
                                RelatedNoteRow(
                                    index = rowIndex,
                                    title = relatedNote.title,
                                    onClick = { onOpenNote(relatedNote.id, null) },
                                )
                            }
                            if (related.size > 10) {
                                Text("还有 ${related.size - 10} 条，进入对应视图查看全部。", style = Refract.type.monoSmall, color = c.inkTertiary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RelatedNoteRow(index: Int, title: String, onClick: () -> Unit) {
    val c = Refract.colors
    val shape = RoundedCornerShape(RefractDimens.cardRadius)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.glassFill)
            .border(1.dp, c.glassStroke, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = (index + 1).toString().padStart(2, '0'),
            style = Refract.type.monoSmall,
            color = c.inkTertiary,
        )
        Spacer(Modifier.width(8.dp))
        Box(Modifier.size(4.dp).background(c.amber))
        Spacer(Modifier.width(8.dp))
        Text(
            text = title.ifBlank { "未命名笔记" },
            style = Refract.type.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = c.inkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text("→", style = Refract.type.monoSmall, color = c.inkSecondary)
    }
}

private fun formatNodeDate(timestamp: Long): String =
    SimpleDateFormat("yyyy.MM.dd HH:mm", Locale.getDefault()).format(Date(timestamp))
