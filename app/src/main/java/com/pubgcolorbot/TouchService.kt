package com.pubgcolorbot

import android.os.IBinder
import android.os.SystemClock
import android.util.Log
import android.view.InputDevice
import android.view.InputEvent
import android.view.MotionEvent
import java.lang.reflect.Method

/**
 * Shizuku UserService — runs in shell uid (2000) process.
 * Injects real touch events via InputManager.injectInputEvent().
 *
 * This is NOT an Android Service. Shizuku instantiates it directly
 * via reflection in a separate process with shell privileges.
 */
class TouchService : ITouchInjector.Stub() {

    private var injectMethod: Method? = null
    private var inputManager: Any? = null
    private var ready = false

    override fun isConnected(): Boolean = ready

    init {
        try {
            Log.d("CA", "TouchService init in PID ${android.os.Process.myPid()}")

            val sm = Class.forName("android.os.ServiceManager")
            val gs = sm.getMethod("getService", String::class.java)
            val ib = gs.invoke(null, "input") as IBinder

            val stub = Class.forName("android.hardware.input.IInputManager\$Stub")
            val ai = stub.getMethod("asInterface", IBinder::class.java)
            inputManager = ai.invoke(null, ib)

            injectMethod = Class.forName("android.hardware.input.IInputManager")
                .getMethod("injectInputEvent", InputEvent::class.java, Int::class.java)

            ready = true
            Log.d("CA", "TouchService ready!")
        } catch (e: Exception) {
            Log.e("CA", "TouchService init fail: ${e.message}")
        }
    }

    private fun inject(event: InputEvent) {
        try {
            injectMethod?.invoke(inputManager, event, 2) // ASYNC
        } catch (e: Exception) {
            Log.e("CA", "inject fail: ${e.message}")
        }
    }

    override fun tap(x: Int, y: Int) {
        if (!ready) return
        val now = SystemClock.uptimeMillis()
        inject(motion(now, now, x, y, MotionEvent.ACTION_DOWN))
        inject(motion(now, now + 12, x, y, MotionEvent.ACTION_UP))
    }

    override fun swipe(x1: Int, y1: Int, x2: Int, y2: Int, durationMs: Int) {
        if (!ready) return
        val dt = SystemClock.uptimeMillis()

        // Tap if same position
        if (x1 == x2 && y1 == y2) {
            inject(motion(dt, dt, x1, y1, MotionEvent.ACTION_DOWN))
            inject(motion(dt, dt + 12, x1, y1, MotionEvent.ACTION_UP))
            return
        }

        // Down
        inject(motion(dt, dt, x1, y1, MotionEvent.ACTION_DOWN))

        // Move steps
        val steps = (durationMs / 8).coerceIn(2, 40)
        for (i in 1..steps) {
            val f = i.toFloat() / steps
            val mx = (x1 + (x2 - x1) * f).toInt()
            val my = (y1 + (y2 - y1) * f).toInt()
            val et = dt + (durationMs * f).toLong()
            inject(motion(dt, et, mx, my, MotionEvent.ACTION_MOVE))
            try { Thread.sleep(5) } catch (_: Exception) {}
        }

        // Up
        inject(motion(dt, dt + durationMs + 10, x2, y2, MotionEvent.ACTION_UP))
    }

    override fun moveTo(x: Int, y: Int) {
        if (!ready) return
        val now = SystemClock.uptimeMillis()
        inject(motion(SystemClock.uptimeMillis(), now, x, y, MotionEvent.ACTION_MOVE))
    }

    override fun lift() {
        if (!ready) return
        val now = SystemClock.uptimeMillis()
        inject(motion(SystemClock.uptimeMillis(), now, 0, 0, MotionEvent.ACTION_UP))
    }

    override fun destroy() {
        ready = false
        Log.d("CA", "TouchService destroyed")
    }

    private fun motion(dt: Long, et: Long, x: Int, y: Int, action: Int): MotionEvent {
        val props = arrayOf(MotionEvent.PointerProperties().apply {
            id = 0; toolType = MotionEvent.TOOL_TYPE_FINGER
        })
        val coords = arrayOf(MotionEvent.PointerCoords().apply {
            this.x = x.toFloat(); this.y = y.toFloat(); pressure = 1f; size = 1f
        })
        return MotionEvent.obtain(dt, et, action, 1, props, coords,
            0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0)
    }
}