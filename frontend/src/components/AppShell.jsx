import { useEffect, useState } from 'react'
import { NavLink, useLocation, useNavigate } from 'react-router-dom'
import Icon from './Icon'
import { api } from '../api'
import { clearSession, getSession } from '../auth/session'

/** Sidebar + top bar shell. Navigation is fixed per role, as in the brief. */
const ALERTS_SEEN_KEY = 'invigi.alerts.seen'

const ADMIN_NAV = [
  { to: '/admin', label: 'Dashboard', icon: 'home', end: true },
  { to: '/admin/users', label: 'Users', icon: 'users' },
  { to: '/admin/classrooms', label: 'Classrooms', icon: 'school' },
  { to: '/admin/cameras', label: 'Cameras', icon: 'video' },
  { to: '/admin/activity', label: 'Activity Logs', icon: 'activity' },
]

const PROCTOR_NAV = [
  { to: '/proctor', label: 'Dashboard', icon: 'home', end: true },
  { to: '/proctor/classrooms', label: 'Classrooms', icon: 'school' },
  { to: '/proctor/sessions', label: 'Exam Sessions', icon: 'monitor' },
  { to: '/proctor/live', label: 'Live Monitoring', icon: 'camera' },
  { to: '/proctor/alerts', label: 'Alerts', icon: 'bell' },
]

export function Brand() {
  return (
    <div className="brand">
      <div className="brand__mark">
        <Icon name="shield" size={19} strokeWidth={1.8} />
      </div>
      <div className="brand__text">
        AI Exam
        <br />
        Proctoring
      </div>
    </div>
  )
}

export function Sidebar({ role }) {
  const navigate = useNavigate()
  const { pathname } = useLocation()
  const items = role === 'Proctor' ? PROCTOR_NAV : ADMIN_NAV
  const onAlertsPage = pathname.startsWith('/proctor/alerts')
  const [fresh, setFresh] = useState(0)

  useEffect(() => {
    let alive = true
    const load = () => {
      api.alerts
        .ids()
        .then((ids) => {
          if (!alive) return
          const seen = Number(localStorage.getItem(ALERTS_SEEN_KEY) || 0)
          setFresh(ids.filter((id) => id > seen).length)
        })
        .catch(() => {})
    }
    load()
    const timer = setInterval(load, 5000)
    return () => {
      alive = false
      clearInterval(timer)
    }
  }, [onAlertsPage])

  const logout = () => {
    clearSession()
    navigate('/login', { replace: true })
  }

  return (
    <aside className="sidebar">
      <Brand />
      <nav className="nav">
        {items.map((item) => (
          <NavLink
            key={item.to}
            to={item.to}
            end={item.end}
            className={({ isActive }) => `nav__item${isActive ? ' is-active' : ''}`}
          >
            <Icon name={item.icon} />
            <span>{item.label}</span>
            {item.to === '/proctor/alerts' && !onAlertsPage && fresh > 0 ? (
              <span className="nav__badge">{fresh}</span>
            ) : null}
          </NavLink>
        ))}
        <button className="nav__item" type="button" onClick={logout}>
          <Icon name="logout" />
          <span>Logout</span>
        </button>
      </nav>
    </aside>
  )
}

export function UserChip({ user }) {
  if (!user) return null
  const initials = user.name
    .split(' ')
    .map((part) => part[0])
    .slice(0, 2)
    .join('')
  return (
    <div className="user-chip">
      <span className="avatar">{initials}</span>
      <span>
        <span className="user-chip__name">{user.name}</span>
        <span className="user-chip__mail">{user.role}</span>
      </span>
    </div>
  )
}

export default function AppShell({ title, children, actions }) {
  const { pathname } = useLocation()
  const session = getSession()
  const role = session?.user?.role || (pathname.startsWith('/proctor') ? 'Proctor' : 'Admin')

  return (
    <div className="app" data-screen={pathname}>
      <Sidebar role={role} />
      <div className="main">
        <header className="topbar">
          <h1 className="topbar__title">{title}</h1>
          <div className="topbar__right">
            {actions}
            <UserChip user={session?.user} />
          </div>
        </header>
        <div className="content">{children}</div>
      </div>
    </div>
  )
}
