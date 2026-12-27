package com.refract.study

import android.os.Looper
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.refract.study.core.RefractApp
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Lightweight startup smoke test: boots the real Application container, applies the reduce-motion
 * preference (so ambient shaders do not keep the test looper busy), then launches MainActivity with
 * its Compose content and confirms the first screen composes without crashing.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1280dp-h800dp-land-xhdpi")
class AppSmokeTest {
    @Before
    fun prepare() {
        val app = ApplicationProvider.getApplicationContext<RefractApp>()
        assertNotNull(app.container)
        runBlocking { app.container.settings.setReduceMotion(true) }
    }

    @Test
    fun mainActivityLaunchesAndComposesLibraryScreen() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertFalse(activity.isFinishing)
                assertFalse(activity.isDestroyed)
            }
            // Let Compose's first frame(s) and Room/DataStore initializers run on the main looper.
            repeat(6) {
                shadowOf(Looper.getMainLooper()).idle()
                Thread.sleep(30)
            }
            scenario.onActivity { activity ->
                assertFalse("MainActivity crashed during initial composition", activity.isFinishing)
                assertNotNull(activity.window.decorView)
            }
        }
    }

    @Test
    fun quickCaptureActivityLaunchesAndComposesPanel() {
        ActivityScenario.launch(QuickCaptureActivity::class.java).use { scenario ->
            repeat(4) {
                shadowOf(Looper.getMainLooper()).idle()
                Thread.sleep(30)
            }
            scenario.onActivity { activity ->
                assertFalse("QuickCaptureActivity crashed during composition", activity.isFinishing)
                assertNotNull(activity.window.decorView)
            }
        }
    }
}
