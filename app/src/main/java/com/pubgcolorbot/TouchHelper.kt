package com.pubgcolorbot

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.util.Log
import android.view.accessibility.AccessibilityEvent

/**
 * Accessibility Service that injects touch gestures.
 * Required by Android for touch simulation without root.
 *
 * The user must enable "PUBG Color Assist" in:
 *   Settings > Accessibility > PUBG Color Assist
 */
class TouchHelper : AccessibilityService() {

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {}

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        Log.d("ColorAssist", "TouchHelper service connected")
    }

    override fun onDestroy() {
        super.onDestroy()
        instance = null
        Log.d("ColorAssist", "TouchHelper service destroyed")
    }

    /**
     * Tap at screen coordinates
     */
    fun performTap(x: Int, y: Int) {
        val path = Path().apply { moveTo(x.toFloat(), y.toFloat()) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 1))
            .build()
        dispatchGesture(gesture, null, null)
    }

    /**
     * Swipe from one point to another.
     * durationMs: how long the swipe takes (longer = slower)
     */
    fun performSwipe(fromX: Int, fromY: Int, toX: Int, toY: Int, durationMs: Long = 50L) {
        val path = Path().apply {
            moveTo(fromX.toFloat(), fromY.toFloat())
            lineTo(toX.toFloat(), toY.toFloat())
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, durationMs))
            .build()
        dispatchGesture(gesture, null, null)
    }

    companion object {
        private var instance: TouchHelper? = null

        fun getInstance(): TouchHelper {
            return instance ?: throw IllegalStateException(
                "TouchHelper not connected. Enable in Settings > Accessibility."
            )
        }

        fun isConnected(): Boolean = instance != null
    }
}