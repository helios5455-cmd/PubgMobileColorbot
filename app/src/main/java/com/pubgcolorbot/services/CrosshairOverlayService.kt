package com.pubgcolorbot.services

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Point
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.pubgcolorbot.R
import com.pubgcolorbot.SettingsManager

/**
 * Crosshair overlay — shows the anchor point and scan ring.
 *
 * IMPORTANT: We save and use the CENTER position of the crosshair,
 * not the top-left corner of the view. This way CaptureService
 * gets accurate coordinates for the drag calculation.
 */
class CrosshairOverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var settings: SettingsManager
    private var crosshairView: CrosshairView? = null
    private var params: WindowManager.LayoutParams? = null

    // Half the view size — we add this to params.x/y to get the center
    private var viewHalfSize = 0

    private var initialTouchX = 0f
    private var initialTouchY = 0f
    private var initialX = 0f
    private var initialY = 0f

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        settings = SettingsManager(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_SHOW -> showCrosshair()
            ACTION_HIDE -> hideCrosshair()
            ACTION_UPDATE -> { crosshairView?.invalidate(); crosshairView?.requestLayout() }
        }
        return START_STICKY
    }

    private fun showCrosshair() {
        if (crosshairView != null) return

        val notification = createNotification()
        startForeground(NOTIFICATION_ID, notification)

        crosshairView = CrosshairView(this, settings)

        // Measure the view so we know its size
        crosshairView?.let { v ->
            v.measure(
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            )
            viewHalfSize = v.measuredWidth / 2
        }

        val display = windowManager.defaultDisplay
        val size = Point()
        display.getSize(size)

        // Load saved CENTER position
        val savedCenterX = settings.crosshairX
        val savedCenterY = settings.crosshairY

        params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                    WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (savedCenterX <= 0 || savedCenterY <= 0) {
                // First time: center on screen
                x = size.x / 2 - viewHalfSize
                y = size.y / 2 - viewHalfSize
                // Save the CENTER position
                settings.crosshairX = size.x / 2
                settings.crosshairY = size.y / 2
            } else {
                // Saved position is the CENTER, convert to top-left for window placement
                x = savedCenterX - viewHalfSize
                y = savedCenterY - viewHalfSize
            }
        }

        // Make draggable — save CENTER position
        crosshairView?.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params?.x?.toFloat() ?: 0f
                    initialY = params?.y?.toFloat() ?: 0f
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params?.x = (initialX + (event.rawX - initialTouchX)).toInt()
                    params?.y = (initialY + (event.rawY - initialTouchY)).toInt()
                    windowManager.updateViewLayout(crosshairView, params)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    params?.let { p ->
                        // Save the CENTER position (top-left + half size)
                        settings.crosshairX = p.x + viewHalfSize
                        settings.crosshairY = p.y + viewHalfSize
                    }
                    true
                }
                else -> false
            }
        }

        windowManager.addView(crosshairView, params)
    }

    private fun hideCrosshair() {
        crosshairView?.let { windowManager.removeView(it) }
        crosshairView = null
        try { stopForeground(STOP_FOREGROUND_REMOVE) } catch (_: Exception) {}
    }

    class CrosshairView(
        context: Context,
        private val settings: SettingsManager
    ) : View(context) {

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val scanRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 2f
        }
        private val scanRingFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            val crosshairColor = settings.crosshairColor

            // ── SCAN RING ──
            if (settings.dragToCrosshair && settings.scanRingVisible) {
                val halfW = settings.scanWidth / 2f
                val halfH = settings.scanHeight / 2f

                scanRingFill.color = Color.argb(15, 255, 0, 0)
                canvas.drawRect(cx - halfW, cy - halfH, cx + halfW, cy + halfH, scanRingFill)

                scanRingPaint.color = Color.argb(80, 255, 60, 60)
                scanRingPaint.strokeWidth = 2f
                canvas.drawRect(cx - halfW, cy - halfH, cx + halfW, cy + halfH, scanRingPaint)

                // Corner brackets
                val bl = 20f
                scanRingPaint.strokeWidth = 3f
                scanRingPaint.color = Color.argb(120, 255, 100, 100)
                canvas.drawLine(cx - halfW, cy - halfH, cx - halfW + bl, cy - halfH, scanRingPaint)
                canvas.drawLine(cx - halfW, cy - halfH, cx - halfW, cy - halfH + bl, scanRingPaint)
                canvas.drawLine(cx + halfW, cy - halfH, cx + halfW - bl, cy - halfH, scanRingPaint)
                canvas.drawLine(cx + halfW, cy - halfH, cx + halfW, cy - halfH + bl, scanRingPaint)
                canvas.drawLine(cx - halfW, cy + halfH, cx - halfW + bl, cy + halfH, scanRingPaint)
                canvas.drawLine(cx - halfW, cy + halfH, cx - halfW, cy + halfH - bl, scanRingPaint)
                canvas.drawLine(cx + halfW, cy + halfH, cx + halfW - bl, cy + halfH, scanRingPaint)
                canvas.drawLine(cx + halfW, cy + halfH, cx + halfW, cy + halfH - bl, scanRingPaint)

                paint.color = Color.argb(60, 255, 255, 255)
                paint.textSize = 11f * resources.displayMetrics.density
                paint.style = Paint.Style.FILL
                val label = "${settings.scanWidth}×${settings.scanHeight}"
                val tw = paint.measureText(label)
                canvas.drawText(label, cx - tw / 2f, cy + halfH + 16f, paint)
            }

            // ── CROSSHAIR ──
            val size = settings.crosshairSize.toFloat()
            val style = settings.crosshairStyle
            paint.color = crosshairColor
            paint.strokeWidth = 2f

            when (style) {
                0 -> {
                    paint.style = Paint.Style.FILL
                    canvas.drawCircle(cx, cy, size / 2, paint)
                    paint.alpha = 40
                    canvas.drawCircle(cx, cy, size, paint)
                    paint.alpha = 255
                }
                1 -> {
                    paint.style = Paint.Style.STROKE; paint.strokeWidth = 3f
                    val arm = size / 2
                    canvas.drawLine(cx - arm, cy, cx + arm, cy, paint)
                    canvas.drawLine(cx, cy - arm, cx, cy + arm, paint)
                    paint.style = Paint.Style.FILL
                    canvas.drawCircle(cx, cy, 3f, paint)
                }
                2 -> {
                    paint.style = Paint.Style.STROKE; paint.strokeWidth = 2f
                    val r = size / 2
                    canvas.drawCircle(cx, cy, r, paint)
                    val ig = size * 0.3f; val ie = size * 0.45f
                    canvas.drawLine(cx, cy - ig, cx, cy - ie, paint)
                    canvas.drawLine(cx, cy + ig, cx, cy + ie, paint)
                    canvas.drawLine(cx - ig, cy, cx - ie, cy, paint)
                    canvas.drawLine(cx + ig, cy, cx + ie, cy, paint)
                    paint.style = Paint.Style.FILL
                    canvas.drawCircle(cx, cy, 2.5f, paint)
                }
            }
        }

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val cs = settings.crosshairSize * 3
            val ss = maxOf(settings.scanWidth, settings.scanHeight)
            setMeasuredDimension(maxOf(cs, ss, 80), maxOf(cs, ss, 80))
        }
    }

    private fun createNotification(): Notification {
        val channelId = "crosshair_service_channel"
        val channelName = "Crosshair Overlay"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, channelName, NotificationManager.IMPORTANCE_LOW).apply {
                description = "Shows crosshair and scan zone for color detection"
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        return NotificationCompat.Builder(this, channelId)
            .setContentTitle("PUBG Color Assist")
            .setContentText("Crosshair active — drag to reposition")
            .setSmallIcon(com.pubgcolorbot.R.drawable.ic_notification)
            .setOngoing(true).setPriority(NotificationCompat.PRIORITY_LOW).build()
    }

    override fun onBind(intent: Intent?): IBinder? = null
    override fun onDestroy() { hideCrosshair(); super.onDestroy() }

    companion object {
        const val ACTION_SHOW = "com.pubgcolorbot.action.SHOW_CROSSHAIR"
        const val ACTION_HIDE = "com.pubgcolorbot.action.HIDE_CROSSHAIR"
        const val ACTION_UPDATE = "com.pubgcolorbot.action.UPDATE_CROSSHAIR"
        private const val NOTIFICATION_ID = 1003
    }
}