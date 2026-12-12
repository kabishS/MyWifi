import { useId, useState } from 'react'
import { AlertIcon } from './icons'

export default function Field({ label, hint, error, type = 'text', ...inputProps }) {
  const id = useId()
  const hintId = `${id}-hint`
  const errorId = `${id}-error`
  const [shown, setShown] = useState(false)
  const isPassword = type === 'password'
  const describedBy = [hint && hintId, error && errorId].filter(Boolean).join(' ') || undefined

  return (
    <div className="field">
      <label htmlFor={id} className="field__label">{label}</label>
      <div className="field__control">
        <input
          id={id}
          type={isPassword && shown ? 'text' : type}
          className={`input${error ? ' input--error' : ''}${isPassword ? ' input--has-action' : ''}`}
          aria-invalid={error ? true : undefined}
          aria-describedby={describedBy}
          {...inputProps}
        />
        {isPassword && (
          <button
            type="button"
            className="field__toggle"
            aria-label={shown ? 'Hide password' : 'Show password'}
            onClick={() => setShown((s) => !s)}
          >
            {shown ? 'Hide' : 'Show'}
          </button>
        )}
      </div>
      {hint && <p id={hintId} className="field__hint">{hint}</p>}
      {error && (
        <p id={errorId} className="field__error" role="alert">
          <AlertIcon />
          <span>{error}</span>
        </p>
      )}
    </div>
  )
}
