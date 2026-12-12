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
    message: 'Web browser cannot switch Wi-Fi automatically.',
  }
}
