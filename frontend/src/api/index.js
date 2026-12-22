import { ApiError, httpRequest } from './http'

const ROLE_LABELS = { ADMIN: 'Admin', PROCTOR: 'Proctor' }
const ROLE_ENUMS = { Admin: 'ADMIN', Proctor: 'PROCTOR' }
const CLASSROOM_LABELS = { AVAILABLE: 'Available', UNAVAILABLE: 'Unavailable', IN_SESSION: 'In session' }
const CAMERA_LABELS = { ONLINE: 'Online', OFFLINE: 'Offline' }
const SESSION_LABELS = { SCHEDULED: 'Scheduled', ACTIVE: 'Active', COMPLETED: 'Completed' }
const ALERT_LABELS = { PENDING: 'Pending', REVIEWED: 'Reviewed', CONFIRMED: 'Confirmed', FALSE_POSITIVE: 'False Positive' }
const ALERT_ENUMS = { Pending: 'PENDING', Reviewed: 'REVIEWED', Confirmed: 'CONFIRMED', 'False Positive': 'FALSE_POSITIVE' }

const userView = (user) => ({
  id: user.id,
  name: user.fullName,
  email: user.email,
  role: ROLE_LABELS[user.role] || user.role,
  status: user.active ? 'Active' : 'Inactive',
})

const ACTIVITY_TOKENS = [
  [/\bFALSE_POSITIVE\b/g, 'False Positive'],
  [/\bPENDING\b/g, 'Pending'],
  [/\bREVIEWED\b/g, 'Reviewed'],
  [/\bCONFIRMED\b/g, 'Confirmed'],
  [/\bPROCTOR\b/g, 'Proctor'],
  [/\bADMIN\b/g, 'Admin'],
]

const readableActivity = (text) =>
  ACTIVITY_TOKENS.reduce((value, [pattern, label]) => value.replace(pattern, label), String(text || ''))

const activityView = (entry) => ({
  id: entry.id,
  actor: entry.userName || 'System',
  action: readableActivity(entry.activity),
  timestamp: entry.timestamp,
})

const classroomView = (room, activeSessionId = null) => ({
  id: room.id,
  name: room.name,
  building: room.building || '—',
  capacity: room.capacity,
  status: CLASSROOM_LABELS[room.status] || room.status,
  availability: room.status === 'UNAVAILABLE' ? 'Unavailable' : 'Available',
  cameraCount: room.cameraCount ?? (room.cameras ? room.cameras.length : 0),
  activeSessionId: room.activeSessionId ?? activeSessionId,
})

const cameraView = (camera) => ({
  id: String(camera.id),
  label: camera.name,
  classroomId: camera.classroomId === null || camera.classroomId === undefined ? '' : String(camera.classroomId),
  classroomName: camera.classroomName || null,
  streamUrl: camera.streamUrl,
  status: CAMERA_LABELS[camera.status] || camera.status,
})

const sessionView = (session) => ({
  id: session.id,
  classroomId: session.classroomId,
  classroomName: session.classroomName || '—',
  startedAt: session.startTime,
  endedAt: session.endTime,
  status: SESSION_LABELS[session.status] || session.status,
})

const ALERT_LABEL = 'Suspicious activity'

const alertView = (alert) => ({
  id: alert.id,
  type: alert.objectType ? ALERT_LABEL : 'Detection',
  cameraId: alert.cameraName || String(alert.cameraId),
  cameraLabel: alert.cameraName,
  classroomName: alert.classroomName,
  sessionId: alert.sessionId,
  trackingId: alert.trackingId,
  timestamp: alert.detectedAt,
  status: ALERT_LABELS[alert.status] || alert.status,
  confidence: alert.confidence === null || alert.confidence === undefined ? 0 : Math.round(alert.confidence * 100),
  frame: alert.frameBase64 ? `data:image/jpeg;base64,${alert.frameBase64}` : null,
  box: alert.boxX1 === null || alert.boxX1 === undefined
    ? null
    : { x1: alert.boxX1, y1: alert.boxY1, x2: alert.boxX2, y2: alert.boxY2 },
})

const pageView = (page) => ({
  items: page.content,
  page: page.page + 1,
  pages: Math.max(1, page.totalPages),
  total: page.totalElements,
})

const classroomBody = (classroom) => ({
  name: classroom.name,
  building: classroom.building,
  capacity: classroom.capacity === '' || classroom.capacity === null || classroom.capacity === undefined
    ? null
    : Number(classroom.capacity),
  status: classroom.availability === 'Unavailable' ? 'UNAVAILABLE' : 'AVAILABLE',
})

