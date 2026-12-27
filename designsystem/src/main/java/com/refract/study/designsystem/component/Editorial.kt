package com.refract.study.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.refract.study.designsystem.theme.Refract
import com.refract.study.designsystem.theme.RefractDimens
import com.refract.study.designsystem.theme.RefractMotion

@Composable
fun EditorialHeader(
    title: String,
    overline: String,
    modifier: Modifier = Modifier,
    ghost: String? = overline,
    subtitle: String? = null,
    highlight: Boolean = false,
    titleStyle: TextStyle = Refract.type.display,
    compact: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    val c = Refract.colors
    val motion = Refract.motionEnabled
    val entrance = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(motion) {
        if (motion) {
            entrance.snapTo(0f)
            entrance.animateTo(1f, tween(RefractMotion.BaseMs, easing = RefractMotion.Emphasized))
        } else {
            entrance.snapTo(1f)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayerCompat(entrance.value),
    ) {
        if (!ghost.isNullOrBlank()) {
            Text(
                text = ghost.uppercase(),
                style = Refract.type.displayGhost.copy(
                    fontSize = if (compact) 56.sp else 86.sp,
                    lineHeight = if (compact) 56.sp else 86.sp,
                    letterSpacing = (-2).sp,
                ),
                color = c.inkPrimary.copy(alpha = 0.045f),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 8.dp, y = if (compact) (-8).dp else (-22).dp),
            )
        }
        Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(5.dp).background(c.inkPrimary))
                Spacer(Modifier.width(7.dp))
                Text(
                    text = overline.uppercase(),
                    style = Refract.type.label,
                    color = c.inkSecondary,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (trailing != null) trailing()
            }
            Spacer(Modifier.height(if (compact) 8.dp else 12.dp))
            Text(
                text = title,
                style = titleStyle,
                color = c.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(7.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(42.dp).height(2.dp).background(c.inkPrimary))
                Box(Modifier.width(8.dp).height(2.dp).background(c.acid))
                Box(Modifier.weight(1f).height(1.dp).background(c.glassStroke))
            }
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(7.dp))
                Text(
                    text = subtitle,
                    style = Refract.type.mono.copy(fontSize = 10.sp),
                    color = c.inkSecondary,
                    modifier = Modifier.fillMaxWidth(0.94f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (highlight) {
                Spacer(Modifier.height(4.dp))
                Box(Modifier.width(24.dp).height(4.dp).background(c.amber))
            }
        }
    }
}

private fun Modifier.graphicsLayerCompat(p: Float): Modifier = this
    .alpha(p.coerceIn(0f, 1f))
    .offset(y = ((1f - p) * 14f).dp)

@Composable
fun TickerStrip(
    items: List<String>,
    modifier: Modifier = Modifier,
    dark: Boolean = false,
) {
    val c = Refract.colors
    val tint = if (dark) Color.White.copy(alpha = 0.78f) else c.inkSecondary
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Box(Modifier.width(22.dp).height(1.dp).background(tint.copy(alpha = 0.45f)))
        items.forEachIndexed { index, item ->
            if (index > 0) Box(Modifier.size(4.dp).background(c.amber))
            Text(text = item.uppercase(), style = Refract.type.monoSmall, color = tint, maxLines = 1)
        }
        Box(Modifier.size(4.dp).background(c.acid))
    }
}

@Composable
fun PrismSpinner(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    lineColor: Color? = null,
    nodeColor: Color? = null,
) {
    val c = Refract.colors
    val stroke = lineColor ?: c.inkPrimary
    val accent = nodeColor ?: c.amber
    val motion = Refract.motionEnabled
    val rotation = if (motion) {
        val transition = rememberInfiniteTransition(label = "permission-spinner")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1440, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "permission-spinner-angle",
        )
        value
    } else {
        24f
    }
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val strokeW = (w.coerceAtMost(h) * 0.06f).coerceAtLeast(1.dp.toPx())
        rotate(degrees = rotation, pivot = Offset(w / 2f, h / 2f)) {
            drawArc(
                color = stroke.copy(alpha = 0.22f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(w * 0.1f, h * 0.1f),
                size = Size(w * 0.8f, h * 0.8f),
                style = Stroke(width = strokeW),
            )
            drawArc(
                color = stroke,
                startAngle = -90f,
                sweepAngle = 235f,
                useCenter = false,
                topLeft = Offset(w * 0.1f, h * 0.1f),
                size = Size(w * 0.8f, h * 0.8f),
                style = Stroke(width = strokeW, cap = StrokeCap.Round),
            )
            val endRad = Math.toRadians(145.0)
            val ringRadius = w.coerceAtMost(h) * 0.4f
            drawCircle(
                stroke,
                radius = w * 0.085f,
                center = Offset(w / 2f + ringRadius * kotlin.math.cos(endRad).toFloat(), h / 2f + ringRadius * kotlin.math.sin(endRad).toFloat()),
            )
            drawRect(accent, topLeft = Offset(w * 0.44f, h * 0.36f), size = Size(w * 0.11f, h * 0.11f))
        }
    }
}

@Composable
fun BrandMark(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    filled: Boolean = true,
) {
    val c = Refract.colors
    val bg = if (filled) Color(0xFF0B0C0A) else Color.Transparent
    val fg = if (filled) Color(0xFFF5F4F0) else c.inkPrimary
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(2.dp))
            .background(bg)
            .then(if (!filled) Modifier.drawWithContent {
                drawContent()
                drawRect(c.inkPrimary.copy(alpha = 0.35f), style = Stroke(width = 1.dp.toPx()))
            } else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        LabInfinityLogo(
            modifier = Modifier.fillMaxWidth(0.78f).height(size * 0.54f),
            color = fg,
        )
    }
}

fun Modifier.viewfinder(color: Color, corner: Dp = 12.dp, stroke: Dp = 1.5.dp): Modifier = drawWithContent {
    drawContent()
    val len = corner.toPx()
    val sw = stroke.toPx()
    val inset = sw / 2f
    val w = size.width
    val h = size.height
    fun cornerLine(x1: Float, y1: Float, x2: Float, y2: Float) =
        drawLine(color, Offset(x1, y1), Offset(x2, y2), strokeWidth = sw, cap = StrokeCap.Square)
    cornerLine(inset, inset + len, inset, inset)
    cornerLine(inset, inset, inset + len, inset)
    cornerLine(w - inset - len, inset, w - inset, inset)
    cornerLine(w - inset, inset, w - inset, inset + len)
    cornerLine(inset, h - inset - len, inset, h - inset)
    cornerLine(inset, h - inset, inset + len, h - inset)
    cornerLine(w - inset - len, h - inset, w - inset, h - inset)
    cornerLine(w - inset, h - inset, w - inset, h - inset - len)
}

fun Modifier.hairlineFrame(color: Color, radius: Dp = RefractDimens.cardRadius): Modifier = drawWithContent {
    drawContent()
    drawRoundRect(
        color = color,
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius.toPx()),
        style = Stroke(width = 1.dp.toPx()),
    )
}
