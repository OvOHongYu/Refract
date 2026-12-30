package com.refract.study

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import com.refract.study.core.RefractApp
import com.refract.study.designsystem.theme.RefractTheme
import com.refract.study.designsystem.theme.ThemePack
import com.refract.study.feature.bubble.BubbleController
import com.refract.study.ui.RefractRoot
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val container get() = (application as RefractApp).container
    private val pendingOpenNoteId = mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIntentExtra(intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
        )
        lifecycleScope.launch {
            container.settings.preferences.collect { prefs ->
                if (prefs.bubbleEnabled && BubbleController.canDrawOverlays(this@MainActivity)) {
                    BubbleController.sync(applicationContext)
                }
            }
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
                RefractRoot(
                    container,
                    pendingOpenNoteId = pendingOpenNoteId.value,
                    onConsumeOpenNote = { pendingOpenNoteId.value = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntentExtra(intent)
    }

    private fun handleIntentExtra(intent: Intent?) {
        val id = intent?.getLongExtra(EXTRA_OPEN_NOTE_ID, -1L) ?: -1L
        intent?.removeExtra(EXTRA_OPEN_NOTE_ID)
        if (id > 0L) pendingOpenNoteId.value = id
    }

    override fun onStart() {
        super.onStart()
        // Keep the bubble always resident in foreground as well; never hide or stop it on return.
        BubbleController.sync(this)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        BubbleController.showAfterLeave(this)
    }

    companion object {
        const val EXTRA_OPEN_NOTE_ID = "com.refract.study.extra.OPEN_NOTE_ID"
    }
}
