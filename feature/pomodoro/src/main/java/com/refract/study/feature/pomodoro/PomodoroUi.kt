package com.refract.study.feature.pomodoro

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.refract.study.designsystem.component.GlassPanel
import com.refract.study.designsystem.component.LabCodeBadge
import com.refract.study.designsystem.theme.Refract
import com.refract.study.designsystem.theme.RefractMotion
import kotlinx.coroutines.delay

private val LabBlack = Color(0xFF0B0C0A)
private val LabWhite = Color(0xFFF5F4F0)

val FocusInk = Color(0xFF0B0C0A)
val FocusSub = Color(0xFF595B55)
val FocusMute = Color(0xFF888A83)
val FocusAcid = Color(0xFFC0E332)
val FocusOnAcid = Color(0xFF0B0C0A)
val FocusPanel = Color(0xF2F5F4F0)
val FocusBorder = Color(0x380B0C0A)
val FocusCard = Color(0x99F5F4F0)

fun focusAccent(hex: Long): Color = Color(hex)

/**
 * 380 ms lab card entrance driven only through graphicsLayer.
 * When motion is disabled the final frame is set on first composition (no delay, no loop).
 */
@Composable
internal fun Modifier.labCardEntrance(index: Int): Modifier {
    val motion = Refract.motionEnabled
    val progress = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(motion, index) {
        if (!motion) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        progress.snapTo(0f)
        val staggerMs = (index.coerceIn(0, 8) * 45).toLong()
        if (staggerMs > 0L) delay(staggerMs)
        progress.animateTo(1f, tween(durationMillis = 380, easing = RefractMotion.LabPush))
    }
    return this.graphicsLayer {
        val p = progress.value
        alpha = p
        translationY = (1f - p) * 12.dp.toPx()
    }
}

@Composable
fun DarkPanel(
    modifier: Modifier = Modifier,
    radius: Dp = 4.dp,
    contentPadding: PaddingValues = PaddingValues(20.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    GlassPanel(
        modifier = modifier,
        strong = true,
        radius = radius.coerceIn(0.dp, 4.dp),
        contentPadding = contentPadding,
        content = content,
    )
}

@Composable
fun DarkCloseButton(onClick: () -> Unit, modifier: Modifier = Modifier, description: String = "关闭") {
    val c = Refract.colors
    val shape = RoundedCornerShape(2.dp)
    Box(
        modifier = modifier
            .size(38.dp)
            .clip(shape)
            .background(c.glassFillStrong)
            .border(1.dp, c.glassStroke, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Outlined.Close, contentDescription = null, tint = c.inkPrimary, modifier = Modifier.size(17.dp))
    }
}

@Composable
fun DarkToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = FocusAcid,
    enabled: Boolean = true,
) {
    val c = Refract.colors
    val motion = Refract.motionEnabled
    val shape = RoundedCornerShape(2.dp)
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 25.dp else 3.dp,
        animationSpec = if (motion) tween(RefractMotion.FastMs, easing = RefractMotion.Snap) else snap(),
        label = "lab-toggle-offset",
    )
    Box(
        modifier = modifier
            .width(50.dp)
            .height(28.dp)
            .clip(shape)
            .background(if (checked) LabBlack else c.glassFillStrong)
            .border(1.dp, if (checked) LabBlack else c.inkTertiary, shape)
            .clickable(enabled = enabled, role = Role.Switch) { onCheckedChange(!checked) },
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset { androidx.compose.ui.unit.IntOffset(thumbOffset.toPx().toInt(), 0) }
                .size(20.dp)
                .clip(RoundedCornerShape(1.dp))
                .background(if (checked) LabWhite else c.inkTertiary.copy(alpha = 0.6f)),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(5.dp)
                    .background(if (checked) c.acid else LabBlack.copy(alpha = 0.25f)),
            )
        }
    }
}

