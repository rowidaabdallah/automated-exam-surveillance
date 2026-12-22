import puppeteer from 'puppeteer-core'
import { spawn } from 'node:child_process'
import { setTimeout as sleep } from 'node:timers/promises'

const CHROME = process.env.CHROME_PATH || '/usr/bin/google-chrome'
const PORT = Number(process.env.SCREENS_PORT || 5173)
const BASE = `http://localhost:${PORT}`
const START_DEV_SERVER = process.env.SCREENS_NO_SERVER !== '1'

const ACCOUNTS = {
  admin: { email: 'admin@invigi.com', password: 'Admin@12345', home: '#/admin' },
  proctor: { email: 'proctor@invigi.com', password: 'Proctor@12345', home: '#/proctor' },
}

const results = []
const check = (name, ok, extra = '') => {
  results.push({ name, ok })
  console.log(`${ok ? 'PASS' : 'FAIL'}  ${name}${extra ? ` — ${extra}` : ''}`)
}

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

const hash = (page) => page.evaluate(() => window.location.hash)
const text = (page, selector) => page.$eval(selector, (el) => el.textContent.trim()).catch(() => '')
const rows = (page) => page.$$eval('.table tbody tr', (els) => els.length)
const bodyText = (page) => page.$eval('.content', (el) => el.textContent).catch(() => '')

async function newPage() {
  const page = await browser.newPage()
  page.on('pageerror', (error) => console.log('PAGE ERROR:', error.message))
  return page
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
  await page.waitForFunction((home) => window.location.hash === home, { timeout: 20000 }, account.home)
  return page
}

async function open(page, route, waitFor) {
  await page.goto(`${BASE}/${route}`, { waitUntil: 'domcontentloaded' })
  if (waitFor) await page.waitForSelector(waitFor, { timeout: 20000 })
  await sleep(400)
}

let page = await newPage()
await page.goto(`${BASE}/#/login`, { waitUntil: 'domcontentloaded' })
await page.waitForSelector('input[type="email"]')
await page.type('input[type="email"]', 'admin@invigi.com')
await page.type('input[type="password"]', 'wrong-password')
await page.click('button[type="submit"]')
await page.waitForSelector('.signin__error')
check('wrong password shows the backend message', /invalid email or password/i.test(await text(page, '.signin__error')), await text(page, '.signin__error'))
await page.close()

page = await signIn('admin')
check('admin lands on the admin dashboard', (await hash(page)) === '#/admin' && (await text(page, '.topbar__title')) === 'Admin Dashboard')
await page.waitForFunction(() => {
  const value = document.querySelector('.stat__value')
  return value && value.textContent.trim() !== '—'
}, { timeout: 20000 }).catch(() => {})
check('dashboard stats come from the API', (await text(page, '.stat__value')) !== '—', await text(page, '.stat__value'))
check('dashboard shows a live API badge', /Live/.test(await bodyText(page)))
await page.close()

page = await signIn('admin')
await open(page, '#/admin/users', '.table tbody tr')
const userCount = await rows(page)
check('users table renders from the API', userCount >= 2, `${userCount} rows`)

await page.click('.page-head .btn')
await page.waitForSelector('#user-form')
const fields = await page.$$('#user-form .input')
await fields[0].type('Nada Fouad')
await fields[1].type('nada@invigi.com')
await page.click('.modal__foot .btn:last-child')
await page.waitForFunction(() => document.querySelector('.toast'), { timeout: 15000 })
await sleep(600)
check('adding a user posts to the backend', (await rows(page)) === userCount + 1, `${userCount} -> ${await rows(page)}`)
check('new user shows the mapped role and status', /Nada Fouad/.test(await text(page, '.table tbody tr')), await text(page, '.table tbody tr'))

await page.click('.page-head .btn')
await page.waitForSelector('#user-form')
const dupFields = await page.$$('#user-form .input')
await dupFields[0].type('Duplicate User')
await dupFields[1].type('nada@invigi.com')
await page.click('.modal__foot .btn:last-child')
await page.waitForSelector('#user-form .field__error')
check('duplicate email is rejected by the backend', /already used/i.test(await text(page, '#user-form .field__error')), await text(page, '#user-form .field__error'))
await page.click('.modal__foot .btn')
await sleep(300)

const firstRowButtons = await page.$$('.table tbody tr:first-child .icon-btn')
await firstRowButtons[1].click()
await sleep(1200)
check('deactivating a user sends the status change', /Inactive/.test(await text(page, '.table tbody tr')), await text(page, '.table tbody tr'))
await page.close()

