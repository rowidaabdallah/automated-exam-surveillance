import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import AppShell from '../components/AppShell'
import Icon from '../components/Icon'
import { Badge, Button, Card, EmptyState, ErrorState, LoadingState, PageHead } from '../components/ui'
import { useApi } from '../hooks/useApi'
import { api } from '../api'
import { videoForFeed } from '../config/cameraVideos'
import { duration, formatClock, formatTime } from '../utils/format'

/**
 * Live Monitoring — the camera wall for classrooms with a running session.
 * When a session ends the feeds disappear; offline cameras show an error tile.
 */
export default function LiveMonitoring() {
  const { data, loading, error, reload } = useApi(() => api.monitoring.load(), [])
  const [only, setOnly] = useState('All')
  const [clock, setClock] = useState(() => new Date().toISOString())
  const navigate = useNavigate()

  useEffect(() => {
    const timer = setInterval(() => setClock(new Date().toISOString()), 1000)
    return () => clearInterval(timer)
  }, [])

  const feeds = (data?.feeds ?? []).filter((feed) => only === 'All' || feed.classroomId === only)
  const classrooms = [...new Map((data?.feeds ?? []).map((feed) => [feed.classroomId, feed.classroomName])).entries()]

  return (
    <AppShell title="Live Monitoring">
      <PageHead
        hideTitle
        title="Live Monitoring"
        sub={
          loading
            ? 'Loading camera feeds…'
            : data.sessions.length === 0
              ? 'No exam session is running.'
              : `${data.sessions.length} session${data.sessions.length > 1 ? 's' : ''} running · ${data.feeds.length} cameras`
        }
        actions={
          <>
            <Button variant="ghost" size="sm" icon="refresh" onClick={reload}>
              Refresh
            </Button>
            <Button variant="ghost" size="sm" icon="bell" onClick={() => navigate('/proctor/alerts')}>
              Alerts
            </Button>
          </>
        }
      />

      {error ? (
        <Card>
          <ErrorState text={error.message} onRetry={reload} />
        </Card>
      ) : loading ? (
        <Card>
          <LoadingState rows={5} />
        </Card>
      ) : data.sessions.length === 0 ? (
        <Card>
          <EmptyState
            icon="camera"
            title="Monitoring is stopped"
            text="Live monitoring runs only while an exam session is active. Start a session from Exam Sessions to see the cameras here."
            action={
              <Button size="sm" icon="play" onClick={() => navigate('/proctor/sessions')}>
                Go to Exam Sessions
              </Button>
            }
          />
        </Card>
      ) : (
        <>
          {classrooms.length > 1 ? (
            <div className="chips" style={{ marginBottom: 14 }}>
              <button className={`chip${only === 'All' ? ' is-active' : ''}`} onClick={() => setOnly('All')}>
                All classrooms
              </button>
              {classrooms.map(([id, name]) => (
                <button key={id} className={`chip${only === id ? ' is-active' : ''}`} onClick={() => setOnly(id)}>
                  {name}
                </button>
              ))}
            </div>
          ) : null}

          <div className="monitor-grid">
            {feeds.map((feed, index) => {
              const video = videoForFeed(feed)
              return (
                <div className={`feed${feed.status === 'Offline' ? ' feed--offline' : ''}`} key={feed.cameraId}>
                  {feed.status === 'Offline' ? (
                    <div className="feed__offline">
                      <Icon name="alertCircle" size={22} />
                      <strong>{feed.cameraId} is unavailable</strong>
                      <span>
                        The camera stopped sending frames. Check the connection for {feed.streamUrl}.
                      </span>
                    </div>
                  ) : (
                    <>
                      {video ? (
                        <video
                          className="feed__video"
                          src={video}
                          autoPlay
                          muted
                          loop
                          playsInline
                          preload="auto"
                          data-camera={feed.cameraId}
                        />
                      ) : (
                        <img
                          className="feed__img"
                          src={index % 2 === 0 ? '/assets/cctv-1.png' : '/assets/cctv-2.png'}
                          alt=""
                        />
                      )}
                      <div className="feed__top">
                        <span className="feed__id">
                          {feed.cameraId}
                          <small>
                            {feed.label} · {feed.classroomName}
                          </small>
                        </span>
                        <span className="live-badge">
                          <span className="badge__dot" />
                          LIVE
                        </span>
                      </div>
                      <div className="feed__bottom">
                        <span className="row" style={{ gap: 6 }}>
                          <span className="badge__dot" style={{ color: '#22c55e' }} />
                          Connected
                        </span>
                        <span>{formatClock(clock)}</span>
                      </div>
                    </>
                  )}
                </div>
              )
            })}
          </div>

          <div className="card mt-14">
            <div className="card__body row" style={{ gap: 24, flexWrap: 'wrap', padding: '12px 20px' }}>
              {data.sessions.map((session) => (
                <span key={session.id} className="row" style={{ gap: 8, fontSize: 12.5 }}>
                  <Badge>In session</Badge>
                  <strong style={{ fontWeight: 500 }}>{session.classroomName}</strong>
                  <span className="muted">
                    started {formatTime(session.startedAt)} · running {duration(session.startedAt)}
                  </span>
                </span>
              ))}
            </div>
          </div>
        </>
      )}
    </AppShell>
  )
}
