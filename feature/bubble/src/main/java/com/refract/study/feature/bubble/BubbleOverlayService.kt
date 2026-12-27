package com.refract.study.feature.bubble

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import com.refract.study.core.RefractApp
import com.refract.study.core.model.TimerMode
import com.refract.study.core.model.TimerStatus
import com.refract.study.core.model.UserPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Foreground service that owns the optional background quick-capture bubble. It is only started
 * while the main activity is still in the foreground (onUserLeaveHint), shows the overlay after
 * the app leaves, and is stopped as soon as the main app returns. While an immersive focus
 * session is running, the overlay is suppressed by preference.
 */
class BubbleOverlayService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())
    private lateinit var container: com.refract.study.core.AppContainer
    private var bubbleWindow: BubbleWindow? = null
    private var shouldShow = false
    private var panelOpen = false
    private var focusSuppressed = false
    private var screenInteractive = true
    private var latestPrefs = UserPreferences()
    private var startedForeground = false
    private var screenReceiverRegistered = false
    private var pendingShowRunnable: Runnable? = null

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    screenInteractive = false
                    removeBubble()
                }
                Intent.ACTION_USER_PRESENT -> {
                    screenInteractive = true
                    updateBubbleVisibility()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        container = (application as RefractApp).container
        createNotificationChannel()
        registerScreenReceiver()
        collectState()
    }

    private fun collectState() {
        serviceScope.launch {
            combine(container.settings.preferences, container.timerEngine.state) { prefs, timer ->
                val suppressed = prefs.bubbleSuppressDuringFocus &&
                    timer.mode == TimerMode.FOCUS &&
                    (timer.status == TimerStatus.RUNNING || timer.status == TimerStatus.PAUSED)
                prefs to suppressed
            }.collect { (prefs, suppressed) ->
                latestPrefs = prefs
                if (!prefs.bubbleEnabled) {
                    shouldShow = false
                    removeBubble()
                    stopForegroundAndSelf()
                    return@collect
                }
                focusSuppressed = suppressed
                updateBubbleVisibility()
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        if (action == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (action == ACTION_HIDE_AND_STOP) {
            shouldShow = false
            panelOpen = false
            removeBubble()
            stopForegroundAndSelf()
            return START_NOT_STICKY
        }
        ensureForeground()
        when (action) {
            ACTION_SHOW -> {
                shouldShow = true
                pendingShowRunnable?.let { mainHandler.removeCallbacks(it) }
                val runnable = Runnable { if (shouldShow) updateBubbleVisibility() }
                pendingShowRunnable = runnable
                mainHandler.postDelayed(runnable, 160L)
            }
            ACTION_PAUSE_BUBBLE -> {
                panelOpen = true
                removeBubble()
            }
            ACTION_RESUME_BUBBLE -> {
                panelOpen = false
                updateBubbleVisibility()
            }
        }
        return START_NOT_STICKY
    }

    private fun updateBubbleVisibility() {
        val allowed = shouldShow && !panelOpen && !focusSuppressed && screenInteractive &&
            Settings.canDrawOverlays(this) && latestPrefs.bubbleEnabled
        if (!allowed) {
            removeBubble()
            return
        }
        if (bubbleWindow != null) return
        val window = BubbleWindow(
            context = this,
            prefs = latestPrefs,
            onTap = { openQuickCapture() },
            onDockChanged = { side, yFraction ->
                serviceScope.launch { container.settings.setBubbleDock(side, yFraction) }
            },
        )
        window.attach()
        if (window.isAttached()) {
            bubbleWindow = window
        } else {
            window.detach()
            bubbleWindow = null
        }
    }

    private fun removeBubble() {
        bubbleWindow?.detach()
        bubbleWindow = null
    }

    private fun openQuickCapture() {
        panelOpen = true
        removeBubble()
        val intent = Intent().apply {
            setClassName(packageName, "com.refract.study.QuickCaptureActivity")
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION,
            )
        }
        runCatching { startActivity(intent) }.onFailure {
            panelOpen = false
            updateBubbleVisibility()
        }
    }

    private fun ensureForeground() {
        if (startedForeground) return
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        startedForeground = true
    }

    private fun stopForegroundAndSelf() {
        if (startedForeground) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            startedForeground = false
        }
        stopSelf()
    }

    private fun buildNotification(): Notification {
        val builder = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_bubble_notify)
            .setContentTitle("折光 · 速记悬浮球")
            .setContentText("点按悬浮球，随时记下文字、图片或录音")
            .setOngoing(true)
            .setShowWhen(false)
            .setCategory(Notification.CATEGORY_SERVICE)
        val launch = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        launch?.let {
            val pending = PendingIntent.getActivity(
                this,
                1001,
                it,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.setContentIntent(pending)
        }
        return builder.build()
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(CHANNEL_ID, "后台速记悬浮球", NotificationManager.IMPORTANCE_LOW).apply {
            description = "在应用处于后台时保持速记悬浮球可用"
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun registerScreenReceiver() {
        if (screenReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(screenReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(screenReceiver, filter)
        }
        screenReceiverRegistered = true
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        bubbleWindow?.onConfigurationChanged()
    }

    override fun onDestroy() {
        isRunning = false
        pendingShowRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingShowRunnable = null
        removeBubble()
        if (screenReceiverRegistered) {
            runCatching { unregisterReceiver(screenReceiver) }
            screenReceiverRegistered = false
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "refract_bubble_overlay"
        private const val NOTIFICATION_ID = 4101
        const val ACTION_SHOW = "com.refract.study.bubble.SHOW"
        const val ACTION_HIDE_AND_STOP = "com.refract.study.bubble.HIDE_AND_STOP"
        const val ACTION_PAUSE_BUBBLE = "com.refract.study.bubble.PAUSE"
        const val ACTION_RESUME_BUBBLE = "com.refract.study.bubble.RESUME"

        @Volatile
        var isRunning: Boolean = false
            private set

        fun pauseIfRunning(context: Context) {
            if (!isRunning) return
            runCatching {
                context.startService(Intent(context, BubbleOverlayService::class.java).setAction(ACTION_PAUSE_BUBBLE))
            }
        }

        fun resumeIfRunning(context: Context) {
            if (!isRunning) return
            runCatching {
                context.startService(Intent(context, BubbleOverlayService::class.java).setAction(ACTION_RESUME_BUBBLE))
            }
        }
    }
}

/** Small helper used by activities and settings to drive the overlay service safely. */
object BubbleController {
    fun canDrawOverlays(context: Context): Boolean = Settings.canDrawOverlays(context)

    /** Must be called while [activityContext] is still foreground (e.g. onUserLeaveHint). */
    fun showAfterLeave(context: Context) {
        if (!canDrawOverlays(context)) return
        runCatching {
            val intent = Intent(context, BubbleOverlayService::class.java).setAction(BubbleOverlayService.ACTION_SHOW)
            context.startForegroundService(intent)
        }
    }

    fun hideAndStop(context: Context) {
        if (!BubbleOverlayService.isRunning) return
        runCatching {
            context.startService(Intent(context, BubbleOverlayService::class.java).setAction(BubbleOverlayService.ACTION_HIDE_AND_STOP))
        }
    }
}
