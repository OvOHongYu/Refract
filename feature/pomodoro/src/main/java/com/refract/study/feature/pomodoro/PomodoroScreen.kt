package com.refract.study.feature.pomodoro

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.refract.study.core.RefractApp
import com.refract.study.core.RefractVmFactory
import com.refract.study.core.model.BuiltInScenes
import com.refract.study.core.model.ChapterCue
import com.refract.study.core.model.ClockStyle
import com.refract.study.core.model.SceneConfig
import com.refract.study.core.model.SceneKind
import com.refract.study.core.model.TimerMode
import com.refract.study.core.model.TimerState
import com.refract.study.core.model.TimerStatus
import com.refract.study.designsystem.component.BrandMark
import com.refract.study.designsystem.component.GlassPanel
import com.refract.study.designsystem.component.LabBlackTag
import com.refract.study.designsystem.component.LabTypeReveal
import com.refract.study.designsystem.theme.Refract
import com.refract.study.designsystem.theme.RefractMotion
import com.refract.study.feature.pomodoro.scene.BuiltInSceneRenderer
import com.refract.study.feature.pomodoro.scene.VideoSceneRenderer
import com.refract.study.feature.pomodoro.scene.WebSceneRenderer
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

private val LabBlack = Color(0xFF0B0C0A)
private val LabPaper = Color(0xFFF5F4F0)

private enum class FocusSheet { PRESETS, SCENES, CUSTOMIZE }

@Composable
private fun Modifier.hudEntrance(index: Int): Modifier {
    val motion = Refract.motionEnabled
    val progress = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(motion, index) {
        if (!motion) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        progress.snapTo(0f)
        if (index > 0) delay(index * 50L)
        progress.animateTo(1f, tween(durationMillis = 400, easing = RefractMotion.LabPush))
    }
    return this.graphicsLayer {
        val p = progress.value
        alpha = p
        translationY = (1f - p) * 14.dp.toPx()
    }
}

