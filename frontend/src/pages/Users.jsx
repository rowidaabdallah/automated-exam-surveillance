import { useState } from 'react'
import AppShell from '../components/AppShell'
import DataTable from '../components/DataTable'
import { useToast } from '../components/Toast'
import { Badge, Button, EmptyState, Field, IconButton, Input, Modal, PageHead, SearchBar, SelectInput } from '../components/ui'
import { useApi } from '../hooks/useApi'
import { api } from '../api'
import { getSession } from '../auth/session'

const EMPTY_FORM = { name: '', email: '', role: 'Proctor', password: 'proctor123' }

/** User Management — add, edit and deactivate users. */
export default function Users() {
  const [search, setSearch] = useState('')
  const [role, setRole] = useState('All')
  const [page, setPage] = useState(1)
  const { data, loading, error, reload } = useApi(() => api.users.list({ search, role, page }), [search, role, page])
  const [modal, setModal] = useState(null) // { mode: 'add' | 'edit', user }
  const [form, setForm] = useState(EMPTY_FORM)
  const [fieldErrors, setFieldErrors] = useState({})
  const [formError, setFormError] = useState('')
  const [saving, setSaving] = useState(false)
  const { notify } = useToast()
  const me = getSession()?.user

  const openAdd = () => {
    setForm(EMPTY_FORM)
    setFieldErrors({})
    setFormError('')
    setModal({ mode: 'add' })
  }

  const openEdit = (user) => {
    setForm({ name: user.name, email: user.email, role: user.role, password: '' })
    setFieldErrors({})
    setFormError('')
    setModal({ mode: 'edit', user })
  }

  const save = async (event) => {
    event.preventDefault()
    setSaving(true)
    setFieldErrors({})
    setFormError('')
    try {
      if (modal.mode === 'add') {
        await api.users.create(form)
        notify('User added')
      } else {
        const patch = { name: form.name, email: form.email, role: form.role }
        await api.users.update(modal.user.id, patch)
        notify('User updated')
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

  const toggleStatus = async (user) => {
    const next = user.status === 'Active' ? 'Inactive' : 'Active'
    try {
      await api.users.update(user.id, { status: next })
      notify(next === 'Active' ? `${user.name} activated` : `${user.name} deactivated`)
      reload()
    } catch (toggleError) {
      notify(toggleError.message, 'error')
    }
  }

  const columns = [
    { key: 'name', header: 'Name', width: '26%', render: (row) => <span className="table__name">{row.name}</span> },
    { key: 'email', header: 'Email', width: '28%' },
    { key: 'role', header: 'Role', width: '14%', render: (row) => <Badge dot={false}>{row.role}</Badge> },
    { key: 'status', header: 'Status', width: '16%', render: (row) => <Badge>{row.status}</Badge> },
    {
      key: 'actions',
      header: 'Actions',
      align: 'right',
      render: (row) => (
        <div className="table__actions">
          <IconButton icon="pencil" label={`Edit ${row.name}`} onClick={() => openEdit(row)} />
          <IconButton
            icon={row.status === 'Active' ? 'close' : 'check'}
            label={row.status === 'Active' ? `Deactivate ${row.name}` : `Activate ${row.name}`}
            danger={row.status === 'Active'}
            onClick={() => toggleStatus(row)}
            disabled={row.email === me?.email}
            style={row.email === me?.email ? { opacity: 0.35, cursor: 'not-allowed' } : undefined}
          />
        </div>
      ),
    },
  ]

  return (
    <AppShell title="User Management">
      <PageHead
        title="Users"
        sub="Add, edit and deactivate the people who can access the system."
        actions={
          <Button icon="plus" onClick={openAdd}>
            Add User
          </Button>
        }
      />

      <div className="toolbar">
        <SearchBar
          value={search}
          onChange={(value) => {
            setSearch(value)
            setPage(1)
          }}
          placeholder="Search by name or email..."
        />
        <SelectInput
          value={role}
          onChange={(event) => {
            setRole(event.target.value)
            setPage(1)
          }}
          style={{ width: 150 }}
          aria-label="Filter by role"
        >
          <option value="All">All roles</option>
          <option value="Admin">Admin</option>
          <option value="Proctor">Proctor</option>
        </SelectInput>
      </div>

      <div className="card">
        <DataTable
          columns={columns}
          rows={data?.items}
          loading={loading}
          error={error}
          onRetry={reload}
          page={data?.page}
          pages={data?.pages}
          total={data?.total}
          perPage={8}
          onPageChange={setPage}
          empty={<EmptyState icon="users" title="No users found" text="Try a different search, or add a new user." />}
        />
      </div>

      {modal ? (
        <Modal
          title={modal.mode === 'add' ? 'Add user' : 'Edit user'}
          text={
            modal.mode === 'add'
              ? 'New users can sign in with the password you set here.'
              : 'Changes take effect on the next sign in.'
          }
          onClose={() => setModal(null)}
          footer={
            <>
              <Button variant="ghost" onClick={() => setModal(null)}>
                Cancel
              </Button>
              <Button type="submit" form="user-form" disabled={saving}>
                {saving ? 'Saving…' : modal.mode === 'add' ? 'Add user' : 'Save changes'}
              </Button>
            </>
          }
        >
          <form id="user-form" onSubmit={save} style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
            <Field label="Full name" required error={fieldErrors.name}>
              <Input
                value={form.name}
                onChange={(event) => setForm({ ...form, name: event.target.value })}
                placeholder="e.g. Mona Adel"
                invalid={Boolean(fieldErrors.name)}
              />
            </Field>
            <Field label="Email" required error={fieldErrors.email}>
              <Input
                type="email"
                value={form.email}
                onChange={(event) => setForm({ ...form, email: event.target.value })}
                placeholder="name@uni.edu"
                invalid={Boolean(fieldErrors.email)}
              />
            </Field>
            <Field label="Role" required>
              <SelectInput
                value={form.role}
                onChange={(event) =>
                  setForm({
                    ...form,
                    role: event.target.value,
                    password: modal.mode === 'add' ? (event.target.value === 'Admin' ? 'admin123' : 'proctor123') : form.password,
                  })
                }
              >
                <option value="Admin">Admin</option>
                <option value="Proctor">Proctor</option>
              </SelectInput>
            </Field>
            {modal.mode === 'add' ? (
              <Field label="Password" required error={fieldErrors.password} hint="Shared with the user so they can sign in.">
                <Input value={form.password} onChange={(event) => setForm({ ...form, password: event.target.value })} />
              </Field>
            ) : null}
            {formError ? <span className="field__error">{formError}</span> : null}
          </form>
        </Modal>
      ) : null}
    </AppShell>
  )
}
