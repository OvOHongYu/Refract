package com.refract.study.designsystem.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.refract.study.designsystem.theme.Refract
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun Waveform(
    modifier: Modifier = Modifier,
    amplitudes: List<Float> = emptyList(),
    progress: Float = 0f,
    active: Boolean = false,
    barColor: Color? = null,
    progressColor: Color? = null,
) {
    val c = Refract.colors
    val idleColor = barColor ?: c.inkTertiary.copy(alpha = 0.45f)
    val playedColor = progressColor ?: c.inkPrimary
    val motion = Refract.motionEnabled
    val phase = if (active && motion) {
        val transition = rememberInfiniteTransition(label = "waveform")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 6.2831855f,
            animationSpec = infiniteRepeatable(tween(960, easing = LinearEasing)),
            label = "waveform-phase",
        )
        value
    } else {
        0f
    }
    Canvas(modifier) {
        val barWidth = 2.dp.toPx()
        val gap = 4.dp.toPx()
        val step = barWidth + gap
        val count = (size.width / step).toInt().coerceAtLeast(6)
        val centerY = size.height / 2f
        val maxHalf = size.height / 2f
        val clampedProgress = progress.coerceIn(0f, 1f)
        val activeIndex = (count * clampedProgress).toInt().coerceIn(0, count - 1)
        for (i in 0 until count) {
            val base = if (amplitudes.isNotEmpty()) {
                amplitudes[(i * amplitudes.size / count).coerceIn(0, amplitudes.lastIndex)]
            } else {
                val p = i * 0.63f
                (0.22f + 0.58f * abs(sin(p * 1.7f)) + 0.2f * abs(sin(p * 0.43f + 1.2f))).coerceIn(0.12f, 1f)
            }
            val live = if (active) 0.75f + 0.25f * abs(sin(phase + i * 0.55f)) else 1f
            val half = (base.coerceIn(0.05f, 1f) * maxHalf * live).coerceAtLeast(1.5.dp.toPx())
            val x = i * step + (size.width - count * step) / 2f
            val color = when {
                active && i == activeIndex -> c.amber
                (i + 0.5f) / count <= clampedProgress -> playedColor
                else -> idleColor
            }
            drawRect(color = color, topLeft = Offset(x, centerY - half), size = Size(barWidth, half * 2f))
        }
    }
}
