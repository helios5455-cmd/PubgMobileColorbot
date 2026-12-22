package com.pubgcolorbot

import android.content.pm.PackageManager
import rikka.shizuku.Shizuku

/**
 * Minimal Shizuku wrapper — just for permission state.
 * Provider NOT in manifest (was crashing at startup).
 * UserService NOT used.
 */
object ShizukuManager {

    fun isPermissionGranted(): Boolean = try {
        Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (_: Exception) { false }

    fun isRunning(): Boolean = try { Shizuku.pingBinder() } catch (_: Exception) { false }

    fun requestPermission() {
        try { if (!Shizuku.isPreV11()) Shizuku.requestPermission(1001) } catch (_: Exception) {}
    }
}