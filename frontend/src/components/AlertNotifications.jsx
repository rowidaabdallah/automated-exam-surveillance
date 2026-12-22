import { useEffect, useRef, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import Icon from './Icon'
import { api } from '../api'
import { getSession } from '../auth/session'

const POLL_MS = 5000
const VISIBLE_MS = 8000
const MAX_SHOWN = 3

export default function AlertNotifications() {
  const navigate = useNavigate()
  const [shown, setShown] = useState([])
  const seen = useRef(new Set())
  const primed = useRef(false)
  const timers = useRef([])
  const session = getSession()
  const watching = Boolean(session?.token) && session?.user?.role === 'Proctor'

  useEffect(() => {
    seen.current = new Set()
    primed.current = false
    setShown([])

    if (!watching) return undefined

    let stopped = false
    let timer = null

    const dismiss = (key) => setShown((current) => current.filter((item) => item.key !== key))

    const push = (alert) => {
      const key = `${alert.id}-${Date.now()}`
      setShown((current) => [{ key, alert }, ...current].slice(0, MAX_SHOWN))
      timers.current.push(setTimeout(() => dismiss(key), VISIBLE_MS))
    }

    const poll = async () => {
      if (stopped) return
      if (!getSession()?.token) return
      let alerts = []
      try {
        alerts = await api.alerts.latest()
      } catch {
        alerts = []
      }
      if (stopped) return
      const fresh = alerts.filter((alert) => !seen.current.has(alert.id))
      alerts.forEach((alert) => seen.current.add(alert.id))
      if (!primed.current) primed.current = true
      else fresh.forEach(push)
      timer = setTimeout(poll, POLL_MS)
    }

    poll()

    return () => {
      stopped = true
      clearTimeout(timer)
      timers.current.forEach(clearTimeout)
      timers.current = []
    }
  }, [watching])

  if (!shown.length) return null

  return (
    <div className="alert-toasts" aria-live="polite">
      {shown.map(({ key, alert }) => (
        <button
          type="button"
          className="alert-toast"
          key={key}
          onClick={() => {
            setShown((current) => current.filter((item) => item.key !== key))
            navigate('/proctor/alerts')
          }}
        >
          <span className="alert-toast__icon">
            <Icon name="alertTriangle" size={17} />
          </span>
          <span className="alert-toast__text">
            <strong>New alert · {alert.type}</strong>
            <span>
              {alert.cameraId}
              {alert.classroomName ? ` · ${alert.classroomName}` : ''} · {alert.confidence}% confidence
            </span>
          </span>
          <Icon name="chevronRight" size={16} />
        </button>
      ))}
    </div>
  )
}
