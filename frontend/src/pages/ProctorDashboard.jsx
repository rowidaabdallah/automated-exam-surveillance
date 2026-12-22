import { useNavigate } from 'react-router-dom'
import AppShell from '../components/AppShell'
import Icon from '../components/Icon'
import { Badge, Button, Card, EmptyState, ErrorState, LoadingState, PageHead } from '../components/ui'
import { useApi } from '../hooks/useApi'
import { api } from '../api'
import { formatTime } from '../utils/format'

/** Proctor Dashboard — live counts and a shortcut into each classroom. */
const STATS = [
  { key: 'availableClassrooms', label: 'Available Classrooms', icon: 'school' },
  { key: 'activeSessions', label: 'Active Sessions', icon: 'monitor' },
  { key: 'cameras', label: 'Cameras', icon: 'video' },
  { key: 'newAlerts', label: 'New Alerts', icon: 'bell' },
]

export default function ProctorDashboard() {
  const { data, loading, error, reload } = useApi(() => api.proctor.dashboard(), [])
  const navigate = useNavigate()

  return (
    <AppShell title="Proctor Dashboard">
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

          <div style={{ marginTop: 22 }}>
          <PageHead
            title="Select a Classroom"
            sub="Open a classroom to see its cameras and start monitoring."
            actions={
              <Button variant="ghost" size="sm" icon="refresh" onClick={reload}>
                Refresh
              </Button>
            }
          />
          </div>

          {loading ? (
            <Card>
              <LoadingState rows={3} />
            </Card>
          ) : data.rooms.length === 0 ? (
            <Card>
              <EmptyState icon="school" title="No classrooms yet" text="An admin needs to add classrooms before proctoring can start." />
            </Card>
          ) : (
            <div className="room-grid">
              {data.rooms.map((room) => (
                <div className="room-card" key={room.id}>
                  <div className="room-card__name">{room.name}</div>
                  <div className="room-card__meta">
                    {room.cameraCount} camera{room.cameraCount === 1 ? '' : 's'} · {room.building}
                  </div>
                  <div className="room-card__foot">
                    <Badge>{room.status}</Badge>
                    <Button size="sm" onClick={() => navigate(`/proctor/classrooms/${room.id}`)}>
                      Select
                    </Button>
                  </div>
                </div>
              ))}
            </div>
          )}

          {!loading && data.activeSessions.length > 0 ? (
            <div className="mt-18">
              <Card title="Active Sessions">
                {data.activeSessions.map((session) => (
                  <div className="activity" key={session.id}>
                    <span className="activity__icon">
                      <Icon name="monitor" size={15} />
                    </span>
                    <div>
                      <div className="activity__label">{session.classroomName}</div>
                      <div className="activity__meta">
                        Started {formatTime(session.startedAt)} · {session.id}
                      </div>
                    </div>
                    <span className="activity__time">
                      <Button size="sm" variant="ghost" onClick={() => navigate('/proctor/live')}>
                        Monitor
                      </Button>
                    </span>
                  </div>
                ))}
              </Card>
            </div>
          ) : null}
        </>
      )}
    </AppShell>
  )
}
