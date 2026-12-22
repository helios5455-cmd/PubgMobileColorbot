package com.pubgcolorbot.detection

import android.graphics.Bitmap
import android.graphics.Color
import com.pubgcolorbot.SettingsManager

/**
 * HSV-based color detector — ported from the original C++ PoC.
 *
 * Android's Color.colorToHSV() returns:
 *   hsv[0] = Hue 0..360
 *   hsv[1] = Saturation 0..1
 *   hsv[2] = Value (brightness) 0..1
 *
 * The original C++ used OpenCV which returns H in 0..179 range.
 * We convert to match: h / 2 = 0..180 range (same as OpenCV).
 */
class ColorDetector(private val settings: SettingsManager) {

    fun findTarget(bitmap: Bitmap): TargetResult? {
        val width = bitmap.width
        val height = bitmap.height

        val hMin = settings.hueMin      // 0..179 (matches OpenCV range)
        val hMax = settings.hueMax      // 0..179
        val sMin = settings.satMin      // 0..255
        val sMax = settings.satMax      // 0..255
        val vMin = settings.valMin      // 0..255
        val vMax = settings.valMax      // 0..255
        val minPixels = settings.sensitivity

        var totalX = 0
        var totalY = 0
        var matchCount = 0

        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

        for (y in 0 until height) {
            for (x in 0 until width) {
                val pixel = pixels[y * width + x]

                val hsv = FloatArray(3)
                Color.colorToHSV(pixel, hsv)

                // Android returns H=0..360, S=0..1, V=0..1
                // Convert to 0..180 range (OpenCV convention) to match slider values
                val h = (hsv[0] / 2f).toInt()   // 0..360 → 0..180
                val s = (hsv[1] * 255f).toInt()  // 0..1 → 0..255
                val v = (hsv[2] * 255f).toInt()  // 0..1 → 0..255

                // Handle red hue wrapping: red is around 0..10 AND 170..180
                // If the user's range wraps around (e.g. hMin > hMax), check both ranges
                val hMatch = if (hMin <= hMax) {
                    h in hMin..hMax
                } else {
                    h in hMin..179 || h in 0..hMax
                }

                if (hMatch && s in sMin..sMax && v in vMin..vMax) {
                    totalX += x
                    totalY += y
                    matchCount++
                }
            }
        }

        if (matchCount >= minPixels) {
            return TargetResult(totalX / matchCount, totalY / matchCount, matchCount)
        }
        return null
    }

    data class TargetResult(val x: Int, val y: Int, val pixelCount: Int)
}