package com.pubgcolorbot

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.pubgcolorbot.databinding.ActivityMainBinding
import com.pubgcolorbot.detect.DetectService

class MainActivity : AppCompatActivity() {

    private var b: ActivityMainBinding? = null

    private val mpLaunch = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { r ->
        if (r.resultCode == RESULT_OK && r.data != null)
            startService(r.resultCode, r.data!!)
        else
            showToast("Screen capture denied")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            val binding = ActivityMainBinding.inflate(layoutInflater)
            setContentView(binding.root)
            b = binding

            // Safe Shizuku init
            try { ShizukuManager.init(this) } catch (e: Exception) { Log.e("CA", "Shizuku init: ${e.message}") }

            binding.startBtn.setOnClickListener {
                if (!canOverlay()) { requestOverlay(); return@setOnClickListener }
                if (!ShizukuManager.isRunning()) {
                    showToast("Please start Shizuku first!")
                    return@setOnClickListener
                }
                if (!ShizukuManager.isPermissionGranted()) {
                    ShizukuManager.requestPermission()
                    showToast("Grant Shizuku permission, then tap Start again")
                    return@setOnClickListener
                }
                val mp = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                mpLaunch.launch(mp.createScreenCaptureIntent())
            }

            binding.stopBtn.setOnClickListener {
                stopService(Intent(this, DetectService::class.java))
                try { ShizukuManager.unbind() } catch (_: Exception) {}
                showToast("Stopped")
            }

            binding.shizukuBtn.setOnClickListener {
                if (!ShizukuManager.isRunning()) {
                    showToast("Open Shizuku app and start it")
                    try {
                        startActivity(packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api"))
                    } catch (_: Exception) {
                        showToast("Shizuku not installed!")
                    }
                } else if (!ShizukuManager.isPermissionGranted()) {
                    ShizukuManager.requestPermission()
                } else {
                    ShizukuManager.bind()
                    showToast("Shizuku ready!")
                }
                refresh()
            }

            refresh()
        } catch (e: Exception) {
            Log.e("CA", "onCreate: ${e.message}", e)
            showToast("Startup error: ${e.message}")
        }
    }

    override fun onResume() {
        super.onResume()
        try { refresh() } catch (_: Exception) {}
    }

    private fun canOverlay(): Boolean =
        Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this)

    private fun requestOverlay() {
        startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")))
    }

    private fun startService(code: Int, data: Intent) {
        val i = Intent(this, DetectService::class.java).apply {
            action = "START"; putExtra("code", code); putExtra("data", data)
        }
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
        showToast("Detection started")
    }

    private fun refresh() {
        try {
            val binding = b ?: return
            val ok = ShizukuManager.isRunning() && ShizukuManager.isPermissionGranted()
            binding.shizukuStatus.text = when {
                !ShizukuManager.isRunning() -> "Shizuku: Not running"
                !ShizukuManager.isPermissionGranted() -> "Shizuku: Grant permission"
                ShizukuManager.isAvailable() -> "Shizuku: Ready + Connected"
                else -> "Shizuku: Authorized (connecting...)"
            }
            binding.shizukuBtn.text = if (ok) "Reconnect Shizuku" else "Setup Shizuku"
        } catch (_: Exception) {}
    }

    private fun showToast(msg: String) {
        try { Toast.makeText(this, msg, Toast.LENGTH_SHORT).show() } catch (_: Exception) {}
    }
}