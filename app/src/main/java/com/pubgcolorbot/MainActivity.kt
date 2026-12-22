package com.pubgcolorbot

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.pubgcolorbot.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private var b: ActivityMainBinding? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            val binding = ActivityMainBinding.inflate(layoutInflater)
            setContentView(binding.root)
            b = binding

            binding.setupBtn.setOnClickListener {
                if (!ShizukuManager.isRunning()) {
                    toast("Open Shizuku app and start it")
                    try {
                        startActivity(packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api"))
                    } catch (_: Exception) {
                        toast("Shizuku not installed!")
                    }
                } else if (!ShizukuManager.isPermissionGranted()) {
                    ShizukuManager.requestPermission()
                    toast("Grant permission in Shizuku app")
                } else {
                    toast("Shizuku ready!")
                }
                refresh()
            }

            refresh()
        } catch (e: Exception) {
            android.util.Log.e("CA", "onCreate: ${e.message}", e)
            toast("Error: ${e.message}")
        }
    }

    override fun onResume() {
        super.onResume()
        try { refresh() } catch (_: Exception) {}
    }

    private fun refresh() {
        try {
            val binding = b ?: return
            binding.statusText.text = when {
                !ShizukuManager.isRunning() -> "Shizuku: Not running"
                !ShizukuManager.isPermissionGranted() -> "Shizuku: Grant permission"
                else -> "Shizuku: Ready"
            }
        } catch (_: Exception) {}
    }

    private fun toast(msg: String) {
        try { Toast.makeText(this, msg, Toast.LENGTH_SHORT).show() } catch (_: Exception) {}
    }
}