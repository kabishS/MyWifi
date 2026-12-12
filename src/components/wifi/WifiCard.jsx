import { useState } from 'react'
import Button from '../ui/Button'
import { WifiIcon } from '../ui/icons'

export default function WifiCard({
  network,
  connected,
  connecting = false,
  disabled = false,
  feedback,
  onConnect,
  onRemove,
}) {
  const { number, room, ssid } = network
  const [confirmingRemove, setConfirmingRemove] = useState(false)

  const statusText = feedback
    ? feedback.text
    : connected
      ? `Connected to “${ssid}”.`
      : null

  const isError = feedback?.type === 'error'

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
        disabled={disabled}
        onClick={onConnect}
        aria-label={
          connecting
            ? `Connecting to Room ${number}, ${room}`
            : connected
              ? `Connected to Room ${number}, ${room}. Tap to reconnect.`
              : `Connect to Room ${number}, ${room}`
        }
      >
        {connecting ? 'Connecting…' : connected ? 'Connected' : 'Connect'}
      </Button>

      {statusText && (
        <p role="status" className={`wifi-card__status${isError ? ' wifi-card__status--error' : ''}`}>
          {statusText}
        </p>
      )}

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
