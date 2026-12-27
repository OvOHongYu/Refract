package com.refract.study.feature.pomodoro

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.refract.study.core.model.BuiltInScenes
import com.refract.study.core.model.ClockStyle
import com.refract.study.core.model.PomodoroPreset
import com.refract.study.core.model.PomodoroScene
import com.refract.study.core.model.SceneConfig
import com.refract.study.core.model.SceneKind
import com.refract.study.core.model.SceneMotion
import com.refract.study.core.model.VerticalAnchor
import com.refract.study.designsystem.component.LimeAction
import com.refract.study.designsystem.component.PrismSpinner
import com.refract.study.designsystem.theme.LabCondensed
import com.refract.study.designsystem.theme.Refract
import java.io.File
import java.util.Locale

private const val DELETE_RED = 0xFFC7472B
private val LabBlack = Color(0xFF0B0C0A)
private val LabWhite = Color(0xFFF5F4F0)
private val LabFogA = Color(0xFFEDECE7)
private val LabFogB = Color(0xFFD7D4CD)

private fun darkDialogProperties() = DialogProperties(
    usePlatformDefaultWidth = false,
    decorFitsSystemWindows = false,
)

@Composable
private fun ModuleCodeSquare(code: String, highlighted: Boolean, modifier: Modifier = Modifier) {
    val c = Refract.colors
    val shape = RoundedCornerShape(2.dp)
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(shape)
            .background(LabBlack)
            .border(1.dp, if (highlighted) LabWhite.copy(alpha = 0.42f) else LabBlack, shape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            code.take(3),
            fontFamily = LabCondensed,
            fontWeight = FontWeight.Black,
            fontSize = 15.sp,
            letterSpacing = 0.sp,
            color = LabWhite,
            maxLines = 1,
        )
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .padding(3.dp)
                .size(3.dp)
                .background(if (highlighted) c.acid else c.amber),
        )
    }
}

// ---------------------------------------------------------------------------- presets

