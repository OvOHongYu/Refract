package com.refract.study.core.timer

import android.content.Context
import android.os.SystemClock
import com.refract.study.core.model.PomodoroPreset
import com.refract.study.core.model.TimerEvent
import com.refract.study.core.model.TimerMode
import com.refract.study.core.model.TimerState
import com.refract.study.core.model.TimerStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

interface TimerStore {
    fun load(): String?
    fun save(raw: String)
}

class PrefsTimerStore(context: Context) : TimerStore {
    private val prefs = context.applicationContext.getSharedPreferences("refract_timer", Context.MODE_PRIVATE)
    override fun load(): String? = prefs.getString("timer_state", null)
    override fun save(raw: String) {
        prefs.edit().putString("timer_state", raw).apply()
    }
}

@Serializable
private data class PersistedTimer(
    val state: TimerState,
    val endAtElapsed: Long? = null,
    val endAtWall: Long? = null,
)

/**
 * Authoritative pomodoro state machine. Time is derived from both elapsedRealtime and wall clock
 * so a process restart (even after reboot) can recover a running session. The engine itself does
 * not depend on Android services, which keeps it unit-testable with fake clocks.
 */
class TimerEngine(
    private val store: TimerStore,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    private val elapsedRealtime: () -> Long = { SystemClock.elapsedRealtime() },
    private val wallNow: () -> Long = { System.currentTimeMillis() },
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val _state = MutableStateFlow(TimerState(BuiltInPreset))
    val state: StateFlow<TimerState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<TimerEvent>(extraBufferCapacity = 16)
    val events = _events.asSharedFlow()

    private var tickJob: Job? = null
    private var endAtElapsed: Long? = null
    private var endAtWall: Long? = null

    init {
        restore()
    }

    private fun restore() {
        val raw = runCatching { store.load() }.getOrNull()
        if (!raw.isNullOrBlank()) {
            val persisted = runCatching { json.decodeFromString(PersistedTimer.serializer(), raw) }.getOrNull()
            if (persisted != null) {
                _state.value = persisted.state
                endAtElapsed = persisted.endAtElapsed
                endAtWall = persisted.endAtWall
            }
        }
        val current = _state.value
        if (current.status == TimerStatus.RUNNING) {
            val remaining = computeRemaining()
            if (remaining <= 0L) {
                _state.value = current.copy(remainingMs = 0L)
                scope.launch { tick() }
            } else {
                _state.value = current.copy(remainingMs = remaining)
                startTicker()
            }
        }
    }

    fun setPresetIfIdle(preset: PomodoroPreset) {
        val current = _state.value
        if (current.status != TimerStatus.IDLE && current.status != TimerStatus.COMPLETED) return
        if (current.preset == preset) return
        cancelTicker()
        endAtElapsed = null
        endAtWall = null
        val total = preset.durationMs(TimerMode.FOCUS)
        _state.value = TimerState(
            preset = preset,
            mode = TimerMode.FOCUS,
            status = TimerStatus.IDLE,
            remainingMs = total,
            totalMs = total,
            completedFocusRounds = 0,
        )
        persist()
    }

    /** Explicitly select a preset (resets the session). UI should only enable this while idle. */
    fun selectPreset(preset: PomodoroPreset) {
        cancelTicker()
        endAtElapsed = null
        endAtWall = null
        val total = preset.durationMs(TimerMode.FOCUS)
        _state.value = TimerState(preset, TimerMode.FOCUS, TimerStatus.IDLE, total, total, 0)
        persist()
        _events.tryEmit(TimerEvent.Reset)
    }

    fun start() {
        val current = _state.value
        when (current.status) {
            TimerStatus.RUNNING -> Unit
            TimerStatus.PAUSED -> resume()
            TimerStatus.IDLE, TimerStatus.COMPLETED -> {
                val remaining = if (current.remainingMs > 0L) current.remainingMs else current.totalMs
                val total = if (current.totalMs > 0L) current.totalMs else remaining
                val nowE = elapsedRealtime()
                val nowW = wallNow()
                endAtElapsed = nowE + remaining
                endAtWall = nowW + remaining
                _state.value = current.copy(
                    status = TimerStatus.RUNNING,
                    remainingMs = remaining,
                    totalMs = total,
                )
                persist()
                startTicker()
                _events.tryEmit(TimerEvent.Started)
            }
        }
    }

    fun pause() {
        val current = _state.value
        if (current.status != TimerStatus.RUNNING) return
        val remaining = computeRemaining().coerceAtLeast(0L)
        cancelTicker()
        endAtElapsed = null
        endAtWall = null
        _state.value = current.copy(status = TimerStatus.PAUSED, remainingMs = remaining)
        persist()
        _events.tryEmit(TimerEvent.Paused)
    }

    fun resume() {
        val current = _state.value
        if (current.status != TimerStatus.PAUSED) return
        val remaining = current.remainingMs.coerceAtLeast(0L)
        val nowE = elapsedRealtime()
        val nowW = wallNow()
        endAtElapsed = nowE + remaining
        endAtWall = nowW + remaining
        _state.value = current.copy(status = TimerStatus.RUNNING)
        persist()
        startTicker()
        _events.tryEmit(TimerEvent.Resumed)
    }

    fun toggle() {
        when (_state.value.status) {
            TimerStatus.RUNNING -> pause()
            TimerStatus.PAUSED -> resume()
            else -> start()
        }
    }

    fun skip() {
        val current = _state.value
        if (current.status == TimerStatus.IDLE) return
        cancelTicker()
        endAtElapsed = null
        endAtWall = null
        val (nextMode, nextRounds) = nextAfter(current.mode, countCompletion = false)
        val total = current.preset.durationMs(nextMode)
        _state.value = TimerState(current.preset, nextMode, TimerStatus.IDLE, total, total, nextRounds)
        persist()
        _events.tryEmit(TimerEvent.ModeChanged(nextMode, autoStarted = false))
    }

    fun reset() {
        cancelTicker()
        endAtElapsed = null
        endAtWall = null
        val current = _state.value
        val total = current.preset.durationMs(TimerMode.FOCUS)
        _state.value = TimerState(current.preset, TimerMode.FOCUS, TimerStatus.IDLE, total, total, 0)
        persist()
        _events.tryEmit(TimerEvent.Reset)
    }

    /** Switch mode without a running session (used by preset previews / accessibility). */
    fun switchMode(mode: TimerMode) {
        val current = _state.value
        if (current.status == TimerStatus.RUNNING) return
        cancelTicker()
        endAtElapsed = null
        endAtWall = null
        val total = current.preset.durationMs(mode)
        _state.value = current.copy(mode = mode, status = TimerStatus.IDLE, remainingMs = total, totalMs = total)
        persist()
    }

    fun isFocusActive(): Boolean {
        val current = _state.value
        return current.mode == TimerMode.FOCUS && (current.status == TimerStatus.RUNNING || current.status == TimerStatus.PAUSED)
    }

    private fun startTicker() {
        tickJob?.cancel()
        tickJob = scope.launch {
            while (isActive) {
                delay(TICK_MS)
                tick()
            }
        }
    }

    private fun cancelTicker() {
        tickJob?.cancel()
        tickJob = null
    }

    private fun tick() {
        val current = _state.value
        if (current.status != TimerStatus.RUNNING) return
        val remaining = computeRemaining()
        if (remaining <= 0L) {
            completeCurrent()
        } else {
            _state.value = current.copy(remainingMs = remaining)
        }
    }

    private fun computeRemaining(): Long {
        val byElapsed = endAtElapsed?.let { it - elapsedRealtime() }
        val byWall = endAtWall?.let { it - wallNow() }
        return when {
            byElapsed != null && byWall != null -> minOf(byElapsed, byWall)
            byElapsed != null -> byElapsed
            byWall != null -> byWall
            else -> _state.value.remainingMs
        }.coerceAtLeast(0L)
    }

    private fun completeCurrent() {
        cancelTicker()
        endAtElapsed = null
        endAtWall = null
        val current = _state.value
        val finished = current.mode
        val (nextMode, nextRounds) = nextAfter(finished, countCompletion = true)
        val preset = current.preset
        val nextTotal = preset.durationMs(nextMode)
        val autoStartNext = when (finished) {
            TimerMode.FOCUS -> preset.autoStartBreaks
            TimerMode.SHORT_BREAK, TimerMode.LONG_BREAK -> preset.autoStartFocus
        }
        if (autoStartNext) {
            val nowE = elapsedRealtime()
            val nowW = wallNow()
            endAtElapsed = nowE + nextTotal
            endAtWall = nowW + nextTotal
            _state.value = TimerState(preset, nextMode, TimerStatus.RUNNING, nextTotal, nextTotal, nextRounds)
            startTicker()
        } else {
            _state.value = TimerState(preset, nextMode, TimerStatus.IDLE, nextTotal, nextTotal, nextRounds)
        }
        persist()
        _events.tryEmit(TimerEvent.Completed(finished, nextMode, autoStartNext))
    }

    private fun nextAfter(finishedMode: TimerMode, countCompletion: Boolean): Pair<TimerMode, Int> {
        val current = _state.value
        val preset = current.preset
        var rounds = current.completedFocusRounds
        return when (finishedMode) {
            TimerMode.FOCUS -> {
                if (countCompletion) rounds += 1
                val next = if (rounds >= preset.roundsBeforeLongBreak) TimerMode.LONG_BREAK else TimerMode.SHORT_BREAK
                next to rounds
            }
            TimerMode.SHORT_BREAK -> TimerMode.FOCUS to rounds
            TimerMode.LONG_BREAK -> {
                if (countCompletion) rounds = 0
                TimerMode.FOCUS to rounds
            }
        }
    }

    private fun persist() {
        val persisted = PersistedTimer(_state.value.copy(remainingMs = currentRemainingForPersist()), endAtElapsed, endAtWall)
        runCatching { store.save(json.encodeToString(PersistedTimer.serializer(), persisted)) }
    }

    private fun currentRemainingForPersist(): Long {
        val current = _state.value
        return if (current.status == TimerStatus.RUNNING) computeRemaining() else current.remainingMs
    }

    companion object {
        private const val TICK_MS = 250L
        private val BuiltInPreset = PomodoroPreset(
            id = "preset_classic",
            name = "经典 25/5",
            focusMinutes = 25,
            shortBreakMinutes = 5,
            longBreakMinutes = 15,
            roundsBeforeLongBreak = 4,
            builtIn = true,
        )
    }
}
