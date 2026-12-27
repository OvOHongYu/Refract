package com.refract.study

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.lifecycleScope
import com.refract.study.core.RefractApp
import com.refract.study.designsystem.theme.RefractTheme
import com.refract.study.designsystem.theme.ThemePack
import com.refract.study.feature.bubble.BubbleController
import com.refract.study.ui.RefractRoot
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val container get() = (application as RefractApp).container

    @Volatile
    private var bubbleEnabled: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
        )
        lifecycleScope.launch {
            container.settings.preferences.collect { prefs -> bubbleEnabled = prefs.bubbleEnabled }
        }
        setContent {
            val prefs by container.settings.preferences.collectAsState(initial = com.refract.study.core.model.UserPreferences())
            val pack = runCatching { ThemePack.valueOf(prefs.themePack) }.getOrDefault(ThemePack.MIST)
            SideEffect {
                window.setBackgroundDrawable(
                    android.graphics.drawable.ColorDrawable(com.refract.study.designsystem.theme.colorsFor(pack).bgBase.toArgb())
                )
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                val lightBars = pack != ThemePack.OBSIDIAN
                controller.isAppearanceLightStatusBars = lightBars
                controller.isAppearanceLightNavigationBars = lightBars
            }
            RefractTheme(pack = pack, motionEnabled = !prefs.reduceMotion) {
                RefractRoot(container)
            }
        }
    }

    /**
     * Called just before the main activity leaves the foreground (Home, Recents, etc.). At this
     * moment the process is still foreground-eligible to start the bubble foreground service.
     */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (bubbleEnabled && BubbleController.canDrawOverlays(this)) {
            BubbleController.showAfterLeave(this)
        }
    }

    override fun onStart() {
        super.onStart()
        // Returning to the app always dismisses the floating bubble and any open quick-capture panel.
        BubbleController.hideAndStop(this)
        QuickCaptureActivity.finishIfOpen()
    }
}
