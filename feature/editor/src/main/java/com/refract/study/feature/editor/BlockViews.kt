package com.refract.study.feature.editor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.refract.study.core.RefractApp
import com.refract.study.core.media.AudioPlaybackState
import com.refract.study.core.model.BlockType
import com.refract.study.core.model.MediaAsset
import com.refract.study.core.model.MediaStatus
import com.refract.study.core.model.NoteBlock
import com.refract.study.designsystem.component.CheckMark
import com.refract.study.designsystem.component.PrismSpinner
import com.refract.study.designsystem.component.Waveform
import com.refract.study.designsystem.theme.Refract
import com.refract.study.designsystem.theme.RefractMotion
import java.io.File
import java.util.Locale

@Composable
fun BlockItem(
    block: NoteBlock,
    index: Int,
    total: Int,
    vm: EditorViewModel,
    assets: Map<Long, MediaAsset>,
    playback: AudioPlaybackState,
    focused: Boolean,
    pendingFocus: Boolean,
    onOpenAsrSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Refract.colors
    val motion = Refract.motionEnabled
    val context = LocalContext.current
    val assetStore = remember(context) { (context.applicationContext as RefractApp).container.assetStore }
    val focusRequester = remember(block.id) { FocusRequester() }
    val showActions = when (block.type) {
        BlockType.IMAGE, BlockType.AUDIO, BlockType.DIVIDER -> true
        else -> focused
    }
    val accentWidth by animateDpAsState(
        targetValue = if (focused && block.type != BlockType.IMAGE && block.type != BlockType.AUDIO) 3.dp else 0.dp,
        animationSpec = if (motion) tween(RefractMotion.FastMs, easing = RefractMotion.LabSharp) else snap(),
        label = "block-accent-width",
    )
    val accentColor by animateColorAsState(
        targetValue = if (focused) LabPlateBlack else Color.Transparent,
        animationSpec = if (motion) tween(RefractMotion.FastMs, easing = RefractMotion.LabSharp) else snap(),
        label = "block-accent-color",
    )
    Column(modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .drawBehind {
                    if (accentWidth > 0.dp) {
                        val w = accentWidth.toPx()
                        drawRect(color = accentColor, topLeft = Offset.Zero, size = Size(w, size.height))
                        val sq = 5.dp.toPx()
                        drawRect(color = c.acid, topLeft = Offset(0f, 0f), size = Size(sq, sq))
                    }
                },
        ) {
            Column(Modifier.fillMaxWidth().padding(start = 14.dp)) {
                when (block.type) {
                    BlockType.PARAGRAPH -> BlockTextField(
                        block = block, vm = vm, style = Refract.type.bodyLarge.copy(lineHeight = 27.sp), color = c.inkPrimary,
                        placeholder = "写点什么…", modifier = Modifier.fillMaxWidth(),
                        focusRequester = focusRequester, pendingFocus = pendingFocus,
                    )
                    BlockType.HEADING1 -> BlockTextField(
                        block = block, vm = vm,
                        style = Refract.type.heading.copy(fontSize = 30.sp, lineHeight = 37.sp),
                        color = c.inkPrimary, placeholder = "一级标题", modifier = Modifier.fillMaxWidth(),
                        focusRequester = focusRequester, pendingFocus = pendingFocus,
                    )
                    BlockType.HEADING2 -> BlockTextField(
                        block = block, vm = vm,
                        style = Refract.type.heading.copy(fontSize = 25.sp, lineHeight = 32.sp),
                        color = c.inkPrimary, placeholder = "二级标题", modifier = Modifier.fillMaxWidth(),
                        focusRequester = focusRequester, pendingFocus = pendingFocus,
                    )
                    BlockType.HEADING3 -> BlockTextField(
                        block = block, vm = vm,
                        style = Refract.type.title.copy(fontSize = 20.sp, lineHeight = 28.sp),
                        color = c.inkPrimary, placeholder = "三级标题", modifier = Modifier.fillMaxWidth(),
                        focusRequester = focusRequester, pendingFocus = pendingFocus,
                    )
                    BlockType.CHECKLIST -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                        CheckMark(
                            checked = block.checked ?: false,
                            onCheckedChange = { vm.toggleCheck(block.id) },
                            modifier = Modifier.padding(top = 3.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        BlockTextField(
                            block = block, vm = vm,
                            style = Refract.type.bodyLarge.copy(
                                textDecoration = if (block.checked == true) TextDecoration.LineThrough else null,
                            ),
                            color = if (block.checked == true) c.inkTertiary else c.inkPrimary,
                            placeholder = "待办事项", modifier = Modifier.weight(1f),
                            focusRequester = focusRequester, pendingFocus = pendingFocus,
                        )
                    }
                    BlockType.QUOTE -> Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                        Box(Modifier.width(14.dp).fillMaxHeight()) {
                            Box(Modifier.width(3.dp).fillMaxHeight().background(LabPlateBlack))
                            Box(
                                Modifier
                                    .padding(top = 4.dp)
                                    .offset(x = (-1).dp)
                                    .size(7.dp)
                                    .background(c.acid)
                                    .border(1.dp, LabPlateBlack),
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        BlockTextField(
                            block = block, vm = vm,
                            style = Refract.type.bodyLarge.copy(fontSize = 16.sp, lineHeight = 26.sp),
                            color = c.inkSecondary, placeholder = "引用一句话", modifier = Modifier.weight(1f),
                            focusRequester = focusRequester, pendingFocus = pendingFocus,
                        )
                    }
                    BlockType.CODE -> Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(2.dp))
                            .background(LabPlateBlack)
                            .border(1.dp, c.glassStroke, RoundedCornerShape(2.dp)),
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(5.dp).background(c.acid))
                            Spacer(Modifier.width(5.dp))
                            Box(Modifier.size(5.dp).background(c.amber))
                            Spacer(Modifier.width(8.dp))
                            Text("BLOCK // SRC", style = Refract.type.monoSmall, color = LabPlatePaper.copy(alpha = 0.72f))
                            Spacer(Modifier.weight(1f))
                            Text("MONO", style = Refract.type.monoSmall, color = LabPlatePaper.copy(alpha = 0.5f))
                        }
                        Box(Modifier.fillMaxWidth().height(1.dp).background(LabPlatePaper.copy(alpha = 0.14f)))
                        Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp)) {
                            BlockTextField(
                                block = block, vm = vm,
                                style = Refract.type.mono.copy(fontSize = 13.sp, lineHeight = 21.sp, fontFamily = FontFamily.Monospace),
                                color = LabPlatePaper,
                                cursorColor = c.acid,
                                placeholderColor = LabPlatePaper.copy(alpha = 0.38f),
                                placeholder = "代码 / 公式 / 结构化文本", modifier = Modifier.fillMaxWidth(),
                                focusRequester = focusRequester, pendingFocus = pendingFocus,
                            )
                        }
                    }
                    BlockType.CALLOUT -> Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(2.dp))
                            .background(c.glassFillStrong)
                            .border(1.dp, c.glassStroke, RoundedCornerShape(2.dp))
                            .drawBehind {
                                drawRect(color = c.amber, topLeft = Offset.Zero, size = Size(3.dp.toPx(), size.height))
                            },
                    ) {
                        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 14.dp, top = 10.dp, bottom = 12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(Modifier.size(5.dp).background(c.amber))
                                Text("NOTE / 高亮", style = Refract.type.label, color = c.inkPrimary)
                            }
                            Spacer(Modifier.height(6.dp))
                            BlockTextField(
                                block = block, vm = vm, style = Refract.type.body,
                                color = c.inkPrimary, placeholder = "记下重点、结论或提醒…", modifier = Modifier.fillMaxWidth(),
                                focusRequester = focusRequester, pendingFocus = pendingFocus,
                            )
                        }
                    }
                    BlockType.DIVIDER -> Row(
                        Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.weight(1f).height(1.dp).background(c.inkPrimary.copy(alpha = 0.35f)))
                        Spacer(Modifier.width(10.dp))
                        Box(Modifier.size(5.dp).background(LabPlateBlack))
                        Spacer(Modifier.width(4.dp))
                        Box(Modifier.size(4.dp).background(c.amber))
                        Spacer(Modifier.width(10.dp))
                        Box(Modifier.weight(1f).height(1.dp).background(c.inkPrimary.copy(alpha = 0.35f)))
                    }
                    BlockType.IMAGE -> ImageBlock(
                        block = block, vm = vm, assets = assets, focused = focused,
                        onOpenAsrSettings = onOpenAsrSettings, assetStore = assetStore,
                    )
                    BlockType.AUDIO -> AudioBlock(
                        block = block, vm = vm, assets = assets, playback = playback, focused = focused,
                        onOpenAsrSettings = onOpenAsrSettings, assetStore = assetStore,
                    )
                }

                AnimatedVisibility(
                    visible = showActions,
                    enter = if (motion) fadeIn(tween(RefractMotion.FastMs)) else EnterTransition.None,
                    exit = if (motion) fadeOut(tween(180)) else ExitTransition.None,
                ) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                        BlockActions(
                            block = block,
                            canMoveUp = index > 0,
                            canMoveDown = index < total - 1,
                            onMoveUp = { vm.moveBlock(block.id, -1) },
                            onMoveDown = { vm.moveBlock(block.id, 1) },
                            onAddBelow = { vm.addBlockAfter(block.id, BlockType.PARAGRAPH) },
                            onDelete = { vm.removeBlock(block.id) },
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun BlockTextField(
    block: NoteBlock,
    vm: EditorViewModel,
    style: TextStyle,
    color: Color,
    placeholder: String,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    pendingFocus: Boolean = false,
    enabled: Boolean = true,
    cursorColor: Color? = null,
    placeholderColor: Color? = null,
) {
    val c = Refract.colors
    var value by remember(block.id) { mutableStateOf(TextFieldValue(block.text, TextRange(block.text.length))) }
    LaunchedEffect(block.text) {
        if (block.text != value.text) {
            val start = value.selection.start.coerceAtMost(block.text.length)
            val end = value.selection.end.coerceAtMost(block.text.length)
            value = TextFieldValue(block.text, TextRange(start, end))
        }
    }
    LaunchedEffect(pendingFocus) {
        if (pendingFocus && focusRequester != null) {
            runCatching { focusRequester.requestFocus() }
            vm.consumePendingFocus()
        }
    }
    val focusModifier = if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier
    BasicTextField(
        value = value,
        onValueChange = { updated ->
            value = updated
            vm.updateBlockText(block.id, updated.text)
        },
        enabled = enabled,
        textStyle = style.copy(color = color),
        cursorBrush = SolidColor(cursorColor ?: c.acid),
        modifier = modifier
            .then(focusModifier)
            .onFocusChanged { if (it.isFocused) vm.setFocusedBlock(block.id) },
        decorationBox = { inner ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (value.text.isEmpty() && enabled) {
                    Text(
                        text = placeholder,
                        style = style,
                        color = placeholderColor ?: c.inkTertiary.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                inner()
            }
        },
    )
}

@Composable
private fun BlockActions(
    block: NoteBlock,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onAddBelow: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Refract.colors
    val shape = RoundedCornerShape(2.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(c.glassFillStrong)
            .border(1.dp, c.glassStroke, shape)
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        Box(Modifier.padding(start = 6.dp).size(4.dp).background(c.acid))
        Text(
            text = block.type.label(),
            style = Refract.type.monoSmall,
            color = c.inkSecondary,
            modifier = Modifier.padding(horizontal = 6.dp),
        )
        TinyIconAction(Icons.Outlined.ArrowUpward, "上移", enabled = canMoveUp, onClick = onMoveUp)
        TinyIconAction(Icons.Outlined.ArrowDownward, "下移", enabled = canMoveDown, onClick = onMoveDown)
        TinyIconAction(Icons.Outlined.Add, "在下方新增段落", onClick = onAddBelow)
        TinyIconAction(Icons.Outlined.Close, "删除块", tint = c.inkSecondary, onClick = onDelete)
    }
}

@Composable
private fun TinyIconAction(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    tint: Color? = null,
) {
    val c = Refract.colors
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier
            .labPressScale(interaction, enabled = enabled, pressedScale = 0.92f)
            .size(30.dp)
            .clip(RoundedCornerShape(2.dp))
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = (tint ?: c.inkPrimary).copy(alpha = if (enabled) 1f else 0.3f),
            modifier = Modifier.size(16.dp),
        )
    }
}

