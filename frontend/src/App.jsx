import { HashRouter, Navigate, Route, Routes } from 'react-router-dom'
import AlertNotifications from './components/AlertNotifications'
import RequireRole from './components/RequireRole'
import SignIn from './pages/SignIn'
import AdminDashboard from './pages/AdminDashboard'
import Users from './pages/Users'
import AdminClassrooms from './pages/AdminClassrooms'
import Cameras from './pages/Cameras'
import ActivityLogs from './pages/ActivityLogs'
import ProctorDashboard from './pages/ProctorDashboard'
import ProctorClassrooms from './pages/ProctorClassrooms'
import ClassroomDetails from './pages/ClassroomDetails'
import ExamSessions from './pages/ExamSessions'
import LiveMonitoring from './pages/LiveMonitoring'
import Alerts from './pages/Alerts'
import AlertDetails from './pages/AlertDetails'

/**
 * Routes. HashRouter keeps the static build working on any host (and straight
 * from disk) with no server rewrite rules.
 *
 * /admin/* is admin-only, /proctor/* is proctor-only.
 */
export default function App() {
  const admin = (element) => <RequireRole role="Admin">{element}</RequireRole>
  const proctor = (element) => <RequireRole role="Proctor">{element}</RequireRole>

  return (
    <HashRouter>
      <AlertNotifications />
      <Routes>
        <Route path="/" element={<Navigate to="/login" replace />} />
        <Route path="/login" element={<SignIn />} />

        <Route path="/admin" element={admin(<AdminDashboard />)} />
        <Route path="/admin/users" element={admin(<Users />)} />
        <Route path="/admin/classrooms" element={admin(<AdminClassrooms />)} />
        <Route path="/admin/cameras" element={admin(<Cameras />)} />
        <Route path="/admin/activity" element={admin(<ActivityLogs />)} />

        <Route path="/proctor" element={proctor(<ProctorDashboard />)} />
        <Route path="/proctor/classrooms" element={proctor(<ProctorClassrooms />)} />
        <Route path="/proctor/classrooms/:id" element={proctor(<ClassroomDetails />)} />
        <Route path="/proctor/sessions" element={proctor(<ExamSessions />)} />
        <Route path="/proctor/live" element={proctor(<LiveMonitoring />)} />
        <Route path="/proctor/alerts" element={proctor(<Alerts />)} />
        <Route path="/proctor/alerts/:id" element={proctor(<AlertDetails />)} />

        <Route path="*" element={<Navigate to="/login" replace />} />
      </Routes>
    </HashRouter>
  )
}
