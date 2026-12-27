package com.refract.study.feature.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.refract.study.core.model.PolishStyle
import com.refract.study.designsystem.component.CheckMark
import com.refract.study.designsystem.component.ClosePill
import com.refract.study.designsystem.component.GlassPanel
import com.refract.study.designsystem.component.LabBlackTag
import com.refract.study.designsystem.component.LabArcDial
import com.refract.study.designsystem.component.LabSectionRule
import com.refract.study.designsystem.component.LimeAction
import com.refract.study.designsystem.component.PrismSpinner
import com.refract.study.designsystem.component.SegmentedLens
import com.refract.study.designsystem.component.TagChip
import com.refract.study.designsystem.component.TagTone
import com.refract.study.designsystem.theme.Refract
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PolishDialog(
    polish: PolishUiState,
    onDismiss: () -> Unit,
    onChangeScope: (PolishScope) -> Unit,
    onRun: (PolishStyle, String) -> Unit,
    onReopen: (PolishScope) -> Unit,
    onToggleItem: (String) -> Unit,
    onApply: () -> Unit,
) {
    if (polish is PolishUiState.Hidden) return
    val c = Refract.colors
    val scope: PolishScope = when (polish) {
        is PolishUiState.Configuring -> polish.scope
        is PolishUiState.Loading -> polish.scope
        is PolishUiState.Preview -> polish.scope
        is PolishUiState.Error -> polish.scope
        else -> PolishScope.WHOLE
    }
    var selectedStyle by rememberSaveable { mutableStateOf(PolishStyle.LIGHT) }
    var instruction by rememberSaveable { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        GlassPanel(
            modifier = Modifier.labDialogEntrance().padding(20.dp).widthIn(max = 760.dp).fillMaxWidth(),
            strong = true,
            radius = 4.dp,
            auroraEdge = polish is PolishUiState.Loading || polish is PolishUiState.Preview,
            contentPadding = PaddingValues(20.dp),
        ) {
            Column(Modifier.fillMaxWidth().heightIn(max = 660.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(Modifier.size(6.dp).background(LabPlateBlack))
                            Text("AI POLISH / 润色", style = Refract.type.label, color = c.inkSecondary)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = when (polish) {
                                is PolishUiState.Configuring -> "让文字再亮一次"
                                is PolishUiState.Loading -> "正在打磨文字…"
                                is PolishUiState.Preview -> "对照原文，保留你认可的变化"
                                is PolishUiState.Error -> "这次没有完成润色"
                                else -> ""
                            },
                            style = Refract.type.heading.copy(fontSize = 25.sp, lineHeight = 31.sp),
                            color = c.inkPrimary,
                        )
                    }
                    ClosePill(onClick = onDismiss)
                }
                Spacer(Modifier.height(12.dp))
                LabSectionRule(label = when (polish) {
                    is PolishUiState.Configuring -> "MODULE // CONFIG"
                    is PolishUiState.Loading -> "MODULE // RUNNING"
                    is PolishUiState.Preview -> "MODULE // DIFF PREVIEW"
                    is PolishUiState.Error -> "MODULE // HALTED"
                    else -> null
                })
                Spacer(Modifier.height(14.dp))

                when (polish) {
                    is PolishUiState.Configuring -> {
                        Column(Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                            Text("润色范围", style = Refract.type.monoSmall, color = c.inkSecondary)
                            Spacer(Modifier.height(6.dp))
                            SegmentedLens(
                                options = PolishScope.values().toList(),
                                selected = scope,
                                label = { it.label },
                                onSelect = onChangeScope,
                            )
                            Spacer(Modifier.height(16.dp))
                            Text("选择语气与力度", style = Refract.type.monoSmall, color = c.inkSecondary)
                            Spacer(Modifier.height(8.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                PolishStyle.values().forEach { style ->
                                    TagChip(
                                        label = style.label,
                                        tone = if (selectedStyle == style) TagTone.SELECTED else TagTone.NEUTRAL,
                                        onClick = { selectedStyle = style },
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(c.glassFill)
                                    .border(1.dp, c.glassStroke, RoundedCornerShape(2.dp))
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(Modifier.size(5.dp).background(c.acid))
                                Spacer(Modifier.width(8.dp))
                                Text(selectedStyle.hint, style = Refract.type.bodySmall, color = c.inkSecondary)
                            }
                            Spacer(Modifier.height(14.dp))
                            Text("补充要求（可选）", style = Refract.type.monoSmall, color = c.inkSecondary)
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(
                                value = instruction,
                                onValueChange = { instruction = it.take(80) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(2.dp),
                                textStyle = Refract.type.body.copy(color = c.inkPrimary),
                                colors = labTextFieldColors(),
                                minLines = 2,
                                maxLines = 3,
                                placeholder = { Text("例如：保留术语，语气更自然…", style = Refract.type.bodySmall, color = c.inkTertiary) },
                            )
                            Spacer(Modifier.height(12.dp))
                            Row(verticalAlignment = Alignment.Top) {
                                Box(Modifier.padding(top = 4.dp).size(5.dp).background(c.amber))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "图片与音频块不会被改写；AI 只返回润色后的文本，由你确认后才会写入笔记。",
                                    style = Refract.type.monoSmall,
                                    color = c.inkSecondary,
                                )
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                            SquareTextAction(text = "取消", onClick = onDismiss)
                            Spacer(Modifier.width(10.dp))
                            LimeAction(text = "开始润色", icon = Icons.Outlined.AutoAwesome, onClick = { onRun(selectedStyle, instruction) })
                        }
                    }

                    is PolishUiState.Loading -> {
                        Column(
                            Modifier.fillMaxWidth().padding(vertical = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(Modifier.size(104.dp), contentAlignment = Alignment.Center) {
                                LabArcDial(progress = 0.72f, modifier = Modifier.size(104.dp))
                                Box(
                                    Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(LabPlateBlack),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    PrismSpinner(size = 38.dp, lineColor = LabPlatePaper, nodeColor = c.acid)
                                }
                            }
                            Spacer(Modifier.height(20.dp))
                            LabBlackTag(text = "风格 · ${polish.style.label}", eyebrow = "PROCESSING")
                            Spacer(Modifier.height(14.dp))
                            Text("正在生成对比稿，长文本会自动分段请求…", style = Refract.type.bodySmall, color = c.inkSecondary)
                            Spacer(Modifier.height(22.dp))
                            SquareTextAction(text = "取消", onClick = onDismiss)
                        }
                    }

                    is PolishUiState.Preview -> {
                        val acceptedCount = polish.items.count { it.accepted }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LabBlackTag(
                                text = "风格 · ${polish.style.label} · ${polish.items.size} 处变化",
                                trailingText = "SEL $acceptedCount",
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            SquareTextAction(text = "调整设置", compact = true, onClick = { onReopen(polish.scope) })
                        }
                        Column(
                            Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            polish.items.forEachIndexed { index, item ->
                                PolishDiffCard(
                                    index = index,
                                    original = item.original,
                                    revised = item.revised,
                                    accepted = item.accepted,
                                    onClick = { onToggleItem(item.blockId) },
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                            SquareTextAction(text = "放弃", onClick = onDismiss)
                            Spacer(Modifier.width(10.dp))
                            LimeAction(
                                text = "应用 $acceptedCount 处修改",
                                enabled = acceptedCount > 0,
                                onClick = onApply,
                            )
                        }
                    }

                    is PolishUiState.Error -> {
                        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(c.glassFillStrong)
                                    .border(1.dp, c.glassStroke, RoundedCornerShape(2.dp))
                                    .drawBehind {
                                        drawRect(color = c.amber, topLeft = Offset.Zero, size = Size(3.dp.toPx(), size.height))
                                    }
                                    .padding(start = 16.dp, end = 14.dp, top = 14.dp, bottom = 14.dp),
                            ) {
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Box(
                                            Modifier
                                                .clip(RoundedCornerShape(2.dp))
                                                .background(LabPlateBlack)
                                                .padding(horizontal = 7.dp, vertical = 3.dp),
                                        ) {
                                            Text("ERR", style = Refract.type.monoSmall, color = c.amber)
                                        }
                                        Text("POLISH INTERRUPTED", style = Refract.type.monoSmall, color = c.inkSecondary)
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Text(polish.message, style = Refract.type.body, color = c.inkPrimary)
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            Text(
                                "如果尚未配置 DeepSeek，请前往「设置 → AI 整理与润色」。",
                                style = Refract.type.monoSmall,
                                color = c.inkSecondary,
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                            SquareTextAction(text = "关闭", onClick = onDismiss)
                            Spacer(Modifier.width(10.dp))
                            LimeAction(text = "调整设置后重试", onClick = { onReopen(polish.scope) })
                        }
                    }

                    else -> Unit
                }
            }
        }
    }
}

@Composable
private fun PolishDiffCard(
    index: Int,
    original: String,
    revised: String,
    accepted: Boolean,
    onClick: () -> Unit,
) {
    val c = Refract.colors
    val shape = RoundedCornerShape(2.dp)
    val interaction = remember { MutableInteractionSource() }
    Column(
        Modifier
            .labEntrance(index = index, stepMs = 45, durationMs = 360, riseDp = 16f)
            .labPressScale(interaction, pressedScale = 0.988f)
            .fillMaxWidth()
            .clip(shape)
            .background(c.glassFillStrong)
            .border(1.dp, if (accepted) LabPlateBlack else c.glassStroke, shape)
            .drawBehind {
                if (accepted) {
                    drawRect(color = LabPlateBlack, topLeft = Offset.Zero, size = Size(3.dp.toPx(), size.height))
                }
            }
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(start = 14.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CheckMark(checked = accepted, modifier = Modifier.padding(end = 8.dp))
            Box(
                Modifier
                    .clip(RoundedCornerShape(2.dp))
                    .background(LabPlateBlack)
                    .padding(horizontal = 6.dp, vertical = 3.dp),
            ) {
                Text(String.format(Locale.getDefault(), "#%02d", index + 1), style = Refract.type.monoSmall, color = LabPlatePaper)
            }
            Spacer(Modifier.width(8.dp))
            Text("段落 ${index + 1}", style = Refract.type.monoSmall, color = c.inkSecondary, modifier = Modifier.weight(1f))
            if (accepted) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(2.dp))
                        .background(LabPlateBlack)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Box(Modifier.size(4.dp).background(c.acid))
                    Text("应用此修改", style = Refract.type.monoSmall, color = LabPlatePaper)
                }
            } else {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(2.dp))
                        .background(c.glassFill)
                        .border(1.dp, c.glassStroke, RoundedCornerShape(2.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Text("保留原文", style = Refract.type.monoSmall, color = c.inkSecondary)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(c.inkPrimary.copy(alpha = 0.035f))
                .border(1.dp, c.glassStroke, shape)
                .padding(10.dp),
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(2.dp))
                    .background(c.amber)
                    .padding(horizontal = 7.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("原文", style = Refract.type.monoSmall.copy(fontWeight = FontWeight.Bold, color = LabPlateBlack))
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = original,
                style = Refract.type.bodySmall.copy(
                    lineHeight = 24.sp,
                    textDecoration = if (accepted) TextDecoration.LineThrough else null,
                ),
                color = if (accepted) c.inkTertiary else c.inkSecondary,
            )
        }
        Spacer(Modifier.height(8.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(c.glassFill)
                .border(1.dp, if (accepted) LabPlateBlack else c.glassStroke, shape)
                .padding(10.dp),
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(2.dp))
                    .background(LabPlateBlack)
                    .padding(horizontal = 7.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(Modifier.size(4.dp).background(c.acid))
                Text("润色后", style = Refract.type.monoSmall.copy(color = LabPlatePaper, fontWeight = FontWeight.Bold))
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = revised,
                style = Refract.type.body.copy(lineHeight = 26.sp),
                color = if (accepted) c.inkPrimary else c.inkTertiary,
            )
        }
    }
}

@Composable
private fun SquareTextAction(text: String, compact: Boolean = false, onClick: () -> Unit) {
    val c = Refract.colors
    val shape = RoundedCornerShape(2.dp)
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier
            .labPressScale(interaction)
            .clip(shape)
            .background(c.glassFillStrong)
            .border(1.dp, c.glassStroke, shape)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = if (compact) 10.dp else 14.dp, vertical = if (compact) 7.dp else 11.dp),
    ) {
        Text(
            text,
            style = Refract.type.body.copy(fontWeight = FontWeight.Medium, fontSize = if (compact) 13.sp else 14.sp),
            color = c.inkPrimary,
            maxLines = 1,
        )
    }
}
