import { Capacitor, registerPlugin } from '@capacitor/core'

const WifiConnector = registerPlugin('WifiConnector')

export async function connectToWifi({ ssid, password }) {
  if (Capacitor.isNativePlatform() && Capacitor.getPlatform() === 'android') {
    return WifiConnector.connect({ ssid, password })
  }

  return {
    connected: false,
    webOnly: true,
    ssid,
    message: 'Web browser cannot switch Wi-Fi automatically.',
  }
}
