# Easy Control

A simple, senior-friendly native Android (Kotlin) app designed for easy one-tap Wi-Fi and screen brightness control.

## Features
- **Clean White & Royal-Blue UI**: Large readable text, big rounded cards/buttons, high contrast, clear icons, and gentle haptic feedback on every tap.
- **Wi-Fi Status & Connect/Disconnect**: Shows real Wi-Fi connection status and current network name. On Android 10+, uses the official system Wi-Fi panel (`Settings.Panel.ACTION_WIFI`); on Android 9 and below, toggles Wi-Fi directly.
- **Live Wi-Fi Speed (Mbps)**: Measures actual live Wi-Fi download and upload throughput every second using `TrafficStats` (excluding mobile data bytes). Displays `0.00 Mbps` when idle or disconnected — never fake values.
- **Room Wi-Fi Buttons**:
  - **Room 1 – OUR NET**
  - **Room 2 – VPR STORE**
  - Connects using supported Android APIs (`WifiNetworkSpecifier` + `WifiNetworkSuggestion` on Android 10+, `WifiConfiguration` on Android 9 and below).
- **Mobile Brightness Control**:
  - Three large buttons: **1 (Low = 10%)**, **5 (Medium = 50%)**, and **10 (Maximum = 100%)**.
  - Reads and displays the real phone screen brightness percentage, updated live via `ContentObserver`.
- **No Exposed Passwords**: Wi-Fi passwords are never shown openly, logged, or committed to source control.

## Setting the Preconfigured Wi-Fi Password
You have two safe options (neither displays the password openly):

### Option 1: At build time (`local.properties`)
Add one of the following to your gitignored `local.properties` file (see `local.properties.example`):
```properties
# Shared password for both rooms
WIFI_SHARED_PASSWORD=your_password_here

# Or separate passwords:
# WIFI_PASSWORD_OUR_NET=password_for_room_1
# WIFI_PASSWORD_VPR_STORE=password_for_room_2
```

### Option 2: On the phone (Family Setup gear)
1. Install and open **Easy Control**.
2. Tap the small gear icon in the top-right corner.
3. Enter the shared Wi-Fi password (masked input) and tap **Save Password**.
4. It is stored privately on the device and never shown again.

## Building & Running
1. Open the `MyWifi` folder in **Android Studio**.
2. Let Gradle sync (requires Android SDK 34 and JDK 17).
3. Connect an Android phone (Android 7.0 / API 24 or newer) and click **Run**.

## Permissions Used
- **Location / Nearby Wi-Fi Devices**: Required by Android to read the currently connected Wi-Fi network name (`OUR NET` / `VPR STORE`).
- **Modify System Settings (`WRITE_SETTINGS`)**: Prompted gently the first time a brightness button is tapped so the app can adjust real phone screen brightness.
