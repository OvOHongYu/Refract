package com.refract.study.feature.pomodoro

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.refract.study.core.RefractApp
import com.refract.study.core.model.TimerEvent
import com.refract.study.core.model.TimerMode
import com.refract.study.core.model.TimerState
import com.refract.study.core.model.TimerStatus
import com.refract.study.core.media.ChimePlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Keeps the pomodoro countdown alive and controllable while the app is in the background.
 * TimerEngine remains the single source of truth; this service only reflects it into an ongoing
 * notification and plays the completion chime / completion notification.
 */
class PomodoroTimerService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var container: com.refract.study.core.AppContainer
    private var startedForeground = false
    private var lastSecond = -1L
    private var lastStatus: TimerStatus? = null
    private var lastMode: TimerMode? = null
    private var lastPresetId: String? = null

    override fun onCreate() {
        super.onCreate()
        container = (application as RefractApp).container
        createChannels()
        scope.launch {
            container.timerEngine.state.collect { state ->
                val second = state.remainingMs / 1000L
                if (second != lastSecond || state.status != lastStatus || state.mode != lastMode || state.preset.id != lastPresetId) {
                    lastSecond = second
                    lastStatus = state.status
                    lastMode = state.mode
                    lastPresetId = state.preset.id
                    if (startedForeground) updateOngoingNotification(state)
                }
                if (state.status != TimerStatus.RUNNING) {
                    scope.launch {
                        delay(750L)
                        if (container.timerEngine.state.value.status != TimerStatus.RUNNING) {
                            stopForegroundAndSelf()
                        }
                    }
                }
            }
        }
        scope.launch {
            container.timerEngine.events.collectLatest { event ->
                if (event is TimerEvent.Completed) onSessionCompleted(event)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                ensureForeground()
                updateOngoingNotification(container.timerEngine.state.value)
            }
            ACTION_TOGGLE -> {
                ensureForeground()
                container.timerEngine.toggle()
                updateOngoingNotification(container.timerEngine.state.value)
            }
            ACTION_SKIP -> {
                ensureForeground()
                container.timerEngine.skip()
                updateOngoingNotification(container.timerEngine.state.value)
            }
            ACTION_STOP -> {
                stopForegroundAndSelf()
                return START_NOT_STICKY
            }
            else -> {
                if (container.timerEngine.state.value.status == TimerStatus.RUNNING) ensureForeground() else stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun onSessionCompleted(event: TimerEvent.Completed) {
        val state = container.timerEngine.state.value
        val preset = state.preset
        if (preset.chime) runCatching { ChimePlayer.play() }
        if (preset.vibration) vibrate()
        val title: String
        val text: String
        when (event.finishedMode) {
            TimerMode.FOCUS -> {
                title = "专注完成 · 让眼睛休息一下"
                val nextLabel = if (event.nextMode == TimerMode.LONG_BREAK) "长休" else "短休"
                val minutes = preset.durationMinutes(event.nextMode)
                text = if (event.autoStartedNext) "已完成 $minutes 分钟专注，$nextLabel $minutes 分钟已自动开始。"
                else "已完成一轮专注，接下来是 $nextLabel $minutes 分钟。"
            }
            TimerMode.SHORT_BREAK -> {
                title = "休息结束 · 回到专注"
                text = if (event.autoStartedNext) "下一轮专注已自动开始。" else "准备好后，开始下一轮专注。"
            }
            TimerMode.LONG_BREAK -> {
                title = "长休结束 · 新的一组开始"
                text = if (event.autoStartedNext) "下一轮专注已自动开始。" else "准备好后，开始新一轮专注。"
            }
        }
        val manager = getSystemService(NotificationManager::class.java)
        val builder = Notification.Builder(this, CHANNEL_DONE)
            .setSmallIcon(R.drawable.ic_focus_notify)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setCategory(Notification.CATEGORY_EVENT)
        launchAppIntent()?.let { builder.setContentIntent(it) }
        manager.notify(DONE_NOTIFICATION_ID, builder.build())
    }

    private fun vibrate() {
        runCatching {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Vibrator::class.java)
            }
            vibrator?.vibrate(VibrationEffect.createOneShot(240L, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    private fun ensureForeground() {
        if (startedForeground) return
        val notification = buildOngoingNotification(container.timerEngine.state.value)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(ONGOING_NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(ONGOING_NOTIFICATION_ID, notification)
        }
        startedForeground = true
    }

    private fun updateOngoingNotification(state: TimerState) {
        if (!startedForeground) return
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(ONGOING_NOTIFICATION_ID, buildOngoingNotification(state))
    }

    private fun buildOngoingNotification(state: TimerState): Notification {
        val modeLabel = when (state.mode) {
            TimerMode.FOCUS -> "专注中"
            TimerMode.SHORT_BREAK -> "短休中"
            TimerMode.LONG_BREAK -> "长休中"
        }
        val time = formatRemaining(state.remainingMs)
        val roundInfo = if (state.mode == TimerMode.FOCUS && state.completedFocusRounds == 0) {
            "第 1 / ${state.preset.roundsBeforeLongBreak} 轮"
        } else {
            "已完成 ${state.completedFocusRounds}/${state.preset.roundsBeforeLongBreak} 轮"
        }
        val text = "$time · $roundInfo · ${state.preset.name}"
        val builder = Notification.Builder(this, CHANNEL_ONGOING)
            .setSmallIcon(R.drawable.ic_focus_notify)
            .setContentTitle("折光 · $modeLabel")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setCategory(Notification.CATEGORY_PROGRESS)
        launchAppIntent()?.let { builder.setContentIntent(it) }

        val toggleIntent = servicePendingIntent(if (state.status == TimerStatus.RUNNING) ACTION_TOGGLE else ACTION_TOGGLE, 21)
        val toggleIcon = if (state.status == TimerStatus.RUNNING) R.drawable.ic_focus_pause else R.drawable.ic_focus_play
        val toggleLabel = if (state.status == TimerStatus.RUNNING) "暂停" else "继续"
        builder.addAction(
            Notification.Action.Builder(Icon.createWithResource(this, toggleIcon), toggleLabel, toggleIntent).build(),
        )
        if (state.status == TimerStatus.RUNNING || state.status == TimerStatus.PAUSED) {
            builder.addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, R.drawable.ic_focus_skip),
                    "跳过",
                    servicePendingIntent(ACTION_SKIP, 22),
                ).build(),
            )
        }
        return builder.build()
    }

    private fun servicePendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, PomodoroTimerService::class.java).setAction(action)
        return PendingIntent.getService(this, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun launchAppIntent(): PendingIntent? {
        val launch = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        } ?: return null
        return PendingIntent.getActivity(this, 3001, launch, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun createChannels() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ONGOING, "专注计时", NotificationManager.IMPORTANCE_LOW).apply {
                description = "番茄钟运行时的常驻计时通知"
                setShowBadge(false)
            },
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_DONE, "专注完成提醒", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "专注或休息结束时提醒"
            },
        )
    }

    private fun stopForegroundAndSelf() {
        if (startedForeground) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            startedForeground = false
        }
        stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ONGOING = "refract_focus_timer"
        private const val CHANNEL_DONE = "refract_focus_done"
        private const val ONGOING_NOTIFICATION_ID = 4201
        private const val DONE_NOTIFICATION_ID = 4202
        const val ACTION_START = "com.refract.study.focus.START"
        const val ACTION_TOGGLE = "com.refract.study.focus.TOGGLE"
        const val ACTION_SKIP = "com.refract.study.focus.SKIP"
        const val ACTION_STOP = "com.refract.study.focus.STOP"

        fun start(context: Context) {
            runCatching {
                context.startForegroundService(Intent(context, PomodoroTimerService::class.java).setAction(ACTION_START))
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.startService(Intent(context, PomodoroTimerService::class.java).setAction(ACTION_STOP))
            }
        }

        fun formatRemaining(ms: Long): String {
            val total = (ms.coerceAtLeast(0L) + 999L) / 1000L
            val minutes = total / 60
            val seconds = total % 60
            return String.format(java.util.Locale.getDefault(), "%02d:%02d", minutes, seconds)
        }
    }
}
