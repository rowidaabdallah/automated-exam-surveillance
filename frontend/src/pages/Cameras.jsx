import { useState } from 'react'
import AppShell from '../components/AppShell'
import DataTable from '../components/DataTable'
import { useToast } from '../components/Toast'
import { Badge, Button, EmptyState, Field, IconButton, Input, Modal, PageHead, SearchBar, SelectInput } from '../components/ui'
import { useApi } from '../hooks/useApi'
import { api } from '../api'

const EMPTY_FORM = { label: '', classroomId: '', streamUrl: 'rtsp://', status: 'Online' }

/** Camera Management — register, edit, remove and assign cameras. */
export default function Cameras() {
  const [search, setSearch] = useState('')
  const { data, loading, error, reload } = useApi(() => api.cameras.list({ search }), [search])
  const { data: rooms } = useApi(() => api.classrooms.list({}), [])
  const [modal, setModal] = useState(null)
  const [form, setForm] = useState(EMPTY_FORM)
  const [fieldErrors, setFieldErrors] = useState({})
  const [formError, setFormError] = useState('')
  const [saving, setSaving] = useState(false)
  const [confirmDelete, setConfirmDelete] = useState(null)
  const { notify } = useToast()

  const openAdd = () => {
    setForm(EMPTY_FORM)
    setFieldErrors({})
    setFormError('')
    setModal({ mode: 'add' })
  }

  const openEdit = (camera) => {
    setForm({
      label: camera.label,
      classroomId: camera.classroomId || '',
      streamUrl: camera.streamUrl,
      status: camera.status,
    })
    setFieldErrors({})
    setFormError('')
    setModal({ mode: 'edit', camera })
  }

  const save = async (event) => {
    event.preventDefault()
    setSaving(true)
    setFieldErrors({})
    setFormError('')
    try {
      if (modal.mode === 'add') {
        await api.cameras.create(form)
        notify('Camera registered')
      } else {
        await api.cameras.update(modal.camera.id, form)
        notify('Camera updated')
      }
      setModal(null)
      reload()
    } catch (saveError) {
      if (saveError.field) setFieldErrors({ [saveError.field]: saveError.message })
      else setFormError(saveError.message)
    } finally {
      setSaving(false)
    }
  }

  const remove = async () => {
    try {
      await api.cameras.remove(confirmDelete.id)
      notify('Camera removed')
      reload()
    } catch (deleteError) {
      notify(deleteError.message, 'error')
    } finally {
      setConfirmDelete(null)
    }
  }

  const columns = [
    {
      key: 'id',
      header: 'Camera',
      width: '24%',
      render: (row) => (
        <>
          <div className="table__name">{row.id}</div>
          <div className="table__sub">{row.label}</div>
        </>
      ),
    },
    {
      key: 'classroom',
      header: 'Classroom',
      width: '20%',
      render: (row) => (row.classroomName ? row.classroomName : <span className="muted">Unassigned</span>),
    },
    {
      key: 'streamUrl',
      header: 'Stream URL',
      width: '26%',
      render: (row) => <span className="table__muted" style={{ fontSize: 12.5 }}>{row.streamUrl}</span>,
    },
    { key: 'status', header: 'Status', width: '14%', render: (row) => <Badge>{row.status}</Badge> },
    {
      key: 'actions',
      header: 'Actions',
      align: 'right',
      render: (row) => (
        <div className="table__actions">
          <IconButton icon="pencil" label={`Edit ${row.id}`} onClick={() => openEdit(row)} />
          <IconButton icon="trash" label={`Remove ${row.id}`} danger onClick={() => setConfirmDelete(row)} />
        </div>
      ),
    },
  ]

  return (
    <AppShell title="Camera Management">
      <PageHead
        title="Cameras"
        sub="Registered cameras and the classroom each one serves."
        actions={
          <Button icon="plus" onClick={openAdd}>
            Add Camera
          </Button>
        }
      />

      <div className="toolbar">
        <SearchBar value={search} onChange={setSearch} placeholder="Search by ID, name or URL..." />
        <span className="toolbar__spacer muted" style={{ fontSize: 12.5 }}>
          {data?.total ?? 0} cameras registered
        </span>
      </div>

      <div className="card">
        <DataTable
          columns={columns}
          rows={data?.items}
          loading={loading}
          error={error}
          onRetry={reload}
          empty={<EmptyState icon="video" title="No cameras yet" text="Register a camera and assign it to a classroom." />}
        />
      </div>

      {modal ? (
        <Modal
          title={modal.mode === 'add' ? 'Add camera' : 'Edit camera'}
          text="Only cameras registered here can be assigned to a classroom."
          onClose={() => setModal(null)}
          footer={
            <>
              <Button variant="ghost" onClick={() => setModal(null)}>
                Cancel
              </Button>
              <Button type="submit" form="camera-form" disabled={saving}>
                {saving ? 'Saving…' : modal.mode === 'add' ? 'Add camera' : 'Save changes'}
              </Button>
            </>
          }
        >
          <form id="camera-form" onSubmit={save} style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
            <Field label="Camera name" required error={fieldErrors.label}>
              <Input
                value={form.label}
                onChange={(event) => setForm({ ...form, label: event.target.value })}
                placeholder="e.g. Front board"
                invalid={Boolean(fieldErrors.label)}
              />
            </Field>
            <Field label="Stream URL" required error={fieldErrors.streamUrl} hint="RTSP or HTTP stream from the camera.">
              <Input
                value={form.streamUrl}
                onChange={(event) => setForm({ ...form, streamUrl: event.target.value })}
                placeholder="rtsp://192.168.1.20:554/stream1"
                invalid={Boolean(fieldErrors.streamUrl)}
              />
            </Field>
            <Field label="Classroom" error={fieldErrors.classroomId}>
              <SelectInput
                value={form.classroomId}
                onChange={(event) => setForm({ ...form, classroomId: event.target.value })}
                invalid={Boolean(fieldErrors.classroomId)}
              >
                <option value="">Unassigned</option>
                {(rooms?.items ?? []).map((room) => (
                  <option key={room.id} value={room.id}>
                    {room.name}
                  </option>
                ))}
              </SelectInput>
            </Field>
            <Field label="Connection status">
              <SelectInput value={form.status} onChange={(event) => setForm({ ...form, status: event.target.value })}>
                <option value="Online">Online</option>
                <option value="Offline">Offline</option>
              </SelectInput>
            </Field>
            {formError ? <span className="field__error">{formError}</span> : null}
          </form>
        </Modal>
      ) : null}

      {confirmDelete ? (
        <Modal
          title={`Remove ${confirmDelete.id}?`}
          text="The camera will be unassigned from its classroom and stop appearing in live monitoring."
          onClose={() => setConfirmDelete(null)}
          footer={
            <>
              <Button variant="ghost" onClick={() => setConfirmDelete(null)}>
                Keep camera
              </Button>
              <Button variant="danger" onClick={remove}>
                Remove camera
              </Button>
            </>
          }
        />
      ) : null}
    </AppShell>
  )
}
