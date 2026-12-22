# Invigi — نظام مراقبة الامتحانات بالذكاء الاصطناعي

مشروع كامل في فولدر واحد: باك إند (Spring Boot) + واجهة (React) + سيرفس ذكاء اصطناعي (Python) بيشغّل الموديلين بتوعك ويبعت النتايج للباك إند، والباك إند يعمل تنبيه، والواجهة تعرض التنبيه كإشعار فوق على طول.

الدليل ده مكتوب إنك تقدر تبدأ من الصفر على ويندوز وتشغّل المشروع كله لوحدك. لو حاجة مش شغالة، اقفز على قسم **١٠. المشاكل الشائعة** الأول.

---

## ١. اللي جوه الفولدر

```
invigi/
├── README-AR.md              الدليل ده
├── start-backend.bat         تشغيل الباك إند      (اضغط عليه دبل كليك)
├── start-ai-service.bat      تشغيل سيرفس الموديلات (اضغط عليه دبل كليك)
├── start-frontend.bat        تشغيل الواجهة        (اضغط عليه دبل كليك)
│
├── backend/                  Spring Boot 3.2.5 · Java 17 · JWT · SQL Server أو H2
│   ├── pom.xml
│   ├── mvnw.cmd              Maven Wrapper — بيشتغل من غير ما تنزّل Maven
│   ├── schema.sql            سكريبت SQL Server (داتابيز + جداول + بيانات أولية)
│   ├── postman/              كوليكشن Postman جاهز
│   ├── README-AR.md          تفاصيل أعمق للباك إند (قواعد العمل، الأمان، الـ API)
│   └── src/main/
│       ├── java/com/invigi/  الكود
│       └── resources/        application.properties + بروفايل h2 + بروفايل sqlserver
│
├── frontend/                 React 18 + Vite · البورت 5173
│   ├── src/
│   │   ├── config/cameraVideos.js   الملف الوحيد اللي بيحدد كل كاميرا بتعرض إيه
│   │   ├── components/AlertNotifications.jsx  إشعار التنبيه الجديد فوق الشاشة
│   │   ├── api/              كل نداءات الباك إند في مكان واحد
│   │   └── pages/            الشاشات
│   ├── public/media/mixed-test.mp4  الفيديو اللي شغال في Live Monitoring
│   ├── public/assets/        صور الفصول واللوجين
│   ├── screenshots/          صور من التطبيق شغال
│   └── README.md             تفاصيل أعمق للواجهة (خريطة الـ endpoints، السكربتات)
│
└── ai-service/               Python · FastAPI · Ultralytics YOLO · البورت 8000
    ├── app/                  الكود (pipeline, models, manager, backend client)
    ├── models/
    │   ├── best.pt           موديل السلوك   (cheating / giving code / looking friend / normal act)
    │   ├── phone_best.pt     موديل الموبايل (mobile-phone)
    │   └── yolov8n.pt        بيتنزّل لوحده أول تشغيل (بيلاقي الطلبة)
    ├── scripts/              start_demo_session.py و test_backend.py
    ├── .env.example          إعدادات السيرفس (تتعمل نسخة .env أول تشغيل)
    └── README-AR.md          تفاصيل أعمق للسيرفس (كل المتغيرات و الـ endpoints)
```

المسار الكامل للبيانات:

```
كاميرا أو فيديو
   ↓
ai-service: بيلاقي الطلبة → يقص كل طالب → موديل السلوك على القصاصة + موديل الموبايل على الفريم
   ↓  POST /api/ai/detections   (بمفتاح X-AI-Key)
backend: يخزّن الـ detection → يعمل alert لو الثقة ≥ 0.60 والنوع في قائمة المشبوه
   ↓
frontend: بيقرأ /api/alerts كل ٥ ثواني → إشعار فوق الشاشة من غير Refresh
```

---

## ٢. المتطلبات (نزّلها مرة واحدة)

