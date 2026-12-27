package com.refract.study.core.media

import android.content.Context
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.media.ToneGenerator
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

/**
 * Lightweight AAC/M4A recorder tuned for speech: 16 kHz, mono, 64 kbps.
 * Caller is responsible for holding RECORD_AUDIO permission.
 */
class AudioRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var startedAt: Long = 0L
    private var recording: Boolean = false

    fun start(output: File): Result<Unit> = runCatching {
        cancelInternal()
        output.parentFile?.mkdirs()
        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        mr.setAudioSource(MediaRecorder.AudioSource.MIC)
        mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        mr.setAudioSamplingRate(16000)
        mr.setAudioEncodingBitRate(64000)
        mr.setAudioChannels(1)
        mr.setOutputFile(output.absolutePath)
        mr.prepare()
        mr.start()
        recorder = mr
        startedAt = System.currentTimeMillis()
        recording = true
    }

    fun amplitude(): Int = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)

    fun elapsedMs(): Long = if (recording) (System.currentTimeMillis() - startedAt).coerceAtLeast(0L) else 0L

    fun isRecording(): Boolean = recording

    fun stop(): Long? {
        val mr = recorder ?: return null
        recorder = null
        recording = false
        return runCatching {
            mr.stop()
            mr.release()
            (System.currentTimeMillis() - startedAt).coerceAtLeast(0L)
        }.getOrElse {
            runCatching { mr.release() }
            null
        }
    }

    fun cancel() = cancelInternal()

    private fun cancelInternal() {
        val mr = recorder
        recorder = null
        recording = false
        if (mr != null) {
            runCatching { mr.stop() }
            runCatching { mr.release() }
        }
    }
}

data class AudioPlaybackState(
    val activeKey: Long? = null,
    val playing: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
)

class AudioPlayerController {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var player: MediaPlayer? = null
    private var pollJob: Job? = null
    private val _state = MutableStateFlow(AudioPlaybackState())
    val state: StateFlow<AudioPlaybackState> = _state

    fun toggle(file: File, key: Long) {
        if (_state.value.activeKey == key && player != null) {
            val mp = player ?: return
            if (mp.isPlaying) {
                runCatching { mp.pause() }
                pollJob?.cancel()
                _state.value = _state.value.copy(playing = false)
            } else {
                runCatching { mp.start() }
                _state.value = _state.value.copy(playing = true)
                startPolling(key)
            }
            return
        }
        releasePlayer()
        runCatching {
            val mp = MediaPlayer()
            mp.setDataSource(file.absolutePath)
            mp.prepare()
            mp.start()
            val duration = mp.duration.coerceAtLeast(0).toLong()
            mp.setOnCompletionListener {
                _state.value = AudioPlaybackState(activeKey = key, playing = false, positionMs = duration, durationMs = duration)
            }
            player = mp
            _state.value = AudioPlaybackState(activeKey = key, playing = true, positionMs = 0L, durationMs = duration)
            startPolling(key)
        }.onFailure {
            releasePlayer()
            _state.value = AudioPlaybackState()
        }
    }

    fun stop() {
        releasePlayer()
        _state.value = AudioPlaybackState()
    }

    private fun startPolling(key: Long) {
        pollJob?.cancel()
        pollJob = scope.launch {
            while (isActive) {
                val mp = player ?: break
                val playing = runCatching { mp.isPlaying }.getOrDefault(false)
                if (!playing) break
                _state.value = _state.value.copy(
                    activeKey = key,
                    playing = true,
                    positionMs = runCatching { mp.currentPosition.toLong() }.getOrDefault(0L),
                    durationMs = runCatching { mp.duration.toLong() }.getOrDefault(0L).coerceAtLeast(0L),
                )
                delay(120)
            }
        }
    }

    private fun releasePlayer() {
        pollJob?.cancel()
        pollJob = null
        player?.let { mp ->
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.release() }
        }
        player = null
    }
}

/** Short non-media alarm tone used when a focus/break session completes. */
object ChimePlayer {
    fun play() {
        runCatching {
            val tone = ToneGenerator(AudioManager.STREAM_ALARM, 70)
            tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 420)
            Thread {
                Thread.sleep(900)
                runCatching { tone.release() }
            }.start()
        }
    }
}
