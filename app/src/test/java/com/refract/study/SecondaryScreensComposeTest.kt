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
import com.refract.study.feature.organize.OrganizeScreen
import com.refract.study.feature.search.SearchScreen
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Compose smoke tests for the organize and search screens. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1280dp-h800dp-land-xhdpi")
class SecondaryScreensComposeTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun prepare() {
        val app = ApplicationProvider.getApplicationContext<RefractApp>()
        runBlocking { app.container.settings.setReduceMotion(true) }
    }

    @Test
    fun organizeScreenGuidesToSetupWhenDeepSeekIsMissing() {
        composeRule.setContent {
            RefractTheme(motionEnabled = false) {
                Box(Modifier.fillMaxSize()) {
                    OrganizeScreen(
                        noteIds = listOf(1L),
                        previewOnly = true,
                        onBack = {},
                        onDone = {},
                        onOpenAiSettings = {},
                        onOpenHistory = {},
                    )
                }
            }
        }
        composeRule.waitUntil(6_000) {
            composeRule.onAllNodesWithText("先接通 DeepSeek").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("去配置 AI").assertExists()
    }

    @Test
    fun searchScreenShowsFilterFieldsAndDiscovery() {
        composeRule.setContent {
            RefractTheme(motionEnabled = false) {
                Box(Modifier.fillMaxSize()) {
                    SearchScreen(onBack = {}, onOpenNote = {})
                }
            }
        }
        composeRule.waitForIdle()
        listOf("全部", "名称", "内容", "标签", "时间").forEach { label ->
            assertTrue(
                "Search screen should expose filter \"$label\"",
                composeRule.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty(),
            )
        }
        assertTrue(composeRule.onAllNodesWithText("可以这样搜").fetchSemanticsNodes().isNotEmpty())
    }
}
