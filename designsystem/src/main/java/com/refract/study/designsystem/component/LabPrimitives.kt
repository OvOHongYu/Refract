package com.refract.study.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.refract.study.designsystem.theme.LabCondensed
import com.refract.study.designsystem.theme.Refract
import com.refract.study.designsystem.theme.RefractMotion
import kotlin.math.cos
import kotlin.math.sin

private val LabInk = Color(0xFF0B0C0A)
private val LabPaper = Color(0xFFF5F4F0)

internal fun DrawScope.drawInfinityGlyph(color: Color, strokeWidth: Float) {
    val w = size.width
    val h = size.height
    val p = Path().apply {
        moveTo(w * 0.5f, h * 0.5f)
        cubicTo(w * 0.39f, h * 0.24f, w * 0.13f, h * 0.24f, w * 0.13f, h * 0.5f)
        cubicTo(w * 0.13f, h * 0.76f, w * 0.39f, h * 0.76f, w * 0.5f, h * 0.5f)
        cubicTo(w * 0.61f, h * 0.24f, w * 0.87f, h * 0.24f, w * 0.87f, h * 0.5f)
        cubicTo(w * 0.87f, h * 0.76f, w * 0.61f, h * 0.76f, w * 0.5f, h * 0.5f)
    }
    drawPath(p, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round))
    val symbolW = w * 0.07f
    val plusX = w * 0.285f
    val cy = h * 0.5f
    drawLine(color, Offset(plusX - symbolW, cy), Offset(plusX + symbolW, cy), strokeWidth * 0.42f)
    drawLine(color, Offset(plusX, cy - symbolW), Offset(plusX, cy + symbolW), strokeWidth * 0.42f)
    val minusX = w * 0.715f
    drawLine(color, Offset(minusX - symbolW, cy), Offset(minusX + symbolW, cy), strokeWidth * 0.42f)
}

@Composable
fun LabInfinityLogo(modifier: Modifier = Modifier, color: Color = Refract.colors.inkPrimary) {
    Canvas(modifier) { drawInfinityGlyph(color, size.width * 0.115f) }
}

@Composable
fun LabCrosshair(
    modifier: Modifier = Modifier,
    color: Color = Refract.colors.acid,
    size: Dp = 18.dp,
) {
    Canvas(modifier.size(size)) {
        val c = Offset(this.size.width / 2f, this.size.height / 2f)
        val r = this.size.minDimension * 0.5f
        drawLine(color.copy(alpha = 0.65f), Offset(0f, c.y), Offset(this.size.width, c.y), 1.dp.toPx())
        drawLine(color.copy(alpha = 0.65f), Offset(c.x, 0f), Offset(c.x, this.size.height), 1.dp.toPx())
        val s = r * 0.44f
        drawRect(color, Offset(c.x - s, c.y - s), Size(s * 2f, s * 2f))
    }
}

