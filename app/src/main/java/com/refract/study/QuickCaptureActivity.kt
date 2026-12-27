package com.refract.study

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.refract.study.core.RefractApp
import com.refract.study.core.RefractVmFactory
import com.refract.study.core.model.UserPreferences
import com.refract.study.designsystem.theme.RefractTheme
import com.refract.study.designsystem.theme.ThemePack
import com.refract.study.feature.bubble.BubbleOverlayService
import com.refract.study.feature.bubble.QuickCaptureScreen
import com.refract.study.feature.bubble.QuickCaptureViewModel
import java.lang.ref.WeakReference

/**
 * Translucent panel opened by the floating bubble. It reuses the bubble foreground service for
 * background persistence and closes itself as soon as the main app comes to the foreground.
 */
class QuickCaptureActivity : ComponentActivity() {
    private val resumeHandler = Handler(Looper.getMainLooper())
    private val resumeBubbleRunnable = Runnable {
        // If MainActivity started in the meantime the service has already stopped, so this is a no-op.
        BubbleOverlayService.resumeIfRunning(applicationContext)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        current = WeakReference(this)
        val container = (application as RefractApp).container
        setContent {
            val prefs by container.settings.preferences.collectAsState(initial = UserPreferences())
            val pack = runCatching { ThemePack.valueOf(prefs.themePack) }.getOrDefault(ThemePack.MIST)
            RefractTheme(pack = pack, motionEnabled = !prefs.reduceMotion) {
                val scrimProgress = remember { Animatable(if (prefs.reduceMotion) 1f else 0f) }
                LaunchedEffect(prefs.reduceMotion) {
                    scrimProgress.animateTo(1f, tween(if (prefs.reduceMotion) 0 else 240))
                }
                val viewModel: QuickCaptureViewModel = viewModel(
                    key = "quick-capture",
                    factory = RefractVmFactory(container) { QuickCaptureViewModel(it) },
                )
                val context = LocalContext.current
                val wideScreen = LocalConfiguration.current.screenWidthDp >= 840
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF0B0C0A).copy(alpha = 0.24f * scrimProgress.value))
                        .pointerInput(Unit) {
                            detectTapGestures {
                                // Tap outside the panel: discard unsaved input and return to the bubble.
                                if (!viewModel.state.value.saving) {
                                    viewModel.discard()
                                    finish()
                                }
                            }
                        }
                        .imePadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    contentAlignment = if (wideScreen) Alignment.CenterEnd else Alignment.BottomCenter,
                ) {
                    QuickCaptureScreen(
                        viewModel = viewModel,
                        onFinish = { finish() },
                        modifier = Modifier.pointerInput(Unit) { detectTapGestures { } },
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        resumeHandler.removeCallbacks(resumeBubbleRunnable)
        BubbleOverlayService.pauseIfRunning(this)
    }

    override fun onStop() {
        super.onStop()
        // If the user goes Home / switches apps while the panel is open, bring the bubble back.
        resumeHandler.removeCallbacks(resumeBubbleRunnable)
        resumeHandler.postDelayed(resumeBubbleRunnable, 420L)
    }

    override fun onDestroy() {
        if (current?.get() === this) current = null
        resumeHandler.removeCallbacks(resumeBubbleRunnable)
        resumeHandler.postDelayed(resumeBubbleRunnable, 420L)
        super.onDestroy()
    }

    companion object {
        private var current: WeakReference<QuickCaptureActivity>? = null

        /** Called by MainActivity.onStart: closes a lingering quick-capture panel without delay. */
        fun finishIfOpen() {
            val activity = current?.get() ?: return
            activity.runOnUiThread {
                if (!activity.isFinishing && !activity.isDestroyed) activity.finish()
            }
        }
    }
}
