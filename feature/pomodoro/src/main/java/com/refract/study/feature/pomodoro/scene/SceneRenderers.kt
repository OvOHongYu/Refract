package com.refract.study.feature.pomodoro.scene

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.webkit.WebViewAssetLoader
import com.refract.study.core.model.BuiltInScenes
import com.refract.study.core.model.PomodoroScene
import com.refract.study.core.model.SceneKind
import com.refract.study.core.model.SceneMotion
import com.refract.study.designsystem.component.PrismSpinner
import com.refract.study.designsystem.theme.LabCondensed
import com.refract.study.designsystem.theme.Refract
import com.refract.study.designsystem.theme.RefractColors
import kotlinx.coroutines.isActive
import java.io.ByteArrayInputStream
import java.io.File
import java.net.URLEncoder
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin

private const val TWO_PI_F = 6.2831855f

private val LabInk = Color(0xFF0B0C0A)
private val LabPaper = Color(0xFFF5F4F0)
private val LabIvory = Color(0xFFF6F5F0)
private val LabFogTop = Color(0xFFEDECE7)
private val LabFogMid = Color(0xFFE5E3DF)
private val LabFogBottom = Color(0xFFD5D2CB)
private val LabWarmShadow = Color(0xFF7C766B)

// Perspective colonnade constants (zero per-frame allocations).
private val COL_ROW_SCALES = floatArrayOf(0.20f, 0.36f, 0.54f, 0.76f, 1.0f)

private class SceneDrawCache {
    val path: Path = Path()
    val hexPath: Path = Path()
    val proj: FloatArray = FloatArray(48)
    val order: IntArray = IntArray(12)
}

// Cyclohexane-chair molecular lattice: 6 ring atoms + 6 axial/equatorial substituents.
private val MOLECULE_COORDS = run {
    val arr = FloatArray(36)
    for (i in 0 until 6) {
        val a = (i * 60.0 * Math.PI / 180.0).toFloat()
        val up = i % 2 == 0
        val ry = if (up) 0.34f else -0.34f
        val sy = if (up) -1.02f else 1.02f
        arr[i * 3] = cos(a)
        arr[i * 3 + 1] = ry
        arr[i * 3 + 2] = sin(a)
        arr[(i + 6) * 3] = cos(a) * 1.66f
        arr[(i + 6) * 3 + 1] = sy
        arr[(i + 6) * 3 + 2] = sin(a) * 1.66f
    }
    arr
}

private val MOLECULE_BONDS = run {
    val list = ArrayList<Int>(24)
    for (i in 0 until 6) {
        list.add(i)
        list.add((i + 1) % 6)
        list.add(i)
        list.add(i + 6)
    }
    list.toIntArray()
}

private val MOLECULE_RADII = FloatArray(12) { if (it < 6) 1f else 0.64f }

// ---------------------------------------------------------------------------- built-in scenes

private class SceneLabels(
    val microHeader: TextLayoutResult,
    val colCode: TextLayoutResult,
    val colGhost: TextLayoutResult,
    val permTitle: TextLayoutResult,
    val permSub: TextLayoutResult,
    val orbGhost: TextLayoutResult,
    val molCode: TextLayoutResult,
    val molBar: TextLayoutResult,
    val darkCode: TextLayoutResult,
    val darkMicro: TextLayoutResult,
    val darkBar: TextLayoutResult,
    val darkGhost: TextLayoutResult,
)

@Composable
fun BuiltInSceneRenderer(
    sceneId: String,
    motionMode: SceneMotion,
    modifier: Modifier = Modifier,
) {
    val motion = Refract.motionEnabled
    val colors = Refract.colors
    val motionAllowed = motion && motionMode != SceneMotion.OFF
    val phase = remember { mutableFloatStateOf(0.18f) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val textMeasurer = rememberTextMeasurer()
    val cache = remember { SceneDrawCache() }

    val labels = remember(textMeasurer) {
        val ink = LabInk
        val paper = LabPaper
        fun mono(text: String, size: Float, color: Color, bold: Boolean = false) = textMeasurer.measure(
            text = AnnotatedString(text),
            style = TextStyle(
                fontFamily = FontFamily.Monospace,
                fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
                fontSize = size.sp,
                color = color,
                letterSpacing = 0.8.sp,
            ),
            maxLines = 1,
            softWrap = false,
        )
        SceneLabels(
            microHeader = mono("REFRACT LAB  /  SYNTHESIZE FOCUS", 10f, ink.copy(alpha = 0.62f)),
            colCode = mono("COLONNADE 02  //  CERAMIC SLABS", 9f, ink.copy(alpha = 0.56f)),
            colGhost = textMeasurer.measure(
                text = AnnotatedString("02"),
                style = TextStyle(fontFamily = LabCondensed, fontWeight = FontWeight.Black, fontSize = 108.sp, color = ink.copy(alpha = 0.07f)),
                maxLines = 1,
                softWrap = false,
            ),
            permTitle = mono("PERMISSION AUTHORIZED", 11f, paper, bold = true),
            permSub = mono("RL-AUTH 0x2F  //  ACCESS GRANTED", 9f, ink.copy(alpha = 0.64f)),
            orbGhost = textMeasurer.measure(
                text = AnnotatedString("AUTH"),
                style = TextStyle(fontFamily = LabCondensed, fontWeight = FontWeight.Black, fontSize = 96.sp, color = ink.copy(alpha = 0.055f)),
                maxLines = 1,
                softWrap = false,
            ),
            molCode = mono("STRUCTURE  /  GLASS LATTICE 03", 9f, ink.copy(alpha = 0.62f)),
            molBar = mono("BOND INDEX  ·  STABLE", 9f, ink.copy(alpha = 0.68f)),
            darkCode = mono("DARK MONITOR  //  OBS-04", 9f, paper.copy(alpha = 0.76f)),
            darkMicro = mono("REFRACT LAB  /  SYNTHESIZE FOCUS", 10f, paper.copy(alpha = 0.64f)),
            darkBar = mono("SIGNAL LOCK  100%", 9f, paper.copy(alpha = 0.66f)),
            darkGhost = textMeasurer.measure(
                text = AnnotatedString("04"),
                style = TextStyle(fontFamily = LabCondensed, fontWeight = FontWeight.Black, fontSize = 108.sp, color = paper.copy(alpha = 0.07f)),
                maxLines = 1,
                softWrap = false,
            ),
        )
    }

    LaunchedEffect(sceneId, motionAllowed, motionMode, lifecycleOwner) {
        if (!motionAllowed) {
            phase.floatValue = 0.31f
            return@LaunchedEffect
        }
        val speed = if (motionMode == SceneMotion.BALANCED) 0.55f else 1f
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var last = 0L
            while (isActive) {
                withFrameNanos { frame ->
                    if (last == 0L) last = frame
                    if (frame - last >= 33_000_000L) {
                        phase.floatValue = (((frame / 1_000_000L) % 72_000L) / 72_000f * speed + 0.08f) % 1f
                        last = frame
                    }
                }
            }
        }
    }

    Canvas(modifier.fillMaxSize()) {
        val p = phase.floatValue
        when (sceneId) {
            BuiltInScenes.PRISM -> drawPrismScene(p, labels, colors, cache)
            BuiltInScenes.PAPER -> drawPaperScene(p, labels, colors)
            BuiltInScenes.OBSIDIAN -> drawObsidianScene(p, labels, colors)
            else -> drawGlassOrbsScene(p, labels, colors, cache)
        }
    }
}

