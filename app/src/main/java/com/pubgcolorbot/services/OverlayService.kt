package com.pubgcolorbot.services

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.Point
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageButton
import androidx.core.app.NotificationCompat
import com.pubgcolorbot.R

/**
 * Floating overlay service that provides a Start/Stop button
 * on top of all apps. Designed for accessibility — large target,
 * clear visual state.
 */
class OverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private var overlayView: View? = null
    private var isActive = false

    private var params: WindowManager.LayoutParams? = null

    // Touch tracking for dragging the overlay
    private var initialTouchX = 0f
    private var initialTouchY = 0f
    private var initialX = 0f
    private var initialY = 0f

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_SHOW -> showOverlay()
            ACTION_HIDE -> hideOverlay()
            ACTION_SET_STATE -> {
                isActive = intent.getBooleanExtra(EXTRA_ACTIVE, false)
                updateButtonAppearance()
            }
        }
        return START_STICKY
    }

    private fun showOverlay() {
        if (overlayView != null) return

        val notification = createNotification()
        startForeground(NOTIFICATION_ID, notification)

        // Inflate the overlay layout
        val inflater = getSystemService(Context.LAYOUT_INFLATER_SERVICE) as LayoutInflater
        overlayView = inflater.inflate(R.layout.overlay_button, null)

        val toggleButton = overlayView?.findViewById<ImageButton>(R.id.overlay_toggle_button)
        toggleButton?.setOnClickListener {
            toggleState()
        }

        // Set up layout params for the overlay
        val display = windowManager.defaultDisplay
        val size = Point()
        display.getSize(size)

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
            x = size.x - 180  // Right side
            y = size.y / 3    // Middle of screen
        }

        // Make the overlay draggable
        overlayView?.setOnTouchListener { _, event ->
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
                    windowManager.updateViewLayout(overlayView, params)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    // If barely moved, treat as click (handled by onClick)
                    val dx = event.rawX - initialTouchX
                    val dy = event.rawY - initialTouchY
                    if (Math.abs(dx) < 10 && Math.abs(dy) < 10) {
                        overlayView?.performClick()
                    }
                    true
                }
                else -> false
            }
        }

        windowManager.addView(overlayView, params)
        updateButtonAppearance()
    }

    private fun toggleState() {
        isActive = !isActive
        updateButtonAppearance()

        // Notify CaptureService to start/stop
        val intent = Intent(this, CaptureService::class.java).apply {
            action = CaptureService.ACTION_TOGGLE
        }
        startService(intent)

        // Broadcast state change
        sendBroadcast(Intent(ACTION_STATE_CHANGE).putExtra(EXTRA_ACTIVE, isActive))
    }

    private fun updateButtonAppearance() {
        val button = overlayView?.findViewById<ImageButton>(R.id.overlay_toggle_button) ?: return
        if (isActive) {
            button.setImageResource(android.R.drawable.ic_media_pause)
            button.setBackgroundResource(R.drawable.overlay_button_active)
            button.contentDescription = "Stop color detection"
        } else {
            button.setImageResource(android.R.drawable.ic_media_play)
            button.setBackgroundResource(R.drawable.overlay_button_bg)
            button.contentDescription = "Start color detection"
        }
    }

    private fun hideOverlay() {
        overlayView?.let { windowManager.removeView(it) }
        overlayView = null
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    private fun createNotification(): Notification {
        val channelId = "overlay_service_channel"
        val channelName = "Overlay Service"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId, channelName, NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Control button for color detection assist"
                setShowBadge(false)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }

        return NotificationCompat.Builder(this, channelId)
            .setContentTitle("PUBG Color Assist")
            .setContentText("Tap the floating button to toggle")
            .setSmallIcon(com.pubgcolorbot.R.drawable.ic_notification)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        hideOverlay()
        super.onDestroy()
    }

    companion object {
        const val ACTION_SHOW = "com.pubgcolorbot.action.SHOW_OVERLAY"
        const val ACTION_HIDE = "com.pubgcolorbot.action.HIDE_OVERLAY"
        const val ACTION_SET_STATE = "com.pubgcolorbot.action.SET_OVERLAY_STATE"
        const val ACTION_STATE_CHANGE = "com.pubgcolorbot.action.OVERLAY_STATE_CHANGE"
        const val EXTRA_ACTIVE = "active"
        private const val NOTIFICATION_ID = 1002
    }
}