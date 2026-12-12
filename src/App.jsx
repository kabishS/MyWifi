import { useState } from 'react'
import useLocalStorage from './hooks/useLocalStorage'
import WifiCard from './components/wifi/WifiCard'
import AddWifiDialog from './components/wifi/AddWifiDialog'
import { DownloadIcon, PlusIcon, WifiIcon } from './components/ui/icons'
import { connectToWifi, isNativeAndroid } from './native/wifiConnector'

const STORAGE_KEY = 'mywifi.networks'
const CONNECTED_KEY = 'mywifi.connectedId'
const APK_DOWNLOAD_URL = 'https://github.com/kabishS/MyWifi/releases/latest/download/my-wifi.apk'

const newId = () => globalThis.crypto?.randomUUID?.() ?? `${Date.now()}-${Math.random().toString(16).slice(2)}`

export default function App() {
  const [networks, setNetworks, saveFailed] = useLocalStorage(STORAGE_KEY, [])
  const [connectedId, setConnectedId] = useLocalStorage(CONNECTED_KEY, null)
  const [adding, setAdding] = useState(false)
  const [statusFeedback, setStatusFeedback] = useState(null)
  const isNative = isNativeAndroid()

  function addNetwork({ room, ssid, password }) {
    setNetworks((list) => {
      const number = list.reduce((max, n) => Math.max(max, n.number || 0), 0) + 1
      return [...list, { id: newId(), number, room, ssid, password }]
    })
    setAdding(false)
  }

  async function copyPasswordFallback(password) {
    try {
      await navigator.clipboard.writeText(password)
      return true
    } catch {
      return false
    }
  }

  async function connectNetwork(network) {
    try {
      const result = await connectToWifi({ ssid: network.ssid, password: network.password })

      if (!result.webOnly) {
        if (result.connected) {
          setConnectedId(network.id)
          setStatusFeedback({
            id: network.id,
            type: 'success',
            text: result.message || `Connecting to “${network.ssid}”.`,
          })
        } else {
          setStatusFeedback({
            id: network.id,
            type: 'error',
            text: result.message || `Could not connect to “${network.ssid}”.`,
          })
        }
        return
      }
    } catch (err) {
      setStatusFeedback({
        id: network.id,
        type: 'error',
        text: err?.message || `Could not connect to “${network.ssid}”.`,
      })
      return
    }

    setConnectedId(network.id)
    const copied = await copyPasswordFallback(network.password)
    setStatusFeedback({
      id: network.id,
      type: copied ? 'success' : 'copy-failed',
      text: copied ? `Password copied for “${network.ssid}”.` : '',
    })
  }

  function removeNetwork(id) {
    setNetworks((list) => list.filter((n) => n.id !== id))
    if (connectedId === id) setConnectedId(null)
    if (statusFeedback?.id === id) setStatusFeedback(null)
  }

  return (
    <div className="app-shell">
      <header className="app-header">
        <div className="app-header__inner">
          <div>
            <h1>My Wi-Fi</h1>
            <p>Choose your room to connect</p>
          </div>
          <button type="button" className="add-btn" aria-label="Add Wi-Fi network" onClick={() => setAdding(true)}>
            <PlusIcon size={28} />
          </button>
        </div>
      </header>

      <main className="app-main">
        {saveFailed && (
          <p className="alert" role="alert">
            This device is not letting the app save data, so your Wi-Fi list will be lost when you close it.
          </p>
        )}

        {networks.length === 0 ? (
          <div className="empty">
            <div className="empty__icon"><WifiIcon size={36} /></div>
            <h2>No Wi-Fi saved yet</h2>
            <p>Tap the + button at the top right to add your first Wi-Fi network.</p>
          </div>
        ) : (
          <ul className="wifi-list">
            {networks.map((network) => (
              <li key={network.id}>
                <WifiCard
                  network={network}
                  connected={connectedId === network.id}
                  feedback={statusFeedback?.id === network.id ? statusFeedback : null}
                  showQr={!isNative}
                  onConnect={() => connectNetwork(network)}
                  onRemove={() => removeNetwork(network.id)}
                />
              </li>
            ))}
          </ul>
        )}

        {!isNative && (
          <section className="apk-download" aria-label="Android app download">
            <a className="btn btn--secondary btn--full apk-download__btn" href={APK_DOWNLOAD_URL}>
              <DownloadIcon size={22} />
              <span>Download APK</span>
            </a>
            <p className="apk-download__hint">Install the Android app to connect Wi-Fi directly.</p>
          </section>
        )}
      </main>

      <footer className="app-footer">v.0.01</footer>

      {adding && <AddWifiDialog onSave={addNetwork} onClose={() => setAdding(false)} />}
    </div>
  )
}
