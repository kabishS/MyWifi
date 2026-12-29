package com.easycontrol.grandma

import android.app.admin.DeviceAdminReceiver

/**
 * Optional Device Admin receiver for Device Owner mode on a personal/family device.
 * When enabled via ADB (`dpm set-device-owner`), Android allows silent Wi-Fi switching
 * with no confirmation pop-up on Android 10+.
 */
class EasyControlDeviceAdminReceiver : DeviceAdminReceiver()
