package com.pubgcolorbot

import android.graphics.Bitmap
import android.graphics.Color

/**
 * HSV color detection — finds red PUBG player outlines in a bitmap region.
 */
class ColorDetect(private val s: Settings) {

    data class Hit(val x: Int, val y: Int, val count: Int)

    fun scan(bmp: Bitmap): Hit? {
        val w = bmp.width; val h = bmp.height
        val hLo = s.hueLo; val hHi = s.hueHi
        val sLo = s.satLo; val sHi = s.satHi
        val vLo = s.valLo; val vHi = s.valHi
        val minPx = s.sensitivity

        val pix = IntArray(w * h)
        bmp.getPixels(pix, 0, w, 0, 0, w, h)

        var tx = 0; var ty = 0; var cnt = 0
        val hsv = FloatArray(3)

        for (y in 0 until h) {
            for (x in 0 until w) {
                Color.colorToHSV(pix[y * w + x], hsv)
                val hue = (hsv[0] / 2f).toInt()
                val sat = (hsv[1] * 255f).toInt()
                val `val` = (hsv[2] * 255f).toInt()

                val hMatch = if (hLo <= hHi) hue in hLo..hHi
                             else hue in hLo..179 || hue in 0..hHi

                if (hMatch && sat in sLo..sHi && `val` in vLo..vHi) {
                    tx += x; ty += y; cnt++
                }
            }
        }
        return if (cnt >= minPx) Hit(tx / cnt, ty / cnt, cnt) else null
    }
}