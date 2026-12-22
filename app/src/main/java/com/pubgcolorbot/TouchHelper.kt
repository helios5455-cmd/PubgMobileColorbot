package com.pubgcolorbot

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import java.util.concurrent.atomic.AtomicInteger

/**
 * Singleton helper that bridges gesture injection from our services
 * into the AccessibilityService.
 *
 * The user must enable "PUBG Color Assist" in Accessibility settings.
 * This is required for Android touch simulation without root.
 */
class TouchHelper : AccessibilityService() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val gestureIdCounter = AtomicInteger(0)

    // Track the last touch position for smoothing
    private var lastX: Int? = null
    private var lastY: Int? = null

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Not needed — we only use this service for gesture injection
    }

    override fun onInterrupt() {
        // Service interrupted
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onDestroy() {
        super.onDestroy()
        instance = null
    }

    /**
     * Perform a tap gesture at the specified screen coordinates.
     */
    fun performTap(x: Int, y: Int) {
        val path = Path().apply {
            moveTo(x.toFloat(), y.toFloat())
        }

        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 1))
            .build()

        lastX = x
        lastY = y

        dispatchGesture(gesture, null, null)
    }

    /**
     * Perform a swipe gesture (for aiming / dragging)
     */
    fun performSwipe(fromX: Int, fromY: Int, toX: Int, toY: Int, durationMs: Long = 50L) {
        val path = Path().apply {
            moveTo(fromX.toFloat(), fromY.toFloat())
            lineTo(toX.toFloat(), toY.toFloat())
        }

        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, durationMs))
            .build()

        lastX = toX
        lastY = toY

        dispatchGesture(gesture, null, null)
    }

    fun getCurrentX(): Int? = lastX
    fun getCurrentY(): Int? = lastY

    fun resetPosition() {
        lastX = null
        lastY = null
    }

    companion object {
        private var instance: TouchHelper? = null

        /**
         * Get the singleton instance. Must be called after the service connects.
         */
        fun getInstance(): TouchHelper {
            return instance ?: throw IllegalStateException(
                "TouchHelper AccessibilityService not connected. " +
                        "Please enable the service in Settings > Accessibility."
            )
        }
    }
}