private fun rnd(seed: Int): Float {
    val x = sin(seed * 12.9898f + 3.1717f) * 43758.5453f
    return x - floor(x)
}

private fun DrawScope.drawCrosshairMark(center: Offset, arm: Float, color: Color) {
    val sw = 1.dp.toPx()
    drawLine(color, Offset(center.x - arm, center.y), Offset(center.x + arm, center.y), strokeWidth = sw)
    drawLine(color, Offset(center.x, center.y - arm), Offset(center.x, center.y + arm), strokeWidth = sw)
    val s = 3.dp.toPx()
    drawRect(color, Offset(center.x - s / 2f, center.y - s / 2f), Size(s, s))
}

private fun DrawScope.drawSquareGrid(stepDp: Float, color: Color) {
    val step = stepDp.dp.toPx()
    val sw = 1.dp.toPx()
    var x = 0f
    while (x <= size.width) {
        drawLine(color, Offset(x, 0f), Offset(x, size.height), strokeWidth = sw)
        x += step
    }
    var y = 0f
    while (y <= size.height) {
        drawLine(color, Offset(0f, y), Offset(size.width, y), strokeWidth = sw)
        y += step
    }
}

private fun DrawScope.drawCornerBrackets(color: Color, insetDp: Float, armDp: Float) {
    val i = insetDp.dp.toPx()
    val arm = armDp.dp.toPx()
    val sw = 1.dp.toPx()
    val w = size.width
    val h = size.height
    drawLine(color, Offset(i, i), Offset(i + arm, i), sw)
    drawLine(color, Offset(i, i), Offset(i, i + arm), sw)
    drawLine(color, Offset(w - i - arm, i), Offset(w - i, i), sw)
    drawLine(color, Offset(w - i, i), Offset(w - i, i + arm), sw)
    drawLine(color, Offset(i, h - i), Offset(i + arm, h - i), sw)
    drawLine(color, Offset(i, h - i - arm), Offset(i, h - i), sw)
    drawLine(color, Offset(w - i - arm, h - i), Offset(w - i, h - i), sw)
    drawLine(color, Offset(w - i, h - i - arm), Offset(w - i, h - i), sw)
}

private fun DrawScope.drawSquareCentered(color: Color, center: Offset, side: Float) {
    drawRect(color, Offset(center.x - side / 2f, center.y - side / 2f), Size(side, side))
}

