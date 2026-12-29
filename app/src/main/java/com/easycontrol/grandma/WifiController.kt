package com.easycontrol.grandma

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiConfiguration
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.net.wifi.WifiNetworkSpecifier
import android.net.wifi.WifiNetworkSuggestion
import android.os.Build
import android.provider.Settings

data class WifiState(
    val isConnected: Boolean,
    val ssid: String?
)

enum class RangeCheckResult {
    IN_RANGE,
    TOO_WEAK,
    OUT_OF_RANGE,
    UNKNOWN
}

/**
 * Handles real Android Wi-Fi status monitoring, Connect/Disconnect system controls,
 * and one-tap switching between configured room Wi-Fi networks using supported APIs.
 */
class WifiController(
    private val context: Context,
    private val onStateChanged: (WifiState) -> Unit
) {

    private val appContext = context.applicationContext
    private val wifiManager = appContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val devicePolicyManager =
        appContext.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager

    fun isDeviceOwner(): Boolean {
        return try {
            devicePolicyManager.isDeviceOwnerApp(appContext.packageName)
        } catch (_: Exception) {
            false
        }
    }

    private var statusCallback: ConnectivityManager.NetworkCallback? = null
    private var requestedNetworkCallback: ConnectivityManager.NetworkCallback? = null

    fun startMonitoring() {
        stopMonitoring()

        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()

        val callback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            object : ConnectivityManager.NetworkCallback(FLAG_INCLUDE_LOCATION_INFO) {
                override fun onAvailable(network: Network) {
                    emitCurrentState()
                }

                override fun onCapabilitiesChanged(
                    network: Network,
                    capabilities: NetworkCapabilities
                ) {
                    val info = capabilities.transportInfo as? WifiInfo
                    onStateChanged(WifiState(true, cleanSsid(info?.ssid)))
                }

                override fun onLost(network: Network) {
                    emitCurrentState()
                }
            }
        } else {
            object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    emitCurrentState()
                }

                override fun onCapabilitiesChanged(
                    network: Network,
                    capabilities: NetworkCapabilities
                ) {
                    emitCurrentState()
                }

                override fun onLost(network: Network) {
                    emitCurrentState()
                }
            }
        }

        statusCallback = callback
        try {
            connectivityManager.registerNetworkCallback(request, callback)
        } catch (_: SecurityException) {
            // Fall back to polling current state if callback registration is restricted.
        }
        emitCurrentState()
    }

    fun stopMonitoring() {
        statusCallback?.let {
            try {
                connectivityManager.unregisterNetworkCallback(it)
            } catch (_: Exception) {
            }
        }
        statusCallback = null
    }

    fun releaseRequestedNetwork() {
        requestedNetworkCallback?.let {
            try {
                connectivityManager.unregisterNetworkCallback(it)
            } catch (_: Exception) {
            }
        }
        requestedNetworkCallback = null
    }

    fun isWifiConnected(): Boolean {
        val activeNetwork = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork) ?: return false
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    @Suppress("DEPRECATION")
    fun getCurrentWifiState(): WifiState {
        val connected = isWifiConnected()
        if (!connected) return WifiState(false, null)

        val ssidFromCapabilities = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val activeNetwork = connectivityManager.activeNetwork
            val caps = activeNetwork?.let { connectivityManager.getNetworkCapabilities(it) }
            val info = caps?.transportInfo as? WifiInfo
            cleanSsid(info?.ssid)
        } else {
            null
        }

        val ssid = ssidFromCapabilities ?: try {
            cleanSsid(wifiManager.connectionInfo?.ssid)
        } catch (_: SecurityException) {
            null
        }

        return WifiState(true, ssid)
    }

    fun emitCurrentState() {
        onStateChanged(getCurrentWifiState())
    }

    /**
     * Toggles Wi-Fi using supported Android system controls.
     * Android 10+ restricts direct Wi-Fi toggling, so the official system Wi-Fi panel is opened.
     */
    @Suppress("DEPRECATION")
    fun toggleWifi(activityContext: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !isDeviceOwner()) {
            openSystemWifiPanel(activityContext)
            true
        } else {
            try {
                val targetEnabled = !wifiManager.isWifiEnabled
                val result = wifiManager.setWifiEnabled(targetEnabled)
                if (!result) {
                    openSystemWifiSettings(activityContext)
                }
                result
            } catch (_: Exception) {
                openSystemWifiSettings(activityContext)
                false
            }
        }
    }

    /**
     * Checks whether the target Wi-Fi network is currently in range with strong enough signal
     * before attempting to connect. Uses actual system scan results only.
     */
    @Suppress("DEPRECATION")
    fun checkNetworkInRange(ssid: String, minRssiDbm: Int = MIN_CONNECT_RSSI_DBM): RangeCheckResult {
        return try {
            // Best-effort refresh (may be throttled by Android 9+).
            wifiManager.startScan()
            val results = wifiManager.scanResults ?: return RangeCheckResult.UNKNOWN
            if (results.isEmpty()) return RangeCheckResult.UNKNOWN

            val matching = results.filter {
                cleanSsid(it.SSID)?.equals(ssid, ignoreCase = true) == true
            }
            if (matching.isEmpty()) return RangeCheckResult.OUT_OF_RANGE

            val strongestRssi = matching.maxOf { it.level }
            if (strongestRssi >= minRssiDbm) {
                RangeCheckResult.IN_RANGE
            } else {
                RangeCheckResult.TOO_WEAK
            }
        } catch (_: SecurityException) {
            RangeCheckResult.UNKNOWN
        } catch (_: Exception) {
            RangeCheckResult.UNKNOWN
        }
    }

    /**
     * Connects to the specified room Wi-Fi network using supported Android APIs.
     */
    fun connectToNetwork(
        ssid: String,
        password: String,
        onConnected: () -> Unit,
        onUnavailable: () -> Unit
    ) {
        // In Device Owner mode (or on Android 9 and below), switch silently with no pop-up.
        if (isDeviceOwner() || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            connectLegacyWifi(ssid, password, onConnected, onUnavailable)
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            registerNetworkSuggestion(ssid, password)
            releaseRequestedNetwork()

            val specifier = WifiNetworkSpecifier.Builder()
                .setSsid(ssid)
                .setWpa2Passphrase(password)
                .build()

            val request = NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .setNetworkSpecifier(specifier)
                .build()

            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    try {
                        connectivityManager.bindProcessToNetwork(network)
                    } catch (_: Exception) {
                    }
                    onConnected()
                }

                override fun onUnavailable() {
                    onUnavailable()
                }
            }

            requestedNetworkCallback = callback
            try {
                connectivityManager.requestNetwork(request, callback)
            } catch (_: Exception) {
                onUnavailable()
            }
        } else {
            connectLegacyWifi(ssid, password, onConnected, onUnavailable)
        }
    }

    private fun registerNetworkSuggestion(ssid: String, password: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        try {
            val suggestion = WifiNetworkSuggestion.Builder()
                .setSsid(ssid)
                .setWpa2Passphrase(password)
                .setIsAppInteractionRequired(false)
                .build()
            wifiManager.addNetworkSuggestions(listOf(suggestion))
        } catch (_: Exception) {
        }
    }

    @Suppress("DEPRECATION")
    private fun connectLegacyWifi(
        ssid: String,
        password: String,
        onConnected: () -> Unit,
        onUnavailable: () -> Unit
    ) {
        try {
            if (!wifiManager.isWifiEnabled) {
                wifiManager.isWifiEnabled = true
            }
            val quotedSsid = "\"$ssid\""
            val existing = wifiManager.configuredNetworks?.firstOrNull { it.SSID == quotedSsid }

            val networkId = if (existing != null) {
                existing.networkId
            } else {
                val config = WifiConfiguration().apply {
                    SSID = quotedSsid
                    preSharedKey = "\"$password\""
                }
                wifiManager.addNetwork(config)
            }

            if (networkId != -1) {
                wifiManager.disconnect()
                val enabled = wifiManager.enableNetwork(networkId, true)
                wifiManager.reconnect()
                if (enabled) {
                    onConnected()
                } else {
                    onUnavailable()
                }
            } else {
                onUnavailable()
            }
        } catch (_: Exception) {
            onUnavailable()
        }
    }

    fun openSystemWifiPanel(activityContext: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Intent(Settings.Panel.ACTION_WIFI)
        } else {
            Intent(Settings.ACTION_WIFI_SETTINGS)
        }
        try {
            activityContext.startActivity(intent)
        } catch (_: Exception) {
            openSystemWifiSettings(activityContext)
        }
    }

    fun openSystemWifiSettings(activityContext: Context) {
        try {
            activityContext.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
        } catch (_: Exception) {
        }
    }

    private fun cleanSsid(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val trimmed = raw.removePrefix("\"").removeSuffix("\"").trim()
        return if (trimmed.isEmpty() || trimmed.equals("<unknown ssid>", ignoreCase = true)) {
            null
        } else {
            trimmed
        }
    }

    companion object {
        // -75 dBm is a reliable, usable Wi-Fi range threshold.
        const val MIN_CONNECT_RSSI_DBM = -75
    }
}