@Composable
fun PomodoroScreen(onBack: () -> Unit) {
    val c = Refract.colors
    val context = LocalContext.current
    val container = remember(context) { (context.applicationContext as RefractApp).container }
    val viewModel: PomodoroViewModel = viewModel(
        key = "pomodoro",
        factory = RefractVmFactory(container) { PomodoroViewModel(it) },
    )
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    val timer = ui.timer
    val config = ui.sceneConfig
    val scene = remember(ui.scenes, ui.selectedSceneId) {
        ui.scenes.firstOrNull { it.id == ui.selectedSceneId } ?: BuiltInScenes.all.first()
    }
    var controlsVisible by remember { mutableStateOf(true) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var sheet by remember { mutableStateOf<FocusSheet?>(null) }
    var presetDraft by remember { mutableStateOf<PresetDraft?>(null) }
    var exitConfirm by remember { mutableStateOf(false) }
    var lastChapter by remember { mutableStateOf<ChapterCue?>(null) }

    val poke: () -> Unit = {
        controlsVisible = true
        interactionTick++
    }
    val chapter = ui.chapter
    val motionEnabled = Refract.motionEnabled
    // Warm fog / paper / colonnade built-ins use dark lab ink; dark monitor and imported media use off-white ink.
    val darkInk = scene.kind == SceneKind.BUILTIN && scene.id != BuiltInScenes.OBSIDIAN

    val activity = remember(context) { context.findActivity() }
    DisposableEffect(activity) {
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        if (window != null && controller != null) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            if (window != null && controller != null) {
                controller.show(WindowInsetsCompat.Type.systemBars())
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importVideo(uri)
    }
    val live2dPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) viewModel.importLive2D(uri)
    }
    val spinePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) viewModel.importSpine(uri)
    }

    LaunchedEffect(chapter) {
        if (chapter != null) {
            lastChapter = chapter
            val holdMs = if (motionEnabled) 2100L else 1100L
            delay(holdMs)
            viewModel.dismissChapter(chapter.id)
        }
    }
    LaunchedEffect(timer.status, controlsVisible, sheet, chapter, interactionTick) {
        if (timer.status == TimerStatus.RUNNING && controlsVisible && sheet == null && chapter == null) {
            delay(4600L)
            controlsVisible = false
        }
    }

    BackHandler {
        when {
            chapter != null -> viewModel.dismissChapter(chapter.id)
            sheet != null -> {
                viewModel.clearNotice()
                sheet = null
            }
            !controlsVisible -> poke()
            else -> exitConfirm = true
        }
    }

    Box(Modifier.fillMaxSize().background(c.bgBase)) {
        // -------- scene layer (transformed by scale + offset)
        val sceneLayerModifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            .then(if (config.blurDp > 0.1f) Modifier.blur(config.blurDp.dp) else Modifier)
            .graphicsLayer {
                scaleX = config.scale
                scaleY = config.scale
                translationX = config.offsetX * size.width
                translationY = config.offsetY * size.height
            }
        Box(sceneLayerModifier) {
            when (scene.kind) {
                SceneKind.BUILTIN -> BuiltInSceneRenderer(scene.id, config.motion, Modifier.fillMaxSize())
                SceneKind.VIDEO -> VideoSceneRenderer(scene, visible = true, modifier = Modifier.fillMaxSize())
                SceneKind.LIVE2D, SceneKind.SPINE -> WebSceneRenderer(scene, Modifier.fillMaxSize())
            }
        }

        // -------- neutral warm / black atmosphere scrim + hairline specks (fixed background, tap only toggles HUD)
        val scrim = config.scrim.coerceIn(0f, 1f)
        val vignette = config.vignette.coerceIn(0f, 1f)
        val grain = config.grain.coerceIn(0f, 1f)
        Box(
            Modifier
                .fillMaxSize()
                .background(if (darkInk) c.bgBase.copy(alpha = scrim * 0.55f) else LabBlack.copy(alpha = scrim))
                .drawBehind {
                    val edgeColor = if (darkInk) Color(0xFF4A463D) else LabBlack
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.Transparent, edgeColor.copy(alpha = vignette * if (darkInk) 0.22f else 0.62f)),
                            center = Offset(size.width / 2f, size.height / 2f),
                            radius = max(size.width, size.height) * 0.78f,
                        ),
                    )
                    if (grain > 0.001f) {
                        val speck = (if (darkInk) LabBlack else LabPaper).copy(alpha = grain * 2.2f)
                        val s = 1.2.dp.toPx()
                        for (i in 0 until 180) {
                            val px = ((i * 73 + 17) % 997) / 997f * size.width
                            val py = ((i * 149 + 31) % 991) / 991f * size.height
                            drawRect(speck, topLeft = Offset(px, py), size = Size(s, s))
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures { poke() }
                },
        )

        // -------- technical lockup + scene tag header
        FocusHeader(
            timer = timer,
            sceneName = scene.name,
            sceneCode = sceneModuleCode(scene.id),
            showRounds = config.showRounds,
            darkInk = darkInk,
            modifier = Modifier.align(Alignment.TopStart).hudEntrance(0),
        )

        // -------- orbital dial + condensed clock typography
        FocusTypography(
            timer = timer,
            config = config,
            darkInk = darkInk,
            modifier = Modifier.fillMaxSize(),
        )

        // -------- signature vertical hairline rail with traveling lime square
        LabVerticalRail(
            ink = if (darkInk) LabBlack else LabPaper,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 16.dp)
                .width(14.dp)
                .height(196.dp),
        )

        // -------- rectangular lab control dock
        AnimatedVisibility(
            visible = controlsVisible && chapter == null,
            enter = if (motionEnabled) fadeIn(tween(RefractMotion.FastMs)) + slideInVertically(tween(380)) { it / 2 } else EnterTransition.None,
            exit = if (motionEnabled) fadeOut(tween(RefractMotion.FastMs)) + slideOutVertically(tween(240)) { it / 2 } else ExitTransition.None,
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            PomodoroDock(
                timer = timer,
                onPrimary = {
                    poke()
                    viewModel.toggleTimer()
                },
                onSkip = {
                    poke()
                    viewModel.skipTimer()
                },
                onReset = {
                    poke()
                    viewModel.resetTimer()
                },
                onPresets = {
                    poke()
                    sheet = FocusSheet.PRESETS
                },
                onScenes = {
                    poke()
                    sheet = FocusSheet.SCENES
                },
                onCustomize = {
                    poke()
                    sheet = FocusSheet.CUSTOMIZE
                },
                onExit = {
                    poke()
                    exitConfirm = true
                },
            )
        }

        // -------- chapter transition overlay
        AnimatedVisibility(
            visible = chapter != null,
            enter = if (motionEnabled) fadeIn(tween(240)) + slideInVertically(tween(400)) { it / 16 } else EnterTransition.None,
            exit = if (motionEnabled) fadeOut(tween(420)) else ExitTransition.None,
            modifier = Modifier.fillMaxSize(),
        ) {
            val cue = chapter ?: lastChapter
            if (cue != null) {
                FocusChapterOverlay(
                    cue = cue,
                    timer = timer,
                    onSkip = { viewModel.dismissChapter(cue.id) },
                )
            }
        }
    }

    // -------- sheets & dialogs
    when (sheet) {
        FocusSheet.PRESETS -> PresetsSheet(
            ui = ui,
            onDismiss = {
                viewModel.clearNotice()
                sheet = null
            },
            onSelect = { preset ->
                viewModel.selectPreset(preset)
                if (timer.status == TimerStatus.IDLE || timer.status == TimerStatus.COMPLETED) {
                    viewModel.clearNotice()
                    sheet = null
                }
            },
            onCreateNew = { presetDraft = PresetDraft.from(timer.preset, copyAsNew = true) },
            onEdit = { preset -> presetDraft = PresetDraft.from(preset, copyAsNew = false) },
            onDelete = { preset -> viewModel.deleteCustomPreset(preset) },
        )
        FocusSheet.SCENES -> ScenesSheet(
            ui = ui,
            onDismiss = {
                viewModel.clearNotice()
                sheet = null
            },
            onSelectScene = { scene -> viewModel.selectScene(scene) },
            onDeleteScene = { scene -> viewModel.deleteScene(scene) },
            onImportVideo = { videoPicker.launch(arrayOf("video/*")) },
            onImportLive2D = { live2dPicker.launch(null) },
            onImportSpine = { spinePicker.launch(null) },
        )
        FocusSheet.CUSTOMIZE -> CustomizeSheet(
            ui = ui,
            onDismiss = { sheet = null },
            onUpdateConfig = { config -> viewModel.updateSceneConfig(config) },
            onUpdateTaskLabel = { viewModel.updateTaskLabel(it) },
            onReset = { viewModel.resetSceneConfig() },
        )
        null -> Unit
    }

    presetDraft?.let { draft ->
        PresetEditorDialog(
            draft = draft,
            onDismiss = { presetDraft = null },
            onSave = { updated ->
                presetDraft = null
                viewModel.savePreset(updated)
                viewModel.clearNotice()
                sheet = null
            },
        )
    }

    if (exitConfirm) {
        ExitFocusDialog(
            onDismiss = { exitConfirm = false },
            onLeave = {
                exitConfirm = false
                onBack()
            },
            onResetAndLeave = {
                exitConfirm = false
                viewModel.resetTimer()
                onBack()
            },
        )
    }
}

