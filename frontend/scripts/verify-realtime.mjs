import puppeteer from 'puppeteer-core'
import { spawn } from 'node:child_process'
import { mkdirSync } from 'node:fs'
import { setTimeout as sleep } from 'node:timers/promises'

const CHROME = process.env.CHROME_PATH || '/usr/bin/google-chrome'
const API = (process.env.API_BASE || 'http://localhost:8080').replace(/\/$/, '')
const AI_KEY = process.env.INVIGI_AI_KEY || 'invigi-ai-secret-key-change-me'
const PORT = Number(process.env.SCREENS_PORT || 5173)
const BASE = `http://localhost:${PORT}`
const OUT = process.env.SCREENS_OUT || 'screenshots'
const START_DEV_SERVER = process.env.SCREENS_NO_SERVER !== '1'

const results = []
const check = (name, ok, extra = '') => {
  results.push({ name, ok })
  console.log(`${ok ? 'PASS' : 'FAIL'}  ${name}${extra ? ` — ${extra}` : ''}`)
}

const call = async (method, path, { token, body, headers } = {}) => {
  const response = await fetch(API + path, {
    method,
    headers: {
      Accept: 'application/json',
      ...(body ? { 'Content-Type': 'application/json' } : {}),
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...(headers || {}),
    },
    body: body ? JSON.stringify(body) : undefined,
  })
  const text = await response.text()
  let payload = null
  try {
    payload = text ? JSON.parse(text) : null
  } catch {
    payload = text
  }
  return { status: response.status, payload }
}

mkdirSync(OUT, { recursive: true })

const login = await call('POST', '/api/auth/login', { body: { email: 'proctor@invigi.com', password: 'Proctor@12345' } })
const token = login.payload?.data?.token
check('backend answers on ' + API, login.status === 200 && Boolean(token), `status ${login.status}`)

const rooms = await call('GET', '/api/classrooms?page=0&size=100', { token })
const classroom = rooms.payload.data.content.find((room) => room.cameraCount > 0)
const cameras = await call('GET', `/api/cameras?classroomId=${classroom.id}&page=0&size=100`, { token })
const camera = cameras.payload.data.content.find((item) => item.status === 'ONLINE')
check('a classroom with an online camera is ready', Boolean(classroom && camera), `${classroom?.name} / ${camera?.name}`)

const active = await call('GET', '/api/sessions/active', { token })
let session = active.payload.data.find((item) => item.classroomId === classroom.id)
let startedHere = false
if (!session) {
  const started = await call('POST', '/api/sessions/start', { token, body: { classroomId: classroom.id } })
  session = started.payload.data
  startedHere = true
}
check('exam session is running', Boolean(session?.id), `${classroom.name} session ${session?.id}`)

let server = null
if (START_DEV_SERVER) {
  server = spawn('npx', ['vite', '--port', String(PORT), '--strictPort'], {
    env: { ...process.env, VITE_API_BASE_URL: API },
    stdio: 'ignore',
  })
  for (let attempt = 0; attempt < 80; attempt += 1) {
    try {
      if ((await fetch(BASE + '/')).ok) break
    } catch {}
    await sleep(300)
  }
}

const browser = await puppeteer.launch({
  executablePath: CHROME,
  headless: 'new',
  args: ['--no-sandbox', '--disable-gpu', '--disable-dev-shm-usage', '--autoplay-policy=no-user-gesture-required'],
  defaultViewport: { width: 1440, height: 900 },
})

const page = await browser.newPage()
page.on('pageerror', (error) => console.log('PAGE ERROR:', error.message))

await page.goto(`${BASE}/#/login`, { waitUntil: 'domcontentloaded' })
await page.evaluate(() => window.localStorage.clear())
await page.goto(`${BASE}/#/login`, { waitUntil: 'domcontentloaded' })
await page.waitForSelector('input[type="email"]')
await page.type('input[type="email"]', 'proctor@invigi.com')
await page.type('input[type="password"]', 'Proctor@12345')
await page.click('button[type="submit"]')
await page.waitForFunction(() => window.location.hash === '#/proctor', { timeout: 20000 })
check('signed in', true)

