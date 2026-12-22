package com.pubgcolorbot.services

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.graphics.Point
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
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.pubgcolorbot.R
import com.pubgcolorbot.detection.ColorDetector
import com.pubgcolorbot.SettingsManager
import com.pubgcolorbot.TouchHelper
import java.nio.ByteBuffer
import kotlin.math.sqrt

class CaptureService : Service() {

    private lateinit var s: SettingsManager
    private lateinit var det: ColorDetector
    private var touch: TouchHelper? = null

    private var mp: MediaProjection? = null
    private var vd: VirtualDisplay? = null
    private var ir: ImageReader? = null
    private var h: Handler? = null
    private var th: HandlerThread? = null
    private var running = false

    private var sw = 0; private var sh = 0; private var dpi = 0
    private var frames = 0; private var hits = 0; private var lastLog = 0L

    // Debug overlay
    private var dbg: View? = null
    private var dbgIv: ImageView? = null
    private var dbgTv: TextView? = null

    override fun onCreate() {
        super.onCreate()
        s = SettingsManager(this); det = ColorDetector(s)
        try { touch = TouchHelper.getInstance(); Log.d("CA", "Touch OK") } catch (_: Exception) { Log.e("CA", "No touch") }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            when (intent?.action) {
                ACTION_START -> {
                    val code = intent.getIntExtra(EXTRA_CODE, -1)
                    val data = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(EXTRA_DATA, Intent::class.java)
                    else @Suppress("DEPRECATION") intent.getParcelableExtra(EXTRA_DATA)
                    if (code != -1 && data != null) start(code, data) else Log.e("CA", "NO DATA!")
                }
                ACTION_STOP -> { stop(); stopSelf() }
                ACTION_TOGGLE -> { if (running) { stop(); stopSelf() } }
            }
        } catch (e: Exception) { Log.e("CA", "cmd: ${e.message}") }
        return START_STICKY
    }

    private fun start(code: Int, data: Intent) {
        if (running) return
        Log.d("CA", "=== START ===")
        try {
            startForeground(NOTI_ID, note("Starting..."))

            // Screen metrics
            val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val dm = DisplayMetrics()
            @Suppress("DEPRECATION") wm.defaultDisplay.getRealMetrics(dm)
            sw = dm.widthPixels; sh = dm.heightPixels; dpi = dm.densityDpi
            Log.d("CA", "Screen: ${sw}x${sh}")

            // MediaProjection
            mp = (getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager).getMediaProjection(code, data)

            // ImageReader at full res
            ir = ImageReader.newInstance(sw, sh, PixelFormat.RGBA_8888, 3)

            // Thread
            th = HandlerThread("Cap").apply { start() }
            h = Handler(th!!.looper)

            // Virtual display
            vd = mp?.createVirtualDisplay("CD", sw, sh, dpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, ir?.surface, null, h)

            // Show debug overlay
            showDebug()

            running = true
            ir?.setOnImageAvailableListener({ reader ->
                if (!running) return@setOnImageAvailableListener
                try {
                    val img = reader.acquireLatestImage() ?: return@setOnImageAvailableListener
                    frames++
                    process(img)
                } catch (e: Exception) { Log.e("CA", "cb: ${e.message}") }
            }, h)

            Log.d("CA", "=== RUNNING ===")
        } catch (e: Exception) {
            Log.e("CA", "start fail: ${e.message}")
            Log.e("CA", Log.getStackTraceString(e))
        }
    }

    private fun process(img: Image) {
        try {
            // ─── SAFE BITMAP EXTRACTION ───
            // Use the ImageReader's known dimensions, not image dimensions
            val planes = img.planes
            val buf = planes[0].buffer
            val ps = planes[0].pixelStride
            val rs = planes[0].rowStride
            val iw = sw  // Use screen width, not image width
            val ih = sh

            // Row padding accounts for alignment on some devices
            val rowPad = rs - ps * iw
            val bmpW = iw + rowPad / ps

            // Create wider bitmap, copy pixels, then crop to actual size
            val temp = Bitmap.createBitmap(bmpW, ih, Bitmap.Config.ARGB_8888)
            buf.position(0)
            temp.copyPixelsFromBuffer(buf)
            val bmp = Bitmap.createBitmap(temp, 0, 0, iw, ih)
            temp.recycle()

            // Debug preview (resize for overlay)
            if (frames % 5 == 0) {
                val prev = Bitmap.createScaledBitmap(bmp, 160, 280, true)
                updateDbg(prev, "F:$frames H:$hits")
            }

            // ─── SCAN REGION ───
            val scanW = s.scanWidth.coerceAtMost(iw)
            val scanH = s.scanHeight.coerceAtMost(ih)
            val left = (iw - scanW) / 2
            val top = (ih - scanH) / 2

            val scanBmp = Bitmap.createBitmap(bmp, left, top, scanW, scanH)
            val result = det.findTarget(scanBmp)
            scanBmp.recycle()

            val now = System.currentTimeMillis()
            if (now - lastLog > 2000) {
                lastLog = now; note("${frames}fps hits=$hits")
                Log.d("CA", "Frame $frames: ${iw}x${ih} touch=${touch != null}")
            }

            if (result != null) {
                hits++
                val tx = left + result.x
                val ty = top + result.y + s.aimOffsetY
                val cx = s.crosshairX; val cy = s.crosshairY

                if (now - lastLog > 2000) Log.d("CA", "HIT #$hits: ${result.pixelCount}px at ($tx,$ty) xhair($cx,$cy)")

                if (s.dragToCrosshair && cx > 0 && cy > 0 && touch != null) {
                    val dx = tx - cx; val dy = ty - cy
                    val dist = sqrt((dx * dx + dy * dy).toDouble())
                    if (dist > 15.0) {
                        val factor = (1f - s.aimSmoothing).coerceIn(0.1f, 0.8f)
                        // Right side = camera zone
                        val sx = (sw * 0.78).toInt(); val sy = sh / 2
                        val ex = sx + (dx * factor).toInt(); val ey = sy + (dy * factor).toInt()
                        val dur = (dist * 0.8).toLong().coerceIn(80L, 300L)
                        Log.d("CA", "SWIPE ($sx,$sy)->($ex,$ey) ${dur}ms")
                        touch?.performSwipe(sx, sy, ex, ey, dur)
                        if (s.autoFireEnabled) { Thread.sleep(40); touch?.performTap(sx, sy) }
                    }
                }
            }

            bmp.recycle()

            val speed = s.detectionSpeedMs
            if (speed > 16) Thread.sleep(speed - 16)

        } catch (e: Exception) {
            if (frames % 30 == 0) Log.e("CA", "proc: ${e.message?.take(80)}")
        } finally {
            img.close()
        }
    }

    private fun showDebug() {
        try {
            val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val pt = Point(); @Suppress("DEPRECATION") wm.defaultDisplay.getSize(pt)
            dbg = LayoutInflater.from(this).inflate(R.layout.debug_overlay, null)
            dbgIv = dbg?.findViewById(R.id.debug_preview)
            dbgTv = dbg?.findViewById(R.id.debug_text)
            val lp = WindowManager.LayoutParams(180, 320,
                if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                else WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT).apply {
                gravity = Gravity.TOP or Gravity.START; x = 10; y = pt.y - 340
            }
            wm.addView(dbg, lp)
        } catch (_: Exception) {}
    }

    private fun updateDbg(bmp: Bitmap, txt: String) {
        try { dbgIv?.post { dbgIv?.setImageBitmap(bmp); dbgTv?.text = txt } } catch (_: Exception) {}
    }

    private fun note(text: String): Notification {
        val ch = "ca_ch"
        if (Build.VERSION.SDK_INT >= 26) getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(ch, "Detect", NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) })
        val n = NotificationCompat.Builder(this, ch).setContentTitle("Color Assist")
            .setContentText(text).setOngoing(true).setSmallIcon(com.pubgcolorbot.R.drawable.ic_notification)
            .setPriority(NotificationCompat.PRIORITY_LOW).build()
        try { getSystemService(NotificationManager::class.java).notify(NOTI_ID, n) } catch (_: Exception) {}
        return n
    }

    private fun stop() {
        Log.d("CA", "STOP ${frames}fr ${hits}hit")
        running = false
        try { vd?.release() } catch (_: Exception) {}
        try { ir?.close() } catch (_: Exception) {}
        try { mp?.stop() } catch (_: Exception) {}
        try { th?.quitSafely() } catch (_: Exception) {}
        vd = null; ir = null; mp = null; h = null; th = null
        try { if (dbg != null) (getSystemService(Context.WINDOW_SERVICE) as WindowManager).removeView(dbg) } catch (_: Exception) {}
        dbg = null; dbgIv = null; dbgTv = null
        try { stopForeground(STOP_FOREGROUND_REMOVE) } catch (_: Exception) {}
        sendBroadcast(Intent(ACTION_STATUS).putExtra(EXTRA_RUNNING, false))
    }

    override fun onBind(intent: Intent?): IBinder? = null
    override fun onDestroy() { stop(); super.onDestroy() }

    companion object {
        const val ACTION_START = "com.pubgcolorbot.action.START"
        const val ACTION_STOP = "com.pubgcolorbot.action.STOP"
        const val ACTION_TOGGLE = "com.pubgcolorbot.action.TOGGLE"
        const val ACTION_STATUS = "com.pubgcolorbot.action.STATUS"
        const val EXTRA_CODE = "code"
        const val EXTRA_DATA = "data"
        const val EXTRA_RUNNING = "running"
        private const val NOTI_ID = 1001
    }
}