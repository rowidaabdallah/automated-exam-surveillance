const SESSION_KEY = 'aep.session'
const TOKEN_KEY = 'aep.token'

export function getSession() {
  try {
    return JSON.parse(window.localStorage.getItem(SESSION_KEY) || 'null')
  } catch {
    return null
  }
}

export function setSession(session) {
  window.localStorage.setItem(SESSION_KEY, JSON.stringify(session))
  if (session?.token) window.localStorage.setItem(TOKEN_KEY, session.token)
}

export function clearSession() {
  window.localStorage.removeItem(SESSION_KEY)
  window.localStorage.removeItem(TOKEN_KEY)
}

export function currentRole() {
  return getSession()?.user?.role || null
}

export const homeFor = (role) => (role === 'Admin' ? '/admin' : '/proctor')
