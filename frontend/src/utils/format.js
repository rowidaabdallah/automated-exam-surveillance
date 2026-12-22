export const MONTHS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec']

/** 09:42 AM */
export function formatTime(value) {
  if (!value) return '—'
  const date = new Date(value)
  return date.toLocaleTimeString('en-US', { hour: '2-digit', minute: '2-digit', hour12: true })
}

/** 09:42:07 AM */
export function formatClock(value) {
  if (!value) return '—'
  const date = new Date(value)
  return date.toLocaleTimeString('en-US', { hour: '2-digit', minute: '2-digit', second: '2-digit', hour12: true })
}

/** 11 Dec 2026, 09:42 AM */
export function formatDateTime(value) {
  if (!value) return '—'
  const date = new Date(value)
  return `${date.getDate()} ${MONTHS[date.getMonth()]} ${date.getFullYear()}, ${formatTime(value)}`
}

/** 11 Dec 2026 */
export function formatDate(value) {
  if (!value) return '—'
  const date = new Date(value)
  return `${date.getDate()} ${MONTHS[date.getMonth()]} ${date.getFullYear()}`
}

/** 2 min ago */
export function timeAgo(value) {
  if (!value) return '—'
  const seconds = Math.max(0, Math.round((Date.now() - new Date(value).getTime()) / 1000))
  if (seconds < 60) return 'just now'
  const minutes = Math.round(seconds / 60)
  if (minutes < 60) return `${minutes} min ago`
  const hours = Math.round(minutes / 60)
  if (hours < 24) return `${hours} hr${hours > 1 ? 's' : ''} ago`
  const days = Math.round(hours / 24)
  return `${days} day${days > 1 ? 's' : ''} ago`
}

/** yyyy-mm-dd for <input type="date"> */
export function toDateInput(date) {
  return date.toISOString().slice(0, 10)
}

export function daysAgo(days) {
  const date = new Date()
  date.setDate(date.getDate() - days)
  return toDateInput(date)
}

/** elapsed time between two ISO stamps, e.g. 1h 12m */
export function duration(start, end) {
  if (!start) return '—'
  const to = end ? new Date(end).getTime() : Date.now()
  const minutes = Math.max(0, Math.round((to - new Date(start).getTime()) / 60000))
  const hours = Math.floor(minutes / 60)
  return hours > 0 ? `${hours}h ${minutes % 60}m` : `${minutes}m`
}
