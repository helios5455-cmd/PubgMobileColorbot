package com.pubgcolorbot

import android.content.Intent
import android.content.Context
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
import com.pubgcolorbot.services.CaptureService
import com.pubgcolorbot.services.CrosshairOverlayService
import com.pubgcolorbot.services.OverlayService
import com.pubgcolorbot.settings.SettingsActivity

/**
 * Main activity — handles permission requests and serves as the launcher.
 * Walks the user through overlay permission, media projection, and accessibility.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    // MediaProjection result launcher
    private val mediaProjectionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK && result.data != null) {
            startCaptureService(result.resultCode, result.data!!)
        } else {
            Toast.makeText(this, "Screen capture permission denied", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupUI()
        checkPermissionsOnStart()
    }

    private fun setupUI() {
        binding.btnStartService.setOnClickListener {
            if (!hasOverlayPermission()) {
                requestOverlayPermission()
                return@setOnClickListener
            }
            if (!hasAccessibilityPermission()) {
                promptAccessibilitySettings()
                return@setOnClickListener
            }
            requestMediaProjection()
        }

        binding.btnStopService.setOnClickListener {
            stopAllServices()
        }

        binding.btnSettings.setOnClickListener {
            val intent = Intent(this, SettingsActivity::class.java)
            startActivity(intent)
        }

        binding.btnCheckPermissions.setOnClickListener {
            checkAndPromptPermissions()
        }
    }

    private fun checkPermissionsOnStart() {
        val overlayGranted = hasOverlayPermission()
        val accessibilityGranted = hasAccessibilityPermission()
        updatePermissionUI(overlayGranted, accessibilityGranted)

        if (!overlayGranted || !accessibilityGranted) {
            showInitialPermissionDialog()
        }
    }

    private fun checkAndPromptPermissions() {
        val overlayGranted = hasOverlayPermission()
        val accessibilityGranted = hasAccessibilityPermission()
        updatePermissionUI(overlayGranted, accessibilityGranted)

        if (!overlayGranted) {
            requestOverlayPermission()
        } else if (!accessibilityGranted) {
            promptAccessibilitySettings()
        } else {
            Toast.makeText(this, "All permissions granted!", Toast.LENGTH_SHORT).show()
        }
    }

    private fun updatePermissionUI(overlay: Boolean, accessibility: Boolean) {
        binding.iconOverlay.setImageResource(
            if (overlay) R.drawable.ic_presence_online
            else R.drawable.ic_presence_offline
        )
        binding.textOverlayStatus.text = if (overlay) "Overlay: Granted" else "Overlay: Not Granted"

        binding.iconAccessibility.setImageResource(
            if (accessibility) R.drawable.ic_presence_online
            else R.drawable.ic_presence_offline
        )
        binding.textAccessibilityStatus.text =
            if (accessibility) "Accessibility: Enabled" else "Accessibility: Not Enabled"
    }

    private fun showInitialPermissionDialog() {
        AlertDialog.Builder(this)
            .setTitle("Permissions Required")
            .setMessage(
                "This accessibility tool needs:\n\n" +
                        "1. Overlay permission — to show the control button\n" +
                        "2. Accessibility service — to simulate touch input\n" +
                        "3. Screen capture — to detect colors on screen\n\n" +
                        "These permissions are required for the assistive functionality."
            )
            .setPositiveButton("Continue") { _, _ -> checkAndPromptPermissions() }
            .setNegativeButton("Exit") { _, _ -> finish() }
            .setCancelable(false)
            .show()
    }

    // ── Overlay Permission ──

    private fun hasOverlayPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Settings.canDrawOverlays(this)
        } else true
    }

    private fun requestOverlayPermission() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        )
        startActivity(intent)
        Toast.makeText(
            this,
            "Please enable \"Display over other apps\" for this app",
            Toast.LENGTH_LONG
        ).show()
    }

    // ── Accessibility Permission ──

    private fun hasAccessibilityPermission(): Boolean {
        val accessibilityEnabled = try {
            val service = "${packageName}/${TouchHelper::class.java.canonicalName}"
            val enabledServices = Settings.Secure.getString(
                contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: ""
            enabledServices.split(":").any { it.equals(service, ignoreCase = true) }
        } catch (_: Exception) {
            false
        }
        return accessibilityEnabled
    }

    private fun promptAccessibilitySettings() {
        AlertDialog.Builder(this)
            .setTitle("Enable Accessibility Service")
            .setMessage(
                "Please enable \"PUBG Color Assist\" in Accessibility settings.\n\n" +
                        "Go to: Settings > Accessibility > PUBG Color Assist > Toggle ON\n\n" +
                        "This is required to simulate touch input for the assistive aiming feature."
            )
            .setPositiveButton("Open Settings") { _, _ ->
                val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                startActivity(intent)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // ── Media Projection ──

    private fun requestMediaProjection() {
        val mpManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        mediaProjectionLauncher.launch(mpManager.createScreenCaptureIntent())
    }

    private fun startCaptureService(code: Int, data: Intent) {
        // Start overlay service first
        startOverlayService()
        startCrosshairService()

        // Start the capture service with projection data
        val intent = Intent(this, CaptureService::class.java).apply {
            action = CaptureService.ACTION_START
            putExtra(CaptureService.EXTRA_PROJECTION_CODE, code)
            putExtra(CaptureService.EXTRA_PROJECTION_DATA, data)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }

        Toast.makeText(this, "Color detection started", Toast.LENGTH_SHORT).show()
    }

    private fun startOverlayService() {
        val intent = Intent(this, OverlayService::class.java).apply {
            action = OverlayService.ACTION_SHOW
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }

    private fun startCrosshairService() {
        val prefs = SettingsManager(this)
        if (!prefs.crosshairVisible) return
        val intent = Intent(this, CrosshairOverlayService::class.java).apply {
            action = CrosshairOverlayService.ACTION_SHOW
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }

    private fun stopAllServices() {
        stopService(Intent(this, OverlayService::class.java))
        stopService(Intent(this, CaptureService::class.java))
        stopService(Intent(this, CrosshairOverlayService::class.java))
        Toast.makeText(this, "Services stopped", Toast.LENGTH_SHORT).show()
    }

    override fun onResume() {
        super.onResume()
        // Refresh permission status when returning from settings
        val overlayGranted = hasOverlayPermission()
        val accessibilityGranted = hasAccessibilityPermission()
        updatePermissionUI(overlayGranted, accessibilityGranted)
    }
}