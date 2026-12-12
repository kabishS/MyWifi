import { useEffect, useState } from 'react'
import useLocalStorage from './hooks/useLocalStorage'
import WifiCard from './components/wifi/WifiCard'
import AddWifiDialog from './components/wifi/AddWifiDialog'
import { PlusIcon, WifiIcon } from './components/ui/icons'
import { connectToWifi, onWifiLost } from './native/wifiConnector'

const STORAGE_KEY = 'mywifi.networks'
const CONNECTED_KEY = 'mywifi.connectedId'

const DEFAULT_NETWORKS = [
  { id: 'room-1', number: 1, room: 'OUR NET', ssid: 'OUR NET', password: 'dharun2622013' },
  { id: 'room-2', number: 2, room: 'VPR STORE', ssid: 'VPR STORE', password: 'dharun2622013' },
]

const newId = () => globalThis.crypto?.randomUUID?.() ?? `${Date.now()}-${Math.random().toString(16).slice(2)}`

export default function App() {
  const [networks, setNetworks, saveFailed] = useLocalStorage(STORAGE_KEY, DEFAULT_NETWORKS)
  const [connectedId, setConnectedId] = useLocalStorage(CONNECTED_KEY, null)
  const [connectingId, setConnectingId] = useState(null)
  const [adding, setAdding] = useState(false)
  const [statusFeedback, setStatusFeedback] = useState(null)

  useEffect(() => {
    return onWifiLost(({ ssid }) => {
      setConnectedId(null)
      setStatusFeedback({ id: null, type: 'error', text: `Disconnected from “${ssid}”.` })
    })
  }, [setConnectedId])

  function addNetwork({ room, ssid, password }) {
    setNetworks((list) => {
      const number = list.reduce((max, n) => Math.max(max, n.number || 0), 0) + 1
      return [...list, { id: newId(), number, room, ssid, password }]
    })
    setAdding(false)
  }

  async function connectNetwork(network) {
    if (connectingId) return
    setConnectingId(network.id)
    setStatusFeedback({ id: network.id, type: 'info', text: `Connecting to “${network.ssid}”…` })

    try {
      const result = await connectToWifi({ ssid: network.ssid, password: network.password })

      if (result.connected) {
        setConnectedId(network.id)
        setStatusFeedback({
          id: network.id,
          type: 'success',
          text: result.message || `Connected to “${network.ssid}”.`,
        })
      } else {
        if (connectedId === network.id) setConnectedId(null)
        setStatusFeedback({
          id: network.id,
          type: 'error',
          text: result.message || `Not able to find or connect to “${network.ssid}”.`,
        })
      }
    } catch (err) {
      if (connectedId === network.id) setConnectedId(null)
      setStatusFeedback({
        id: network.id,
        type: 'error',
        text: err?.message || `Not able to find or connect to “${network.ssid}”.`,
      })
    } finally {
      setConnectingId(null)
    }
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
                  connecting={connectingId === network.id}
                  disabled={connectingId !== null}
                  feedback={statusFeedback?.id === network.id ? statusFeedback : null}
                  onConnect={() => connectNetwork(network)}
                  onRemove={() => removeNetwork(network.id)}
                />
              </li>
            ))}
          </ul>
        )}
      </main>

      <footer className="app-footer">v.0.02</footer>

      {adding && <AddWifiDialog onSave={addNetwork} onClose={() => setAdding(false)} />}
    </div>
  )
}
