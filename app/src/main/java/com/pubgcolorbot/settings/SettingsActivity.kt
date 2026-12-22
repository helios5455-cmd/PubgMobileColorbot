package com.pubgcolorbot.settings

import android.graphics.Color
import android.os.Bundle
import android.widget.SeekBar
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.pubgcolorbot.SettingsManager
import com.pubgcolorbot.databinding.ActivitySettingsBinding

/**
 * Settings screen with all user-adjustable parameters.
 * Large controls for accessibility — sensitivity, speed, color, region, crosshair.
 */
class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding
    private lateinit var settings: SettingsManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        settings = SettingsManager(this)

        setupSensitivityControl()
        setupSpeedControl()
        setupColorControls()
        setupScanRegionControl()
        setupAimOffsetControl()
        setupAimSmoothingControl()
        setupCrosshairControls()
        setupAutoFireToggle()

        binding.btnResetDefaults.setOnClickListener { resetToDefaults() }
    }

    private fun setupSensitivityControl() {
        val current = settings.sensitivity
        binding.seekSensitivity.progress = current - 1
        binding.textSensitivityValue.text = "Min pixels: $current"

        binding.seekSensitivity.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seek: SeekBar?, value: Int, fromUser: Boolean) {
                val v = value + 1
                settings.sensitivity = v
                binding.textSensitivityValue.text = "Min pixels: $v"
            }
            override fun onStartTrackingTouch(seek: SeekBar?) {}
            override fun onStopTrackingTouch(seek: SeekBar?) {}
        })
    }

    private fun setupSpeedControl() {
        val currentMs = settings.detectionSpeedMs
        val progress = ((currentMs - 16) / 484f * 100).toInt().coerceIn(0, 100)
        binding.seekSpeed.progress = progress
        binding.textSpeedValue.text = "${currentMs}ms"

        binding.seekSpeed.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seek: SeekBar?, value: Int, fromUser: Boolean) {
                val ms = 16 + (value * 4.84).toInt()
                settings.detectionSpeedMs = ms.toLong()
                binding.textSpeedValue.text = "${ms}ms"
            }
            override fun onStartTrackingTouch(seek: SeekBar?) {}
            override fun onStopTrackingTouch(seek: SeekBar?) {}
        })
    }

    private fun setupColorControls() {
        // ── Hue range ──
        binding.seekHueMin.progress = settings.hueMin
        binding.seekHueMax.progress = settings.hueMax
        binding.textHueValue.text = "H: ${settings.hueMin}° - ${settings.hueMax}°"

        binding.seekHueMin.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seek: SeekBar?, value: Int, fromUser: Boolean) {
                settings.hueMin = value
                binding.textHueValue.text = "H: ${settings.hueMin}° - ${settings.hueMax}°"
            }
            override fun onStartTrackingTouch(seek: SeekBar?) {}
            override fun onStopTrackingTouch(seek: SeekBar?) {}
        })

        binding.seekHueMax.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seek: SeekBar?, value: Int, fromUser: Boolean) {
                settings.hueMax = value
                binding.textHueValue.text = "H: ${settings.hueMin}° - ${settings.hueMax}°"
            }
            override fun onStartTrackingTouch(seek: SeekBar?) {}
            override fun onStopTrackingTouch(seek: SeekBar?) {}
        })

        // ── Saturation range ──
        binding.seekSatMin.progress = settings.satMin / 2
        binding.seekSatMax.progress = settings.satMax / 2
        binding.textSatValue.text = "S: ${settings.satMin} - ${settings.satMax}"

        binding.seekSatMin.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seek: SeekBar?, value: Int, fromUser: Boolean) {
                settings.satMin = value * 2
                binding.textSatValue.text = "S: ${settings.satMin} - ${settings.satMax}"
            }
            override fun onStartTrackingTouch(seek: SeekBar?) {}
            override fun onStopTrackingTouch(seek: SeekBar?) {}
        })

        binding.seekSatMax.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seek: SeekBar?, value: Int, fromUser: Boolean) {
                settings.satMax = value * 2
                binding.textSatValue.text = "S: ${settings.satMin} - ${settings.satMax}"
            }
            override fun onStartTrackingTouch(seek: SeekBar?) {}
            override fun onStopTrackingTouch(seek: SeekBar?) {}
        })

        // ── Value (brightness) range ──
        binding.seekValMin.progress = settings.valMin / 2
        binding.seekValMax.progress = settings.valMax / 2
        binding.textValValue.text = "V: ${settings.valMin} - ${settings.valMax}"

        binding.seekValMin.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seek: SeekBar?, value: Int, fromUser: Boolean) {
                settings.valMin = value * 2
                binding.textValValue.text = "V: ${settings.valMin} - ${settings.valMax}"
            }
            override fun onStartTrackingTouch(seek: SeekBar?) {}
            override fun onStopTrackingTouch(seek: SeekBar?) {}
        })

        binding.seekValMax.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seek: SeekBar?, value: Int, fromUser: Boolean) {
                settings.valMax = value * 2
                binding.textValValue.text = "V: ${settings.valMin} - ${settings.valMax}"
            }
            override fun onStartTrackingTouch(seek: SeekBar?) {}
            override fun onStopTrackingTouch(seek: SeekBar?) {}
        })
    }

    private fun setupScanRegionControl() {
        val widthProgress = ((settings.scanWidth - 50) / 1030f * 100).toInt().coerceIn(0, 100)
        binding.seekScanWidth.progress = widthProgress
        binding.textScanWidthValue.text = "W: ${settings.scanWidth}px"

        binding.seekScanWidth.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seek: SeekBar?, value: Int, fromUser: Boolean) {
                val w = 50 + (value * 10.3).toInt()
                settings.scanWidth = w
                binding.textScanWidthValue.text = "W: ${w}px"
            }
            override fun onStartTrackingTouch(seek: SeekBar?) {}
            override fun onStopTrackingTouch(seek: SeekBar?) {}
        })

        val heightProgress = ((settings.scanHeight - 50) / 2350f * 100).toInt().coerceIn(0, 100)
        binding.seekScanHeight.progress = heightProgress
        binding.textScanHeightValue.text = "H: ${settings.scanHeight}px"

        binding.seekScanHeight.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seek: SeekBar?, value: Int, fromUser: Boolean) {
                val h = 50 + (value * 23.5).toInt()
                settings.scanHeight = h
                binding.textScanHeightValue.text = "H: ${h}px"
            }
            override fun onStartTrackingTouch(seek: SeekBar?) {}
            override fun onStopTrackingTouch(seek: SeekBar?) {}
        })
    }

    private fun setupAimOffsetControl() {
        val current = settings.aimOffsetY
        binding.seekAimOffset.progress = (current + 50).coerceIn(0, 100)
        binding.textAimOffsetValue.text = "Offset: ${current}px"

        binding.seekAimOffset.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seek: SeekBar?, value: Int, fromUser: Boolean) {
                val offset = value - 50
                settings.aimOffsetY = offset
                binding.textAimOffsetValue.text = "Offset: ${offset}px"
            }
            override fun onStartTrackingTouch(seek: SeekBar?) {}
            override fun onStopTrackingTouch(seek: SeekBar?) {}
        })
    }

    private fun setupAimSmoothingControl() {
        val current = (settings.aimSmoothing * 100).toInt()
        binding.seekSmoothing.progress = current
        binding.textSmoothingValue.text = "Smooth: ${current}%"

        binding.seekSmoothing.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seek: SeekBar?, value: Int, fromUser: Boolean) {
                val smooth = value / 100f
                settings.aimSmoothing = smooth
                binding.textSmoothingValue.text = "Smooth: ${value}%"
            }
            override fun onStartTrackingTouch(seek: SeekBar?) {}
            override fun onStopTrackingTouch(seek: SeekBar?) {}
        })
    }

    private fun setupCrosshairControls() {
        // ── Visibility toggle ──
        binding.switchCrosshairVisible.isChecked = settings.crosshairVisible
        binding.switchCrosshairVisible.setOnCheckedChangeListener { _, isChecked ->
            settings.crosshairVisible = isChecked
        }

        // ── Drag to crosshair toggle ──
        binding.switchDragToCrosshair.isChecked = settings.dragToCrosshair
        binding.switchDragToCrosshair.setOnCheckedChangeListener { _, isChecked ->
            settings.dragToCrosshair = isChecked
        }

        // ── Scan ring visibility ──
        binding.switchScanRing.isChecked = settings.scanRingVisible
        binding.switchScanRing.setOnCheckedChangeListener { _, isChecked ->
            settings.scanRingVisible = isChecked
        }

        // ── Size ──
        val size = settings.crosshairSize
        binding.seekCrosshairSize.progress = size - 12
        binding.textCrosshairSizeValue.text = "Size: ${size}px"

        binding.seekCrosshairSize.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seek: SeekBar?, value: Int, fromUser: Boolean) {
                val s = value + 12
                settings.crosshairSize = s
                binding.textCrosshairSizeValue.text = "Size: ${s}px"
            }
            override fun onStartTrackingTouch(seek: SeekBar?) {}
            override fun onStopTrackingTouch(seek: SeekBar?) {}
        })

        // ── Style ──
        val style = settings.crosshairStyle
        binding.seekCrosshairStyle.progress = style
        val styleNames = arrayOf("Dot", "Cross (+)", "Crosshair (circle)")
        binding.textCrosshairStyleValue.text = "Style: ${styleNames[style]}"

        binding.seekCrosshairStyle.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seek: SeekBar?, value: Int, fromUser: Boolean) {
                settings.crosshairStyle = value
                binding.textCrosshairStyleValue.text = "Style: ${styleNames[value]}"
            }
            override fun onStartTrackingTouch(seek: SeekBar?) {}
            override fun onStopTrackingTouch(seek: SeekBar?) {}
        })

        // ── Color presets ──
        val colorClickListener = { color: Int ->
            settings.crosshairColor = color
            Toast.makeText(this, "Crosshair color updated", Toast.LENGTH_SHORT).show()
        }

        binding.btnColorCyan.setOnClickListener { colorClickListener(0xFF00E5FF.toInt()) }
        binding.btnColorRed.setOnClickListener { colorClickListener(0xFFFF1744.toInt()) }
        binding.btnColorGreen.setOnClickListener { colorClickListener(0xFF00E676.toInt()) }
        binding.btnColorWhite.setOnClickListener { colorClickListener(0xFFFFFFFF.toInt()) }
        binding.btnColorYellow.setOnClickListener { colorClickListener(0xFFFFEA00.toInt()) }
    }

    private fun setupAutoFireToggle() {
        binding.switchAutoFire.isChecked = settings.autoFireEnabled
        binding.switchAutoFire.setOnCheckedChangeListener { _, isChecked ->
            settings.autoFireEnabled = isChecked
            Toast.makeText(
                this,
                if (isChecked) "Auto-fire enabled" else "Auto-fire disabled",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun resetToDefaults() {
        settings.sensitivity = 5
        settings.detectionSpeedMs = 100L
        settings.hueMin = 0
        settings.hueMax = 10
        settings.satMin = 120
        settings.satMax = 255
        settings.valMin = 0
        settings.valMax = 255
        settings.scanWidth = 300
        settings.scanHeight = 300
        settings.aimOffsetY = -15
        settings.aimSmoothing = 0.3f
        settings.autoFireEnabled = false
        settings.crosshairSize = 32
        settings.crosshairStyle = 2
        settings.crosshairColor = 0xFF00E5FF.toInt()
        settings.dragToCrosshair = true
        settings.scanRingVisible = true
        settings.crosshairVisible = true
        settings.crosshairX = -1
        settings.crosshairY = -1

        // Refresh all UI
        recreate()
        Toast.makeText(this, "Reset to defaults", Toast.LENGTH_SHORT).show()
    }
}