| الحاجة | ليه | منين |
| --- | --- | --- |
| **JDK 17** أو أحدث | الباك إند مش بيشتغل على Java 11 ولا 8 | <https://adoptium.net> — علّم على **Add to PATH** وقت التنصيب |
| **Node.js LTS** (18 أو أحدث) | الواجهة | <https://nodejs.org> — علّم على **Add to PATH** |
| **Python 3.12** (أو 3.11) | سيرفس الموديلات. مش 3.13، بعض المكتبات لسه مش مبنية عليه | <https://python.org> — علّم على **Add python.exe to PATH** |
| **VS Code** | تفتح المشروع وتعدّل براحتك | <https://code.visualstudio.com> |
| **SQL Server** (اختياري) | بس لو مش عايز تستخدم H2 | SQL Server Express + SSMS |
| **Maven** (اختياري) | مش محتاجه، فيه `mvnw.cmd` جوه `backend` | — |

مش محتاج تنزّل Maven: `start-backend.bat` بيستخدم الـ Maven Wrapper اللي جوّه `backend` وده بينزّل اللي ناقص لوحده أول مرة.

> نصيحة: افتح الفولدر في VS Code بـ **File ← Open Folder** واختار `invigi`. كل الأوامر تحت بتتكتب في Terminal جوّه VS Code لو حبيت تشتغل يدوي بدل الدبل كليك.

---

## ٣. التشغيل السريع (الترتيب مهم)

اضغط على الثلاث ملفات **بالترتيب ده**، وكل واحد افتحه في نافذة وسيبه مفتوح:

1. **`start-backend.bat`** — استنى لحد ما تشوف `Started InvigiApplication` في النافذة. الباك إند بقى على <http://localhost:8080>.
2. **`start-frontend.bat`** — استنى لحد ما تشوف `Local: http://localhost:5173`. افتح اللينك ده في المتصفح (اكتب `localhost` مش `127.0.0.1`، لأن الباك إند مسموح له بـ `localhost` بس).
3. **`start-ai-service.bat`** — أول مرة بس هياخد وقت (بينزّل مكتبات بايثون، torch لوحده مئات الميجا). أول تشغيل بينزّل كمان `yolov8n.pt` (٦ ميجا) لوحده.

بعد ما الثلاثة يشتغلوا:

4. من الموقع: ادخل بحساب البروكتور ← **Exam Sessions** ← **Start Session** لفصل **Classroom A**. (أو من نافذة الموديلات: `python scripts\start_demo_session.py --classroom 1` وهيطبعلك رقم الجلسة وكل كاميرا ورقمها.)
5. خُد رقم الجلسة ورقم الكاميرا وحطهم في `ai-service\.env` في `SESSION_ID` و `CAMERA_ID`، وبعدين اقفل نافذة `start-ai-service.bat` وشغّلها تاني.
6. افتح <http://127.0.0.1:8000/docs> ← اختار **POST /start** ← **Try it out** ← **Execute**. ده اللي بيقول للسيرفس تبدأ تحلّل الفيديو.
7. ارجع للموقع: **Live Monitoring** هتلاقي الفيديو شغال في الكاميرات، و**Alerts** هتلاقي تنبيهات بتتكوّن، وأي تنبيه جديد بيظهر كإشعار فوق الشاشة على طول.

تأكد إن كل حاجة تمام من <http://127.0.0.1:8000/health>: لازم تشوف `"models": { "loaded": true }` و `frames_analyzed` بيزيد و `backend.sent` بيزيد.

---

## ٤. الحسابات

بيتعملوا تلقائي أول تشغيل (من `DataSeeder` أو من `schema.sql`):

| الدور | الإيميل | الباسورد | بيدخل على |
| --- | --- | --- | --- |
| Admin | `admin@invigi.com` | `Admin@12345` | `/admin` — المستخدمين، الفصول، الكاميرات، السجلات |
| Proctor | `proctor@invigi.com` | `Proctor@12345` | `/proctor` — الفصول، الجلسات، المراقبة، التنبيهات، التقارير |

البروكتور هو اللي بيبدأ الجلسات وبيشوف التنبيهات، والإشعارات فوق الشاشة بتشتغل للبروكتور بس (الأدمن مش بيقرأ التنبيهات أصلاً).

---

## ٥. قاعدة البيانات: H2 ولا SQL Server؟

فيه بروفايلين جاهزين، والاختيار بيتحدد بسطر واحد في `start-backend.bat`:

### أ) H2 — داتابيز في الذاكرة (الافتراضي، الأسهل)

