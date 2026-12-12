import { useState } from 'react'
import Button from '../ui/Button'
import { WifiIcon } from '../ui/icons'
import WifiQrCode from './WifiQrCode'

export default function WifiCard({ network, connected, feedback, showQr = true, onConnect, onRemove }) {
  const { number, room, ssid, password } = network
  const [confirmingRemove, setConfirmingRemove] = useState(false)

  const statusText = feedback
    ? feedback.type === 'copy-failed'
      ? <>Could not copy automatically. Wi-Fi: {ssid} · Password: <span className="mono">{password}</span></>
      : feedback.text
    : connected
      ? `Selected Wi-Fi: “${ssid}”.`
      : null

  const isError = feedback?.type === 'error' || feedback?.type === 'copy-failed'

  return (
    <article className={`wifi-card${connected ? ' wifi-card--connected' : ''}`}>
      <div className="wifi-card__top">
        <span className="wifi-card__icon" aria-hidden="true"><WifiIcon size={28} /></span>
        <div className="wifi-card__text">
          <h2 className="wifi-card__title">Room {number}</h2>
          <p className="wifi-card__desc">{room}</p>
        </div>
        <span className={`badge ${connected ? 'badge--success' : 'badge--neutral'}`}>
          {connected ? 'Connected' : 'Saved'}
        </span>
      </div>

      <Button
        variant={connected ? 'secondary' : 'primary'}
        full
        onClick={onConnect}
        aria-label={connected ? `Connected to Room ${number}, ${room}. Tap to reconnect.` : `Connect to Room ${number}, ${room}`}
      >
        {connected ? 'Connected' : 'Connect'}
      </Button>

      {statusText && (
        <p role="status" className={`wifi-card__status${isError ? ' wifi-card__status--error' : ''}`}>
          {statusText}
        </p>
      )}

      {connected && showQr && <WifiQrCode ssid={ssid} password={password} />}

      <div className="wifi-card__footer">
        {confirmingRemove ? (
          <div className="wifi-card__confirm">
            <p>Remove “{ssid}” from your list?</p>
            <div className="confirm-actions">
              <Button variant="secondary" onClick={() => setConfirmingRemove(false)}>Keep it</Button>
              <Button variant="danger" onClick={onRemove}>Remove</Button>
            </div>
          </div>
        ) : (
          <button
            type="button"
            className="link-btn link-btn--danger"
            onClick={() => setConfirmingRemove(true)}
            aria-label={`Remove Room ${number}, ${room}`}
          >
            Remove
          </button>
        )}
      </div>
    </article>
  )
}