// 1) PRISM slot -> warm matte fog / milky ceramic colonnade & cascading archive slabs.
private fun DrawScope.drawPrismScene(phase: Float, labels: SceneLabels, c: RefractColors, cache: SceneDrawCache) {
    val w = size.width
    val h = size.height
    val angle = phase * TWO_PI_F
    drawRect(Brush.verticalGradient(listOf(LabFogTop, LabFogMid, LabFogBottom)))

    drawSquareGrid(56f, LabInk.copy(alpha = 0.032f))
    val vpX = w * (0.5f + 0.016f * sin(angle))
    val vpY = h * 0.40f

    // Diffused warm mist pool around the vanishing point.
    drawCircle(
        brush = Brush.radialGradient(
            listOf(LabPaper.copy(alpha = 0.85f), LabPaper.copy(alpha = 0.35f), Color.Transparent),
            center = Offset(vpX, vpY),
            radius = w * 0.30f,
        ),
        radius = w * 0.30f,
        center = Offset(vpX, vpY),
    )

    // Perspective floor guides converging on the vanishing point.
    val guide = LabInk.copy(alpha = 0.07f)
    for (i in -8..8) {
        val startX = vpX + i * w * 0.12f
        drawLine(guide, Offset(vpX + (startX - vpX) * 0.12f, vpY), Offset(startX, h), strokeWidth = 1.dp.toPx())
    }
    for (i in 1..6) {
        val t = i / 6f
        val y = vpY + (h - vpY) * t * t
        drawLine(LabInk.copy(alpha = 0.05f), Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
    }
    drawLine(LabInk.copy(alpha = 0.14f), Offset(0f, vpY), Offset(w, vpY), strokeWidth = 1.dp.toPx())

    // Ghost chapter index in upper open mist.
    drawText(labels.colGhost, topLeft = Offset((w - labels.colGhost.size.width - 28.dp.toPx()).coerceAtLeast(0f), h * 0.07f))

    // Perspective colonnade: two banks receding toward vp, drawn far-to-near.
    val sw = 1.dp.toPx()
    for (row in 0 until 5) {
        val s = COL_ROW_SCALES[row]
        val gy = vpY + h * 0.55f * s
        val pillarW = w * 0.068f * s
        val innerGap = w * 0.13f * s
        for (bank in 0 until 2) {
            val side = if (bank == 0) -1 else 1
            for (k in 0 until 4) {
                val innerX = vpX + side * (innerGap + k * (pillarW + w * 0.022f * s))
                val outerX = innerX + side * pillarW
                val xLeft = min(innerX, outerX)
                val xRight = maxOf(innerX, outerX)
                val pillarH = h * 0.80f * s * (0.97f + 0.03f * rnd(row * 31 + k * 7 + if (side < 0) 3 else 19))
                val topY = gy - pillarH

                // Soft warm contact shadow cast onto the floor.
                val shX = side * pillarW * 0.32f
                val shY = (gy - vpY) * 0.08f + 3.dp.toPx()
                val shadowBottom = (gy + shY).coerceAtMost(h)
                cache.path.rewind()
                cache.path.moveTo(xLeft, gy)
                cache.path.lineTo(xRight, gy)
                cache.path.lineTo(xRight + shX, shadowBottom)
                cache.path.lineTo(xLeft + shX, shadowBottom)
                cache.path.close()
                drawPath(cache.path, LabWarmShadow.copy(alpha = 0.15f))

                // Back corners contracted toward the vanishing point (true 1-point depth).
                val bxLeft = xLeft + (vpX - xLeft) * 0.13f
                val bxRight = xRight + (vpX - xRight) * 0.13f
                val bTopY = topY + (vpY - topY) * 0.13f
                val bGy = gy + (vpY - gy) * 0.13f

                // Corridor-facing side plane (warm ceramic shade).
                cache.path.rewind()
                if (side < 0) {
                    cache.path.moveTo(xRight, topY)
                    cache.path.lineTo(bxRight, bTopY)
                    cache.path.lineTo(bxRight, bGy)
                    cache.path.lineTo(xRight, gy)
                } else {
                    cache.path.moveTo(xLeft, topY)
                    cache.path.lineTo(bxLeft, bTopY)
                    cache.path.lineTo(bxLeft, bGy)
                    cache.path.lineTo(xLeft, gy)
                }
                cache.path.close()
                drawPath(cache.path, Color(0xFFCFCBC2))

                // Top plane (brightest ivory).
                cache.path.rewind()
                cache.path.moveTo(xLeft, topY)
                cache.path.lineTo(xRight, topY)
                cache.path.lineTo(bxRight, bTopY)
                cache.path.lineTo(bxLeft, bTopY)
                cache.path.close()
                drawPath(cache.path, Color(0xFFFCFBF8))

                // Milky front face with a soft side falloff strip.
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = if (side < 0) listOf(Color(0xFFE2DFD7), LabIvory, Color(0xFFFBFAF6))
                        else listOf(Color(0xFFFBFAF6), LabIvory, Color(0xFFDCD9D0)),
                        startX = xLeft,
                        endX = xRight,
                    ),
                    topLeft = Offset(xLeft, topY),
                    size = Size(pillarW, gy - topY),
                )

                // Hairline architectural definition.
                val edge = LabInk.copy(alpha = 0.16f)
                drawLine(edge, Offset(xLeft, topY), Offset(xRight, topY), strokeWidth = sw)
                drawLine(edge, Offset(xLeft, topY), Offset(xLeft, gy), strokeWidth = sw)
                drawLine(edge, Offset(xRight, topY), Offset(xRight, gy), strokeWidth = sw)

                // Sparingly placed warm amber rim light + tiny amber square on inner edge.
                if ((row + k) % 2 == 0) {
                    val rimX = innerX
                    drawLine(c.amber.copy(alpha = 0.62f), Offset(rimX, topY + pillarH * 0.08f), Offset(rimX, topY + pillarH * 0.34f), strokeWidth = 1.6.dp.toPx())
                    drawSquareCentered(c.amber.copy(alpha = 0.85f), Offset(rimX, topY + pillarH * 0.36f), 3.5.dp.toPx())
                }
            }
        }
    }

    // Cascading milky archive plates in the lower-left (video 20.5–25s motif).
    val plate = min(w, h) * 0.125f
    for (i in 5 downTo 0) {
        val px = w * 0.045f + i * plate * 0.16f
        val py = h * 0.70f + i * plate * 0.065f
        drawRect(LabWarmShadow.copy(alpha = 0.14f), Offset(px + 4.dp.toPx(), py + 5.dp.toPx()), Size(plate, plate * 0.72f))
        drawRect(LabIvory, Offset(px, py), Size(plate, plate * 0.72f))
        drawRect(LabInk.copy(alpha = 0.24f), Offset(px, py), Size(plate, plate * 0.72f), style = Stroke(width = sw))
        drawRect(c.amber, Offset(px + 8.dp.toPx(), py + 8.dp.toPx()), Size(3.dp.toPx(), 3.dp.toPx()))
    }

    // Hairline datum rail with a single signal-lime square marker.
    val railY = h * 0.205f
    val railStart = w * 0.06f
    val railEnd = w * 0.30f
    drawLine(LabInk.copy(alpha = 0.22f), Offset(railStart, railY), Offset(railEnd, railY), strokeWidth = sw)
    val markerT = ((phase * 1.4f) % 1f)
    drawSquareCentered(c.acid, Offset(railStart + (railEnd - railStart) * markerT, railY), 6.dp.toPx())

    drawText(labels.microHeader, topLeft = Offset(w * 0.06f, h * 0.135f))
    drawText(labels.colCode, topLeft = Offset(w * 0.06f, h * 0.158f))

    drawCrosshairMark(Offset(w * 0.88f, h * 0.16f), 10.dp.toPx(), LabInk.copy(alpha = 0.36f))
    drawCrosshairMark(Offset(w * 0.80f, h * 0.84f), 9.dp.toPx(), LabInk.copy(alpha = 0.30f))
    drawCornerBrackets(LabInk.copy(alpha = 0.22f), insetDp = 18f, armDp = 14f)
}