مفيش أي تنصيب، وبتشتغل من أول مرة. **بس كل مرة تقفل الباك إند الداتابيز بتتمسح**: الحسابات والفصول والكاميرات بترجع زي الأول، والجلسات والتنبيهات بتضيع، وأرقام الجلسات بتتغير. يعني لو عملت restart للباك إند، ابدأ جلسة جديدة وحدّث `SESSION_ID` في `ai-service\.env`.

### ب) SQL Server — البيانات بتفضل محفوظة

1. عدّل `backend/src/main/resources/application-sqlserver.properties`:

   ```properties
   spring.datasource.url=jdbc:sqlserver://localhost:1433;databaseName=invigi;encrypt=true;trustServerCertificate=true
   spring.datasource.username=sa
   spring.datasource.password=YourStrong!Passw0rd
   ```

2. افتح `start-backend.bat` وغيّر السطر:

   ```bat
   set "PROFILE=h2"
   ```

   لـ:

   ```bat
   set "PROFILE=sqlserver"
   ```

   (أو شغّله من التيرمنال: `start-backend.bat sqlserver`)

### طريق `schema.sql` (الموصى بيه مع SQL Server)

عندك طريقتين لعمل الجداول، الأولى أنضف:

**الأولى — شغّل `schema.sql` بنفسك:**
1. افتح SSMS واتصل بالسيرفر.
2. افتح `backend/schema.sql` واضغط **Execute** مرة واحدة.
3. السكريبت بيعمل داتابيز `invigi` بكولايشن `Arabic_100_CI_AS` (عشان الأسماء العربية تتحفظ صح)، و٧ جداول (`app_users`, `classrooms`, `cameras`, `exam_sessions`, `detections`, `alerts`, `activity_logs`)، والـ Keys والـ Constraints، وindex بيمنع جلستين ACTIVE في نفس الفصل، وحسابين + فصلين + كاميرتين جاهزين.
4. بعد كده غيّر في `application.properties`:

   ```properties
   spring.jpa.hibernate.ddl-auto=validate
   ```

   عشان Hibernate يتحقق إن الجداول مطابقة من غير ما يعدّل حاجة بنفسه.

**التانية — سيب Hibernate يعمل الجداول:** خلي `ddl-auto=update` زي ما هو وشغّل على داتابيز فاضية، أول تشغيل هيعمل الجداول و`DataSeeder` هيحط البيانات الأولية. أسرع، بس من غير الـ indexes اللي في السكريبت.

---

## ٦. الفيديو والكاميرا: إزاي تخلي الشاشة تعرض حاجة عندك

فيه مكانين مختلفين بيتحكم كل واحد في حاجة، ومتتلخبطش بينهم:

### أ) اللي بيظهر في شاشة Live Monitoring (الواجهة)

`frontend/src/config/cameraVideos.js` هو **الملف الوحيد** اللي بيحدد كل كاميرا بتعرض إيه:

```js
export const MIXED_TEST_VIDEO = `${MEDIA}/mixed-test.mp4`

export const DEFAULT_VIDEO = MIXED_TEST_VIDEO

export const CAMERA_VIDEOS = {
  'CAM-01': MIXED_TEST_VIDEO,
  'CAM-02': MIXED_TEST_VIDEO,
  'CAM-03': MIXED_TEST_VIDEO,
}

export const CLASSROOM_VIDEOS = {}
```

- الترتيب: اسم الكاميرا في `CAMERA_VIDEOS` ← اسم الفصل في `CLASSROOM_VIDEOS` ← `DEFAULT_VIDEO`.
- عايز فيديو تاني لكاميرا معينة؟ حط الملف في `frontend/public/media/` واكتب `'CAM-01': '/media/اسم-الملف.mp4'`.
- عايز كاميرا ترجع للصورة الثابتة؟ خلي قيمتها `''`.
- عايز كل الكاميرات ترجع للصورة؟ خلي `DEFAULT_VIDEO = ''`.

الفيديو المرفق `mixed-test.mp4` مدته ٢٤.٧ ثانية: أول ١٢ ثانية امتحان عادي، وبعدها ١٢ ثانية غش. الفيديو بيشتغل muted و looping كأنه بث مباشر، والساعة في الكاميرا بتتحرك كل ثانية.

