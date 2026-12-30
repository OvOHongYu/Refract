package com.refract.study

import android.graphics.Bitmap
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.refract.study.core.RefractApp
import com.refract.study.core.model.BlockFactory
import com.refract.study.designsystem.theme.RefractTheme
import com.refract.study.feature.bubble.QuickCaptureScreen
import com.refract.study.feature.bubble.QuickCaptureViewModel
import com.refract.study.feature.editor.EditorViewModel
import com.refract.study.feature.settings.AppearanceScreen
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-port-xxhdpi")
class DraftAndTitleRegressionTest {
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
    fun editorTitleDoesNotRevertToOldTitleDuringSaveOrBackgroundDbWrites() {
        val noteId = runBlocking {
            app.container.noteRepository.createNote(
                initialBlocks = listOf(BlockFactory.text(text = "正文内容")),
                manualTitle = "旧标题",
            )
        }
        val vm = EditorViewModel(app.container, noteId)
        var deadline = System.currentTimeMillis() + 8_000
        while (vm.state.value.loading && System.currentTimeMillis() < deadline) pumpMain(60)
        assertEquals("旧标题", vm.state.value.title)

        // Edit title, then background/external DB write with old title lands before local save.
        vm.updateTitle("全新标题甲")
        runBlocking {
            app.container.noteRepository.saveNote(noteId, "旧标题", false, listOf(BlockFactory.text(text = "后台回写")))
        }
        pumpMain(150)
        assertEquals("本地未确认标题不能被 DB 旧标题覆盖", "全新标题甲", vm.state.value.title)

        // Trigger debounced save; while in-flight type more title text and emit another old-title DB snapshot.
        pumpMain(480)
        vm.updateTitle("全新标题乙最终")
        runBlocking {
            app.container.noteRepository.saveNote(noteId, "旧标题", false, listOf(BlockFactory.text(text = "后台第二次回写")))
        }

        // Keep pumping main thread until our follow-up save persists "全新标题乙最终" into Room.
        deadline = System.currentTimeMillis() + 10_000
        var persistedInDb = false
        while (System.currentTimeMillis() < deadline) {
            pumpMain(120)
            assertEquals("标题在保存过程中不得回退为旧标题", "全新标题乙最终", vm.state.value.title)
            val dbTitle = runBlocking { app.container.noteRepository.observeNote(noteId).first()?.note?.title }
            if (dbTitle == "全新标题乙最终") {
                persistedInDb = true
                break
            }
        }
        assertTrue("修改过程中新增的标题也必须自动补存进数据库", persistedInDb)

        // Extra idle window to confirm no delayed Room emission reverts title back to old.
        pumpMain(1_500)
        assertEquals("全新标题乙最终", vm.state.value.title)
    }

    @Test
    fun quickCaptureCloseKeepsDraftAndNewViewModelRestoresAllFields() {
        QuickCaptureViewModel(app.container).clearDraft()
        val png = File(app.cacheDir, "draft_source_test.png")
        val bmp = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(0xFFE47E19.toInt())
        png.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }

        val vm1 = QuickCaptureViewModel(app.container)
        vm1.setText("悬浮球未保存草稿要保留")
        vm1.toggleTag(4242L)
        vm1.addImages(listOf(android.net.Uri.fromFile(png)))
        pumpMain(300)

        var closed = false
        composeRule.setContent {
            RefractTheme(motionEnabled = false) {
                Box(Modifier.fillMaxSize()) {
                    QuickCaptureScreen(viewModel = vm1, onFinish = { closed = true })
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("关闭速记").performClick()
        assertTrue(closed)
        assertEquals("点击关闭不应清空内存草稿", "悬浮球未保存草稿要保留", vm1.state.value.text)

        // Wait for internal image caching to finish (replaces temporary gallery Uri with app file Uri).
        val deadline = System.currentTimeMillis() + 5_000
        while (System.currentTimeMillis() < deadline && vm1.state.value.imageUris.none { it.scheme == "file" }) {
            pumpMain(80)
        }

        // Brand-new ViewModel (simulating reopened panel / process recreation) restores everything.
        val vm2 = QuickCaptureViewModel(app.container)
        assertEquals("悬浮球未保存草稿要保留", vm2.state.value.text)
        assertTrue(4242L in vm2.state.value.selectedTagIds)
        assertEquals(1, vm2.state.value.imageUris.size)
        val restoredImg = vm2.state.value.imageUris.first()
        assertEquals("file", restoredImg.scheme)
        assertTrue(File(restoredImg.path.orEmpty()).exists())

        // Explicit clear button still works and clears persisted draft.
        vm2.clearDraft()
        val vm3 = QuickCaptureViewModel(app.container)
        assertEquals("", vm3.state.value.text)
        assertTrue(vm3.state.value.imageUris.isEmpty())
        assertFalse(vm3.state.value.selectedTagIds.contains(4242L))
    }

    @Test
    fun transitionAnimationSwitchExistsAndTogglesRepository() {
        runBlocking { app.container.settings.setTransitionEnabled(true) }
        composeRule.setContent {
            RefractTheme(motionEnabled = false) {
                AppearanceScreen(onBack = {})
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("转场动画").assertExists()
        assertTrue(runBlocking { app.container.settings.currentPreferences().transitionEnabled })

        val switchMatcher = SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.Role, Role.Switch)
        composeRule.onAllNodes(switchMatcher)[0].performClick()
        pumpMain(500)
        assertFalse("关闭转场开关应写入偏好", runBlocking { app.container.settings.currentPreferences().transitionEnabled })

        composeRule.onAllNodes(switchMatcher)[0].performClick()
        pumpMain(500)
        assertTrue(runBlocking { app.container.settings.currentPreferences().transitionEnabled })
    }
}
