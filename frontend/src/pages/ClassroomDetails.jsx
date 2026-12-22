import { useNavigate, useParams } from 'react-router-dom'
import AppShell from '../components/AppShell'
import Icon from '../components/Icon'
import { Badge, Button, Card, ErrorState, LoadingState, PageHead } from '../components/ui'
import { useApi } from '../hooks/useApi'
import { api } from '../api'

/** Classroom Details — room facts, assigned cameras, and the no-camera block. */
export default function ClassroomDetails() {
  const { id } = useParams()
  const navigate = useNavigate()
  const { data, loading, error, reload } = useApi(() => api.classrooms.get(id), [id])

  return (
    <AppShell title="Classroom Details">
      <PageHead
        title={loading ? 'Classroom Details' : data.name}
        sub={loading ? '' : `Classroom ${data.id}`}
        actions={
          <Button variant="ghost" size="sm" icon="arrowLeft" onClick={() => navigate(-1)}>
            Back
          </Button>
        }
      />

      {error ? (
        <Card>
          <ErrorState text={error.message} onRetry={reload} />
        </Card>
      ) : loading ? (
        <Card>
          <LoadingState rows={4} />
        </Card>
      ) : (
        <div className="stack">
          <div className="detail-card card">
            <div className="detail-card__thumb">
              <img src="/assets/classroom.png" alt={`${data.name} interior`} />
            </div>
            <div className="detail-card__body">
              <div className="detail-card__name">{data.name}</div>
              <div className="detail-card__id">
                ID {data.id} · {data.building}
              </div>
              <div className="detail-card__meta">
                <div>
                  <div className="detail-meta__label">Availability</div>
                  <div className="detail-meta__value">
                    <Badge>{data.status}</Badge>
                  </div>
                </div>
                <div>
                  <div className="detail-meta__label">Assigned cameras</div>
                  <div className="detail-meta__value">{data.cameraCount}</div>
                </div>
                <div>
                  <div className="detail-meta__label">Capacity</div>
                  <div className="detail-meta__value">{data.capacity} seats</div>
                </div>
              </div>
            </div>
            <Button
              variant="ghost"
              icon="camera"
              onClick={() => navigate('/proctor/live')}
              disabled={data.cameraCount === 0}
            >
              Open monitoring
            </Button>
          </div>

          {data.cameraCount === 0 ? (
            <div className="card">
              <div className="state">
                <Icon name="alertTriangle" size={24} className="state__icon" />
                <div className="state__title">Monitoring is not available for this classroom</div>
                <p className="state__text">
                  No cameras are assigned to {data.name}. An admin has to add a camera to this classroom before an exam
                  session can be monitored here.
                </p>
              </div>
            </div>
          ) : (
            <Card title="Assigned Cameras">
              <div className="card__body">
                <div className="camera-chips">
                  {data.cameras.map((camera) => (
                    <div className="camera-chip" key={camera.id}>
                      <Icon name="video" size={16} />
                      <span>
                        {camera.id}
                        <span className="muted" style={{ display: 'block', fontSize: 11.5 }}>
                          {camera.label}
                        </span>
                      </span>
                      <Badge>{camera.status}</Badge>
                    </div>
                  ))}
                </div>
              </div>
            </Card>
          )}
        </div>
      )}
    </AppShell>
  )
}
