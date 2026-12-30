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
 * Always-resident foreground service for the floating quick-capture bubble. Once enabled it stays
 * visible in BOTH foreground and background (unlike the old leave-only behavior), keeps a sticky
 * foreground notification, and is only removed when bubbleEnabled is off, screen is off, the user
 * temporarily suppresses it during focus sessions, or frame capture temporarily holds it back.
 */
class BubbleOverlayService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())
    private lateinit var container: com.refract.study.core.AppContainer
    private var bubbleWindow: BubbleWindow? = null
    private var focusSuppressed = false
    private var screenInteractive = true
    private var latestPrefs = UserPreferences()
    private var startedForeground = false
    private var screenReceiverRegistered = false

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
        when (intent?.action) {
            ACTION_HIDE_AND_STOP -> {
                removeBubble()
                stopForegroundAndSelf()
                return START_NOT_STICKY
            }
        }
        // Normal start, ACTION_SHOW, system sticky restart (null action), or panel/capture resume.
        ensureForeground()
        updateBubbleVisibility()
        return START_STICKY
    }

    private fun updateBubbleVisibility() {
        val allowed = !focusSuppressed && screenInteractive && Settings.canDrawOverlays(this) &&
            latestPrefs.bubbleEnabled && !captureHold
        if (!allowed) {
            removeBubble()
            return
        }
        if (bubbleWindow?.isAttached() == true) return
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
        val intent = Intent().apply {
            setClassName(packageName, "com.refract.study.QuickCaptureActivity")
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION,
            )
        }
        runCatching { startActivity(intent) }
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
            .setContentText("常驻速记 · 框选截图 · 搜索跳转")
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
        val channel = NotificationChannel(CHANNEL_ID, "常驻速记悬浮球", NotificationManager.IMPORTANCE_LOW).apply {
            description = "在应用前台和后台保持速记悬浮球常驻"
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
        const val ACTION_SYNC = "com.refract.study.bubble.SYNC"
        const val ACTION_HIDE_AND_STOP = "com.refract.study.bubble.HIDE_AND_STOP"
        const val ACTION_PAUSE_BUBBLE = "com.refract.study.bubble.PAUSE"
        const val ACTION_RESUME_BUBBLE = "com.refract.study.bubble.RESUME"

        @Volatile
        var isRunning: Boolean = false
            private set

        /** True only during active screen-frame capture so our own bubble is not inside the screenshot. */
        @Volatile
        private var captureHold: Boolean = false

        fun beginCaptureHold(context: Context) {
            captureHold = true
            refresh(context)
        }

        fun endCaptureHold(context: Context) {
            captureHold = false
            refresh(context)
        }

        fun refresh(context: Context) {
            if (!isRunning) return
            runCatching {
                context.startService(Intent(context, BubbleOverlayService::class.java).setAction(ACTION_SYNC))
            }
        }

        @Deprecated("Bubble is always resident; kept for binary source compatibility.", ReplaceWith("refresh(context)"))
        fun pauseIfRunning(context: Context) = refresh(context)

        @Deprecated("Bubble is always resident; kept for binary source compatibility.", ReplaceWith("refresh(context)"))
        fun resumeIfRunning(context: Context) = refresh(context)
    }
}

/** Helper used by activities and settings to start/sync the always-on overlay service safely. */
object BubbleController {
    fun canDrawOverlays(context: Context): Boolean = Settings.canDrawOverlays(context)

    /** Starts (if needed) and shows the resident bubble. Safe from a foreground Activity or settings page. */
    fun sync(context: Context) {
        if (!canDrawOverlays(context)) return
        runCatching {
            val intent = Intent(context, BubbleOverlayService::class.java).setAction(BubbleOverlayService.ACTION_SYNC)
            if (BubbleOverlayService.isRunning) {
                context.startService(intent)
            } else {
                androidx.core.content.ContextCompat.startForegroundService(context, intent)
            }
        }
    }

    fun showAfterLeave(context: Context) = sync(context)

    fun hideAndStop(context: Context) {
        if (!BubbleOverlayService.isRunning) return
        runCatching {
            context.startService(Intent(context, BubbleOverlayService::class.java).setAction(BubbleOverlayService.ACTION_HIDE_AND_STOP))
        }
    }
}
