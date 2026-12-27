package com.refract.study.feature.bubble

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Point
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import com.refract.study.core.model.UserPreferences

/**
 * A lightweight custom-view overlay (no Compose tree) showing the 58dp Analysis OS square badge.
 * It can be dragged anywhere, is clamped inside safe insets, and settles to the nearest edge half-hidden.
 */
class BubbleWindow(
    private val context: Context,
    private val prefs: UserPreferences,
    private val onTap: () -> Unit,
    private val onDockChanged: (side: Int, yFraction: Float) -> Unit,
) {
    private val windowManager = context.getSystemService(WindowManager::class.java)
    private val density = context.resources.displayMetrics.density
    private val bubbleSize = (58f * density).toInt().coerceAtLeast(1)
    private val visiblePeek = (26f * density).toInt().coerceAtLeast(1)
    private var params: WindowManager.LayoutParams? = null
    private var view: BubbleView? = null
    private var screenWidth = 0
    private var screenHeight = 0
    private var topInset = 0
    private var bottomInset = 0
    private var side = prefs.bubbleSide.coerceIn(0, 1)
    private var yFraction = prefs.bubbleYFraction.coerceIn(0.03f, 0.97f)
    private var settleAnimator: ValueAnimator? = null

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop

    fun attach() {
        if (params != null) return
        refreshMetrics()
        val dock = EdgeDockMath.dockForFraction(screenWidth, screenHeight, bubbleSize, visiblePeek, side, yFraction, topInset, bottomInset)
        side = dock.side
        yFraction = dock.yFraction
        val layoutParams = WindowManager.LayoutParams(
            bubbleSize,
            bubbleSize,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dock.x
            y = dock.y
        }
        val bubble = BubbleView(context, bubbleSize, density).apply {
            onTapListener = { onTap() }
            onDragListener = { downX, downY, rawX, rawY, startX, startY, velocityX, dragging ->
                handleTouch(downX, downY, rawX, rawY, startX, startY, velocityX, dragging)
            }
        }
        runCatching {
            windowManager.addView(bubble, layoutParams)
            params = layoutParams
            view = bubble
        }
    }

    fun isAttached(): Boolean = params != null && view != null

    fun detach() {
        settleAnimator?.cancel()
        settleAnimator = null
        val v = view
        view = null
        params = null
        if (v != null) runCatching { windowManager.removeView(v) }
    }

    fun onConfigurationChanged() {
        val p = params ?: return
        refreshMetrics()
        settleAnimator?.cancel()
        val dock = EdgeDockMath.dockForFraction(screenWidth, screenHeight, bubbleSize, visiblePeek, side, yFraction, topInset, bottomInset)
        p.x = dock.x
        p.y = dock.y
        view?.let { runCatching { windowManager.updateViewLayout(it, p) } }
    }

    private var lastTouch = TouchState()

    private data class TouchState(
        val downTime: Long = 0L,
        val downRawX: Float = 0f,
        val downRawY: Float = 0f,
        val startX: Int = 0,
        val startY: Int = 0,
        val dragging: Boolean = false,
    )

    private fun handleTouch(
        downX: Float, downY: Float,
        rawX: Float, rawY: Float,
        startX: Int, startY: Int,
        velocityX: Float, dragging: Boolean,
    ): Boolean {
        val p = params ?: return false
        val v = view ?: return false
        if (!dragging) return false
        settleAnimator?.cancel()
        p.x = EdgeDockMath.dragXClamp(startX + (rawX - downX).toInt(), screenWidth, bubbleSize, visiblePeek)
        p.y = EdgeDockMath.clampY(startY + (rawY - downY).toInt(), screenHeight, bubbleSize, topInset, bottomInset)
        runCatching { windowManager.updateViewLayout(v, p) }
        if (prefs.reduceMotion) {
            return true
        }
        return true
    }

    private fun settle(currentX: Int, velocityX: Float, currentY: Int) {
        val p = params ?: return
        val v = view ?: return
        val targetSide = EdgeDockMath.chooseSide(currentX, bubbleSize, screenWidth, velocityX)
        val targetX = EdgeDockMath.dockedX(screenWidth, bubbleSize, visiblePeek, targetSide)
        val targetY = EdgeDockMath.clampY(currentY, screenHeight, bubbleSize, topInset, bottomInset)
        side = targetSide
        yFraction = EdgeDockMath.yFraction(targetY, screenHeight, bubbleSize, topInset, bottomInset)
        onDockChanged(side, yFraction)
        if (prefs.reduceMotion) {
            p.x = targetX
            p.y = targetY
            runCatching { windowManager.updateViewLayout(v, p) }
            return
        }
        settleAnimator?.cancel()
        val animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 240L
            interpolator = DecelerateInterpolator(1.6f)
            addUpdateListener { anim ->
                val f = anim.animatedValue as Float
                p.x = (currentX + (targetX - currentX) * f).toInt()
                p.y = (currentY + (targetY - currentY) * f).toInt()
                runCatching { windowManager.updateViewLayout(v, p) }
            }
        }
        settleAnimator = animator
        animator.start()
    }

    private fun refreshMetrics() {
        val bounds: Rect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            windowManager.currentWindowMetrics.bounds
        } else {
            val point = Point()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getRealSize(point)
            Rect(0, 0, point.x, point.y)
        }
        screenWidth = bounds.width().coerceAtLeast(1)
        screenHeight = bounds.height().coerceAtLeast(1)
        topInset = dimensionById("status_bar_height", (22f * density).toInt())
        bottomInset = dimensionById("navigation_bar_height", (36f * density).toInt())
    }

    private fun dimensionById(name: String, fallback: Int): Int {
        val id = context.resources.getIdentifier(name, "dimen", "android")
        return if (id > 0) context.resources.getDimensionPixelSize(id) else fallback
    }

    inner class BubbleView(
        context: Context,
        private val sizePx: Int,
        private val density: Float,
    ) : FrameLayout(context) {
        var onTapListener: (() -> Unit)? = null
        var onDragListener: ((downX: Float, downY: Float, rawX: Float, rawY: Float, startX: Int, startY: Int, velocityX: Float, dragging: Boolean) -> Unit)? = null

        private var downRawX = 0f
        private var downRawY = 0f
        private var downX = 0f
        private var downY = 0f
        private var startX = 0
        private var startY = 0
        private var dragging = false
        private var lastX = 0f
        private var lastTime = 0L
        private var velocityX = 0f
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rect = RectF()
        private val innerRect = RectF()
        private val badgeOuterRect = RectF()
        private val badgeInnerRect = RectF()
        private val infinity = Path()

        init {
            setWillNotDraw(false)
            background = GradientDrawable().apply { setColor(Color.TRANSPARENT) }
        }

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            setMeasuredDimension(sizePx, sizePx)
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()

            val labBlack = 0xFF0B0C0A.toInt()
            val labPaper = 0xFFF5F4F0.toInt()
            val signalLime = 0xFFC0E332.toInt()
            val signalAmber = 0xFFE47E19.toInt()

            // Matte square badge (~10% corner radius), inset so shadow and amber tag stay inside bounds.
            val inset = 4f * density
            val left = inset
            val top = inset
            val right = w - inset
            val bottom = h - inset
            val badgeW = right - left
            val badgeH = bottom - top
            val corner = badgeW * 0.10f
            rect.set(left, top, right, bottom)

            // Restrained layered shadow (no glow).
            paint.style = Paint.Style.FILL
            paint.color = labBlack
            paint.alpha = 12
            canvas.drawRoundRect(left - 1f * density, top + 1f * density, right + 1f * density, bottom + 3.4f * density, corner + 1f * density, corner + 1f * density, paint)
            paint.alpha = 16
            canvas.drawRoundRect(left - 0.5f * density, top + 1f * density, right + 0.5f * density, bottom + 2.4f * density, corner + 0.5f * density, corner + 0.5f * density, paint)
            paint.alpha = 24
            canvas.drawRoundRect(left, top + 1.2f * density, right, bottom + 1.2f * density, corner, corner, paint)

            // Near-black matte body.
            paint.alpha = 252
            paint.color = labBlack
            canvas.drawRoundRect(rect, corner, corner, paint)

            // Crisp hairline outlines: outer dark keyline + faint inner light rule.
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1f * density
            paint.color = labBlack
            paint.alpha = 0x55
            canvas.drawRoundRect(rect, corner, corner, paint)
            val innerInset = 1.4f * density
            paint.color = labPaper
            paint.alpha = 0x24
            innerRect.set(left + innerInset, top + innerInset, right - innerInset, bottom - innerInset)
            canvas.drawRoundRect(
                innerRect,
                (corner - innerInset).coerceAtLeast(0f),
                (corner - innerInset).coerceAtLeast(0f),
                paint,
            )

            // Crisp white infinity emblem with micro + / - laboratory marks.
            val ew = badgeW * 0.58f
            val eh = ew * 0.62f
            val ex = (left + right) * 0.5f - ew * 0.5f
            val ey = (top + bottom) * 0.5f - eh * 0.5f - 2.2f * density
            infinity.rewind()
            infinity.apply {
                moveTo(ex + ew * 0.50f, ey + eh * 0.50f)
                cubicTo(ex + ew * 0.39f, ey + eh * 0.24f, ex + ew * 0.13f, ey + eh * 0.24f, ex + ew * 0.13f, ey + eh * 0.50f)
                cubicTo(ex + ew * 0.13f, ey + eh * 0.76f, ex + ew * 0.39f, ey + eh * 0.76f, ex + ew * 0.50f, ey + eh * 0.50f)
                cubicTo(ex + ew * 0.61f, ey + eh * 0.24f, ex + ew * 0.87f, ey + eh * 0.24f, ex + ew * 0.87f, ey + eh * 0.50f)
                cubicTo(ex + ew * 0.87f, ey + eh * 0.76f, ex + ew * 0.61f, ey + eh * 0.76f, ex + ew * 0.50f, ey + eh * 0.50f)
            }
            paint.style = Paint.Style.STROKE
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeJoin = Paint.Join.ROUND
            paint.strokeWidth = ew * 0.115f
            paint.color = labPaper
            paint.alpha = 255
            canvas.drawPath(infinity, paint)

            val symbolHalf = ew * 0.05f
            val cyMark = ey + eh * 0.50f
            val plusX = ex + ew * 0.285f
            val minusX = ex + ew * 0.715f
            paint.strokeWidth = (ew * 0.042f).coerceAtLeast(1f)
            canvas.drawLine(plusX - symbolHalf, cyMark, plusX + symbolHalf, cyMark, paint)
            canvas.drawLine(plusX, cyMark - symbolHalf, plusX, cyMark + symbolHalf, paint)
            canvas.drawLine(minusX - symbolHalf, cyMark, minusX + symbolHalf, cyMark, paint)

            // Tiny signal-lime active square + micro status rule at lower-left inside badge.
            paint.style = Paint.Style.FILL
            val limeSize = 4.8f * density
            val limeLeft = left + badgeW * 0.15f
            val limeTop = bottom - badgeH * 0.15f - limeSize
            paint.color = signalLime
            paint.alpha = 255
            canvas.drawRect(limeLeft, limeTop, limeLeft + limeSize, limeTop + limeSize, paint)
            paint.color = labPaper
            paint.alpha = 0x66
            canvas.drawRect(
                limeLeft + limeSize + 2f * density,
                limeTop + limeSize * 0.36f,
                limeLeft + limeSize + 8.5f * density,
                limeTop + limeSize * 0.64f,
                paint,
            )

            // Amber square status badge on upper-right corner with dark cutout keyline.
            val badgeSize = 8.5f * density
            val badgeCx = right - 2.2f * density
            val badgeCy = top + 2.2f * density
            paint.color = labBlack
            paint.alpha = 255
            badgeOuterRect.set(
                badgeCx - badgeSize * 0.5f - 1.4f * density,
                badgeCy - badgeSize * 0.5f - 1.4f * density,
                badgeCx + badgeSize * 0.5f + 1.4f * density,
                badgeCy + badgeSize * 0.5f + 1.4f * density,
            )
            canvas.drawRoundRect(badgeOuterRect, 2f * density, 2f * density, paint)
            paint.color = signalAmber
            badgeInnerRect.set(
                badgeCx - badgeSize * 0.5f,
                badgeCy - badgeSize * 0.5f,
                badgeCx + badgeSize * 0.5f,
                badgeCy + badgeSize * 0.5f,
            )
            canvas.drawRoundRect(badgeInnerRect, 1.4f * density, 1.4f * density, paint)
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            val p = params ?: return false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    downX = event.rawX
                    downY = event.rawY
                    startX = p.x
                    startY = p.y
                    lastX = event.rawX
                    lastTime = SystemClock.uptimeMillis()
                    velocityX = 0f
                    dragging = false
                    settleAnimator?.cancel()
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    if (!dragging && (kotlin.math.abs(dx) > touchSlop || kotlin.math.abs(dy) > touchSlop)) {
                        dragging = true
                    }
                    val now = SystemClock.uptimeMillis()
                    val dt = (now - lastTime).coerceAtLeast(1L)
                    velocityX = 0.25f * velocityX + 0.75f * ((event.rawX - lastX) / dt * 1000f)
                    lastX = event.rawX
                    lastTime = now
                    if (dragging) {
                        onDragListener?.invoke(downRawX, downRawY, event.rawX, event.rawY, startX, startY, velocityX, true)
                    }
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (dragging) {
                        settle(p.x, velocityX, p.y)
                    } else if (event.actionMasked == MotionEvent.ACTION_UP) {
                        performClick()
                    }
                    dragging = false
                    return true
                }
            }
            return super.onTouchEvent(event)
        }

        override fun performClick(): Boolean {
            super.performClick()
            onTapListener?.invoke()
            return true
        }
    }

    private fun Int.withAlpha(alpha: Int): Int = Color.argb(alpha, Color.red(this), Color.green(this), Color.blue(this))
}
