package com.pubgcolorbot

import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.pubgcolorbot.databinding.ActivityMainBinding
import com.pubgcolorbot.detect.DetectService

class MainActivity : AppCompatActivity() {

    private lateinit var b: ActivityMainBinding
    private val s by lazy { Settings(this) }

    private val mpLaunch = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { r ->
        if (r.resultCode == RESULT_OK && r.data != null) {
            startService(r.resultCode, r.data!!)
        } else {
            Toast.makeText(this, "Screen capture denied", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityMainBinding.inflate(layoutInflater)
        setContentView(b.root)
        setup()
        refresh()
    }

    private fun setup() {
        b.startBtn.setOnClickListener {
            if (!canOverlay()) { requestOverlay(); return@setOnClickListener }
            if (!canA11y()) { promptA11y(); return@setOnClickListener }
            val mp = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            mpLaunch.launch(mp.createScreenCaptureIntent())
        }
        b.stopBtn.setOnClickListener {
            stopService(Intent(this, DetectService::class.java))
            Toast.makeText(this, "Stopped", Toast.LENGTH_SHORT).show()
        }
        b.permsBtn.setOnClickListener { refresh() }
    }

    private fun canOverlay(): Boolean = Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this)

    private fun requestOverlay() {
        startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
    }

    private fun canA11y(): Boolean = try {
        val svc = "$packageName/${TouchAccess::class.java.canonicalName}"
        val en = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: ""
        en.split(":").any { it.equals(svc, true) }
    } catch (_: Exception) { false }

    private fun promptA11y() {
        AlertDialog.Builder(this)
            .setTitle("Enable Accessibility")
            .setMessage("Go to Settings > Accessibility > Color Assist and toggle ON.\n\nRequired for touch injection.")
            .setPositiveButton("Open Settings") { _, _ ->
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            .setNegativeButton("Cancel", null).show()
    }

    private fun startService(code: Int, data: Intent) {
        val i = Intent(this, DetectService::class.java).apply {
            action = "START"
            putExtra("code", code)
            putExtra("data", data)
        }
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
        Toast.makeText(this, "Detection started", Toast.LENGTH_SHORT).show()
    }

    private fun refresh() {
        b.overlayStatus.text = if (canOverlay()) "✅ Overlay: OK" else "❌ Overlay: Missing"
        b.a11yStatus.text = if (canA11y()) "✅ Accessibility: OK" else "❌ Accessibility: Missing"
    }

    override fun onResume() { super.onResume(); refresh() }
}