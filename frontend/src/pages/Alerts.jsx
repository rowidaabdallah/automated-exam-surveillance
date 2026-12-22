import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import AppShell from '../components/AppShell'
import Icon from '../components/Icon'
import { Badge, Card, EmptyState, ErrorState, LoadingState, PageHead, SearchBar } from '../components/ui'
import { useApi } from '../hooks/useApi'
import { api } from '../api'
import { formatDateTime, timeAgo } from '../utils/format'

const FILTERS = ['All', 'Pending', 'Reviewed', 'Confirmed', 'False Positive']

/** Alerts — AI detections with a review status and a filter. */
export default function Alerts() {
  const [status, setStatus] = useState('All')
  const [search, setSearch] = useState('')
  const { data, loading, error, reload } = useApi(() => api.alerts.list({ status, search }), [status, search])
  const navigate = useNavigate()

  useEffect(() => {
    const timer = setInterval(reload, 5000)
    return () => clearInterval(timer)
  }, [reload])

  useEffect(() => {
    const markSeen = () => {
      api.alerts
        .ids()
        .then((ids) => {
          const newest = ids.reduce((max, id) => (id > max ? id : max), 0)
          if (newest > 0) localStorage.setItem('invigi.alerts.seen', String(newest))
        })
        .catch(() => {})
    }
    markSeen()
    const timer = setInterval(markSeen, 5000)
    return () => clearInterval(timer)
  }, [])

  const items = data?.items ?? []

  return (
    <AppShell title="Alerts">
      <PageHead hideTitle title="Alerts" sub="Detections raised by the monitoring system." />

      <div className="toolbar">
        <div className="chips">
          {FILTERS.map((name) => (
            <button key={name} className={`chip${status === name ? ' is-active' : ''}`} onClick={() => setStatus(name)}>
              {name}
              <span className="muted" style={{ marginLeft: 6, fontSize: 11.5 }}>
                {data?.counts?.[name] ?? 0}
              </span>
            </button>
          ))}
        </div>
        <span className="toolbar__spacer" />
        <SearchBar value={search} onChange={setSearch} placeholder="Search by type or camera..." />
      </div>

      <div className="card">
        {error ? (
          <ErrorState text={error.message} onRetry={reload} />
        ) : loading ? (
          <LoadingState rows={5} />
        ) : items.length === 0 ? (
          <EmptyState icon="bell" title="No alerts match" text="Try another status or clear the search." />
        ) : (
          items.map((alert) => (
            <div
              className="alert-row"
              key={alert.id}
              role="button"
              tabIndex={0}
              onClick={() => navigate(`/proctor/alerts/${alert.id}`)}
              onKeyDown={(event) => event.key === 'Enter' && navigate(`/proctor/alerts/${alert.id}`)}
            >
              <span className="alert-row__icon">
                <Icon name="alertTriangle" size={16} />
              </span>
              <div>
                <div className="alert-row__title">{alert.type}</div>
                <div className="alert-row__meta">
                  {alert.cameraId} · {alert.classroomName} · {formatDateTime(alert.timestamp)}
                </div>
              </div>
              <div className="alert-row__side">
                <Badge>{alert.status}</Badge>
                <span className="alert-row__time">{timeAgo(alert.timestamp)}</span>
                <Icon name="chevronRight" size={16} className="muted" />
              </div>
            </div>
          ))
        )}
      </div>
    </AppShell>
  )
}
