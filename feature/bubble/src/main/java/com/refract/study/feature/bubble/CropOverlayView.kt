package com.refract.study.feature.bubble

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import kotlin.math.max
import kotlin.math.min

/**
 * Full-screen frozen-frame snipping overlay: draws the captured screenshot, dims outside the selection,
 * renders precision brackets + pixel size badge, and hosts native lab-style action buttons
 * (取消 / 全屏 / 确认添加). View coordinates map linearly onto the bitmap for pixel-accurate cropping.
 */
@SuppressLint("ViewConstructor", "DiscouragedApi")
class CropOverlayView(
    context: Context,
    private val sourceBitmap: Bitmap,
    private val onConfirm: (RectF) -> Unit,
    private val onCancel: () -> Unit,
) : View(context) {
    private val density = resources.displayMetrics.density
    private val textScale = resources.displayMetrics.scaledDensity
    private fun dp(v: Float) = v * density

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val maskPath = Path()
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create("sans-serif", Typeface.BOLD) }
    private val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create("monospace", Typeface.BOLD) }

    private val ink = 0xFF0B0C0A.toInt()
    private val paper = 0xFFF5F4F0.toInt()
    private val lime = 0xFFC0E332.toInt()
    private val amber = 0xFFE47E19.toInt()

    private val barRect = RectF()
    private val confirmRect = RectF()
    private val fullRect = RectF()
    private val cancelRect = RectF()
    private val selRect = RectF()
    private val srcRect = Rect(0, 0, sourceBitmap.width, sourceBitmap.height)
    private val dstRect = Rect()

    private var hasSelection = false
    private var dragging = false
    private var dragStartX = 0f
    private var dragStartY = 0f
    private var pressedButton: Int = 0 // 1 cancel, 2 full, 3 confirm

    init {
        isFocusable = true
        isFocusableInTouchMode = true
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        layoutBarButtons(w.toFloat())
    }

    private fun layoutBarButtons(viewWidth: Float) {
        val statusH = dimensionById("status_bar_height", dp(24f))
        val margin = dp(12f)
        val barW = minOf(dp(560f), (viewWidth - margin * 2f).coerceAtLeast(dp(1f)))
        val barLeft = ((viewWidth - barW) / 2f).coerceAtLeast(margin * 0.5f)
        barRect.set(barLeft, statusH + dp(10f), barLeft + barW, statusH + dp(10f) + dp(50f))

        val pad = dp(8f)
        val gap = dp(6f)
        val btnTop = barRect.top + pad
        val btnBottom = barRect.bottom - pad
        val innerW = (barRect.width() - pad * 2f).coerceAtLeast(dp(3f))
        val confirmW = minOf(dp(92f), innerW * 0.46f)
        val sideW = minOf(dp(50f), ((innerW - confirmW - gap * 2f) / 2f).coerceAtLeast(dp(1f)))

        val btnRight = barRect.right - pad
        confirmRect.set(btnRight - confirmW, btnTop, btnRight, btnBottom)
        fullRect.set(confirmRect.left - gap - sideW, btnTop, confirmRect.left - gap, btnBottom)
        cancelRect.set(fullRect.left - gap - sideW, btnTop, fullRect.left - gap, btnBottom)
    }

    private fun dimensionById(name: String, fallback: Float): Float {
        val id = resources.getIdentifier(name, "dimen", "android")
        return if (id > 0) resources.getDimensionPixelSize(id).toFloat() else fallback
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (barRect.width() <= 0f && width > 0) layoutBarButtons(width.toFloat())
        val w = width.toFloat()
        val h = height.toFloat()
        dstRect.set(0, 0, w.toInt(), h.toInt())
        canvas.drawBitmap(sourceBitmap, srcRect, dstRect, paint)

        if (hasSelection) {
            val l = selRect.left.coerceIn(0f, w)
            val t = selRect.top.coerceIn(0f, h)
            val r = selRect.right.coerceIn(0f, w)
            val b = selRect.bottom.coerceIn(0f, h)
            // Dim outside four strips (even-odd path).
            maskPath.rewind()
            maskPath.apply {
                fillType = Path.FillType.EVEN_ODD
                addRect(0f, 0f, w, h, Path.Direction.CW)
                addRect(l, t, r, b, Path.Direction.CW)
            }
            paint.style = Paint.Style.FILL
            paint.color = 0x80000000.toInt()
            canvas.drawPath(maskPath, paint)

            // Thin outer contrast stroke + inner lime border.
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = dp(3.4f)
            paint.color = ink
            canvas.drawRect(l, t, r, b, paint)
            paint.strokeWidth = dp(1.8f)
            paint.color = lime
            canvas.drawRect(l, t, r, b, paint)

            // Corner L brackets (lab reticle look).
            paint.strokeWidth = dp(3.5f)
            paint.color = paper
            val arm = dp(18f)
            canvas.drawLine(l, t, l + arm, t, paint)
            canvas.drawLine(l, t, l, t + arm, paint)
            canvas.drawLine(r, t, r - arm, t, paint)
            canvas.drawLine(r, t, r, t + arm, paint)
            canvas.drawLine(l, b, l + arm, b, paint)
            canvas.drawLine(l, b, l, b - arm, paint)
            canvas.drawLine(r, b, r - arm, b, paint)
            canvas.drawLine(r, b, r, b - arm, paint)

            // Center crosshair hairlines.
            paint.strokeWidth = dp(0.8f)
            paint.color = 0x66FFFFFF
            canvas.drawLine((l + r) / 2f, t, (l + r) / 2f, b, paint)
            canvas.drawLine(l, (t + b) / 2f, r, (t + b) / 2f, paint)

            // Pixel dimension badge above or below the selection.
            val pxW = ((r - l) * sourceBitmap.width / w.coerceAtLeast(1f)).toInt().coerceAtLeast(0)
            val pxH = ((b - t) * sourceBitmap.height / h.coerceAtLeast(1f)).toInt().coerceAtLeast(0)
            val badgeText = "${pxW} × ${pxH} PX"
            monoPaint.textSize = 11f * textScale
            val tw = monoPaint.measureText(badgeText)
            val badgeW = tw + dp(24f)
            val badgeH = dp(24f)
            var bx = l
            if (bx + badgeW > w - dp(8f)) bx = (w - dp(8f) - badgeW).coerceAtLeast(dp(8f))
            var by = t - badgeH - dp(8f)
            if (by < barRect.bottom + dp(4f)) by = b + dp(8f)
            if (by + badgeH > h - dp(8f)) by = (t + dp(8f)).coerceAtMost(h - badgeH)
            paint.style = Paint.Style.FILL
            paint.color = ink
            canvas.drawRoundRect(bx, by, bx + badgeW, by + badgeH, dp(2f), dp(2f), paint)
            paint.color = lime
            canvas.drawRect(bx + dp(7f), by + dp(9f), bx + dp(13f), by + dp(15f), paint)
            monoPaint.color = paper
            canvas.drawText(badgeText, bx + dp(17f), by + dp(16.5f), monoPaint)
        } else {
            // Light scrim + centered instruction pill before first drag.
            paint.style = Paint.Style.FILL
            paint.color = 0x45000000
            canvas.drawRect(0f, barRect.bottom, w, h, paint)

            val hint = "按住屏幕拖拽，框选需要截图的区域"
            textPaint.textSize = 13f * textScale
            val hw = textPaint.measureText(hint) + dp(36f)
            val hh = dp(40f)
            val hl = (w - hw) / 2f
            val ht = (h - hh) / 2f
            paint.color = ink
            canvas.drawRoundRect(hl, ht, hl + hw, ht + hh, dp(3f), dp(3f), paint)
            paint.color = amber
            canvas.drawRect(hl + dp(10f), ht + dp(16f), hl + dp(18f), ht + dp(24f), paint)
            textPaint.color = paper
            canvas.drawText(hint, hl + dp(24f), ht + dp(25.5f), textPaint)
        }

        // Top command bar.
        paint.style = Paint.Style.FILL
        paint.color = 0xF20B0C0A.toInt()
        canvas.drawRoundRect(barRect, dp(3f), dp(3f), paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(1f)
        paint.color = 0x55F5F4F0
        canvas.drawRoundRect(barRect, dp(3f), dp(3f), paint)

        // Left lime square + label (drawn only if enough room left of buttons).
        paint.style = Paint.Style.FILL
        paint.color = lime
        canvas.drawRect(barRect.left + dp(12f), barRect.centerY() - dp(4f), barRect.left + dp(20f), barRect.centerY() + dp(4f), paint)
        val labelText = "框选截图"
        textPaint.textSize = 12f * textScale
        if (cancelRect.left - (barRect.left + dp(32f)) > textPaint.measureText(labelText) + dp(8f)) {
            textPaint.color = paper
            canvas.drawText(labelText, barRect.left + dp(26f), barRect.centerY() + dp(4.5f), textPaint)
        }

        drawButton(canvas, cancelRect, "取消", paper, ink, pressedButton == 1)
        drawButton(canvas, fullRect, "全屏", paper, ink, pressedButton == 2)
        drawButton(
            canvas,
            confirmRect,
            "确认添加",
            if (hasSelection) lime else 0xFF3A3C37.toInt(),
            if (hasSelection) ink else 0xFF8C8E88.toInt(),
            pressedButton == 3,
        )
    }

    private fun drawButton(canvas: Canvas, r: RectF, label: String, bg: Int, fg: Int, pressed: Boolean) {
        paint.style = Paint.Style.FILL
        paint.color = bg
        canvas.drawRoundRect(r, dp(2f), dp(2f), paint)
        if (bg == paper) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = dp(1f)
            paint.color = 0x88F5F4F0.toInt()
            canvas.drawRoundRect(r, dp(2f), dp(2f), paint)
        }
        textPaint.textSize = 12.5f * textScale
        textPaint.color = fg
        textPaint.textAlign = Paint.Align.CENTER
        canvas.drawText(label, r.centerX(), r.centerY() + dp(4.5f), textPaint)
        textPaint.textAlign = Paint.Align.LEFT
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x
        val y = event.y
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                pressedButton = when {
                    cancelRect.contains(x, y) -> 1
                    fullRect.contains(x, y) -> 2
                    confirmRect.contains(x, y) -> 3
                    else -> 0
                }
                if (pressedButton == 0 && !barRect.contains(x, y)) {
                    dragging = true
                    dragStartX = x
                    dragStartY = y
                    selRect.set(x, y, x, y)
                    hasSelection = true
                    invalidate()
                }
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (dragging) {
                    selRect.set(min(dragStartX, x), min(dragStartY, y), max(dragStartX, x), max(dragStartY, y))
                    invalidate()
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                performClick()
                if (pressedButton != 0) {
                    val id = pressedButton
                    pressedButton = 0
                    invalidate()
                    when (id) {
                        1 -> if (cancelRect.contains(x, y)) onCancel()
                        2 -> if (fullRect.contains(x, y)) {
                            selRect.set(0f, 0f, width.toFloat(), height.toFloat())
                            hasSelection = true
                            invalidate()
                        }
                        3 -> if (confirmRect.contains(x, y) && hasSelection &&
                            selRect.width() >= dp(8f) && selRect.height() >= dp(8f)
                        ) {
                            onConfirm(RectF(selRect))
                        }
                    }
                } else if (dragging) {
                    dragging = false
                    if (selRect.width() < dp(10f) || selRect.height() < dp(10f)) {
                        hasSelection = false
                    } else {
                        selRect.left = selRect.left.coerceIn(0f, width.toFloat())
                        selRect.right = selRect.right.coerceIn(0f, width.toFloat())
                        selRect.top = selRect.top.coerceIn(0f, height.toFloat())
                        selRect.bottom = selRect.bottom.coerceIn(0f, height.toFloat())
                    }
                    invalidate()
                }
                pressedButton = 0
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                dragging = false
                pressedButton = 0
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            onCancel()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }
}
