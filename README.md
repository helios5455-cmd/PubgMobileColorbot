# PUBG Mobile Color Assist

> **v1.0.0** — Based on original [PoC by 3a1](https://github.com/3a1/Pubg-Mobile-Colorbot)

An **accessibility tool** for Android that uses screen color detection to assist users with motor impairments in PUBG Mobile. Works entirely on pixel detection — **does not** read game memory or modify game files.

---

## How It Works

1. Captures the screen via Android's MediaProjection API (full resolution)
2. Scans the central region for **red HSV pixels** (enemy player outlines)
3. Calculates the vector from the detected target to the **crosshair anchor point**
4. Injects a **swipe gesture on the right side** of the screen (PUBG's camera control zone)
5. The camera rotates, bringing the enemy toward the crosshair

---

## Features

| Feature | Description |
|---------|-------------|
| **Floating Overlay Button** | Draggable Start/Stop toggle on top of any app |
| **Crosshair Anchor Point** | Draggable crosshair (Dot / Cross / Crosshair style) with 5 color presets |
| **Scan Ring** | Visible red rectangle showing exactly what area is being scanned |
| **Drag-to-Crosshair** | Detected enemies are dragged toward the crosshair anchor |
| **Sensitivity** | Minimum pixel count threshold (1–50) |
| **Detection Speed** | Scan rate from 16ms (fast) to 500ms (slow) |
| **HSV Color Tuning** | Full Hue / Saturation / Value range sliders |
| **Scan Region** | Adjustable scan area size (centered on screen) |
| **Aim Offset** | Vertical adjustment (-50 to +50px) |
| **Aim Smoothing** | 0–100% interpolation for natural camera movement |
| **Auto Fire** | Optional automatic tap after target acquisition |
| **All Settings Persist** | Saved between sessions |

---

## Permissions Required

1. **Overlay Permission** — to display the floating control button and crosshair
2. **Accessibility Service** — to inject touch gestures (required by Android)
3. **Screen Capture** — to read pixel colors on screen

The app walks you through all three on first launch.

---

## Download

[⬇️ Download Latest APK (v1.0.0)](https://github.com/helios5455-cmd/PubgMobileColorbot/releases/download/v1.0.0/PUBG-Color-Assist-v1.0.apk)

---

## Building

```bash
# On Windows
gradlew assembleDebug

# The APK will be at:
# app/build/outputs/apk/debug/app-debug.apk
```

### Requirements
- Android SDK (compileSdk 36, minSdk 26)
- JDK 17
- Gradle 9.3.1+

---

## Changelog

### v1.0.0 (2026-12-22)
- Complete Kotlin port from original C++ PoC
- Permission request system (Overlay + Accessibility + Screen Capture)
- Floating overlay Start/Stop button
- Crosshair overlay with 3 styles (Dot, Cross, Crosshair circle)
- Scan ring showing the detection area
- Drag-to-crosshair camera correction logic
- Full settings UI with HSV color tuning, sensitivity, speed, region, offset, smoothing
- Auto-fire toggle
- Custom notification icons (fixed Android system resource crashes)
- Crosshair position now saves the **center** (not top-left corner)
- HSV conversion fixed (was multiplying instead of dividing — color detection now works)
- Red hue wrapping handled (red exists at 0° and 180° in HSV)
- Touch gestures injected on right side of screen (PUBG camera control area)
- Persistent settings via SharedPreferences
- Target: Android 26+ (One UI 9.0 compatible)

---

## Credits

- Original C++ PoC by [3a1](https://github.com/3a1/Pubg-Mobile-Colorbot)
- Kotlin Android port for accessibility use

## Note

This is an **accessibility assist tool** designed to help people with motor impairments. It uses only screen pixel detection and does not interact with game memory or network traffic.