package com.pubgcolorbot

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.pubgcolorbot.databinding.ActivityMainBinding
import com.pubgcolorbot.detect.DetectService
import rikka.shizuku.Shizuku

class MainActivity : AppCompatActivity() {

    private lateinit var b: ActivityMainBinding

    private val mpLaunch = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { r ->
        if (r.resultCode == RESULT_OK && r.data != null)
            startService(r.resultCode, r.data!!)
        else
            Toast.makeText(this, "Screen capture denied", Toast.LENGTH_SHORT).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityMainBinding.inflate(layoutInflater)
        setContentView(b.root)

        // Init ShizukuManager
        ShizukuManager.init(this)

        // Listen for Shizuku permission result
        Shizuku.addRequestPermissionResultListener(permListener)

        b.startBtn.setOnClickListener {
            if (!canOverlay()) { requestOverlay(); return@setOnClickListener }
            if (!ShizukuManager.isRunning()) {
                Toast.makeText(this, "Please start Shizuku first!", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            if (!ShizukuManager.isPermissionGranted()) {
                ShizukuManager.requestPermission()
                Toast.makeText(this, "Grant Shizuku permission, then tap Start again", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            val mp = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            mpLaunch.launch(mp.createScreenCaptureIntent())
        }

        b.stopBtn.setOnClickListener {
            stopService(Intent(this, DetectService::class.java))
            ShizukuManager.unbind()
            Toast.makeText(this, "Stopped", Toast.LENGTH_SHORT).show()
        }

        b.shizukuBtn.setOnClickListener {
            if (!ShizukuManager.isRunning()) {
                Toast.makeText(this, "Open Shizuku app and start it", Toast.LENGTH_LONG).show()
                try {
                    startActivity(packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api"))
                } catch (_: Exception) {
                    Toast.makeText(this, "Shizuku not installed!", Toast.LENGTH_LONG).show()
                }
            } else if (!ShizukuManager.isPermissionGranted()) {
                ShizukuManager.requestPermission()
            } else {
                ShizukuManager.bind()
                Toast.makeText(this, "Shizuku ready!", Toast.LENGTH_SHORT).show()
            }
            refresh()
        }
    }

    private val permListener = Shizuku.OnRequestPermissionResultListener { _, grantResult ->
        refresh()
        if (grantResult == PackageManager.PERMISSION_GRANTED) {
            ShizukuManager.bind()
            Toast.makeText(this, "Shizuku authorized!", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        Shizuku.removeRequestPermissionResultListener(permListener)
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
        Toast.makeText(this, "Detection started", Toast.LENGTH_SHORT).show()
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val shizukuOk = ShizukuManager.isRunning() && ShizukuManager.isPermissionGranted()
        b.shizukuStatus.text = when {
            !ShizukuManager.isRunning() -> "❌ Shizuku: Not running"
            !ShizukuManager.isPermissionGranted() -> "⏳ Shizuku: Grant permission"
            ShizukuManager.isAvailable() -> "✅ Shizuku: Ready + Connected"
            else -> "✅ Shizuku: Authorized (connecting...)"
        }
        b.shizukuBtn.text = if (shizukuOk) "🔄 Reconnect Shizuku" else "🔑 Setup Shizuku"
    }
}