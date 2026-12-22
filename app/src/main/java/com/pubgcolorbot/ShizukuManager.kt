package com.pubgcolorbot

import android.content.ComponentName
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import android.util.Log
import rikka.shizuku.Shizuku

/**
 * Shizuku integration with proper UserService for touch injection.
 */
object ShizukuManager {

    private val TAG = "ShizukuMgr"
    private var touchService: ITouchInjector? = null

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            if (binder != null && binder.pingBinder()) {
                touchService = ITouchInjector.Stub.asInterface(binder)
                Log.d(TAG, "TouchService connected")
            }
        }
        override fun onServiceDisconnected(name: ComponentName?) {
            touchService = null
            Log.d(TAG, "TouchService disconnected")
        }
    }

    private val userServiceArgs by lazy {
        Shizuku.UserServiceArgs(
            ComponentName("com.pubgcolorbot", TouchService::class.java.name)
        )
            .daemon(false)
            .processNameSuffix("touch")
            .debuggable(false)
            .version(1)
    }

    fun isPermissionGranted(): Boolean = try {
        Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (_: Exception) { false }

    fun isRunning(): Boolean = try { Shizuku.pingBinder() } catch (_: Exception) { false }

    fun requestPermission() {
        try { if (!Shizuku.isPreV11()) Shizuku.requestPermission(1001) } catch (_: Exception) {}
    }

    fun bindService() {
        try {
            if (!isRunning() || !isPermissionGranted()) return
            Shizuku.bindUserService(userServiceArgs, connection)
        } catch (e: Exception) { Log.e(TAG, "bind: ${e.message}") }
    }

    fun unbindService() {
        touchService = null
        try { Shizuku.unbindUserService(userServiceArgs, connection, true) } catch (_: Exception) {}
    }

    fun isTouchReady(): Boolean = touchService != null

    fun tap(x: Int, y: Int) = try { touchService?.tap(x, y) } catch (_: Exception) {}
    fun swipe(x1: Int, y1: Int, x2: Int, y2: Int, d: Int) = try { touchService?.swipe(x1, y1, x2, y2, d) } catch (_: Exception) {}
}