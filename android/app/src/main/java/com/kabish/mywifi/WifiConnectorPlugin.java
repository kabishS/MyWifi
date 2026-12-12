package com.kabish.mywifi;

import android.Manifest;
import android.content.Context;
import android.net.wifi.WifiConfiguration;
import android.net.wifi.WifiManager;
import android.net.wifi.WifiNetworkSuggestion;
import android.os.Build;
import com.getcapacitor.JSObject;
import com.getcapacitor.PermissionState;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;
import java.util.Collections;

@CapacitorPlugin(
    name = "WifiConnector",
    permissions = {
        @Permission(
            alias = "location",
            strings = { Manifest.permission.ACCESS_FINE_LOCATION }
        ),
        @Permission(
            alias = "nearbyWifi",
            strings = { Manifest.permission.NEARBY_WIFI_DEVICES }
        )
    }
)
public class WifiConnectorPlugin extends Plugin {

    @PluginMethod
    public void connect(PluginCall call) {
        String ssid = call.getString("ssid");
        String password = call.getString("password", "");

        if (ssid == null || ssid.trim().isEmpty()) {
            call.reject("Wi-Fi name (SSID) is required.");
            return;
        }

        WifiManager wifiManager = (WifiManager) getContext()
            .getApplicationContext()
            .getSystemService(Context.WIFI_SERVICE);

        if (wifiManager == null) {
            call.reject("Wi-Fi service is unavailable on this device.");
            return;
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            connectWithSuggestion(call, wifiManager, ssid, password);
            return;
        }

        if (getPermissionState("location") != PermissionState.GRANTED) {
            requestPermissionForAlias("location", call, "handleLocationPermission");
            return;
        }

        connectLegacy(call, wifiManager, ssid, password);
    }

    @PermissionCallback
    private void handleLocationPermission(PluginCall call) {
        if (getPermissionState("location") != PermissionState.GRANTED) {
            call.reject("Location permission is required on this Android version to switch Wi-Fi.");
            return;
        }
        connect(call);
    }

    private void connectWithSuggestion(PluginCall call, WifiManager wifiManager, String ssid, String password) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return;
        }

        if (!wifiManager.isWifiEnabled()) {
            JSObject result = new JSObject();
            result.put("connected", false);
            result.put("wifiDisabled", true);
            result.put("message", "Please turn on Wi-Fi on your phone, then tap Connect again.");
            call.resolve(result);
            return;
        }

        // Clear prior app suggestions so Android switches preference to the newly selected room.
        wifiManager.removeNetworkSuggestions(Collections.emptyList());

        WifiNetworkSuggestion.Builder builder = new WifiNetworkSuggestion.Builder().setSsid(ssid);
        if (password != null && !password.isEmpty()) {
            builder.setWpa2Passphrase(password);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setPriority(100);
        }

        int status = wifiManager.addNetworkSuggestions(Collections.singletonList(builder.build()));

        JSObject result = new JSObject();
        result.put("ssid", ssid);

        if (status == WifiManager.STATUS_NETWORK_SUGGESTIONS_SUCCESS) {
            result.put("connected", true);
            result.put("mode", "suggestion");
            result.put("message", "Connecting to “" + ssid + "”.");
            call.resolve(result);
            return;
        }

        result.put("connected", false);
        result.put("statusCode", status);
        if (status == WifiManager.STATUS_NETWORK_SUGGESTIONS_ERROR_APP_DISALLOWED) {
            result.put("message", "Wi-Fi suggestions are disallowed for My Wi-Fi in Android settings.");
        } else {
            result.put("message", "Could not request Wi-Fi connection (code " + status + ").");
        }
        call.resolve(result);
    }

    @SuppressWarnings("deprecation")
    private void connectLegacy(PluginCall call, WifiManager wifiManager, String ssid, String password) {
        if (!wifiManager.isWifiEnabled()) {
            wifiManager.setWifiEnabled(true);
        }

        WifiConfiguration config = new WifiConfiguration();
        config.SSID = quote(ssid);
        if (password == null || password.isEmpty()) {
            config.allowedKeyManagement.set(WifiConfiguration.KeyMgmt.NONE);
        } else {
            config.preSharedKey = quote(password);
        }

        int netId = wifiManager.addNetwork(config);
        if (netId == -1) {
            call.reject("Could not add Wi-Fi configuration.");
            return;
        }

        wifiManager.disconnect();
        boolean enabled = wifiManager.enableNetwork(netId, true);
        boolean reconnected = wifiManager.reconnect();

        JSObject result = new JSObject();
        result.put("ssid", ssid);
        result.put("connected", enabled && reconnected);
        result.put("mode", "legacy");
        result.put("message", enabled && reconnected
            ? "Connecting to “" + ssid + "”."
            : "Could not switch Wi-Fi automatically.");
        call.resolve(result);
    }

    private static String quote(String value) {
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}