private fun sceneModuleCode(sceneId: String): String = when (sceneId) {
    BuiltInScenes.GLASS -> "STR"
    BuiltInScenes.PRISM -> "PAR"
    BuiltInScenes.PAPER -> "ORB"
    BuiltInScenes.OBSIDIAN -> "DEF"
    else -> "EXT"
}

@Composable
private fun FocusHeader(
    timer: TimerState,
    sceneName: String,
    sceneCode: String,
    showRounds: Boolean,
    darkInk: Boolean,
    modifier: Modifier = Modifier,
) {
    val c = Refract.colors
    val ink = if (darkInk) LabBlack else LabPaper
    Row(
        modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BrandMark(size = 32.dp)
            Spacer(Modifier.width(10.dp))
            Box(Modifier.width(8.dp).height(46.dp)) {
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(ink.copy(alpha = 0.32f)),
                )
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = 7.dp)
                        .size(5.dp)
                        .background(c.acid),
                )
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = 32.dp)
                        .size(4.dp)
                        .background(c.amber),
                )
            }
            Spacer(Modifier.width(7.dp))
            Column {
                Text("REFRACT LAB", style = Refract.type.label, color = ink, maxLines = 1)
                Spacer(Modifier.height(2.dp))
                Text("SYNTHESIZE FOCUS", style = Refract.type.monoSmall, color = ink.copy(alpha = 0.74f), maxLines = 1)
                Text("ANALYSIS OS", style = Refract.type.monoSmall, color = ink.copy(alpha = 0.54f), maxLines = 1)
            }
        }

        Column(horizontalAlignment = Alignment.End) {
            LabBlackTag(
                text = sceneName,
                eyebrow = "$sceneCode / SCENE",
                trailingText = null,
            )
            Spacer(Modifier.height(6.dp))
            Text(timer.preset.name, style = Refract.type.monoSmall, color = ink.copy(alpha = 0.7f), maxLines = 1)
            if (showRounds) {
                Spacer(Modifier.height(6.dp))
                FocusRoundSquares(
                    count = timer.preset.roundsBeforeLongBreak,
                    active = timer.completedFocusRounds,
                    ink = ink,
                    acid = c.acid,
                )
            }
        }
    }
}

