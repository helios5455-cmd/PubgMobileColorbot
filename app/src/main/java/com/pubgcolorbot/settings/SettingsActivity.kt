package com.pubgcolorbot.settings

import android.os.Bundle
import android.widget.SeekBar
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.pubgcolorbot.SettingsManager
import com.pubgcolorbot.databinding.ActivitySettingsBinding

class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding
    private lateinit var s: SettingsManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        s = SettingsManager(this)

        setupSensitivity()
        setupSpeed()
        setupColor()
        setupScanRegion()
        setupAimOffset()
        setupSmoothing()
        setupCrosshair()
        setupAutoFire()
        binding.btnResetDefaults.setOnClickListener { resetAll() }
    }

    private fun refreshColorUI() {
        val hueLabel = when {
            s.hueMin <= 10 && s.hueMax <= 15 -> " ← RED"
            s.hueMin in 5..25 -> " ← ORANGE"
            s.hueMin in 25..45 -> " ← YELLOW"
            s.hueMax - s.hueMin > 100 -> " ← WIDE"
            else -> ""
        }
        binding.textHueValue.text = "Hue (color): ${s.hueMin}° - ${s.hueMax}°$hueLabel"
        binding.textSatValue.text = "Saturation (intensity): ${s.satMin} - ${s.satMax}"
        binding.textValValue.text = "Brightness: ${s.valMin} - ${s.valMax}"
    }

    private fun setupSensitivity() {
        binding.seekSensitivity.progress = s.sensitivity - 1
        binding.textSensitivityValue.text = "Min pixels: ${s.sensitivity}"
        binding.seekSensitivity.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seek: SeekBar?, value: Int, fromUser: Boolean) {
                if (!fromUser) return
                s.sensitivity = value + 1
                binding.textSensitivityValue.text = "Min pixels: ${s.sensitivity}"
            }
            override fun onStartTrackingTouch(seek: SeekBar?) {}
            override fun onStopTrackingTouch(seek: SeekBar?) {}
        })
    }

    private fun setupSpeed() {
        val p = ((s.detectionSpeedMs - 16) / 484f * 100).toInt().coerceIn(0, 100)
        binding.seekSpeed.progress = p
        binding.textSpeedValue.text = "${s.detectionSpeedMs}ms"
        binding.seekSpeed.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seek: SeekBar?, value: Int, fromUser: Boolean) {
                if (!fromUser) return
                val ms = 16 + (value * 4.84).toInt()
                s.detectionSpeedMs = ms.toLong()
                binding.textSpeedValue.text = "${ms}ms"
            }
            override fun onStartTrackingTouch(seek: SeekBar?) {}
            override fun onStopTrackingTouch(seek: SeekBar?) {}
        })
    }

    private fun setupColor() {
        // Presets
        binding.btnPresetRed.setOnClickListener { applyColor(0, 10, 120, 255, 0, 255, "Red (PUBG)") }
        binding.btnPresetOrange.setOnClickListener { applyColor(5, 25, 100, 255, 50, 255, "Orange") }
        binding.btnPresetYellow.setOnClickListener { applyColor(25, 45, 100, 255, 50, 255, "Yellow") }
        binding.btnPresetWhite.setOnClickListener { applyColor(0, 179, 0, 30, 200, 255, "White/bright") }
        binding.btnPresetWide.setOnClickListener { applyColor(0, 179, 50, 255, 50, 255, "Wide (any)") }

        // Hue
        binding.seekHueMin.progress = s.hueMin
        binding.seekHueMax.progress = s.hueMax
        binding.seekHueMin.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seek: SeekBar?, value: Int, fromUser: Boolean) {
                if (!fromUser) return; s.hueMin = value; refreshColorUI()
            }
            override fun onStartTrackingTouch(seek: SeekBar?) {}
            override fun onStopTrackingTouch(seek: SeekBar?) {}
        })
        binding.seekHueMax.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seek: SeekBar?, value: Int, fromUser: Boolean) {
                if (!fromUser) return; s.hueMax = value; refreshColorUI()
            }
            override fun onStartTrackingTouch(seek: SeekBar?) {}
            override fun onStopTrackingTouch(seek: SeekBar?) {}
        })

        // Saturation
        binding.seekSatMin.progress = s.satMin / 2
        binding.seekSatMax.progress = s.satMax / 2
        binding.seekSatMin.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seek: SeekBar?, value: Int, fromUser: Boolean) {
                if (!fromUser) return; s.satMin = value * 2; refreshColorUI()
            }
            override fun onStartTrackingTouch(seek: SeekBar?) {}
            override fun onStopTrackingTouch(seek: SeekBar?) {}
        })
        binding.seekSatMax.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seek: SeekBar?, value: Int, fromUser: Boolean) {
                if (!fromUser) return; s.satMax = value * 2; refreshColorUI()
            }
            override fun onStartTrackingTouch(seek: SeekBar?) {}
            override fun onStopTrackingTouch(seek: SeekBar?) {}
        })

        // Brightness
        binding.seekValMin.progress = s.valMin / 2
        binding.seekValMax.progress = s.valMax / 2
        binding.seekValMin.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seek: SeekBar?, value: Int, fromUser: Boolean) {
                if (!fromUser) return; s.valMin = value * 2; refreshColorUI()
            }
            override fun onStartTrackingTouch(seek: SeekBar?) {}
            override fun onStopTrackingTouch(seek: SeekBar?) {}
        })
        binding.seekValMax.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seek: SeekBar?, value: Int, fromUser: Boolean) {
                if (!fromUser) return; s.valMax = value * 2; refreshColorUI()
            }
            override fun onStartTrackingTouch(seek: SeekBar?) {}
            override fun onStopTrackingTouch(seek: SeekBar?) {}
        })

        refreshColorUI()
    }

    private fun applyColor(hMin: Int, hMax: Int, sMin: Int, sMax: Int, vMin: Int, vMax: Int, name: String) {
        s.hueMin = hMin; s.hueMax = hMax
        s.satMin = sMin; s.satMax = sMax
        s.valMin = vMin; s.valMax = vMax
        refreshColorUI()
        binding.seekHueMin.progress = hMin; binding.seekHueMax.progress = hMax
        binding.seekSatMin.progress = sMin / 2; binding.seekSatMax.progress = sMax / 2
        binding.seekValMin.progress = vMin / 2; binding.seekValMax.progress = vMax / 2
        Toast.makeText(this, "Color: $name", Toast.LENGTH_SHORT).show()
    }

    private fun setupScanRegion() {
        val wp = ((s.scanWidth - 50) / 1030f * 100).toInt().coerceIn(0, 100)
        binding.seekScanWidth.progress = wp
        binding.textScanWidthValue.text = "W: ${s.scanWidth}px"
        binding.seekScanWidth.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seek: SeekBar?, value: Int, fromUser: Boolean) {
                if (!fromUser) return; s.scanWidth = 50 + (value * 10.3).toInt()
                binding.textScanWidthValue.text = "W: ${s.scanWidth}px"
            }
            override fun onStartTrackingTouch(seek: SeekBar?) {}
            override fun onStopTrackingTouch(seek: SeekBar?) {}
        })

        val hp = ((s.scanHeight - 50) / 2350f * 100).toInt().coerceIn(0, 100)
        binding.seekScanHeight.progress = hp
        binding.textScanHeightValue.text = "H: ${s.scanHeight}px"
        binding.seekScanHeight.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seek: SeekBar?, value: Int, fromUser: Boolean) {
                if (!fromUser) return; s.scanHeight = 50 + (value * 23.5).toInt()
                binding.textScanHeightValue.text = "H: ${s.scanHeight}px"
            }
            override fun onStartTrackingTouch(seek: SeekBar?) {}
            override fun onStopTrackingTouch(seek: SeekBar?) {}
        })
    }

    private fun setupAimOffset() {
        binding.seekAimOffset.progress = (s.aimOffsetY + 50).coerceIn(0, 100)
        binding.textAimOffsetValue.text = "Offset: ${s.aimOffsetY}px"
        binding.seekAimOffset.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seek: SeekBar?, value: Int, fromUser: Boolean) {
                if (!fromUser) return; s.aimOffsetY = value - 50
                binding.textAimOffsetValue.text = "Offset: ${s.aimOffsetY}px"
            }
            override fun onStartTrackingTouch(seek: SeekBar?) {}
            override fun onStopTrackingTouch(seek: SeekBar?) {}
        })
    }

    private fun setupSmoothing() {
        val cur = (s.aimSmoothing * 100).toInt()
        binding.seekSmoothing.progress = cur
        binding.textSmoothingValue.text = "Smooth: ${cur}%"
        binding.seekSmoothing.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seek: SeekBar?, value: Int, fromUser: Boolean) {
                if (!fromUser) return; s.aimSmoothing = value / 100f
                binding.textSmoothingValue.text = "Smooth: ${value}%"
            }
            override fun onStartTrackingTouch(seek: SeekBar?) {}
            override fun onStopTrackingTouch(seek: SeekBar?) {}
        })
    }

    private fun setupCrosshair() {
        binding.switchCrosshairVisible.isChecked = s.crosshairVisible
        binding.switchCrosshairVisible.setOnCheckedChangeListener { _, v -> s.crosshairVisible = v }

        binding.switchDragToCrosshair.isChecked = s.dragToCrosshair
        binding.switchDragToCrosshair.setOnCheckedChangeListener { _, v -> s.dragToCrosshair = v }

        binding.switchScanRing.isChecked = s.scanRingVisible
        binding.switchScanRing.setOnCheckedChangeListener { _, v -> s.scanRingVisible = v }

        binding.seekCrosshairSize.progress = s.crosshairSize - 12
        binding.textCrosshairSizeValue.text = "Size: ${s.crosshairSize}px"
        binding.seekCrosshairSize.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seek: SeekBar?, value: Int, fromUser: Boolean) {
                if (!fromUser) return; s.crosshairSize = value + 12
                binding.textCrosshairSizeValue.text = "Size: ${s.crosshairSize}px"
            }
            override fun onStartTrackingTouch(seek: SeekBar?) {}
            override fun onStopTrackingTouch(seek: SeekBar?) {}
        })

        val styles = arrayOf("Dot", "Cross (+)", "Crosshair (circle)")
        binding.seekCrosshairStyle.progress = s.crosshairStyle
        binding.textCrosshairStyleValue.text = "Style: ${styles[s.crosshairStyle]}"
        binding.seekCrosshairStyle.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seek: SeekBar?, value: Int, fromUser: Boolean) {
                if (!fromUser) return; s.crosshairStyle = value
                binding.textCrosshairStyleValue.text = "Style: ${styles[value]}"
            }
            override fun onStartTrackingTouch(seek: SeekBar?) {}
            override fun onStopTrackingTouch(seek: SeekBar?) {}
        })

        binding.btnColorCyan.setOnClickListener { s.crosshairColor = 0xFF00E5FF.toInt(); toast("Crosshair: Cyan") }
        binding.btnColorRed.setOnClickListener { s.crosshairColor = 0xFFFF1744.toInt(); toast("Crosshair: Red") }
        binding.btnColorGreen.setOnClickListener { s.crosshairColor = 0xFF00E676.toInt(); toast("Crosshair: Green") }
        binding.btnColorWhite.setOnClickListener { s.crosshairColor = 0xFFFFFFFF.toInt(); toast("Crosshair: White") }
        binding.btnColorYellow.setOnClickListener { s.crosshairColor = 0xFFFFEA00.toInt(); toast("Crosshair: Yellow") }
    }

    private fun setupAutoFire() {
        binding.switchAutoFire.isChecked = s.autoFireEnabled
        binding.switchAutoFire.setOnCheckedChangeListener { _, v ->
            s.autoFireEnabled = v
            toast(if (v) "Auto-fire ON" else "Auto-fire OFF")
        }
    }

    private fun resetAll() {
        s.sensitivity = 5; s.detectionSpeedMs = 100L
        s.hueMin = 0; s.hueMax = 10; s.satMin = 120; s.satMax = 255; s.valMin = 0; s.valMax = 255
        s.scanWidth = 300; s.scanHeight = 300; s.aimOffsetY = -15; s.aimSmoothing = 0.3f
        s.autoFireEnabled = false
        s.crosshairSize = 32; s.crosshairStyle = 2; s.crosshairColor = 0xFF00E5FF.toInt()
        s.dragToCrosshair = true; s.scanRingVisible = true; s.crosshairVisible = true
        s.crosshairX = -1; s.crosshairY = -1
        recreate()
        toast("Reset to defaults")
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}