@Composable
fun DarkChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: String? = null,
    enabled: Boolean = true,
    accent: Color = FocusAcid,
) {
    val c = Refract.colors
    val shape = RoundedCornerShape(2.dp)
    val fg = if (selected) LabWhite else c.inkPrimary
    Row(
        modifier = modifier
            .clip(shape)
            .background(if (selected) LabBlack else c.glassFillStrong)
            .border(1.dp, if (selected) LabBlack else c.glassStroke, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (selected) {
            Box(Modifier.size(4.dp).background(c.acid))
        }
        if (!leading.isNullOrBlank()) {
            Text(
                leading,
                style = Refract.type.monoSmall.copy(fontWeight = FontWeight.Bold),
                color = (if (selected) c.acid else c.inkSecondary).copy(alpha = if (enabled) 1f else 0.4f),
            )
        }
        Text(
            label,
            style = Refract.type.bodySmall.copy(fontSize = 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
            color = fg.copy(alpha = if (enabled) 1f else 0.4f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun <T> DarkSegmented(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = FocusAcid,
) {
    val c = Refract.colors
    val shape = RoundedCornerShape(2.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(c.glassFillStrong)
            .border(1.dp, c.glassStroke, shape)
            .horizontalScroll(rememberScrollState())
            .padding(2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            Row(
                modifier = Modifier
                    .clip(shape)
                    .background(if (isSelected) LabBlack else Color.Transparent)
                    .clickable(role = Role.Tab) { onSelect(option) }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (isSelected) Box(Modifier.size(4.dp).background(c.acid))
                Text(
                    label(option),
                    style = Refract.type.bodySmall.copy(fontSize = 12.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium),
                    color = if (isSelected) LabWhite else c.inkSecondary,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun DarkRoundIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = FocusInk,
    size: Dp = 38.dp,
) {
    val c = Refract.colors
    val shape = RoundedCornerShape(2.dp)
    val iconColor = if (tint == FocusInk) c.inkPrimary else tint
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(c.glassFillStrong)
            .border(1.dp, c.glassStroke, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .align(Alignment.TopStart)
                .padding(3.dp)
                .size(3.dp)
                .background(c.inkPrimary.copy(alpha = if (enabled) 0.4f else 0.15f)),
        )
        Icon(
            icon,
            contentDescription = null,
            tint = iconColor.copy(alpha = if (enabled) 1f else 0.32f),
            modifier = Modifier.size(size * 0.48f),
        )
    }
}

@Composable
fun DarkActionChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accent: Color = FocusAcid,
    filled: Boolean = false,
) {
    val c = Refract.colors
    val shape = RoundedCornerShape(2.dp)
    val bg = if (filled) LabBlack else c.glassFillStrong
    val fg = if (filled) LabWhite else c.inkPrimary
    Row(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(1.dp, if (filled) LabBlack else c.glassStroke, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (filled) {
            Box(Modifier.size(4.dp).background(c.acid.copy(alpha = if (enabled) 1f else 0.4f)))
        }
        Icon(
            icon,
            contentDescription = null,
            tint = fg.copy(alpha = if (enabled) 1f else 0.4f),
            modifier = Modifier.size(15.dp),
        )
        Text(
            label,
            style = Refract.type.bodySmall.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
            color = fg.copy(alpha = if (enabled) 1f else 0.4f),
            maxLines = 1,
        )
    }
}

@Composable
fun DarkTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
    accent: Color = FocusAcid,
) {
    val c = Refract.colors
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        singleLine = singleLine,
        textStyle = Refract.type.body.copy(color = c.inkPrimary),
        shape = RoundedCornerShape(2.dp),
        placeholder = { Text(placeholder, style = Refract.type.bodySmall, color = c.inkTertiary) },
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = c.inkPrimary,
            unfocusedTextColor = c.inkPrimary,
            disabledTextColor = c.inkTertiary,
            cursorColor = c.amber,
            focusedBorderColor = c.inkPrimary,
            unfocusedBorderColor = c.glassStroke,
            disabledBorderColor = c.glassStroke,
            focusedContainerColor = c.paper.copy(alpha = 0.6f),
            unfocusedContainerColor = c.paper.copy(alpha = 0.4f),
            disabledContainerColor = Color.Transparent,
            focusedPlaceholderColor = c.inkTertiary,
            unfocusedPlaceholderColor = c.inkTertiary,
        ),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    valueLabel: String,
    modifier: Modifier = Modifier,
    accent: Color = FocusAcid,
) {
    val c = Refract.colors
    val readoutShape = RoundedCornerShape(2.dp)
    Column(modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = Refract.type.bodySmall, color = c.inkSecondary, modifier = Modifier.weight(1f))
            Box(
                Modifier
                    .clip(readoutShape)
                    .background(c.paper.copy(alpha = 0.6f))
                    .border(1.dp, c.glassStroke, readoutShape)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(valueLabel, style = Refract.type.monoSmall, color = c.inkPrimary)
            }
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            modifier = Modifier.fillMaxWidth().height(30.dp),
            colors = SliderDefaults.colors(
                thumbColor = LabBlack,
                activeTrackColor = LabBlack,
                inactiveTrackColor = c.inkPrimary.copy(alpha = 0.16f),
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent,
            ),
            thumb = {
                Box(
                    Modifier
                        .size(14.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(LabBlack)
                        .border(1.dp, LabWhite, RoundedCornerShape(2.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(4.dp).background(c.acid))
                }
            },
            track = { state ->
                val span = state.valueRange.endInclusive - state.valueRange.start
                val f = if (span <= 0f) 0f else ((state.value - state.valueRange.start) / span).coerceIn(0f, 1f)
                val activeInk = if (c.isDark) c.inkPrimary else LabBlack
                Canvas(Modifier.fillMaxWidth().height(12.dp)) {
                    val y = size.height / 2f
                    val sw = 1.dp.toPx()
                    drawLine(c.inkPrimary.copy(alpha = 0.2f), Offset(0f, y), Offset(size.width, y), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Butt)
                    drawLine(activeInk, Offset(0f, y), Offset(size.width * f, y), strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Butt)
                    for (i in 0..20) {
                        val tx = size.width * (i / 20f)
                        val th = if (i % 5 == 0) 9.dp.toPx() else 4.dp.toPx()
                        drawLine(c.inkPrimary.copy(alpha = 0.26f), Offset(tx, y - th / 2f), Offset(tx, y + th / 2f), strokeWidth = sw)
                    }
                }
            },
        )
    }
}

@Composable
fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = FocusAcid,
) {
    val c = Refract.colors
    Column(modifier.fillMaxWidth()) {
        Row(modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (checked) {
                        Box(Modifier.size(4.dp).background(c.amber))
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(title, style = Refract.type.bodySmall.copy(fontWeight = FontWeight.Medium, fontSize = 14.sp), color = c.inkPrimary)
                }
                if (subtitle.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(subtitle, style = Refract.type.monoSmall, color = c.inkTertiary)
                }
            }
            Spacer(Modifier.width(12.dp))
            DarkToggle(checked = checked, onCheckedChange = onChange, accent = accent)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.glassStroke.copy(alpha = 0.55f)))
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    val c = Refract.colors
    Row(
        modifier = modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(4.dp).background(c.amber))
        Spacer(Modifier.width(7.dp))
        Text(
            text.uppercase(),
            style = Refract.type.label.copy(fontSize = 10.sp),
            color = c.inkSecondary,
            maxLines = 1,
        )
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f).height(1.dp).background(c.glassStroke))
    }
}

@Composable
fun DarkDivider(modifier: Modifier = Modifier) {
    val c = Refract.colors
    Box(modifier.fillMaxWidth().height(1.dp).background(c.glassStroke))
}

@Composable
fun NoticeBox(text: String, modifier: Modifier = Modifier, accent: Color = FocusAcid) {
    val c = Refract.colors
    val shape = RoundedCornerShape(2.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.amber.copy(alpha = 0.10f))
            .border(1.dp, c.amber.copy(alpha = 0.45f), shape)
            .padding(horizontal = 11.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(5.dp).background(c.amber))
        Spacer(Modifier.width(8.dp))
        Text(text, style = Refract.type.bodySmall, color = c.inkPrimary, modifier = Modifier.weight(1f))
    }
}

@Composable
fun SheetHeader(overline: String, title: String, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val c = Refract.colors
    val code = when {
        overline.startsWith("SCENE LIBRARY") -> "STR"
        overline.startsWith("TIMER PRESETS") -> "PAR"
        overline.startsWith("SCENE LAB") -> "BIO"
        overline.startsWith("EDIT PRESET") || overline.startsWith("SAVE AS CUSTOM") -> "DEF"
        else -> "HRI"
    }
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        LabCodeBadge(
            code = code,
            label = "RL-OS",
            inverted = true,
            compact = true,
            accent = code == "BIO" || code == "HRI",
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(4.dp).background(c.amber))
                Spacer(Modifier.width(6.dp))
                Text(overline, style = Refract.type.label, color = c.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(5.dp))
            Text(
                title,
                style = Refract.type.display.copy(fontSize = 25.sp, lineHeight = 29.sp),
                color = c.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(10.dp))
        DarkCloseButton(onClick = onClose)
    }
}
