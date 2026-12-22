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
import android.os.Environment
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.util.DisplayMetrics
import android.util.Log
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.pubgcolorbot.R
import com.pubgcolorbot.detection.ColorDetector
import com.pubgcolorbot.SettingsManager
import com.pubgcolorbot.TouchHelper
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import kotlin.math.sqrt

class CaptureService : Service() {

    private lateinit var settings: SettingsManager
    private lateinit var colorDetector: ColorDetector
    private var touchHelper: TouchHelper? = null

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var captureHandler: Handler? = null
    private var captureThread: HandlerThread? = null

    private var isRunning = false
    private var screenWidth = 0
    private var screenHeight = 0
    private var densityDpi = 0
    private var frameCount = 0
    private var lastLogTime = 0L
    private var hitCount = 0

    override fun onCreate() {
        super.onCreate()
        settings = SettingsManager(this)
        colorDetector = ColorDetector(settings)
        try {
            touchHelper = TouchHelper.getInstance()
            log("TouchHelper connected OK")
        } catch (e: Exception) {
            log("TouchHelper NOT connected: ${e.message}")
        }
    }

    private fun log(msg: String) = Log.d("ColorAssist", msg)

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val code = intent.getIntExtra(EXTRA_PROJECTION_CODE, -1)
                val data = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
                    intent.getParcelableExtra(EXTRA_PROJECTION_DATA, Intent::class.java)
                else @Suppress("DEPRECATION") intent.getParcelableExtra(EXTRA_PROJECTION_DATA)
                log("START: code=$code hasData=${data != null}")
                if (code != -1 && data != null) startCapture(code, data)
                else log("FAIL: no projection data!")
            }
            ACTION_STOP -> { log("STOP"); stopCapture(); stopSelf() }
            ACTION_TOGGLE -> { if (isRunning) { stopCapture(); stopSelf() } }
        }
        return START_STICKY
    }

    private fun startCapture(code: Int, data: Intent) {
        if (isRunning) return
        log("=== CAPTURE START ===")

        val notification = createNotification("Starting...")
        startForeground(NOTIFICATION_ID, notification)

        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION") wm.defaultDisplay.getRealMetrics(metrics)
        screenWidth = metrics.widthPixels
        screenHeight = metrics.heightPixels
        densityDpi = metrics.densityDpi
        log("Screen: ${screenWidth}x${screenHeight} dpi=$densityDpi")

        val mpManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        mediaProjection = mpManager.getMediaProjection(code, data)
        log("MediaProjection: ${mediaProjection != null}")

        imageReader = ImageReader.newInstance(screenWidth, screenHeight, PixelFormat.RGBA_8888, 2)
        log("ImageReader created")

        captureThread = HandlerThread("CapThread").apply { start() }
        captureHandler = Handler(captureThread!!.looper)

        virtualDisplay = mediaProjection?.createVirtualDisplay(
            "ColorDetection", screenWidth, screenHeight, densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            imageReader?.surface, null, captureHandler
        )
        log("VirtualDisplay: ${virtualDisplay != null}")

        isRunning = true

        imageReader?.setOnImageAvailableListener({ reader ->
            if (!isRunning) return@setOnImageAvailableListener
            val img = reader.acquireLatestImage() ?: return@setOnImageAvailableListener
            frameCount++
            processImage(img)
        }, captureHandler)

        log("Capture running - waiting for frames...")
    }

    private fun processImage(image: Image) {
        try {
            val planes = image.planes
            val buf: ByteBuffer = planes[0].buffer
            val pxStride = planes[0].pixelStride
            val rowStride = planes[0].rowStride
            val w = image.width
            val h = image.height

            val rowPad = rowStride - pxStride * w
            val bmpW = w + rowPad / pxStride

            val bmp = Bitmap.createBitmap(bmpW, h, Bitmap.Config.ARGB_8888)
            buf.position(0)
            bmp.copyPixelsFromBuffer(buf)

            val actual = if (bmpW != w) Bitmap.createBitmap(bmp, 0, 0, w, h).also { bmp.recycle() } else bmp

            // Throttle logging
            val now = System.currentTimeMillis()
            if (now - lastLogTime > 2000) {
                lastLogTime = now
                updateNotification("Running: ${frameCount}fps | Hits: $hitCount")
                log("Frame $frameCount | ${w}x${h}")
            }

            // Scan region centered on screen
            val scanW = settings.scanWidth.coerceAtMost(w)
            val scanH = settings.scanHeight.coerceAtMost(h)
            val left = (w - scanW) / 2
            val top = (h - scanH) / 2

            val scanBmp = Bitmap.createBitmap(actual, left, top, scanW, scanH)
            val result = colorDetector.findTarget(scanBmp)
            scanBmp.recycle()

            if (result != null) {
                hitCount++
                val tx = left + result.x
                val ty = top + result.y + settings.aimOffsetY
                val cx = settings.crosshairX
                val cy = settings.crosshairY

                if (now - lastLogTime > 2000) {
                    log("HIT #$hitCount: ${result.pixelCount}px at screen($tx,$ty) crosshair($cx,$cy)")
                }

                // DRAG: if enemy is detected and we have a crosshair position
                if (settings.dragToCrosshair && cx > 0 && cy > 0 && touchHelper != null) {
                    val dx = tx - cx
                    val dy = ty - cy
                    val dist = sqrt((dx * dx + dy * dy).toDouble())

                    if (dist > 15.0) {
                        val factor = (1f - settings.aimSmoothing).coerceIn(0.15f, 0.9f)
                        val swipeX = (dx * factor).toInt()
                        val swipeY = (dy * factor).toInt()

                        // RIGHT side of screen = PUBG camera control
                        val sx = (screenWidth * 0.78).toInt()
                        val sy = screenHeight / 2
                        val ex = sx + swipeX
                        val ey = sy + swipeY

                        // Duration proportional to distance
                        val dur = (dist * 0.6).toLong().coerceIn(60L, 250L)

                        log("SWIPE: ($sx,$sy) -> ($ex,$ey) dur=${dur}ms dist=${dist.toInt()}")
                        touchHelper?.performSwipe(sx, sy, ex, ey, dur)

                        if (settings.autoFireEnabled) {
                            Thread.sleep(30)
                            touchHelper?.performTap(sx, sy)
                        }
                    }
                }
            }

            actual.recycle()

            // Throttle
            val speed = settings.detectionSpeedMs
            if (speed > 16) Thread.sleep(speed - 16)

        } catch (e: Exception) {
            if (frameCount % 60 == 0) log("ERR: ${e.message?.take(100)}")
        } finally {
            image.close()
        }
    }

    private fun updateNotification(text: String) {
        try {
            getSystemService(NotificationManager::class.java)
                .notify(NOTIFICATION_ID, createNotification(text))
        } catch (_: Exception) {}
    }

    private fun createNotification(text: String): Notification {
        val chId = "cap_ch"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(NotificationChannel(chId, "Detection", NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) })
        }
        return NotificationCompat.Builder(this, chId)
            .setContentTitle("Color Assist")
            .setContentText(text).setOngoing(true)
            .setSmallIcon(com.pubgcolorbot.R.drawable.ic_notification)
            .setPriority(NotificationCompat.PRIORITY_LOW).build()
    }

    private fun stopCapture() {
        log("STOP: $frameCount frames, $hitCount hits")
        isRunning = false
        try { virtualDisplay?.release() } catch (_: Exception) {}
        try { imageReader?.close() } catch (_: Exception) {}
        try { mediaProjection?.stop() } catch (_: Exception) {}
        try { captureThread?.quitSafely() } catch (_: Exception) {}
        virtualDisplay = null; imageReader = null; mediaProjection = null
        captureHandler = null; captureThread = null
        try { stopForeground(STOP_FOREGROUND_REMOVE) } catch (_: Exception) {}
        sendBroadcast(Intent(ACTION_STATUS_CHANGE).putExtra(EXTRA_IS_RUNNING, false))
    }

    override fun onBind(intent: Intent?): IBinder? = null
    override fun onDestroy() { stopCapture(); super.onDestroy() }

    companion object {
        const val ACTION_START = "com.pubgcolorbot.action.START_CAPTURE"
        const val ACTION_STOP = "com.pubgcolorbot.action.STOP_CAPTURE"
        const val ACTION_TOGGLE = "com.pubgcolorbot.action.TOGGLE_CAPTURE"
        const val ACTION_STATUS_CHANGE = "com.pubgcolorbot.action.STATUS_CHANGE"
        const val EXTRA_PROJECTION_CODE = "projection_code"
        const val EXTRA_PROJECTION_DATA = "projection_data"
        const val EXTRA_IS_RUNNING = "is_running"
        private const val NOTIFICATION_ID = 1001
    }
}