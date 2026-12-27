package com.refract.study.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.refract.study.designsystem.theme.Refract
import com.refract.study.designsystem.theme.RefractMotion

private val ControlBlack = Color(0xFF0B0C0A)
private val ControlPaper = Color(0xFFF5F4F0)

@Composable
fun LimeAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    loading: Boolean = false,
    compact: Boolean = false,
) {
    val c = Refract.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = tween(RefractMotion.FastMs, easing = RefractMotion.Snap),
        label = "lab-action-scale",
    )
    val shape = RoundedCornerShape(2.dp)
    val active = enabled && !loading
    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationY = if (pressed) 1.dp.toPx() else 0f
                alpha = if (enabled) 1f else 0.4f
            }
            .clip(shape)
            .background(if (c.isDark) ControlPaper else ControlBlack)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = active,
                role = Role.Button,
                onClick = onClick,
            )
            .heightIn(min = if (compact) 38.dp else 46.dp)
            .padding(horizontal = if (compact) 13.dp else 18.dp, vertical = if (compact) 8.dp else 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        val fg = if (c.isDark) ControlBlack else ControlPaper
        if (loading) {
            PrismSpinner(size = 18.dp, lineColor = fg, nodeColor = c.acid)
            Spacer(Modifier.width(8.dp))
        } else {
            Box(Modifier.size(5.dp).background(c.acid))
            Spacer(Modifier.width(8.dp))
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(if (compact) 16.dp else 18.dp))
                Spacer(Modifier.width(7.dp))
            }
        }
        Text(
            text = text,
            style = Refract.type.body.copy(
                fontWeight = FontWeight.Bold,
                fontSize = if (compact) 13.sp else 14.sp,
                letterSpacing = 0.4.sp,
            ),
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun LimeActionContent(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    compact: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val c = Refract.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, label = "lab-action-content-scale")
    val shape = RoundedCornerShape(2.dp)
    Row(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(if (c.isDark) ControlPaper else ControlBlack)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled && !loading,
                role = Role.Button,
                onClick = onClick,
            )
            .heightIn(min = if (compact) 38.dp else 46.dp)
            .padding(horizontal = if (compact) 12.dp else 16.dp, vertical = 9.dp)
            .alpha(if (enabled) 1f else 0.45f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(5.dp).background(c.acid))
        Spacer(Modifier.width(7.dp))
        content()
        if (text.isNotBlank()) {
            Spacer(Modifier.width(6.dp))
            Text(
                text = text,
                style = Refract.type.body.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                color = if (c.isDark) ControlBlack else ControlPaper,
                maxLines = 1,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    enabled: Boolean = true,
    size: Dp = 44.dp,
    onLongClick: (() -> Unit)? = null,
) {
    val c = Refract.colors
    val shape = RoundedCornerShape(2.dp)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.92f else 1f, label = "icon-plate-scale")
    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .alpha(if (enabled) 1f else 0.4f)
            .clip(shape)
            .background(c.glassFillStrong)
            .border(1.dp, if (pressed) c.inkPrimary else c.glassStroke, shape)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.align(Alignment.TopStart).padding(3.dp).size(3.dp).background(c.inkPrimary.copy(alpha = 0.45f)))
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint ?: c.inkPrimary,
            modifier = Modifier.size(size * 0.46f),
        )
    }
}

enum class TagTone { NEUTRAL, SELECTED, ADDED, REMOVED, WARNING, DARK }

@Composable
fun TagChip(
    label: String,
    modifier: Modifier = Modifier,
    tone: TagTone = TagTone.NEUTRAL,
    leadingText: String? = null,
    trailingIcon: ImageVector? = null,
    onClick: (() -> Unit)? = null,
    onTrailingClick: (() -> Unit)? = null,
) {
    val c = Refract.colors
    val shape = RoundedCornerShape(2.dp)
    val bg: Color
    val fg: Color
    val stroke: Color
    when (tone) {
        TagTone.SELECTED, TagTone.DARK -> {
            bg = ControlBlack
            fg = ControlPaper
            stroke = Color.Transparent
        }
        TagTone.ADDED -> {
            bg = c.acidSoft
            fg = c.inkPrimary
            stroke = c.inkPrimary.copy(alpha = 0.32f)
        }
        TagTone.REMOVED -> {
            bg = c.danger.copy(alpha = 0.08f)
            fg = c.danger
            stroke = c.danger.copy(alpha = 0.42f)
        }
        TagTone.WARNING -> {
            bg = c.amber.copy(alpha = 0.12f)
            fg = c.warning
            stroke = c.amber.copy(alpha = 0.56f)
        }
        TagTone.NEUTRAL -> {
            bg = c.glassFillStrong
            fg = c.inkSecondary
            stroke = c.glassStroke
        }
    }
    val clickableModifier = if (onClick != null) {
        Modifier.clickable(role = Role.Button, onClick = onClick)
    } else {
        Modifier
    }
    Row(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(1.dp, stroke, shape)
            .then(clickableModifier)
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (tone == TagTone.SELECTED) {
            Box(Modifier.size(4.dp).background(c.acid))
        }
        if (leadingText != null) {
            Text(
                text = leadingText,
                style = Refract.type.mono.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                color = fg,
            )
        }
        Text(
            text = label,
            style = Refract.type.bodySmall.copy(
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = if (tone == TagTone.SELECTED) FontWeight.Bold else FontWeight.Medium,
                textDecoration = if (tone == TagTone.REMOVED) TextDecoration.LineThrough else null,
            ),
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (trailingIcon != null) {
            val trailingModifier = if (onTrailingClick != null) {
                Modifier.clickable(role = Role.Button, onClick = onTrailingClick)
            } else {
                Modifier
            }
            Icon(
                trailingIcon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(14.dp).then(trailingModifier),
            )
        }
    }
}

@Composable
fun <T> SegmentedLens(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Refract.colors
    val shape = RoundedCornerShape(2.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(c.glassFillStrong.copy(alpha = 0.88f))
            .border(1.dp, c.glassStroke, shape)
            .horizontalScroll(rememberScrollState())
            .padding(2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            val bg by animateColorAsState(
                targetValue = if (isSelected) ControlBlack else Color.Transparent,
                animationSpec = tween(RefractMotion.FastMs, easing = RefractMotion.LabSharp),
                label = "lens-bg",
            )
            val fg by animateColorAsState(
                targetValue = if (isSelected) ControlPaper else c.inkSecondary,
                animationSpec = tween(RefractMotion.FastMs, easing = RefractMotion.LabSharp),
                label = "lens-fg",
            )
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(1.dp))
                    .background(bg)
                    .clickable(role = Role.Tab, onClick = { onSelect(option) })
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (isSelected) Box(Modifier.size(4.dp).background(c.acid))
                Text(
                    text = label(option),
                    style = Refract.type.bodySmall.copy(
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        letterSpacing = 0.3.sp,
                    ),
                    color = fg,
                    maxLines = 1,
                )
            }
        }
    }
}

