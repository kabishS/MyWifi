package com.easycontrol.grandma

import android.content.Context

/**
 * Stores and retrieves the preconfigured Wi-Fi password privately on device.
 *
 * Resolution order:
 * 1. Password saved via the Family Setup dialog (stored in app-private storage).
 * 2. Password supplied at build time in gitignored local.properties (BuildConfig).
 *
 * Passwords are never displayed, logged, or returned to any UI text view.
 */
class WifiCredentialStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun getPasswordForSsid(ssid: String): String? {
        val saved = prefs.getString(KEY_SHARED_PASSWORD, null)?.takeIf { it.isNotEmpty() }
        if (saved != null) return saved

        val buildConfigPassword = when (ssid) {
            BuildConfig.SSID_ROOM_1 -> BuildConfig.WIFI_PASSWORD_ROOM_1
            BuildConfig.SSID_ROOM_2 -> BuildConfig.WIFI_PASSWORD_ROOM_2
            else -> ""
        }
        return buildConfigPassword.takeIf { it.isNotEmpty() }
    }

    fun hasAnyPassword(): Boolean {
        return getPasswordForSsid(BuildConfig.SSID_ROOM_1) != null ||
            getPasswordForSsid(BuildConfig.SSID_ROOM_2) != null
    }

    fun saveSharedPassword(password: String) {
        prefs.edit().putString(KEY_SHARED_PASSWORD, password).apply()
    }

    fun clearSavedPassword() {
        prefs.edit().remove(KEY_SHARED_PASSWORD).apply()
    }

    companion object {
        private const val PREFS_NAME = "easy_control_private_prefs"
        private const val KEY_SHARED_PASSWORD = "shared_wifi_password"
    }
}
