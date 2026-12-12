import { useEffect, useState } from 'react'
import QRCode from 'qrcode'

const escapeWifiField = (value) => value.replace(/([\\;,:"])/g, '\\$1')

export function formatWifiQrPayload(ssid, password) {
  if (!password) {
    return `WIFI:T:nopass;S:${escapeWifiField(ssid)};;`
  }
  return `WIFI:T:WPA;S:${escapeWifiField(ssid)};P:${escapeWifiField(password)};;`
}

export default function WifiQrCode({ ssid, password }) {
  const [src, setSrc] = useState('')

  useEffect(() => {
    let cancelled = false
    const payload = formatWifiQrPayload(ssid, password)

    QRCode.toDataURL(payload, {
      width: 220,
      margin: 2,
      color: { dark: '#111827', light: '#FFFFFF' },
    })
      .then((url) => {
        if (!cancelled) setSrc(url)
      })
      .catch(() => {
        if (!cancelled) setSrc('')
      })

    return () => {
      cancelled = true
    }
  }, [ssid, password])

  if (!src) return null

  return (
    <div className="wifi-qr">
      <img
        className="wifi-qr__img"
        src={src}
        width={220}
        height={220}
        alt={`Wi-Fi QR code for ${ssid}`}
      />
      <p className="wifi-qr__hint">Scan with your phone camera to join “{ssid}”</p>
    </div>
  )
}
