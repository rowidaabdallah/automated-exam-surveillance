import { Link } from 'react-router-dom'
import AppShell from '../components/AppShell'
import Icon from '../components/Icon'
import { Card, EmptyState, ErrorState, LoadingState } from '../components/ui'
import { useApi } from '../hooks/useApi'
import { api } from '../api'
import { timeAgo } from '../utils/format'
import { API_BASE_URL } from '../api/config'

const STATS = [
  { key: 'totalUsers', label: 'Total Users', icon: 'users' },
  { key: 'classrooms', label: 'Classrooms', icon: 'school' },
  { key: 'cameras', label: 'Cameras', icon: 'video' },
  { key: 'activeSessions', label: 'Active Sessions', icon: 'monitor' },
]

export default function AdminDashboard() {
  const { data, loading, error, reload } = useApi(() => api.admin.dashboard(), [])

  return (
    <AppShell title="Admin Dashboard">
      {error ? (
        <Card>
          <ErrorState text={error.message} onRetry={reload} />
        </Card>
      ) : (
        <>
          <div className="stat-grid">
            {STATS.map((stat) => (
              <div className="stat" key={stat.key}>
                <div className="stat__head">
                  <span className="stat__label">{stat.label}</span>
                  <Icon name={stat.icon} size={17} className="stat__icon" />
                </div>
                <div className="stat__value">{loading ? '—' : data.stats[stat.key]}</div>
              </div>
            ))}
          </div>

          <div className="dash-grid">
            <Card
              title="Recent Activity"
              actions={
                <Link className="row muted" to="/admin/activity" style={{ fontSize: 12.5 }}>
                  View all <Icon name="arrowRight" size={14} />
                </Link>
              }
            >
              {loading ? (
                <LoadingState rows={5} />
              ) : data.recentActivity.length === 0 ? (
                <EmptyState title="No activity yet" text="Actions taken in the system will show up here." icon="activity" />
              ) : (
                data.recentActivity.map((entry) => (
                  <div className="activity" key={entry.id}>
                    <span className="activity__icon">
                      <Icon name="activity" size={15} />
                    </span>
                    <div>
                      <div className="activity__label">{entry.action}</div>
                      <div className="activity__meta">{entry.actor}</div>
                    </div>
                    <span className="activity__time">{timeAgo(entry.timestamp)}</span>
                  </div>
                ))
              )}
            </Card>

            <Card title="System Status">
              <div className="card__body" style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
                <div className="row" style={{ justifyContent: 'space-between' }}>
                  <span className="muted" style={{ fontSize: 13 }}>Detection service</span>
                  <span className="badge badge--green">
                    <span className="badge__dot" />
                    Operational
                  </span>
                </div>
                <div className="row" style={{ justifyContent: 'space-between' }}>
                  <span className="muted" style={{ fontSize: 13 }}>Camera gateway</span>
                  <span className="badge badge--green">
                    <span className="badge__dot" />
                    Operational
                  </span>
                </div>
                <div className="row" style={{ justifyContent: 'space-between' }}>
                  <span className="muted" style={{ fontSize: 13 }}>API</span>
                  <span className="badge badge--green">
                    <span className="badge__dot" />
                    Live
                  </span>
                </div>
                <p className="muted" style={{ fontSize: 12, lineHeight: 1.5, marginTop: 4 }}>
                  Connected to the backend at{' '}
                  <code style={{ fontSize: 11.5 }}>{API_BASE_URL}</code>.
                </p>
              </div>
            </Card>
          </div>
        </>
      )}
    </AppShell>
  )
}
