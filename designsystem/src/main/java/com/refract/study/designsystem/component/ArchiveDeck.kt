package com.refract.study.designsystem.component

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.graphics.Typeface
import android.text.SpannableString
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.BackgroundColorSpan
import android.view.Choreographer
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.refract.study.designsystem.theme.Refract
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private val RailInk = Color(0xFF0B0C0A)
private val RailPaper = Color(0xFFF5F4F0)

data class ArchiveDeckItem(
    val id: Long,
    val code: String,
    val stickerCode: String,
    val typeCode: String,
    val typeLabel: String,
    val title: String,
    val body: AnnotatedString,
    val tags: List<String>,
    val metaLabel: String,
    val metaValue: String,
    val dateLabel: String,
    val pinned: Boolean = false,
    val running: Boolean = false,
    val selected: Boolean = false,
)

/** Parameters anchored from user's tuned Web JSON (reference stage 630 x 758 CSS px). */
data class ArchiveRailParams(
    val perspective: Float = 3400f,
    val perspOriginX: Float = 4f,
    val perspOriginY: Float = 0f,
    val pitch: Float = -15f,
    val yaw: Float = -56f,
    val roll: Float = -3f,
    val rigX: Float = 43f,
    val rigY: Float = 61f,
    val rigScale: Float = 1f,
    val cardW: Float = 221f,
    val cardH: Float = 158f,
    val cardThick: Float = 16f,
    val cardYaw: Float = 90f,
    val cardPitch: Float = 0f,
    val cardRoll: Float = 0f,
    val spacing: Float = 96f,
    val fanPerSlot: Float = 0f,
    val baseRowZ: Float = 0f,
    val laneGapZ: Float = 250f,
    val mainLaneIndex: Int = 3,
    val auxVisible: Boolean = true,
    val auxOpacity: Float = 1f,
    val protrudeUpY: Float = 135f,
    val protrudeZ: Float = 0f,
    val bellSigma: Float = 0.85f,
    val curveBaseZ: Float = 0f,
    val protrudeScale: Float = 0.05f,
    val titleGain: Float = 1.55f,
    val titleBias: Float = -0.08f,
    val auxProtrudeRatio: Float = 0.22f,
    val selectLiftY: Float = -401f,
    val selectZ: Float = 0f,
    val selectScale: Float = 1.28f,
    val selectCardDeltaH: Float = 0f,
    val selectYaw: Float = 50f,
    val selectExtraZOnly: Float = 0f,
    val slideDuration: Float = 440f,
    val liftDuration: Float = 620f,
    val unfoldDuration: Float = 540f,
    val unfoldDelay: Float = 170f,
    val flapHeight: Float = 158f,
    val flapClosedAngle: Float = -90f,
    val friction: Float = 4.3f,
)

/**
 * Exact CSS-equivalent 3D matrix carousel driven by user's tuned parameters:
 *  - perspective + perspective-origin projection, Rx(pitch)*Ry(yaw)*Rz(roll) camera rig
 *  - 5 parallel Z lanes sharing one continuous X translation (only main lane holds real notes)
 *  - vertical upward slide protrusion (Y = -bell*protrudeUpY), core title alpha follows protrusion
 *  - click lifts selected card along vertical Y by selectLiftY, rotates to selectYaw, unfolds preview flap
 */
@Composable
fun ArchiveDeck(
    items: List<ArchiveDeckItem>,
    modifier: Modifier = Modifier,
    onOpenItem: (Long) -> Unit,
    onToggleSelect: ((Long) -> Unit)? = null,
) {
    if (items.isEmpty()) return
    val c = Refract.colors
    val motion = Refract.motionEnabled
    val params = remember { ArchiveRailParams() }
    var viewRef by remember { mutableStateOf<RailCarouselView?>(null) }
    var focusedIndex by remember { mutableIntStateOf(0) }
    var liftedIndex by remember { mutableStateOf(-1) }
    var trackFraction by remember { mutableFloatStateOf(0f) }

    val isLifted = liftedIndex in items.indices
    val displayItem = items[if (isLifted) liftedIndex else focusedIndex.coerceIn(0, items.lastIndex)]

    Column(modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    RailCarouselView(ctx).also { v ->
                        viewRef = v
                        v.onFocusChanged = { focusedIndex = it }
                        v.onLiftedChanged = { liftedIndex = it }
                        v.onTrackFraction = { trackFraction = it }
                        v.updateData(items, motionEnabled = motion, params, onOpenItem)
                    }
                },
                update = { v ->
                    v.onFocusChanged = { focusedIndex = it }
                    v.onLiftedChanged = { liftedIndex = it }
                    v.onTrackFraction = { trackFraction = it }
                    v.updateData(items, motion, params, onOpenItem)
                },
            )
        }

        Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 10.dp, top = 2.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .semantics {
                        contentDescription = "档案滑轨"
                        progressBarRangeInfo = ProgressBarRangeInfo(trackFraction.coerceIn(0f, 1f), 0f..1f)
                        setProgress { target ->
                            viewRef?.setTrackFraction(target)
                            true
                        }
                    },
                contentAlignment = Alignment.CenterStart,
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(items.size) {
                            detectHorizontalDragGestures { change, _ ->
                                change.consume()
                                viewRef?.setTrackFraction((change.position.x / size.width).coerceIn(0f, 1f))
                            }
                        }
                        .pointerInput(items.size) {
                            detectTapGestures { offset ->
                                viewRef?.glideToFraction((offset.x / size.width).coerceIn(0f, 1f))
                            }
                        },
                ) {
                    val cy = size.height * 0.62f
                    drawLine(c.inkPrimary.copy(alpha = 0.32f), Offset(0f, cy), Offset(size.width, cy), 1.dp.toPx())
                    repeat(32) { i ->
                        val x = (i / 31f) * size.width
                        drawLine(
                            c.inkPrimary.copy(alpha = 0.32f),
                            Offset(x, cy - if (i % 4 == 0) 7.dp.toPx() else 3.dp.toPx()),
                            Offset(x, cy + 4.dp.toPx()),
                            1.dp.toPx(),
                        )
                    }
                    val hx = trackFraction.coerceIn(0f, 1f) * size.width
                    drawRect(c.amber, Offset(hx - 7.dp.toPx(), cy + 5.dp.toPx()), Size(14.dp.toPx(), 3.dp.toPx()))
                    drawRect(RailInk, Offset(hx - 4.dp.toPx(), cy - 7.dp.toPx()), Size(8.dp.toPx(), 14.dp.toPx()))
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (isLifted) "已抽出 ${displayItem.code}" else "当前 ${displayItem.code} · 点卡片抽出",
                    style = Refract.type.monoSmall.copy(fontSize = 9.sp),
                    color = c.inkTertiary,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (onToggleSelect != null) {
                    val selText = if (displayItem.selected) "已选" else "选择"
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(2.dp))
                            .background(if (displayItem.selected) RailInk else c.glassFillStrong)
                            .border(1.dp, c.glassStroke, RoundedCornerShape(2.dp))
                            .clickable { onToggleSelect(displayItem.id) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        Text(selText, style = Refract.type.bodySmall.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold), color = if (displayItem.selected) RailPaper else c.inkPrimary)
                    }
                    Spacer(Modifier.width(8.dp))
                }
                if (isLifted) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(2.dp))
                            .background(c.glassFillStrong)
                            .border(1.dp, c.glassStroke, RoundedCornerShape(2.dp))
                            .clickable { viewRef?.retract() }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        Text("放回矩阵", style = Refract.type.bodySmall.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold), color = c.inkPrimary)
                    }
                    Spacer(Modifier.width(8.dp))
                    RailBlackButton("打开档案") { viewRef?.openCurrent() }
                } else {
                    RailBlackButton("抽出档案") { viewRef?.liftFocused() }
                }
            }
        }
    }
}

