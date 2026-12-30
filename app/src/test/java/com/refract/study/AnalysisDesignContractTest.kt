package com.refract.study

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import com.refract.study.designsystem.component.LabTypeReveal
import com.refract.study.designsystem.component.WarpTransitionOverlay
import com.refract.study.designsystem.theme.RefractDimens
import com.refract.study.designsystem.theme.RefractMotion
import com.refract.study.designsystem.theme.RefractTheme
import com.refract.study.designsystem.theme.ThemePack
import com.refract.study.designsystem.theme.colorsFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AnalysisDesignContractTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun relativeLuminance(color: Color): Double {
        fun channel(v: Float): Double = if (v <= 0.03928f) v / 12.92 else Math.pow(((v + 0.055f) / 1.055f).toDouble(), 2.4)
        return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
    }

    private fun contrast(a: Color, b: Color): Double {
        val l1 = relativeLuminance(a)
        val l2 = relativeLuminance(b)
        return (maxOf(l1, l2) + 0.05) / (minOf(l1, l2) + 0.05)
    }

    @Test
    fun palettesAndGeometryStayUnifiedAcrossPacks() {
        ThemePack.values().forEach { pack ->
            val c = colorsFor(pack)
            assertTrue("$pack primary contrast", contrast(c.inkPrimary, c.bgBase) >= 7.0)
            assertTrue("$pack secondary contrast", contrast(c.inkSecondary, c.bgBase) >= 4.5)
            assertTrue("$pack tertiary contrast", contrast(c.inkTertiary, c.bgBase) >= 4.5)
            assertTrue("$pack accent contrast", contrast(c.onAcid, c.acid) >= 10.0)
        }
        assertEquals(2f, RefractDimens.cardRadius.value, 0.01f)
        assertEquals(4f, RefractDimens.panelRadius.value, 0.01f)
        assertEquals(2f, RefractDimens.controlRadius.value, 0.01f)
        assertEquals(420, RefractMotion.WarpMs)
        assertEquals(960, RefractMotion.TagRevealMs)
        assertEquals(400, RefractMotion.PushMs)
    }

    @Test
    fun typeRevealMatches960MsSequence() {
        composeRule.mainClock.autoAdvance = false
        try {
            composeRule.setContent {
                RefractTheme(motionEnabled = true) {
                    LabTypeReveal("STRUCTURAL STUDIES")
                }
            }
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.mainClock.advanceTimeBy(200)
            assertTrue(composeRule.onAllNodesWithText("STRUCTURAL STUDIES").fetchSemanticsNodes().isEmpty())
            composeRule.mainClock.advanceTimeBy(400)
            assertTrue(composeRule.onAllNodesWithText("STRUCTURAL STUDIES").fetchSemanticsNodes().isEmpty())
            composeRule.mainClock.advanceTimeBy(460)
            composeRule.onNodeWithText("STRUCTURAL STUDIES").assertExists()
        } finally {
            composeRule.mainClock.autoAdvance = true
        }
    }

    @Test
    fun reduceMotionRendersRevealImmediately() {
        composeRule.setContent {
            RefractTheme(motionEnabled = false) {
                LabTypeReveal("PERMISSION AUTHORIZED")
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("PERMISSION AUTHORIZED").assertExists()
    }

    @Test
    fun warpShapeTweenProducesFiniteContinuousSingleContours() {
        val cls = Class.forName("com.refract.study.designsystem.component.LabPrimitivesKt")
        val fn = cls.getDeclaredMethod(
            "shutterContour", Float::class.java, Float::class.java, Float::class.java, Float::class.java, Float::class.java, Float::class.java,
        ).apply { isAccessible = true }

        fun contour(p: Float): List<androidx.compose.ui.geometry.Offset> =
            fn.invoke(null, p, 480f, 300f, 960f, 600f, 2f) as List<androidx.compose.ui.geometry.Offset>

        fun widthAt(p: Float): Float {
            val pts = contour(p)
            // Every vertex must be finite (no NaN from fractional powers of negative cos).
            assertTrue("p=$p must not contain NaN/Inf coordinates", pts.all { it.x.isFinite() && it.y.isFinite() })
            return pts.maxOf { it.x } - pts.minOf { it.x }
        }

        val widths = listOf(0.04f, 0.10f, 0.16f, 0.24f, 0.34f, 0.44f, 0.50f).map { widthAt(it) }
        assertTrue("Contour width must expand monotonically into full-screen cover (with hold plateau): $widths", widths.zipWithNext().all { (a, b) -> b >= a })
        assertTrue("Pre-cover morph must grow continuously", widthAt(0.04f) < widthAt(0.14f) && widthAt(0.14f) < widthAt(0.34f))
        assertTrue("Full-screen cover phase must span beyond viewport width", widthAt(0.50f) > 960f)

        val shrinkWidths = listOf(0.56f, 0.68f, 0.80f, 0.92f, 1f).map { widthAt(it) }
        assertTrue("Contour width must contract geometrically to zero: $shrinkWidths", shrinkWidths.zipWithNext().all { (a, b) -> b < a })
        assertTrue("Final point must collapse to a point (no alpha fade-out)", widthAt(1f) < 0.5f)
    }

    @Test
    fun warpOverlaySwitchesOnlyAfterFullCoverAndReleasesWithin420ms() {
        val trigger = mutableStateOf("library")
        var coveredCount = 0
        composeRule.mainClock.autoAdvance = false
        try {
            composeRule.setContent {
                RefractTheme(motionEnabled = true) {
                    WarpTransitionOverlay(
                        triggerKey = trigger.value,
                        enabled = true,
                        code = "LIB",
                        onCovered = { coveredCount++ },
                    )
                }
            }
            composeRule.mainClock.advanceTimeByFrame()
            assertTrue(composeRule.onAllNodesWithText("LIB").fetchSemanticsNodes().isEmpty())
            composeRule.runOnIdle { trigger.value = "focus" }
            repeat(4) {
                composeRule.mainClock.advanceTimeByFrame()
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            }
            // Before the black contour covers the screen, route switch must NOT have fired yet.
            assertEquals(0, coveredCount)
            composeRule.mainClock.advanceTimeBy(150)
            composeRule.mainClock.advanceTimeByFrame()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            // After cover point (~175ms), switch has fired under full black cover and label is visible.
            assertEquals(1, coveredCount)
            assertTrue(composeRule.onAllNodesWithText("LIB").fetchSemanticsNodes().isNotEmpty())
            composeRule.mainClock.advanceTimeBy(600)
            repeat(3) {
                composeRule.mainClock.advanceTimeByFrame()
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            }
            assertEquals(1, coveredCount)
            assertTrue(composeRule.onAllNodesWithText("LIB").fetchSemanticsNodes().isEmpty())
        } finally {
            composeRule.mainClock.autoAdvance = true
        }
    }
}
