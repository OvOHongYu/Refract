package com.refract.study

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.refract.study.core.RefractApp
import com.refract.study.designsystem.theme.RefractTheme
import com.refract.study.feature.pomodoro.PomodoroScreen
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Compose-level smoke test for the immersive pomodoro room: initial scene + dock + opening the
 * scene library sheet. Motion is disabled so ambient loops do not interfere with idling.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1280dp-h800dp-land-xhdpi")
class FocusRoomComposeTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun prepare() {
        val app = ApplicationProvider.getApplicationContext<RefractApp>()
        runBlocking { app.container.settings.setReduceMotion(true) }
    }

    @Test
    fun focusRoomShowsStartActionAndOpensSceneLibrary() {
        composeRule.setContent {
            RefractTheme(motionEnabled = false) {
                Box(Modifier.fillMaxSize()) {
                    PomodoroScreen(onBack = {})
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("开始专注").assertIsDisplayed()

        composeRule.onNodeWithText("场景").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("背景与氛围").assertIsDisplayed()
        composeRule.onNodeWithText("导入 Live2D").assertIsDisplayed()
        composeRule.onNodeWithText("导入 Spine").assertIsDisplayed()
    }
}