private fun BlockType.label(): String = when (this) {
    BlockType.PARAGRAPH -> "正文"
    BlockType.HEADING1 -> "H1"
    BlockType.HEADING2 -> "H2"
    BlockType.HEADING3 -> "H3"
    BlockType.CHECKLIST -> "待办"
    BlockType.QUOTE -> "引用"
    BlockType.CODE -> "代码"
    BlockType.CALLOUT -> "高亮"
    BlockType.DIVIDER -> "分隔"
    BlockType.IMAGE -> "图片"
    BlockType.AUDIO -> "音频"
}

@Composable
private fun ImageBlock(
    block: NoteBlock,
    vm: EditorViewModel,
    assets: Map<Long, MediaAsset>,
    focused: Boolean,
    onOpenAsrSettings: () -> Unit,
    assetStore: com.refract.study.core.media.AssetStore,
) {
    val c = Refract.colors
    val motion = Refract.motionEnabled
    val asset = block.assetId?.let { assets[it] }
    val file = asset?.let { assetStore.fileFor(it.relativePath) }
    val shape = RoundedCornerShape(2.dp)
    val interaction = remember { MutableInteractionSource() }
    val borderColor by animateColorAsState(
        targetValue = if (focused) LabPlateBlack else c.glassStroke,
        animationSpec = if (motion) tween(RefractMotion.FastMs, easing = RefractMotion.LabSharp) else snap(),
        label = "image-card-border",
    )
    Column(
        Modifier
            .fillMaxWidth()
            .labPressScale(interaction, pressedScale = 0.985f)
            .clip(shape)
            .background(c.glassFillStrong)
            .border(1.dp, borderColor, shape)
            .clickable(interactionSource = interaction, indication = null, onClick = { vm.setFocusedBlock(block.id) })
            .padding(12.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(5.dp).background(if (focused) c.acid else LabPlateBlack))
            Spacer(Modifier.width(6.dp))
            Text("BLOCK // IMAGE", style = Refract.type.monoSmall, color = c.inkSecondary)
            Spacer(Modifier.weight(1f))
            Text(
                asset?.let { "ASSET #${it.id}" } ?: "ASSET // --",
                style = Refract.type.monoSmall,
                color = c.inkTertiary,
            )
        }
        if (file != null && file.exists()) {
            AsyncImage(
                model = file,
                contentDescription = "笔记图片",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 140.dp, max = 340.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(c.bgDepth.copy(alpha = 0.35f))
                    .border(1.dp, c.glassStroke, RoundedCornerShape(2.dp)),
            )
        } else {
            Column(
                Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(c.bgDepth.copy(alpha = 0.3f))
                    .border(1.dp, c.glassStroke, RoundedCornerShape(2.dp)),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Outlined.Image, contentDescription = null, tint = c.inkTertiary, modifier = Modifier.size(24.dp))
                Spacer(Modifier.height(8.dp))
                Text("图片无法预览", style = Refract.type.mono, color = c.inkSecondary)
            }
        }
        Spacer(Modifier.height(10.dp))
        MediaPipeline(
            block = block,
            vm = vm,
            label = "OCR TEXT / 提取文字",
            placeholder = "未识别到文字，可手动输入",
            onOpenAsrSettings = onOpenAsrSettings,
            isAudio = false,
        )
    }
}

