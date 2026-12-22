import { Navigate, useLocation } from 'react-router-dom'
import { getSession, homeFor } from '../auth/session'

/**
 * Route guard: no session -> sign in; wrong role -> that role's dashboard.
 * Admin screens are admin-only, proctor screens are proctor-only.
 */
export default function RequireRole({ role, children }) {
  const location = useLocation()
  const session = getSession()

  if (!session?.user) {
    return <Navigate to="/login" replace state={{ from: location.pathname }} />
  }
  if (role && session.user.role !== role) {
    return <Navigate to={homeFor(session.user.role)} replace />
  }
  return children
}
