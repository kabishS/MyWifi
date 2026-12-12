import { Capacitor, registerPlugin } from '@capacitor/core'

const WifiConnector = registerPlugin('WifiConnector')

export const isNativeAndroid = () =>
  Capacitor.isNativePlatform() && Capacitor.getPlatform() === 'android'

export async function connectToWifi({ ssid, password }) {
  if (isNativeAndroid()) {
    return WifiConnector.connect({ ssid, password })
  }

  return {
    connected: false,
    webOnly: true,
    ssid,
    message: 'Real Wi-Fi switching requires the Android APK.',
  }
}

export function onWifiLost(handler) {
  if (!isNativeAndroid()) return () => {}
  const listenerPromise = WifiConnector.addListener('wifiLost', handler)
  return () => {
    listenerPromise.then((handle) => handle.remove()).catch(() => {})
  }
}