@Composable
private fun RailBlackButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(2.dp))
            .background(RailInk)
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(4.dp).background(Color(0xFFC0E332)))
            Spacer(Modifier.width(6.dp))
            Text(label, style = Refract.type.bodySmall.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold), color = RailPaper)
        }
    }
}

private class RailLayouts(val core: StaticLayout, val title: StaticLayout, val body: StaticLayout)
private class RailSlot {
    var isMain = false
    var itemIndex = -1
    val m = FloatArray(16)
    val fx = FloatArray(4)
    val fy = FloatArray(4)
    val bx = FloatArray(4)
    val by = FloatArray(4)
    var centerZ = 0f
    var screenX = 0f
    var screenY = 0f
    var safetyY = 0f
    val worldM = FloatArray(16)
}

@SuppressLint("ViewConstructor")
private class RailCarouselView(context: Context) : View(context) {
    private val density = resources.displayMetrics.density
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val p = ArchiveRailParams()

    private var items: List<ArchiveDeckItem> = emptyList()
    private var motionEnabled = true
    private var onOpenItem: (Long) -> Unit = {}
    var onFocusChanged: ((Int) -> Unit)? = null
    var onLiftedChanged: ((Int) -> Unit)? = null
    var onTrackFraction: ((Float) -> Unit)? = null

    private var position = 7.2f
    private var velocity = 0f
    private var selectedIndex = -1
    private var openTarget = false
    private var liftT = 0f
    private var unfoldT = 0f

    private var glideFrom = 0f
    private var glideTo = 0f
    private var glideProgress = 1f
    private var glideDurMs = 440f
    private var liftProgStart = 0f
    private var liftTarget = 0f
    private var liftProg = 1f
    private var liftCurDurMs = 620f
    private var unfoldProgStart = 0f
    private var unfoldTarget = 0f
    private var unfoldCurDurMs = 540f
    private var unfoldDelayMsLeft = 0f
    private var unfoldProg = 1f

    private var focusedIndexInternal = 0
    private var labelProgress = 1f
    private var animating = false
    private var frameCount = 0
    private var lastTimeNs = 0L
    private var idleTime = 0f

    private var downX = 0f
    private var downY = 0f
    private var startPos = 0f
    private var lastMoveT = 0L
    private var moved = false
    private var downCard = -1
    private var lastTapX = 0f
    private var lastTapY = 0f
    private var pendingTouch = false
    private var velocityTracker: VelocityTracker? = null

    private val selectedIds = HashSet<Long>()
    private val layoutCache = HashMap<Long, RailLayouts>()
    private val slots = Array(80) { RailSlot() }
    private var slotCount = 0
    private val drawOrder = IntArray(80)
    private val hitOrder = IntArray(80)
    private var hitCount = 0

    // Matrix math buffers (column vector convention, row-major storage: m[r*4+c]).
    private val mRigRot = FloatArray(16)
    private val mRig = FloatArray(16)
    private val mTmp = FloatArray(16)
    private val mTmp2 = FloatArray(16)
    private val mRotY = FloatArray(16)
    private val mRotX = FloatArray(16)
    private val mRotZ = FloatArray(16)
    private val mScale = FloatArray(16)
    private val mWorkA = FloatArray(16)
    private val mWorkB = FloatArray(16)
    private val mFinal = FloatArray(16)
    private val mScreenMatrix = Matrix()
    private val srcRect = floatArrayOf(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f)
    private val quadPath = Path()
    private val qx = FloatArray(4)
    private val qy = FloatArray(4)

