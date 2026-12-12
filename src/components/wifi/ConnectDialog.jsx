import { useState } from 'react'
import Modal from '../ui/Modal'
import Button from '../ui/Button'

/** Browsers cannot join Wi-Fi themselves, so this shows the details and copies the password. */
export default function ConnectDialog({ network, onRemove, onClose }) {
  const { number, room, ssid, password } = network
  const [shown, setShown] = useState(false)
  const [copyState, setCopyState] = useState('idle') // idle | copied | failed
  const [confirming, setConfirming] = useState(false)

  async function copyPassword() {
    try {
      await navigator.clipboard.writeText(password)
      setCopyState('copied')
    } catch {
      setCopyState('failed')
      setShown(true)
    }
  }

  const status =
    copyState === 'copied'
      ? 'Password copied.'
      : copyState === 'failed'
        ? 'Could not copy automatically. Your password is shown above.'
        : ''

  return (
    <Modal title={`Connect to Room ${number}`} onClose={onClose}>
      <div className="detail">
        <span className="detail__label">{room} · Wi-Fi Name</span>
        <span className="detail__value">{ssid}</span>
      </div>
      <div className="detail">
        <span className="detail__label">Password</span>
        <div className="detail__row">
          <span className="detail__value detail__value--mono">{shown ? password : '••••••••'}</span>
          <button type="button" className="link-btn" onClick={() => setShown((s) => !s)}>
            {shown ? 'Hide' : 'Show'}
          </button>
        </div>
      </div>

      <p className="hint">
        Open your phone’s Wi-Fi settings, choose “{ssid}”, then paste the password.
      </p>

      <div className="dialog-actions">
        <Button variant="secondary" full onClick={copyPassword}>Copy password</Button>
        <p role="status" className={`status${copyState === 'failed' ? ' status--error' : ''}`}>{status}</p>
        <Button full onClick={onClose}>Done</Button>
      </div>

      <div className="danger-zone">
        {confirming ? (
          <>
            <p>Remove “{ssid}” from your list?</p>
            <div className="confirm-actions">
              <Button variant="secondary" onClick={() => setConfirming(false)}>Keep it</Button>
              <Button variant="danger" onClick={onRemove}>Remove</Button>
            </div>
          </>
        ) : (
          <button type="button" className="link-btn link-btn--danger" onClick={() => setConfirming(true)}>
            Remove this Wi-Fi
          </button>
        )}
      </div>
    </Modal>
  )
}