@Composable
private fun FocusRoundSquares(count: Int, active: Int, ink: Color, acid: Color) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count.coerceAtLeast(1)) { index ->
            val isCurrent = index == active.coerceAtMost(count)
            val done = index < active
            Box(
                Modifier
                    .size(if (isCurrent) 8.dp else 6.dp)
                    .background(
                        when {
                            isCurrent -> acid
                            done -> ink.copy(alpha = 0.75f)
                            else -> Color.Transparent
                        },
                    )
                    .border(1.dp, if (isCurrent || done) ink else ink.copy(alpha = 0.3f)),
            )
        }
    }
}

@Composable
private fun FocusTypography(
    timer: TimerState,
    config: SceneConfig,
    darkInk: Boolean,
    modifier: Modifier = Modifier,
) {
    val c = Refract.colors
    val ink = if (darkInk) LabBlack else LabPaper
    val clockText = formatFocusRemaining(timer.remainingMs)
    BoxWithConstraints(
        modifier.padding(top = 96.dp, bottom = 98.dp).hudEntrance(1),
        contentAlignment = Alignment.Center,
    ) {
        val availableWidth = maxWidth.value
        val maxDial = minOf(maxWidth * 0.94f, maxHeight * 0.66f)
        val maxClockSp = ((maxDial.value - 76f) / 2.3f).coerceAtLeast(36f)
        val baseClock = (minOf(availableWidth * 0.17f, 136f) * config.textScale).coerceIn(36f, maxClockSp)
        val dialSize = (baseClock * 2.3f + 76f).dp
        val titleSize = (baseClock * 0.23f).coerceIn(18f, 32f)
        val columnAlignment = when (config.vertical) {
            com.refract.study.core.model.VerticalAnchor.TOP -> Modifier.align(Alignment.TopCenter).padding(top = 8.dp)
            com.refract.study.core.model.VerticalAnchor.CENTER -> Modifier.align(Alignment.Center)
            com.refract.study.core.model.VerticalAnchor.BOTTOM -> Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp)
        }
        Column(
            modifier = columnAlignment.fillMaxWidth().padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (config.serifTitle) {
                    // Crisp black rectangular module plate with white condensed type + lime square.
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(2.dp))
                            .background(LabBlack)
                            .border(1.dp, if (darkInk) LabBlack else LabPaper.copy(alpha = 0.35f), RoundedCornerShape(2.dp))
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(5.dp).background(c.acid))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = timer.mode.label,
                            style = Refract.type.title.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = titleSize.sp,
                                lineHeight = (titleSize * 1.15f).sp,
                            ),
                            color = LabPaper,
                        )
                    }
                } else {
                    Box(Modifier.size(6.dp).background(c.amber))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = timer.mode.label,
                        style = Refract.type.title.copy(fontSize = titleSize.sp, lineHeight = (titleSize * 1.15f).sp),
                        color = ink,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = timer.mode.english,
                    style = Refract.type.mono.copy(fontSize = (titleSize * 0.44f).coerceIn(10f, 14f).sp, letterSpacing = 1.2.sp),
                    color = ink.copy(alpha = 0.76f),
                )
            }
            Spacer(Modifier.height(10.dp))

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(dialSize),
            ) {
                FocusOrbitalDial(
                    progress = timer.progress,
                    ink = ink,
                    dark = !darkInk,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = clockText,
                        style = Refract.type.clock.copy(
                            fontSize = baseClock.sp,
                            lineHeight = (baseClock * 1.02f).sp,
                        ),
                        color = ink.copy(alpha = if (darkInk) 0.07f else 0.09f),
                        maxLines = 1,
                        modifier = Modifier.graphicsLayer {
                            translationX = 8.dp.toPx()
                            translationY = 8.dp.toPx()
                        },
                    )
                    Text(
                        text = clockText,
                        style = when (config.clockStyle) {
                            ClockStyle.HEAVY -> Refract.type.clock
                            ClockStyle.THIN -> Refract.type.clockThin
                            ClockStyle.GHOST -> Refract.type.clockThin.copy(letterSpacing = 1.sp)
                        }.copy(
                            fontSize = baseClock.sp,
                            lineHeight = (baseClock * 1.02f).sp,
                            color = if (config.clockStyle == ClockStyle.GHOST) ink.copy(alpha = 0.88f) else ink,
                            shadow = if (darkInk) null else Shadow(color = Color.Black.copy(alpha = 0.32f), offset = Offset(0f, 2f), blurRadius = 10f),
                        ),
                        maxLines = 1,
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            FocusProgress(
                progress = timer.progress,
                ink = ink,
                acid = c.acid,
                modifier = Modifier.width(minOf(availableWidth * 0.42f, 240f).dp).height(16.dp),
            )
            Spacer(Modifier.height(6.dp))
            val hasTask = config.showTask && config.taskLabel.isNotBlank()
            val metaVisible = config.showDate || hasTask || timer.status == TimerStatus.PAUSED || timer.status == TimerStatus.IDLE
            if (metaVisible) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(top = 2.dp),
                ) {
                    if (config.showDate) {
                        Text(
                            text = todayLabel(),
                            style = Refract.type.monoSmall,
                            color = ink.copy(alpha = 0.76f),
                        )
                    }
                    if (hasTask) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(2.dp))
                                .background(if (darkInk) c.paper.copy(alpha = 0.88f) else LabBlack.copy(alpha = 0.86f))
                                .border(1.dp, if (darkInk) c.glassStroke else LabPaper.copy(alpha = 0.32f), RoundedCornerShape(2.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(4.dp).background(c.amber))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = config.taskLabel,
                                style = Refract.type.monoSmall,
                                color = if (darkInk) LabBlack else LabPaper,
                                maxLines = 1,
                            )
                        }
                    }
                    when (timer.status) {
                        TimerStatus.PAUSED -> Text(
                            "已暂停 · 轻触下方继续",
                            style = Refract.type.monoSmall,
                            color = ink.copy(alpha = 0.86f),
                        )
                        TimerStatus.IDLE -> Text("点击下方「开始专注」", style = Refract.type.monoSmall, color = ink.copy(alpha = 0.7f))
                        else -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusOrbitalDial(progress: Float, ink: Color, dark: Boolean, modifier: Modifier = Modifier) {
    val c = Refract.colors
    Canvas(modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = size.minDimension / 2f - 5.dp.toPx()
        val center = Offset(cx, cy)
        val sw = 1.dp.toPx()
        val p = progress.coerceIn(0f, 1f)

        // Concentric hairline tracks.
        drawCircle(ink.copy(alpha = 0.20f), radius = r, center = center, style = Stroke(width = sw))
        drawCircle(ink.copy(alpha = 0.10f), radius = r * 0.89f, center = center, style = Stroke(width = sw))

        // Milky white arc segments contrasting on warm fog.
        drawArc(
            color = (if (dark) ink else Color.White).copy(alpha = if (dark) 0.24f else 0.85f),
            startAngle = 25f,
            sweepAngle = 72f,
            useCenter = false,
            topLeft = Offset(cx - r * 0.94f, cy - r * 0.94f),
            size = Size(r * 1.88f, r * 1.88f),
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Butt),
        )
        drawArc(
            color = (if (dark) ink else Color.White).copy(alpha = if (dark) 0.20f else 0.8f),
            startAngle = 210f,
            sweepAngle = 46f,
            useCenter = false,
            topLeft = Offset(cx - r * 0.94f, cy - r * 0.94f),
            size = Size(r * 1.88f, r * 1.88f),
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Butt),
        )

        // Radial tick ring.
        for (i in 0 until 60) {
            val rad = Math.toRadians((i * 6.0 - 90.0))
            val major = i % 5 == 0
            val len = if (major) 7.dp.toPx() else 3.5.dp.toPx()
            val rOuter = r * 0.95f
            drawLine(
                color = ink.copy(alpha = if (major) 0.34f else 0.18f),
                start = Offset((cx + cos(rad).toFloat() * (rOuter - len)), (cy + sin(rad).toFloat() * (rOuter - len))),
                end = Offset((cx + cos(rad).toFloat() * rOuter), (cy + sin(rad).toFloat() * rOuter)),
                strokeWidth = sw,
                cap = StrokeCap.Butt,
            )
        }

        // Progress arc with crisp square caps.
        val sweep = (360f * p).coerceAtLeast(4f)
        drawArc(
            color = ink,
            startAngle = -90f,
            sweepAngle = sweep,
            useCenter = false,
            topLeft = Offset(cx - r, cy - r),
            size = Size(r * 2f, r * 2f),
            style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Butt),
        )

        // Endpoint black dot with collar.
        val endRad = Math.toRadians((-90f + sweep).toDouble())
        val endCenter = Offset(cx + cos(endRad).toFloat() * r, cy + sin(endRad).toFloat() * r)
        if (dark) drawCircle(LabPaper, radius = 8.dp.toPx(), center = endCenter) else drawCircle(Color.White, radius = 8.dp.toPx(), center = endCenter)
        drawCircle(LabBlack, radius = 5.5.dp.toPx(), center = endCenter)

        // Two amber satellite squares + single lime cardinal square.
        val sat1 = Math.toRadians((-90f + sweep + 58f).toDouble())
        val sat2 = Math.toRadians((-90f + sweep + 158f).toDouble())
        drawSatSquare(c.amber, Offset(cx + cos(sat1).toFloat() * r, cy + sin(sat1).toFloat() * r), 4.5.dp.toPx())
        drawSatSquare(c.amber, Offset(cx + cos(sat2).toFloat() * (r * 0.89f), cy + sin(sat2).toFloat() * (r * 0.89f)), 4.dp.toPx())
        drawSatSquare(c.acid, Offset(cx, cy - r), 5.5.dp.toPx())
    }
}

