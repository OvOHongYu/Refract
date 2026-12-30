package com.refract.study

import android.app.Activity
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.refract.study.core.RefractApp
import com.refract.study.core.RefractVmFactory
import com.refract.study.core.model.UserPreferences
import com.refract.study.designsystem.theme.RefractTheme
import com.refract.study.designsystem.theme.ThemePack
import com.refract.study.feature.bubble.BubbleOverlayService
import com.refract.study.feature.bubble.QuickCaptureScreen
import com.refract.study.feature.bubble.QuickCaptureViewModel
import com.refract.study.feature.bubble.ScreenCaptureService

/**
 * Translucent quick-capture panel opened by the always-on bubble. Hosts:
 *  - text / multi-image / audio capture,
 *  - screen-region snipping via MediaProjection + CropOverlayView (results come back here via intent extra),
 *  - quick search that jumps into the main editor for browsing & editing.
 */
class QuickCaptureActivity : ComponentActivity() {
    private val pendingAttachUri = mutableStateOf<String?>(null)
    private lateinit var projectionLauncher: ActivityResultLauncher<Intent>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as RefractApp).container

        projectionLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK && result.data != null) {
                startScreenSnipSession(result.resultCode, result.data!!)
            } else {
                captureVmRef?.showError("未获得屏幕捕获授权，已取消框选截图")
            }
        }

        handleIntentExtras(intent)

        setContent {
            val prefs by container.settings.preferences.collectAsState(initial = UserPreferences())
            val pack = runCatching { ThemePack.valueOf(prefs.themePack) }.getOrDefault(ThemePack.MIST)
            RefractTheme(pack = pack, motionEnabled = !prefs.reduceMotion) {
                val scrimProgress = remember { Animatable(if (prefs.reduceMotion) 1f else 0f) }
                LaunchedEffect(prefs.reduceMotion) {
                    scrimProgress.animateTo(1f, tween(if (prefs.reduceMotion) 0 else 220))
                }
                val viewModel: QuickCaptureViewModel = viewModel(
                    key = "quick-capture",
                    factory = RefractVmFactory(container) { QuickCaptureViewModel(it) },
                )
                captureVmRef = viewModel
                val attachTarget = pendingAttachUri.value
                LaunchedEffect(attachTarget, viewModel) {
                    if (!attachTarget.isNullOrBlank()) {
                        viewModel.addImages(listOf(Uri.parse(attachTarget)))
                        pendingAttachUri.value = null
                    }
                }

                val context = LocalContext.current
                val wideScreen = LocalConfiguration.current.screenWidthDp >= 840
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF0B0C0A).copy(alpha = 0.24f * scrimProgress.value))
                        .pointerInput(Unit) {
                            detectTapGestures {
                                if (!viewModel.state.value.saving) {
                                    viewModel.persistDraftOnClose()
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
                        onStartCropScreenshot = { launchScreenSnipPermission() },
                        onOpenNote = { noteId -> openNoteInMainEditor(noteId) },
                        modifier = Modifier.pointerInput(Unit) { detectTapGestures { } },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntentExtras(intent)
    }

    private fun handleIntentExtras(intent: Intent?) {
        val uriStr = intent?.getStringExtra("extra_cropped_image_uri")
        if (!uriStr.isNullOrBlank()) {
            intent.removeExtra("extra_cropped_image_uri")
            pendingAttachUri.value = uriStr
        }
    }

    private fun launchScreenSnipPermission() {
        val manager = getSystemService(MediaProjectionManager::class.java)
        projectionLauncher.launch(manager.createScreenCaptureIntent())
    }

    private fun startScreenSnipSession(resultCode: Int, data: Intent) {
        // Temporarily hide our bubble while capturing and push this panel away so the screenshot
        // contains only the underlying screen content, never our own overlay windows.
        BubbleOverlayService.beginCaptureHold(applicationContext)
        try {
            moveTaskToBack(false)
            val svc = Intent(this, ScreenCaptureService::class.java).apply {
                putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, resultCode)
                putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, data)
            }
            ContextCompat.startForegroundService(this, svc)
        } catch (e: Exception) {
            BubbleOverlayService.endCaptureHold(applicationContext)
            bringSelfBack()
            captureVmRef?.showError("启动屏幕截图失败：${e.message ?: "系统限制"}")
        }
    }

    private fun bringSelfBack() {
        runCatching {
            val reopen = Intent(this, QuickCaptureActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NO_ANIMATION,
            )
            startActivity(reopen)
        }
    }

    private fun openNoteInMainEditor(noteId: Long) {
        val intent = Intent().apply {
            setClassName(packageName, "com.refract.study.MainActivity")
            putExtra(MainActivity.EXTRA_OPEN_NOTE_ID, noteId)
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP,
            )
        }
        runCatching { startActivity(intent) }
        finish()
    }

    companion object {
        private var captureVmRef: QuickCaptureViewModel? = null
    }
}