await sleep(6500)
const firstLoadToasts = await page.$$eval('.alert-toast', (els) => els.length)
check('no toast burst on first load', firstLoadToasts === 0, `${firstLoadToasts} toasts`)

await page.goto(`${BASE}/#/proctor/live`, { waitUntil: 'domcontentloaded' })
await page.waitForSelector('.feed__video', { timeout: 20000 })
await sleep(2500)
const video = await page.$eval('.feed__video', (el) => ({
  src: el.getAttribute('src'),
  paused: el.paused,
  currentTime: Number(el.currentTime.toFixed(2)),
  width: el.videoWidth,
  height: el.videoHeight,
  muted: el.muted,
  loop: el.loop,
}))
check('live tile plays the mapped video', video.src === '/media/mixed-test.mp4' && !video.paused && video.currentTime > 0.5, JSON.stringify(video))
check('video decodes 1280x720, muted, looping', video.width === 1280 && video.height === 720 && video.muted && video.loop)
const clockA = await page.$eval('.feed__bottom > span:last-child', (el) => el.textContent.trim())
await sleep(2100)
const clockB = await page.$eval('.feed__bottom > span:last-child', (el) => el.textContent.trim())
check('tile clock ticks', clockA !== clockB, `${clockA} -> ${clockB}`)
await page.screenshot({ path: `${OUT}/15-live-monitoring-video.png` })

await page.goto(`${BASE}/#/proctor/sessions`, { waitUntil: 'domcontentloaded' })
await sleep(1500)

const detection = {
  sessionId: session.id,
  cameraId: camera.id,
  trackingId: `verify-${Date.now()}`,
  objectType: 'cell phone',
  confidence: 0.92,
}
const posted = await call('POST', '/api/ai/detections', { body: detection, headers: { 'X-AI-Key': AI_KEY } })
check('detection accepted and an alert was created', posted.status === 201 && posted.payload?.data?.alertCreated === true, JSON.stringify(posted.payload?.data ?? posted.payload))

const startedAt = Date.now()
await page.waitForSelector('.alert-toast', { timeout: 20000 })
await sleep(600)
const seconds = ((Date.now() - startedAt) / 1000).toFixed(1)
const toastText = await page.$eval('.alert-toast', (el) => el.textContent.replace(/\s+/g, ' ').trim())
check('toast appears without a reload, on another screen', true, `${seconds}s after the detection`)
check('toast shows type, camera and confidence', /Cell phone/.test(toastText) && /92%/.test(toastText), toastText)
const toastCount = await page.$$eval('.alert-toast', (els) => els.length)
check('one toast per new alert', toastCount === 1, `${toastCount} toasts`)
await page.screenshot({ path: `${OUT}/16-alert-toast.png` })

await page.click('.alert-toast')
await sleep(900)
const afterClick = await page.evaluate(() => window.location.hash)
check('clicking the toast opens Alerts', afterClick === '#/proctor/alerts', afterClick)

await page.goto(`${BASE}/#/proctor`, { waitUntil: 'domcontentloaded' })
await sleep(1200)
await page.evaluate(() => window.localStorage.clear())
await page.goto(`${BASE}/#/login`, { waitUntil: 'domcontentloaded' })
await call('POST', '/api/ai/detections', {
  body: { ...detection, trackingId: `verify-${Date.now()}`, objectType: 'book' },
  headers: { 'X-AI-Key': AI_KEY },
})
await sleep(8000)
const afterSignOut = await page.$$eval('.alert-toast', (els) => els.length)
check('polling stops after sign-out', afterSignOut === 0, `${afterSignOut} toasts`)

await browser.close()
if (server) server.kill('SIGTERM')
if (startedHere) await call('PATCH', `/api/sessions/${session.id}/end`, { token })

const failed = results.filter((result) => !result.ok)
console.log(`\n${results.length - failed.length}/${results.length} checks passed`)
process.exit(failed.length ? 1 : 0)