private fun DrawScope.drawSatSquare(color: Color, center: Offset, side: Float) {
    drawRect(color, Offset(center.x - side / 2f, center.y - side / 2f), Size(side, side))
}

@Composable
private fun FocusProgress(progress: Float, ink: Color, acid: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val y = size.height / 2f
        val sw = 1.dp.toPx()
        drawLine(ink.copy(alpha = 0.2f), Offset(0f, y), Offset(size.width, y), strokeWidth = sw)
        for (i in 0..24) {
            val x = size.width * (i / 24f)
            val half = if (i % 4 == 0) 5.dp.toPx() else 2.5.dp.toPx()
            drawLine(ink.copy(alpha = 0.28f), Offset(x, y - half), Offset(x, y + half), strokeWidth = sw)
        }
        val px = size.width * progress.coerceIn(0f, 1f)
        drawRect(acid, Offset(px - 3.dp.toPx(), y - 3.dp.toPx()), Size(6.dp.toPx(), 6.dp.toPx()))
    }
}

@Composable
private fun LabVerticalRail(ink: Color, modifier: Modifier = Modifier) {
    val c = Refract.colors
    val motion = Refract.motionEnabled
    val travel = if (motion) {
        val transition = rememberInfiniteTransition(label = "hud-rail-transition")
        val v by transition.animateFloat(
            initialValue = 0.06f,
            targetValue = 0.94f,
            animationSpec = infiniteRepeatable(tween(7200, easing = LinearEasing), RepeatMode.Reverse),
            label = "hud-rail-travel",
        )
        v
    } else {
        0.38f
    }
    Canvas(modifier) {
        val x = size.width / 2f
        drawLine(ink.copy(alpha = 0.28f), Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.dp.toPx())
        for (i in 0..8) {
            val ty = size.height * (i / 8f)
            drawLine(ink.copy(alpha = 0.22f), Offset(x - 3.dp.toPx(), ty), Offset(x + 3.dp.toPx(), ty), strokeWidth = 1.dp.toPx())
        }
        val a = 4.dp.toPx()
        drawRect(c.amber, Offset(x - a / 2f, size.height * 0.1f - a / 2f), Size(a, a))
        val s = 6.dp.toPx()
        val my = size.height * travel
        drawRect(c.acid, Offset(x - s / 2f, my - s / 2f), Size(s, s))
        drawRect(ink.copy(alpha = 0.6f), Offset(x - s / 2f, my - s / 2f), Size(s, s), style = Stroke(width = 1.dp.toPx()))
    }
}

