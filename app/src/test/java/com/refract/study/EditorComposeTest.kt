package com.refract.study

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.refract.study.core.RefractApp
import com.refract.study.designsystem.theme.RefractTheme
import com.refract.study.feature.editor.EditorScreen
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Compose smoke test for opening a new note in the block editor. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1280dp-h800dp-land-xhdpi")
class EditorComposeTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun prepare() {
        val app = ApplicationProvider.getApplicationContext<RefractApp>()
        runBlocking { app.container.settings.setReduceMotion(true) }
    }

    @Test
    fun newNoteEditorLoadsBlocksAndToolbar() {
        composeRule.setContent {
            RefractTheme(motionEnabled = false) {
                Box(Modifier.fillMaxSize()) {
                    EditorScreen(
                        noteId = 0L,
                        startRecording = false,
                        focusBlockId = null,
                        onBack = {},
                        onOpenAsrSettings = {},
                    )
                }
            }
        }
        composeRule.waitUntil(8_000) {
            composeRule.onAllNodesWithText("写点什么…").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("写点什么…").assertExists()
        composeRule.onNodeWithText("正文").assertExists()
        composeRule.onNodeWithText("H1").assertExists()
        composeRule.onNodeWithText("图片").assertExists()
        composeRule.onNodeWithText("录音").assertExists()
    }
}