> مهم: الواجهة مش بتفك تشفير RTSP. الباك إند بيخزّن `streamUrl` للكاميرا، لكن الشاشة بتعرض الفيديو المحلي المحدد في `cameraVideos.js`. تشغيل الكاميرا الحقيقية شغل الـ ai-service.

### ب) اللي الـ ai-service بيحلّله فعلاً

في `ai-service/.env`:

| المتغير | معناه |
| --- | --- |
| `VIDEO_SOURCE` | مصدر الفيديو: ملف على الجهاز، أو `0` للويب كام، أو `rtsp://...` لكاميرا IP |
| `SESSION_ID` | رقم جلسة امتحان **ACTIVE** |
| `CAMERA_ID` | رقم كاميرا **تابعة لنفس فصل الجلسة** |
| `BACKEND_BASE_URL` | عنوان الباك إند، افتراضي `http://localhost:8080` |
| `AI_API_KEY` | نفس قيمة `invigi.ai.api-key` في `application.properties` |
| `PLAYBACK_REALTIME` / `LOOP_VIDEO` | الفيديو المسجل يشتغل بسرعته الطبيعية ويتكرر من الأول |

القيمة الافتراضية لـ `VIDEO_SOURCE` بتشاور على الفيديو المرفق مع المشروع (`..\frontend\public\media\mixed-test.mp4`) عشان تجرب من غير ما تجهّز حاجة. عايز ويب كام؟ خليها `0`.

### ج) وضعين لتشغيل الموديلات

- **`RUN_MODE=manual`** (الافتراضي) — مصدر واحد من `.env`، وبتبدأه بنفسك بـ `POST /start`. ده اللي بيشتغل مع فيديو أو ويب كام.
- **`RUN_MODE=managed`** — السيرفس بيسأل الباك إند كل ١٠ ثواني: فيه جلسات ACTIVE؟ إيه كاميرات فصولها؟ ويشغّل worker لكل كاميرا لوحدها، ويوقفها لما الجلسة تخلص. محتاج `PROCTOR_EMAIL` و `PROCTOR_PASSWORD`. **مهم:** الكاميرات المزروعة في الداتابيز عناوينها وهمية (`rtsp://demo.local/...`) فالسيرفس بيتخطاها ويقولك السبب في `manager.skipped_cameras` — لازم تحط عنوان حقيقي في `streamUrl` للكاميرا من شاشة Cameras، أو تحط `0` لو عايزها ويب كام اللاب.

---

## ٧. الباك إند بالتفصيل

### الهيكل

| الفولدر/الملف | وظيفته |
| --- | --- |
| `config/SecurityConfig` | قواعد الأمان: مين يدخل على إيه، الـ CORS، تشفير الباسورد |
| `config/CorsConfig` | يسمح للواجهة (React) تتكلم مع الباك إند |
| `config/DataSeeder` | بيانات أولية (حسابات + فصول + كاميرات) أول مرة بس |
| `security/JwtService` و `JwtAuthFilter` | التوكن: يتعمل ويتقرأ من كل طلب |
| `security/AiKeyFilter` | يحمي `/api/ai/**` بمفتاح `X-AI-Key` بدل JWT |
| `model/` | الجداول كـ JPA entities + الـ enums |
| `repository/` | استعلامات الداتابيز |
| `service/` | منطق العمل والتحقق من القواعد |
| `controller/` | الـ REST endpoints |
| `dto/` | الطلبات والردود + `ApiResponse` + `PageResponse` |
| `exception/` | `ApiException` و `GlobalExceptionHandler` (معالجة الأخطاء في مكان واحد) |

### أهم الـ endpoints

| الشاشة | الـ endpoint |
| --- | --- |
| تسجيل الدخول | `POST /api/auth/login` |
| داشبورد الأدمن | `GET /api/dashboard/admin` |
| داشبورد البروكتور | `GET /api/dashboard/proctor` |
| المستخدمين | `GET/POST /api/users` · `PUT /api/users/{id}` · `PATCH /api/users/{id}/status` |
| الفصول | `GET/POST /api/classrooms` · `GET/PUT/DELETE /api/classrooms/{id}` |
| الكاميرات | `GET/POST /api/cameras` · `PUT/DELETE /api/cameras/{id}` |
| الجلسات | `POST /api/sessions/start` · `PATCH /api/sessions/{id}/end` · `GET /api/sessions/active` · `GET /api/sessions/previous` |
| التنبيهات | `GET /api/alerts` · `GET /api/alerts/{id}` · `PATCH /api/alerts/{id}/status` |
| السجلات | `GET /api/activity-logs` |
| التقارير | `GET /api/reports/...` |
| من الموديلات | `POST /api/ai/detections` (بمفتاح `X-AI-Key`، من غير JWT) |

