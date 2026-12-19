package com.example.friendsfight.game

import kotlin.math.abs

enum class SwipeDirection {
    NONE, LEFT, RIGHT, UP, DOWN
}

/**
 * Discrete single-gesture swipe tracker enforcing:
 * ONE COMPLETE SWIPE = ONE ADJACENT LANE MOVEMENT (or jump/slide).
 * A new movement cannot trigger until the finger is lifted and reset() is called.
 */
class SingleSwipeTracker(private val thresholdPx: Float) {
    private var startX = 0f
    private var startY = 0f
    private var consumed = false

    fun onDown(x: Float, y: Float) {
        startX = x
        startY = y
        consumed = false
    }

    fun onMove(x: Float, y: Float): SwipeDirection {
        if (consumed) return SwipeDirection.NONE
        val dir = SwipeGestureClassifier.classify(x - startX, y - startY, thresholdPx)
        if (dir != SwipeDirection.NONE) {
            consumed = true
        }
        return dir
    }

    fun onUp() {
        consumed = false
    }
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
