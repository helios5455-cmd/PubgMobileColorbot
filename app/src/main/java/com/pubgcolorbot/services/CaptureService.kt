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
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.pubgcolorbot.R
import com.pubgcolorbot.detection.ColorDetector
import com.pubgcolorbot.SettingsManager
import com.pubgcolorbot.TouchHelper
import java.nio.ByteBuffer
import kotlin.math.sqrt

/**
 * CaptureService — Screen color detection with camera drag.
 *
 * CRITICAL: In PUBG Mobile, camera rotation is controlled by touching
 * and dragging on the RIGHT SIDE of the screen. Left side = movement.
 *
 * The drag MUST start on the right half of the screen for PUBG to
 * interpret it as camera look, NOT as character movement.
 *
 * LOGIC:
 * 1. Find red pixels (enemy outline) on screen
 * 2. Calculate how far the enemy is from the crosshair center
 * 3. Simulate a finger drag on the RIGHT side of the screen
 *    in the direction that brings the enemy toward the crosshair
 */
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

    override fun onCreate() {
        super.onCreate()
        settings = SettingsManager(this)
        colorDetector = ColorDetector(settings)
        try {
            touchHelper = TouchHelper.getInstance()
        } catch (_: Exception) { }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val projectionCode = intent.getIntExtra(EXTRA_PROJECTION_CODE, -1)
                val projectionData = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_PROJECTION_DATA, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(EXTRA_PROJECTION_DATA)
                }
                if (projectionCode != -1 && projectionData != null) {
                    startCapture(projectionCode, projectionData)
                }
            }
            ACTION_STOP -> { stopCapture(); stopSelf() }
            ACTION_TOGGLE -> { if (isRunning) { stopCapture(); stopSelf() } }
        }
        return START_STICKY
    }

    private fun startCapture(projectionCode: Int, projectionData: Intent) {
        if (isRunning) return

        val notification = createNotification()
        startForeground(NOTIFICATION_ID, notification)

        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealMetrics(metrics)
        screenWidth = metrics.widthPixels
        screenHeight = metrics.heightPixels
        densityDpi = metrics.densityDpi

        val mpManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        mediaProjection = mpManager.getMediaProjection(projectionCode, projectionData)

        val maxImages = 2
        imageReader = ImageReader.newInstance(
            screenWidth, screenHeight, PixelFormat.RGBA_8888, maxImages
        )

        captureThread = HandlerThread("CaptureThread").apply { start() }
        captureHandler = Handler(captureThread!!.looper)

        virtualDisplay = mediaProjection?.createVirtualDisplay(
            "ColorDetection",
            screenWidth, screenHeight, densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            imageReader?.surface, null, captureHandler
        )

        isRunning = true

        imageReader?.setOnImageAvailableListener({ reader ->
            if (isRunning) {
                val image = reader.acquireLatestImage()
                if (image != null) processImage(image)
            }
        }, captureHandler)
    }

    private fun processImage(image: Image) {
        try {
            val planes = image.planes
            val buffer: ByteBuffer = planes[0].buffer
            val pixelStride = planes[0].pixelStride
            val rowStride = planes[0].rowStride
            val rowPadding = rowStride - pixelStride * image.width

            val bitmap = Bitmap.createBitmap(
                image.width + rowPadding / pixelStride,
                image.height, Bitmap.Config.ARGB_8888
            )
            buffer.rewind()
            bitmap.copyPixelsFromBuffer(buffer)

            // Scan region (centered on screen)
            val scanW = settings.scanWidth.coerceAtMost(image.width)
            val scanH = settings.scanHeight.coerceAtMost(image.height)
            val left = (image.width - scanW) / 2
            val top = (image.height - scanH) / 2

            val scanBitmap = Bitmap.createBitmap(bitmap, left, top, scanW, scanH)
            val result = colorDetector.findTarget(scanBitmap)

            if (result != null) {
                val targetX = left + result.x
                val targetY = top + result.y + settings.aimOffsetY

                val crosshairX = settings.crosshairX
                val crosshairY = settings.crosshairY

                if (settings.dragToCrosshair && crosshairX > 0 && crosshairY > 0) {
                    val deltaX = targetX - crosshairX
                    val deltaY = targetY - crosshairY
                    val distance = sqrt((deltaX * deltaX + deltaY * deltaY).toDouble())

                    if (distance > 20.0) {
                        val smoothing = settings.aimSmoothing
                        val smoothFactor = (1f - smoothing).coerceIn(0.05f, 0.6f)

                        val swipeDx = (deltaX * smoothFactor).toInt()
                        val swipeDy = (deltaY * smoothFactor).toInt()

                        // ═══════════════════════════════════════════════
                        // PUBG CRITICAL: Camera drag must be on RIGHT side
                        // ═══════════════════════════════════════════════
                        // The right third of the screen is the camera look area.
                        // We drag in a horizontal band in the right portion.
                        val dragCenterX = (screenWidth * 0.78).toInt()
                        val dragCenterY = screenHeight / 2

                        // The delta tells us which way to drag the camera
                        // If enemy is RIGHT of crosshair, drag RIGHT to rotate camera RIGHT
                        // which moves the enemy LEFT on screen toward crosshair
                        val duration = 150L.coerceAtLeast((distance / 3).toLong().coerceAtMost(300L))

                        // Drag on the right side of screen
                        val startX = dragCenterX
                        val startY = dragCenterY
                        val endX = dragCenterX + swipeDx
                        val endY = dragCenterY + swipeDy

                        touchHelper?.performSwipe(startX, startY, endX, endY, duration)

                        if (settings.autoFireEnabled) {
                            try { Thread.sleep(60) } catch (_: Exception) {}
                            // Fire button is typically on the right side too
                            touchHelper?.performTap((screenWidth * 0.85).toInt(), (screenHeight * 0.85).toInt())
                        }
                    }
                } else {
                    // Legacy aim mode — still drag on right side
                    val dragCenterX = (screenWidth * 0.78).toInt()
                    val dragCenterY = screenHeight / 2
                    touchHelper?.performSwipe(dragCenterX, dragCenterY, dragCenterX, dragCenterY, 80L)
                }
            }

            scanBitmap.recycle()
            bitmap.recycle()

            val speedMs = settings.detectionSpeedMs
            if (speedMs > 16) {
                try { Thread.sleep(speedMs - 16) } catch (_: Exception) {}
            }

        } catch (_: Exception) {
        } finally {
            image.close()
        }
    }

    private fun stopCapture() {
        isRunning = false
        try {
            virtualDisplay?.release()
            imageReader?.close()
            mediaProjection?.stop()
            captureThread?.quitSafely()
        } catch (_: Exception) {}

        virtualDisplay = null
        imageReader = null
        mediaProjection = null
        captureHandler = null
        captureThread = null

        try { stopForeground(STOP_FOREGROUND_REMOVE) } catch (_: Exception) {}
        sendBroadcast(Intent(ACTION_STATUS_CHANGE).putExtra(EXTRA_IS_RUNNING, false))
    }

    private fun createNotification(): Notification {
        val channelId = "capture_service_channel"
        val channelName = "Color Detection Service"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, channelName, NotificationManager.IMPORTANCE_LOW).apply {
                description = "Running color detection for accessibility assist"
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        return NotificationCompat.Builder(this, channelId)
            .setContentTitle("PUBG Color Assist")
            .setContentText("Color detection is active")
            .setSmallIcon(com.pubgcolorbot.R.drawable.ic_notification)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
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