@Composable
private fun AudioBlock(
    block: NoteBlock,
    vm: EditorViewModel,
    assets: Map<Long, MediaAsset>,
    playback: AudioPlaybackState,
    focused: Boolean,
    onOpenAsrSettings: () -> Unit,
    assetStore: com.refract.study.core.media.AssetStore,
) {
    val c = Refract.colors
    val motion = Refract.motionEnabled
    val asset = block.assetId?.let { assets[it] }
    val file = asset?.let { assetStore.fileFor(it.relativePath) }
    val key = block.assetId
    val active = playback.activeKey != null && playback.activeKey == key
    val playing = active && playback.playing
    val durationMs = (playback.durationMs.takeIf { active && it > 0L } ?: block.durationMs ?: asset?.durationMs ?: 0L)
    val progress = if (active && durationMs > 0L) (playback.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
    val shape = RoundedCornerShape(2.dp)
    val cardInteraction = remember { MutableInteractionSource() }
    val playInteraction = remember { MutableInteractionSource() }
    val borderColor by animateColorAsState(
        targetValue = if (focused) LabPlateBlack else c.glassStroke,
        animationSpec = if (motion) tween(RefractMotion.FastMs, easing = RefractMotion.LabSharp) else snap(),
        label = "audio-card-border",
    )
    Column(
        Modifier
            .fillMaxWidth()
            .labPressScale(cardInteraction, pressedScale = 0.985f)
            .clip(shape)
            .background(c.glassFillStrong)
            .border(1.dp, borderColor, shape)
            .clickable(interactionSource = cardInteraction, indication = null, onClick = { vm.setFocusedBlock(block.id) })
            .padding(12.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(5.dp).background(if (playing) c.acid else LabPlateBlack).border(1.dp, LabPlateBlack))
            Spacer(Modifier.width(6.dp))
            Text("BLOCK // AUDIO", style = Refract.type.monoSmall, color = c.inkSecondary)
            Spacer(Modifier.weight(1f))
            Text(if (playing) "PLAYING" else "STANDBY", style = Refract.type.monoSmall, color = if (playing) c.inkPrimary else c.inkTertiary)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .labPressScale(playInteraction, enabled = file != null && file.exists(), pressedScale = 0.94f)
                    .size(48.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(LabPlateBlack)
                    .border(1.dp, LabPlateBlack, RoundedCornerShape(2.dp))
                    .clickable(interactionSource = playInteraction, indication = null, enabled = file != null && file.exists(), role = Role.Button) {
                        vm.setFocusedBlock(block.id)
                        vm.toggleAudio(block)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                    contentDescription = if (playing) "暂停" else "播放",
                    tint = if (playing) c.acid else LabPlatePaper,
                    modifier = Modifier.size(22.dp),
                )
                Box(Modifier.align(Alignment.BottomEnd).padding(3.dp).size(3.dp).background(c.acid))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.GraphicEq, contentDescription = null, tint = c.inkSecondary, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "AUDIO · ${formatDuration(if (progress > 0f || playing) playback.positionMs else 0L)} / ${formatDuration(durationMs)}",
                        style = Refract.type.monoSmall,
                        color = c.inkSecondary,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Waveform(
                    modifier = Modifier.fillMaxWidth().height(34.dp),
                    progress = progress,
                    active = playing,
                )
            }
        }
        if (file == null || !file.exists()) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(5.dp).background(c.danger))
                Spacer(Modifier.width(6.dp))
                Text("音频文件不存在，无法播放", style = Refract.type.monoSmall, color = c.danger)
            }
        }
        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.glassStroke))
        Spacer(Modifier.height(10.dp))
        MediaPipeline(
            block = block,
            vm = vm,
            label = "TRANSCRIPT / 转写文字",
            placeholder = "未识别到语音内容，可手动输入",
            onOpenAsrSettings = onOpenAsrSettings,
            isAudio = true,
        )
    }
}