@Composable
fun LabCodeBadge(
    code: String,
    label: String,
    modifier: Modifier = Modifier,
    inverted: Boolean = true,
    compact: Boolean = false,
    accent: Boolean = false,
) {
    val c = Refract.colors
    val bg = if (inverted) LabInk else c.paper
    val fg = if (inverted) LabPaper else LabInk
    val shape = RoundedCornerShape(2.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .drawBehind {
                if (inverted) {
                    // Subtle crumpled-slate facets like the black section plates in the video.
                    val facet = Color(0xFF2A2C28).copy(alpha = 0.38f)
                    drawLine(facet, Offset(0f, size.height * 0.18f), Offset(size.width * 0.42f, size.height * 0.56f), 1.dp.toPx())
                    drawLine(facet, Offset(size.width * 0.42f, size.height * 0.56f), Offset(size.width, size.height * 0.08f), 1.dp.toPx())
                    drawLine(facet, Offset(size.width * 0.18f, size.height), Offset(size.width * 0.68f, 0f), 1.dp.toPx())
                    drawLine(facet, Offset(0f, size.height * 0.72f), Offset(size.width * 0.82f, size.height * 0.92f), 1.dp.toPx())
                } else {
                    drawRect(c.glassStroke, style = Stroke(width = 1.dp.toPx()))
                }
                drawRect(
                    color = if (accent) c.amber else c.acid,
                    topLeft = Offset(size.width - 14.dp.toPx(), 6.dp.toPx()),
                    size = Size(4.dp.toPx(), 4.dp.toPx()),
                )
            }
            .padding(horizontal = if (compact) 14.dp else 22.dp, vertical = if (compact) 12.dp else 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        val codeSize = when {
            compact && code.length > 4 -> 25
            compact -> 32
            code.length > 4 -> 42
            else -> 54
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = code.uppercase(),
                fontFamily = LabCondensed,
                fontWeight = FontWeight.Black,
                fontSize = codeSize.sp,
                lineHeight = (codeSize - 3).sp,
                letterSpacing = (-1).sp,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Clip,
            )
            Spacer(Modifier.height(if (compact) 3.dp else 7.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LabInfinityLogo(Modifier.size(width = 18.dp, height = 10.dp), color = fg.copy(alpha = 0.78f))
                Text(
                    text = label.uppercase(),
                    style = Refract.type.monoSmall.copy(fontSize = if (compact) 8.sp else 9.sp, letterSpacing = 0.9.sp),
                    color = fg.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun LabBlackTag(
    text: String,
    modifier: Modifier = Modifier,
    eyebrow: String? = null,
    trailingText: String? = null,
) {
    val c = Refract.colors
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(2.dp))
            .background(LabInk)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        LabInfinityLogo(Modifier.size(width = 26.dp, height = 16.dp), color = LabPaper)
        Column {
            if (!eyebrow.isNullOrBlank()) {
                Text(eyebrow.uppercase(), style = Refract.type.monoSmall, color = LabPaper.copy(alpha = 0.7f), maxLines = 1)
            }
            Text(
                text = text,
                style = Refract.type.title.copy(fontSize = 16.sp, lineHeight = 20.sp),
                color = LabPaper,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (!trailingText.isNullOrBlank()) {
            Spacer(Modifier.width(4.dp))
            Text(trailingText.uppercase(), style = Refract.type.monoSmall, color = c.acid, maxLines = 1)
        }
    }
}

/**
 * Signature STRU section-label reveal measured from the video:
 * left vertical cursor appears -> black bar wipes open in 240 ms -> glyphs reveal over 480 ms.
 * When reduce-motion is active the final frame is rendered immediately.
 */
@Composable
fun LabTypeReveal(
    text: String,
    modifier: Modifier = Modifier,
    cursorColor: Color = Refract.colors.inkPrimary,
    boxColor: Color = LabInk,
    textColor: Color = LabPaper,
    delayMs: Int = 120,
) {
    val motion = Refract.motionEnabled
    val totalMs = (120 + delayMs + RefractMotion.WipeMs + RefractMotion.TypeMs).coerceAtLeast(1)
    val timeline = remember { Animatable(if (motion) 0f else 1f) }

    LaunchedEffect(text, motion, totalMs) {
        if (!motion) {
            timeline.snapTo(1f)
            return@LaunchedEffect
        }
        timeline.snapTo(0f)
        timeline.animateTo(1f, tween(totalMs, easing = LinearEasing))
    }

    val elapsedMs = timeline.value * totalMs
    val cursorAlpha = (elapsedMs / 120f).coerceIn(0f, 1f)
    val wipeStart = 120f + delayMs
    val wipeFraction = RefractMotion.LabSharp.transform(((elapsedMs - wipeStart) / RefractMotion.WipeMs).coerceIn(0f, 1f))
    val typeStart = wipeStart + RefractMotion.WipeMs
    val typeFraction = ((elapsedMs - typeStart) / RefractMotion.TypeMs).coerceIn(0f, 1f)
    val count = (text.length * typeFraction).toInt().coerceIn(0, text.length)
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .width(4.dp)
                .height(32.dp)
                .background(cursorColor.copy(alpha = cursorAlpha)),
        )
        Spacer(Modifier.width(10.dp))
        Box {
            Text(
                text = text.uppercase(),
                style = Refract.type.title.copy(fontSize = 20.sp, lineHeight = 24.sp, letterSpacing = 0.5.sp),
                color = Color.Transparent,
                modifier = Modifier.clearAndSetSemantics {}.padding(horizontal = 12.dp, vertical = 8.dp),
                maxLines = 1,
                softWrap = false,
            )
            Box(
                Modifier
                    .matchParentSize()
                    .drawBehind {
                        drawRect(boxColor, size = Size(size.width * wipeFraction, size.height))
                    },
            )
            Text(
                text = text.take(count).uppercase(),
                style = Refract.type.title.copy(fontSize = 20.sp, lineHeight = 24.sp, letterSpacing = 0.5.sp),
                color = textColor,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
fun LabSectionRule(
    modifier: Modifier = Modifier,
    label: String? = null,
) {
    val c = Refract.colors
    val line = c.inkPrimary.copy(alpha = if (c.isDark) 0.32f else 0.22f)
    Column(modifier) {
        if (!label.isNullOrBlank()) {
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(5.dp).background(c.inkPrimary))
                Spacer(Modifier.width(8.dp))
                Text(label.uppercase(), style = Refract.type.monoSmall, color = c.inkSecondary, maxLines = 1)
            }
        }
        Canvas(Modifier.fillMaxWidth().height(10.dp)) {
            val y = size.height / 2f
            drawLine(line, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
            val step = 12.dp.toPx()
            var x = 0f
            var i = 0
            while (x <= size.width) {
                val h = if (i % 4 == 0) 6.dp.toPx() else 3.dp.toPx()
                drawLine(line, Offset(x, y - h / 2f), Offset(x, y + h / 2f), 1.dp.toPx())
                x += step
                i++
            }
            drawRect(c.acid, Offset(size.width * 0.32f, y - 3.dp.toPx()), Size(6.dp.toPx(), 6.dp.toPx()))
        }
    }
}

@Composable
fun Modifier.labGridBackground(
    gridSize: Dp = 56.dp,
    diagonals: Boolean = false,
    color: Color = Refract.colors.inkPrimary,
): Modifier {
    val gridColor = color.copy(alpha = 0.055f)
    val diagColor = color.copy(alpha = if (diagonals) 0.20f else 0f)
    return drawBehind {
        val step = gridSize.toPx()
        var x = 0f
        while (x <= size.width) {
            drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
            x += step
        }
        var y = 0f
        while (y <= size.height) {
            drawLine(gridColor, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
            y += step
        }
        if (diagonals) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            drawLine(diagColor, Offset(0f, 0f), Offset(cx * 0.72f, cy * 0.72f), 1.dp.toPx())
            drawLine(diagColor, Offset(size.width, 0f), Offset(size.width - cx * 0.72f, cy * 0.72f), 1.dp.toPx())
            drawLine(diagColor, Offset(0f, size.height), Offset(cx * 0.72f, size.height - cy * 0.72f), 1.dp.toPx())
            drawLine(diagColor, Offset(size.width, size.height), Offset(size.width - cx * 0.72f, size.height - cy * 0.72f), 1.dp.toPx())
        }
    }
}

/**
 * Non-blocking route-change motif matching the 31.04s black plate sequence:
 * rapid four-point aperture expansion (160 ms), contraction to a tilted square (320 ms),
 * damped settle and release (720 ms total).
 */
@Composable
fun WarpTransitionOverlay(
    triggerKey: Any?,
    enabled: Boolean = true,
    code: String = "RL",
) {
    var previous by remember { mutableStateOf<Any?>(null) }
    var visible by remember { mutableStateOf(false) }
    val progress = remember { Animatable(1f) }

    LaunchedEffect(triggerKey, enabled) {
        if (!enabled) {
            previous = triggerKey
            visible = false
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        val old = previous
        previous = triggerKey
        if (old == null || old == triggerKey) return@LaunchedEffect
        visible = true
        progress.snapTo(0f)
        progress.animateTo(1f, tween(RefractMotion.WarpMs, easing = LinearEasing))
        visible = false
    }

    if (visible) {
        val p = progress.value
        val scale: Float
        val alpha: Float
        when {
            p < 0.16f -> {
                val t = p / 0.16f
                scale = 0.20f + 1.65f * (1f - (1f - t) * (1f - t) * (1f - t))
                alpha = 1f
            }
            p < 0.50f -> {
                val t = (p - 0.16f) / 0.34f
                scale = 1.85f - 1.55f * (1f - (1f - t) * (1f - t))
                alpha = 1f
            }
            else -> {
                val t = ((p - 0.50f) / 0.50f).coerceIn(0f, 1f)
                scale = (0.30f * (1f - t)).coerceAtLeast(0.001f)
                alpha = if (p < 0.80f) 1f else ((1f - p) / 0.20f).coerceIn(0f, 1f)
            }
        }
        val rotation = if (p < 0.55f) -16f * (1f - (p / 0.55f).coerceAtMost(1f)) else 0f
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) { },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val outer = size.minDimension * 0.85f * scale
                rotate(rotation, pivot = Offset(size.width / 2f, size.height / 2f)) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val r = outer
                    val inner = r * 0.48f
                    val path = Path().apply {
                        moveTo(cx, cy - r)
                        cubicTo(cx + inner * 0.18f, cy - inner * 0.32f, cx + inner * 0.32f, cy - inner * 0.18f, cx + r, cy)
                        cubicTo(cx + inner * 0.32f, cy + inner * 0.18f, cx + inner * 0.18f, cy + inner * 0.32f, cx, cy + r)
                        cubicTo(cx - inner * 0.18f, cy + inner * 0.32f, cx - inner * 0.32f, cy + inner * 0.18f, cx - r, cy)
                        cubicTo(cx - inner * 0.32f, cy - inner * 0.18f, cx - inner * 0.18f, cy - inner * 0.32f, cx, cy - r)
                        close()
                    }
                    val squareMorph = ((p - 0.26f) / 0.20f).coerceIn(0f, 1f)
                    drawPath(path, LabInk.copy(alpha = alpha * (1f - squareMorph)))
                    if (squareMorph > 0f) {
                        val side = outer * 1.45f
                        drawRoundRect(
                            color = LabInk.copy(alpha = alpha * squareMorph),
                            topLeft = Offset(cx - side / 2f, cy - side / 2f),
                            size = Size(side, side),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(side * 0.05f),
                        )
                    }
                }
            }
            Text(
                code.uppercase().take(6),
                fontFamily = LabCondensed,
                fontWeight = FontWeight.Black,
                fontSize = 26.sp,
                color = LabPaper.copy(alpha = alpha.coerceIn(0f, 1f)),
            )
        }
    }
}

@Composable
fun LabArcDial(
    progress: Float,
    modifier: Modifier = Modifier,
    dark: Boolean = false,
) {
    val c = Refract.colors
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val m = w.coerceAtMost(h) * 0.08f
        val arcSize = Size(w - 2 * m, h - 2 * m)
        val topLeft = Offset(m, m)
        val ink = if (dark) LabPaper else LabInk
        drawArc(
            color = ink.copy(alpha = 0.16f),
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = 1.dp.toPx()),
        )
        drawArc(
            color = ink,
            startAngle = -120f,
            sweepAngle = (290f * progress.coerceIn(0f, 1f)).coerceAtLeast(12f),
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round),
        )
        val angleDeg = -120f + 290f * progress.coerceIn(0f, 1f)
        val rad = Math.toRadians(angleDeg.toDouble())
        val rx = w / 2f + (w / 2f - m) * cos(rad).toFloat()
        val ry = h / 2f + (h / 2f - m) * sin(rad).toFloat()
        drawCircle(ink, radius = 5.dp.toPx(), center = Offset(rx, ry))
        drawRect(c.amber, Offset(w * 0.31f, h * 0.31f), Size(4.dp.toPx(), 4.dp.toPx()))
        drawRect(c.amber, Offset(w * 0.66f, h * 0.68f), Size(4.dp.toPx(), 4.dp.toPx()))
    }
}
