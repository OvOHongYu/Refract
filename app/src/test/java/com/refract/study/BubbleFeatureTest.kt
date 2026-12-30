package com.refract.study

import android.app.Activity
import android.content.ClipData
import android.content.ClipDescription
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.RectF
import android.net.Uri
import android.os.Looper
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.refract.study.core.RefractApp
import com.refract.study.core.model.BlockFactory
import com.refract.study.designsystem.component.MultiImagePickerContract
import com.refract.study.designsystem.theme.RefractTheme
import com.refract.study.feature.bubble.CropOverlayView
import com.refract.study.feature.bubble.QuickCaptureScreen
import com.refract.study.feature.bubble.QuickCaptureViewModel
import com.refract.study.ui.RefractRoot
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
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-port-xxhdpi")
class BubbleFeatureTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()
    private val app get() = ApplicationProvider.getApplicationContext() as RefractApp

    @Before
    fun setup() {
        runBlocking { app.container.settings.setReduceMotion(true) }
    }

    @Test
    fun multiImageContractEnablesMultiSelectAndParsesClipData() {
        val contract = MultiImagePickerContract()
        val intent = contract.createIntent(app.container.appContext, Unit)
        assertTrue(intent.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE, false))
        assertEquals("image/*", intent.type)

        val u1 = Uri.parse("content://media/external/images/1")
        val u2 = Uri.parse("content://media/external/images/2")
        val u3 = Uri.parse("content://media/external/images/3")
        val resultIntent = Intent().apply {
            clipData = ClipData(ClipDescription("imgs", arrayOf("image/*")), ClipData.Item(u1)).apply {
                addItem(ClipData.Item(u2))
                addItem(ClipData.Item(u3))
            }
        }
        assertEquals(listOf(u1, u2, u3), contract.parseResult(Activity.RESULT_OK, resultIntent))
        assertEquals(emptyList<Uri>(), contract.parseResult(Activity.RESULT_CANCELED, resultIntent))
        assertEquals(listOf(u2), contract.parseResult(Activity.RESULT_OK, Intent().setData(u2)))
    }

    @Test
    fun cropOverlayDragSelectsRectAndConfirmsCropBounds() {
        val source = Bitmap.createBitmap(600, 900, Bitmap.Config.ARGB_8888)
        var confirmed: RectF? = null
        var cancelled = false
        val view = CropOverlayView(
            composeRule.activity,
            source,
            onConfirm = { confirmed = RectF(it) },
            onCancel = { cancelled = true },
        )
        composeRule.runOnUiThread {
            view.measure(
                android.view.View.MeasureSpec.makeMeasureSpec(600, android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(900, android.view.View.MeasureSpec.EXACTLY),
            )
            view.layout(0, 0, 600, 900)

            fun touch(action: Int, x: Float, y: Float) {
                view.onTouchEvent(MotionEvent.obtain(1000, 1010, action, x, y, 0))
            }
            touch(MotionEvent.ACTION_DOWN, 120f, 340f)
            touch(MotionEvent.ACTION_MOVE, 420f, 640f)
            touch(MotionEvent.ACTION_UP, 420f, 640f)

            val f = view.javaClass.getDeclaredField("confirmRect").apply { isAccessible = true }
            val btn = f.get(view) as RectF
            assertTrue("Action buttons must stay inside view width", btn.right <= view.width)
            touch(MotionEvent.ACTION_DOWN, btn.centerX(), btn.centerY())
            touch(MotionEvent.ACTION_UP, btn.centerX(), btn.centerY())

            val c = requireNotNull(confirmed)
            assertEquals(120f, c.left, 0.5f)
            assertEquals(340f, c.top, 0.5f)
            assertEquals(420f, c.right, 0.5f)
            assertEquals(640f, c.bottom, 0.5f)
            assertTrue(!cancelled)
            // Back key cancels the crop overlay.
            view.onKeyDown(KeyEvent.KEYCODE_BACK, KeyEvent(0, 0, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK, 0))
            assertTrue(cancelled)
        }
        source.recycle()
    }

    @Test
    fun quickCaptureScreenSearchAndScreenshotCallbacksWork() {
        val noteId = runBlocking {
            app.container.noteRepository.createNote(
                initialBlocks = listOf(BlockFactory.text(text = "荧光光谱折射率校准方法正文")),
                manualTitle = "棱镜校准速查手册",
            )
        }
        val vm = QuickCaptureViewModel(app.container)
        var screenshotRequested = false
        var openedNoteId: Long? = null

        composeRule.setContent {
            RefractTheme(motionEnabled = false) {
                Box(Modifier.fillMaxSize()) {
                    QuickCaptureScreen(
                        viewModel = vm,
                        onFinish = {},
                        onStartCropScreenshot = { screenshotRequested = true },
                        onOpenNote = { openedNoteId = it },
                    )
                }
            }
        }
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithText("框选截图").fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("图片(多选)").fetchSemanticsNodes().isNotEmpty())
        composeRule.onNodeWithText("框选截图").performClick()
        assertTrue(screenshotRequested)

        // Type into the search BasicTextField (first SetText field in layout above main note input).
        composeRule.onAllNodes(androidx.compose.ui.test.hasSetTextAction(), useUnmergedTree = true)[0]
            .performTextInput("棱镜校准")
        composeRule.waitForIdle()

        // Await debounced search flow on Room + main threads.
        val deadline = System.currentTimeMillis() + 6_000
        while (System.currentTimeMillis() < deadline &&
            composeRule.onAllNodesWithText("棱镜校准速查手册").fetchSemanticsNodes().isEmpty()
        ) {
            shadowOf(Looper.getMainLooper()).idleFor(100, TimeUnit.MILLISECONDS)
            composeRule.waitForIdle()
            Thread.sleep(40)
        }
        composeRule.onNodeWithText("棱镜校准速查手册").performClick()
        assertEquals(noteId, openedNoteId)
    }

    @Test
    fun refractRootOpensRequestedNoteIdDirectlyWithoutBootOverlay() {
        val noteId = runBlocking {
            app.container.noteRepository.createNote(
                initialBlocks = listOf(BlockFactory.text(text = "直接跳转正文段落")),
                manualTitle = "外部直达目标笔记XYZ",
            )
        }
        composeRule.setContent {
            RefractTheme(motionEnabled = false) {
                RefractRoot(app.container, pendingOpenNoteId = noteId, onConsumeOpenNote = {})
            }
        }
        val deadline = System.currentTimeMillis() + 8_000
        while (System.currentTimeMillis() < deadline &&
            composeRule.onAllNodesWithText("外部直达目标笔记XYZ", substring = true).fetchSemanticsNodes().isEmpty()
        ) {
            shadowOf(Looper.getMainLooper()).idleFor(100, TimeUnit.MILLISECONDS)
            composeRule.waitForIdle()
            Thread.sleep(30)
        }
        assertTrue(composeRule.onAllNodesWithText("外部直达目标笔记XYZ", substring = true).fetchSemanticsNodes().isNotEmpty())
    }
}
