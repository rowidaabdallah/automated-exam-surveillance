import puppeteer from 'puppeteer-core'
import { spawn } from 'node:child_process'
import { mkdirSync } from 'node:fs'
import { setTimeout as sleep } from 'node:timers/promises'

const CHROME = process.env.CHROME_PATH || '/usr/bin/google-chrome'
const PORT = Number(process.env.SCREENS_PORT || 5173)
const BASE = `http://localhost:${PORT}`
const OUT = process.env.SCREENS_OUT || 'screenshots'
const START_DEV_SERVER = process.env.SCREENS_NO_SERVER !== '1'

const ACCOUNTS = {
  admin: { email: 'admin@invigi.com', password: 'Admin@12345', home: '#/admin' },
  proctor: { email: 'proctor@invigi.com', password: 'Proctor@12345', home: '#/proctor' },
}

const ADMIN_SCREENS = [
  ['02-admin-dashboard', '#/admin', '.stat__value'],
  ['03-user-management', '#/admin/users', '.table tbody tr'],
  ['04-classroom-management', '#/admin/classrooms', '.table tbody tr'],
  ['05-camera-management', '#/admin/cameras', '.table tbody tr'],
  ['06-activity-logs', '#/admin/activity', '.table tbody tr'],
]

const PROCTOR_SCREENS = [
  ['07-proctor-dashboard', '#/proctor', '.room-card'],
  ['08-proctor-classrooms', '#/proctor/classrooms', '.table tbody tr'],
  ['09-classroom-details', '#/proctor/classrooms/1', '.camera-chip'],
  ['10-exam-sessions', '#/proctor/sessions', '.session-card'],
  ['11-live-monitoring', '#/proctor/live', '.feed'],
  ['12-alerts', '#/proctor/alerts', '.alert-row'],
]

mkdirSync(OUT, { recursive: true })

let server = null
if (START_DEV_SERVER) {
  server = spawn('npx', ['vite', '--port', String(PORT), '--strictPort'], { stdio: 'ignore' })
  for (let attempt = 0; attempt < 60; attempt += 1) {
    try {
      if ((await fetch(BASE + '/')).ok) break
    } catch {}
    await sleep(300)
  }
}

const browser = await puppeteer.launch({
  executablePath: CHROME,
  headless: 'new',
  args: ['--no-sandbox', '--disable-gpu', '--disable-dev-shm-usage'],
  defaultViewport: { width: 1440, height: 900 },
})

async function newPage() {
  const page = await browser.newPage()
  page.on('pageerror', (error) => console.log('PAGE ERROR:', error.message))
  page.on('console', (message) => {
    if (message.type() === 'error') console.log('CONSOLE ERROR:', message.text())
  })
  return page
}

async function shot(page, route, name, waitFor) {
  await page.goto(`${BASE}/${route}`, { waitUntil: 'domcontentloaded' })
  if (waitFor) await page.waitForSelector(waitFor, { timeout: 15000 }).catch(() => console.log(`missing ${waitFor} on ${route}`))
  await sleep(500)
  await page.screenshot({ path: `${OUT}/${name}.png` })
  console.log(`wrote ${OUT}/${name}.png`)
}

async function signIn(role) {
  const account = ACCOUNTS[role]
  const page = await newPage()
  await page.goto(`${BASE}/#/login`, { waitUntil: 'domcontentloaded' })
  await page.evaluate(() => window.localStorage.clear())
  await page.goto(`${BASE}/#/login`, { waitUntil: 'domcontentloaded' })
  await page.waitForSelector('input[type="email"]')
  await page.type('input[type="email"]', account.email)
  await page.type('input[type="password"]', account.password)
  await page.click('button[type="submit"]')
  await page.waitForFunction((home) => window.location.hash === home, { timeout: 15000 }, account.home)
  return page
}

const login = await newPage()
await shot(login, '#/login', '01-sign-in', 'form.signin__card')
await login.close()

const admin = await signIn('admin')
for (const [name, route, waitFor] of ADMIN_SCREENS) await shot(admin, route, name, waitFor)
await admin.close()

const proctor = await signIn('proctor')
for (const [name, route, waitFor] of PROCTOR_SCREENS) await shot(proctor, route, name, waitFor)

await shot(proctor, '#/proctor/alerts', '13-alert-details-row', '.alert-row')
await proctor.click('.alert-row')
await proctor.waitForSelector('.snapshot', { timeout: 15000 }).catch(() => console.log('missing alert detail'))
await sleep(500)
await proctor.screenshot({ path: `${OUT}/14-alert-details.png` })
console.log(`wrote ${OUT}/14-alert-details.png`)

await browser.close()
if (server) server.kill('SIGTERM')