@Composable
fun PresetsSheet(
    ui: PomodoroUiState,
    onDismiss: () -> Unit,
    onSelect: (PomodoroPreset) -> Unit,
    onCreateNew: () -> Unit,
    onEdit: (PomodoroPreset) -> Unit,
    onDelete: (PomodoroPreset) -> Unit,
) {
    val c = Refract.colors
    val accent = focusAccent(ui.sceneConfig.accentHex)
    Dialog(onDismissRequest = onDismiss, properties = darkDialogProperties()) {
        Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            DarkPanel(
                modifier = Modifier.widthIn(max = 700.dp).fillMaxWidth().heightIn(max = 700.dp),
                contentPadding = PaddingValues(18.dp),
            ) {
                Column(Modifier.fillMaxWidth()) {
                    SheetHeader("TIMER PRESETS / 节奏预设", "选择专注节奏", onDismiss)
                    Spacer(Modifier.height(8.dp))
                    DarkDivider()
                    Spacer(Modifier.height(8.dp))
                    Column(
                        Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        if (ui.notice != null) {
                            NoticeBox(ui.notice, accent = accent)
                        }
                        val activeId = ui.timer.preset.id
                        ui.presets.forEachIndexed { index, preset ->
                            PresetRow(
                                preset = preset,
                                index = index,
                                active = preset.id == activeId,
                                onSelect = { onSelect(preset) },
                                onEdit = { onEdit(preset) },
                                onDelete = { onDelete(preset) },
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    DarkDivider()
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        DarkActionChip(
                            icon = Icons.Outlined.Add,
                            label = "新建 / 复制当前",
                            onClick = onCreateNew,
                            filled = true,
                            accent = accent,
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            "计时进行中请先暂停或重置",
                            style = Refract.type.monoSmall,
                            color = c.inkTertiary,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.End,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PresetRow(
    preset: PomodoroPreset,
    index: Int,
    active: Boolean,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val c = Refract.colors
    val shape = RoundedCornerShape(2.dp)
    val fg = if (active) LabWhite else c.inkPrimary
    val sub = if (active) LabWhite.copy(alpha = 0.74f) else c.inkSecondary
    val mute = if (active) LabWhite.copy(alpha = 0.58f) else c.inkTertiary
    Row(
        Modifier
            .labCardEntrance(index)
            .fillMaxWidth()
            .clip(shape)
            .background(if (active) LabBlack else c.glassFillStrong)
            .border(1.dp, if (active) LabBlack else c.glassStroke, shape)
            .clickable(onClick = onSelect)
            .padding(horizontal = 11.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ModuleCodeSquare(code = preset.focusMinutes.toString(), highlighted = active)
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    preset.name,
                    style = Refract.type.title.copy(fontSize = 16.sp, lineHeight = 22.sp),
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(4.dp).background(if (active) c.acid else c.inkTertiary))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        when {
                            active -> "使用中"
                            preset.builtIn -> "内置"
                            else -> "自定义"
                        },
                        style = Refract.type.monoSmall,
                        color = if (active) c.acid else c.inkSecondary,
                    )
                }
            }
            Spacer(Modifier.height(3.dp))
            Text(
                "${preset.focusMinutes} 专注 · ${preset.shortBreakMinutes} 短休 · ${preset.longBreakMinutes} 长休 · ${preset.roundsBeforeLongBreak} 轮",
                style = Refract.type.bodySmall.copy(fontSize = 12.sp),
                color = sub,
            )
            if (preset.autoStartBreaks || preset.autoStartFocus) {
                Spacer(Modifier.height(2.dp))
                Text(
                    listOfNotNull(
                        "自动开始休息".takeIf { preset.autoStartBreaks },
                        "自动开始下一轮".takeIf { preset.autoStartFocus },
                    ).joinToString(" · "),
                    style = Refract.type.monoSmall,
                    color = mute,
                )
            }
        }
        Spacer(Modifier.width(6.dp))
        DarkRoundIconButton(Icons.Outlined.Edit, "编辑或复制节奏", onEdit, size = 32.dp)
        if (!preset.builtIn) {
            Spacer(Modifier.width(5.dp))
            DarkRoundIconButton(Icons.Outlined.DeleteOutline, "删除节奏", onDelete, size = 32.dp, tint = Color(DELETE_RED))
        }
    }
}

@Composable
fun PresetEditorDialog(
    draft: PresetDraft,
    onDismiss: () -> Unit,
    onSave: (PresetDraft) -> Unit,
) {
    val c = Refract.colors
    var current by remember(draft) { mutableStateOf(draft) }
    val accent = c.acid
    Dialog(onDismissRequest = onDismiss, properties = darkDialogProperties()) {
        Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            DarkPanel(
                modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth().heightIn(max = 700.dp),
                contentPadding = PaddingValues(20.dp),
            ) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                    SheetHeader(
                        overline = if (draft.builtIn) "SAVE AS CUSTOM / 另存为自定义" else "EDIT PRESET / 编辑节奏",
                        title = if (draft.builtIn) "把内置节奏变成你的" else "调整你的节奏",
                        onClose = onDismiss,
                    )
                    Spacer(Modifier.height(10.dp))
                    DarkDivider()
                    Spacer(Modifier.height(12.dp))
                    DarkTextField(
                        value = current.name,
                        onValueChange = { current = current.copy(name = it.take(20)) },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "节奏名称（最多 20 字）",
                        accent = accent,
                    )
                    Spacer(Modifier.height(8.dp))
                    SectionLabel("时长")
                    NumberStepper("专注时长", "一次完整专注的分钟数", current.focusMinutes, 1..180, accent = accent) {
                        current = current.copy(focusMinutes = it)
                    }
                    NumberStepper("短休", "两组专注之间的短暂休息", current.shortBreakMinutes, 1..60, accent = accent) {
                        current = current.copy(shortBreakMinutes = it)
                    }
                    NumberStepper("长休", "完成一组后的恢复时间", current.longBreakMinutes, 1..90, accent = accent) {
                        current = current.copy(longBreakMinutes = it)
                    }
                    NumberStepper("每组长休前的专注轮数", "例如 4 表示第 4 轮结束后进入长休", current.rounds, 1..8, accent = accent, unit = "轮") {
                        current = current.copy(rounds = it)
                    }
                    Spacer(Modifier.height(8.dp))
                    SectionLabel("自动衔接与提醒")
                    SwitchRow(
                        title = "自动开始休息",
                        subtitle = "专注结束后直接开始休息计时",
                        checked = current.autoStartBreaks,
                        onChange = { current = current.copy(autoStartBreaks = it) },
                        accent = accent,
                    )
                    SwitchRow(
                        title = "自动开始下一轮",
                        subtitle = "休息结束后直接开始下一轮专注",
                        checked = current.autoStartFocus,
                        onChange = { current = current.copy(autoStartFocus = it) },
                        accent = accent,
                    )
                    SwitchRow(
                        title = "完成提示音",
                        subtitle = "阶段结束时播放提示音",
                        checked = current.chime,
                        onChange = { current = current.copy(chime = it) },
                        accent = accent,
                    )
                    SwitchRow(
                        title = "完成振动",
                        subtitle = "阶段结束时短振一次（设备支持时）",
                        checked = current.vibration,
                        onChange = { current = current.copy(vibration = it) },
                        accent = accent,
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                        DarkActionChip(icon = Icons.Outlined.Close, label = "取消", onClick = onDismiss)
                        Spacer(Modifier.width(8.dp))
                        LimeAction(
                            text = if (draft.builtIn) "另存为自定义" else "保存并选用",
                            icon = Icons.Outlined.Check,
                            enabled = current.name.trim().isNotEmpty(),
                            onClick = { onSave(current) },
                            compact = true,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NumberStepper(
    title: String,
    subtitle: String,
    value: Int,
    range: IntRange,
    accent: Color,
    unit: String = "分钟",
    onChange: (Int) -> Unit,
) {
    val c = Refract.colors
    val readoutShape = RoundedCornerShape(2.dp)
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = Refract.type.bodySmall.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium), color = c.inkPrimary)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = Refract.type.monoSmall, color = c.inkTertiary, maxLines = 2)
        }
        Spacer(Modifier.width(8.dp))
        DarkRoundIconButton(Icons.Outlined.Remove, "减少$title", { onChange((value - 1).coerceAtLeast(range.first)) }, enabled = value > range.first, size = 32.dp)
        Box(
            Modifier
                .padding(horizontal = 6.dp)
                .width(76.dp)
                .clip(readoutShape)
                .background(c.paper.copy(alpha = 0.7f))
                .border(1.dp, c.glassStroke, readoutShape)
                .padding(vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "$value $unit",
                style = Refract.type.mono.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                color = c.inkPrimary,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
        DarkRoundIconButton(Icons.Outlined.Add, "增加$title", { onChange((value + 1).coerceAtMost(range.last)) }, enabled = value < range.last, size = 32.dp)
    }
}

// ---------------------------------------------------------------------------- scenes

@Composable
fun ScenesSheet(
    ui: PomodoroUiState,
    onDismiss: () -> Unit,
    onSelectScene: (PomodoroScene) -> Unit,
    onDeleteScene: (PomodoroScene) -> Unit,
    onImportVideo: () -> Unit,
    onImportLive2D: () -> Unit,
    onImportSpine: () -> Unit,
) {
    val c = Refract.colors
    val accent = focusAccent(ui.sceneConfig.accentHex)
    var pendingDelete by remember { mutableStateOf<PomodoroScene?>(null) }

    Dialog(onDismissRequest = onDismiss, properties = darkDialogProperties()) {
        Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            DarkPanel(
                modifier = Modifier.widthIn(max = 800.dp).fillMaxWidth().heightIn(max = 700.dp),
                contentPadding = PaddingValues(16.dp),
            ) {
                Column(Modifier.fillMaxWidth()) {
                    SheetHeader("SCENE LIBRARY / 场景库", "背景与氛围", onDismiss)
                    Spacer(Modifier.height(8.dp))
                    DarkDivider()
                    Spacer(Modifier.height(8.dp))
                    Column(
                        Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            if (ui.importing) {
                                PrismSpinner(size = 16.dp, lineColor = c.inkPrimary, nodeColor = c.amber)
                                Spacer(Modifier.width(8.dp))
                                Text("正在导入并校验场景资源…", style = Refract.type.monoSmall, color = c.inkSecondary)
                            } else {
                                Box(Modifier.size(5.dp).background(c.acid))
                                Spacer(Modifier.width(7.dp))
                                Text("${ui.scenes.size} 个场景 · 点按即切换，更改即时生效", style = Refract.type.monoSmall, color = c.inkSecondary)
                            }
                        }
                        if (ui.notice != null) {
                            NoticeBox(ui.notice, accent = accent)
                        }
                        ui.scenes.forEachIndexed { index, scene ->
                            SceneRow(
                                scene = scene,
                                index = index,
                                selected = scene.id == ui.selectedSceneId,
                                onSelect = { onSelectScene(scene) },
                                onDelete = { pendingDelete = scene },
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    DarkDivider()
                    Spacer(Modifier.height(2.dp))
                    SectionLabel("导入本地场景")
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        DarkActionChip(Icons.Outlined.Movie, "导入视频", onImportVideo, enabled = !ui.importing, accent = accent)
                        DarkActionChip(Icons.Outlined.Face, "导入 Live2D", onImportLive2D, enabled = !ui.importing, accent = accent)
                        DarkActionChip(Icons.Outlined.AutoAwesome, "导入 Spine", onImportSpine, enabled = !ui.importing, accent = accent)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "视频建议使用 H.264 / VP9 的 MP4 或 WebM；Live2D 仅支持 Cubism 3/4 的完整模型文件夹（.model3.json + .moc3 + 贴图）；Spine 仅支持 4.2（.json / .skel + .atlas + 贴图）。导入的资源只保存在本机，不会离开设备。",
                        style = Refract.type.monoSmall,
                        color = c.inkTertiary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }

    val deleting = pendingDelete
    if (deleting != null) {
        Dialog(onDismissRequest = { pendingDelete = null }, properties = darkDialogProperties()) {
            Box(Modifier.fillMaxSize().padding(22.dp), contentAlignment = Alignment.Center) {
                DarkPanel(modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth(), contentPadding = PaddingValues(22.dp)) {
                    Column(Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(6.dp).background(c.amber))
                            Spacer(Modifier.width(8.dp))
                            Text("MODULE REMOVE / SCENE", style = Refract.type.label, color = c.inkSecondary)
                        }
                        Spacer(Modifier.height(10.dp))
                        Text("删除场景「${deleting.name}」？", style = Refract.type.heading.copy(fontSize = 22.sp), color = c.inkPrimary)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "只会移除折光里的场景副本与本地文件，不影响你原始导入的文件夹。",
                            style = Refract.type.bodySmall,
                            color = c.inkSecondary,
                        )
                        Spacer(Modifier.height(18.dp))
                        DarkDivider()
                        Spacer(Modifier.height(12.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                            DarkActionChip(Icons.Outlined.Remove, "取消", { pendingDelete = null })
                            Spacer(Modifier.width(8.dp))
                            DarkActionChip(
                                icon = Icons.Outlined.DeleteOutline,
                                label = "删除场景",
                                onClick = {
                                    pendingDelete = null
                                    onDeleteScene(deleting)
                                },
                                filled = true,
                                accent = Color(DELETE_RED),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SceneRow(
    scene: PomodoroScene,
    index: Int,
    selected: Boolean,
    onSelect: () -> Unit,
    onDelete: () -> Unit,
) {
    val c = Refract.colors
    val shape = RoundedCornerShape(2.dp)
    val canDelete = !scene.builtIn && scene.kind != SceneKind.BUILTIN
    val fg = if (selected) LabWhite else c.inkPrimary
    val sub = if (selected) LabWhite.copy(alpha = 0.72f) else c.inkSecondary
    Row(
        Modifier
            .labCardEntrance(index)
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) LabBlack else c.glassFillStrong)
            .border(1.dp, if (selected) LabBlack else c.glassStroke, shape)
            .clickable(onClick = onSelect)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SceneThumbnail(
            scene = scene,
            modifier = Modifier.width(96.dp).height(58.dp).clip(RoundedCornerShape(2.dp)),
        )
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    scene.name,
                    style = Refract.type.title.copy(fontSize = 16.sp, lineHeight = 21.sp),
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (selected) {
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.size(4.dp).background(c.acid))
                    Spacer(Modifier.width(4.dp))
                    Text("使用中", style = Refract.type.monoSmall.copy(fontWeight = FontWeight.Bold), color = c.acid)
                }
            }
            Spacer(Modifier.height(3.dp))
            Text(
                "${sceneKindLabel(scene.kind)} · ${sceneDescription(scene)}",
                style = Refract.type.monoSmall,
                color = sub,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (canDelete) {
            Spacer(Modifier.width(6.dp))
            DarkRoundIconButton(Icons.Outlined.DeleteOutline, "删除场景", onDelete, size = 32.dp, tint = Color(DELETE_RED))
        }
    }
}

private fun sceneCode(scene: PomodoroScene): String = when (scene.kind) {
    SceneKind.BUILTIN -> when (scene.id) {
        BuiltInScenes.GLASS -> "STR"
        BuiltInScenes.PRISM -> "PAR"
        BuiltInScenes.PAPER -> "ORB"
        BuiltInScenes.OBSIDIAN -> "DEF"
        else -> "LAB"
    }
    SceneKind.VIDEO -> "VID"
    SceneKind.LIVE2D -> "L2D"
    SceneKind.SPINE -> "SPN"
}

@Composable
private fun SceneThumbnail(scene: PomodoroScene, modifier: Modifier = Modifier) {
    val c = Refract.colors
    val thumb = scene.thumbnailPath?.let { File(it) }
    Box(modifier = modifier.border(1.dp, c.glassStroke, RoundedCornerShape(2.dp)), contentAlignment = Alignment.Center) {
        if (thumb != null && thumb.exists()) {
            AsyncImage(
                model = thumb,
                contentDescription = scene.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            val isDark = scene.id == BuiltInScenes.OBSIDIAN
            Canvas(Modifier.fillMaxSize().background(if (isDark) LabBlack else LabFogA)) {
                val w = size.width
                val h = size.height
                val ink = if (isDark) LabWhite else LabBlack
                drawRect(
                    Brush.verticalGradient(if (isDark) listOf(LabBlack, Color(0xFF1B1C19)) else listOf(LabFogA, LabFogB)),
                )
                when (scene.id) {
                    BuiltInScenes.GLASS -> {
                        val cx = w * 0.5f
                        val cy = h * 0.52f
                        val r = h * 0.13f
                        drawLine(ink.copy(alpha = 0.4f), Offset(cx - w * 0.2f, cy - h * 0.18f), Offset(cx + w * 0.2f, cy + h * 0.18f), strokeWidth = 2.dp.toPx())
                        drawLine(ink.copy(alpha = 0.4f), Offset(cx - w * 0.2f, cy + h * 0.18f), Offset(cx + w * 0.2f, cy - h * 0.18f), strokeWidth = 2.dp.toPx())
                        listOf(Offset(cx - w * 0.2f, cy - h * 0.18f), Offset(cx + w * 0.2f, cy - h * 0.18f), Offset(cx, cy), Offset(cx - w * 0.2f, cy + h * 0.18f), Offset(cx + w * 0.2f, cy + h * 0.18f)).forEach { p ->
                            drawCircle(LabWhite, radius = r, center = p)
                            drawCircle(ink.copy(alpha = 0.4f), radius = r, center = p, style = Stroke(width = 1.dp.toPx()))
                        }
                    }
                    BuiltInScenes.PRISM -> {
                        for (i in 0 until 7) {
                            val bw = w * 0.055f
                            val bx = w * 0.14f + i * w * 0.115f
                            val bh = h * (0.45f + (i % 3) * 0.12f)
                            drawRect(ink.copy(alpha = 0.2f), Offset(bx + bw * 0.35f, h * 0.86f - bh), Size(bw * 0.35f, bh))
                            drawRect(LabWhite, Offset(bx, h * 0.86f - bh), Size(bw, bh))
                        }
                    }
                    BuiltInScenes.PAPER, BuiltInScenes.OBSIDIAN -> {
                        val cx = w * 0.5f
                        val cy = h * 0.5f
                        drawCircle(ink.copy(alpha = 0.3f), radius = h * 0.36f, center = Offset(cx, cy), style = Stroke(width = 1.dp.toPx()))
                        drawArc(ink, startAngle = -90f, sweepAngle = 240f, useCenter = false, topLeft = Offset(cx - h * 0.36f, cy - h * 0.36f), size = Size(h * 0.72f, h * 0.72f), style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Butt))
                        drawCircle(c.amber, radius = h * 0.08f, center = Offset(cx + h * 0.22f, cy - h * 0.22f))
                    }
                    else -> Unit
                }
                if (scene.kind != SceneKind.BUILTIN) {
                    drawRect(c.amber, Offset(w - 10.dp.toPx(), 6.dp.toPx()), Size(4.dp.toPx(), 4.dp.toPx()))
                }
            }
            if (scene.kind != SceneKind.BUILTIN) {
                Icon(
                    imageVector = if (scene.kind == SceneKind.VIDEO) Icons.Outlined.Movie else Icons.Outlined.Face,
                    contentDescription = null,
                    tint = LabBlack.copy(alpha = 0.72f),
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        Box(
            Modifier
                .align(Alignment.TopStart)
                .padding(4.dp)
                .background(LabBlack, RoundedCornerShape(2.dp))
                .padding(horizontal = 4.dp, vertical = 1.dp),
        ) {
            Text(
                sceneCode(scene),
                fontFamily = LabCondensed,
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp,
                color = LabWhite,
                maxLines = 1,
            )
        }
    }
}

private fun sceneKindLabel(kind: SceneKind): String = when (kind) {
    SceneKind.BUILTIN -> "BUILT-IN"
    SceneKind.VIDEO -> "VIDEO"
    SceneKind.LIVE2D -> "LIVE2D"
    SceneKind.SPINE -> "SPINE"
}

private fun sceneDescription(scene: PomodoroScene): String = when (scene.kind) {
    SceneKind.BUILTIN -> when (scene.id) {
        BuiltInScenes.GLASS -> "乳白玻璃分子与金属连杆"
        BuiltInScenes.PRISM -> "暖雾陶瓷柱阵与档案白板"
        BuiltInScenes.PAPER -> "同心轨道弧与权限信标环"
        BuiltInScenes.OBSIDIAN -> "黑场细线轨道与琥珀方标"
        else -> "动态生成"
    }
    SceneKind.VIDEO -> if (scene.config.videoMuted) "循环视频 · 静音" else "循环视频 · 原声"
    SceneKind.LIVE2D -> "Cubism 3/4 模型"
    SceneKind.SPINE -> "Spine 4.2 骨骼动画"
}

// ---------------------------------------------------------------------------- customize

@Composable
fun CustomizeSheet(
    ui: PomodoroUiState,
    onDismiss: () -> Unit,
    onUpdateConfig: (SceneConfig) -> Unit,
    onUpdateTaskLabel: (String) -> Unit,
    onReset: () -> Unit,
) {
    val c = Refract.colors
    val config = ui.sceneConfig
    val accent = focusAccent(config.accentHex)
    val scene = ui.scenes.firstOrNull { it.id == ui.selectedSceneId }
    val tabs = listOf("画面", "排版", "动效")
    var tab by remember { mutableIntStateOf(0) }

    Dialog(onDismissRequest = onDismiss, properties = darkDialogProperties()) {
        Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            DarkPanel(
                modifier = Modifier.widthIn(max = 800.dp).fillMaxWidth().heightIn(max = 710.dp),
                contentPadding = PaddingValues(20.dp),
            ) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                    SheetHeader("SCENE LAB / 场景自定义", scene?.name ?: "自定义", onDismiss)
                    Spacer(Modifier.height(10.dp))
                    DarkDivider()
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        DarkSegmented(
                            options = tabs,
                            selected = tabs[tab],
                            label = { it },
                            onSelect = { tab = tabs.indexOf(it).coerceAtLeast(0) },
                            accent = accent,
                        )
                        Spacer(Modifier.weight(1f))
                        Box(Modifier.size(4.dp).background(c.acid))
                        Spacer(Modifier.width(6.dp))
                        Text("更改即时生效", style = Refract.type.monoSmall, color = c.inkTertiary)
                    }
                    Spacer(Modifier.height(8.dp))
                    DarkDivider()
                    Spacer(Modifier.height(6.dp))
                    when (tab) {
                        0 -> VisualCustomizeTab(ui, config, accent, scene?.kind, onUpdateConfig)
                        1 -> TypographyCustomizeTab(config, accent, onUpdateConfig, onUpdateTaskLabel)
                        else -> MotionCustomizeTab(config, accent, onUpdateConfig)
                    }
                    Spacer(Modifier.height(10.dp))
                    DarkDivider()
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "画面支持双指缩放 / 拖动；关闭面板后会自动保存。",
                            style = Refract.type.monoSmall,
                            color = c.inkTertiary,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        DarkActionChip(Icons.Outlined.Refresh, "恢复当前场景默认", onReset, accent = accent)
                    }
                }
            }
        }
    }
}

@Composable
private fun VisualCustomizeTab(
    ui: PomodoroUiState,
    config: SceneConfig,
    accent: Color,
    sceneKind: SceneKind?,
    onUpdate: (SceneConfig) -> Unit,
) {
    val c = Refract.colors
    val scene = ui.scenes.firstOrNull { it.id == ui.selectedSceneId }
    if (sceneKind == SceneKind.VIDEO) {
        SwitchRow("铺满屏幕", "关闭时完整显示视频，可能在两侧留出空白", config.fitCover, { onUpdate(config.copy(fitCover = it)) }, accent = accent)
    }
    FocusSlider("缩放", config.scale, 0.5f..2.0f, { onUpdate(config.copy(scale = it)) }, String.format(Locale.US, "%.2fx", config.scale), accent = accent)
    FocusSlider("水平位置", config.offsetX, -0.5f..0.5f, { onUpdate(config.copy(offsetX = it)) }, String.format(Locale.US, "%+.2f", config.offsetX), accent = accent)
    FocusSlider("垂直位置", config.offsetY, -0.5f..0.5f, { onUpdate(config.copy(offsetY = it)) }, String.format(Locale.US, "%+.2f", config.offsetY), accent = accent)
    SectionLabel("氛围与遮罩")
    FocusSlider("暗化遮罩", config.scrim, 0f..0.7f, { onUpdate(config.copy(scrim = it)) }, "${(config.scrim * 100).toInt()}%", accent = accent)
    FocusSlider("暗角", config.vignette, 0f..0.6f, { onUpdate(config.copy(vignette = it)) }, "${(config.vignette * 100).toInt()}%", accent = accent)
    FocusSlider("颗粒", config.grain, 0f..0.1f, { onUpdate(config.copy(grain = it)) }, String.format(Locale.US, "%.2f", config.grain), accent = accent)
    FocusSlider("背景模糊", config.blurDp, 0f..12f, { onUpdate(config.copy(blurDp = it)) }, String.format(Locale.US, "%.0f dp", config.blurDp), accent = accent)
    SectionLabel("强调色")
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        ACCENT_OPTIONS.forEach { option ->
            val optionColor = Color(option.second)
            val selected = config.accentHex == option.second
            val markColor = if (optionColor.luminance() < 0.35f) LabWhite else LabBlack
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(2.dp))
                    .clickable { onUpdate(config.copy(accentHex = option.second)) }
                    .padding(horizontal = 3.dp, vertical = 4.dp),
            ) {
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(optionColor)
                        .border(if (selected) 2.dp else 1.dp, if (selected) c.inkPrimary else c.glassStroke, RoundedCornerShape(2.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (selected) Box(Modifier.size(6.dp).background(markColor))
                }
                Spacer(Modifier.height(4.dp))
                Text(option.first, style = Refract.type.monoSmall, color = if (selected) c.inkPrimary else c.inkTertiary)
            }
        }
    }
    if (sceneKind == SceneKind.VIDEO) {
        Spacer(Modifier.height(4.dp))
        SectionLabel("视频")
        SwitchRow("静音原声", "关闭后循环播放视频自带的声音", config.videoMuted, { onUpdate(config.copy(videoMuted = it)) }, accent = accent)
        FocusSlider("播放速度", config.playbackSpeed, 0.5f..1.5f, { onUpdate(config.copy(playbackSpeed = it)) }, String.format(Locale.US, "%.2fx", config.playbackSpeed), accent = accent)
    }
    if (scene?.kind == SceneKind.LIVE2D || scene?.kind == SceneKind.SPINE) {
        Spacer(Modifier.height(4.dp))
        Text(
            "Live2D / Spine 以完整画面显示，缩放与位移同样生效；模型自身的动作在加载后自动循环。",
            style = Refract.type.monoSmall,
            color = c.inkTertiary,
        )
    }
}

private val ACCENT_OPTIONS = listOf(
    "信号酸绿" to 0xFFC0E332,
    "琥珀方标" to 0xFFE47E19,
    "墨黑细线" to 0xFF0B0C0A,
    "暖石灰" to 0xFF7E8583,
)

@Composable
private fun TypographyCustomizeTab(
    config: SceneConfig,
    accent: Color,
    onUpdate: (SceneConfig) -> Unit,
    onUpdateTaskLabel: (String) -> Unit,
) {
    SectionLabel("时钟样式")
    DarkSegmented(
        options = ClockStyle.values().toList(),
        selected = config.clockStyle,
        label = { it.label },
        onSelect = { onUpdate(config.copy(clockStyle = it)) },
        accent = accent,
    )
    Spacer(Modifier.height(6.dp))
    SwitchRow("模块标题牌", "「专注 / 短休 / 长休」使用黑底白字模块牌", config.serifTitle, { onUpdate(config.copy(serifTitle = it)) }, accent = accent)
    SwitchRow("显示日期", "在时钟下方显示今天的日期", config.showDate, { onUpdate(config.copy(showDate = it)) }, accent = accent)
    SwitchRow("显示轮次点", "顶部以方标显示本组专注进度", config.showRounds, { onUpdate(config.copy(showRounds = it)) }, accent = accent)
    SwitchRow("显示任务标签", "展示你在下方填写的本轮任务", config.showTask, { onUpdate(config.copy(showTask = it)) }, accent = accent)
    FocusSlider("文字大小", config.textScale, 0.8f..1.4f, { onUpdate(config.copy(textScale = it)) }, String.format(Locale.US, "%.2fx", config.textScale), accent = accent)
    SectionLabel("垂直位置")
    DarkSegmented(
        options = VerticalAnchor.values().toList(),
        selected = config.vertical,
        label = { it.label },
        onSelect = { onUpdate(config.copy(vertical = it)) },
        accent = accent,
    )
    Spacer(Modifier.height(8.dp))
    SectionLabel("本轮任务（可选）")
    DarkTextField(
        value = config.taskLabel,
        onValueChange = onUpdateTaskLabel,
        modifier = Modifier.fillMaxWidth(),
        placeholder = "例如：写论文 · 第 3 章",
        accent = accent,
    )
    Spacer(Modifier.height(5.dp))
    Text("只显示在专注界面，不会写入笔记，也不会上传到任何服务。", style = Refract.type.monoSmall, color = Refract.colors.inkTertiary)
}

@Composable
private fun MotionCustomizeTab(
    config: SceneConfig,
    accent: Color,
    onUpdate: (SceneConfig) -> Unit,
) {
    val c = Refract.colors
    SectionLabel("场景动效")
    DarkSegmented(
        options = SceneMotion.values().toList(),
        selected = config.motion,
        label = { it.label },
        onSelect = { onUpdate(config.copy(motion = it)) },
        accent = accent,
    )
    Spacer(Modifier.height(10.dp))
    Text(
        "完整：柱阵光影、轨道信标与分子晶格缓动全部开启，适合沉浸式的实验分析氛围。\n均衡：降低动效频率与速度，适合长时间专注或省电。\n关闭：场景定格为当前帧，仍保留排版与计时。",
        style = Refract.type.bodySmall.copy(lineHeight = 23.sp),
        color = c.inkSecondary,
    )
    Spacer(Modifier.height(8.dp))
    Text("系统开启「减少动态效果」时，无论这里如何设置都会停用场景动效。", style = Refract.type.monoSmall, color = c.inkTertiary)
}
