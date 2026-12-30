package com.refract.study.feature.bubble

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.graphics.Point
import android.graphics.RectF
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager
import android.widget.Toast
import androidx.core.content.FileProvider
import com.refract.study.core.RefractApp
import java.io.File

/**
 * Short-lived foreground service (type mediaProjection) that captures ONE full-screen frame, immediately
 * releases the MediaProjection token (complying with Android 14 single-use consent), then presents a
 * full-screen CropOverlayView so the user can drag-select an area to crop and add into quick capture.
 */
class ScreenCaptureService : Service() {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var captureOverlayView: CropOverlayView? = null
    private var frameBitmap: Bitmap? = null
    private var sessionReleased = false
    private var finished = false
    private var attemptCount = 0

    override fun onCreate() {
        super.onCreate()
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "屏幕截图", NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) },
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null || finished) {
            stopSelf()
            return START_NOT_STICKY
        }
        startForegroundCapture()

        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
        @Suppress("DEPRECATION")
        val resultData: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            intent.getParcelableExtra(EXTRA_RESULT_DATA)
        }
        if (resultCode != android.app.Activity.RESULT_OK || resultData == null) {
            failAndReturnToPanel("未获得屏幕捕获授权")
            return START_NOT_STICKY
        }

        try {
            val projectionManager = getSystemService(MediaProjectionManager::class.java)
            val projection = projectionManager.getMediaProjection(resultCode, resultData)
            mediaProjection = projection
            val (w, h) = screenBounds()
            val reader = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 3)
            imageReader = reader
            virtualDisplay = projection.createVirtualDisplay(
                "refract-snip",
                w,
                h,
                resources.displayMetrics.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader.surface,
                null,
                mainHandler,
            )
            // Capture after the quick-capture panel and bubble have fully left the screen.
            mainHandler.postDelayed(captureFrameRunnable, 520L)
            mainHandler.postDelayed(timeoutRunnable, 90_000L)
        } catch (e: Exception) {
            failAndReturnToPanel("初始化屏幕捕获失败：${e.message ?: "权限受限"}")
        }
        return START_NOT_STICKY
    }

    private fun startForegroundCapture() {
        val notification: Notification = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_bubble_notify)
            .setContentTitle("折光 · 框选截图")
            .setContentText("正在截取屏幕并准备选区…")
            .setOngoing(true)
            .setShowWhen(false)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun screenBounds(): Pair<Int, Int> {
        val wm = getSystemService(WindowManager::class.java)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val b = wm.maximumWindowMetrics.bounds
            Pair(b.width().coerceAtLeast(1), b.height().coerceAtLeast(1))
        } else {
            val p = Point()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealSize(p)
            Pair(p.x.coerceAtLeast(1), p.y.coerceAtLeast(1))
        }
    }

    private val captureFrameRunnable = object : Runnable {
        override fun run() {
            if (finished || sessionReleased) return
            val reader = imageReader
            val image = reader?.acquireLatestImage()
            if (image == null) {
                attemptCount++
                if (attemptCount < 12) {
                    mainHandler.postDelayed(this, 120L)
                } else {
                    failAndReturnToPanel("截取屏幕画面超时，请重试")
                }
                return
            }
            try {
                val plane = image.planes[0]
                val buffer = plane.buffer
                val pixelStride = plane.pixelStride
                val rowStride = plane.rowStride
                val width = screenBounds().first
                val height = screenBounds().second
                val rowPadding = rowStride - pixelStride * width
                val paddedWidth = width + rowPadding / pixelStride
                val padded = Bitmap.createBitmap(paddedWidth, height, Bitmap.Config.ARGB_8888)
                buffer.rewind()
                padded.copyPixelsFromBuffer(buffer)
                image.close()
                val cropped = if (padded.width == width) padded else Bitmap.createBitmap(padded, 0, 0, width, height)
                frameBitmap = cropped
                // Frame captured -> release projection immediately (one-shot consent respected).
                releaseProjection()
                showCropOverlay(cropped)
            } catch (e: Exception) {
                runCatching { image.close() }
                failAndReturnToPanel("读取屏幕画面失败：${e.message ?: "未知原因"}")
            }
        }
    }

    private val timeoutRunnable = Runnable {
        if (!finished) finishSilently("已取消框选")
    }

    private fun releaseProjection() {
        sessionReleased = true
        runCatching { virtualDisplay?.release() }
        virtualDisplay = null
        runCatching { imageReader?.close() }
        imageReader = null
        runCatching { mediaProjection?.stop() }
        mediaProjection = null
    }

    private fun showCropOverlay(bitmap: Bitmap) {
        val wm = getSystemService(WindowManager::class.java)
        val overlay = CropOverlayView(
            context = this,
            sourceBitmap = bitmap,
            onConfirm = { rect -> confirmCrop(rect) },
            onCancel = { cancelAndReturnToPanel() },
        )
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }
        try {
            wm.addView(overlay, lp)
            overlay.requestFocus()
            captureOverlayView = overlay
            // Our own bubble is intentionally kept out of the screen capture, and stays hidden while
            // cropping so tapping the 添加 button never races with the bubble.
        } catch (e: Exception) {
            failAndReturnToPanel("无法显示框选层：${e.message ?: "请授予悬浮窗权限"}")
        }
    }

    private fun removeOverlay() {
        val v = captureOverlayView
        captureOverlayView = null
        if (v != null) runCatching { (getSystemService(WindowManager::class.java)).removeView(v) }
    }

    private fun confirmCrop(viewRect: RectF) {
        if (finished) return
        val bmp = frameBitmap ?: return cancelAndReturnToPanel()
        val vw = captureOverlayView?.width?.toFloat()?.coerceAtLeast(1f) ?: resources.displayMetrics.widthPixels.toFloat()
        val vh = captureOverlayView?.height?.toFloat()?.coerceAtLeast(1f) ?: resources.displayMetrics.heightPixels.toFloat()
        val left = (viewRect.left * bmp.width / vw).toInt().coerceIn(0, bmp.width - 1)
        val top = (viewRect.top * bmp.height / vh).toInt().coerceIn(0, bmp.height - 1)
        val right = (viewRect.right * bmp.width / vw).toInt().coerceIn(left + 1, bmp.width)
        val bottom = (viewRect.bottom * bmp.height / vh).toInt().coerceIn(top + 1, bmp.height)
        val piece = runCatching { Bitmap.createBitmap(bmp, left, top, right - left, bottom - top) }.getOrNull()
            ?: return cancelAndReturnToPanel()
        removeOverlay()

        Thread {
            try {
                val dir = File(cacheDir, "captures").apply { mkdirs() }
                val outFile = File(dir, "crop-${System.currentTimeMillis()}.png")
                outFile.outputStream().use { piece.compress(Bitmap.CompressFormat.PNG, 100, it) }
                if (piece !== bmp) runCatching { piece.recycle() }
                val uri: Uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", outFile)
                mainHandler.post {
                    finishAndOpenPanel(uri.toString(), toast = "截图已添加到速记草稿")
                }
            } catch (e: Exception) {
                mainHandler.post {
                    failAndReturnToPanel("保存截图失败：${e.message ?: "写入异常"}")
                }
            }
        }.start()
    }

    private fun cancelAndReturnToPanel() {
        finishAndOpenPanel(imageUriString = null, toast = null)
    }

    private fun failAndReturnToPanel(message: String) {
        finishAndOpenPanel(imageUriString = null, toast = message)
    }

    private fun finishSilently(message: String) {
        removeOverlay()
        releaseProjection()
        BubbleOverlayService.endCaptureHold(this)
        finished = true
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun finishAndOpenPanel(imageUriString: String?, toast: String?) {
        if (finished) return
        finished = true
        mainHandler.removeCallbacks(captureFrameRunnable)
        mainHandler.removeCallbacks(timeoutRunnable)
        removeOverlay()
        releaseProjection()
        BubbleOverlayService.endCaptureHold(this)

        if (toast != null) Toast.makeText(this, toast, Toast.LENGTH_SHORT).show()

        val openPanel = Intent().apply {
            setClassName(packageName, "com.refract.study.QuickCaptureActivity")
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION,
            )
            if (imageUriString != null) putExtra("extra_cropped_image_uri", imageUriString)
        }
        runCatching { startActivity(openPanel) }

        frameBitmap?.let { runCatching { it.recycle() } }
        frameBitmap = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(captureFrameRunnable)
        mainHandler.removeCallbacks(timeoutRunnable)
        removeOverlay()
        releaseProjection()
        BubbleOverlayService.endCaptureHold(this)
        frameBitmap?.let { runCatching { it.recycle() } }
        frameBitmap = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "refract_screen_capture"
        private const val NOTIFICATION_ID = 4102
        const val EXTRA_RESULT_CODE = "extra_media_projection_code"
        const val EXTRA_RESULT_DATA = "extra_media_projection_data"
    }
}
