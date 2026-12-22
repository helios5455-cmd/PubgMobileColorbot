package com.pubgcolorbot

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.util.Log
import android.view.accessibility.AccessibilityEvent

/**
 * Simple AccessibilityService for touch injection.
 * Must be enabled in Settings > Accessibility.
 */
class TouchAccess : AccessibilityService() {

    override fun onAccessibilityEvent(e: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        Log.d("CA", "TouchAccess connected")
    }

    override fun onDestroy() {
        super.onDestroy()
        instance = null
        Log.d("CA", "TouchAccess destroyed")
    }

    fun tap(x: Int, y: Int) {
        val p = Path().apply { moveTo(x.toFloat(), y.toFloat()) }
        val g = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(p, 0L, 1L))
            .build()
        dispatchGesture(g, null, null)
    }

    fun swipe(x1: Int, y1: Int, x2: Int, y2: Int, durMs: Long = 80L) {
        val p = Path().apply {
            moveTo(x1.toFloat(), y1.toFloat())
            lineTo(x2.toFloat(), y2.toFloat())
        }
        val g = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(p, 0L, durMs))
            .build()
        dispatchGesture(g, null, null)
    }

    companion object {
        private var instance: TouchAccess? = null
        fun get(): TouchAccess? = instance
        fun ok(): Boolean = instance != null
    }
}