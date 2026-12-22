import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import AppShell from '../components/AppShell'
import DataTable from '../components/DataTable'
import { Badge, EmptyState, PageHead, SearchBar } from '../components/ui'
import { useApi } from '../hooks/useApi'
import { api } from '../api'

/** Proctor Classrooms — read-only list; selecting a room opens its details. */
export default function ProctorClassrooms() {
  const [search, setSearch] = useState('')
  const { data, loading, error, reload } = useApi(() => api.classrooms.list({ search }), [search])
  const navigate = useNavigate()

  const columns = [
    {
      key: 'name',
      header: 'Classroom',
      width: '34%',
      render: (row) => (
        <>
          <div className="table__name">{row.name}</div>
          <div className="table__sub">
            {row.id} · {row.building}
          </div>
        </>
      ),
    },
    { key: 'cameras', header: 'Cameras', width: '20%', render: (row) => `${row.cameraCount} assigned` },
    { key: 'status', header: 'Availability', width: '20%', render: (row) => <Badge>{row.status}</Badge> },
    {
      key: 'action',
      header: '',
      align: 'right',
      render: () => <span className="link muted">Open →</span>,
    },
  ]

  return (
    <AppShell title="Classrooms">
      <PageHead hideTitle title="Classrooms" sub="Choose a classroom to inspect its cameras." />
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
          onRowClick={(row) => navigate(`/proctor/classrooms/${row.id}`)}
          empty={<EmptyState icon="school" title="No classrooms found" />}
        />
      </div>
    </AppShell>
  )
}
