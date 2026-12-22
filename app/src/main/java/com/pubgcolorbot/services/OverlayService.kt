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
import android.widget.LinearLayout
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.pubgcolorbot.MainActivity
import com.pubgcolorbot.R
import com.pubgcolorbot.settings.SettingsActivity

/**
 * Floating overlay with a popup menu.
 *
 * Tap the floating circle → opens a popup with:
 *   ▶ Start / ⏹ Stop  (toggles color detection)
 *   ⚙ Settings         (opens settings screen)
 *   ✕ Close            (hides the popup)
 *
 * The circle itself is draggable. The popup follows it.
 */
class OverlayService : Service() {

    private lateinit var wm: WindowManager
    private var overlayRoot: View? = null
    private var params: WindowManager.LayoutParams? = null
    private var menuOpen = false
    private var isActive = false

    // Touch tracking for drag
    private var startX = 0f
    private var startY = 0f
    private var startParamsX = 0f
    private var startParamsY = 0f

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_SHOW -> show()
            ACTION_HIDE -> hide()
            ACTION_SET_ACTIVE -> {
                isActive = intent.getBooleanExtra(EXTRA_ACTIVE, false)
                updateUI()
            }
        }
        return START_STICKY
    }

    private fun show() {
        if (overlayRoot != null) return

        startForeground(NOTI_ID, createNotification())

        val inflater = getSystemService(Context.LAYOUT_INFLATER_SERVICE) as LayoutInflater
        overlayRoot = inflater.inflate(R.layout.overlay_popup, null)

        val display = wm.defaultDisplay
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
            x = size.x - 160
            y = size.y / 3
        }

        // ── The FAB button (always visible) ──
        overlayRoot?.findViewById<ImageButton>(R.id.btn_fab)?.setOnClickListener {
            toggleMenu()
        }

        // Make FAB draggable
        overlayRoot?.findViewById<ImageButton>(R.id.btn_fab)?.setOnTouchListener { _, event ->
            handleDrag(event)
        }

        // ── Popup menu buttons ──
        overlayRoot?.findViewById<View>(R.id.btn_start_stop)?.setOnClickListener {
            toggleDetection()
            closeMenu()
        }

        overlayRoot?.findViewById<View>(R.id.btn_settings_popup)?.setOnClickListener {
            closeMenu()
            val i = Intent(this, SettingsActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(i)
        }

        overlayRoot?.findViewById<View>(R.id.btn_close_popup)?.setOnClickListener {
            closeMenu()
        }

        wm.addView(overlayRoot, params)
        updateUI()
    }

    private fun toggleMenu() {
        menuOpen = !menuOpen
        overlayRoot?.findViewById<View>(R.id.popup_menu)?.visibility =
            if (menuOpen) View.VISIBLE else View.GONE
    }

    private fun closeMenu() {
        menuOpen = false
        overlayRoot?.findViewById<View>(R.id.popup_menu)?.visibility = View.GONE
    }

    private fun toggleDetection() {
        isActive = !isActive
        val intent = Intent(this, CaptureService::class.java).apply {
            action = CaptureService.ACTION_TOGGLE
        }
        startService(intent)
        updateUI()
        sendBroadcast(Intent(ACTION_STATE_CHANGE).putExtra(EXTRA_ACTIVE, isActive))
    }

    private fun updateUI() {
        val fab = overlayRoot?.findViewById<ImageButton>(R.id.btn_fab) ?: return
        val startStopBtn = overlayRoot?.findViewById<View>(R.id.btn_start_stop) ?: return

        if (isActive) {
            fab.setImageResource(android.R.drawable.ic_media_pause)
            fab.setBackgroundResource(R.drawable.overlay_button_active)
            startStopBtn.setBackgroundColor(0xFFF44336.toInt())
            (startStopBtn as? android.widget.Button)?.text = "⏹ Stop"
        } else {
            fab.setImageResource(android.R.drawable.ic_media_play)
            fab.setBackgroundResource(R.drawable.overlay_button_bg)
            startStopBtn.setBackgroundColor(0xFF4CAF50.toInt())
            (startStopBtn as? android.widget.Button)?.text = "▶ Start"
        }
    }

    private fun handleDrag(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                startX = event.rawX
                startY = event.rawY
                startParamsX = params?.x?.toFloat() ?: 0f
                startParamsY = params?.y?.toFloat() ?: 0f
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                params?.x = (startParamsX + (event.rawX - startX)).toInt()
                params?.y = (startParamsY + (event.rawY - startY)).toInt()
                wm.updateViewLayout(overlayRoot, params)
                return true
            }
            MotionEvent.ACTION_UP -> {
                val dx = event.rawX - startX
                val dy = event.rawY - startY
                // If barely moved, treat as click
                if (Math.abs(dx) < 10 && Math.abs(dy) < 10) {
                    overlayRoot?.findViewById<ImageButton>(R.id.btn_fab)?.performClick()
                }
                return true
            }
        }
        return false
    }

    private fun hide() {
        overlayRoot?.let { wm.removeView(it) }
        overlayRoot = null
        try { stopForeground(STOP_FOREGROUND_REMOVE) } catch (_: Exception) {}
    }

    private fun createNotification(): Notification {
        val ch = "ov_ch"
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(ch, "Overlay", NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) })
        }
        return NotificationCompat.Builder(this, ch)
            .setContentTitle("Color Assist").setContentText("Tap floating circle for menu")
            .setSmallIcon(com.pubgcolorbot.R.drawable.ic_notification)
            .setOngoing(true).setPriority(NotificationCompat.PRIORITY_LOW).build()
    }

    override fun onBind(intent: Intent?): IBinder? = null
    override fun onDestroy() { hide(); super.onDestroy() }

    companion object {
        const val ACTION_SHOW = "com.pubgcolorbot.ov.SHOW"
        const val ACTION_HIDE = "com.pubgcolorbot.ov.HIDE"
        const val ACTION_SET_ACTIVE = "com.pubgcolorbot.ov.SET_ACTIVE"
        const val ACTION_STATE_CHANGE = "com.pubgcolorbot.ov.STATE_CHANGE"
        const val EXTRA_ACTIVE = "active"
        private const val NOTI_ID = 1002
    }
}