كل الردود بنفس الشكل:

```json
{ "success": true, "message": "Operation completed successfully", "data": { } }
```

والأكواد: 200 نجاح، 201 إنشاء، 400 بيانات غلط، 401 مش مسجل دخول أو توكن غلط، 403 دور مش مسموح، 404 مش موجود، 409 تعارض في قواعد العمل، 500 خطأ غير متوقع.

### جرّب الباك إند لوحده

- **Swagger UI:** <http://localhost:8080/swagger-ui.html> — كل الـ endpoints موثقة وجاهزة للتجربة.
- **Postman:** استورد `backend/postman/Invigi.postman_collection.json`، وشغّل `Auth > Login (admin)` بعدين `Auth > Login (proctor)` — التوكنز بتتحفظ لوحدها.
- **من غير Python خالص** (أسرع طريقة تشوف تنبيه):

  ```
  POST http://localhost:8080/api/ai/detections
  Header: X-AI-Key: invigi-ai-secret-key-change-me
  Body: {"sessionId":1,"cameraId":1,"trackingId":"5","objectType":"cell phone","confidence":0.94}
  ```

  لازم تكون فيه جلسة ACTIVE، والكاميرا تابعة لنفس فصل الجلسة، وإلا هيرجع 409 أو 400.

### قواعد العمل اللي الباك إند بيفرضها

- مفيش جلستين ACTIVE في نفس الفصل (تحقق في الـ service + unique filtered index في السكريبت).
- ممنوع بدء جلسة في فصل `UNAVAILABLE`.
- بدء الجلسة بيحوّل الفصل لـ `IN_SESSION`، وإنهاءها بيرجعه `AVAILABLE`.
- الكاميرا لازم تكون تابعة لنفس فصل الجلسة، وإلا الـ detection يترفض 400.
- الـ detection يترفض لو الجلسة مش ACTIVE (409).
- التنبيه بيتعمل بس لو: `confidence >= 0.60` **و** `objectType` موجود في `invigi.ai.suspicious-objects`.
- مفيش تنبيه مكرر لنفس (جلسة + كاميرا + trackingId + نوع) خلال دقيقتين، والـ detection نفسه بيتسجل عادي.
- الفصل اللي عليه كاميرات أو تاريخ جلسات مش بيتمسح، والكاميرا اللي عليها detections أو alerts مش بتتمسح (409).
- الأدمن مش يقدر يوقف حسابه بنفسه.
- كل عملية مهمة بتتسجل في Activity Logs.

### الأمان

- الباسورد متشفر BCrypt، والتوكن JWT صالح ٨ ساعات (`invigi.jwt.expiration-minutes=480`).
- كل طلب بيتأكد إن الحساب لسه `active`، فلو الأدمن وقّف حساب حد التوكن بتاعه يبطل فورًا.
- `ROLE_ADMIN` كل حاجة، و`ROLE_PROCTOR` الفصول والكاميرات (قراءة) والجلسات والتنبيهات والتقارير.
- `/api/ai/**` مش محتاج JWT، محتاج `X-AI-Key` بس.
- **قبل أي نشر:** غيّر `invigi.jwt.secret` و`invigi.ai.api-key`، وغيّر باسورد `sa`.

---

## ٨. الواجهة بالتفصيل

- React 18 + Vite، بتشتغل على <http://localhost:5173>. افتحها بـ `localhost` مش `127.0.0.1` (الـ CORS مسموح لـ `localhost`).
- **عنوان الباك إند** في مكان واحد: `src/api/config.js`، بيقرأ `VITE_API_BASE_URL` من `frontend/.env` والافتراضي `http://localhost:8080`. الملف `start-frontend.bat` بيعمل `.env` من `.env.example` أول مرة لوحده.
- `src/api/http.js` نداء واحد لكل الطلبات: بيحط الـ Bearer token، بيفك غلاف `{success, message, data}`، وبيحوّل رسالة الباك إند لنص الخطأ، و401 بيمسح الجلسة ويرجعك للـ Login.
- `src/api/index.js` دالة لكل endpoint، وبتحوّل شكل البيانات (enums بحروف كبيرة، paging من 0، `fullName`، `startTime`) للأسماء اللي الشاشات بترسمها.
- `src/auth/session.js` التوكن والمستخدم في `localStorage`، و`RequireRole.jsx` بيحمي المسارات حسب الدور.

