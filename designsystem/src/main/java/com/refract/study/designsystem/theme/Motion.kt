package com.refract.study.designsystem.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

/**
 * Motion timings measured from the reference video (25 fps):
 * - black-square warp: 0.00s burst, 0.16s apex, 0.32s contraction, 0.72s settle
 * - lateral push: ~0.40s; black nameplate slide: ~0.24s
 * - label bar cursor + horizontal wipe: 0.24s, character reveal: 0.48s
 * - network node stagger: 0.80s, connector draw: 0.32s, ring sweep: 1.20s
 */
object RefractMotion {
    const val InstantMs = 120
    const val FastMs = 240
    const val BaseMs = 400
    const val SlowMs = 720
    const val CinematicMs = 1200
    const val WarpMs = 420
    const val WarpCoverMs = 175
    const val PushMs = 400
    const val TagRevealMs = 960
    const val WipeMs = 240
    const val TypeMs = 480
    const val NodeStaggerMs = 80

    val Emphasized: Easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
    val Snap: Easing = CubicBezierEasing(0.3f, 0f, 0.2f, 1f)
    val LabPush: Easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
    val LabSharp: Easing = CubicBezierEasing(0.7f, 0f, 0.2f, 1f)

    fun <T> base(from: T, to: T) = tween<T>(BaseMs, easing = Emphasized)
    fun <T> fast(from: T, to: T) = tween<T>(FastMs, easing = Snap)
    fun <T> slow(from: T, to: T) = tween<T>(SlowMs, easing = Emphasized)
    fun <T> cinematic(from: T, to: T) = tween<T>(CinematicMs, easing = Emphasized)

    fun <T> push(from: T, to: T) = tween<T>(PushMs, easing = LabPush)
    fun <T> wipe(from: T, to: T) = tween<T>(WipeMs, easing = LabSharp)

    fun warpScale(): FiniteAnimationSpec<Float> = keyframes {
        durationMillis = WarpMs
        0f at 0
        1.22f at (WarpMs * 160 / 720)
        0.9f at (WarpMs * 320 / 720)
        1.04f at (WarpMs * 500 / 720)
        1f at WarpMs
    }

    fun <T> softSpring() = spring<T>(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium)
    fun <T> snappySpring() = spring<T>(dampingRatio = 0.84f, stiffness = Spring.StiffnessHigh)
}

val LocalMotionEnabled = staticCompositionLocalOf { true }

object RefractDimens {
    val screenMax = 1440.dp
    val gutter = 20.dp
    val gutterWide = 36.dp
    val cardRadius = 2.dp
    val panelRadius = 4.dp
    val controlRadius = 2.dp
    val pillRadius = 2.dp
    val hairline = 1.dp
}