@Composable
private fun MediaPipeline(
    block: NoteBlock,
    vm: EditorViewModel,
    label: String,
    placeholder: String,
    onOpenAsrSettings: () -> Unit,
    isAudio: Boolean,
) {
    val c = Refract.colors
    val status = block.mediaStatus ?: MediaStatus.PENDING
    val runningLabel = if (isAudio) "正在转写音频" else "正在提取文字"
    val failedLabel = if (isAudio) "转写失败" else "识别失败"
    val doneLabel = if (isAudio) "已转写" else "已提取文字"

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = Refract.type.label, color = c.inkPrimary, modifier = Modifier.weight(1f))
        when (status) {
            MediaStatus.PENDING -> {
                PrismSpinner(size = 14.dp, lineColor = c.inkTertiary, nodeColor = c.amber)
                Spacer(Modifier.width(5.dp))
                Text("排队中", style = Refract.type.monoSmall, color = c.inkSecondary)
                Spacer(Modifier.width(8.dp))
                MiniAction("改为手写") { vm.takeoverBlock(block.id) }
            }
            MediaStatus.RUNNING -> {
                PrismSpinner(size = 14.dp, lineColor = c.amber, nodeColor = c.acid)
                Spacer(Modifier.width(5.dp))
                Text(runningLabel, style = Refract.type.monoSmall, color = c.inkSecondary)
                Spacer(Modifier.width(8.dp))
                MiniAction("改为手写") { vm.takeoverBlock(block.id) }
            }
            MediaStatus.SUCCEEDED -> {
                Box(Modifier.size(6.dp).background(c.acid).border(1.dp, LabPlateBlack))
                Spacer(Modifier.width(5.dp))
                Text(doneLabel, style = Refract.type.monoSmall, color = c.inkPrimary)
            }
            MediaStatus.FAILED -> {
                Box(Modifier.size(6.dp).background(c.danger))
                Spacer(Modifier.width(5.dp))
                Text(failedLabel, style = Refract.type.monoSmall, color = c.danger)
                Spacer(Modifier.width(8.dp))
                MiniAction("重试") { vm.retryBlock(block) }
            }
            MediaStatus.NEEDS_SETUP -> {
                Box(Modifier.size(6.dp).background(c.amber).border(1.dp, LabPlateBlack))
                Spacer(Modifier.width(5.dp))
                Text("未配置转写", style = Refract.type.monoSmall, color = c.inkSecondary)
            }
        }
    }
    Spacer(Modifier.height(8.dp))

    when (status) {
        MediaStatus.PENDING, MediaStatus.RUNNING -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(2.dp))
                    .background(c.glassFill)
                    .border(1.dp, c.glassStroke, RoundedCornerShape(2.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(6.dp).background(c.amber))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isAudio) "音频转写将在后台继续，可以先离开这一页。" else "正在本机识别图片中的文字…",
                    style = Refract.type.bodySmall,
                    color = c.inkSecondary,
                )
            }
        }
        MediaStatus.NEEDS_SETUP -> {
            Column(Modifier.fillMaxWidth()) {
                Text(
                    "尚未配置音频转写服务。配置后可从此块重新转写，也可以先手动输入文字。",
                    style = Refract.type.bodySmall,
                    color = c.inkSecondary,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiniAction("去设置音频转写", primary = true, onClick = onOpenAsrSettings)
                    MiniAction("手动输入") { vm.takeoverBlock(block.id) }
                }
            }
        }
        MediaStatus.FAILED -> {
            val errorText = block.error.orEmpty()
            if (errorText.isNotBlank()) {
                Text(errorText, style = Refract.type.bodySmall, color = c.danger)
                Spacer(Modifier.height(6.dp))
            }
            GeneratedTextEditor(text = block.text, placeholder = placeholder, onChange = { vm.updateBlockText(block.id, it) })
        }
        MediaStatus.SUCCEEDED -> {
            if (block.text.isBlank()) {
                Text(
                    if (isAudio) "没有识别到语音内容，可直接在上方录音/导入更清晰的音频，或在下方手动补充。"
                    else "没有在图片中识别到文字，可在下方手动补充。",
                    style = Refract.type.monoSmall,
                    color = c.inkTertiary,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
            GeneratedTextEditor(text = block.text, placeholder = placeholder, onChange = { vm.updateBlockText(block.id, it) })
        }
    }
}

