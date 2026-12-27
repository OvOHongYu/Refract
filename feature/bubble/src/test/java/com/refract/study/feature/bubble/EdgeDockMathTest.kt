package com.refract.study.feature.bubble

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EdgeDockMathTest {
    @Test
    fun dockedXLeavesOnlyVisiblePeekOnBothSides() {
        assertEquals(-(60 - 26), EdgeDockMath.dockedX(1200, 60, 26, 0))
        assertEquals(1200 - 26, EdgeDockMath.dockedX(1200, 60, 26, 1))
    }

    @Test
    fun dockForFractionClampsInsideSafeInsets() {
        val low = EdgeDockMath.dockForFraction(1200, 800, 60, 26, 1, -5f, topInset = 30, bottomInset = 40)
        assertEquals(1, low.side)
        assertEquals(30, low.y)
        assertEquals(1200 - 26, low.x)

        val high = EdgeDockMath.dockForFraction(1200, 800, 60, 26, 0, 9f, topInset = 30, bottomInset = 40)
        assertEquals(700, high.y) // 800 - 40 - 60
        assertEquals(0, high.side)
        assertTrue(high.yFraction in 0.9f..1f)
    }

    @Test
    fun yFractionRoundTripIsStable() {
        val y = EdgeDockMath.yForFraction(0.42f, 1600, 120, 48, 72)
        val fraction = EdgeDockMath.yFraction(y, 1600, 120, 48, 72)
        assertEquals(0.42f, fraction, 0.01f)
    }

    @Test
    fun chooseSideUsesCenterAndFlingBias() {
        // Bubble center at 500 (< 600) -> left
        assertEquals(0, EdgeDockMath.chooseSide(470, 60, 1200, 0f))
        // Bubble center at 700 (> 600) -> right
        assertEquals(1, EdgeDockMath.chooseSide(670, 60, 1200, 0f))
        // Center slightly left of middle but strongly flung to the right -> right
        assertEquals(1, EdgeDockMath.chooseSide(560, 60, 1200, 800f))
        // Center slightly right of middle but strongly flung to the left -> left
        assertEquals(0, EdgeDockMath.chooseSide(580, 60, 1200, -800f))
    }

    @Test
    fun dragXIsClampedBetweenDockedEdges() {
        assertEquals(-(60 - 26), EdgeDockMath.dragXClamp(-500, 1200, 60, 26))
        assertEquals(1200 - 26, EdgeDockMath.dragXClamp(5000, 1200, 60, 26))
        assertEquals(400, EdgeDockMath.dragXClamp(400, 1200, 60, 26))
    }
}
