import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import Icon from '../components/Icon'
import { Button, Field, Input } from '../components/ui'
import { api } from '../api'
import { homeFor, setSession } from '../auth/session'

const DEMO_HINTS = [
  { role: 'Admin', email: 'admin@invigi.com', password: 'Admin@12345' },
  { role: 'Proctor', email: 'proctor@invigi.com', password: 'Proctor@12345' },
]

export default function SignIn() {
  const navigate = useNavigate()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [reveal, setReveal] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  const submit = async (event) => {
    event.preventDefault()
    setError('')

    if (!email.trim()) return setError('Enter your email address')
    if (!password) return setError('Enter your password')

    setBusy(true)
    try {
      const { token, user } = await api.auth.login({ email, password })
      setSession({ token, user })
      navigate(homeFor(user.role), { replace: true })
    } catch (loginError) {
      setError(loginError.message || 'Could not sign in')
      setBusy(false)
    }
  }

  const useHint = (hint) => {
    setEmail(hint.email)
    setPassword(hint.password)
    setError('')
  }

  return (
    <div className="signin">
      <section className="signin__art">
        <img className="signin__art-img" src="/assets/signin-bg.png" alt="" />
        <div className="signin__art-inner">
          <div className="signin__brand">
            <span className="signin__shield">
              <Icon name="camera" size={28} strokeWidth={1.6} />
            </span>
            <h1 className="signin__title">
              AI Exam
              <span>Proctoring</span>
            </h1>
          </div>

          <p className="signin__tagline">Smart Monitoring. Fair Exams.</p>
          <div className="signin__rule" />

          <div className="signin__features">
            <div className="feature">
              <span className="feature__icon">
                <Icon name="cpu" size={19} strokeWidth={1.7} />
              </span>
              <div>
                <div className="feature__title">AI-Powered Detection</div>
                <p className="feature__text">Detect prohibited objects and suspicious behavior</p>
              </div>
            </div>
            <div className="feature">
              <span className="feature__icon">
                <Icon name="video" size={19} strokeWidth={1.7} />
              </span>
              <div>
                <div className="feature__title">Real-Time Monitoring</div>
                <p className="feature__text">Live camera feeds and instant alerts</p>
              </div>
            </div>
            <div className="feature">
              <span className="feature__icon">
                <Icon name="shieldCheck" size={19} strokeWidth={1.7} />
              </span>
              <div>
                <div className="feature__title">Secure &amp; Reliable</div>
                <p className="feature__text">Keep your exams safe and transparent</p>
              </div>
            </div>
          </div>
        </div>
      </section>

      <section className="signin__panel">
        <form className="signin__card" onSubmit={submit} noValidate>
          <div className="signin__card-icon">
            <Icon name="users" size={34} strokeWidth={1.6} />
          </div>
          <h2 className="signin__card-title">Sign In</h2>
          <p className="signin__card-sub">Access your dashboard to continue</p>

          <div className="signin__form">
            <Field label="Email address" required>
              <Input
                type="email"
                value={email}
                onChange={(event) => setEmail(event.target.value)}
                placeholder="you@uni.edu"
                autoComplete="username"
                invalid={Boolean(error) && !email.trim()}
              />
            </Field>

            <Field label="Password" required>
              <div style={{ position: 'relative' }}>
                <Input
                  type={reveal ? 'text' : 'password'}
                  value={password}
                  onChange={(event) => setPassword(event.target.value)}
                  placeholder="Your password"
                  autoComplete="current-password"
                  invalid={Boolean(error) && !password}
                  style={{ paddingRight: 44 }}
                />
                <button
                  type="button"
                  className="icon-btn"
                  onClick={() => setReveal((value) => !value)}
                  aria-label={reveal ? 'Hide password' : 'Show password'}
                  style={{ position: 'absolute', right: 5, top: 5 }}
                >
                  <Icon name={reveal ? 'eyeOff' : 'eye'} size={16} />
                </button>
              </div>
            </Field>

            {error ? (
              <div className="signin__error" role="alert">
                <Icon name="alertCircle" size={15} />
                {error}
              </div>
            ) : null}

            <Button type="submit" block className="signin__submit" disabled={busy} icon={busy ? undefined : 'arrowRight'}>
              {busy ? 'Signing in…' : 'Sign In'}
            </Button>
          </div>

          <div className="signin__foot">Welcome to the AI Exam Proctoring System</div>
        </form>

        <div className="signin__demo">
          <span className="signin__demo-label">Demo accounts</span>
          {DEMO_HINTS.map((hint) => (
            <button key={hint.role} type="button" className="signin__demo-btn" onClick={() => useHint(hint)}>
              <strong>{hint.role}</strong>
              <span>
                {hint.email} · {hint.password}
              </span>
            </button>
          ))}
        </div>
      </section>
    </div>
  )
}
