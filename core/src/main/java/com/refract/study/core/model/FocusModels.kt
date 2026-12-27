package com.refract.study.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class TimerMode(val label: String, val english: String) {
    FOCUS("专注", "FOCUS"),
    SHORT_BREAK("短休", "SHORT BREAK"),
    LONG_BREAK("长休", "LONG BREAK"),
}

@Serializable
enum class TimerStatus { IDLE, RUNNING, PAUSED, COMPLETED }

@Serializable
data class PomodoroPreset(
    val id: String,
    val name: String,
    val focusMinutes: Int = 25,
    val shortBreakMinutes: Int = 5,
    val longBreakMinutes: Int = 15,
    val roundsBeforeLongBreak: Int = 4,
    val autoStartBreaks: Boolean = false,
    val autoStartFocus: Boolean = false,
    val chime: Boolean = true,
    val vibration: Boolean = true,
    val builtIn: Boolean = false,
) {
    fun durationMinutes(mode: TimerMode): Int = when (mode) {
        TimerMode.FOCUS -> focusMinutes
        TimerMode.SHORT_BREAK -> shortBreakMinutes
        TimerMode.LONG_BREAK -> longBreakMinutes
    }

    fun durationMs(mode: TimerMode): Long = durationMinutes(mode).coerceAtLeast(1) * 60_000L
}

@Serializable
data class TimerState(
    val preset: PomodoroPreset,
    val mode: TimerMode = TimerMode.FOCUS,
    val status: TimerStatus = TimerStatus.IDLE,
    val remainingMs: Long = preset.durationMs(TimerMode.FOCUS),
    val totalMs: Long = preset.durationMs(TimerMode.FOCUS),
    val completedFocusRounds: Int = 0,
) {
    val progress: Float
        get() = if (totalMs <= 0L) 0f else (1f - remainingMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
}

data class ChapterCue(
    val id: Long,
    val mode: TimerMode,
)

sealed interface TimerEvent {
    data class Completed(val finishedMode: TimerMode, val nextMode: TimerMode, val autoStartedNext: Boolean) : TimerEvent
    data class ModeChanged(val mode: TimerMode, val autoStarted: Boolean = false) : TimerEvent
    data object Started : TimerEvent
    data object Paused : TimerEvent
    data object Resumed : TimerEvent
    data object Reset : TimerEvent
}

enum class SceneKind(val label: String) {
    BUILTIN("内置动态"),
    VIDEO("视频"),
    LIVE2D("Live2D"),
    SPINE("Spine"),
}

@Serializable
enum class ClockStyle(val label: String) { HEAVY("粗黑"), THIN("细线"), GHOST("幽灵描边") }

@Serializable
enum class VerticalAnchor(val label: String) { TOP("上"), CENTER("中"), BOTTOM("下") }

@Serializable
enum class SceneMotion(val label: String) { FULL("完整"), BALANCED("均衡"), OFF("关闭") }

@Serializable
data class SceneConfig(
    val scale: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val fitCover: Boolean = true,
    val scrim: Float = 0.28f,
    val vignette: Float = 0.34f,
    val grain: Float = 0.045f,
    val blurDp: Float = 0f,
    val accentHex: Long = 0xFFCFD41F,
    val clockStyle: ClockStyle = ClockStyle.HEAVY,
    val serifTitle: Boolean = true,
    val showDate: Boolean = true,
    val showRounds: Boolean = true,
    val showTask: Boolean = true,
    val textScale: Float = 1f,
    val vertical: VerticalAnchor = VerticalAnchor.CENTER,
    val motion: SceneMotion = SceneMotion.FULL,
    val videoMuted: Boolean = true,
    val playbackSpeed: Float = 1f,
    val taskLabel: String = "",
)

@Serializable
data class SceneManifest(
    val entry: String? = null,
    val atlas: String? = null,
    val displayName: String? = null,
)

data class PomodoroScene(
    val id: String,
    val name: String,
    val kind: SceneKind,
    val builtIn: Boolean,
    val assetPath: String? = null,
    val manifest: SceneManifest? = null,
    val config: SceneConfig = SceneConfig(),
    val thumbnailPath: String? = null,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
)

object BuiltInScenes {
    const val GLASS = "builtin_glass"
    const val PRISM = "builtin_prism"
    const val PAPER = "builtin_paper"
    const val OBSIDIAN = "builtin_obsidian"

    val all: List<PomodoroScene> = listOf(
        PomodoroScene(id = GLASS, name = "银雾球体", kind = SceneKind.BUILTIN, builtIn = true),
        PomodoroScene(id = PRISM, name = "酸光棱面", kind = SceneKind.BUILTIN, builtIn = true),
        PomodoroScene(id = PAPER, name = "暖纸篇章", kind = SceneKind.BUILTIN, builtIn = true),
        PomodoroScene(id = OBSIDIAN, name = "黑曜地景", kind = SceneKind.BUILTIN, builtIn = true),
    )
}

object BuiltInPresets {
    const val CLASSIC = "preset_classic"
    const val DEEP = "preset_deep"
    const val SPRINT = "preset_sprint"
    const val MARATHON = "preset_marathon"

    val all: List<PomodoroPreset> = listOf(
        PomodoroPreset(id = CLASSIC, name = "经典 25/5", focusMinutes = 25, shortBreakMinutes = 5, longBreakMinutes = 15, roundsBeforeLongBreak = 4, builtIn = true),
        PomodoroPreset(id = DEEP, name = "深度 50/10", focusMinutes = 50, shortBreakMinutes = 10, longBreakMinutes = 20, roundsBeforeLongBreak = 3, builtIn = true),
        PomodoroPreset(id = SPRINT, name = "冲刺 15/3", focusMinutes = 15, shortBreakMinutes = 3, longBreakMinutes = 10, roundsBeforeLongBreak = 4, builtIn = true),
        PomodoroPreset(id = MARATHON, name = "长跑 90/15", focusMinutes = 90, shortBreakMinutes = 15, longBreakMinutes = 30, roundsBeforeLongBreak = 2, builtIn = true),
    )
}
