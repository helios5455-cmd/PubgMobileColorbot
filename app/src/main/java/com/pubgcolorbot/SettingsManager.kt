package com.pubgcolorbot

import android.content.Context
import android.content.SharedPreferences

/**
 * Manages all user-adjustable settings for the color detection assist tool.
 * Designed for accessibility — defaults are gentle and safe.
 */
class SettingsManager(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("pubg_colorbot_prefs", Context.MODE_PRIVATE)

    // ── Sensitivity: minimum red pixels before triggering ──
    var sensitivity: Int
        get() = prefs.getInt(KEY_SENSITIVITY, 5)
        set(value) = prefs.edit().putInt(KEY_SENSITIVITY, value.coerceIn(1, 50)).apply()

    // ── Speed: delay (ms) between detection cycles ──
    var detectionSpeedMs: Long
        get() = prefs.getLong(KEY_SPEED, 100L)
        set(value) = prefs.edit().putLong(KEY_SPEED, value.coerceIn(16L, 1000L)).apply()

    // ── HSV range for target color ──
    var hueMin: Int
        get() = prefs.getInt(KEY_HUE_MIN, 0)
        set(value) = prefs.edit().putInt(KEY_HUE_MIN, value.coerceIn(0, 179)).apply()

    var hueMax: Int
        get() = prefs.getInt(KEY_HUE_MAX, 10)
        set(value) = prefs.edit().putInt(KEY_HUE_MAX, value.coerceIn(0, 179)).apply()

    var satMin: Int
        get() = prefs.getInt(KEY_SAT_MIN, 120)
        set(value) = prefs.edit().putInt(KEY_SAT_MIN, value.coerceIn(0, 255)).apply()

    var satMax: Int
        get() = prefs.getInt(KEY_SAT_MAX, 255)
        set(value) = prefs.edit().putInt(KEY_SAT_MAX, value.coerceIn(0, 255)).apply()

    var valMin: Int
        get() = prefs.getInt(KEY_VAL_MIN, 0)
        set(value) = prefs.edit().putInt(KEY_VAL_MIN, value.coerceIn(0, 255)).apply()

    var valMax: Int
        get() = prefs.getInt(KEY_VAL_MAX, 255)
        set(value) = prefs.edit().putInt(KEY_VAL_MAX, value.coerceIn(0, 255)).apply()

    // ── Scan region size (centered on screen) ──
    var scanWidth: Int
        get() = prefs.getInt(KEY_SCAN_WIDTH, 300)
        set(value) = prefs.edit().putInt(KEY_SCAN_WIDTH, value.coerceIn(50, 1080)).apply()

    var scanHeight: Int
        get() = prefs.getInt(KEY_SCAN_HEIGHT, 300)
        set(value) = prefs.edit().putInt(KEY_SCAN_HEIGHT, value.coerceIn(50, 2400)).apply()

    // ── Aim offset (vertical offset to target head instead of center mass) ──
    var aimOffsetY: Int
        get() = prefs.getInt(KEY_AIM_OFFSET_Y, -15)
        set(value) = prefs.edit().putInt(KEY_AIM_OFFSET_Y, value).apply()

    // ── Aim smoothing (0 = instant, higher = smoother) ──
    var aimSmoothing: Float
        get() = prefs.getFloat(KEY_AIM_SMOOTHING, 0.3f)
        set(value) = prefs.edit().putFloat(KEY_AIM_SMOOTHING, value.coerceIn(0f, 1f)).apply()

    // ── Auto-fire toggle ──
    var autoFireEnabled: Boolean
        get() = prefs.getBoolean(KEY_AUTO_FIRE, false)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_FIRE, value).apply()

    // ── Trigger mode: "touch" (always aim) or "button" (aim only when overlay button held) ──
    var triggerMode: String
        get() = prefs.getString(KEY_TRIGGER_MODE, "button") ?: "button"
        set(value) = prefs.edit().putString(KEY_TRIGGER_MODE, value).apply()

    // ── Crosshair anchor position (screen coords, saved when user drags) ──
    var crosshairX: Int
        get() = prefs.getInt(KEY_CROSSHAIR_X, -1)
        set(value) = prefs.edit().putInt(KEY_CROSSHAIR_X, value).apply()

    var crosshairY: Int
        get() = prefs.getInt(KEY_CROSSHAIR_Y, -1)
        set(value) = prefs.edit().putInt(KEY_CROSSHAIR_Y, value).apply()

    // ── Crosshair visual style ──
    var crosshairSize: Int
        get() = prefs.getInt(KEY_CROSSHAIR_SIZE, 32)
        set(value) = prefs.edit().putInt(KEY_CROSSHAIR_SIZE, value.coerceIn(12, 120)).apply()

    // 0=dot, 1=cross, 2=crosshair
    var crosshairStyle: Int
        get() = prefs.getInt(KEY_CROSSHAIR_STYLE, 2)
        set(value) = prefs.edit().putInt(KEY_CROSSHAIR_STYLE, value.coerceIn(0, 2)).apply()

    var crosshairColor: Int
        get() = prefs.getInt(KEY_CROSSHAIR_COLOR, 0xFF00E5FF.toInt())
        set(value) = prefs.edit().putInt(KEY_CROSSHAIR_COLOR, value).apply()

    // ── Drag-to-crosshair: when enabled, detected color is dragged toward crosshair instead of just aiming ──
    var dragToCrosshair: Boolean
        get() = prefs.getBoolean(KEY_DRAG_TO_CROSSHAIR, true)
        set(value) = prefs.edit().putBoolean(KEY_DRAG_TO_CROSSHAIR, value).apply()

    // ── Crosshair visibility toggle ──
    var crosshairVisible: Boolean
        get() = prefs.getBoolean(KEY_CROSSHAIR_VISIBLE, true)
        set(value) = prefs.edit().putBoolean(KEY_CROSSHAIR_VISIBLE, value).apply()

    // ── Scan ring visibility (shows the scan area as a red rectangle) ──
    var scanRingVisible: Boolean
        get() = prefs.getBoolean(KEY_SCAN_RING_VISIBLE, true)
        set(value) = prefs.edit().putBoolean(KEY_SCAN_RING_VISIBLE, value).apply()

    companion object {
        private const val KEY_SENSITIVITY = "sensitivity"
        private const val KEY_SPEED = "detection_speed"
        private const val KEY_HUE_MIN = "hue_min"
        private const val KEY_HUE_MAX = "hue_max"
        private const val KEY_SAT_MIN = "sat_min"
        private const val KEY_SAT_MAX = "sat_max"
        private const val KEY_VAL_MIN = "val_min"
        private const val KEY_VAL_MAX = "val_max"
        private const val KEY_SCAN_WIDTH = "scan_width"
        private const val KEY_SCAN_HEIGHT = "scan_height"
        private const val KEY_AIM_OFFSET_Y = "aim_offset_y"
        private const val KEY_AIM_SMOOTHING = "aim_smoothing"
        private const val KEY_AUTO_FIRE = "auto_fire"
        private const val KEY_TRIGGER_MODE = "trigger_mode"
        private const val KEY_CROSSHAIR_X = "crosshair_x"
        private const val KEY_CROSSHAIR_Y = "crosshair_y"
        private const val KEY_CROSSHAIR_SIZE = "crosshair_size"
        private const val KEY_CROSSHAIR_STYLE = "crosshair_style"
        private const val KEY_CROSSHAIR_COLOR = "crosshair_color"
        private const val KEY_DRAG_TO_CROSSHAIR = "drag_to_crosshair"
        private const val KEY_CROSSHAIR_VISIBLE = "crosshair_visible"
        private const val KEY_SCAN_RING_VISIBLE = "scan_ring_visible"
    }
}