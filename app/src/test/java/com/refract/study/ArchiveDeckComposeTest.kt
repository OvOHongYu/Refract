package com.refract.study

import android.os.Looper
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.text.AnnotatedString
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.hasSetTextAction
import androidx.test.core.app.ApplicationProvider
import com.refract.study.core.RefractApp
import com.refract.study.core.model.BlockFactory
import com.refract.study.core.model.BlockType
import com.refract.study.designsystem.component.ArchiveDeck
import com.refract.study.designsystem.component.ArchiveDeckItem
import com.refract.study.designsystem.theme.RefractTheme
import com.refract.study.feature.search.SearchScreen
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-port-xxhdpi")
class ArchiveDeckComposeTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val app get() = ApplicationProvider.getApplicationContext<RefractApp>()

    @Before
    fun prepare() {
        runBlocking { app.container.settings.setReduceMotion(true) }
    }

    private fun sampleItems() = listOf(
        ArchiveDeckItem(11L, "X-011", "NO.011", "DOC", "文本档案", "档案甲", AnnotatedString("第一份摘要"), listOf("结构"), "ARCHIVE INDEX", "实验室 · 结构", "12.26"),
        ArchiveDeckItem(12L, "X-012", "NO.012", "IMG", "图文档案", "档案乙", AnnotatedString("第二份摘要"), listOf("校准"), "ARCHIVE INDEX", "实验室 · 校准", "12.26"),
        ArchiveDeckItem(13L, "X-013", "NO.013", "AUD", "音频档案", "档案丙", AnnotatedString("第三份摘要"), listOf("档案"), "ARCHIVE INDEX", "未分类", "12.26"),
        ArchiveDeckItem(14L, "X-014", "NO.014", "DOC", "文本档案", "档案丁", AnnotatedString("第四份摘要"), listOf("边界"), "ARCHIVE INDEX", "未分类", "12.26"),
    )

    private fun setTrackFraction(f: Float) {
        composeRule.onNodeWithContentDescription("档案滑轨").performSemanticsAction(SemanticsActions.SetProgress) { it(f) }
        composeRule.waitForIdle()
    }

    @Test
    fun matrixSlidesContinuouslyThenLiftsOpensAndReturns() {
        var openedId = -1L
        var selectedId = -1L
        composeRule.setContent {
            RefractTheme(motionEnabled = false) {
                Box(Modifier.fillMaxSize()) {
                    ArchiveDeck(
                        items = sampleItems(),
                        onOpenItem = { openedId = it },
                        onToggleSelect = { selectedId = it },
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("档案滑轨").assertExists()
        assertTrue(composeRule.onAllNodesWithText("X-", substring = true).fetchSemanticsNodes().isNotEmpty())

        // Continuous fractional slide (no page snap).
        setTrackFraction(0.37f)
        val rangeInfo = composeRule.onNodeWithContentDescription("档案滑轨")
            .fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo]
        assertEquals(0.37f, rangeInfo.current, 0.01f)

        // Lift focused candidate from its matrix slot.
        composeRule.onNodeWithText("抽出档案").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("放回矩阵").assertExists()
        assertTrue(composeRule.onAllNodesWithText("已抽出", substring = true).fetchSemanticsNodes().isNotEmpty())

        composeRule.onNodeWithText("选择").performClick()
        assertTrue(selectedId > 0L)

        composeRule.onNodeWithText("打开档案").performClick()
        assertEquals(selectedId, openedId)

        composeRule.onNodeWithText("放回矩阵").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("抽出档案").assertExists()
    }

    @Test
    fun motionEnabledLiftAnimatesAndSettles() {
        composeRule.setContent {
            RefractTheme(motionEnabled = true) {
                Box(Modifier.fillMaxSize()) { ArchiveDeck(items = sampleItems(), onOpenItem = {}) }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("抽出档案").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("放回矩阵").assertExists()
        composeRule.onNodeWithText("放回矩阵").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("抽出档案").assertExists()
    }

    @Test
    fun unfoldPreviewAnimatesImmediatelyAndSettles() {
        composeRule.setContent {
            RefractTheme(motionEnabled = true) {
                Box(Modifier.fillMaxSize()) { ArchiveDeck(items = sampleItems(), onOpenItem = {}) }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("抽出档案").performClick()

        fun railView(): android.view.View {
            fun walk(v: android.view.View): android.view.View? {
                if (v.javaClass.simpleName == "RailCarouselView") return v
                if (v is android.view.ViewGroup) {
                    for (i in 0 until v.childCount) walk(v.getChildAt(i))?.let { return it }
                }
                return null
            }
            return requireNotNull(walk(composeRule.activity.window.decorView))
        }
        fun field(name: String): Any? {
            val f = railView().javaClass.getDeclaredField(name).apply { isAccessible = true }
            return f.get(railView())
        }

        // After 450ms of frame time (delay 170ms + ~280ms into 540ms unfold), flap must be mid/late unfold.
        shadowOf(Looper.getMainLooper()).idleFor(450, TimeUnit.MILLISECONDS)
        composeRule.waitForIdle()
        val midUnfold = field("unfoldT") as Float
        assertTrue("Unfold should progress immediately (got $midUnfold at 450ms), not wait seconds", midUnfold > 0.2f)

        // By 1.5s both lift and unfold must be complete and frame loop stopped (previously stalled ~240 frames).
        shadowOf(Looper.getMainLooper()).idleFor(1_100, TimeUnit.MILLISECONDS)
        composeRule.waitForIdle()
        assertEquals(1f, field("unfoldT") as Float, 0.001f)
        assertEquals(false, field("animating"))

        composeRule.onNodeWithText("放回矩阵").performClick()
        shadowOf(Looper.getMainLooper()).idleFor(1_200, TimeUnit.MILLISECONDS)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("抽出档案").assertExists()
    }

    @Test
    @Config(sdk = [34], qualifiers = "w1280dp-h800dp-land-xhdpi")
    fun mergedFolderPageFiltersArchiveBySelectedFolder() {
        val folderA = runBlocking { app.container.taxonomyRepository.createFolder("合并归档甲组") }
        val folderB = runBlocking { app.container.taxonomyRepository.createFolder("合并归档乙组") }
        runBlocking {
            repeat(2) { i ->
                app.container.noteRepository.createNote(
                    initialBlocks = listOf(BlockFactory.text(text = "甲组色散笔记正文 $i")),
                    folderId = folderA, manualTitle = "甲组专属笔记$i",
                )
            }
            app.container.noteRepository.createNote(
                initialBlocks = listOf(BlockFactory.text(text = "乙组光谱笔记正文")),
                folderId = folderB, manualTitle = "乙组专属笔记",
            )
        }
        composeRule.setContent {
            RefractTheme(motionEnabled = false) {
                Box(Modifier.fillMaxSize()) {
                    com.refract.study.ui.RefractRoot(app.container)
                }
            }
        }
        composeRule.waitUntil(8_000) { composeRule.onAllNodesWithContentDescription("档案滑轨").fetchSemanticsNodes().isNotEmpty() }
        composeRule.waitForIdle()

        // Merged folder page is the default first lens; old "卡片" lens tab removed.
        assertTrue(composeRule.onAllNodesWithText("卡片").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("档案翻阅").fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("平面列表").fetchSemanticsNodes().isNotEmpty())

        // Selecting folder A restricts 3D rail to folder A's two notes only (scroll horizontal chip row to reveal it).
        composeRule.onNodeWithText("合并归档甲组").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(2, countRailItems())

        // Flat mode is folder & notes list filtered to the same folder.
        composeRule.onNodeWithText("平面列表").performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithText("甲组专属笔记", substring = true).fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("乙组专属笔记", substring = true).fetchSemanticsNodes().isEmpty())

        // Switching back to 3D keeps the same folder filter.
        composeRule.onNodeWithText("档案翻阅").performClick()
        composeRule.waitForIdle()
        assertEquals(2, countRailItems())
    }

    private fun countRailItems(): Int {
        fun walk(v: android.view.View): Int? {
            if (v.javaClass.simpleName == "RailCarouselView") {
                val f = v.javaClass.getDeclaredField("items").apply { isAccessible = true }
                return (f.get(v) as List<*>).size
            }
            if (v is android.view.ViewGroup) {
                for (i in 0 until v.childCount) walk(v.getChildAt(i))?.let { return it }
            }
            return null
        }
        return requireNotNull(walk(composeRule.activity.window.decorView))
    }

    @Test
    fun searchMatrixSlidesLiftsAndOpensNote() {
        val marker = "矩阵检索晶格"
        runBlocking {
            repeat(4) { i ->
                val title = "$marker 第${i + 1}卷"
                app.container.noteRepository.createNote(
                    initialBlocks = listOf(
                        BlockFactory.text(BlockType.HEADING1, title),
                        BlockFactory.text(text = "$marker 的平行薄板矩阵参数记录 $i"),
                    ),
                    manualTitle = title,
                )
            }
        }
        var openedId = -1L
        composeRule.setContent {
            RefractTheme(motionEnabled = false) {
                Box(Modifier.fillMaxSize()) {
                    SearchScreen(onBack = {}, onOpenNote = { openedId = it })
                }
            }
        }
        composeRule.onNode(hasSetTextAction()).performTextInput(marker)
        val deadline = System.currentTimeMillis() + 12_000
        var found = false
        while (System.currentTimeMillis() < deadline && !found) {
            shadowOf(Looper.getMainLooper()).idleFor(120, TimeUnit.MILLISECONDS)
            composeRule.waitForIdle()
            found = composeRule.onAllNodesWithContentDescription("档案滑轨").fetchSemanticsNodes().isNotEmpty()
            if (!found) Thread.sleep(60)
        }
        assertTrue("Expected 3D archive matrix in search results", found)

        composeRule.onNodeWithText("抽出档案").performScrollTo()
        composeRule.onNodeWithText("抽出档案").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("打开档案").performScrollTo()
        composeRule.onNodeWithText("打开档案").performClick()
        assertTrue("Opened note callback should receive a valid note id", openedId > 0L)
    }
}