### إشعار التنبيه الجديد

`src/components/AlertNotifications.jsx` مركّب مرة واحدة في `App.jsx` **بره** المسارات، فبيشتغل على كل الشاشات. وهو شغال:

- بيسأل `GET /api/alerts` كل **٥ ثواني** طول ما البروكتور مسجل دخول (الباك إند مفيش فيه push ولا websocket).
- بيفتكر أرقام التنبيهات اللي شافها، وبيعرض شريط فوق الشاشة لكل تنبيه جديد: `New alert · Cell phone` وتحته `CAM-01 · Classroom A · 92% confidence`.
- الضغط على الشريط بينقلك لشاشة Alerts.
- أول رد بعد تسجيل الدخول بيتملّى بيه السجل بس، فالتنبيهات القديمة مش هتعمل طوفان إشعارات.
- تسجيل الخروج بيوقف الـ polling وينضّف السجل.

### سكربتات الواجهة

```bash
npm run dev        # سيرفر التطوير على 5173
npm run build      # نسخة production في dist/
npm run preview    # يعرض dist/ على 4173
npm run verify:realtime   # اختبار حقيقي: الفيديو شغال + الإشعار بيظهر (الباك إند لازم يكون شغال)
```

### حاجات الباك إند مش بيوفرها (متتوقعها)

- **بث فيديو حقيقي:** الشاشة بتعرض ملف محلي مش RTSP.
- **Push:** مفيش websockets، فالشاشات بتتحدّث لما تفتحها أو لما تدوس Refresh، والإشعارات بس هي اللي بتـ poll كل ٥ ثواني.
- **بحث وفلاتر في السجلات والتنبيهات:** بتتطبق في المتصفح على اللي اتحمّل، مش في الداتابيز.
- **كاميرا من غير فصل:** `POST /api/cameras` محتاج `classroomId`.

---

## ٩. سيرفس الموديلات بالتفصيل

### الموديلات التلاتة

| الملف | النوع | بيعمل إيه |
| --- | --- | --- |
| `models/best.pt` | classifier (YOLOv8s-cls) | يحكم على سلوك الطالب: `cheating` / `giving code` / `looking friend` / `normal act` |
| `models/phone_best.pt` | detector (YOLOv8n) | يلاقي الموبايل في الفريم، كلاس واحد `mobile-phone` |
| `models/yolov8n.pt` | detector (COCO) | يلاقي الطلبة نفسهم، عشان كل طالب يتحكم عليه لوحده مش الفصل كله |

الملفين بتوعك اتحطوا في `ai-service/models/` بنفس الأسماء اللي السيرفس مستنيها (`best.pt` و `phone_best.pt`) وبدون أي تعديل عليهم.

### إزاي بيشتغل

1. بيسحب فريم كل `1 / SAMPLE_FPS` ثانية (افتراضي فريمين في الثانية).
2. بيلاقي الطلبة بموديل الشخص، ويقص كل طالب لوحده.
3. موديل الموبايل على الفريم كله، وموديل السلوك على قصاصة الطالب.
4. القرار: الموبايل لازم `PHONE_CONFIDENCE` (0.5)، والسلوك لازم `BEHAVIOUR_CONFIDENCE` (0.6) **و** يتكرر ٣ مرات ورا بعض (`BEHAVIOUR_CONSECUTIVE=3`) عشان يطلع تنبيه.
5. بيمنع تكرار نفس التنبيه ٣٠ ثانية (`ALERT_DEDUPE_SECONDS`).
6. بيبعت `POST /api/ai/detections` لكل حاجة عدّت.

### الـ endpoints