@Composable
private fun GeneratedTextEditor(
    text: String,
    placeholder: String,
    onChange: (String) -> Unit,
) {
    val c = Refract.colors
    var value by remember { mutableStateOf(TextFieldValue(text, TextRange(text.length))) }
    LaunchedEffect(text) {
        if (text != value.text) {
            val start = value.selection.start.coerceAtMost(text.length)
            value = TextFieldValue(text, TextRange(start))
        }
    }
    BasicTextField(
        value = value,
        onValueChange = { updated ->
            value = updated
            onChange(updated.text)
        },
        textStyle = Refract.type.body.copy(fontSize = 15.sp, lineHeight = 25.sp, color = c.inkPrimary),
        cursorBrush = SolidColor(c.acid),
        modifier = Modifier.fillMaxWidth(),
        decorationBox = { inner ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (value.text.isEmpty()) {
                    Text(placeholder, style = Refract.type.body, color = c.inkTertiary.copy(alpha = 0.85f))
                }
                inner()
            }
        },
    )
}

@Composable
private fun MiniAction(
    label: String,
    primary: Boolean = false,
    onClick: () -> Unit,
) {
    val c = Refract.colors
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(2.dp)
    Row(
        modifier = Modifier
            .labPressScale(interaction, pressedScale = 0.96f)
            .clip(shape)
            .background(if (primary) LabPlateBlack else c.glassFillStrong)
            .border(1.dp, if (primary) LabPlateBlack else c.glassStroke, shape)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (primary) Box(Modifier.size(4.dp).background(c.acid))
        Text(
            label,
            style = Refract.type.bodySmall.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
            color = if (primary) LabPlatePaper else c.inkPrimary,
            maxLines = 1,
        )
    }
}

fun formatDuration(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return if (minutes >= 60) {
        String.format(Locale.getDefault(), "%d:%02d:%02d", minutes / 60, minutes % 60, seconds)
    } else {
        String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
    }
}
