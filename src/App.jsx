import { useState } from 'react'
import useLocalStorage from './hooks/useLocalStorage'
import WifiCard from './components/wifi/WifiCard'
import AddWifiDialog from './components/wifi/AddWifiDialog'
import { PlusIcon, WifiIcon } from './components/ui/icons'

const STORAGE_KEY = 'mywifi.networks'
const CONNECTED_KEY = 'mywifi.connectedId'

const newId = () => globalThis.crypto?.randomUUID?.() ?? `${Date.now()}-${Math.random().toString(16).slice(2)}`

export default function App() {
  const [networks, setNetworks, saveFailed] = useLocalStorage(STORAGE_KEY, [])
  const [connectedId, setConnectedId] = useLocalStorage(CONNECTED_KEY, null)
  const [adding, setAdding] = useState(false)
  const [copyFeedback, setCopyFeedback] = useState(null)

  function addNetwork({ room, ssid, password }) {
    setNetworks((list) => {
      const number = list.reduce((max, n) => Math.max(max, n.number || 0), 0) + 1
      return [...list, { id: newId(), number, room, ssid, password }]
    })
    setAdding(false)
  }

  async function connectNetwork(network) {
    setConnectedId(network.id)
    try {
      await navigator.clipboard.writeText(network.password)
      setCopyFeedback({ id: network.id, state: 'copied' })
    } catch {
      setCopyFeedback({ id: network.id, state: 'failed' })
    }
  }

  function removeNetwork(id) {
    setNetworks((list) => list.filter((n) => n.id !== id))
    if (connectedId === id) setConnectedId(null)
    if (copyFeedback?.id === id) setCopyFeedback(null)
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
                  copyState={copyFeedback?.id === network.id ? copyFeedback.state : null}
                  onConnect={() => connectNetwork(network)}
                  onRemove={() => removeNetwork(network.id)}
                />
              </li>
            ))}
          </ul>
        )}
      </main>

      <footer className="app-footer">v.0.01</footer>

      {adding && <AddWifiDialog onSave={addNetwork} onClose={() => setAdding(false)} />}
    </div>
  )
}
