package com.refract.study.ui

import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.refract.study.designsystem.theme.Refract
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

private const val BOOT_TOTAL_MS = 3400

private val BootInk = 0xFF0B0C0A.toInt()
private val BootPaper = 0xFFF5F4F0.toInt()
private val BootSubInk = 0xFF595B55.toInt()
private val BootLineGrey = 0xFF9A9993.toInt()
private val BootLime = 0xFFC0E332.toInt()
private val BootAmber = 0xFFE47E19.toInt()

private val DecodeGlyphs = "ABCDEF0123456789#/+-"


private class BootPaints {
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = BootInk }
    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND; color = BootInk
    }
    val hairline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 1f; color = BootInk
    }
    val text = TextPaint(Paint.ANTI_ALIAS_FLAG)
    val infPath = Path()
    val segPath = Path()
    val pos = FloatArray(2)
    val rect = RectF()

    fun text(sizePx: Float, color: Int, mono: Boolean, bold: Boolean = true, align: Paint.Align = Paint.Align.LEFT, spacingEm: Float = 0.06f): TextPaint {
        text.typeface = when {
            mono -> Typeface.create("monospace", if (bold) Typeface.BOLD else Typeface.NORMAL)
            else -> Typeface.create("sans-serif-condensed", if (bold) Typeface.BOLD else Typeface.NORMAL)
        }
        text.textSize = sizePx
        text.color = color
        text.textAlign = align
        text.letterSpacing = spacingEm
        text.style = Paint.Style.FILL
        return text
    }
}

private fun c01(v: Float): Float = v.coerceIn(0f, 1f)
private fun easeOutCubic(v: Float): Float { val u = 1f - c01(v); return 1f - u * u * u }
private fun easeInOutCubic(v: Float): Float {
    val t = c01(v)
    return if (t < 0.5f) 4f * t * t * t else 1f - (-2f * t + 2f).pow(3) / 2f
}
private fun mix(a: Float, b: Float, t: Float): Float = a + (b - a) * t

private fun buildInfinityPath(path: Path, w: Float, h: Float) {
    path.rewind()
    path.moveTo(0f, 0f)
    path.cubicTo(-0.11f * w, -0.26f * h, -0.37f * w, -0.26f * h, -0.37f * w, 0f)
    path.cubicTo(-0.37f * w, 0.26f * h, -0.11f * w, 0.26f * h, 0f, 0f)
    path.cubicTo(0.11f * w, -0.26f * h, 0.37f * w, -0.26f * h, 0.37f * w, 0f)
    path.cubicTo(0.37f * w, 0.26f * h, 0.11f * w, 0.26f * h, 0f, 0f)
}

/**
 * Draws the + / - infinity mark in pure geometry: PathMeasure stroke reveal, trailing square node,
 * then geometric thickening/contraction into a solid square core (collapseP) with zero alpha fades.
 */
private fun drawInfinityMark(
    c: AndroidCanvas,
    bp: BootPaints,
    cx: Float,
    cy: Float,
    markW: Float,
    drawFraction: Float,
    collapseP: Float,
    symP: Float,
    unit: Float,
) {
    val markH = markW * 0.52f
    buildInfinityPath(bp.infPath, markW, markH)
    val measure = PathMeasure(bp.infPath, false)
    val total = measure.length
    if (total <= 0f || drawFraction <= 0f) return

    val scale = mix(1f, 0.22f, collapseP)
    val strokePx = markW * 0.105f * (1f + 2.3f * collapseP)

    bp.segPath.rewind()
    measure.getSegment(0f, total * drawFraction, bp.segPath, true)
    c.save()
    c.translate(cx, cy)
    c.scale(scale, scale)
    bp.stroke.strokeWidth = strokePx / scale
    bp.stroke.strokeCap = Paint.Cap.ROUND
    bp.stroke.color = BootInk
    c.drawPath(bp.segPath, bp.stroke)

    // Leading square node following the drawing tip (shrinks to 0 geometrically at completion).
    if (drawFraction < 0.995f && drawFraction > 0.01f) {
        measure.getPosTan(total * drawFraction, bp.pos, null)
        val tipHalf = 3.2f * unit / scale
        bp.fill.color = BootInk
        c.drawRect(bp.pos[0] - tipHalf, bp.pos[1] - tipHalf, bp.pos[0] + tipHalf, bp.pos[1] + tipHalf, bp.fill)
    }

    if (symP > 0.01f) {
        // Square-ended + and - glyphs inside left/right loops, lengthening from their centers.
        bp.fill.color = BootInk
        val lx = -0.205f * markW
        val rx = 0.205f * markW
        val halfLen = markW * 0.040f * symP
        val r = markW * 0.0135f * symP
        c.drawRect(lx - halfLen, -r, lx + halfLen, r, bp.fill)
        c.drawRect(lx - r, -halfLen, lx + r, halfLen, bp.fill)
        c.drawRect(rx - halfLen, -r, rx + halfLen, r, bp.fill)
    }
    c.restore()
}

