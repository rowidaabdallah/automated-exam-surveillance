import { useState } from 'react'
import AppShell from '../components/AppShell'
import DataTable from '../components/DataTable'
import { useToast } from '../components/Toast'
import { Badge, Button, EmptyState, Field, IconButton, Input, Modal, PageHead, SearchBar, SelectInput } from '../components/ui'
import { useApi } from '../hooks/useApi'
import { api } from '../api'

const EMPTY_FORM = { name: '', building: 'Block A', capacity: 25, availability: 'Available' }

/** Classroom Management — add, edit and delete classrooms. */
export default function AdminClassrooms() {
  const [search, setSearch] = useState('')
  const { data, loading, error, reload } = useApi(() => api.classrooms.list({ search }), [search])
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

  const openEdit = (room) => {
    setForm({ name: room.name, building: room.building, capacity: room.capacity, availability: room.availability })
    setFieldErrors({})
    setFormError('')
    setModal({ mode: 'edit', room })
  }

  const save = async (event) => {
    event.preventDefault()
    setSaving(true)
    setFieldErrors({})
    setFormError('')
    try {
      if (modal.mode === 'add') {
        await api.classrooms.create(form)
        notify('Classroom added')
      } else {
        await api.classrooms.update(modal.room.id, form)
        notify('Classroom updated')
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
      await api.classrooms.remove(confirmDelete.id)
      notify('Classroom deleted')
      setConfirmDelete(null)
      reload()
    } catch (deleteError) {
      notify(deleteError.message, 'error')
      setConfirmDelete(null)
    }
  }

  const columns = [
    {
      key: 'name',
      header: 'Name',
      width: '30%',
      render: (row) => (
        <>
          <div className="table__name">{row.name}</div>
          <div className="table__sub">
            {row.id} · {row.building}
          </div>
        </>
      ),
    },
    { key: 'cameras', header: 'Cameras', width: '14%', render: (row) => `${row.cameraCount} assigned` },
    { key: 'capacity', header: 'Capacity', width: '12%', render: (row) => `${row.capacity} seats` },
    { key: 'status', header: 'Availability', width: '16%', render: (row) => <Badge>{row.status}</Badge> },
    {
      key: 'actions',
      header: 'Actions',
      align: 'right',
      render: (row) => (
        <div className="table__actions">
          <IconButton icon="pencil" label={`Edit ${row.name}`} onClick={() => openEdit(row)} />
          <IconButton icon="trash" label={`Delete ${row.name}`} danger onClick={() => setConfirmDelete(row)} />
        </div>
      ),
    },
  ]

  return (
    <AppShell title="Classroom Management">
      <PageHead
        title="Classrooms"
        sub="Rooms available for exams, with their assigned cameras."
        actions={
          <Button icon="plus" onClick={openAdd}>
            Add Classroom
          </Button>
        }
      />

      <div className="toolbar">
        <SearchBar value={search} onChange={setSearch} placeholder="Search classrooms..." />
      </div>

      <div className="card">
        <DataTable
          columns={columns}
          rows={data?.items}
          loading={loading}
          error={error}
          onRetry={reload}
          empty={<EmptyState icon="school" title="No classrooms found" text="Add a classroom to start assigning cameras." />}
        />
      </div>

      {modal ? (
        <Modal
          title={modal.mode === 'add' ? 'Add classroom' : 'Edit classroom'}
          onClose={() => setModal(null)}
          footer={
            <>
              <Button variant="ghost" onClick={() => setModal(null)}>
                Cancel
              </Button>
              <Button type="submit" form="classroom-form" disabled={saving}>
                {saving ? 'Saving…' : modal.mode === 'add' ? 'Add classroom' : 'Save changes'}
              </Button>
            </>
          }
        >
          <form id="classroom-form" onSubmit={save} style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
            <Field label="Classroom name" required error={fieldErrors.name}>
              <Input
                value={form.name}
                onChange={(event) => setForm({ ...form, name: event.target.value })}
                placeholder="e.g. Classroom E"
                invalid={Boolean(fieldErrors.name)}
              />
            </Field>
            <Field label="Building">
              <Input value={form.building} onChange={(event) => setForm({ ...form, building: event.target.value })} />
            </Field>
            <Field label="Capacity">
              <Input
                type="number"
                min="1"
                value={form.capacity}
                onChange={(event) => setForm({ ...form, capacity: event.target.value })}
              />
            </Field>
            <Field label="Availability">
              <SelectInput value={form.availability} onChange={(event) => setForm({ ...form, availability: event.target.value })}>
                <option value="Available">Available</option>
                <option value="Unavailable">Unavailable</option>
              </SelectInput>
            </Field>
            {formError ? <span className="field__error">{formError}</span> : null}
          </form>
        </Modal>
      ) : null}

      {confirmDelete ? (
        <Modal
          title={`Delete ${confirmDelete.name}?`}
          text="This cannot be undone. Classrooms with an active exam session or assigned cameras cannot be deleted."
          onClose={() => setConfirmDelete(null)}
          footer={
            <>
              <Button variant="ghost" onClick={() => setConfirmDelete(null)}>
                Keep classroom
              </Button>
              <Button variant="danger" onClick={remove}>
                Delete classroom
              </Button>
            </>
          }
        />
      ) : null}
    </AppShell>
  )
}
