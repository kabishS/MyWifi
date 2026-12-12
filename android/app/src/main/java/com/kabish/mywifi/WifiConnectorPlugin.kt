package com.kabish.mywifi

import android.Manifest
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiConfiguration
import android.net.wifi.WifiManager
import android.net.wifi.WifiNetworkSpecifier
import android.os.Build
import androidx.annotation.RequiresApi
import com.getcapacitor.JSObject
import com.getcapacitor.PermissionState
import com.getcapacitor.Plugin
import com.getcapacitor.PluginCall
import com.getcapacitor.PluginMethod
import com.getcapacitor.annotation.CapacitorPlugin
import com.getcapacitor.annotation.Permission
import com.getcapacitor.annotation.PermissionCallback
import java.util.concurrent.atomic.AtomicBoolean

@CapacitorPlugin(
    name = "WifiConnector",
    permissions = [
        Permission(
            alias = "location",
            strings = [Manifest.permission.ACCESS_FINE_LOCATION]
        ),
        Permission(
            alias = "nearbyWifi",
            strings = [Manifest.permission.NEARBY_WIFI_DEVICES]
        )
    ]
)
class WifiConnectorPlugin : Plugin() {

    private var activeCallback: ConnectivityManager.NetworkCallback? = null

    @PluginMethod
    fun connect(call: PluginCall) {
        val ssid = call.getString("ssid")?.trim().orEmpty()
        val password = call.getString("password") ?: ""

        if (ssid.isEmpty()) {
            call.reject("Wi-Fi name (SSID) is required.")
            return
        }

        val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        if (wifiManager == null) {
            call.reject("Wi-Fi service is unavailable on this device.")
            return
        }

        if (!wifiManager.isWifiEnabled) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                @Suppress("DEPRECATION")
                wifiManager.isWifiEnabled = true
            } else {
                call.resolve(
                    JSObject().apply {
                        put("connected", false)
                        put("wifiDisabled", true)
                        put("message", "Wi-Fi is turned off. Please turn on Wi-Fi and try again.")
                    }
                )
                return
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (getPermissionState("nearbyWifi") != PermissionState.GRANTED) {
                requestPermissionForAlias("nearbyWifi", call, "handlePermissionResult")
                return
            }
        } else if (getPermissionState("location") != PermissionState.GRANTED) {
            requestPermissionForAlias("location", call, "handlePermissionResult")
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            connectWithSpecifier(call, ssid, password)
        } else {
            connectLegacy(call, wifiManager, ssid, password)
        }
    }

    @PermissionCallback
    private fun handlePermissionResult(call: PluginCall) {
        val granted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getPermissionState("nearbyWifi") == PermissionState.GRANTED
        } else {
            getPermissionState("location") == PermissionState.GRANTED
        }

        if (!granted) {
            call.reject("Wi-Fi permission is required to connect to networks.")
            return
        }
        connect(call)
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun connectWithSpecifier(call: PluginCall, ssid: String, password: String) {
        val connectivityManager =
            context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (connectivityManager == null) {
            call.reject("Connectivity service is unavailable.")
            return
        }

        // Release any previous room connection before switching to the newly requested room.
        connectivityManager.bindProcessToNetwork(null)
        activeCallback?.let { prev ->
            try {
                connectivityManager.unregisterNetworkCallback(prev)
            } catch (_: Exception) {
            }
        }
        activeCallback = null

        val specifierBuilder = WifiNetworkSpecifier.Builder().setSsid(ssid)
        if (password.isNotEmpty()) {
            specifierBuilder.setWpa2Passphrase(password)
        }

        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .setNetworkSpecifier(specifierBuilder.build())
            .build()

        val settled = AtomicBoolean(false)
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                super.onAvailable(network)
                connectivityManager.bindProcessToNetwork(network)
                if (settled.compareAndSet(false, true)) {
                    call.resolve(
                        JSObject().apply {
                            put("connected", true)
                            put("ssid", ssid)
                            put("message", "Connected to “$ssid”.")
                        }
                    )
                }
            }

            override fun onUnavailable() {
                super.onUnavailable()
                connectivityManager.bindProcessToNetwork(null)
                if (settled.compareAndSet(false, true)) {
                    call.resolve(
                        JSObject().apply {
                            put("connected", false)
                            put("ssid", ssid)
                            put("message", "Not able to find or connect to “$ssid”.")
                        }
                    )
                }
            }

            override fun onLost(network: Network) {
                super.onLost(network)
                connectivityManager.bindProcessToNetwork(null)
                notifyListeners("wifiLost", JSObject().put("ssid", ssid))
            }
        }

        activeCallback = callback
        try {
            connectivityManager.requestNetwork(request, callback, 20000)
        } catch (e: Exception) {
            if (settled.compareAndSet(false, true)) {
                call.reject("Failed to request Wi-Fi: ${e.localizedMessage ?: "Unknown error"}")
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun connectLegacy(call: PluginCall, wifiManager: WifiManager, ssid: String, password: String) {
        val config = WifiConfiguration().apply {
            SSID = quote(ssid)
            if (password.isEmpty()) {
                allowedKeyManagement.set(WifiConfiguration.KeyMgmt.NONE)
            } else {
                preSharedKey = quote(password)
            }
        }

        val netId = wifiManager.addNetwork(config)
        if (netId == -1) {
            call.reject("Could not add Wi-Fi configuration.")
            return
        }

        wifiManager.disconnect()
        val enabled = wifiManager.enableNetwork(netId, true)
        val reconnected = wifiManager.reconnect()

        call.resolve(
            JSObject().apply {
                put("connected", enabled && reconnected)
                put("ssid", ssid)
                put(
                    "message",
                    if (enabled && reconnected) "Connected to “$ssid”."
                    else "Not able to find or connect to “$ssid”."
                )
            }
        )
    }

    private fun quote(value: String): String {
        val escaped = value.replace("\\", "\\\\").replace("\"", "\\\"")
        return "\"$escaped\""
    }
}
