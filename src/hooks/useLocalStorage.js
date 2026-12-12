import { useEffect, useState } from 'react'

function read(key, initial) {
  try {
    const raw = window.localStorage.getItem(key)
    if (raw === null) return initial
    const parsed = JSON.parse(raw)
    return Array.isArray(initial) && !Array.isArray(parsed) ? initial : parsed
  } catch {
    return initial
  }
}

/** useState that persists to localStorage. Third value is true when saving fails (e.g. private mode). */
export default function useLocalStorage(key, initial) {
  const [value, setValue] = useState(() => read(key, initial))
  const [failed, setFailed] = useState(false)

  useEffect(() => {
    try {
      window.localStorage.setItem(key, JSON.stringify(value))
      setFailed(false)
    } catch {
      setFailed(true)
    }
  }, [key, value])

  return [value, setValue, failed]
}