// 2) PAPER slot -> orbital permission ring on warm matte paper.
private fun DrawScope.drawPaperScene(phase: Float, labels: SceneLabels, c: RefractColors) {
    val w = size.width
    val h = size.height
    val angle = phase * TWO_PI_F
    drawRect(Brush.verticalGradient(listOf(Color(0xFFF0EEE9), LabFogMid, Color(0xFFDAD7D0))))
    drawSquareGrid(44f, LabInk.copy(alpha = 0.042f))

    val cx = w * 0.5f
    val cy = h * 0.50f
    val baseR = min(w, h) * 0.37f
    val r1 = baseR * 0.50f
    val r2 = baseR * 0.68f
    val r3 = baseR * 0.86f
    val r4 = baseR
    val sw = 1.dp.toPx()

    // Hairline axes.
    drawLine(LabInk.copy(alpha = 0.12f), Offset(cx - baseR * 1.24f, cy), Offset(cx + baseR * 1.24f, cy), strokeWidth = sw)
    drawLine(LabInk.copy(alpha = 0.12f), Offset(cx, (cy - baseR * 1.20f).coerceAtLeast(0f)), Offset(cx, (cy + baseR * 1.20f).coerceAtMost(h)), strokeWidth = sw)

    // Ghost word behind arcs.
    drawText(labels.orbGhost, topLeft = Offset((w - labels.orbGhost.size.width - 30.dp.toPx()).coerceAtLeast(0f), h * 0.08f))

    // Concentric hairline tracks.
    for (r in listOf(r1, r2, r3, r4)) {
        drawCircle(LabInk.copy(alpha = 0.17f), radius = r, center = Offset(cx, cy), style = Stroke(width = sw))
    }

    // Radial tick ring.
    val ticks = 72
    for (i in 0 until ticks) {
        val a = i * (2f * Math.PI.toFloat() / ticks)
        val major = i % 6 == 0
        val len = if (major) 9.dp.toPx() else 4.5.dp.toPx()
        val rOuter = r3 + 4.dp.toPx()
        drawLine(
            color = LabInk.copy(alpha = if (major) 0.38f else 0.20f),
            start = Offset(cx + cos(a) * (rOuter - len), cy + sin(a) * (rOuter - len)),
            end = Offset(cx + cos(a) * rOuter, cy + sin(a) * rOuter),
            strokeWidth = sw,
            cap = StrokeCap.Butt,
        )
    }

    val topLeftFor: (Float) -> Offset = { r -> Offset(cx - r, cy - r) }
    val sizeFor: (Float) -> Size = { r -> Size(r * 2f, r * 2f) }

    // Crisp white milky arcs + black technical arcs.
    drawArc(
        color = Color.White.copy(alpha = 0.95f),
        startAngle = -95f + phase * 120f,
        sweepAngle = 118f,
        useCenter = false,
        topLeft = topLeftFor(r4 - 4.dp.toPx()),
        size = sizeFor(r4 - 4.dp.toPx()),
        style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Butt),
    )
    drawArc(
        color = Color.White.copy(alpha = 0.92f),
        startAngle = 60f - phase * 160f,
        sweepAngle = 72f,
        useCenter = false,
        topLeft = topLeftFor(r2),
        size = sizeFor(r2),
        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Butt),
    )
    drawArc(
        color = LabInk,
        startAngle = -90f + phase * 360f,
        sweepAngle = 245f,
        useCenter = false,
        topLeft = topLeftFor(r4),
        size = sizeFor(r4),
        style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Butt),
    )
    drawArc(
        color = LabInk.copy(alpha = 0.85f),
        startAngle = 140f - phase * 260f,
        sweepAngle = 86f,
        useCenter = false,
        topLeft = topLeftFor(r3),
        size = sizeFor(r3),
        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Butt),
    )
    drawArc(
        color = LabInk,
        startAngle = 20f + phase * 220f,
        sweepAngle = 64f,
        useCenter = false,
        topLeft = topLeftFor(r1),
        size = sizeFor(r1),
        style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Butt),
    )

    // Black endpoint dot with a crisp white collar on the primary arc.
    val endDeg = -90f + phase * 360f + 245f
    val endRad = Math.toRadians(endDeg.toDouble())
    val endCenter = Offset((cx + cos(endRad).toFloat() * r4), (cy + sin(endRad).toFloat() * r4))
    drawCircle(Color.White, radius = 10.dp.toPx(), center = endCenter)
    drawCircle(LabInk, radius = 7.dp.toPx(), center = endCenter)

    // Two amber satellite squares on independent radii.
    val a1 = Math.toRadians((endDeg - 68f).toDouble())
    val a2 = Math.toRadians((endDeg - 168f).toDouble())
    drawSquareCentered(c.amber, Offset(cx + cos(a1).toFloat() * r3, cy + sin(a1).toFloat() * r3), 7.dp.toPx())
    drawSquareCentered(c.amber, Offset(cx + cos(a2).toFloat() * r1, cy + sin(a2).toFloat() * r1), 5.5.dp.toPx())

    // Signal-lime position square on inner track.
    drawSquareCentered(c.acid, Offset(cx, cy - r2), 6.dp.toPx())

    // Central crisp black nameplate with lime tick + permission label.
    val padH = 20.dp.toPx()
    val padStart = 28.dp.toPx()
    val boxW = labels.permTitle.size.width + padStart + padH
    val boxH = 42.dp.toPx()
    val boxTopLeft = Offset(cx - boxW / 2f, cy - boxH / 2f)
    drawRect(LabInk, boxTopLeft, Size(boxW, boxH))
    drawSquareCentered(c.acid, Offset(boxTopLeft.x + 14.dp.toPx(), cy), 5.dp.toPx())
    drawText(labels.permTitle, topLeft = Offset(boxTopLeft.x + padStart, cy - labels.permTitle.size.height / 2f))
    drawText(labels.permSub, topLeft = Offset(cx - labels.permSub.size.width / 2f, boxTopLeft.y + boxH + 10.dp.toPx()))

    drawText(labels.microHeader, topLeft = Offset(w * 0.055f, h * 0.135f))
    drawCrosshairMark(Offset(cx - r4, cy), 9.dp.toPx(), LabInk.copy(alpha = 0.45f))
    drawCrosshairMark(Offset(cx + r4, cy), 9.dp.toPx(), LabInk.copy(alpha = 0.45f))
    drawCrosshairMark(Offset(w * 0.14f, h * 0.82f), 10.dp.toPx(), LabInk.copy(alpha = 0.34f))
    drawCornerBrackets(LabInk.copy(alpha = 0.26f), insetDp = 18f, armDp = 14f)
}

