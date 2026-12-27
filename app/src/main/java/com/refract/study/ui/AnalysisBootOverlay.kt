package com.refract.study.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.refract.study.designsystem.component.LabInfinityLogo
import com.refract.study.designsystem.theme.LabCondensed
import com.refract.study.designsystem.theme.Refract
import kotlin.math.cos
import kotlin.math.sin

private val BootInk = Color(0xFF0B0C0A)
private val BootPaper = Color(0xFFF5F4F0)

/**
 * Condensed from the reference's 12.2s–17.5s authorization/welcome sequence:
 * expanding orbital arcs -> contracting permission rings -> WELCOME lockup and infinity mark.
 * Total 1680 ms, tap anywhere to skip; omitted entirely when reduce-motion is enabled.
 */
@Composable
fun AnalysisBootOverlay(enabled: Boolean) {
    var visible by remember { mutableStateOf(enabled) }
    val progress = remember { Animatable(0f) }

    LaunchedEffect(enabled) {
        if (!enabled) {
            visible = false
            return@LaunchedEffect
        }
        progress.snapTo(0f)
        progress.animateTo(1f, tween(1680, easing = LinearEasing))
        visible = false
    }

    if (!visible) return
    val p = progress.value
    val bgAlpha = if (p < 0.88f) 1f else ((1f - p) / 0.12f).coerceIn(0f, 1f)
    val ringAlpha = when {
        p < 0.52f -> (p / 0.06f).coerceIn(0f, 1f)
        p < 0.66f -> 1f
        else -> ((0.78f - p) / 0.12f).coerceIn(0f, 1f)
    }
    val expand = when {
        p < 0.32f -> {
            val t = (p / 0.32f).coerceIn(0f, 1f)
            1f - (1f - t) * (1f - t) * (1f - t)
        }
        p < 0.68f -> {
            val t = ((p - 0.32f) / 0.36f).coerceIn(0f, 1f)
            1f - (t * t * (3f - 2f * t))
        }
        else -> 0f
    }
    val welcomeAlpha = when {
        p < 0.46f -> 0f
        p < 0.56f -> ((p - 0.46f) / 0.10f).coerceIn(0f, 1f)
        p < 0.88f -> 1f
        else -> bgAlpha
    }
    val permissionAlpha = when {
        p < 0.06f -> 0f
        p < 0.14f -> (p - 0.06f) / 0.08f
        p < 0.40f -> 1f
        else -> ((0.48f - p) / 0.08f).coerceIn(0f, 1f)
    }
    val c = Refract.colors

    Box(
        Modifier
            .fillMaxSize()
            .background(c.bgBase.copy(alpha = bgAlpha))
            .pointerInput(Unit) {
                detectTapGestures { visible = false }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            if (ringAlpha <= 0f || p >= 0.78f) return@Canvas
            val cx = size.width / 2f
            val cy = size.height / 2f
            val outerR = size.minDimension * (0.08f + 0.52f * expand)
            val innerR = outerR * 0.78f
            val outerArc = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
            drawArc(
                color = BootInk.copy(alpha = ringAlpha * 0.92f),
                startAngle = -135f,
                sweepAngle = 255f,
                useCenter = false,
                topLeft = Offset(cx - outerR, cy - outerR),
                size = Size(outerR * 2f, outerR * 2f),
                style = outerArc,
            )
            drawArc(
                color = Color.White.copy(alpha = ringAlpha * 0.95f),
                startAngle = 105f,
                sweepAngle = 205f,
                useCenter = false,
                topLeft = Offset(cx - innerR, cy - innerR),
                size = Size(innerR * 2f, innerR * 2f),
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
            )
            val endAngle = Math.toRadians((-135f + 255f).toDouble())
            drawCircle(
                color = BootInk.copy(alpha = ringAlpha),
                radius = 6.5.dp.toPx(),
                center = Offset(cx + outerR * cos(endAngle).toFloat(), cy + outerR * sin(endAngle).toFloat()),
            )
            drawCircle(
                color = Color.White.copy(alpha = ringAlpha),
                radius = 4.5.dp.toPx(),
                center = Offset(cx - innerR * 0.86f, cy + innerR * 0.5f),
            )
            drawRect(c.amber.copy(alpha = ringAlpha), Offset(cx - innerR * 0.42f, cy - innerR * 0.36f), Size(5.dp.toPx(), 5.dp.toPx()))
            drawRect(c.amber.copy(alpha = ringAlpha), Offset(cx + innerR * 0.40f, cy + innerR * 0.32f), Size(5.dp.toPx(), 5.dp.toPx()))
        }

        if (permissionAlpha > 0f) {
            Text(
                text = "P E R M I S S I O N   A U T H O R I Z E D",
                style = Refract.type.mono.copy(fontSize = 12.sp, letterSpacing = 1.5.sp),
                color = BootInk.copy(alpha = permissionAlpha),
            )
        }

        if (welcomeAlpha > 0f) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "WELCOME TO",
                    fontFamily = LabCondensed,
                    fontWeight = FontWeight.Black,
                    fontSize = 28.sp,
                    color = BootInk.copy(alpha = welcomeAlpha),
                )
                Spacer(Modifier.height(4.dp))
                Box(
                    Modifier
                        .background(BootInk.copy(alpha = welcomeAlpha), RoundedCornerShape(1.dp))
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                ) {
                    Text(
                        "REFRACT LAB.",
                        fontFamily = LabCondensed,
                        fontWeight = FontWeight.Black,
                        fontSize = 24.sp,
                        letterSpacing = 0.4.sp,
                        color = BootPaper.copy(alpha = welcomeAlpha),
                    )
                }
                Spacer(Modifier.height(18.dp))
                LabInfinityLogo(
                    Modifier.size(width = 92.dp, height = 48.dp),
                    color = BootInk.copy(alpha = welcomeAlpha),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "R E F R A C T   ·   L A B",
                    style = Refract.type.monoSmall.copy(fontSize = 8.sp, letterSpacing = 2.sp),
                    color = BootInk.copy(alpha = welcomeAlpha * 0.75f),
                )
            }
        }
    }
}
