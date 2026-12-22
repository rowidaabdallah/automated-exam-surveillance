import { API_BASE_URL } from './config'

const SESSION_KEY = 'aep.session'
const TOKEN_KEY = 'aep.token'

export class ApiError extends Error {
  constructor(message, status, payload, field) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.payload = payload
    if (field) this.field = field
  }
}

const FIELD_HINTS = [
  ['email', 'email'],
  ['password', 'password'],
  ['streamurl', 'streamUrl'],
  ['classroomid', 'classroomId'],
  ['fullname', 'name'],
]

function fieldFor(message) {
  const text = String(message || '').toLowerCase()
  const hit = FIELD_HINTS.find(([needle]) => text.includes(needle))
  return hit ? hit[1] : undefined
}

function endSession() {
  window.localStorage.removeItem(SESSION_KEY)
  window.localStorage.removeItem(TOKEN_KEY)
  if (window.location.hash !== '#/login') window.location.hash = '#/login'
}

export async function httpRequest(method, path, { query, body } = {}) {
  const url = API_BASE_URL.startsWith('http')
    ? new URL(API_BASE_URL + path)
    : new URL(API_BASE_URL + path, window.location.origin)

  if (query) {
    Object.entries(query).forEach(([key, value]) => {
      if (value !== undefined && value !== null && value !== '') url.searchParams.set(key, value)
    })
  }

  const headers = { Accept: 'application/json' }
  if (body !== undefined) headers['Content-Type'] = 'application/json'
  const token = window.localStorage.getItem(TOKEN_KEY)
  if (token) headers.Authorization = `Bearer ${token}`

  let response
  try {
    response = await fetch(url.toString(), {
      method,
      headers,
      body: body === undefined ? undefined : JSON.stringify(body),
    })
  } catch (error) {
    throw new ApiError(`Could not reach the API at ${API_BASE_URL}`, 0, error)
  }

  let payload = null
  if (response.status !== 204) {
    try {
      payload = await response.json()
    } catch {
      payload = null
    }
  }

  if (response.status === 401 && token) {
    endSession()
    throw new ApiError(payload?.message || 'Your session has expired. Sign in again.', 401, payload)
  }

  if (!response.ok || payload?.success === false) {
    const message = payload?.message || `Request failed (${response.status})`
    throw new ApiError(message, response.status, payload, fieldFor(message))
  }

  return payload ? payload.data : null
}