// 3) GLASS slot (default) -> structural milky glass molecule on warm white panel (video 71–80s).
private fun DrawScope.drawGlassOrbsScene(phase: Float, labels: SceneLabels, c: RefractColors, cache: SceneDrawCache) {
    val w = size.width
    val h = size.height
    val angle = phase * TWO_PI_F
    drawRect(Brush.verticalGradient(listOf(Color(0xFFF3F1EC), LabPaper, Color(0xFFE8E6E0), Color(0xFFDFDDD6))))

    // Diffused studio light on panel.
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color.White.copy(alpha = 0.72f), Color.White.copy(alpha = 0.18f), Color.Transparent),
            center = Offset(w * 0.44f, h * 0.38f),
            radius = min(w, h) * 0.56f,
        ),
        radius = min(w, h) * 0.56f,
        center = Offset(w * 0.44f, h * 0.38f),
    )

    drawSquareGrid(52f, LabInk.copy(alpha = 0.032f))

    // Fine hex micro pattern inside a bounded technical backdrop panel (reused Path, single draw call).
    val panelLeft = w * 0.14f
    val panelTop = h * 0.20f
    val panelW = w * 0.72f
    val panelH = h * 0.56f
    val hexPath = cache.hexPath
    hexPath.rewind()
    val hexR = 26.dp.toPx()
    val dx = hexR * 1.5f
    val dy = hexR * 1.73205f
    val maxCols = minOf(16, (panelW / dx).toInt() + 1)
    val maxRows = minOf(12, (panelH / dy).toInt() + 1)
    for (col in 0 until maxCols) {
        val cx0 = panelLeft + col * dx
        val offsetY = if (col % 2 == 0) 0f else dy * 0.5f
        for (row in 0 until maxRows) {
            val cy0 = panelTop + row * dy + offsetY
            if (cy0 + hexR > panelTop + panelH) continue
            for (k in 0..6) {
                val a = k * (Math.PI.toFloat() / 3f)
                val vx = cx0 + cos(a) * hexR
                val vy = cy0 + sin(a) * hexR
                if (k == 0) hexPath.moveTo(vx, vy) else hexPath.lineTo(vx, vy)
            }
        }
    }
    drawPath(hexPath, color = LabInk.copy(alpha = 0.042f), style = Stroke(width = 1.dp.toPx()))
    drawRect(LabInk.copy(alpha = 0.07f), Offset(panelLeft, panelTop), Size(panelW, panelH), style = Stroke(width = 1.dp.toPx()))

    // Project 3D molecular lattice (rotate around Y + gentle X tilt).
    val rotY = phase * TWO_PI_F * 1.35f + 0.45f
    val rotX = 0.44f + 0.10f * sin(angle)
    val cosY = cos(rotY)
    val sinY = sin(rotY)
    val cosX = cos(rotX)
    val sinX = sin(rotX)

    val mScale = min(w, h) * 0.168f
    val cx = w * 0.5f
    val cy = h * 0.48f
    val fov = 4.2f

    val proj = cache.proj // x, y, z, r per node (cached across frames)
    val order = cache.order
    for (i in 0 until 12) order[i] = i

    for (i in 0 until 12) {
        val x0 = MOLECULE_COORDS[i * 3]
        val y0 = MOLECULE_COORDS[i * 3 + 1]
        val z0 = MOLECULE_COORDS[i * 3 + 2]
        val x1 = x0 * cosY + z0 * sinY
        val z1 = -x0 * sinY + z0 * cosY
        val y2 = y0 * cosX - z1 * sinX
        val z2 = y0 * sinX + z1 * cosX
        val persp = fov / (fov + z2)
        proj[i * 4] = cx + x1 * mScale * persp
        proj[i * 4 + 1] = cy + y2 * mScale * persp
        proj[i * 4 + 2] = z2
        proj[i * 4 + 3] = min(w, h) * 0.056f * MOLECULE_RADII[i] * persp
    }

    // Insertion sort back-to-front (larger z is farther away).
    for (i in 1 until 12) {
        val key = order[i]
        val keyZ = proj[key * 4 + 2]
        var j = i - 1
        while (j >= 0 && proj[order[j] * 4 + 2] < keyZ) {
            order[j + 1] = order[j]
            j--
        }
        order[j + 1] = key
    }

    // Metallic connecting rods (layered strokes for brushed metal).
    for (b in MOLECULE_BONDS.indices step 2) {
        val aIdx = MOLECULE_BONDS[b]
        val bIdx = MOLECULE_BONDS[b + 1]
        val ax = proj[aIdx * 4]
        val ay = proj[aIdx * 4 + 1]
        val bx = proj[bIdx * 4]
        val by = proj[bIdx * 4 + 1]
        val avgZ = (proj[aIdx * 4 + 2] + proj[bIdx * 4 + 2]) * 0.5f
        val rodW = (min(w, h) * 0.011f * (fov / (fov + avgZ))).coerceAtLeast(2.dp.toPx())
        val a = Offset(ax, ay)
        val end = Offset(bx, by)
        drawLine(Color(0xFF5E5B54).copy(alpha = 0.28f), a, end, strokeWidth = rodW * 1.38f, cap = StrokeCap.Butt)
        drawLine(Color(0xFFB6B3AB), a, end, strokeWidth = rodW, cap = StrokeCap.Butt)
        drawLine(Color.White.copy(alpha = 0.92f), Offset(ax - rodW * 0.16f, ay - rodW * 0.16f), Offset(bx - rodW * 0.16f, by - rodW * 0.16f), strokeWidth = rodW * 0.34f, cap = StrokeCap.Butt)
    }

    // Translucent milky glass spheres back-to-front.
    for (idx in order) {
        val px = proj[idx * 4]
        val py = proj[idx * 4 + 1]
        val r = proj[idx * 4 + 3].coerceAtLeast(4.dp.toPx())
        val center = Offset(px, py)
        val highlight = Offset(px - r * 0.32f, py - r * 0.36f)

        // Soft warm contact shadow behind sphere.
        drawCircle(LabWarmShadow.copy(alpha = 0.10f), radius = r * 1.04f, center = Offset(px + r * 0.08f, py + r * 0.14f))
        // Milky translucent body with rim bounce.
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFFFFFFFF),
                    0.30f to Color(0xFFFAF9F5),
                    0.64f to Color(0xFFD9D7D0),
                    0.88f to Color(0xFFB9B6AE),
                    1.00f to Color(0xFFECEAE4),
                ),
                center = highlight,
                radius = r * 1.72f,
            ),
            radius = r,
            center = center,
        )
        // Crisp lab-glass hairline rim.
        drawCircle(LabInk.copy(alpha = 0.22f), radius = r, center = center, style = Stroke(width = 1.dp.toPx()))
        // Soft radial specular highlights.
        drawCircle(Color.White.copy(alpha = 0.82f), radius = r * 0.20f, center = highlight)
        drawCircle(Color.White.copy(alpha = 0.55f), radius = r * 0.09f, center = Offset(px + r * 0.34f, py + r * 0.38f))
    }

    // Tiny amber satellite squares tracking two outer substituent atoms.
    val s0 = 5.dp.toPx()
    drawSquareCentered(c.amber, Offset(proj[6 * 4] + proj[6 * 4 + 3] + 10.dp.toPx(), proj[6 * 4 + 1] - 8.dp.toPx()), s0)
    drawSquareCentered(c.amber, Offset(proj[9 * 4] - proj[9 * 4 + 3] - 10.dp.toPx(), proj[9 * 4 + 1] + 6.dp.toPx()), s0 * 0.85f)

    // Tiny signal-lime progress bar on hairline track (bottom-center, clear of HUD dock).
    val barW = min(w * 0.34f, 210.dp.toPx())
    val barH = 4.dp.toPx()
    val barLeft = cx - barW / 2f
    val barTop = h * 0.84f
    drawRect(LabInk.copy(alpha = 0.22f), Offset(barLeft, barTop), Size(barW, barH), style = Stroke(width = 1.dp.toPx()))
    val fillFrac = 0.62f + 0.10f * sin(angle * 2f)
    drawRect(c.acid, Offset(barLeft + 1.dp.toPx(), barTop + 1.dp.toPx()), Size((barW - 2.dp.toPx()) * fillFrac, barH - 2.dp.toPx()))
    drawRect(LabInk, Offset(barLeft + barW * fillFrac, barTop - 3.dp.toPx()), Size(2.dp.toPx(), barH + 6.dp.toPx()))
    drawText(labels.molBar, topLeft = Offset(cx - labels.molBar.size.width / 2f, barTop + 9.dp.toPx()))

    drawText(labels.microHeader, topLeft = Offset(w * 0.055f, h * 0.135f))
    drawText(labels.molCode, topLeft = Offset(w * 0.055f, h * 0.158f))
    drawCrosshairMark(Offset(panelLeft, panelTop), 9.dp.toPx(), LabInk.copy(alpha = 0.36f))
    drawCrosshairMark(Offset(panelLeft + panelW, panelTop + panelH), 9.dp.toPx(), LabInk.copy(alpha = 0.36f))
    drawCornerBrackets(LabInk.copy(alpha = 0.22f), insetDp = 18f, armDp = 14f)
}

