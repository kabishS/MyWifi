package com.easycontrol.grandma

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.net.wifi.WifiConfiguration
import android.net.wifi.WifiManager
import android.net.wifi.WifiNetworkSuggestion
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.easycontrol.grandma.databinding.ActivityMainBinding
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import kotlin.math.abs

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var brightnessController: BrightnessController
    private var pendingBrightnessPercent: Int? = null

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchQrScanner()
        } else {
            Toast.makeText(this, R.string.camera_permission_needed, Toast.LENGTH_SHORT).show()
        }
    }

    private val qrScanLauncher = registerForActivityResult(ScanContract()) { result ->
        val raw = result.contents ?: return@registerForActivityResult
        handleScannedQr(raw)
    }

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
            startQrScanWithPermission()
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

    private fun startQrScanWithPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            == PackageManager.PERMISSION_GRANTED
        ) {
            launchQrScanner()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun launchQrScanner() {
        val options = ScanOptions().apply {
            setDesiredBarcodeFormats(ScanOptions.QR_CODE)
            setPrompt(getString(R.string.qr_prompt))
            setBeepEnabled(true)
            setOrientationLocked(true)
        }
        qrScanLauncher.launch(options)
    }

    private fun handleScannedQr(raw: String) {
        val parsed = parseWifiQr(raw)
        if (parsed == null) {
            Toast.makeText(this, R.string.qr_not_wifi, Toast.LENGTH_SHORT).show()
            return
        }

        Toast.makeText(this, getString(R.string.qr_connecting, parsed.ssid), Toast.LENGTH_SHORT)
            .show()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // Official Android 11+ system sheet that permanently saves a full-internet Wi-Fi network.
            val builder = WifiNetworkSuggestion.Builder()
                .setSsid(parsed.ssid)
                .setIsHiddenSsid(parsed.hidden)
            if (parsed.password.isNotEmpty() && !parsed.authType.equals("nopass", true)) {
                builder.setWpa2Passphrase(parsed.password)
            }
            val list = arrayListOf(builder.build())
            val intent = Intent(Settings.ACTION_WIFI_ADD_NETWORKS).apply {
                putParcelableArrayListExtra(Settings.EXTRA_WIFI_NETWORK_LIST, list)
            }
            try {
                startActivity(intent)
            } catch (_: Exception) {
                openWifiPanel()
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val wifiManager = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val builder = WifiNetworkSuggestion.Builder()
                .setSsid(parsed.ssid)
                .setIsHiddenSsid(parsed.hidden)
            if (parsed.password.isNotEmpty() && !parsed.authType.equals("nopass", true)) {
                builder.setWpa2Passphrase(parsed.password)
            }
            try {
                wifiManager.addNetworkSuggestions(listOf(builder.build()))
            } catch (_: Exception) {
            }
            openWifiPanel()
        } else {
            connectLegacyWifi(parsed)
        }
    }

    @Suppress("DEPRECATION")
    private fun connectLegacyWifi(wifi: ScannedWifi) {
        try {
            val wifiManager = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            if (!wifiManager.isWifiEnabled) {
                wifiManager.isWifiEnabled = true
            }
            val config = WifiConfiguration().apply {
                SSID = "\"${wifi.ssid}\""
                hiddenSSID = wifi.hidden
                if (wifi.password.isNotEmpty() && !wifi.authType.equals("nopass", true)) {
                    preSharedKey = "\"${wifi.password}\""
                } else {
                    allowedKeyManagement.set(WifiConfiguration.KeyMgmt.NONE)
                }
            }
            val netId = wifiManager.addNetwork(config)
            if (netId != -1) {
                wifiManager.disconnect()
                wifiManager.enableNetwork(netId, true)
                wifiManager.reconnect()
            } else {
                openWifiPanel()
            }
        } catch (_: Exception) {
            openWifiPanel()
        }
    }

    private fun openWifiPanel() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Intent(Settings.Panel.ACTION_WIFI)
        } else {
            Intent(Settings.ACTION_WIFI_SETTINGS)
        }
        try {
            startActivity(intent)
        } catch (_: Exception) {
        }
    }

    private data class ScannedWifi(
        val ssid: String,
        val password: String,
        val authType: String,
        val hidden: Boolean
    )

    private fun parseWifiQr(raw: String): ScannedWifi? {
        if (!raw.startsWith("WIFI:", ignoreCase = true)) return null
        val body = raw.substring(5)

        var ssid = ""
        var password = ""
        var authType = "WPA"
        var hidden = false

        val parts = splitUnescapedSemicolons(body)
        for (part in parts) {
            if (part.isEmpty()) continue
            val colonIdx = part.indexOf(':')
            if (colonIdx <= 0) continue
            val key = part.substring(0, colonIdx).uppercase()
            val value = unescapeQrValue(part.substring(colonIdx + 1))
            when (key) {
                "S" -> ssid = value
                "P" -> password = value
                "T" -> authType = value
                "H" -> hidden = value.equals("true", ignoreCase = true)
            }
        }

        return if (ssid.isNotEmpty()) ScannedWifi(ssid, password, authType, hidden) else null
    }

    private fun splitUnescapedSemicolons(input: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var escaped = false
        for (ch in input) {
            if (escaped) {
                current.append(ch)
                escaped = false
            } else if (ch == '\\') {
                current.append(ch)
                escaped = true
            } else if (ch == ';') {
                result.add(current.toString())
                current.setLength(0)
            } else {
                current.append(ch)
            }
        }
        if (current.isNotEmpty()) {
            result.add(current.toString())
        }
        return result
    }

    private fun unescapeQrValue(value: String): String {
        val sb = StringBuilder()
        var escaped = false
        for (ch in value) {
            if (escaped) {
                sb.append(ch)
                escaped = false
            } else if (ch == '\\') {
                escaped = true
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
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