const cameraBody = (camera) => {
  const name = String(camera.label || '').trim()
  const streamUrl = String(camera.streamUrl || '').trim()
  if (!name) throw new ApiError('Camera name is required', 422, null, 'label')
  if (!/^(rtsp|rtsps|http|https):\/\//i.test(streamUrl)) {
    throw new ApiError('Stream URL must start with rtsp://, rtsps://, http:// or https://', 422, null, 'streamUrl')
  }
  if (!camera.classroomId) throw new ApiError('Choose a classroom for this camera', 422, null, 'classroomId')
  return {
    name,
    streamUrl,
    status: camera.status === 'Offline' ? 'OFFLINE' : 'ONLINE',
    classroomId: Number(camera.classroomId),
  }
}

const activeSessionMap = async () => {
  const sessions = await httpRequest('GET', '/api/sessions/active')
  return new Map(sessions.map((session) => [session.classroomId, session.id]))
}

export const api = {
  auth: {
    login: async (credentials) => {
      const data = await httpRequest('POST', '/api/auth/login', { body: credentials })
      return { token: data.token, user: userView(data.user) }
    },
  },

  admin: {
    dashboard: async () => {
      const data = await httpRequest('GET', '/api/dashboard/admin')
      return {
        stats: {
          totalUsers: data.totalUsers,
          classrooms: data.totalClassrooms,
          cameras: data.totalCameras,
          activeSessions: data.activeSessions,
        },
        recentActivity: (data.recentActivities || []).map(activityView),
      }
    },
  },

  proctor: {
    dashboard: async () => {
      const [data, rooms, activeSessions] = await Promise.all([
        httpRequest('GET', '/api/dashboard/proctor'),
        httpRequest('GET', '/api/classrooms', { query: { page: 0, size: 100 } }),
        httpRequest('GET', '/api/sessions/active'),
      ])
      const active = new Map(activeSessions.map((session) => [session.classroomId, session.id]))
      return {
        stats: {
          availableClassrooms: data.availableClassrooms,
          activeSessions: data.activeSessions,
          cameras: data.onlineCameras,
          newAlerts: data.pendingAlerts,
        },
        rooms: rooms.content.map((room) => classroomView(room, active.get(room.id))),
        activeSessions: activeSessions.map(sessionView),
      }
    },
  },

  users: {
    list: async (query = {}) => {
      const data = await httpRequest('GET', '/api/users', {
        query: {
          search: query.search,
          role: ROLE_ENUMS[query.role],
          page: Math.max(0, (Number(query.page) || 1) - 1),
          size: 8,
        },
      })
      return { ...pageView(data), items: data.content.map(userView) }
    },
    create: async (user) => {
      const created = await httpRequest('POST', '/api/users', {
        body: {
          fullName: user.name,
          email: user.email,
          password: user.password,
          role: ROLE_ENUMS[user.role] || 'PROCTOR',
        },
      })
      return userView(created)
    },
    update: async (id, patch) => {
      if (patch.status) {
        const updated = await httpRequest('PATCH', `/api/users/${id}/status`, {
          body: { active: patch.status === 'Active' },
        })
        return userView(updated)
      }
      const updated = await httpRequest('PUT', `/api/users/${id}`, {
        body: { fullName: patch.name, email: patch.email, role: ROLE_ENUMS[patch.role] || 'PROCTOR' },
      })
      return userView(updated)
    },
  },

  classrooms: {
    list: async (query = {}) => {
      const data = await httpRequest('GET', '/api/classrooms', {
        query: { search: query.search, page: 0, size: 100 },
      })
      const active = data.content.some((room) => room.status === 'IN_SESSION') ? await activeSessionMap() : new Map()
      return {
        ...pageView(data),
        items: data.content.map((room) => classroomView(room, active.get(room.id))),
      }
    },
    get: async (id) => {
      const data = await httpRequest('GET', `/api/classrooms/${id}`)
      return { ...classroomView(data), cameras: (data.cameras || []).map(cameraView) }
    },
    create: async (classroom) => {
      const created = await httpRequest('POST', '/api/classrooms', { body: classroomBody(classroom) })
      return classroomView(created)
    },
    update: async (id, patch) => {
      const updated = await httpRequest('PUT', `/api/classrooms/${id}`, { body: classroomBody(patch) })
      return classroomView(updated)
    },
    remove: async (id) => {
      await httpRequest('DELETE', `/api/classrooms/${id}`)
      return { id, deleted: true }
    },
  },

  cameras: {
    list: async (query = {}) => {
      const data = await httpRequest('GET', '/api/cameras', {
        query: { search: query.search, classroomId: query.classroomId, page: 0, size: 100 },
      })
      return { items: data.content.map(cameraView), total: data.totalElements }
    },
    create: async (camera) => {
      const created = await httpRequest('POST', '/api/cameras', { body: cameraBody(camera) })
      return cameraView(created)
    },
    update: async (id, patch) => {
      const updated = await httpRequest('PUT', `/api/cameras/${id}`, { body: cameraBody(patch) })
      return cameraView(updated)
    },
    remove: async (id) => {
      await httpRequest('DELETE', `/api/cameras/${id}`)
      return { id, deleted: true }
    },
  },

  activity: {
    list: async (query = {}) => {
      const data = await httpRequest('GET', '/api/activity-logs', { query: { page: 0, size: 100 } })
      const search = String(query.search || '').trim().toLowerCase()
      let rows = data.content.map(activityView)
      if (search) rows = rows.filter((row) => `${row.actor} ${row.action}`.toLowerCase().includes(search))
      if (query.from) rows = rows.filter((row) => String(row.timestamp).slice(0, 10) >= query.from)
      if (query.to) rows = rows.filter((row) => String(row.timestamp).slice(0, 10) <= query.to)

      const perPage = 8
      const pages = Math.max(1, Math.ceil(rows.length / perPage))
      const page = Math.min(Math.max(1, Number(query.page) || 1), pages)
      return {
        items: rows.slice((page - 1) * perPage, page * perPage),
        page,
        pages,
        total: rows.length,
      }
    },
  },

  sessions: {
    list: async () => {
      const [current, previous] = await Promise.all([
        httpRequest('GET', '/api/sessions/active'),
        httpRequest('GET', '/api/sessions/previous'),
      ])
      return { current: current.map(sessionView), previous: previous.map(sessionView) }
    },
    start: async (classroomId) => {
      const created = await httpRequest('POST', '/api/sessions/start', { body: { classroomId: Number(classroomId) } })
      return sessionView(created)
    },
    end: async (id) => {
      const ended = await httpRequest('PATCH', `/api/sessions/${id}/end`)
      return sessionView(ended)
    },
  },

  monitoring: {
    load: async () => {
      const active = await httpRequest('GET', '/api/sessions/active')
      const feeds = await Promise.all(
        active.map(async (session) => {
          const cameras = await httpRequest('GET', '/api/cameras', {
            query: { classroomId: session.classroomId, page: 0, size: 100 },
          })
          return cameras.content.map((camera) => ({
            cameraId: camera.name || String(camera.id),
            label: camera.name,
            classroomId: session.classroomId,
            classroomName: session.classroomName,
            streamUrl: camera.streamUrl,
            status: CAMERA_LABELS[camera.status] || camera.status,
            sessionId: session.id,
          }))
        }),
      )
      return { sessions: active.map(sessionView), feeds: feeds.flat() }
    },
  },

  alerts: {
    list: async (query = {}) => {
      const status = ALERT_ENUMS[query.status]
      const [items, pending, reviewed, confirmed, falsePositive] = await Promise.all([
        httpRequest('GET', '/api/alerts', { query: { status, page: 0, size: 100 } }),
        httpRequest('GET', '/api/alerts', { query: { status: 'PENDING', page: 0, size: 1 } }),
        httpRequest('GET', '/api/alerts', { query: { status: 'REVIEWED', page: 0, size: 1 } }),
        httpRequest('GET', '/api/alerts', { query: { status: 'CONFIRMED', page: 0, size: 1 } }),
        httpRequest('GET', '/api/alerts', { query: { status: 'FALSE_POSITIVE', page: 0, size: 1 } }),
      ])

      const counts = {
        Pending: pending.totalElements,
        Reviewed: reviewed.totalElements,
        Confirmed: confirmed.totalElements,
        'False Positive': falsePositive.totalElements,
      }
      counts.All = counts.Pending + counts.Reviewed + counts.Confirmed + counts['False Positive']

      const search = String(query.search || '').trim().toLowerCase()
      const rows = items.content.map(alertView)
      return {
        items: search ? rows.filter((row) => `${row.type} ${row.cameraId}`.toLowerCase().includes(search)) : rows,
        counts,
      }
    },
    ids: async () => {
      const page = await httpRequest('GET', '/api/alerts', { query: { page: 0, size: 100 } })
      return (page.content || []).map((row) => row.id)
    },
    pendingCount: async () => {
      const page = await httpRequest('GET', '/api/alerts', { query: { status: 'PENDING', page: 0, size: 1 } })
      return page.totalElements || 0
    },
    get: async (id) => alertView(await httpRequest('GET', `/api/alerts/${id}`)),
    latest: async () => {
      const page = await httpRequest('GET', '/api/alerts', { query: { page: 0, size: 50 } })
      return (page.content || []).map(alertView)
    },
    update: async (id, patch) => {
      const updated = await httpRequest('PATCH', `/api/alerts/${id}/status`, {
        body: { status: ALERT_ENUMS[patch.status] || 'PENDING' },
      })
      return alertView(updated)
    },
  },
}
