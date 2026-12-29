package com.easycontrol.grandma

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.easycontrol.grandma.databinding.ActivityMainBinding
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlin.math.abs

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var brightnessController: BrightnessController
    private var pendingBrightnessPercent: Int? = null

    private val writeSettingsLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        val pending = pendingBrightnessPercent
        pendingBrightnessPercent = null
        if (pending != null && brightnessController.canWriteSettings()) {
            applyBrightness(pending)
        } else {
            updateBrightnessUi(brightnessController.getCurrentBrightnessPercent())
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        brightnessController = BrightnessController(this) { percent ->
            runOnUiThread { updateBrightnessUi(percent) }
        }

        binding.btnOpenWifi.setOnClickListener { view ->
            vibrate(view)
            openWifiScanner()
        }

        binding.btnBrightnessLow.setOnClickListener { view ->
            vibrate(view)
            applyBrightness(BrightnessController.LEVEL_LOW_PERCENT)
        }

        binding.btnBrightnessMedium.setOnClickListener { view ->
            vibrate(view)
            applyBrightness(BrightnessController.LEVEL_MEDIUM_PERCENT)
        }

        binding.btnBrightnessHigh.setOnClickListener { view ->
            vibrate(view)
            applyBrightness(BrightnessController.LEVEL_HIGH_PERCENT)
        }

        updateBrightnessUi(brightnessController.getCurrentBrightnessPercent())
    }

    override fun onStart() {
        super.onStart()
        brightnessController.startObserving()
    }

    override fun onStop() {
        super.onStop()
        brightnessController.stopObserving()
    }

    private fun openWifiScanner() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Intent(Settings.Panel.ACTION_WIFI)
        } else {
            Intent(Settings.ACTION_WIFI_SETTINGS)
        }
        try {
            startActivity(intent)
        } catch (_: Exception) {
            try {
                startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
            } catch (_: Exception) {
            }
        }
    }

    private fun applyBrightness(percent: Int) {
        if (!brightnessController.canWriteSettings()) {
            pendingBrightnessPercent = percent
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.perm_brightness_title)
                .setMessage(R.string.perm_brightness_message)
                .setPositiveButton(R.string.perm_open_settings) { _, _ ->
                    val intent = Intent(
                        Settings.ACTION_MANAGE_WRITE_SETTINGS,
                        Uri.parse("package:$packageName")
                    )
                    writeSettingsLauncher.launch(intent)
                }
                .setNegativeButton(R.string.cancel) { _, _ ->
                    pendingBrightnessPercent = null
                }
                .show()
            return
        }
        brightnessController.setBrightnessPercent(this, percent)
    }

    private fun updateBrightnessUi(percent: Int) {
        binding.tvBrightnessPercent.text = getString(R.string.brightness_current_format, percent)

        val lowDiff = abs(percent - BrightnessController.LEVEL_LOW_PERCENT)
        val medDiff = abs(percent - BrightnessController.LEVEL_MEDIUM_PERCENT)
        val highDiff = abs(percent - BrightnessController.LEVEL_HIGH_PERCENT)

        val closest = when {
            lowDiff <= medDiff && lowDiff <= highDiff -> 1
            medDiff <= highDiff -> 5
            else -> 10
        }

        styleBrightnessButton(
            binding.btnBrightnessLow,
            binding.tvLowNum,
            binding.tvLowLabel,
            selected = closest == 1
        )
        styleBrightnessButton(
            binding.btnBrightnessMedium,
            binding.tvMedNum,
            binding.tvMedLabel,
            selected = closest == 5
        )
        styleBrightnessButton(
            binding.btnBrightnessHigh,
            binding.tvHighNum,
            binding.tvHighLabel,
            selected = closest == 10
        )
    }

    private fun styleBrightnessButton(
        card: MaterialCardView,
        numView: TextView,
        labelView: TextView,
        selected: Boolean
    ) {
        if (selected) {
            card.setCardBackgroundColor(ContextCompat.getColor(this, R.color.royal_blue))
            card.strokeColor = ContextCompat.getColor(this, R.color.royal_blue_dark)
            numView.setTextColor(ContextCompat.getColor(this, R.color.text_on_primary))
            labelView.setTextColor(ContextCompat.getColor(this, R.color.royal_blue_soft))
        } else {
            card.setCardBackgroundColor(ContextCompat.getColor(this, R.color.royal_blue_soft))
            card.strokeColor = ContextCompat.getColor(this, R.color.royal_blue_border)
            numView.setTextColor(ContextCompat.getColor(this, R.color.royal_blue_dark))
            labelView.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
        }
    }

    private fun vibrate(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }
}
