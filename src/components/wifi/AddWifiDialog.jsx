import { useRef, useState } from 'react'
import Modal from '../ui/Modal'
import Field from '../ui/Field'
import Button from '../ui/Button'

const MESSAGES = {
  room: 'Please enter a room name, for example Living Room.',
  ssid: 'Please enter the Wi-Fi name.',
  password: 'Please enter the Wi-Fi password.',
}

export default function AddWifiDialog({ onSave, onClose }) {
  const [values, setValues] = useState({ room: '', ssid: '', password: '' })
  const [touched, setTouched] = useState({})
  const [submitted, setSubmitted] = useState(false)
  const formRef = useRef(null)

  const invalid = Object.keys(MESSAGES).filter((key) =>
    key === 'password' ? values.password === '' : values[key].trim() === ''
  )
  const errorFor = (key) => ((touched[key] || submitted) && invalid.includes(key) ? MESSAGES[key] : undefined)
  const bind = (key) => ({
    name: key,
    value: values[key],
    error: errorFor(key),
    required: true,
    onChange: (e) => setValues((v) => ({ ...v, [key]: e.target.value })),
    onBlur: () => setTouched((t) => ({ ...t, [key]: true })),
  })

  function handleSubmit(e) {
    e.preventDefault()
    setSubmitted(true)
    if (invalid.length) {
      formRef.current?.elements[invalid[0]]?.focus()
      return
    }
    onSave({ room: values.room.trim(), ssid: values.ssid.trim(), password: values.password })
  }

  return (
    <Modal title="Add Wi-Fi" onClose={onClose}>
      <form ref={formRef} className="form" onSubmit={handleSubmit} noValidate>
        <Field
          label="Room Name"
          placeholder="e.g. Living Room"
          autoComplete="off"
          data-autofocus
          {...bind('room')}
        />
        <Field
          label="Wi-Fi Name (SSID)"
          hint="The name shown in your phone’s Wi-Fi list."
          autoComplete="off"
          autoCapitalize="none"
          autoCorrect="off"
          spellCheck={false}
          {...bind('ssid')}
        />
        <Field
          label="Password"
          type="password"
          autoComplete="off"
          autoCapitalize="none"
          autoCorrect="off"
          spellCheck={false}
          {...bind('password')}
        />
        <div className="form__actions">
          <Button type="submit" full>Save Wi-Fi</Button>
          <Button variant="secondary" full onClick={onClose}>Cancel</Button>
        </div>
      </form>
    </Modal>
  )
}