// 4) OBSIDIAN slot -> dark monitor analysis field: crisp black plates and off-white hairlines, no neon.
private fun DrawScope.drawObsidianScene(phase: Float, labels: SceneLabels, c: RefractColors) {
    val w = size.width
    val h = size.height
    val offWhite = Color(0xFFECEAE4)
    drawRect(Brush.verticalGradient(listOf(LabInk, Color(0xFF121310), Color(0xFF191A17))))
    drawSquareGrid(56f, offWhite.copy(alpha = 0.042f))

    val cx = w * 0.5f
    val cy = h * 0.5f
    val baseR = min(w, h) * 0.33f
    val breathe = 1f + 0.014f * sin(phase * TWO_PI_F)

    // Receding off-white structural frames.
    for (i in 0 until 5) {
        val s = (0.24f + i * 0.2f) * breathe
        val fw = w * 0.86f * s
        val fh = h * 0.76f * s
        drawRect(
            color = offWhite.copy(alpha = 0.10f + i * 0.025f),
            topLeft = Offset(cx - fw / 2f, cy - fh / 2f),
            size = Size(fw, fh),
            style = Stroke(width = 1.dp.toPx()),
        )
    }

    // Vertical hairline rails with lime position squares.
    val sw = 1.dp.toPx()
    for (rx in listOf(w * 0.07f, w * 0.93f)) {
        drawLine(offWhite.copy(alpha = 0.24f), Offset(rx, h * 0.18f), Offset(rx, h * 0.82f), strokeWidth = sw)
        val t = (phase * 1.6f + if (rx < cx) 0f else 0.5f) % 1f
        drawSquareCentered(c.acid, Offset(rx, h * 0.18f + h * 0.64f * t), 5.dp.toPx())
    }

    // Concentric off-white orbital tracks + crisp arcs.
    val rA = baseR * 0.56f
    val rB = baseR * 0.80f
    val rC = baseR
    for (r in listOf(rA, rB, rC)) {
        drawCircle(offWhite.copy(alpha = 0.20f), radius = r, center = Offset(cx, cy), style = Stroke(width = sw))
    }
    drawArc(offWhite, startAngle = -90f + phase * 360f, sweepAngle = 210f, useCenter = false, topLeft = Offset(cx - rC, cy - rC), size = Size(rC * 2f, rC * 2f), style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Butt))
    drawArc(offWhite.copy(alpha = 0.8f), startAngle = 40f - phase * 240f, sweepAngle = 110f, useCenter = false, topLeft = Offset(cx - rB, cy - rB), size = Size(rB * 2f, rB * 2f), style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Butt))
    drawArc(offWhite, startAngle = 120f + phase * 180f, sweepAngle = 70f, useCenter = false, topLeft = Offset(cx - rA, cy - rA), size = Size(rA * 2f, rA * 2f), style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Butt))

    // Black endpoint dot with off-white collar.
    val endRad = Math.toRadians((-90f + phase * 360f + 210f).toDouble())
    val endCenter = Offset(cx + cos(endRad).toFloat() * rC, cy + sin(endRad).toFloat() * rC)
    drawCircle(offWhite, radius = 10.dp.toPx(), center = endCenter)
    drawCircle(LabInk, radius = 7.dp.toPx(), center = endCenter)

    // Two amber satellite squares.
    val a1 = endRad - 0.9f
    val a2 = endRad - 2.1f
    drawSquareCentered(c.amber, Offset(cx + cos(a1).toFloat() * rB, cy + sin(a1).toFloat() * rB), 6.5.dp.toPx())
    drawSquareCentered(c.amber, Offset(cx + cos(a2).toFloat() * rA, cy + sin(a2).toFloat() * rA), 5.dp.toPx())

    // Center black square plate with hairline off-white border and lime square.
    val plateSize = 54.dp.toPx()
    drawRect(LabInk, Offset(cx - plateSize / 2f, cy - plateSize / 2f), Size(plateSize, plateSize))
    drawRect(offWhite.copy(alpha = 0.55f), Offset(cx - plateSize / 2f, cy - plateSize / 2f), Size(plateSize, plateSize), style = Stroke(width = sw))
    drawSquareCentered(c.acid, Offset(cx, cy), 8.dp.toPx())

    // Bottom hairline lime progress bar + labels.
    val barW = min(w * 0.3f, 200.dp.toPx())
    val barLeft = cx - barW / 2f
    val barTop = h * 0.86f
    drawRect(offWhite.copy(alpha = 0.28f), Offset(barLeft, barTop), Size(barW, 3.dp.toPx()))
    drawRect(c.acid, Offset(barLeft, barTop), Size(barW * (0.55f + 0.15f * sin(phase * TWO_PI_F)), 3.dp.toPx()))
    drawText(labels.darkBar, topLeft = Offset(cx - labels.darkBar.size.width / 2f, barTop + 9.dp.toPx()))

    drawText(labels.darkCode, topLeft = Offset(w * 0.07f + 10.dp.toPx(), h * 0.14f))
    drawText(labels.darkMicro, topLeft = Offset(w * 0.07f + 10.dp.toPx(), h * 0.14f + 16.dp.toPx()))
    drawText(labels.darkGhost, topLeft = Offset((w - labels.darkGhost.size.width - 34.dp.toPx()).coerceAtLeast(0f), h * 0.08f))

    drawCrosshairMark(Offset(w * 0.20f, h * 0.24f), 9.dp.toPx(), offWhite.copy(alpha = 0.36f))
    drawCrosshairMark(Offset(w * 0.80f, h * 0.76f), 9.dp.toPx(), offWhite.copy(alpha = 0.36f))
    drawCornerBrackets(offWhite.copy(alpha = 0.32f), insetDp = 18f, armDp = 14f)
}

