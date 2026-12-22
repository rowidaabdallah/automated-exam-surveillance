import { useState } from 'react'
import AppShell from '../components/AppShell'
import { useToast } from '../components/Toast'
import { Badge, Button, Card, EmptyState, ErrorState, Field, LoadingState, Modal, PageHead, SelectInput } from '../components/ui'
import { useApi } from '../hooks/useApi'
import { api } from '../api'
import { formatTime } from '../utils/format'

/** Exam Sessions — start and end sessions, plus the history table. */
export default function ExamSessions() {
  const { data, loading, error, reload } = useApi(() => api.sessions.list(), [])
  const { data: rooms } = useApi(() => api.classrooms.list({}), [])
  const [startOpen, setStartOpen] = useState(false)
  const [endTarget, setEndTarget] = useState(null)
  const [classroomId, setClassroomId] = useState('')
  const [formError, setFormError] = useState('')
  const [busy, setBusy] = useState(false)
  const { notify } = useToast()

  const startable = (rooms?.items ?? []).filter((room) => room.cameraCount > 0 && !room.activeSessionId && room.availability === 'Available')

  const openStart = () => {
    setClassroomId(startable[0]?.id ?? '')
    setFormError('')
    setStartOpen(true)
  }

  const startSession = async () => {
    setBusy(true)
    setFormError('')
    try {
      await api.sessions.start(classroomId)
      notify('Exam session started')
      setStartOpen(false)
      reload()
    } catch (startError) {
      setFormError(startError.message)
    } finally {
      setBusy(false)
    }
  }

  const endSession = async () => {
    setBusy(true)
    try {
      await api.sessions.end(endTarget.id)
      notify('Exam session ended')
      setEndTarget(null)
      reload()
    } catch (endError) {
      notify(endError.message, 'error')
      setEndTarget(null)
    } finally {
      setBusy(false)
    }
  }

  const columns = [
    { key: 'classroomName', header: 'Classroom', width: '30%', render: (row) => <span className="table__name">{row.classroomName}</span> },
    { key: 'startedAt', header: 'Start Time', width: '22%', render: (row) => formatTime(row.startedAt) },
    { key: 'endedAt', header: 'End Time', width: '22%', render: (row) => formatTime(row.endedAt) },
    { key: 'status', header: 'Status', render: (row) => <Badge>{row.status}</Badge> },
  ]

  return (
    <AppShell title="Exam Sessions">
      <PageHead
        hideTitle
        title="Exam Sessions"
        sub="Start a session for a classroom and end it when the exam finishes."
        actions={
          <Button icon="play" onClick={openStart} disabled={startable.length === 0}>
            Start Session
          </Button>
        }
      />

      {error ? (
        <Card>
          <ErrorState text={error.message} onRetry={reload} />
        </Card>
      ) : loading ? (
        <Card>
          <LoadingState rows={3} />
        </Card>
      ) : (
        <div className="stack">
          {data.current.length === 0 ? (
            <Card>
              <EmptyState
                icon="monitor"
                title="No exam session is running"
                text="Start a session to begin monitoring a classroom. Classrooms need at least one camera first."
                action={
                  <Button size="sm" icon="play" onClick={openStart} disabled={startable.length === 0}>
                    Start Session
                  </Button>
                }
              />
            </Card>
          ) : (
            data.current.map((session) => (
              <div className="session-card card" key={session.id}>
                <div className="session-card__main">
                  <div className="session-card__title">
                    {session.classroomName}
                    <Badge>{session.status}</Badge>
                  </div>
                  <div className="session-meta">
                    <div>
                      <div className="session-meta__label">Start Time</div>
                      <div className="session-meta__value">{formatTime(session.startedAt)}</div>
                    </div>
                    <div>
                      <div className="session-meta__label">End Time</div>
                      <div className="session-meta__value">—</div>
                    </div>
                    <div>
                      <div className="session-meta__label">Session</div>
                      <div className="session-meta__value">{session.id}</div>
                    </div>
                  </div>
                </div>
                <Button variant="danger" onClick={() => setEndTarget(session)}>
                  End Exam
                </Button>
              </div>
            ))
          )}

          <Card title="Previous Sessions">
            <div className="table-wrap">
              <table className="table">
                <thead>
                  <tr>
                    {columns.map((column) => (
                      <th key={column.key} style={{ width: column.width }}>
                        {column.header}
                      </th>
                    ))}
                  </tr>
                </thead>
                <tbody>
                  {data.previous.length === 0 ? (
                    <tr>
                      <td colSpan={columns.length}>
                        <div className="table__empty">No sessions have been completed yet.</div>
                      </td>
                    </tr>
                  ) : (
                    data.previous.map((session) => (
                      <tr key={session.id}>
                        {columns.map((column) => (
                          <td key={column.key}>{column.render ? column.render(session) : session[column.key]}</td>
                        ))}
                      </tr>
                    ))
                  )}
                </tbody>
              </table>
            </div>
          </Card>
        </div>
      )}

      {startOpen ? (
        <Modal
          title="Start exam session"
          text="Pick a classroom. Classrooms without cameras, or with a session already running, cannot be selected."
          onClose={() => setStartOpen(false)}
          footer={
            <>
              <Button variant="ghost" onClick={() => setStartOpen(false)}>
                Cancel
              </Button>
              <Button onClick={startSession} disabled={busy || !classroomId}>
                {busy ? 'Starting…' : 'Start session'}
              </Button>
            </>
          }
        >
          <Field label="Classroom" required error={formError}>
            <SelectInput value={classroomId} onChange={(event) => setClassroomId(event.target.value)} invalid={Boolean(formError)}>
              {startable.length === 0 ? <option value="">No classroom is ready for a session</option> : null}
              {startable.map((room) => (
                <option key={room.id} value={room.id}>
                  {room.name} · {room.cameraCount} cameras
                </option>
              ))}
            </SelectInput>
          </Field>
        </Modal>
      ) : null}

      {endTarget ? (
        <Modal
          title="End this exam session?"
          text={`${endTarget.classroomName} will stop being monitored, the end time is recorded and the session moves to Previous Sessions.`}
          onClose={() => setEndTarget(null)}
          footer={
            <>
              <Button variant="ghost" onClick={() => setEndTarget(null)}>
                Keep running
              </Button>
              <Button variant="danger" onClick={endSession} disabled={busy}>
                {busy ? 'Ending…' : 'End exam'}
              </Button>
            </>
          }
        />
      ) : null}
    </AppShell>
  )
}