@Composable
private fun PomodoroDock(
    timer: TimerState,
    onPrimary: () -> Unit,
    onSkip: () -> Unit,
    onReset: () -> Unit,
    onPresets: () -> Unit,
    onScenes: () -> Unit,
    onCustomize: () -> Unit,
    onExit: () -> Unit,
) {
    val scroll = rememberScrollState()
    val running = timer.status == TimerStatus.RUNNING
    val paused = timer.status == TimerStatus.PAUSED
    Box(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        GlassPanel(
            modifier = Modifier.widthIn(max = 780.dp).fillMaxWidth(),
            strong = true,
            radius = 4.dp,
            contentPadding = PaddingValues(5.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(scroll),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FocusPrimaryAction(
                    text = when {
                        running -> "暂停"
                        paused -> "继续"
                        else -> "开始专注"
                    },
                    onClick = onPrimary,
                )
                Spacer(Modifier.width(5.dp))
                DockDivider()
                DockAction(Icons.Outlined.SkipNext, "跳过", enabled = running || paused, onClick = onSkip)
                DockDivider()
                DockAction(Icons.Outlined.Refresh, "重置", enabled = running || paused || timer.remainingMs != timer.totalMs, onClick = onReset)
                DockDivider()
                DockAction(Icons.Outlined.Timer, "节奏", onClick = onPresets)
                DockDivider()
                DockAction(Icons.Outlined.Movie, "场景", onClick = onScenes)
                DockDivider()
                DockAction(Icons.Outlined.Tune, "自定义", onClick = onCustomize)
                DockDivider()
                DockAction(Icons.Outlined.Close, "离开", onClick = onExit)
            }
        }
    }
}

