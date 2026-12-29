package com.easycontrol.grandma

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.net.Uri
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
import com.easycontrol.grandma.databinding.DialogFamilySetupBinding
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlin.math.abs

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var credentialStore: WifiCredentialStore
    private lateinit var wifiController: WifiController
    private lateinit var speedMonitor: WifiSpeedMonitor
    private lateinit var brightnessController: BrightnessController

    private var pendingBrightnessPercent: Int? = null

    private val wifiPermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        wifiController.emitCurrentState()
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

        credentialStore = WifiCredentialStore(this)

        wifiController = WifiController(this) { state ->
            runOnUiThread { updateWifiUi(state) }
        }

        speedMonitor = WifiSpeedMonitor(
            isWifiConnected = { wifiController.isWifiConnected() },
            onSpeedUpdated = { downloadMbps, uploadMbps ->
                runOnUiThread {
                    binding.tvDownloadSpeed.text = getString(R.string.speed_format, downloadMbps)
                    binding.tvUploadSpeed.text = getString(R.string.speed_format, uploadMbps)
                }
            }
        )

        brightnessController = BrightnessController(this) { percent ->
            runOnUiThread { updateBrightnessUi(percent) }
        }

        setupClickListeners()
        requestWifiPermissionsIfNeeded()
        updateBrightnessUi(brightnessController.getCurrentBrightnessPercent())
        updateWifiUi(wifiController.getCurrentWifiState())
    }

    override fun onStart() {
        super.onStart()
        wifiController.startMonitoring()
        speedMonitor.start()
        brightnessController.startObserving()
    }

    override fun onStop() {
        super.onStop()
        wifiController.stopMonitoring()
        speedMonitor.stop()
        brightnessController.stopObserving()
    }

    override fun onDestroy() {
        super.onDestroy()
        wifiController.releaseRequestedNetwork()
    }

    private fun setupClickListeners() {
        binding.btnFamilySetup.setOnClickListener { view ->
            vibrate(view)
            showFamilySetupDialog()
        }

        binding.btnToggleWifi.setOnClickListener { view ->
            vibrate(view)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                Toast.makeText(this, R.string.wifi_opening_panel_toast, Toast.LENGTH_SHORT).show()
            }
            wifiController.toggleWifi(this)
            wifiController.emitCurrentState()
        }

        binding.cardRoom1.setOnClickListener { view ->
            vibrate(view)
            connectToRoom(BuildConfig.SSID_ROOM_1)
        }

        binding.cardRoom2.setOnClickListener { view ->
            vibrate(view)
            connectToRoom(BuildConfig.SSID_ROOM_2)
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
    }

    private fun connectToRoom(ssid: String) {
        // 1. Check Wi-Fi range first before attempting to connect.
        when (wifiController.checkNetworkInRange(ssid)) {
            RangeCheckResult.OUT_OF_RANGE -> {
                Toast.makeText(
                    this,
                    getString(R.string.wifi_out_of_range_toast, ssid),
                    Toast.LENGTH_SHORT
                ).show()
                return
            }
            RangeCheckResult.TOO_WEAK -> {
                Toast.makeText(
                    this,
                    getString(R.string.wifi_weak_signal_toast, ssid),
                    Toast.LENGTH_SHORT
                ).show()
                return
            }
            RangeCheckResult.IN_RANGE, RangeCheckResult.UNKNOWN -> Unit
        }

        // 2. Get saved/preconfigured password (never displayed openly).
        val password = credentialStore.getPasswordForSsid(ssid)
        if (password.isNullOrEmpty()) {
            MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.wifi_missing_password_title, ssid))
                .setMessage(R.string.wifi_missing_password_message)
                .setPositiveButton(R.string.setup_open_wifi_settings) { _, _ ->
                    wifiController.openSystemWifiPanel(this)
                }
                .setNeutralButton(R.string.setup_title) { _, _ ->
                    showFamilySetupDialog()
                }
                .setNegativeButton(R.string.setup_cancel, null)
                .show()
            return
        }

        Toast.makeText(this, getString(R.string.wifi_connecting_toast, ssid), Toast.LENGTH_SHORT)
            .show()

        wifiController.connectToNetwork(
            ssid = ssid,
            password = password,
            onConnected = {
                runOnUiThread {
                    Toast.makeText(
                        this,
                        getString(R.string.wifi_connected_to_toast, ssid),
                        Toast.LENGTH_SHORT
                    ).show()
                    wifiController.emitCurrentState()
                }
            },
            onUnavailable = {
                runOnUiThread {
                    Toast.makeText(
                        this,
                        getString(R.string.wifi_out_of_range_toast, ssid),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        )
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
                .setNegativeButton(R.string.setup_cancel) { _, _ ->
                    pendingBrightnessPercent = null
                }
                .show()
            return
        }
        brightnessController.setBrightnessPercent(this, percent)
    }

    private fun updateWifiUi(state: WifiState) {
        val statusBg = binding.statusIconBg.background.mutate()
        if (state.isConnected) {
            if (statusBg is GradientDrawable) {
                statusBg.setColor(ContextCompat.getColor(this, R.color.status_connected))
            }
            binding.ivWifiStatusIcon.setImageResource(R.drawable.ic_wifi_on)
            binding.tvWifiStatus.text = getString(R.string.wifi_connected)
            binding.tvWifiStatus.setTextColor(
                ContextCompat.getColor(this, R.color.status_connected)
            )
            binding.tvWifiNetworkName.text = state.ssid ?: getString(R.string.wifi_connected_generic)
            binding.tvWifiNetworkName.visibility = View.VISIBLE

            binding.btnToggleWifi.text = getString(R.string.btn_disconnect_wifi)
            binding.btnToggleWifi.setIconResource(R.drawable.ic_wifi_off)
            binding.btnToggleWifi.backgroundTintList = ColorStateList.valueOf(
                ContextCompat.getColor(this, R.color.status_disconnected)
            )
        } else {
            if (statusBg is GradientDrawable) {
                statusBg.setColor(ContextCompat.getColor(this, R.color.status_disconnected))
            }
            binding.ivWifiStatusIcon.setImageResource(R.drawable.ic_wifi_off)
            binding.tvWifiStatus.text = getString(R.string.wifi_disconnected)
            binding.tvWifiStatus.setTextColor(
                ContextCompat.getColor(this, R.color.status_disconnected)
            )
            binding.tvWifiNetworkName.visibility = View.GONE

            binding.btnToggleWifi.text = getString(R.string.btn_connect_wifi)
            binding.btnToggleWifi.setIconResource(R.drawable.ic_wifi_on)
            binding.btnToggleWifi.backgroundTintList = ColorStateList.valueOf(
                ContextCompat.getColor(this, R.color.royal_blue)
            )

            binding.tvDownloadSpeed.text = getString(R.string.speed_zero)
            binding.tvUploadSpeed.text = getString(R.string.speed_zero)
        }

        val isRoom1Active = state.isConnected &&
            state.ssid.equals(BuildConfig.SSID_ROOM_1, ignoreCase = true)
        val isRoom2Active = state.isConnected &&
            state.ssid.equals(BuildConfig.SSID_ROOM_2, ignoreCase = true)

        styleRoomCard(
            card = binding.cardRoom1,
            checkIcon = binding.ivRoom1Check,
            isActive = isRoom1Active
        )
        styleRoomCard(
            card = binding.cardRoom2,
            checkIcon = binding.ivRoom2Check,
            isActive = isRoom2Active
        )
    }

    private fun styleRoomCard(
        card: MaterialCardView,
        checkIcon: View,
        isActive: Boolean
    ) {
        if (isActive) {
            card.setCardBackgroundColor(ContextCompat.getColor(this, R.color.status_connected_bg))
            card.strokeColor = ContextCompat.getColor(this, R.color.status_connected)
            checkIcon.visibility = View.VISIBLE
        } else {
            card.setCardBackgroundColor(ContextCompat.getColor(this, R.color.bg_card))
            card.strokeColor = ContextCompat.getColor(this, R.color.royal_blue_border)
            checkIcon.visibility = View.GONE
        }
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

    private fun showFamilySetupDialog() {
        val dialogBinding = DialogFamilySetupBinding.inflate(layoutInflater)
        dialogBinding.tvSetupStatus.text = if (credentialStore.hasAnyPassword()) {
            getString(R.string.setup_saved_status)
        } else {
            getString(R.string.setup_not_saved_status)
        }

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.setup_title)
            .setView(dialogBinding.root)
            .setPositiveButton(R.string.setup_save) { _, _ ->
                val entered = dialogBinding.etWifiPassword.text?.toString().orEmpty()
                if (entered.isBlank()) {
                    Toast.makeText(this, R.string.setup_empty_toast, Toast.LENGTH_SHORT).show()
                } else {
                    credentialStore.saveSharedPassword(entered)
                    Toast.makeText(this, R.string.setup_saved_toast, Toast.LENGTH_SHORT).show()
                }
            }
            .setNeutralButton(R.string.setup_clear) { _, _ ->
                credentialStore.clearSavedPassword()
                Toast.makeText(this, R.string.setup_cleared_toast, Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(R.string.setup_cancel, null)
            .create()

        dialogBinding.btnOpenSystemWifi.setOnClickListener {
            dialog.dismiss()
            wifiController.openSystemWifiSettings(this)
        }

        dialog.show()
    }

    private fun requestWifiPermissionsIfNeeded() {
        val needed = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.NEARBY_WIFI_DEVICES)
            != PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.NEARBY_WIFI_DEVICES)
        }
        if (needed.isNotEmpty()) {
            wifiPermissionsLauncher.launch(needed.toTypedArray())
        }
    }

    private fun vibrate(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }
}
