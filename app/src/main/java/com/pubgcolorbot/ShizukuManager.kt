package com.pubgcolorbot

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import android.util.Log
import rikka.shizuku.Shizuku

/**
 * Manages Shizuku permission and UserService lifecycle.
 * Must be initialized with init(ctx) before use.
 */
object ShizukuManager {

    private var appCtx: Context? = null
    private var service: ITouchInjector? = null
    private val TAG = "ShizukuMgr"

    fun init(ctx: Context) { appCtx = ctx.applicationContext }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            if (binder != null && binder.pingBinder()) {
                service = ITouchInjector.Stub.asInterface(binder)
                Log.d(TAG, "TouchService connected")
            } else {
                service = null
                Log.e(TAG, "TouchService binder invalid")
            }
        }
        override fun onServiceDisconnected(name: ComponentName?) {
            service = null
            Log.d(TAG, "TouchService disconnected")
        }
    }

    private val args by lazy {
        val ctx = appCtx ?: throw IllegalStateException("ShizukuManager not initialized")
        Shizuku.UserServiceArgs(
            ComponentName(ctx, TouchService::class.java)
        )
            .daemon(false)
            .processNameSuffix("touch")
            .debuggable(false)
            .version(1)
    }

    fun isAvailable(): Boolean = service != null && try { service?.isConnected == true } catch (_: Exception) { false }

    fun isPermissionGranted(): Boolean = try {
        Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (_: Exception) { false }

    fun isRunning(): Boolean = try { Shizuku.pingBinder() } catch (_: Exception) { false }

    fun requestPermission() {
        try { if (!Shizuku.isPreV11()) Shizuku.requestPermission(1001) } catch (_: Exception) {}
    }

    fun bind() {
        if (isAvailable()) return
        try {
            if (!isRunning() || !isPermissionGranted()) return
            Shizuku.bindUserService(args, connection)
        } catch (e: Exception) { Log.e(TAG, "bind: ${e.message}") }
    }

    fun unbind() {
        service = null
        try { if (isRunning()) Shizuku.unbindUserService(args, connection, true) } catch (_: Exception) {}
    }

    fun tap(x: Int, y: Int) = try { service?.tap(x, y) } catch (_: Exception) {}
    fun swipe(x1: Int, y1: Int, x2: Int, y2: Int, d: Int) = try { service?.swipe(x1, y1, x2, y2, d) } catch (_: Exception) {}
    fun moveTo(x: Int, y: Int) = try { service?.moveTo(x, y) } catch (_: Exception) {}
    fun lift() = try { service?.lift() } catch (_: Exception) {}
}