private fun drawClippedX(c: AndroidCanvas, left: Float, top: Float, right: Float, bottom: Float, draw: () -> Unit) {
    c.save()
    c.clipRect(left, top, right, bottom)
    draw()
    c.restore()
}

/**
 * Boot sequence modeled after the reference's 7.8s–17.8s authorization / welcome passage:
 *  ACCESS PERMISSION REQUIRED (tracking settle) -> +/- infinity mark self-draw + REFRACT LAB lockup
 *  -> ID / ARCHIVE / PROCESSING terminal decode -> calibration orbital arcs -> WELCOME nameplate
 *  -> clean vertical paper-shutter exit (opaque geometry throughout; tap to skip; 3.4s total).
 */
@Composable
fun AnalysisBootOverlay(enabled: Boolean) {
    var visible by remember { mutableStateOf(enabled) }
    val progress = remember { Animatable(0f) }

    LaunchedEffect(enabled, visible) {
        if (!enabled || !visible) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(1f, tween(BOOT_TOTAL_MS, easing = LinearEasing))
        visible = false
    }

    if (!visible) return

    val cTheme = Refract.colors
    val bgInt = cTheme.bgBase.toArgb()
    val bp = remember { BootPaints() }
    val d = LocalDensity.current
    val unit = d.density

    Box(Modifier.fillMaxSize()) {
        Canvas(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val t = progress.value * BOOT_TOTAL_MS
                    val exitT = c01((t - 3200f) / 200f)
                    translationY = -easeInOutCubic(exitT) * size.height
                }
                .pointerInput(Unit) {
                    detectTapGestures { visible = false }
                }
                .clearAndSetSemantics {},
        ) {
            val w = size.width
            val h = size.height
            val p = progress.value
            val t = p * BOOT_TOTAL_MS

            drawIntoCanvas { composeCanvas ->
                val cv: AndroidCanvas = composeCanvas.nativeCanvas
                val u = unit * d.fontScale

                // Warm paper background (solid opaque; exit is handled by layer translation).
                cv.drawColor(bgInt)

                // Subtle instrument frame corners + baseline micro-chrome (solid muted grey, never alpha-faded).
                bp.hairline.color = BootLineGrey
                bp.hairline.strokeWidth = 1f * unit
                val m = 22f * unit
                val tick = 12f * unit
                cv.drawLine(m, m, m + tick, m, bp.hairline)
                cv.drawLine(m, m, m, m + tick, bp.hairline)
                cv.drawLine(w - m - tick, h - m, w - m, h - m, bp.hairline)
                cv.drawLine(w - m, h - m - tick, w - m, h - m, bp.hairline)
                bp.text(7f * u, BootSubInk, mono = true, bold = false, align = Paint.Align.LEFT, spacingEm = 0.14f).let {
                    cv.drawText("RL // SEC-01", m + 6f * unit, h - m - 8f * unit, it)
                }

                val wide = w > h * 1.15f
                val markW = minOf(w * (if (wide) 0.19f else 0.38f), 190f * unit)
                val markH = markW * 0.52f
                val markCx = if (wide) w * 0.32f else w * 0.5f
                val markCy = if (wide) h * 0.50f else h * 0.44f
                val lockX = if (wide) w * 0.045f else 26f * unit
                val lockY = if (wide) h * 0.11f else 58f * unit

                // PHASE A: ACCESS PERMISSION REQUIRED with tightening tracking, cut to black dash.
                if (t < 520f) {
                    if (t < 460f) {
                        val reveal = easeOutCubic(t / 180f)
                        val tp = bp.text(11.5f * u, BootInk, mono = false, bold = true, align = Paint.Align.CENTER, spacingEm = mix(0.36f, 0.10f, easeOutCubic(t / 420f)))
                        val msg = "ACCESS PERMISSION REQUIRED"
                        val hw = (tp.measureText(msg) * 0.6f + 24f * unit) * reveal
                        drawClippedX(cv, w / 2f - hw, markCy - 40f * unit, w / 2f + hw, markCy + 20f * unit) {
                            cv.drawText(msg, w / 2f, markCy, tp)
                        }
                    } else {
                        val dp = easeOutCubic((t - 460f) / 60f)
                        val dashW = mix(4f, 22f, dp) * unit
                        bp.fill.color = BootInk
                        cv.drawRect(markCx - dashW / 2f, markCy - 1.6f * unit, markCx + dashW / 2f, markCy + 1.6f * unit, bp.fill)
                    }
                }

                // PHASE B: infinity mark self-draw + symbols + caption; geometric collapse at end.
                if (t >= 560f && t < 2480f) {
                    val drawP = easeInOutCubic((t - 560f) / 500f)
                    val collapseP = easeInOutCubic((t - 2300f) / 160f)
                    val symP = easeOutCubic((t - 1040f) / 150f)
                    drawInfinityMark(cv, bp, markCx, markCy, markW, drawP, collapseP, symP, unit)

                    if (t >= 960f) {
                        val caption = "REFRACT · LAB"
                        val chars = (caption.length * c01((t - 960f) / 260f)).toInt()
                        val tp = bp.text(8f * u, BootInk, mono = true, bold = true, align = Paint.Align.CENTER, spacingEm = 0.40f)
                        cv.drawText(caption.substring(0, chars), markCx, markCy + markH * 0.5f + 30f * unit, tp)
                    }

                    // Thin calibration progress rule under the mark during status decode.
                    if (t >= 1240f) {
                        val trackW = markW * 0.78f
                        val ruleY = markCy + markH * 0.5f + 44f * unit
                        bp.hairline.color = BootLineGrey
                        bp.hairline.strokeWidth = 1f * unit
                        cv.drawLine(markCx - trackW / 2f, ruleY, markCx + trackW / 2f, ruleY, bp.hairline)
                        val fillP = c01((t - 1260f) / 1040f)
                        bp.fill.color = BootInk
                        cv.drawRect(markCx - trackW / 2f, ruleY - 1f * unit, markCx - trackW / 2f + trackW * fillP, ruleY + 1f * unit, bp.fill)
                    }
                }

                // Top-left Swiss lockup: REFRACT LAB / SYNTHESIZE INFORMATION / ANALYSIS OS (clip wipe reveals).
                if (t >= 680f) {
                    val tp1 = bp.text(22f * u, BootInk, mono = false, bold = true, align = Paint.Align.LEFT, spacingEm = 0.03f)
                    val w1 = tp1.measureText("REFRACT LAB") + 4f * unit
                    val r1 = lockX + w1 * easeOutCubic((t - 680f) / 220f)
                    drawClippedX(cv, lockX, lockY - 30f * unit, r1, lockY + 6f * unit) {
                        cv.drawText("REFRACT LAB", lockX, lockY, tp1)
                    }

                    if (t >= 760f) {
                        val tp2 = bp.text(8.2f * u, BootSubInk, mono = true, bold = false, align = Paint.Align.LEFT, spacingEm = 0.08f)
                        val w2 = tp2.measureText("SYNTHESIZE INFORMATION") + 4f * unit
                        val r2 = lockX + w2 * easeOutCubic((t - 760f) / 220f)
                        drawClippedX(cv, lockX, lockY + 6f * unit, r2, lockY + 20f * unit) {
                            cv.drawText("SYNTHESIZE INFORMATION", lockX, lockY + 15f * unit, tp2)
                        }
                    }

                    if (t >= 880f) {
                        val tp3 = bp.text(15f * u, BootInk, mono = true, bold = true, align = Paint.Align.LEFT, spacingEm = 0.05f)
                        val label = "ANALYSIS OS"
                        val w3 = tp3.measureText(label) + 4f * unit
                        val r3 = lockX + w3 * easeOutCubic((t - 880f) / 200f)
                        drawClippedX(cv, lockX, lockY + 20f * unit, r3, lockY + 42f * unit) {
                            cv.drawText(label, lockX, lockY + 35f * unit, tp3)
                        }
                    }
                }

                // Bottom-right signature: POWERED BY REFRACT LAB —
                if (t >= 920f) {
                    val sigRight = w - (if (wide) w * 0.045f else 24f * unit)
                    val sigBase = h * 0.89f
                    val label = "POWERED BY REFRACT LAB"
                    val chars = (label.length * c01((t - 920f) / 260f)).toInt()
                    val tp = bp.text(8.5f * u, BootInk, mono = true, bold = true, align = Paint.Align.RIGHT, spacingEm = 0.05f)
                    val barFull = 18f * unit
                    val barW = barFull * easeOutCubic((t - 1120f) / 180f)
                    val textRight = sigRight - barW - (if (barW > 0f) 7f * unit else 0f)
                    cv.drawText(label.substring(0, chars), textRight, sigBase, tp)
                    bp.fill.color = BootInk
                    cv.drawRect(sigRight - barW, sigBase - 7f * unit, sigRight, sigBase - 3f * unit, bp.fill)
                }

                // PHASE C: Terminal decode beside the infinity mark.
                if (t in 1260f..2330f) {
                    val stages = listOf(
                        Triple(1260f, "- ID CONFIRMED : OPERATOR", "SEC-01 // IDENTITY VERIFIED"),
                        Triple(1640f, "- ARCHIVE INDEX : MOUNTED", "SEC-02 // LOCAL DATABASE READY"),
                        Triple(2020f, "- START PROCESSING : OK", "SEC-03 // CALIBRATION COMPLETE"),
                    )
                    val current = stages.last { t >= it.first }
                    val local = t - current.first
                    val uProg = c01(local / 320f)
                    val msg = current.second
                    val resolved = (msg.length * uProg).toInt()
                    val step = (local / 36f).toInt()
                    val sb = StringBuilder(msg)
                    if (resolved < msg.length) {
                        for (i in resolved until msg.length) {
                            val ch = msg[i]
                            if (ch == ' ') continue
                            val gIdx = ((i * 31 + step * 17 + 7) % DecodeGlyphs.length).let { if (it < 0) -it else it }
                            sb.setCharAt(i, DecodeGlyphs[gIdx])
                        }
                    }
                    val sx: Float
                    val sy: Float
                    val align: Paint.Align
                    if (wide) {
                        sx = markCx + markW * 0.5f + 48f * unit
                        sy = markCy + 4f * unit
                        align = Paint.Align.LEFT
                    } else {
                        sx = markCx
                        sy = markCy + markH * 0.5f + 82f * unit
                        align = Paint.Align.CENTER
                    }
                    val tp = bp.text(11.5f * u, BootInk, mono = true, bold = true, align = align, spacingEm = 0.03f)
                    cv.drawText(sb.toString(), sx, sy, tp)
                    val sub = bp.text(8f * u, BootSubInk, mono = true, bold = false, align = align, spacingEm = 0.08f)
                    cv.drawText(current.third, sx, sy + 20f * unit, sub)

                    // Block cursor square after active line while decoding (geometric size, not alpha).
                    if (uProg < 1f) {
                        val tw = tp.measureText(sb.toString())
                        val cxCur = if (align == Paint.Align.LEFT) sx + tw + 7f * unit else sx + tw / 2f + 7f * unit
                        bp.fill.color = BootInk
                        cv.drawRect(cxCur, sy - 9f * unit, cxCur + 6f * unit, sy - 2f * unit, bp.fill)
                    }
                }

                // PHASE D: Infinity collapses into core -> calibration orbital arcs & ring nodes -> label.
                if (t in 2460f..2860f) {
                    val ringIn = easeOutCubic((t - 2460f) / 300f)
                    val baseR = (if (wide) 96f else 86f) * unit
                    val radius = baseR * (0.24f + 0.76f * ringIn)
                    val ringRect = RectF(markCx - radius, markCy - radius, markCx + radius, markCy + radius)

                    // Crosshair cardinal ticks outside ring.
                    bp.hairline.color = BootInk
                    bp.hairline.strokeWidth = 1.2f * unit
                    val tickGap = 5f * unit
                    val tickLen = (10f * ringIn) * unit
                    cv.drawLine(markCx, markCy - radius - tickGap - tickLen, markCx, markCy - radius - tickGap, bp.hairline)
                    cv.drawLine(markCx, markCy + radius + tickGap, markCx, markCy + radius + tickGap + tickLen, bp.hairline)
                    cv.drawLine(markCx - radius - tickGap - tickLen, markCy, markCx - radius - tickGap, markCy, bp.hairline)
                    cv.drawLine(markCx + radius + tickGap, markCy, markCx + radius + tickGap + tickLen, markCy, bp.hairline)

                    // Inner hairline circle.
                    val rIn = radius * 0.64f
                    val innerRect = RectF(markCx - rIn, markCy - rIn, markCx + rIn, markCy + rIn)
                    bp.hairline.color = BootLineGrey
                    bp.hairline.strokeWidth = 1f * unit
                    cv.drawArc(innerRect, 0f, 360f, false, bp.hairline)

                    // Thick main black arc with solid dot at its leading tip.
                    bp.stroke.strokeWidth = 2.4f * unit
                    bp.stroke.color = BootInk
                    val startA = -115f + 25f * ringIn
                    val sweepA = 245f * ringIn
                    cv.drawArc(ringRect, startA, sweepA, false, bp.stroke)
                    val endRad = Math.toRadians((startA + sweepA).toDouble())
                    bp.fill.color = BootInk
                    cv.drawCircle(
                        markCx + (radius * cos(endRad)).toFloat(),
                        markCy + (radius * sin(endRad)).toFloat(),
                        5.2f * unit,
                        bp.fill,
                    )

                    // Secondary counter-rotating thin arc.
                    bp.stroke.strokeWidth = 1.4f * unit
                    cv.drawArc(innerRect, 165f - 25f * ringIn, 150f * ringIn, false, bp.stroke)

                    // Fixed-color signal squares on ring orbits (amber + lime).
                    bp.fill.color = BootAmber
                    val aRad = Math.toRadians(-35.0)
                    val ax = markCx + (radius * 0.80f * cos(aRad)).toFloat()
                    val ay = markCy + (radius * 0.80f * sin(aRad)).toFloat()
                    val sq4 = 4.5f * unit
                    cv.drawRect(ax - sq4, ay - sq4, ax + sq4, ay + sq4, bp.fill)
                    bp.fill.color = BootLime
                    val lRad = Math.toRadians(128.0)
                    val lx = markCx + (radius * 0.80f * cos(lRad)).toFloat()
                    val ly = markCy + (radius * 0.80f * sin(lRad)).toFloat()
                    cv.drawRect(lx - sq4, ly - sq4, lx + sq4, ly + sq4, bp.fill)

                    // Center status label on a paper patch + flanking instrument lines.
                    val label = "PERMISSION AUTHORIZED"
                    val tpL = bp.text(8.5f * u, BootInk, mono = true, bold = true, align = Paint.Align.CENTER, spacingEm = 0.12f)
                    val tw = tpL.measureText(label)
                    bp.fill.color = bgInt
                    cv.drawRect(markCx - tw / 2f - 8f * unit, markCy - 11f * unit, markCx + tw / 2f + 8f * unit, markCy + 5f * unit, bp.fill)
                    bp.hairline.color = BootInk
                    bp.hairline.strokeWidth = 1f * unit
                    cv.drawLine(markCx - radius * 0.92f, markCy - 2f * unit, markCx - tw / 2f - 12f * unit, markCy - 2f * unit, bp.hairline)
                    cv.drawLine(markCx + tw / 2f + 12f * unit, markCy - 2f * unit, markCx + radius * 0.92f, markCy - 2f * unit, bp.hairline)
                    cv.drawText(label, markCx, markCy + 2f * unit, tpL)
                }

                // PHASE E: WELCOME TO / black nameplate / small +/- infinity mark -> sheet exit.
                if (t >= 2860f) {
                    val tpW = bp.text(24f * u, BootInk, mono = false, bold = true, align = Paint.Align.CENTER, spacingEm = 0.03f)
                    val wWelcome = "WELCOME TO"
                    val ww = tpW.measureText(wWelcome)
                    val wr = markCx + ww * easeOutCubic((t - 2860f) / 150f)
                    drawClippedX(cv, markCx - ww, markCy - 78f * unit, wr, markCy - 36f * unit) {
                        cv.drawText(wWelcome, markCx, markCy - 44f * unit, tpW)
                    }

                    val tpP = bp.text(21f * u, BootPaper, mono = false, bold = true, align = Paint.Align.CENTER, spacingEm = 0.02f)
                    val pLabel = "REFRACT LAB."
                    val plateFullW = tpP.measureText(pLabel) + 32f * unit
                    val plateH = 36f * unit
                    val plateW = plateFullW * mix(0.35f, 1f, easeOutCubic((t - 2860f) / 180f))
                    val plateRect = RectF(markCx - plateW / 2f, markCy - 33f * unit, markCx + plateW / 2f, markCy - 33f * unit + plateH)
                    bp.fill.color = BootInk
                    cv.drawRect(plateRect, bp.fill)
                    drawClippedX(cv, plateRect.left, plateRect.top, plateRect.right, plateRect.bottom) {
                        cv.drawText(pLabel, markCx, plateRect.top + 24.5f * unit, tpP)
                    }

                    drawInfinityMark(
                        c = cv,
                        bp = bp,
                        cx = markCx,
                        cy = markCy + 44f * unit,
                        markW = 64f * unit,
                        drawFraction = easeOutCubic((t - 2940f) / 240f),
                        collapseP = 0f,
                        symP = easeOutCubic((t - 3120f) / 120f),
                        unit = unit,
                    )
                    if (t >= 3140f) {
                        val tpS = bp.text(7.5f * u, BootSubInk, mono = true, bold = false, align = Paint.Align.CENTER, spacingEm = 0.32f)
                        cv.drawText("ANALYSIS OS", markCx, markCy + 84f * unit, tpS)
                    }
                }
            }
        }
    }
}
