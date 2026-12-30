package com.refract.study

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.refract.study.core.RefractApp
import com.refract.study.core.model.BlockFactory
import com.refract.study.designsystem.theme.RefractTheme
import com.refract.study.feature.editor.EditorViewModel
import com.refract.study.ui.RefractRoot
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-port-xxhdpi")
class LibraryMultiSelectAndBlankTitleTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()
    private val app get() = ApplicationProvider.getApplicationContext() as RefractApp

    private fun pumpMain(ms: Long) {
        val end = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < end) {
            shadowOf(Looper.getMainLooper()).idleFor(50, TimeUnit.MILLISECONDS)
            Thread.sleep(15)
        }
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun blankTitleStaysBlankDuringAutoSaveAndRestoresOnlyOnExit() {
        val noteId = runBlocking {
            app.container.noteRepository.createNote(
                initialBlocks = listOf(BlockFactory.text(text = "正文首段用于自动派生标题")),
                manualTitle = "上一次保存标题",
            )
        }
        val vm = EditorViewModel(app.container, noteId)
        var deadline = System.currentTimeMillis() + 8_000
        while (vm.state.value.loading && System.currentTimeMillis() < deadline) pumpMain(60)
        assertEquals("上一次保存标题", vm.state.value.title)

        // User clears title: auto-save runs, title field must STAY blank while staying on the page.
        vm.updateTitle("")
        pumpMain(2_200)
        assertEquals("自动保存时标题为空不应恢复上一次保存的标题", "", vm.state.value.title)
        assertEquals("", vm.state.value.title.let { vm.state.value.title })
        assertTrue("保存时仍需保持 titleAuto 为空态标记", vm.state.value.titleAuto)

        // Exiting with blank title restores the title on exit.
        var exited = false
        vm.flushAndExit { exited = true }
        deadline = System.currentTimeMillis() + 6_000
        while (!exited && System.currentTimeMillis() < deadline) pumpMain(80)
        assertTrue(exited)
        assertTrue("退出编辑页面时若标题为空才恢复标题", vm.state.value.title.isNotBlank())
    }

    @Test
    fun libraryMultiSelectAcrossViewsAndBatchMove() {
        runBlocking { app.container.settings.setReduceMotion(true) }
        val folder = runBlocking { app.container.taxonomyRepository.createFolder("多选测试目录") }
        val nA = runBlocking {
            app.container.noteRepository.createNote(
                initialBlocks = listOf(BlockFactory.text(text = "正文甲")),
                folderId = folder, manualTitle = "多选验证笔记甲",
            )
        }
        val nB = runBlocking {
            app.container.noteRepository.createNote(
                initialBlocks = listOf(BlockFactory.text(text = "正文乙")),
                folderId = folder, manualTitle = "多选验证笔记乙",
            )
        }
        runBlocking { app.container.noteRepository.addTagToNotes(listOf(nA), "多选标签") }

        composeRule.setContent {
            RefractTheme(motionEnabled = false) {
                Box(Modifier.fillMaxSize()) {
                    RefractRoot(app.container)
                }
            }
        }
        composeRule.waitUntil(8_000) { composeRule.onAllNodesWithContentDescription("档案滑轨").fetchSemanticsNodes().isNotEmpty() }
        composeRule.waitForIdle()

        // 1) Folder 3D view: enter multi-select and select via 3D bottom "选择" button.
        composeRule.onNodeWithText("多选").performClick()
        composeRule.onNodeWithText("已选 0").assertExists()
        composeRule.onNodeWithText("选择").performClick()
        composeRule.onNodeWithText("已选 1").assertExists()

        // Switch to flat list and select second note by tapping its row; batch move both to 未分类.
        composeRule.onNodeWithText("平面列表").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("多选验证笔记", substring = true).let { }
        // Tap both specific notes to ensure two selected.
        val deadline = System.currentTimeMillis() + 5_000
        while (composeRule.onAllNodesWithText("已选 2").fetchSemanticsNodes().isEmpty() && System.currentTimeMillis() < deadline) {
            val rowA = composeRule.onAllNodesWithText("多选验证笔记甲", substring = true)
            if (rowA.fetchSemanticsNodes().isNotEmpty()) rowA[0].performClick()
            val rowB = composeRule.onAllNodesWithText("多选验证笔记乙", substring = true)
            if (rowB.fetchSemanticsNodes().isNotEmpty() && composeRule.onAllNodesWithText("已选 2").fetchSemanticsNodes().isEmpty()) rowB[0].performClick()
            pumpMain(150)
        }
        composeRule.onNodeWithText("已选 2").assertExists()

        composeRule.onNodeWithText("移动").performScrollTo().performClick()
        composeRule.onNodeWithText("移动到文件夹").assertExists()
        composeRule.onNodeWithText("未分类", substring = false).performClick()
        val moveDeadline = System.currentTimeMillis() + 5_000
        while (System.currentTimeMillis() < moveDeadline) {
            val moved = runBlocking {
                val da = app.container.noteRepository.observeNote(nA).first()?.note?.folderId
                val db = app.container.noteRepository.observeNote(nB).first()?.note?.folderId
                da == null && db == null
            }
            if (moved) break
            pumpMain(100)
        }
        assertEquals(null, runBlocking { app.container.noteRepository.observeNote(nA).first()?.note?.folderId })

        // Exit selection mode via ClosePill.
        val exitBar = composeRule.onNodeWithContentDescription("退出多选")
        exitBar.performScrollTo().performClick()
        composeRule.onNodeWithText("多选").assertExists()

        // 2) Outline page has multi-select entry.
        composeRule.onNodeWithText("大纲").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("多选").assertExists()

        // 3) Tag page has multi-select entry (enter multi-select and select linked note under 多选标签).
        composeRule.onNodeWithText("标签").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("多选").assertExists()

        // 4) Graph (谱系) page must NOT show multi-select entry.
        composeRule.onNodeWithText("谱系").performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithText("多选").fetchSemanticsNodes().isEmpty())
    }
}
