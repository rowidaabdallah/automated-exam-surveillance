# AI Exam Proctoring — front-end

React + Vite UI for the Invigi exam proctoring system. Every screen reads and writes the Spring Boot backend; there is no mock data left in the app.

## Run it

Two processes, backend first:

```bash
# 1. backend (invigi-backend folder)
mvn spring-boot:run -Dspring-boot.run.profiles=h2     # http://localhost:8080
# or, with SQL Server: mvn spring-boot:run

# 2. front-end
npm install
npm run dev                                            # http://localhost:5173
```

Open the app at **http://localhost:5173**, not `127.0.0.1:5173`: the backend's CORS list allows `localhost` origins.

## Accounts

Seeded by the backend (`DataSeeder` / `schema.sql`):

| Role    | Email               | Password      | Lands on   |
| ------- | ------------------- | ------------- | ---------- |
| Admin   | admin@invigi.com    | Admin@12345   | `/admin`   |
| Proctor | proctor@invigi.com  | Proctor@12345 | `/proctor` |

## API base URL

`src/api/config.js` is the only place the URL is set. It reads `VITE_API_BASE_URL` and falls back to `http://localhost:8080`.

```bash
cp .env.example .env      # then edit VITE_API_BASE_URL if the backend is elsewhere
```

## How the data layer is wired

| File | Job |
| --- | --- |
| `src/api/config.js` | the API base URL, from `.env` |
| `src/api/http.js` | one fetch wrapper: Bearer token, `{success, message, data}` unwrapped here, backend `message` becomes the error text, 401 clears the session and returns to sign-in |
| `src/api/index.js` | one function per endpoint; maps backend payloads (uppercase enums, 0-based paging, `fullName`, `startTime`) to the field names the screens already render |
| `src/auth/session.js` | JWT + user kept in `localStorage` |
| `src/components/RequireRole.jsx` | route guard per role |

Screens were not restructured: they still call `api.users.list(...)` and friends, so the labels, tables, modals and layouts are the same as before.

### Endpoint map

| Screen call | Backend endpoint |
| --- | --- |
| `auth.login` | `POST /api/auth/login` |
| `admin.dashboard` | `GET /api/dashboard/admin` |
| `proctor.dashboard` | `GET /api/dashboard/proctor` + `GET /api/classrooms` + `GET /api/sessions/active` |
| `users.list` | `GET /api/users?search=&role=&page=&size=` |
| `users.create` | `POST /api/users` |
| `users.update` (edit) | `PUT /api/users/:id` |
| `users.update` (activate/deactivate) | `PATCH /api/users/:id/status` with `{"active": false}` |
| `classrooms.list` | `GET /api/classrooms?search=&page=&size=` |
| `classrooms.get` | `GET /api/classrooms/:id` |
| `classrooms.create` / `update` / `remove` | `POST` / `PUT` / `DELETE /api/classrooms/:id` |
| `cameras.list` | `GET /api/cameras?search=&classroomId=&page=&size=` |
| `cameras.create` / `update` / `remove` | `POST` / `PUT` / `DELETE /api/cameras/:id` |
| `activity.list` | `GET /api/activity-logs?page=&size=` |
| `sessions.list` | `GET /api/sessions/active` + `GET /api/sessions/previous` |
| `sessions.start` / `end` | `POST /api/sessions/start` / `PATCH /api/sessions/:id/end` |
| `monitoring.load` | `GET /api/sessions/active` + `GET /api/cameras?classroomId=` per session |
| `alerts.list` | `GET /api/alerts?status=&page=&size=` |
| `alerts.latest` | `GET /api/alerts?page=0&size=50` (polled by the alert banners) |
| `alerts.get` | `GET /api/alerts/:id` |
| `alerts.update` | `PATCH /api/alerts/:id/status` with `{"status":"CONFIRMED"}` |

## Live video in Live Monitoring

Camera tiles play a local video file instead of the still image, so the wall looks like a live feed while the backend still stores only stream URLs.

`src/config/cameraVideos.js` is the only place that decides which camera plays what:

```js
export const CAMERA_VIDEOS = {
  'CAM-01': MIXED_TEST_VIDEO,
  'CAM-02': MIXED_TEST_VIDEO,
  'CAM-03': MIXED_TEST_VIDEO,
}

export const CLASSROOM_VIDEOS = {}

export const DEFAULT_VIDEO = MIXED_TEST_VIDEO
```

Each tile is resolved in this order: the camera name in `CAMERA_VIDEOS`, then the classroom name in `CLASSROOM_VIDEOS`, then `DEFAULT_VIDEO`. A camera whose entry resolves to `''` goes back to the bundled classroom image, so nothing breaks when a camera has no video.

To use your own footage: drop the file in `public/media/`, then point `CAMERA_VIDEOS` at `/media/your-file.mp4`. The bundled `public/media/mixed-test.mp4` is the 24.7s normal-then-cheating test clip. Setting `DEFAULT_VIDEO = ''` puts every unmapped camera back on the still image.

## New-alert notifications

`src/components/AlertNotifications.jsx` is mounted once in `App.jsx`, outside the routes, so it runs on every screen. While a proctor is signed in it calls `GET /api/alerts` every 5 seconds, remembers the alert ids it has already seen, and shows a banner at the top of the screen for each new one, with the alert type, camera and confidence. Clicking the banner opens the Alerts screen. The first response after sign-in only fills the seen list, so alerts that already existed never fire a burst of banners. Signing out stops the polling and clears the list.

## What the backend does not provide

- **Camera video.** The backend stores stream URLs only. Live Monitoring tiles play the local file mapped in `src/config/cameraVideos.js`, falling back to the bundled classroom images; nothing is decoded from RTSP.
- **Push updates.** There are no websockets. Screens load on open and on their Refresh buttons, and the alert banners poll `GET /api/alerts` every 5 seconds.
- **Search and date filters on activity logs.** `GET /api/activity-logs` takes `search` but no date range, and only matches the activity text. The screen's date inputs and user-name search are applied in the browser over the newest 100 entries.
- **Search on alerts.** `GET /api/alerts` has no search parameter; the Alerts search box filters the loaded list in the browser.
- **Unassigned cameras.** `POST /api/cameras` requires a `classroomId`, so "Unassigned" in the camera form returns "Choose a classroom for this camera".

## Scripts

```bash
npm run dev       # dev server on 5173
npm run build     # production build into dist/
npm run preview   # serve dist/ on 4173
npm run screens   # writes screenshots/*.png by signing in for real (backend must be running)
npm run verify    # end-to-end checks of every mutation (backend must be running)
npm run verify:realtime   # live video tile + alert banner checks (backend must be running)
```

`screens` and `verify` start their own Vite dev server on 5173 unless `SCREENS_NO_SERVER=1` is set. They drive `/usr/bin/google-chrome`; set `CHROME_PATH` if Chrome lives elsewhere.
