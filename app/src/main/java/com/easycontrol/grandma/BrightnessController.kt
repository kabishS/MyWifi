package com.easycontrol.grandma

import android.app.Activity
import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import kotlin.math.roundToInt

/**
 * Controls actual Android system screen brightness (0-255) and observes external changes
 * so the displayed percentage always reflects the real phone brightness.
 */
class BrightnessController(
    private val context: Context,
    private val onBrightnessChanged: (percent: Int) -> Unit
) {

    private val contentResolver = context.applicationContext.contentResolver
    private var observer: ContentObserver? = null

    fun canWriteSettings(): Boolean {
        return Settings.System.canWrite(context.applicationContext)
    }

    fun getCurrentBrightnessPercent(): Int {
        val raw = try {
            Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS)
        } catch (_: Settings.SettingNotFoundException) {
            MAX_BRIGHTNESS / 2
        }
        return ((raw.coerceIn(0, MAX_BRIGHTNESS) / MAX_BRIGHTNESS.toFloat()) * 100f)
            .roundToInt()
            .coerceIn(0, 100)
    }

    /**
     * Sets the real device screen brightness to the requested percentage (1..100).
     * Returns true if applied successfully, false if WRITE_SETTINGS permission is missing.
     */
    fun setBrightnessPercent(activity: Activity, percent: Int): Boolean {
        if (!canWriteSettings()) return false

        val clampedPercent = percent.coerceIn(1, 100)
        val systemValue = ((clampedPercent / 100f) * MAX_BRIGHTNESS)
            .roundToInt()
            .coerceIn(1, MAX_BRIGHTNESS)

        return try {
            Settings.System.putInt(
                contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
            Settings.System.putInt(
                contentResolver,
                Settings.System.SCREEN_BRIGHTNESS,
                systemValue
            )

            // Apply immediately to the current window so the change feels instant.
            val layoutParams = activity.window.attributes
            layoutParams.screenBrightness = clampedPercent / 100f
            activity.window.attributes = layoutParams

            onBrightnessChanged(getCurrentBrightnessPercent())
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun startObserving() {
        stopObserving()
        val uri: Uri = Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS)
        val newObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                onBrightnessChanged(getCurrentBrightnessPercent())
            }
        }
        observer = newObserver
        contentResolver.registerContentObserver(uri, false, newObserver)
        onBrightnessChanged(getCurrentBrightnessPercent())
    }

    fun stopObserving() {
        observer?.let { contentResolver.unregisterContentObserver(it) }
        observer = null
    }

    companion object {
        private const val MAX_BRIGHTNESS = 255
        const val LEVEL_LOW_PERCENT = 10      // Button 1 (Low)
        const val LEVEL_MEDIUM_PERCENT = 50   // Button 5 (Medium)
        const val LEVEL_HIGH_PERCENT = 100    // Button 10 (Maximum)
    }
}