// ---------------------------------------------------------------------------- video scene

@SuppressLint("UnsafeOptInUsageError")
@Composable
fun VideoSceneRenderer(
    scene: PomodoroScene,
    visible: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val file = remember(scene.id, scene.assetPath, scene.manifest?.entry) {
        val dir = File(File(context.filesDir, "scenes"), scene.assetPath.orEmpty())
        File(dir, scene.manifest?.entry ?: "missing.mp4")
    }
    if (!file.exists()) {
        Box(modifier.fillMaxSize().background(LabInk), contentAlignment = Alignment.Center) {
            Text("视频文件不存在", style = Refract.type.mono, color = LabPaper.copy(alpha = 0.78f))
        }
        return
    }
    val player = remember(scene.id) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ONE
            playWhenReady = false
        }
    }
    val visibleState by rememberUpdatedState(visible)
    val fitCover = scene.config.fitCover
    val muted = scene.config.videoMuted
    val speed = scene.config.playbackSpeed

    DisposableEffect(scene.id) {
        onDispose { runCatching { player.release() } }
    }
    DisposableEffect(lifecycleOwner, scene.id) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> player.playWhenReady = false
                Lifecycle.Event.ON_START -> player.playWhenReady = visibleState
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(file.absolutePath) {
        runCatching {
            player.setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
            player.repeatMode = Player.REPEAT_MODE_ONE
            player.volume = if (muted) 0f else 1f
            player.setPlaybackSpeed(speed.coerceIn(0.5f, 2f))
            player.prepare()
            player.playWhenReady = visibleState
        }
    }
    LaunchedEffect(visible) {
        if (visible) player.playWhenReady = true else player.playWhenReady = false
    }
    LaunchedEffect(muted, speed) {
        player.volume = if (muted) 0f else 1f
        player.setPlaybackSpeed(speed.coerceIn(0.5f, 2f))
    }

    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                useController = false
                setShutterBackgroundColor(AndroidColor.TRANSPARENT)
                setKeepContentOnPlayerReset(true)
                resizeMode = if (fitCover) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
                this.player = player
            }
        },
        update = { view ->
            view.resizeMode = if (fitCover) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
            view.player = player
        },
        modifier = modifier.fillMaxSize(),
    )
}

