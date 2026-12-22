package com.pubgcolorbot.services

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
import androidx.core.app.NotificationCompat
import com.pubgcolorbot.detection.ColorDetector
import com.pubgcolorbot.SettingsManager
import com.pubgcolorbot.TouchHelper
import java.nio.ByteBuffer
import kotlin.math.sqrt

class CaptureService : Service() {

    private lateinit var settings: SettingsManager
    private lateinit var colorDetector: ColorDetector
    private var touchHelper: TouchHelper? = null

    private var mp: MediaProjection? = null
    private var vd: VirtualDisplay? = null
    private var ir: ImageReader? = null
    private var capHandler: Handler? = null
    private var capThread: HandlerThread? = null

    private var running = false
    private var sw = 0
    private var sh = 0
    private var dpi = 0
    private var frames = 0
    private var hits = 0
    private var lastLog = 0L

    override fun onCreate() {
        super.onCreate()
        try {
            settings = SettingsManager(this)
            colorDetector = ColorDetector(settings)
        } catch (e: Exception) {
            Log.e("CA", "onCreate fail: ${e.message}")
        }
        try { touchHelper = TouchHelper.getInstance(); Log.d("CA", "TouchHelper OK") } catch (e: Exception) { Log.e("CA", "TouchHelper: ${e.message}") }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            when (intent?.action) {
                ACTION_START -> {
                    val code = intent.getIntExtra(EXTRA_CODE, -1)
                    val data = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(EXTRA_DATA, Intent::class.java)
                    else @Suppress("DEPRECATION") intent.getParcelableExtra(EXTRA_DATA)
                    Log.d("CA", "START code=$code hasData=${data != null}")
                    if (code != -1 && data != null) go(code, data) else Log.e("CA", "NO DATA!")
                }
                ACTION_STOP -> { Log.d("CA", "STOP"); stop(); stopSelf() }
            ACTION_TOGGLE -> { if (running) { Log.d("CA", "TOGGLE->STOP"); stop(); stopSelf() } }
            }
        } catch (e: Exception) { Log.e("CA", "startCommand: ${e.message}") }
        return START_STICKY
    }

    private fun go(code: Int, data: Intent) {
        if (running) return
        Log.d("CA", "=== GO ===")

        try {
            startForeground(NOTI_ID, note("Starting..."))

            val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val dm = DisplayMetrics()
            @Suppress("DEPRECATION") wm.defaultDisplay.getRealMetrics(dm)
            sw = dm.widthPixels; sh = dm.heightPixels; dpi = dm.densityDpi
            Log.d("CA", "Screen: ${sw}x${sh}")

            mp = (getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager).getMediaProjection(code, data)
            Log.d("CA", "MP: ${mp != null}")

            ir = ImageReader.newInstance(sw, sh, PixelFormat.RGBA_8888, 2)
            Log.d("CA", "IR created")

            capThread = HandlerThread("Cap").apply { start() }
            capHandler = Handler(capThread!!.looper)

            vd = mp?.createVirtualDisplay("CD", sw, sh, dpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, ir?.surface, null, capHandler)
            Log.d("CA", "VD: ${vd != null}")

            running = true

            ir?.setOnImageAvailableListener({ reader ->
                if (!running) return@setOnImageAvailableListener
                try {
                    val img = reader.acquireLatestImage()
                    if (img != null) { frames++; onFrame(img) }
                    else if (frames == 0) Log.w("CA", "No img yet")
                } catch (e: Exception) { Log.e("CA", "cb: ${e.message}") }
            }, capHandler)

            Log.d("CA", "Running!")
        } catch (e: Exception) {
            Log.e("CA", "go() crash: ${e.message}")
            Log.e("CA", Log.getStackTraceString(e))
        }
    }

    private fun onFrame(img: Image) {
        var bmp: Bitmap? = null
        try {
            val planes = img.planes
            val buf = planes[0].buffer
            val ps = planes[0].pixelStride
            val rs = planes[0].rowStride
            val iw = img.width
            val ih = img.height

            // SAFE bitmap creation
            bmp = Bitmap.createBitmap(iw, ih, Bitmap.Config.ARGB_8888)
            buf.position(0)
            bmp.copyPixelsFromBuffer(buf)

            // Log periodically
            val now = System.currentTimeMillis()
            if (now - lastLog > 2000) {
                lastLog = now
                updateNote("${frames}fps hits=$hits")
                Log.d("CA", "Frame $frames: ${iw}x${ih} touchHelper=${touchHelper != null}")
            }

            // Scan region (centered)
            val scanW = settings.scanWidth.coerceAtMost(iw)
            val scanH = settings.scanHeight.coerceAtMost(ih)
            val left = (iw - scanW) / 2
            val top = (ih - scanH) / 2

            val scanBmp = Bitmap.createBitmap(bmp, left, top, scanW, scanH)
            val result = colorDetector.findTarget(scanBmp)
            scanBmp.recycle()

            if (result != null) {
                hits++
                val tx = left + result.x
                val ty = top + result.y + settings.aimOffsetY

                if (now - lastLog > 2000) {
                    Log.d("CA", "HIT #$hits: ${result.pixelCount}px at ($tx,$ty)")
                }

                // DRAG
                if (settings.dragToCrosshair && settings.crosshairX > 0 && settings.crosshairY > 0) {
                    val dx = tx - settings.crosshairX
                    val dy = ty - settings.crosshairY
                    val dist = sqrt((dx * dx + dy * dy).toDouble())

                    if (dist > 15.0) {
                        val factor = (1f - settings.aimSmoothing).coerceIn(0.15f, 0.9f)
                        val sx = (sw * 0.78).toInt()
                        val sy = sh / 2
                        val ex = sx + (dx * factor).toInt()
                        val ey = sy + (dy * factor).toInt()
                        val dur = (dist * 0.6).toLong().coerceIn(60L, 250L)

                        Log.d("CA", "SWIPE: ($sx,$sy)->($ex,$ey) d=${dur}ms")

                        try {
                            touchHelper?.performSwipe(sx, sy, ex, ey, dur)
                            if (settings.autoFireEnabled) {
                                Thread.sleep(30)
                                touchHelper?.performTap(sx, sy)
                            }
                        } catch (e: Exception) {
                            Log.e("CA", "Gesture fail: ${e.message}")
                        }
                    }
                }
            }

            // Throttle
            val speed = settings.detectionSpeedMs
            if (speed > 16) Thread.sleep(speed - 16)

        } catch (e: Exception) {
            Log.e("CA", "Frame err: ${e.message}")
        } finally {
            bmp?.recycle()
            img.close()
        }
    }

    private fun stop() {
        Log.d("CA", "STOP: ${frames}fr ${hits}hit")
        running = false
        try { vd?.release() } catch (_: Exception) {}
        try { ir?.close() } catch (_: Exception) {}
        try { mp?.stop() } catch (_: Exception) {}
        try { capThread?.quitSafely() } catch (_: Exception) {}
        vd = null; ir = null; mp = null; capHandler = null; capThread = null
        try { stopForeground(STOP_FOREGROUND_REMOVE) } catch (_: Exception) {}
        sendBroadcast(Intent(ACTION_STATUS).putExtra(EXTRA_RUNNING, false))
    }

    private var lastNote = ""
    private fun updateNote(t: String) {
        if (t == lastNote) return
        lastNote = t
        try { getSystemService(NotificationManager::class.java).notify(NOTI_ID, note(t)) } catch (_: Exception) {}
    }

    private fun note(t: String): Notification {
        val ch = "ca_ch"
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(ch, "Detection", NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) })
        }
        return NotificationCompat.Builder(this, ch)
            .setContentTitle("Color Assist").setContentText(t).setOngoing(true)
            .setSmallIcon(com.pubgcolorbot.R.drawable.ic_notification)
            .setPriority(NotificationCompat.PRIORITY_LOW).build()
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