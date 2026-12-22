package com.pubgcolorbot.detect

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.util.DisplayMetrics
import android.util.Log
import android.view.WindowManager
import com.pubgcolorbot.ColorDetect
import com.pubgcolorbot.Settings
import com.pubgcolorbot.TouchAccess
import java.nio.ByteBuffer
import kotlin.math.sqrt

/**
 * Single foreground service that:
 * 1. Captures screen via MediaProjection
 * 2. Scans for target color (HSV red)
 * 3. Injects touch gesture via AccessibilityService
 *
 * No overlay views, no extra services — just detection + action.
 */
class DetectService : Service() {

    private lateinit var set: Settings
    private lateinit var det: ColorDetect

    private var proj: MediaProjection? = null
    private var vd: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var handler: Handler? = null
    private var thread: HandlerThread? = null

    private var running = false
    private var sw = 0
    private var sh = 0
    private var dpi = 0
    private var frames = 0
    private var hits = 0

    override fun onCreate() {
        super.onCreate()
        set = Settings(this)
        det = ColorDetect(set)
        Log.d("CA", "Service created")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            "START" -> {
                val code = intent.getIntExtra("code", -1)
                val data = if (Build.VERSION.SDK_INT >= 33)
                    intent.getParcelableExtra("data", Intent::class.java)
                else @Suppress("DEPRECATION") intent.getParcelableExtra("data")
                if (code != -1 && data != null) start(code, data)
                else Log.e("CA", "Missing projection data")
            }
            "STOP" -> { stop(); stopSelf() }
        }
        return START_STICKY
    }

    private fun start(code: Int, data: Intent) {
        if (running) return
        Log.d("CA", "=== START ===")

        try {
            startForeground(NOTI_ID, noti("Starting"))

            // Screen size
            val wm = getSystemService(WINDOW_SERVICE) as WindowManager
            val dm = DisplayMetrics()
            @Suppress("DEPRECATION") wm.defaultDisplay.getRealMetrics(dm)
            sw = dm.widthPixels; sh = dm.heightPixels; dpi = dm.densityDpi
            Log.d("CA", "Screen ${sw}x${sh}")

            // MediaProjection
            proj = (getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager)
                .getMediaProjection(code, data)

            // Image reader
            reader = ImageReader.newInstance(sw, sh, PixelFormat.RGBA_8888, 2)

            // Background thread
            thread = HandlerThread("detect").apply { start() }
            handler = Handler(thread!!.looper)

            // Virtual display
            vd = proj?.createVirtualDisplay("detect", sw, sh, dpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader?.surface, null, handler)

            running = true

            // Process frames
            reader?.setOnImageAvailableListener({ r ->
                if (!running) return@setOnImageAvailableListener
                try {
                    val img = r.acquireLatestImage() ?: return@setOnImageAvailableListener
                    frames++
                    process(img)
                } catch (e: Exception) {
                    if (frames % 30 == 0) Log.e("CA", "frame: ${e.message}")
                }
            }, handler)

            Log.d("CA", "=== RUNNING ===")
        } catch (e: Exception) {
            Log.e("CA", "start fail: ${e.message}")
        }
    }

    private fun process(img: Image) {
        var bmp: Bitmap? = null
        try {
            val planes = img.planes
            val buf = planes[0].buffer
            val ps = planes[0].pixelStride
            val rs = planes[0].rowStride
            val iw = img.width
            val ih = img.height

            // Handle row stride padding
            val rowPad = rs - ps * iw
            val bmpW = iw + rowPad / ps
            val temp = Bitmap.createBitmap(bmpW, ih, Bitmap.Config.ARGB_8888)
            buf.position(0)
            temp.copyPixelsFromBuffer(buf)
            bmp = if (bmpW != iw) Bitmap.createBitmap(temp, 0, 0, iw, ih) else temp
            if (bmp !== temp) temp.recycle()

            // Scan region (centered)
            val scan = set.scanSize.coerceAtMost(iw.coerceAtMost(ih))
            val left = (iw - scan) / 2
            val top = (ih - scan) / 2

            val scanBmp = Bitmap.createBitmap(bmp, left, top, scan, scan)
            val hit = det.scan(scanBmp)
            scanBmp.recycle()

            if (hit != null) {
                hits++
                val tx = left + hit.x
                val ty = top + hit.y + set.aimOffset
                val cx = set.crosshairX
                val cy = set.crosshairY

                if (frames % 30 == 0) Log.d("CA", "HIT #$hits at ($tx,$ty) xhair($cx,$cy)")

                // Drag toward crosshair
                if (cx > 0 && cy > 0) {
                    val dx = tx - cx
                    val dy = ty - cy
                    val dist = sqrt((dx * dx + dy * dy).toDouble())

                    if (dist > 15.0) {
                        val factor = (1f - set.smoothing).coerceIn(0.1f, 0.8f)
                        // Right side = camera zone in PUBG
                        val sx = (sw * 0.78).toInt()
                        val sy = sh / 2
                        val ex = sx + (dx * factor).toInt()
                        val ey = sy + (dy * factor).toInt()
                        val dur = (dist * 0.8).toLong().coerceIn(60L, 250L)

                        TouchAccess.get()?.swipe(sx, sy, ex, ey, dur)

                        if (set.autoFire) {
                            Thread.sleep(40)
                            TouchAccess.get()?.tap(sx, sy)
                        }
                    }
                }
            }

            // Update notification periodically
            if (frames % 30 == 0) noti("${frames}fps • ${hits} hits")

            // Throttle
            val spd = set.speed.toLong()
            if (spd > 16) Thread.sleep(spd - 16)

        } catch (e: Exception) {
            if (frames % 30 == 0) Log.e("CA", "proc: ${e.message?.take(80)}")
        } finally {
            bmp?.recycle()
            img.close()
        }
    }

    private fun noti(text: String): Notification {
        val ch = "ca_ch"
        if (Build.VERSION.SDK_INT >= 26) {
            val c = NotificationChannel(ch, "Detection", NotificationManager.IMPORTANCE_LOW)
            c.setShowBadge(false)
            getSystemService(NotificationManager::class.java).createNotificationChannel(c)
        }
        val n = Notification.Builder(this, ch)
            .setContentTitle("Color Assist")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setOngoing(true)
            .build()
        try { getSystemService(NotificationManager::class.java).notify(NOTI_ID, n) } catch (_: Exception) {}
        return n
    }

    private fun stop() {
        Log.d("CA", "STOP: ${frames}fr ${hits}hit")
        running = false
        try { vd?.release() } catch (_: Exception) {}
        try { reader?.close() } catch (_: Exception) {}
        try { proj?.stop() } catch (_: Exception) {}
        try { thread?.quitSafely() } catch (_: Exception) {}
        vd = null; reader = null; proj = null; handler = null; thread = null
        try { stopForeground(STOP_FOREGROUND_REMOVE) } catch (_: Exception) {}
    }

    override fun onBind(intent: Intent?): IBinder? = null
    override fun onDestroy() { stop(); super.onDestroy() }

    companion object {
        private const val NOTI_ID = 1001
    }
}