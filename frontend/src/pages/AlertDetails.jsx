import { useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import AppShell from '../components/AppShell'
import { useToast } from '../components/Toast'
import { Badge, Button, Card, ErrorState, LoadingState, PageHead, SelectInput } from '../components/ui'
import { useApi } from '../hooks/useApi'
import { api } from '../api'
import { formatDateTime } from '../utils/format'

const STATUSES = ['Pending', 'Reviewed', 'Confirmed', 'False Positive']

/** Alert Details — the captured frame, the facts, and the review status. */
export default function AlertDetails() {
  const { id } = useParams()
  const navigate = useNavigate()
  const { data, loading, error, reload } = useApi(() => api.alerts.get(id), [id])
  const [status, setStatus] = useState(null)
  const [saving, setSaving] = useState(false)
  const { notify } = useToast()

  const value = status ?? data?.status ?? 'Pending'

  const saveStatus = async () => {
    setSaving(true)
    try {
      await api.alerts.update(id, { status: value })
      notify(`Alert marked ${value}`)
      reload()
    } catch (saveError) {
      notify(saveError.message, 'error')
    } finally {
      setSaving(false)
    }
  }

  return (
    <AppShell title="Alert Details">
      <PageHead
        title={loading ? 'Alert Details' : data.type}
        sub={loading ? '' : `Alert ${data.id}`}
        actions={
          <Button variant="ghost" size="sm" icon="arrowLeft" onClick={() => navigate('/proctor/alerts')}>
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
        <div className="detail-grid">
          <div className="stack">
            <div className="snapshot">
              <img src={data.frame || '/assets/cctv-1.png'} alt={`Captured frame from ${data.cameraId}`} />
              {data.box ? (
                <span
                  className="snapshot__box"
                  style={{
                    left: `${data.box.x1 * 100}%`,
                    top: `${data.box.y1 * 100}%`,
                    width: `${(data.box.x2 - data.box.x1) * 100}%`,
                    height: `${(data.box.y2 - data.box.y1) * 100}%`,
                  }}
                >
                  <span>{data.type}</span>
                </span>
              ) : null}
            </div>
            <Card title="Detection">
              <div className="kv">
                <span className="kv__k">Type</span>
                <span className="kv__v">{data.type}</span>
                <span className="kv__k">Camera</span>
                <span className="kv__v">{data.cameraId}</span>
                <span className="kv__k">Classroom</span>
                <span className="kv__v">{data.classroomName || '—'}</span>
                <span className="kv__k">Timestamp</span>
                <span className="kv__v">{formatDateTime(data.timestamp)}</span>
                <span className="kv__k">Confidence</span>
                <span className="kv__v">{data.confidence}%</span>
              </div>
            </Card>
          </div>

          <Card title="Review status" actions={<Badge>{data.status}</Badge>}>
            <div className="card__body" style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
              <p className="muted" style={{ fontSize: 13, lineHeight: 1.55 }}>
                Update the status once you have looked at the frame. Confirmed alerts count against the session;
                false positives are kept for model review.
              </p>
              <SelectInput value={value} onChange={(event) => setStatus(event.target.value)} aria-label="Alert status">
                {STATUSES.map((name) => (
                  <option key={name} value={name}>
                    {name}
                  </option>
                ))}
              </SelectInput>
              <Button onClick={saveStatus} disabled={saving || value === data.status} icon="check">
                {saving ? 'Saving…' : 'Update status'}
              </Button>
              <div className="row" style={{ gap: 8, marginTop: 4 }}>
                <Button variant="ghost" size="sm" icon="camera" onClick={() => navigate('/proctor/live')}>
                  Open live feed
                </Button>
                <Button variant="ghost" size="sm" icon="bell" onClick={() => navigate('/proctor/alerts')}>
                  All alerts
                </Button>
              </div>
            </div>
          </Card>
        </div>
      )}
    </AppShell>
  )
}