enum class StatusTone { NEUTRAL, RUNNING, SUCCESS, ERROR, ACCENT, WARNING }

@Composable
fun StatusChip(
    text: String,
    modifier: Modifier = Modifier,
    tone: StatusTone = StatusTone.NEUTRAL,
    icon: ImageVector? = null,
) {
    val c = Refract.colors
    val color = when (tone) {
        StatusTone.NEUTRAL -> c.inkSecondary
        StatusTone.RUNNING -> c.warning
        StatusTone.SUCCESS -> c.success
        StatusTone.ERROR -> c.danger
        StatusTone.ACCENT -> c.inkPrimary
        StatusTone.WARNING -> c.warning
    }
    val pulse = if (tone == StatusTone.RUNNING && Refract.motionEnabled) {
        val transition = rememberInfiniteTransition(label = "status-pulse")
        val v by transition.animateFloat(
            initialValue = 0.3f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(640, easing = LinearEasing), RepeatMode.Reverse),
            label = "status-pulse-alpha",
        )
        v
    } else {
        1f
    }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(13.dp))
        } else {
            Box(Modifier.size(5.dp).background(color.copy(alpha = pulse)))
        }
        Text(
            text = text.uppercase(),
            style = Refract.type.monoSmall,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun CheckMark(checked: Boolean, modifier: Modifier = Modifier, onCheckedChange: ((Boolean) -> Unit)? = null) {
    val c = Refract.colors
    val shape = RoundedCornerShape(1.dp)
    val base = modifier
        .size(22.dp)
        .clip(shape)
        .background(if (checked) ControlBlack else c.glassFillStrong)
        .border(1.dp, if (checked) ControlBlack else c.inkTertiary, shape)
    Box(
        modifier = if (onCheckedChange != null) {
            base.clickable(role = Role.Checkbox, onClick = { onCheckedChange(!checked) })
        } else {
            base
        },
        contentAlignment = Alignment.Center,
    ) {
        if (checked) {
            Icon(Icons.Outlined.Check, contentDescription = null, tint = ControlPaper, modifier = Modifier.size(15.dp))
        } else {
            Box(Modifier.size(4.dp).background(c.acid.copy(alpha = 0.5f)))
        }
    }
}

@Composable
fun DotRow(count: Int, active: Int, modifier: Modifier = Modifier, dark: Boolean = false) {
    val c = Refract.colors
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(count.coerceAtLeast(1)) { index ->
            val activeDot = index < active
            val isCurrent = index == active
            val size = if (isCurrent) 8.dp else 5.dp
            Box(
                Modifier
                    .size(size)
                    .background(
                        when {
                            isCurrent -> c.acid
                            activeDot -> if (dark) ControlPaper.copy(alpha = 0.8f) else ControlBlack
                            else -> (if (dark) ControlPaper else ControlBlack).copy(alpha = 0.2f)
                        },
                    )
                    .then(if (isCurrent) Modifier.border(1.dp, if (dark) ControlPaper else ControlBlack) else Modifier),
            )
        }
    }
}

@Composable
fun IconLabelButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    enabled: Boolean = true,
) {
    val c = Refract.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.95f else 1f, label = "icon-label-scale")
    val shape = RoundedCornerShape(2.dp)
    Row(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .alpha(if (enabled) 1f else 0.4f)
            .clip(shape)
            .background(if (selected) ControlBlack else Color.Transparent)
            .then(if (selected) Modifier else Modifier.border(1.dp, c.glassStroke, shape))
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .defaultMinSize(minHeight = 38.dp)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (selected) ControlPaper else c.inkSecondary,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = label,
            style = Refract.type.bodySmall.copy(fontSize = 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
            color = if (selected) ControlPaper else c.inkSecondary,
            maxLines = 1,
        )
    }
}

@Composable
fun ClosePill(onClick: () -> Unit, modifier: Modifier = Modifier, contentDescription: String = "关闭") {
    val c = Refract.colors
    val shape = RoundedCornerShape(2.dp)
    Box(
        modifier = modifier
            .size(38.dp)
            .clip(shape)
            .background(c.glassFillStrong)
            .border(1.dp, c.glassStroke, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Outlined.Close, contentDescription = null, tint = c.inkPrimary, modifier = Modifier.size(18.dp))
    }
}