| المسار | وظيفته |
| --- | --- |
| `GET /health` | حالة الموديلات والإعدادات والكاميرات الشغالة وعدد الفريمات والـ detections اللي اتبعتت |
| `POST /start` | يبدأ تحليل مصدر من `.env` (أو من الـ body) |
| `POST /stop` | يوقف التحليل |
| `POST /analyze` | يحلل مقطع واحد بس ويرجع اللي الموديلات لاقته، من غير تشغيل مستمر |
| `GET /docs` | تجربة كل الـ endpoints بالضغط |

### أدوات مساعدة

- `python scripts\start_demo_session.py --classroom 1` — بيدخل بحساب البروكتور، ويعمل جلسة لو مفيش جلسة شغالة، ويطبعلك `SESSION_ID` وكل كاميرا ورقمها. أسهل طريقة تظبط `.env`.
- `python scripts\test_backend.py` — يتأكد إن السيرفس عارفة تكلم الباك إند بالمفتاح الصح.

### حدود لازم تعرفها

- موديل السلوك اتدرب على صور فيها طالب واحد، وإحنا بنديله قصاصات من فصل فيه ناس بعيدة وواقفين ورا بعض. الاختبار على فيديو فصل حقيقي طلع ضعيف: ماقالش "غش" ولا مرة في نص الغش، وقالها مرتين في النص العادي. وموديل الموبايل مالقاش الموبايل الحقيقي في الفيديو، ولقط هيد باند وضهر كرسي وكتف بثقة عالية.
- يعني الكود جاهز، والمشكلة في الموديلات نفسها. اللي يحسّن النتيجة: تصوير من كاميرا الفصل الحقيقية بنفس الزاوية والمسافة، وإعادة تدريب الموديلين على الصور دي. ورفع `PHONE_CONFIDENCE` لـ `0.75` مؤقتًا بيقلل الإنذارات الكاذبة لحد ما تعيد التدريب.
- CPU عادي = حوالي فريمين في الثانية لكل كاميرا. لو بطيء، قلّل `SAMPLE_FPS` أو زوّد `BEHAVIOUR_INTERVAL_SECONDS`.

---

## ١٠. تعديلات اتعملت في النسخة دي (ومهمة)

1. **إضافة أنواع السلوك لقائمة المشبوه** في `backend/src/main/resources/application.properties`:

   ```properties
   invigi.ai.suspicious-objects=cell phone,phone,mobile phone,book,notes,paper,laptop,tablet,smartwatch,earphone,headphones,extra person,hand gesture,cheating,giving code,looking friend
   ```

   **ليه:** السيرفس بيبعت اسم كلاس الموديل زي ما هو (`cheating` / `giving code` / `looking friend`)، والباك إند بيعمل تنبيه بس لو النوع موجود في القائمة دي. قبل التعديل كان الـ detection بيتخزن من غير أي تنبيه، يعني تنبيهات السلوك مكانت هتظهر خالص. بعد التعديل التلاتة بقوا بيعملوا alerts (متأكد منها باختبار حقيقي).

2. **شاشة Live Monitoring بتعرض فيديو** بدل الصورة الثابتة، و**إشعار التنبيه بيظهر فوق الشاشة** من غير Refresh. الملف اللي بتتحكم منه في الفيديو: `frontend/src/config/cameraVideos.js`.

3. **`ai-service/.env.example`** بقى `VIDEO_SOURCE` بتاعه بيشاور على الفيديو المرفق مع المشروع، عشان تجرب من غير ما تجهّز حاجة.

---

## ١١. المشاكل الشائعة

