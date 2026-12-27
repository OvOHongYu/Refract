package com.refract.study.feature.bubble

/** Pure geometry for the edge-docked floating ball, kept testable without Android views. */
object EdgeDockMath {
    data class Docked(
        val x: Int,
        val y: Int,
        val side: Int,
        val yFraction: Float,
    )

    fun dockedX(screenWidth: Int, bubbleSize: Int, visiblePeek: Int, side: Int): Int =
        if (side == 0) -(bubbleSize - visiblePeek) else screenWidth - visiblePeek

    fun clampY(y: Int, screenHeight: Int, bubbleSize: Int, topInset: Int, bottomInset: Int): Int {
        val minY = topInset.coerceAtLeast(0)
        val maxY = (screenHeight - bottomInset - bubbleSize).coerceAtLeast(minY)
        return y.coerceIn(minY, maxY)
    }

    fun yFraction(y: Int, screenHeight: Int, bubbleSize: Int, topInset: Int, bottomInset: Int): Float {
        val minY = topInset.coerceAtLeast(0)
        val maxY = (screenHeight - bottomInset - bubbleSize).coerceAtLeast(minY)
        if (maxY == minY) return 0.5f
        return ((y - minY).toFloat() / (maxY - minY).toFloat()).coerceIn(0.03f, 0.97f)
    }

    fun yForFraction(fraction: Float, screenHeight: Int, bubbleSize: Int, topInset: Int, bottomInset: Int): Int {
        val minY = topInset.coerceAtLeast(0)
        val maxY = (screenHeight - bottomInset - bubbleSize).coerceAtLeast(minY)
        return (minY + (maxY - minY) * fraction.coerceIn(0f, 1f)).toInt().coerceIn(minY, maxY)
    }

    fun dockForFraction(
        screenWidth: Int,
        screenHeight: Int,
        bubbleSize: Int,
        visiblePeek: Int,
        side: Int,
        yFraction: Float,
        topInset: Int,
        bottomInset: Int,
    ): Docked {
        val safeSide = side.coerceIn(0, 1)
        val y = yForFraction(yFraction, screenHeight, bubbleSize, topInset, bottomInset)
        return Docked(
            x = dockedX(screenWidth, bubbleSize, visiblePeek, safeSide),
            y = y,
            side = safeSide,
            yFraction = yFraction(y, screenHeight, bubbleSize, topInset, bottomInset),
        )
    }

    /** Chooses the nearest edge using the bubble centre and horizontal velocity. */
    fun chooseSide(currentX: Int, bubbleSize: Int, screenWidth: Int, velocityX: Float): Int {
        val centerX = currentX + bubbleSize / 2f
        val bias = if (kotlin.math.abs(velocityX) > 600f) velocityX.coerceIn(-800f, 800f) * 0.12f else 0f
        return if (centerX + bias < screenWidth / 2f) 0 else 1
    }

    fun dragXClamp(x: Int, screenWidth: Int, bubbleSize: Int, visiblePeek: Int): Int {
        val minX = -(bubbleSize - visiblePeek)
        val maxX = screenWidth - visiblePeek
        return x.coerceIn(minX, maxX)
    }
}
