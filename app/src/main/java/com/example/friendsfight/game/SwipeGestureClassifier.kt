package com.example.friendsfight.game

import kotlin.math.abs

enum class SwipeDirection {
    NONE, LEFT, RIGHT, UP, DOWN
}

/**
 * Pure JVM gesture classifier shared by Run Mode and Multiplayer Run Race.
 * Enforces minimum distance threshold and directional dominance so vertical
 * jumps/slides never cause accidental lane switches on touchscreens.
 */
object SwipeGestureClassifier {
    const val DOMINANCE_RATIO = 1.28f

    fun classify(dx: Float, dy: Float, thresholdPx: Float): SwipeDirection {
        val ax = abs(dx)
        val ay = abs(dy)
        if (ax < thresholdPx && ay < thresholdPx) return SwipeDirection.NONE
        return when {
            ax >= ay * DOMINANCE_RATIO && ax >= thresholdPx -> if (dx < 0f) SwipeDirection.LEFT else SwipeDirection.RIGHT
            ay >= ax * DOMINANCE_RATIO && ay >= thresholdPx -> if (dy < 0f) SwipeDirection.UP else SwipeDirection.DOWN
            else -> SwipeDirection.NONE
        }
    }
}
