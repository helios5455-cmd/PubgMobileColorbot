package com.pubgcolorbot

import android.content.Context
import android.content.SharedPreferences

class Settings(ctx: Context) {
    private val p: SharedPreferences = ctx.getSharedPreferences("prefs", 0)

    var enabled: Boolean
        get() = p.getBoolean("enabled", false)
        set(v) = p.edit().putBoolean("enabled", v).apply()

    var hueLo: Int
        get() = p.getInt("hue_lo", 0)
        set(v) = p.edit().putInt("hue_lo", v.coerceIn(0, 179)).apply()

    var hueHi: Int
        get() = p.getInt("hue_hi", 10)
        set(v) = p.edit().putInt("hue_hi", v.coerceIn(0, 179)).apply()

    var satLo: Int
        get() = p.getInt("sat_lo", 100)
        set(v) = p.edit().putInt("sat_lo", v.coerceIn(0, 255)).apply()

    var satHi: Int
        get() = p.getInt("sat_hi", 255)
        set(v) = p.edit().putInt("sat_hi", v.coerceIn(0, 255)).apply()

    var valLo: Int
        get() = p.getInt("val_lo", 30)
        set(v) = p.edit().putInt("val_lo", v.coerceIn(0, 255)).apply()

    var valHi: Int
        get() = p.getInt("val_hi", 255)
        set(v) = p.edit().putInt("val_hi", v.coerceIn(0, 255)).apply()

    var sensitivity: Int
        get() = p.getInt("sens", 5)
        set(v) = p.edit().putInt("sens", v.coerceIn(1, 100)).apply()

    var speed: Int
        get() = p.getInt("speed", 100)
        set(v) = p.edit().putInt("speed", v.coerceIn(16, 500)).apply()

    var smoothing: Float
        get() = p.getFloat("smooth", 0.3f)
        set(v) = p.edit().putFloat("smooth", v.coerceIn(0f, 0.95f)).apply()

    var aimOffset: Int
        get() = p.getInt("aim_off", -15)
        set(v) = p.edit().putInt("aim_off", v).apply()

    var scanSize: Int
        get() = p.getInt("scan", 300)
        set(v) = p.edit().putInt("scan", v.coerceIn(50, 800)).apply()

    var autoFire: Boolean
        get() = p.getBoolean("fire", false)
        set(v) = p.edit().putBoolean("fire", v).apply()

    var crosshairX: Int
        get() = p.getInt("cx", -1)
        set(v) = p.edit().putInt("cx", v).apply()

    var crosshairY: Int
        get() = p.getInt("cy", -1)
        set(v) = p.edit().putInt("cy", v).apply()

    // Reset to defaults
    fun reset() {
        enabled = false; hueLo = 0; hueHi = 10; satLo = 100; satHi = 255
        valLo = 30; valHi = 255; sensitivity = 5; speed = 100
        smoothing = 0.3f; aimOffset = -15; scanSize = 300; autoFire = false
        crosshairX = -1; crosshairY = -1
    }
}