// ---------------------------------------------------------------------------- WebView scene host

class SceneBridge(
    private val onReady: () -> Unit,
    private val onError: (String) -> Unit,
) {
    @JavascriptInterface
    fun ready() = onReady()

    @JavascriptInterface
    fun error(message: String?) = onError(message?.take(180) ?: "场景加载失败")
}

@SuppressLint("SetJavaScriptEnabled", "JavascriptInterface") // SceneBridge callbacks carry @JavascriptInterface.
@Composable
fun WebSceneRenderer(
    scene: PomodoroScene,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val c = Refract.colors
    val webViewRef = remember { mutableStateOf<WebView?>(null) }
    var ready by remember(scene.id) { mutableStateOf(false) }
    var error by remember(scene.id) { mutableStateOf<String?>(null) }

    val assetLoader = remember {
        val scenesDir = File(context.filesDir, "scenes").apply { mkdirs() }
        WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(context.applicationContext))
            .addPathHandler("/scenes/", WebViewAssetLoader.InternalStoragePathHandler(context.applicationContext, scenesDir))
            .build()
    }
    val bridge = remember(scene.id) {
        SceneBridge(
            onReady = { webViewRef.value?.post { ready = true; error = null } },
            onError = { message -> webViewRef.value?.post { error = message; ready = false } },
        )
    }
    val url = remember(scene.id, scene.kind, scene.assetPath, scene.manifest?.entry, scene.manifest?.atlas) {
        val kind = if (scene.kind == SceneKind.LIVE2D) "live2d" else "spine"
        val entry = URLEncoder.encode(scene.manifest?.entry.orEmpty(), "UTF-8")
        val atlas = URLEncoder.encode(scene.manifest?.atlas.orEmpty(), "UTF-8")
        val folder = URLEncoder.encode(scene.assetPath.orEmpty(), "UTF-8")
        "https://appassets.androidplatform.net/assets/scene-host/index.html?kind=$kind&scene=$folder&entry=$entry&atlas=$atlas"
    }

    DisposableEffect(scene.id) {
        onDispose {
            webViewRef.value?.let { view ->
                runCatching { view.stopLoading() }
                runCatching { view.loadUrl("about:blank") }
                runCatching { view.destroy() }
            }
            webViewRef.value = null
        }
    }
    DisposableEffect(lifecycleOwner, scene.id) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> webViewRef.value?.let { view ->
                    runCatching { view.onPause() }
                    runCatching { view.pauseTimers() }
                }
                Lifecycle.Event.ON_START -> webViewRef.value?.let { view ->
                    runCatching { view.onResume() }
                    runCatching { view.resumeTimers() }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Box(modifier.fillMaxSize().background(LabInk)) {
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    setBackgroundColor(AndroidColor.TRANSPARENT)
                    setLayerType(android.view.View.LAYER_TYPE_HARDWARE, null)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = false
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    settings.mediaPlaybackRequiresUserGesture = false
                    settings.cacheMode = WebSettings.LOAD_NO_CACHE
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                            val intercepted = assetLoader.shouldInterceptRequest(request.url)
                            if (intercepted != null) return intercepted
                            if (request.url.host == "appassets.androidplatform.net") return null
                            return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                        }

                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean = true
                    }
                    addJavascriptInterface(bridge, "RefractBridge")
                    webViewRef.value = this
                    loadUrl(url)
                }
            },
            modifier = Modifier.fillMaxSize(),
        )
        if (error != null) {
            val shape = RoundedCornerShape(4.dp)
            Column(
                Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
                    .widthIn(max = 480.dp)
                    .background(Color(0xF50B0C0A), shape)
                    .border(1.dp, LabPaper.copy(alpha = 0.28f), shape)
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PrismSpinner(size = 38.dp, lineColor = LabPaper, nodeColor = c.amber)
                Spacer(Modifier.height(12.dp))
                Text(
                    text = if (scene.kind == SceneKind.LIVE2D) "Live2D 场景无法播放" else "Spine 场景无法播放",
                    style = Refract.type.title,
                    color = LabPaper,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = error ?: "场景加载失败",
                    style = Refract.type.bodySmall,
                    color = LabPaper.copy(alpha = 0.76f),
                    textAlign = TextAlign.Center,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (scene.kind == SceneKind.LIVE2D) "仅支持 Cubism 3/4 的 .model3.json 完整文件夹" else "仅支持 Spine 4.2（.json / .skel + .atlas + 贴图）",
                    style = Refract.type.monoSmall,
                    color = LabPaper.copy(alpha = 0.56f),
                    textAlign = TextAlign.Center,
                )
            }
        } else if (!ready) {
            val shape = RoundedCornerShape(2.dp)
            Column(
                Modifier
                    .align(Alignment.Center)
                    .background(Color(0xF20B0C0A), shape)
                    .border(1.dp, LabPaper.copy(alpha = 0.24f), shape)
                    .padding(horizontal = 22.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PrismSpinner(size = 36.dp, lineColor = LabPaper, nodeColor = c.amber)
                Spacer(Modifier.height(10.dp))
                Text("正在唤醒场景…", style = Refract.type.monoSmall, color = LabPaper.copy(alpha = 0.8f))
            }
        }
    }
}