    // Paints — layout coordinates are in local CSS px of cardW x cardH, mapped via homography.
    private val facePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.rgb(248, 247, 243)
    }
    private val backPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.rgb(214, 209, 199) }
    private val sidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.rgb(192, 186, 175) }
    private val topPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.rgb(255, 255, 255) }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = AndroidColor.argb(70, 11, 12, 10)
    }
    private val inkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.rgb(11, 12, 10) }
    private val decoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.argb(28, 11, 12, 10) }
    private val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.rgb(245, 244, 240) }
    private val tagBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = AndroidColor.argb(90, 11, 12, 10)
    }
    private val subTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.rgb(89, 91, 85)
        textSize = 8.5f
        typeface = Typeface.MONOSPACE
        isFakeBoldText = true
    }
    private val whiteTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.rgb(245, 244, 240)
        textSize = 8.5f
        typeface = Typeface.MONOSPACE
        isFakeBoldText = true
    }
    private val timeTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.rgb(245, 244, 240)
        textSize = 8f
        typeface = Typeface.MONOSPACE
        isFakeBoldText = true
    }
    private val tagTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.rgb(11, 12, 10)
        textSize = 8.5f
        isFakeBoldText = true
    }
    private val previewLabelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.rgb(110, 112, 105)
        textSize = 7.5f
        typeface = Typeface.MONOSPACE
        isFakeBoldText = true
    }

    fun updateData(newItems: List<ArchiveDeckItem>, motionEnabled: Boolean, params: ArchiveRailParams, open: (Long) -> Unit) {
        val changed = items.map { it.id } != newItems.map { it.id }
        val selChanged = items.map { it.selected } != newItems.map { it.selected }
        items = newItems
        this.motionEnabled = motionEnabled
        onOpenItem = open
        if (selChanged || changed) {
            selectedIds.clear()
            newItems.forEach { if (it.selected) selectedIds.add(it.id) }
        }
        if (changed) {
            layoutCache.clear()
            position = min(7.2f, (items.size - 1).coerceAtLeast(0).toFloat())
            selectedIndex = -1
            openTarget = false
            liftT = 0f; unfoldT = 0f
            glideProgress = 1f
            velocity = 0f
            stopLoop()
        }
        invalidate()
    }

    fun setTrackFraction(fraction: Float) {
        val f = fraction.coerceIn(0f, 1f)
        glideProgress = 1f
        velocity = 0f
        position = f * (items.size - 1).coerceAtLeast(0)
        if (openTarget) retract()
        updateFocusIndex()
        onTrackFraction?.invoke(f)
        invalidate()
    }

    fun glideToFraction(fraction: Float) {
        val target = fraction.coerceIn(0f, 1f) * (items.size - 1).coerceAtLeast(0)
        glideFrom = position
        glideTo = target
        glideDurMs = p.slideDuration
        glideProgress = if (motionEnabled && p.slideDuration > 0f) 0f else 1f
        if (openTarget) retract()
        if (glideProgress < 1f) startLoop() else { position = target; updateFocusIndex(); invalidate() }
    }

    fun liftFocused() {
        if (items.isEmpty()) return
        updateFocusIndex()
        liftNote(focusedIndexInternal)
    }

    private fun liftNote(index: Int) {
        if (index !in items.indices) return
        selectedIndex = index
        openTarget = true
        velocity = 0f
        glideFrom = position
        glideTo = index.toFloat()
        glideDurMs = p.slideDuration
        glideProgress = if (motionEnabled && p.slideDuration > 0f) 0f else 1f
        liftProgStart = liftT
        liftTarget = 1f
        liftCurDurMs = p.liftDuration.coerceAtLeast(1f)
        liftProg = if (motionEnabled && p.liftDuration > 0f) 0f else 1f
        unfoldProgStart = unfoldT
        unfoldTarget = 1f
        unfoldCurDurMs = p.unfoldDuration.coerceAtLeast(1f)
        unfoldProg = if (motionEnabled) 0f else 1f
        unfoldDelayMsLeft = if (motionEnabled) p.unfoldDelay.coerceAtLeast(0f) else 0f
        onLiftedChanged?.invoke(selectedIndex)
        if (!motionEnabled) { liftT = 1f; unfoldT = 1f; position = index.toFloat(); glideProgress = 1f; liftProg = 1f }
        startLoop()
    }

    fun retract() {
        if (selectedIndex < 0 && liftT <= 0f) return
        openTarget = false
        liftProgStart = liftT
        liftTarget = 0f
        liftProg = 0f
        liftCurDurMs = (p.liftDuration * 0.72f).coerceAtLeast(1f)
        unfoldProgStart = unfoldT
        unfoldTarget = 0f
        unfoldProg = 0f
        unfoldCurDurMs = min(p.unfoldDuration, 200f).coerceAtLeast(1f)
        unfoldDelayMsLeft = 0f
        if (!motionEnabled) {
            liftT = 0f; unfoldT = 0f; selectedIndex = -1
            onLiftedChanged?.invoke(-1)
            stopLoop()
            invalidate()
        } else startLoop()
    }

    fun openCurrent() {
        val idx = if (selectedIndex in items.indices) selectedIndex else focusedIndexInternal.coerceIn(0, (items.lastIndex).coerceAtLeast(0))
        if (items.isNotEmpty() && idx in items.indices) onOpenItem(items[idx].id)
    }

    private fun startLoop() {
        if (motionEnabled && !animating) {
            animating = true
            frameCount = 0
            lastTimeNs = 0L
            Choreographer.getInstance().postFrameCallback(frameCallback)
        }
    }

    private fun stopLoop() {
        if (animating) {
            animating = false
            Choreographer.getInstance().removeFrameCallback(frameCallback)
        }
    }

    override fun onDetachedFromWindow() { stopLoop(); super.onDetachedFromWindow() }

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(now: Long) {
            if (!animating) return
            frameCount++
            val canContinue = frameCount < 600
            val dt = (if (lastTimeNs == 0L) 0.016f else ((now - lastTimeNs) / 1_000_000_000f)).coerceIn(0.016f, 0.05f)
            lastTimeNs = now
            val frameMs = dt * 1000f
            idleTime += dt
            var busy = false

            if (glideProgress < 1f) {
                glideProgress = (glideProgress + frameMs / glideDurMs.coerceAtLeast(1f)).coerceIn(0f, 1f)
                position = glideFrom + (glideTo - glideFrom) * easeOutCubic(glideProgress)
                busy = true
            } else if (!motionEnabled || abs(velocity) > 0.015f) {
                if (motionEnabled && abs(velocity) > 0.015f) {
                    position += velocity * dt
                    velocity *= exp(-p.friction.coerceAtLeast(0.5f) * dt)
                    val maxP = (items.size - 1).coerceAtLeast(0).toFloat()
                    if (position < 0f) { position *= 0.5f; velocity *= 0.35f }
                    if (position > maxP) { position = maxP + (position - maxP) * 0.5f; velocity *= 0.35f }
                    busy = true
                }
            }

            // Time-based lift & unfold progression (frame-rate independent, exact ms durations).
            if (liftProg < 1f) {
                liftProg = (liftProg + frameMs / liftCurDurMs.coerceAtLeast(1f)).coerceIn(0f, 1f)
                liftT = liftProgStart + (liftTarget - liftProgStart) * easeOutCubic(liftProg)
                busy = true
            }
            if (unfoldDelayMsLeft > 0f) {
                unfoldDelayMsLeft = (unfoldDelayMsLeft - frameMs).coerceAtLeast(0f)
                busy = true
            } else if (unfoldProg < 1f) {
                unfoldProg = (unfoldProg + frameMs / unfoldCurDurMs.coerceAtLeast(1f)).coerceIn(0f, 1f)
                unfoldT = unfoldProgStart + (unfoldTarget - unfoldProgStart) * easeOutCubic(unfoldProg)
                busy = true
            }

            if (!openTarget && liftProg >= 1f && unfoldProg >= 1f) {
                liftT = 0f; unfoldT = 0f
                if (selectedIndex != -1) { selectedIndex = -1; onLiftedChanged?.invoke(-1) }
            }

            updateFocusIndex()
            val maxP = (items.size - 1).coerceAtLeast(1).toFloat()
            onTrackFraction?.invoke((position / maxP).coerceIn(0f, 1f))
            invalidate()

            val stillAnimating = busy || (openTarget && (liftProg < 1f || unfoldProg < 1f || unfoldDelayMsLeft > 0f))
            if (canContinue && stillAnimating) {
                Choreographer.getInstance().postFrameCallback(this)
            } else {
                animating = false
                if (!openTarget) {
                    liftT = 0f; unfoldT = 0f
                    if (selectedIndex != -1) { selectedIndex = -1; onLiftedChanged?.invoke(-1) }
                } else {
                    liftT = 1f; unfoldT = 1f
                }
                updateFocusIndex()
                invalidate()
            }
        }
    }

    private fun updateFocusIndex() {
        val idx = position.roundToInt().coerceIn(0, (items.size - 1).coerceAtLeast(0))
        if (idx != focusedIndexInternal) {
            focusedIndexInternal = idx
            if (openTarget && idx != selectedIndex && abs(position - selectedIndex) > 1.1f) retract()
            onFocusChanged?.invoke(idx)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                velocityTracker?.recycle()
                velocityTracker = VelocityTracker.obtain().apply { addMovement(event) }
                downX = event.x; downY = event.y; startPos = position
                lastMoveT = System.currentTimeMillis()
                moved = false; downCard = -1
                glideProgress = 1f; velocity = 0f
                stopLoop()
                findTappedCard(event.x, event.y)?.let { downCard = it }
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                velocityTracker?.addMovement(event)
                val dx = event.x - downX
                if (!moved && abs(dx) > touchSlop && abs(dx) > abs(event.y - downY)) {
                    moved = true
                    parent?.requestDisallowInterceptTouchEvent(true)
                    if (openTarget) retract()
                }
                if (moved) {
                    val spacingPx = (p.spacing * currentUnitScale()).coerceAtLeast(8f)
                    val next = startPos - dx / spacingPx
                    val maxP = (items.size - 1).coerceAtLeast(0).toFloat()
                    position = if (next < 0f) next * 0.3f else if (next > maxP) maxP + (next - maxP) * 0.3f else next
                    updateFocusIndex()
                    onTrackFraction?.invoke((position / maxP.coerceAtLeast(1f)).coerceIn(0f, 1f))
                    invalidate()
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                velocityTracker?.addMovement(event)
                parent?.requestDisallowInterceptTouchEvent(false)
                if (moved) {
                    velocityTracker?.computeCurrentVelocity(1000)
                    val spacingPx = (p.spacing * currentUnitScale()).coerceAtLeast(8f)
                    velocity = (-(velocityTracker?.xVelocity ?: 0f) / spacingPx).coerceIn(-40f, 40f)
                    if (motionEnabled) startLoop() else { position = position.coerceIn(0f, (items.size - 1).coerceAtLeast(0).toFloat()); invalidate() }
                } else {
                    lastTapX = event.x; lastTapY = event.y; pendingTouch = true; performClick()
                }
                velocityTracker?.recycle(); velocityTracker = null
                moved = false
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                velocityTracker?.recycle(); velocityTracker = null
                moved = false
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        super.performClick()
        if (pendingTouch) {
            pendingTouch = false
            val hit = findTappedCard(lastTapX, lastTapY)
            if (hit != null) {
                if (openTarget && selectedIndex == hit && liftT > 0.6f) onOpenItem(items[hit].id)
                else liftNote(hit)
            } else if (openTarget) retract()
        } else if (items.isNotEmpty()) liftFocused()
        return true
    }

    private val flapScreenX = FloatArray(4)
    private val flapScreenY = FloatArray(4)
    private var hasFlapQuad = false

    private fun findTappedCard(x: Float, y: Float): Int? {
        if (openTarget && liftT > 0.6f && hasFlapQuad && pointInQuad(x, y, flapScreenX, flapScreenY)) return selectedIndex
        for (k in hitCount - 1 downTo 0) {
            val s = slots[hitOrder[k]]
            if (s.isMain && s.itemIndex in items.indices && pointInQuad(x, y, s.fx, s.fy)) return s.itemIndex
        }
        return null
    }

    private fun pointInQuad(x: Float, y: Float, qx: FloatArray, qy: FloatArray): Boolean {
        var pos = 0
        for (i in 0 until 4) {
            val j = (i + 1) % 4
            val cross = (qx[j] - qx[i]) * (y - qy[i]) - (qy[j] - qy[i]) * (x - qx[i])
            if (cross < 0) pos++ else pos--
        }
        return abs(pos) == 4
    }

    private fun easeOutCubic(t: Float): Float { val u = 1f - t.coerceIn(0f, 1f); return 1f - u * u * u }
    private fun bell(d: Float): Float {
        val s = if (abs(p.bellSigma) < 0.01f) 0.01f else abs(p.bellSigma)
        return exp(-(d * d) / (2f * s * s))
    }

    // Uniform scale relative to user's reference stage height (758 CSS px) so perspective ratios hold.
    private fun currentUnitScale(): Float = (height.coerceAtLeast(1)).toFloat() / 758f

    // ---- Exact CSS 4x4 matrix helpers (row-major, column-vector multiplication) ----
    private fun identity(m: FloatArray) {
        for (i in 0 until 16) m[i] = 0f
        m[0] = 1f; m[5] = 1f; m[10] = 1f; m[15] = 1f
    }
    private fun mul(a: FloatArray, b: FloatArray, out: FloatArray) {
        val tmp = FloatArray(16)
        for (r in 0 until 4) {
            for (c in 0 until 4) {
                tmp[r * 4 + c] = a[r * 4] * b[c] + a[r * 4 + 1] * b[4 + c] + a[r * 4 + 2] * b[8 + c] + a[r * 4 + 3] * b[12 + c]
            }
        }
        System.arraycopy(tmp, 0, out, 0, 16)
    }
    private fun makeTranslate(x: Float, y: Float, z: Float, m: FloatArray) {
        identity(m); m[3] = x; m[7] = y; m[11] = z
    }
    private fun makeRotX(deg: Float, m: FloatArray) {
        identity(m)
        val r = Math.toRadians(deg.toDouble()).toFloat()
        val c = cos(r); val s = sin(r)
        m[5] = c; m[6] = -s; m[9] = s; m[10] = c
    }
    private fun makeRotY(deg: Float, m: FloatArray) {
        identity(m)
        val r = Math.toRadians(deg.toDouble()).toFloat()
        val c = cos(r); val s = sin(r)
        m[0] = c; m[2] = s; m[8] = -s; m[10] = c
    }
    private fun makeRotZ(deg: Float, m: FloatArray) {
        identity(m)
        val r = Math.toRadians(deg.toDouble()).toFloat()
        val c = cos(r); val s = sin(r)
        m[0] = c; m[1] = -s; m[4] = s; m[5] = c
    }
    private fun makeScale(s: Float, m: FloatArray) {
        identity(m); m[0] = s; m[5] = s; m[10] = s
    }

    private fun transformPoint(m: FloatArray, x: Float, y: Float, z: Float, out: FloatArray) {
        out[0] = m[0] * x + m[1] * y + m[2] * z + m[3]
        out[1] = m[4] * x + m[5] * y + m[6] * z + m[7]
        out[2] = m[8] * x + m[9] * y + m[10] * z + m[11]
    }

    // CSS perspective projection with perspective-origin relative stage top-left.
    private var projOx = 0f
    private var projOy = 0f
    private var projP = 3400f
    private val pt3 = FloatArray(3)

    private fun projectToScreen(m: FloatArray, lx: Float, ly: Float, lz: Float, dst: FloatArray, idx: Int): Float {
        transformPoint(m, lx, ly, lz, pt3)
        val z = pt3[2]
        val w = (1f - z / projP).coerceAtLeast(0.05f)
        dst[idx * 2] = projOx + (pt3[0] - projOx) / w
        dst[idx * 2 + 1] = projOy + (pt3[1] - projOy) / w
        return z
    }

    private val tMain = FloatArray(3)
    private val laneMat = FloatArray(16)
    private val cardMat = FloatArray(16)
    private val worldMat = FloatArray(16)
    private val qScreenX = FloatArray(8)
    private val qScreenY = FloatArray(8)
    private val frontSrc = floatArrayOf(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (items.isEmpty() || width <= 0 || height <= 0) return
        canvas.save()
        canvas.clipRect(0f, 0f, width.toFloat(), height.toFloat())

        val unit = currentUnitScale()
        val w = width.toFloat(); val h = height.toFloat()
        projOx = w * p.perspOriginX / 100f
        projOy = h * p.perspOriginY / 100f
        projP = p.perspective * unit

        // Rig matrix: Translate(rigX%*w, rigY%*h, 0) * Rx(pitch) * Ry(yaw) * Rz(roll) * Scale(s)
        makeRotX(p.pitch, mRotX)
        makeRotY(p.yaw, mRotY)
        makeRotZ(p.roll, mRotZ)
        mul(mRotY, mRotZ, mWorkA)
        mul(mRotX, mWorkA, mRigRot)
        makeScale(p.rigScale * if (w > h) 1.68f else 1.22f, mScale)
        mul(mRigRot, mScale, mTmp)
        makeTranslate(w * p.rigX / 100f, h * p.rigY / 100f, 0f, mWorkB)
        mul(mWorkB, mTmp, mRig)

        // Build slots: 5 lanes li=0..4, lane offsetIndex = li - mainLaneIndex (exact geom=1 / user params).
        val mainLi = p.mainLaneIndex.coerceIn(0, 4)
        slotCount = 0
        for (li in 0 until 5) {
            if (li != mainLi && !p.auxVisible) continue
            val isMain = li == mainLi
            val laneZ = (li - mainLi) * p.laneGapZ * unit
            val laneOffsetX = -position * p.spacing * unit

            makeTranslate(laneOffsetX, 0f, laneZ, laneMat)
            mul(mRig, laneMat, mWorkA)
            System.arraycopy(mWorkA, 0, currentLaneBase, 0, 16)

            val itemsCount = items.size
            // Draw a window of columns around position for real lane, plus decorative slabs across wider range.
            val centerSlot = position.roundToInt()
            val span = if (isMain) 12 else 16
            for (k in -span..span) {
                val i = if (isMain) centerSlot + k else {
                    // Decorative lanes follow same slot coordinates so they align in parallel tracks.
                    centerSlot + k
                }
                if (i < -4 || i >= itemsCount + 4) continue
                if (isMain && i !in 0 until itemsCount) continue
                if (slotCount >= slots.size) break

                val d = i - position
                val s = bell(d)
                val cardWpx = p.cardW * unit
                val cardHpx = p.cardH * unit

                var x = i * p.spacing * unit
                var y = -s * p.protrudeUpY * unit
                var z = p.baseRowZ * unit - abs(d) * p.curveBaseZ * unit + s * p.protrudeZ * unit
                var cyaw = p.cardYaw + d * p.fanPerSlot
                var scale = 1f + s * p.protrudeScale
                var flapT = 0f

                if (isMain) {
                    val isSel = i == selectedIndex
                    val sT = if (isSel) liftT else 0f
                    if (sT > 0.001f) {
                        y = y * (1f - sT) + p.selectLiftY * unit * sT
                        x = x * (1f - sT) + (i * p.spacing * unit) * sT
                        z = z + (p.selectZ * unit - z) * sT + p.selectExtraZOnly * unit * sT
                        cyaw = cyaw + (p.selectYaw - cyaw) * sT
                        scale = scale * (1f - sT) + p.selectScale * sT
                        flapT = unfoldT
                    }
                    val slot = slots[slotCount]
                    slot.isMain = true
                    slot.itemIndex = i
                    // Selected card safety framing: shift its computed screen quad down if above top margin.
                    val mCard = composeCardMatrix(x, y, z, cyaw, cardWpx, cardHpx, scale, flapT)
                    fillSlotProjection(slot, mCard)
                    if (isSel && sT > 0.01f) {
                        // Compute current top/bottom screen extent of card + unfolded preview flap and clamp inside viewport.
                        val bounds = selectedVerticalBounds(cardWpx, cardHpx, faceH(cardHpx, sT), p.flapHeight * unit * (flapT.coerceIn(0f, 1f)), x, y, z, cyaw, scale)
                        val margin = 18f * density
                        var extraScreenY = 0f
                        if (bounds[0] < margin) extraScreenY = margin - bounds[0]
                        else if (bounds[1] > h - margin) extraScreenY = (h - margin) - bounds[1]
                        if (extraScreenY != 0f) {
                            slot.safetyY = extraScreenY
                            for (c in 0 until 4) { slot.fy[c] += extraScreenY; slot.by[c] += extraScreenY }
                            slot.screenY += extraScreenY
                        }
                    }
                    slotCount++
                } else {
                    // Decorative lane card: smaller vertical upward protrusion proportional to auxProtrudeRatio.
                    val auxY = -(s * p.protrudeUpY * unit) * p.auxProtrudeRatio
                    val auxZ = p.baseRowZ * unit + (s * p.protrudeZ * unit) * p.auxProtrudeRatio
                    val slot = slots[slotCount]
                    slot.isMain = false
                    slot.itemIndex = -1
                    val mCard = composeCardMatrix(i * p.spacing * unit, auxY, auxZ, p.cardYaw, cardWpx, cardHpx, 1f, 0f)
                    fillSlotProjection(slot, mCard)
                    slotCount++
                }
            }
        }

        // Sort slots by transformed world Z ascending (smaller Z farther -> drawn first), selected card last.
        for (i in 0 until slotCount) drawOrder[i] = i
        for (i in 1 until slotCount) {
            val o = drawOrder[i]
            val key = slots[o].centerZ
            var j = i - 1
            while (j >= 0 && slots[drawOrder[j]].centerZ > key) { drawOrder[j + 1] = drawOrder[j]; j-- }
            drawOrder[j + 1] = o
        }

        // Draw non-selected first (sorted), then selected lifted card last for guaranteed crisp readability.
        hitCount = 0
        hasFlapQuad = false
        for (o in 0 until slotCount) {
            val idx = drawOrder[o]
            val s = slots[idx]
            if (s.isMain && s.itemIndex == selectedIndex && s.itemIndex >= 0) continue
            drawSlot(canvas, s, cardW(canvas) )
            if (s.isMain && s.itemIndex in items.indices) hitOrder[hitCount++] = idx
        }
        for (o in 0 until slotCount) {
            val idx = drawOrder[o]
            val s = slots[idx]
            if (s.isMain && s.itemIndex == selectedIndex && s.itemIndex >= 0) {
                drawSlot(canvas, s, cardW(canvas))
                hitOrder[hitCount++] = idx
            }
        }

        drawSoftBottomShade(canvas, w, h)
        canvas.restore()
    }

    private fun cardW(canvas: Canvas): Float = width.toFloat()

    private fun faceH(cardHpx: Float, sT: Float): Float = cardHpx + (p.selectCardDeltaH * currentUnitScale()) * sT

    private val cardBaseMat = FloatArray(16)
    private val mCardT = FloatArray(16)

    private fun composeCardMatrix(x: Float, y: Float, z: Float, cyaw: Float, cardWpx: Float, cardHpx: Float, scale: Float, flapT: Float): FloatArray {
        // CSS card transform: translate3d(x,y,z) rotateY(cyaw) rotateX(cardPitch) rotateZ(cardRoll) scale(scale)
        makeTranslate(x, y, z, mCardT)
        makeRotY(cyaw, mRotY)
        makeRotX(p.cardPitch, mRotX)
        makeRotZ(p.cardRoll, mRotZ)
        makeScale(scale, mScale)
        mul(mRotX, mRotZ, mWorkA)
        mul(mRotY, mWorkA, mTmp)
        mul(mTmp, mScale, mTmp2)
        mul(mCardT, mTmp2, cardMat)
        return cardMat
    }

    private val laneRigMat = FloatArray(16)

    private fun fillSlotProjection(slot: RailSlot, localCardMat: FloatArray) {
        slot.safetyY = 0f
        // localCardMat is in card-lane local coordinates; caller passes lane offset in x directly so multiply by lane current transform?
        // In caller laneMat*mRig already includes laneX/laneZ; reconstruct lane base from slot position:
        // Compute lane matrix from slot's offset by extracting from lane matrix stored last — store lane matrix per loop cleanly:
        mul(currentLaneBase, localCardMat, worldMat)
        System.arraycopy(worldMat, 0, slot.worldM, 0, 16)
        slot.centerZ = 0f
        // Compute box corners local to card center: front z=0, back z=-thick*unit
        val unit = currentUnitScale()
        val cw = p.cardW * unit; val ch = p.cardH * unit
        val ct = p.cardThick * unit
        val sT = if (slot.itemIndex == selectedIndex && slot.isMain) liftT else 0f
        val fh = faceH(ch, sT)
        val topOffset = -ch / 2f // card element is top-left anchored at (-cw/2, -ch/2) relative its transform origin (0,0,0)? CSS .card left/top center origin:
        // CSS .card transform-origin defaults to center of element = (cw/2, ch/2) relative top-left; since element has width=cw, height=ch and position left=-cw/2, top=-ch/2 inside 0-size parent, its origin is (0,0,0) at card center! Yes origin is card center.

        // Front quad local coords (centered): (-cw/2,-fh/2)..(+cw/2,+fh/2) — center vertically relative fh by using -fh/2..+fh/2.
        val fxLocal = floatArrayOf(-cw / 2f, cw / 2f, cw / 2f, -cw / 2f)
        val fyLocal = floatArrayOf(-fh / 2f, -fh / 2f, fh / 2f, fh / 2f)
        for (c in 0 until 4) {
            transformPoint(worldMat, fxLocal[c], fyLocal[c], 0f, pt3)
            slot.centerZ += pt3[2]
            val z = pt3[2]
            val w = (1f - z / projP).coerceAtLeast(0.05f)
            slot.fx[c] = projOx + (pt3[0] - projOx) / w
            slot.fy[c] = projOy + (pt3[1] - projOy) / w

            transformPoint(worldMat, fxLocal[c], fyLocal[c], -ct, pt3)
            val zb = pt3[2]
            val wb = (1f - zb / projP).coerceAtLeast(0.05f)
            slot.bx[c] = projOx + (pt3[0] - projOx) / wb
            slot.by[c] = projOy + (pt3[1] - projOy) / wb
        }
        slot.centerZ /= 4f
        slot.screenX = (slot.fx[0] + slot.fx[1]) * 0.5f
        slot.screenY = (slot.fy[0] + slot.fy[3]) * 0.5f
    }

    private val currentLaneBase = FloatArray(16)

    private fun selectedVerticalBounds(cw: Float, ch: Float, fh: Float, flapPx: Float, x: Float, y: Float, z: Float, cyaw: Float, scale: Float): FloatArray {
        // Approx screen top/bottom using card matrix: top-front corners and flap bottom corners.
        val m = composeCardMatrix(x, y, z, cyaw, cw, ch, scale, 1f)
        mul(currentLaneBase, m, worldMat)
        var minY = Float.MAX_VALUE; var maxY = -Float.MAX_VALUE
        for (ly in listOf(-fh / 2f, fh / 2f + flapPx)) {
            transformPoint(worldMat, -cw / 2f, ly, 0f, pt3)
            val w1 = (1f - pt3[2] / projP).coerceAtLeast(0.05f)
            val sy1 = projOy + (pt3[1] - projOy) / w1
            minY = min(minY, sy1); maxY = max(maxY, sy1)
            transformPoint(worldMat, cw / 2f, ly, 0f, pt3)
            val w2 = (1f - pt3[2] / projP).coerceAtLeast(0.05f)
            val sy2 = projOy + (pt3[1] - projOy) / w2
            minY = min(minY, sy2); maxY = max(maxY, sy2)
        }
        return floatArrayOf(minY, maxY)
    }

    private fun drawSlot(canvas: Canvas, s: RailSlot, viewW: Float) {
        // Back slab body (offset at -thickness) and shaded side + top edges give visible 3D slab thickness.
        poly(canvas, s.bx[0], s.by[0], s.bx[1], s.by[1], s.bx[2], s.by[2], s.bx[3], s.by[3], backPaint)
        // Left side, right side, top and bottom bridges between front and back quad.
        poly(canvas, s.fx[0], s.fy[0], s.bx[0], s.by[0], s.bx[3], s.by[3], s.fx[3], s.fy[3], sidePaint)
        poly(canvas, s.fx[1], s.fy[1], s.bx[1], s.by[1], s.bx[2], s.by[2], s.fx[2], s.fy[2], sidePaint)
        poly(canvas, s.fx[0], s.fy[0], s.fx[1], s.fy[1], s.bx[1], s.by[1], s.bx[0], s.by[0], topPaint)

        // Map unscaled logical card face (0..cardW, 0..faceH logical CSS px) onto projected front quad.
        val logicalW = p.cardW
        val isSel = s.isMain && s.itemIndex == selectedIndex && s.itemIndex >= 0
        val sT = if (isSel) liftT else 0f
        val logicalH = p.cardH + p.selectCardDeltaH * sT
        srcRect[0] = 0f; srcRect[1] = 0f; srcRect[2] = logicalW; srcRect[3] = 0f
        srcRect[4] = logicalW; srcRect[5] = logicalH; srcRect[6] = 0f; srcRect[7] = logicalH
        mScreenMatrix.setPolyToPoly(srcRect, 0, floatArrayOf(s.fx[0], s.fy[0], s.fx[1], s.fy[1], s.fx[2], s.fy[2], s.fx[3], s.fy[3]), 0, 4)

        canvas.save()
        canvas.concat(mScreenMatrix)
        facePaint.color = if (s.isMain) AndroidColor.rgb(248, 247, 243) else AndroidColor.rgb(243, 241, 236)
        canvas.drawRoundRect(0f, 0f, logicalW, logicalH, 2f, 2f, facePaint)
        borderPaint.strokeWidth = 0.9f
        canvas.drawRoundRect(0f, 0f, logicalW, logicalH, 2f, 2f, borderPaint)

        val w = logicalW; val h = logicalH
        // Corner pins (top-left & top-right) like Web .pin.tl / .pin.tr.
        subTextPaint.alpha = 255
        inkPaint.alpha = 120
        canvas.drawRect(6f, 6f, 9f, 9f, inkPaint)
        canvas.drawRect(w - 9f, 6f, w - 6f, 9f, inkPaint)
        inkPaint.alpha = 255
        if (!s.isMain || s.itemIndex !in items.indices) {
            // Decorative lane card: NO-style square + DECOR label + grey bars, non-selectable.
            inkPaint.color = AndroidColor.argb(220, 11, 12, 10)
            canvas.drawRect(14f, 15f, 19f, 20f, inkPaint)
            subTextPaint.textSize = 9f
            subTextPaint.color = AndroidColor.rgb(89, 91, 85)
            canvas.drawText("DECOR", 22f, 21f, subTextPaint)
            decoPaint.color = AndroidColor.argb(26, 11, 12, 10)
            canvas.drawRect(w * 0.08f, h * 0.30f, w * 0.88f, h * 0.30f + 5f, decoPaint)
            canvas.drawRect(w * 0.08f, h * 0.30f + 15f, w * 0.64f, h * 0.30f + 20f, decoPaint)
            canvas.drawRect(w * 0.08f, h * 0.30f + 30f, w * 0.78f, h * 0.30f + 35f, decoPaint)
            canvas.restore()
            return
        }

        val item = items[s.itemIndex]
        inkPaint.color = AndroidColor.argb(220, 11, 12, 10)
        canvas.drawRect(14f, 15f, 19f, 20f, inkPaint)
        subTextPaint.textSize = 9f
        subTextPaint.color = AndroidColor.rgb(89, 91, 85)
        subTextPaint.alpha = 255
        canvas.drawText("NO." + (s.itemIndex + 1).toString().padStart(3, '0'), 22f, 21f, subTextPaint)

        if (!isSel || sT <= 0.5f) {
            // Single-line core content shown when protruding upward (CSS .core-label + .core-line).
            val wBell = bell(s.itemIndex - position)
            val alpha = if (isSel) (1f - sT * 2.6f).coerceIn(0f, 1f) else (wBell * p.titleGain + p.titleBias).coerceIn(0f, 1f)
            if (alpha > 0.02f) {
                subTextPaint.textSize = 8f
                subTextPaint.color = AndroidColor.rgb(110, 112, 105)
                subTextPaint.alpha = (alpha * 255).toInt()
                canvas.drawText("CORE · 核心内容", w * 0.064f, h * 0.255f, subTextPaint)
                subTextPaint.alpha = 255
                drawSingleLine(canvas, item.title, w * 0.064f, h * 0.40f, w * 0.87f, 15f, alpha)
            }
        }

        if (isSel && sT > 0.18f) {
            val alpha = ((sT - 0.2f) / 0.55f).coerceIn(0f, 1f)
            drawSingleLineWithPaint(canvas, item.title, w * 0.064f, h * 0.285f, w * 0.78f, 15.5f, alpha)

            // Time label chip (black bar + lime square + mono white text).
            val chipY = h * 0.36f
            val chipH = h * 0.085f
            timeTextPaint.textSize = 9.5f
            val chipW = (timeTextPaint.measureText(item.dateLabel.take(16)) + w * 0.095f).coerceAtMost(w * 0.82f)
            inkPaint.alpha = (alpha * 255).toInt()
            canvas.drawRect(w * 0.064f, chipY, w * 0.064f + chipW, chipY + chipH, inkPaint)
            limeDot(canvas, w * 0.064f + w * 0.028f, chipY + chipH * 0.32f, alpha)
            timeTextPaint.alpha = (alpha * 255).toInt()
            canvas.drawText(item.dateLabel.take(16), w * 0.064f + w * 0.065f, chipY + chipH * 0.74f, timeTextPaint)
            timeTextPaint.alpha = 255

            // Tags row (positioned above unfolded flap's projected overlap line).
            tagTextPaint.textSize = 10f
            var tx = w * 0.064f
            val tagY = chipY + chipH + h * 0.042f
            val tagH = h * 0.082f
            for (tag in item.tags.take(4)) {
                val tw = tagTextPaint.measureText(tag) + w * 0.06f
                if (tx + tw > w * 0.94f) break
                tagPaint.color = AndroidColor.argb((alpha * 255).toInt(), 245, 244, 240)
                tagBorderPaint.color = AndroidColor.argb((alpha * 70).toInt(), 11, 12, 10)
                tagBorderPaint.strokeWidth = 1f
                canvas.drawRect(tx, tagY, tx + tw, tagY + tagH, tagPaint)
                canvas.drawRect(tx, tagY, tx + tw, tagY + tagH, tagBorderPaint)
                tagTextPaint.alpha = (alpha * 255).toInt()
                canvas.drawText(tag, tx + w * 0.03f, tagY + tagH * 0.74f, tagTextPaint)
                tx += tw + w * 0.02f
            }
            tagTextPaint.alpha = 255
            tagBorderPaint.color = AndroidColor.argb(70, 11, 12, 10)
            inkPaint.alpha = 255

            // Close X square at top-right.
            if (sT > 0.6f) {
                val cx = w * 0.87f
                tagPaint.color = AndroidColor.argb(245, 245, 244, 240)
                tagBorderPaint.color = AndroidColor.argb(70, 11, 12, 10)
                canvas.drawRect(cx, h * 0.055f, w * 0.955f, h * 0.20f, tagPaint)
                canvas.drawRect(cx, h * 0.055f, w * 0.955f, h * 0.20f, tagBorderPaint)
                inkPaint.strokeWidth = 1.4f
                val midX = (cx + w * 0.955f) * 0.5f
                val midY = (h * 0.055f + h * 0.20f) * 0.5f
                val r = w * 0.02f
                canvas.drawLine(midX - r, midY - r, midX + r, midY + r, closeLinePaint)
                canvas.drawLine(midX - r, midY + r, midX + r, midY - r, closeLinePaint)
            }
        }

        if (isSel) {
            // Bottom footer hidden on selected; small accent bar along left edge.
            limePaint.color = p.selectScale.let { AndroidColor.rgb(192, 227, 50) }
            canvas.drawRect(0f, 0f, w * 0.018f, h, limePaint)
        } else {
            inkPaint.alpha = 255
            canvas.drawRect(w * 0.07f, h * 0.84f, w * 0.93f, h * 0.845f, decoPaint)
            subTextPaint.color = AndroidColor.argb(170, 110, 112, 105)
            canvas.drawText("FILE ${item.code}", w * 0.07f, h * 0.92f, subTextPaint)
        }
        canvas.restore()

        // Hinged lower preview flap drawn separately on its own rotated plane (child of card).
        if (isSel && unfoldT > 0.06f) {
            drawFlap(canvas, s, item)
        }
    }

    private val limePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.rgb(192, 227, 50) }
    private val closeLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.rgb(11, 12, 10); strokeWidth = 1.5f
    }

    private fun limeDot(canvas: Canvas, x: Float, y: Float, alpha: Float) {
        limePaint.alpha = (alpha * 255).toInt()
        canvas.drawRect(x, y, x + 4f, y + 4f, limePaint)
        limePaint.alpha = 255
    }

    private val singlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }

    private fun drawSingleLine(canvas: Canvas, text: String, x: Float, baselineY: Float, maxW: Float, sizePx: Float, alpha: Float) {
        drawSingleLineWithPaint(canvas, text, x, baselineY, maxW, sizePx, alpha)
    }

    private fun drawSingleLineWithPaint(canvas: Canvas, text: String, x: Float, baselineY: Float, maxW: Float, sizePx: Float, alpha: Float) {
        singlePaint.textSize = sizePx
        singlePaint.alpha = (alpha.coerceIn(0f, 1f) * 255f).toInt()
        singlePaint.color = AndroidColor.argb(singlePaint.alpha, 11, 12, 10)
        singlePaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        val n = singlePaint.breakText(text, 0, text.length, true, maxW, null).coerceIn(1, text.length)
        val suffix = if (n < text.length) "…" else ""
        canvas.drawText(text.substring(0, n) + suffix, x, baselineY, singlePaint)
        singlePaint.alpha = 255
    }

    private val flapLogicalW = 0f
    private val mFlapLocal = FloatArray(16)
    private val mFlapWorld = FloatArray(16)
    private val mFlapScreen = Matrix()

    private fun drawFlap(canvas: Canvas, s: RailSlot, item: ArchiveDeckItem) {
        // Build flap transform in card local space: hinged at bottom of card face (y=+fh/2), rotateX(flapAngle), translate down height.
        val unit = currentUnitScale()
        val sT = liftT
        val faceHcss = p.cardH + p.selectCardDeltaH * sT
        val angle = p.flapClosedAngle * (1f - unfoldT)

        // Recompute card world matrix consistent with fillSlotProjection:
        // Easier: derive from card matrix stored per slot — store lastCardWorld in slot for reuse.
        val baseWorld = s.worldM
        // CSS: .flap top = faceH relative card top-left, transform-origin 50% 0% -> pivot at (0, -cardH/2 + faceH, 0) in card-center space.
        val hingeY = -p.cardH * unit * 0.5f + faceHcss * unit
        makeTranslate(0f, hingeY, 0f, mCardT)
        makeRotX(angle, mRotX)
        mul(mCardT, mRotX, mTmp)
        mul(baseWorld, mTmp, mFlapWorld)

        val cw = p.cardW * unit
        val fwCss = p.cardW
        val fhCss = p.flapHeight
        // Local quad in flap coordinates (origin at top-center pivot): (-cw/2,0),(cw/2,0),(cw/2,fh*unit),(-cw/2,fh*unit)
        val fx = FloatArray(4); val fy = FloatArray(4)
        val lxArr = floatArrayOf(-cw / 2f, cw / 2f, cw / 2f, -cw / 2f)
        val lyArr = floatArrayOf(0f, 0f, fhCss * unit, fhCss * unit)
        for (i in 0 until 4) {
            transformPoint(mFlapWorld, lxArr[i], lyArr[i], 0f, pt3)
            val w = (1f - pt3[2] / projP).coerceAtLeast(0.05f)
            fx[i] = projOx + (pt3[0] - projOx) / w
            fy[i] = projOy + (pt3[1] - projOy) / w + s.safetyY
        }
        fx.copyInto(flapScreenX)
        fy.copyInto(flapScreenY)
        hasFlapQuad = true
        mFlapScreen.setPolyToPoly(srcRect.apply {
            this[0] = 0f; this[1] = 0f; this[2] = fwCss; this[3] = 0f
            this[4] = fwCss; this[5] = fhCss; this[6] = 0f; this[7] = fhCss
        }, 0, floatArrayOf(fx[0], fy[0], fx[1], fy[1], fx[2], fy[2], fx[3], fy[3]), 0, 4)

        // CSS .flap is opaque whenever unfoldT > 0.06 (no see-through mid-unfold).
        val alpha = 255
        canvas.save()
        canvas.concat(mFlapScreen)
        facePaint.color = AndroidColor.argb(alpha, 243, 241, 236)
        canvas.drawRect(0f, 0f, fwCss, fhCss, facePaint)
        borderPaint.color = AndroidColor.argb((alpha * 0.25f).toInt(), 11, 12, 10)
        borderPaint.strokeWidth = 0.9f
        canvas.drawRect(0f, 0f, fwCss, fhCss, borderPaint)

        previewLabelPaint.alpha = alpha
        previewLabelPaint.textSize = 8.5f
        canvas.drawText("CONTENT PREVIEW · 部分内容预览", fwCss * 0.06f, fhCss * 0.13f, previewLabelPaint)

        val bodyLayout = getLayouts(item, fwCss).body
        bodyPaint.alpha = alpha
        canvas.save()
        canvas.translate(fwCss * 0.06f, fhCss * 0.2f)
        drawBodyPlain(canvas, bodyLayout, fwCss * 0.86f, alpha)
        canvas.restore()

        // Open note black button with lime square.
        val btnY = fhCss * 0.72f
        inkPaint.alpha = alpha
        canvas.drawRect(fwCss * 0.06f, btnY, fwCss * 0.50f, btnY + fhCss * 0.22f, inkPaint)
        limeDot(canvas, fwCss * 0.09f, btnY + fhCss * 0.08f, alpha.toFloat())
        whiteTextPaint.alpha = alpha
        whiteTextPaint.textSize = 11f
        canvas.drawText("打开笔记 →", fwCss * 0.135f, btnY + fhCss * 0.155f, whiteTextPaint)
        whiteTextPaint.alpha = 255
        inkPaint.alpha = 255
        canvas.restore()
    }

    private val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 11f
        color = AndroidColor.rgb(59, 61, 55)
    }

    private fun drawBodyPlain(canvas: Canvas, layout: StaticLayout, maxW: Float, alpha: Int) {
        val text = layout.text.toString().replace("\n", " ").trim()
        bodyPaint.alpha = alpha
        val step = 13.5f
        var start = 0
        var y = 12f
        var line = 0
        while (start < text.length && line < 3) {
            val n = bodyPaint.breakText(text, start, text.length, true, maxW, null).coerceAtLeast(1)
            val end = min(start + n, text.length)
            val suffix = if (end < text.length && line == 2) "…" else ""
            canvas.drawText(text.substring(start, end) + suffix, 0f, y, bodyPaint)
            y += step
            start = end
            line++
        }
    }

    private fun drawSoftBottomShade(canvas: Canvas, w: Float, h: Float) {
        // Subtle warm vignette at bottom edge so floating track cards settle into fog.
        facePaint.color = AndroidColor.argb(0, 229, 227, 223)
        canvas.drawRect(0f, h - 1f, w, h, facePaint)
    }

    private fun poly(canvas: Canvas, x0: Float, y0: Float, x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float, paint: Paint) {
        quadPath.rewind()
        quadPath.moveTo(x0, y0); quadPath.lineTo(x1, y1); quadPath.lineTo(x2, y2); quadPath.lineTo(x3, y3)
        quadPath.close()
        canvas.drawPath(quadPath, paint)
    }

    private val layoutTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 14.5f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); color = AndroidColor.rgb(11, 12, 10)
    }
    private val layoutBodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 11f; color = AndroidColor.rgb(59, 61, 55)
    }

    private fun getLayouts(item: ArchiveDeckItem, logicalW: Float): RailLayouts {
        layoutCache[item.id]?.let { return it }
        val wInt = (logicalW * 0.86f).toInt().coerceAtLeast(60)
        val core = StaticLayout.Builder.obtain(item.title, 0, item.title.length, layoutTitlePaint, wInt)
            .setMaxLines(1).setEllipsize(android.text.TextUtils.TruncateAt.END).build()
        val title = StaticLayout.Builder.obtain(item.title, 0, item.title.length, layoutTitlePaint, wInt)
            .setMaxLines(1).setEllipsize(android.text.TextUtils.TruncateAt.END).build()
        val spannable = SpannableString(item.body.toString())
        item.body.spanStyles.forEach { sp ->
            val bg = sp.item.background
            if (bg != Color.Unspecified && bg.alpha > 0f) spannable.setSpan(BackgroundColorSpan(bg.value.toInt()), sp.start, sp.end, 0)
        }
        val body = StaticLayout.Builder.obtain(spannable, 0, spannable.length, layoutBodyPaint, wInt)
            .setMaxLines(3).setEllipsize(android.text.TextUtils.TruncateAt.END).build()
        val res = RailLayouts(core, title, body)
        layoutCache[item.id] = res
        return res
    }

    // Add per-slot lastCardWorld storage for flap transform.
    companion object {
        init { }
    }
}