@Composable
private fun DockDivider() {
    val c = Refract.colors
    Box(Modifier.width(1.dp).height(30.dp).background(c.glassStroke))
}

@Composable
private fun FocusPrimaryAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val c = Refract.colors
    val shape = RoundedCornerShape(2.dp)
    Row(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(shape)
            .background(LabBlack)
            .border(1.dp, if (c.isDark) LabPaper.copy(alpha = 0.35f) else LabBlack, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(5.dp).background(c.acid.copy(alpha = if (enabled) 1f else 0.4f)))
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            style = Refract.type.body.copy(fontWeight = FontWeight.Bold, fontSize = 14.sp, letterSpacing = 0.4.sp),
            color = LabPaper.copy(alpha = if (enabled) 1f else 0.4f),
            maxLines = 1,
        )
    }
}

@Composable
private fun DockAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    val c = Refract.colors
    val marker = c.inkPrimary.copy(alpha = if (enabled) 0.3f else 0.12f)
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(2.dp))
            .drawBehind {
                val s = 3.dp.toPx()
                drawRect(marker, topLeft = Offset(4.dp.toPx(), 4.dp.toPx()), size = Size(s, s))
            }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label }
            .padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = c.inkPrimary.copy(alpha = if (enabled) 1f else 0.3f),
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.height(3.dp))
        Text(
            label,
            style = Refract.type.bodySmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
            color = c.inkPrimary.copy(alpha = if (enabled) 1f else 0.38f),
            maxLines = 1,
        )
    }
}

