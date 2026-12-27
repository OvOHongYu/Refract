package com.refract.study.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.refract.study.designsystem.theme.LocalMotionEnabled
import com.refract.study.designsystem.theme.LocalThemePack
import com.refract.study.designsystem.theme.RefractColors
import com.refract.study.designsystem.theme.ThemePack
import com.refract.study.designsystem.theme.colorsFor
import kotlinx.coroutines.isActive
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

private const val TWO_PI = 6.2831855f

/**
 * Reference atmosphere: warm matte mist, slow vertical light shafts, faint isometric technical
 * guides, sparse micro-squares and crosshairs. No neon aurora, rain streaks or chrome orbs.
 * Frame loop stays throttled to ~30 fps and pauses off-screen or under reduce-motion.
 */
@Composable
fun AmbientField(
    modifier: Modifier = Modifier,
    pack: ThemePack? = null,
    enabled: Boolean? = null,
) {
    val activePack = pack ?: LocalThemePack.current
    val colors = colorsFor(activePack)
    val motion = enabled ?: LocalMotionEnabled.current
    val phase = remember { mutableFloatStateOf(if (motion) 0.12f else 0.34f) }
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(activePack, motion, lifecycleOwner) {
        if (!motion) {
            phase.floatValue = 0.34f
            return@LaunchedEffect
        }
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var last = 0L
            while (isActive) {
                withFrameNanos { frame ->
                    if (last == 0L) last = frame
                    if (frame - last >= 33_000_000L) {
                        phase.floatValue = ((frame / 1_000_000L) % 48_000L) / 48_000f
                        last = frame
                    }
                }
            }
        }
    }

    Canvas(modifier.fillMaxSize()) {
        drawLabAtmosphere(activePack, colors, phase.floatValue)
    }
}

private fun rnd(seed: Int): Float {
    val x = sin(seed * 12.9898f + 4.1414f) * 43758.5453f
    return x - floor(x)
}

private fun DrawScope.drawLabAtmosphere(pack: ThemePack, c: RefractColors, phase: Float) {
    val w = size.width
    val h = size.height
    val dark = pack == ThemePack.OBSIDIAN
    val baseTop = when (pack) {
        ThemePack.MIST -> Color(0xFFEAE8E4)
        ThemePack.PAPER -> Color(0xFFF0EDE6)
        ThemePack.OBSIDIAN -> Color(0xFF141513)
    }
    drawRect(brush = Brush.verticalGradient(listOf(baseTop, c.bgBase, c.bgDepth)))
    val angle = phase * TWO_PI
    val drift = sin(angle)

    // Diffused vertical studio light shafts.
    repeat(7) { i ->
        val cx = w * (0.08f + i * 0.145f) + drift * w * 0.012f * sin(i + 1f)
        val halfW = w * (0.055f + rnd(i + 11) * 0.035f)
        drawRect(
            brush = Brush.horizontalGradient(
                colors = if (dark) {
                    listOf(Color.Transparent, Color.White.copy(alpha = 0.025f), Color.Transparent)
                } else {
                    listOf(Color.Transparent, Color.White.copy(alpha = 0.26f), Color.Transparent)
                },
                startX = cx - halfW,
                endX = cx + halfW,
            ),
        )
    }

    // Subtle isometric archive-plane perspective in the lower third.
    val origin = Offset(w * 0.56f, h * 0.46f)
    val guide = c.inkPrimary.copy(alpha = if (dark) 0.045f else 0.042f)
    repeat(14) { i ->
        val startX = -w * 0.2f + i * w * 0.095f + cos(angle) * 6f
        drawLine(guide, Offset(startX, h), origin, strokeWidth = 1.dp.toPx())
    }
    repeat(6) { i ->
        val y = h * (0.64f + i * i * 0.012f)
        drawLine(guide, Offset(0f, y), Offset(w, y - i * 4.dp.toPx()), strokeWidth = 1.dp.toPx())
    }

    // Very faint technical grid at wide spacing.
    val gridStep = 84.dp.toPx()
    val grid = c.inkPrimary.copy(alpha = if (dark) 0.022f else 0.026f)
    var gx = (w % gridStep) * 0.5f
    while (gx < w) {
        drawLine(grid, Offset(gx, 0f), Offset(gx, h), 1.dp.toPx())
        gx += gridStep
    }
    var gy = (h % gridStep) * 0.5f
    while (gy < h) {
        drawLine(grid, Offset(0f, gy), Offset(w, gy), 1.dp.toPx())
        gy += gridStep
    }

    // Sparse floating micro squares, amber index markers and hairline crosshairs.
    repeat(18) { i ->
        val x = (rnd(i * 5 + 3) * w + sin(angle + i) * 8.dp.toPx()).coerceIn(0f, w)
        val y = (rnd(i * 5 + 7) * h + cos(angle + i * 0.7f) * 8.dp.toPx()).coerceIn(0f, h)
        val s = if (i % 3 == 0) 4.dp.toPx() else 2.5.dp.toPx()
        val markColor = when {
            i % 7 == 0 -> c.amber.copy(alpha = 0.55f)
            i % 4 == 0 -> c.acid.copy(alpha = 0.7f)
            else -> c.inkPrimary.copy(alpha = if (dark) 0.24f else 0.18f)
        }
        drawRect(markColor, topLeft = Offset(x - s / 2f, y - s / 2f), size = Size(s, s))
        if (i % 5 == 0) {
            val line = c.inkPrimary.copy(alpha = if (dark) 0.1f else 0.08f)
            drawLine(line, Offset(x - 10.dp.toPx(), y), Offset(x + 10.dp.toPx(), y), 1.dp.toPx())
            drawLine(line, Offset(x, y - 10.dp.toPx()), Offset(x, y + 10.dp.toPx()), 1.dp.toPx())
        }
    }
}