| اللي بيحصل | السبب والحل |
| --- | --- |
| `'java' is not recognized` أو `[ERROR] This project needs Java 17` | JDK 17 مش متنصّب أو مش في الـ PATH. نصّبه من adoptium.net وعلّم على Add to PATH، وبعدين اقفل النافذة وافتحها تاني |
| `Port 8080 was already in use` | برنامج تاني واخد البورت. غيّر `server.port` في `application.properties`، وكمان `VITE_API_BASE_URL` في `frontend/.env` |
| `The TCP/IP connection to the host localhost, port 1433 has failed` | خدمة SQL Server واقفة، أو TCP/IP مش مفعّل من SQL Server Configuration Manager، أو البورت مش 1433 |
| `Login failed for user 'sa'` | Mixed Mode Authentication مش مفعّل، أو الباسورد في `application-sqlserver.properties` غلط |
| `Schema-validation: missing table` | شغّلت `ddl-auto=validate` من غير `schema.sql`. يا شغّل السكريبت، يا رجّع `update` |
| `The server selected protocol version TLS10 is not accepted` | JDBC الجديد بيرفض TLS قديم. حدّث SQL Server بآخر cumulative update |
| الواجهة بتفتح بيضاء أو مفيش بيانات | الباك إند مش شغال، أو `frontend/.env` بيشاور على بورت غلط. افتح <http://localhost:8080/swagger-ui.html> للتأكد |
| `CORS` أو فشل في الطلبات | افتح `http://localhost:5173` مش `127.0.0.1:5173` |
| `npm install` بيفشل | نزّل Node LTS جديد، وامسح `frontend/node_modules` و `package-lock.json` وجرب تاني |
| `401 Invalid or missing X-AI-Key` | `AI_API_KEY` في `ai-service/.env` مش زي `invigi.ai.api-key` في الباك إند |
| `404 Exam session not found` | `SESSION_ID` غلط، أو الجلسة اتقفلت (مع H2 الداتابيز بتتمسح كل restart) |
| `409 Detections are only accepted for active exam sessions` | الجلسة موجودة بس مش ACTIVE — ابدأ جلسة جديدة وحدّث `.env` |
| `400 Camera does not belong to the classroom of this exam session` | `CAMERA_ID` من فصل تاني |
| `503 models not loaded` | شوف `error` في `/health`: الملفات مش في `models`، أو `pip install` ناقص |
| السيرفس بتبدأ ببطء أول مرة | بتنزّل `yolov8n.pt` (٦ ميجا) مرة واحدة بس |
| `Activate.ps1 cannot be loaded` | لو بتشغل يدوي من PowerShell: `Set-ExecutionPolicy -Scope Process -ExecutionPolicy Bypass`. الملفات `.bat` بتشتغل على cmd ومش محتاجة الحل ده |
| مفيش تنبيهات بتظهر خالص | النوع لازم يكون في `suspicious-objects` والثقة ≥ 0.60، ولازم تكون بدأت جلسة ودوست `POST /start` |
| الفيديو مش بيشتغل في Live Monitoring | الملف مش في `public/media/`، أو `CAMERA_VIDEOS` بيشاور على مسار غلط، أو الكاميرا قيمتها `''` |

---

## ١٢. اللي اتحقق منه فعليًا في النسخة دي

اتعمل على الباك إند الحقيقي (بروفايل H2) والواجهة الحقيقية والموديلين بتوعك، من فولدر نضيف بعد فك الضغط:

- الباك إند اتبنى واشتغل، وتسجيل الدخول بحساب البروكتور نجح.
- بدأت جلسة امتحان حقيقية على Classroom A.
- شاشة Live Monitoring: الفيديو `mixed-test.mp4` شغال (1280×720، muted، looping، والساعة بتتحرك).
- بعتّ detection (نوع `cell phone`، ثقة 0.92) من بره الواجهة: التنبيه اتكوّن، والإشعار ظهر فوق الشاشة على شاشة تانية من غير Refresh في حوالي ٣ ثواني، وبالضغط عليه فتح شاشة Alerts. الاختبار الآلي للواجهة عدّى **14/14**.
- أنواع السلوك التلاتة (`cheating` / `giving code` / `looking friend`) بعتها كأنها من الموديل، وكل واحد عمل alert — يعني تعديل قائمة المشبوه شغال.
- سيرفس الموديلات اشتغل: الموديلين اتحمّلوا بنفس الأسماء، والكلاسات طلعت صح (`mobile-phone` و `cheating/giving code/looking friend/normal act`)، وحلّل ١٥ فريم من الفيديو وبعت ٥ detections للباك إند، واللي عدّى منهم حد الثقة عمل alerts، من غير أي خطأ.

حاجة واحدة لازم تعرفها: أرقام الأداء في القسم ٩ (إن الموديلات مش دقيقة على لقطات الفصل) جاية من اختبار حقيقي سابق على نفس الموديلين، ومش هتتحسن بمجرد تشغيل المشروع. الكود جاهز، والدقة محتاجة تدريب على صور من كاميرا الفصل الحقيقية.