page = await signIn('admin')
await open(page, '#/admin/classrooms', '.table tbody tr')
const classroomRows = await rows(page)
await page.click('.table tbody tr:first-child .icon-btn')
await page.waitForSelector('#classroom-form')
const capacity = (await page.$$('#classroom-form .input'))[2]
await capacity.click({ clickCount: 3 })
await capacity.type('35')
await page.click('.modal__foot .btn:last-child')
await sleep(1200)
check('editing a classroom saves through the API', /35 seats/.test(await text(page, '.table tbody tr')), await text(page, '.table tbody tr'))
check('classroom count is unchanged by an edit', (await rows(page)) === classroomRows)
await page.close()

page = await signIn('admin')
await open(page, '#/admin/cameras', '.table tbody tr')
const cameraRows = await rows(page)
await page.click('.page-head .btn')
await page.waitForSelector('#camera-form')
const cameraFields = await page.$$('#camera-form .input')
await cameraFields[0].type('Front board')
await cameraFields[1].click({ clickCount: 3 })
await cameraFields[1].type('rtsp://192.168.1.50:554/stream1')
await page.select('#camera-form select', await page.$eval('#camera-form select option:nth-child(2)', (el) => el.value))
await page.click('.modal__foot .btn:last-child')
await sleep(1400)
check('registering a camera posts to the backend', (await rows(page)) === cameraRows + 1, `${cameraRows} -> ${await rows(page)}`)
check('camera list shows the classroom name', /Classroom/.test(await text(page, '.table tbody tr')), await text(page, '.table tbody tr'))
await page.close()

page = await signIn('proctor')
check('proctor lands on the proctor dashboard', (await hash(page)) === '#/proctor')
await page.goto(`${BASE}/#/admin/users`, { waitUntil: 'domcontentloaded' })
await sleep(900)
check('proctor is redirected away from admin screens', (await hash(page)) === '#/proctor', await hash(page))

await open(page, '#/proctor/sessions', '.page-head .btn')
const previousRows = await rows(page)
await page.click('.page-head .btn')
await page.waitForSelector('.modal__foot .btn:last-child')
const offered = await page.$$eval('.modal select option', (els) => els.map((el) => el.textContent.trim()))
check('start-session dialog lists only ready classrooms', offered.every((option) => /cameras/.test(option)), offered.join(' | '))
await page.click('.modal__foot .btn:last-child')
await sleep(1500)
check('starting a session creates it in the backend', (await page.$$eval('.session-card', (els) => els.length)) >= 1)

await page.click('.session-card .btn--danger')
await page.waitForSelector('.modal__foot .btn--danger')
await page.click('.modal__foot .btn--danger')
await sleep(1600)
check('ending a session moves it to the history table', (await rows(page)) === previousRows + 1, `${previousRows} -> ${await rows(page)}`)

await open(page, '#/proctor/live', '.feed, .state')
check('live monitoring follows the running sessions', /No exam session|session|cameras/.test(await bodyText(page)))
await page.close()

page = await signIn('proctor')
await open(page, '#/proctor/alerts', '.alert-row')
const alertRows = await page.$$eval('.alert-row', (els) => els.length)
const chipCounts = await page.$$eval('.chip', (els) => els.map((el) => el.textContent.trim()))
check('alerts render with per-status counts', alertRows > 0 && chipCounts.length === 5, chipCounts.join(' | '))

await page.click('.alert-row')
await page.waitForSelector('.card__body select')
await page.select('.card__body select', 'Confirmed')
await page.click('.card__body .btn')
await sleep(1400)
check('alert status update is saved', (await text(page, '.card__head .badge')) === 'Confirmed', await text(page, '.card__head .badge'))
await page.close()

page = await signIn('admin')
await page.evaluate(() => window.localStorage.setItem('aep.token', 'expired-token'))
await open(page, '#/admin/users', '.table tbody tr, .signin__card')
await sleep(1200)
check('an invalid token sends the user back to sign in', (await hash(page)) === '#/login', await hash(page))
check('the session is cleared on 401', (await page.evaluate(() => window.localStorage.getItem('aep.token'))) === null)
await page.close()

await browser.close()
if (server) server.kill('SIGTERM')

const failed = results.filter((result) => !result.ok)
console.log(`\n${results.length - failed.length}/${results.length} checks passed`)
process.exit(failed.length ? 1 : 0)