@Composable
private fun FocusChapterOverlay(cue: ChapterCue, timer: TimerState, onSkip: () -> Unit) {
    val c = Refract.colors
    val part = when (cue.mode) {
        TimerMode.FOCUS -> "PART 01"
        TimerMode.SHORT_BREAK -> "PART 02"
        TimerMode.LONG_BREAK -> "PART 03"
    }
    val overline = when (cue.mode) {
        TimerMode.FOCUS -> "SYNTHESIZE FOCUS"
        TimerMode.SHORT_BREAK -> "BRIEF RECOVERY"
        TimerMode.LONG_BREAK -> "DEEP RESTORE"
    }
    val roundNumber = when (cue.mode) {
        TimerMode.FOCUS -> (timer.completedFocusRounds + 1).coerceAtMost(timer.preset.roundsBeforeLongBreak)
        else -> timer.completedFocusRounds.coerceAtLeast(1)
    }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(c.paper)
            .pointerInput(cue.id) { detectTapGestures { onSkip() } },
    ) {
        val h = maxHeight.value
        val ink = LabBlack
        Canvas(Modifier.fillMaxSize()) {
            val step = 48.dp.toPx()
            val grid = ink.copy(alpha = 0.035f)
            var gx = 0f
            while (gx <= size.width) {
                drawLine(grid, Offset(gx, 0f), Offset(gx, size.height), 1.dp.toPx())
                gx += step
            }
            var gy = 0f
            while (gy <= size.height) {
                drawLine(grid, Offset(0f, gy), Offset(size.width, gy), 1.dp.toPx())
                gy += step
            }
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val r = minOf(size.width, size.height) * 0.4f
            drawCircle(ink.copy(alpha = 0.14f), radius = r, center = Offset(cx, cy), style = Stroke(width = 1.dp.toPx()))
            drawCircle(ink.copy(alpha = 0.10f), radius = r * 0.78f, center = Offset(cx, cy), style = Stroke(width = 1.dp.toPx()))
            drawArc(ink, startAngle = -120f, sweepAngle = 190f, useCenter = false, topLeft = Offset(cx - r, cy - r), size = Size(r * 2f, r * 2f), style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Butt))
            drawCircle(ink, radius = 7.dp.toPx(), center = Offset(cx + r * 0.64f, cy - r * 0.76f))
            drawRect(c.amber, Offset(cx - r * 0.7f - 3.dp.toPx(), cy + r * 0.7f - 3.dp.toPx()), Size(6.dp.toPx(), 6.dp.toPx()))
            drawRect(c.amber, Offset(cx + r * 0.2f - 2.5.dp.toPx(), cy + r - 2.5.dp.toPx()), Size(5.dp.toPx(), 5.dp.toPx()))
        }
        Text(
            text = part,
            style = Refract.type.displayGhost,
            color = ink.copy(alpha = 0.07f),
            maxLines = 1,
            modifier = Modifier.align(Alignment.BottomEnd).offset(x = 24.dp, y = (-16).dp),
        )
        Column(
            modifier = Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            LabTypeReveal(
                text = overline,
                cursorColor = LabBlack,
                boxColor = LabBlack,
                textColor = LabPaper,
                delayMs = 0,
            )
            Spacer(Modifier.height(20.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(2.dp))
                    .background(LabBlack)
                    .padding(horizontal = 24.dp, vertical = 6.dp),
            ) {
                Box(Modifier.size(8.dp).background(c.acid))
                Spacer(Modifier.width(14.dp))
                Text(
                    text = cue.mode.label,
                    style = Refract.type.display.copy(fontSize = 60.sp, lineHeight = 66.sp, fontWeight = FontWeight.Bold),
                    color = LabPaper,
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(cue.mode.english, style = Refract.type.label.copy(fontSize = 11.sp), color = ink.copy(alpha = 0.62f))
            Spacer(Modifier.height(20.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.width(32.dp).height(1.dp).background(ink.copy(alpha = 0.35f)))
                Text(
                    "${timer.preset.name} · 第 $roundNumber / ${timer.preset.roundsBeforeLongBreak} 轮",
                    style = Refract.type.monoSmall,
                    color = ink.copy(alpha = 0.72f),
                )
                Box(Modifier.width(32.dp).height(1.dp).background(ink.copy(alpha = 0.35f)))
            }
            if (h > 560f) {
                Spacer(Modifier.height(28.dp))
                Text("点击任意处继续", style = Refract.type.monoSmall, color = ink.copy(alpha = 0.5f))
            }
        }
    }
}

@Composable
private fun ExitFocusDialog(
    onDismiss: () -> Unit,
    onLeave: () -> Unit,
    onResetAndLeave: () -> Unit,
) {
    val c = Refract.colors
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(Modifier.fillMaxSize().padding(22.dp), contentAlignment = Alignment.Center) {
            DarkPanel(
                modifier = Modifier.widthIn(max = 500.dp).fillMaxWidth(),
                contentPadding = PaddingValues(22.dp),
            ) {
                Column(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(5.dp).background(c.amber))
                        Spacer(Modifier.width(8.dp))
                        Text("LEAVE THE ROOM / 离开专注", style = Refract.type.label, color = c.inkSecondary)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("离开专注？", style = Refract.type.display.copy(fontSize = 30.sp, lineHeight = 36.sp), color = c.inkPrimary)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "如果计时正在进行，它会在后台继续并由通知栏控制，悬浮球在专注期间默认隐藏。也可以结束本轮再离开。",
                        style = Refract.type.bodySmall.copy(lineHeight = 22.sp),
                        color = c.inkSecondary,
                    )
                    Spacer(Modifier.height(16.dp))
                    DarkDivider()
                    Spacer(Modifier.height(14.dp))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FocusPrimaryAction(text = "继续专注", onClick = onDismiss)
                        DarkActionChip(Icons.Outlined.Close, "离开，后台继续", onClick = onLeave)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "结束本轮并离开",
                        style = Refract.type.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = c.inkSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(2.dp))
                            .border(1.dp, c.glassStroke, RoundedCornerShape(2.dp))
                            .clickable(role = Role.Button, onClick = onResetAndLeave)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

private fun formatFocusRemaining(ms: Long): String {
    val total = (ms.coerceAtLeast(0L) + 999L) / 1000L
    val minutes = total / 60
    val seconds = total % 60
    return String.format(Locale.US, "%02d:%02d", minutes, seconds)
}

private fun todayLabel(): String =
    SimpleDateFormat("yyyy.MM.dd · EEEE", Locale.CHINA).format(Date())

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return current as? Activity
}
