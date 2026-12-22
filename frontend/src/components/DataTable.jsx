import { EmptyState, ErrorState, LoadingState, Pagination } from './ui'

/**
 * One table component for every list screen.
 * columns: [{ key, header, render(row), width, align }]
 */
export default function DataTable({
  columns,
  rows,
  rowKey = 'id',
  loading,
  error,
  onRetry,
  empty,
  page,
  pages,
  total,
  perPage = 8,
  onPageChange,
  onRowClick,
}) {
  if (error) return <ErrorState text={error.message} onRetry={onRetry} />
  if (loading) return <LoadingState rows={Math.min(perPage, 6)} />
  if (!rows || rows.length === 0) return empty || <EmptyState />

  return (
    <>
      <div className="table-wrap">
        <table className="table">
          <thead>
            <tr>
              {columns.map((column) => (
                <th key={column.key} style={{ width: column.width, textAlign: column.align || 'left' }}>
                  {column.header}
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {rows.map((row) => (
              <tr
                key={row[rowKey]}
                onClick={onRowClick ? () => onRowClick(row) : undefined}
                style={onRowClick ? { cursor: 'pointer' } : undefined}
              >
                {columns.map((column) => (
                  <td key={column.key} style={{ textAlign: column.align || 'left' }}>
                    {column.render ? column.render(row) : row[column.key]}
                  </td>
                ))}
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      {onPageChange ? <Pagination page={page} pages={pages} total={total} perPage={perPage} onChange={onPageChange} /> : null}
    </>
  )
}
