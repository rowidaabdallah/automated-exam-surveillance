import { useState } from 'react'
import AppShell from '../components/AppShell'
import DataTable from '../components/DataTable'
import { EmptyState, Input, PageHead, SearchBar } from '../components/ui'
import { useApi } from '../hooks/useApi'
import { api } from '../api'
import { daysAgo, formatDateTime } from '../utils/format'

/** Activity Logs — user, activity, timestamp, with search and a date filter. */
export default function ActivityLogs() {
  const [search, setSearch] = useState('')
  const [from, setFrom] = useState(daysAgo(7))
  const [to, setTo] = useState(daysAgo(0))
  const [page, setPage] = useState(1)
  const { data, loading, error, reload } = useApi(() => api.activity.list({ search, from, to, page }), [search, from, to, page])

  const columns = [
    { key: 'actor', header: 'User', width: '22%', render: (row) => <span className="table__name">{row.actor}</span> },
    { key: 'action', header: 'Activity', width: '48%' },
    { key: 'timestamp', header: 'Timestamp', render: (row) => <span className="table__muted">{formatDateTime(row.timestamp)}</span> },
  ]

  return (
    <AppShell title="Activity Logs">
      <PageHead hideTitle title="Activity Logs" sub="Everything that happened in the system, newest first." />

      <div className="toolbar">
        <SearchBar
          value={search}
          onChange={(value) => {
            setSearch(value)
            setPage(1)
          }}
          placeholder="Search by user or activity..."
        />
        <div className="row" style={{ gap: 8 }}>
          <Input
            type="date"
            value={from}
            onChange={(event) => {
              setFrom(event.target.value)
              setPage(1)
            }}
            style={{ width: 160 }}
            aria-label="From date"
          />
          <span className="muted" style={{ fontSize: 12.5 }}>
            to
          </span>
          <Input
            type="date"
            value={to}
            onChange={(event) => {
              setTo(event.target.value)
              setPage(1)
            }}
            style={{ width: 160 }}
            aria-label="To date"
          />
        </div>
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
          empty={<EmptyState icon="activity" title="No activity in this range" text="Change the dates or clear the search to see more." />}
        />
      </div>
    </AppShell>
  )
}
