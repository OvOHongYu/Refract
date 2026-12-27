package com.refract.study.core.timer

import com.refract.study.core.model.PomodoroPreset
import com.refract.study.core.model.TimerEvent
import com.refract.study.core.model.TimerMode
import com.refract.study.core.model.TimerStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TimerEngineTest {
    private class MemoryStore(var raw: String? = null) : TimerStore {
        override fun load(): String? = raw
        override fun save(raw: String) {
            this.raw = raw
        }
    }

    private fun preset(
        autoStartBreaks: Boolean = false,
        autoStartFocus: Boolean = false,
    ) = PomodoroPreset(
        id = "test",
        name = "测试节奏",
        focusMinutes = 1,
        shortBreakMinutes = 1,
        longBreakMinutes = 2,
        roundsBeforeLongBreak = 2,
        autoStartBreaks = autoStartBreaks,
        autoStartFocus = autoStartFocus,
        chime = false,
        vibration = false,
        builtIn = false,
    )

    @Test
    fun fullCycleManualBreaksUsesShortThenLongBreak() = runTest {
        val store = MemoryStore()
        val engine = TimerEngine(
            store = store,
            scope = backgroundScope,
            elapsedRealtime = { testScheduler.currentTime },
            wallNow = { 1_000_000L + testScheduler.currentTime },
        )
        val events = mutableListOf<TimerEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { engine.events.collect { events += it } }

        engine.selectPreset(preset())
        runCurrent()
        assertEquals(TimerStatus.IDLE, engine.state.value.status)
        assertEquals(TimerMode.FOCUS, engine.state.value.mode)
        assertEquals(60_000L, engine.state.value.totalMs)

        engine.start()
        runCurrent()
        assertEquals(TimerStatus.RUNNING, engine.state.value.status)
        assertTrue(events.any { it is TimerEvent.Started })

        advanceTimeBy(60_000L)
        runCurrent()
        assertEquals(TimerMode.SHORT_BREAK, engine.state.value.mode)
        assertEquals(TimerStatus.IDLE, engine.state.value.status)
        assertEquals(1, engine.state.value.completedFocusRounds)
        assertEquals(60_000L, engine.state.value.remainingMs)
        val firstCompleted = events.filterIsInstance<TimerEvent.Completed>().last()
        assertEquals(TimerMode.FOCUS, firstCompleted.finishedMode)
        assertEquals(TimerMode.SHORT_BREAK, firstCompleted.nextMode)
        assertTrue(!firstCompleted.autoStartedNext)

        engine.start()
        advanceTimeBy(60_000L)
        runCurrent()
        assertEquals(TimerMode.FOCUS, engine.state.value.mode)
        assertEquals(TimerStatus.IDLE, engine.state.value.status)
        assertEquals(1, engine.state.value.completedFocusRounds)

        engine.start()
        advanceTimeBy(60_000L)
        runCurrent()
        assertEquals(TimerMode.LONG_BREAK, engine.state.value.mode)
        assertEquals(TimerStatus.IDLE, engine.state.value.status)
        assertEquals(2, engine.state.value.completedFocusRounds)
        assertEquals(120_000L, engine.state.value.totalMs)

        engine.start()
        advanceTimeBy(120_000L)
        runCurrent()
        assertEquals(TimerMode.FOCUS, engine.state.value.mode)
        assertEquals(TimerStatus.IDLE, engine.state.value.status)
        assertEquals(0, engine.state.value.completedFocusRounds)
    }

    @Test
    fun pauseFreezesRemainingTimeAndResumeContinues() = runTest {
        val engine = TimerEngine(
            store = MemoryStore(),
            scope = backgroundScope,
            elapsedRealtime = { testScheduler.currentTime },
            wallNow = { 1_000_000L + testScheduler.currentTime },
        )
        engine.selectPreset(preset())
        runCurrent()
        engine.start()
        runCurrent()
        advanceTimeBy(10_000L)
        runCurrent()

        engine.pause()
        runCurrent()
        assertEquals(TimerStatus.PAUSED, engine.state.value.status)
        val pausedRemaining = engine.state.value.remainingMs
        assertTrue("remaining was $pausedRemaining", pausedRemaining in 49_000L..51_000L)

        advanceTimeBy(30_000L)
        runCurrent()
        assertEquals(TimerStatus.PAUSED, engine.state.value.status)
        assertEquals(pausedRemaining, engine.state.value.remainingMs)

        engine.resume()
        runCurrent()
        assertEquals(TimerStatus.RUNNING, engine.state.value.status)
        advanceTimeBy(60_000L)
        runCurrent()
        assertEquals(TimerMode.SHORT_BREAK, engine.state.value.mode)
        assertEquals(TimerStatus.IDLE, engine.state.value.status)
    }

    @Test
    fun skipDoesNotCountFocusCompletion() = runTest {
        val engine = TimerEngine(
            store = MemoryStore(),
            scope = backgroundScope,
            elapsedRealtime = { testScheduler.currentTime },
            wallNow = { 1_000_000L + testScheduler.currentTime },
        )
        engine.selectPreset(preset())
        runCurrent()
        engine.start()
        runCurrent()
        engine.skip()
        runCurrent()
        assertEquals(TimerMode.SHORT_BREAK, engine.state.value.mode)
        assertEquals(TimerStatus.IDLE, engine.state.value.status)
        assertEquals(0, engine.state.value.completedFocusRounds)

        engine.start()
        runCurrent()
        engine.skip() // skip short break -> back to focus, rounds unchanged
        runCurrent()
        assertEquals(TimerMode.FOCUS, engine.state.value.mode)
        assertEquals(0, engine.state.value.completedFocusRounds)
    }

    @Test
    fun autoStartBreakKeepsTimerRunning() = runTest {
        val engine = TimerEngine(
            store = MemoryStore(),
            scope = backgroundScope,
            elapsedRealtime = { testScheduler.currentTime },
            wallNow = { 1_000_000L + testScheduler.currentTime },
        )
        engine.selectPreset(preset(autoStartBreaks = true))
        runCurrent()
        engine.start()
        runCurrent()
        advanceTimeBy(60_000L)
        runCurrent()
        assertEquals(TimerMode.SHORT_BREAK, engine.state.value.mode)
        assertEquals(TimerStatus.RUNNING, engine.state.value.status)
        assertEquals(60_000L, engine.state.value.remainingMs)

        advanceTimeBy(120_000L) // short break finishes; autoStartFocus is false -> idle focus
        runCurrent()
        assertEquals(TimerMode.FOCUS, engine.state.value.mode)
        assertEquals(TimerStatus.IDLE, engine.state.value.status)
    }

    @Test
    fun runningSessionIsRestoredFromPersistedState() = runTest {
        val store = MemoryStore()
        val engine1 = TimerEngine(
            store = store,
            scope = backgroundScope,
            elapsedRealtime = { testScheduler.currentTime },
            wallNow = { 1_000_000L + testScheduler.currentTime },
        )
        engine1.selectPreset(preset())
        runCurrent()
        engine1.start()
        runCurrent()
        advanceTimeBy(20_000L)
        runCurrent()
        assertTrue(store.raw != null)

        val engine2 = TimerEngine(
            store = store,
            scope = backgroundScope,
            elapsedRealtime = { testScheduler.currentTime },
            wallNow = { 1_000_000L + testScheduler.currentTime },
        )
        runCurrent()
        assertEquals(TimerStatus.RUNNING, engine2.state.value.status)
        assertEquals(TimerMode.FOCUS, engine2.state.value.mode)
        assertTrue(engine2.state.value.remainingMs in 39_000L..40_000L)

        advanceTimeBy(40_000L)
        runCurrent()
        assertEquals(TimerMode.SHORT_BREAK, engine2.state.value.mode)
        assertEquals(TimerStatus.IDLE, engine2.state.value.status)
        assertEquals(1, engine2.state.value.completedFocusRounds)
    }
}
