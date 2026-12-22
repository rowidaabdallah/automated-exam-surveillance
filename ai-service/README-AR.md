# Invigi AI Service — دليل التشغيل

سيرفس بايثون صغيرة بتشغّل الموديلين بتوعك وتبعت النتايج للباك إند، عشان التنبيهات تظهر في الموقع.

- `phone_best.pt` = detector بيلاقي الموبايل في الفريم.
- `best.pt` = classifier بيحكم على سلوك الطالب (cheating / giving code / looking friend / normal act).
- `yolov8n.pt` = موديل COCO جاهز بيلاقي الطلبة نفسهم، عشان الـ classifier يشتغل على كل طالب لوحده مش على الفصل كله.

المسار: كاميرا أو فيديو ← قص الشخص ← الموديلين ← `POST /api/ai/detections` ← الباك إند يعمل alert ← الفرونت يعرضه.

> **ملاحظة عن النسخة اللي في الفولدر ده:** التعديل المطلوب في القسم ٨ **متعمول بالفعل** في `backend/src/main/resources/application.properties`، فمش محتاج تعمله تاني. الدليل الكامل للتشغيل من الصفر في `README-AR.md` اللي في جذر المشروع.


---

## ١. المتطلبات

1. **Python 3.11 أو 3.12** (مش 3.13، وبعض المكتبات لسه مش مبنية عليه).
   نزّله من python.org، وأول ما تنصّب علّم على **Add python.exe to PATH**.
2. **VS Code** (اختياري بس أريح).
3. **ملفين الموديلين** `best.pt` و `phone_best.pt` — لازم تتحط جوه فولدر `models`.
4. الباك إند شغال على `http://localhost:8080`.

---

## ٢. التركيب مرة واحدة

افتح PowerShell في فولدر المشروع، وبعدين:

```powershell
cd C:\path\to\invigi\ai-service
copy ..\best.pt models\
copy ..\phone_best.pt models\
py -3.12 -m venv .venv
Set-ExecutionPolicy -Scope Process -ExecutionPolicy Bypass
.\.venv\Scripts\Activate.ps1
python -m pip install --upgrade pip
pip install -r requirements.txt
```

> `Set-ExecutionPolicy` ده لازم مرة كل تيرمنال جديد، وإلا `.\.venv\Scripts\Activate.ps1` هيترفض.
> لو `py` مش موجود، استخدم `python -m venv .venv`.

التحميل بياخد شوية (torch لوحده ~200 ميجا). بعد ما يخلص، أول تشغيل للسيرفس هينزّل `yolov8n.pt` (~6 ميجا) لوحده جوه `models` — مش محتاج تعمل حاجة.

---

## ٣. الإعدادات (.env)

```powershell
copy .env.example .env
```

افتح `.env` في VS Code وعدّل اللي محتاجه. أقل حاجة لازم تظبطها:

| المتغير | معناه |
| --- | --- |
| `BACKEND_BASE_URL` | عنوان الباك إند، افتراضي `http://localhost:8080` |
| `AI_API_KEY` | نفس قيمة `invigi.ai.api-key` في `application.properties` (حالياً `invigi-ai-secret-key-change-me`) |
| `SESSION_ID` | رقم جلسة امتحان **ACTIVE** |
| `CAMERA_ID` | رقم كاميرا **تابعة لنفس فصل الجلسة** |
| `VIDEO_SOURCE` | مصدر الفيديو |

قيم `VIDEO_SOURCE`:

- ملف فيديو على الجهاز: `C:\videos\exam.mp4` ← ده أسهل وأسرع حاجة للديمو
- ويب كام اللاب: `0`
- كاميرا IP: `rtsp://user:pass@192.168.1.20:554/stream1`

للفيديو المسجل: السيرفس بيشغّله بسرعته الطبيعية (`PLAYBACK_REALTIME=true`)، وبيعيده من الأول لما يخلص (`LOOP_VIDEO=true`). لو عايزه يقف في الآخر خلي `LOOP_VIDEO=false` — الـ worker هيقف لوحده و `finished` تبقى `true` في `/health`.

---

## ٤. تشغيل السيرفس

```powershell
.\.venv\Scripts\Activate.ps1
uvicorn app.main:app --host 127.0.0.1 --port 8000
```

افتح في البراوزر:

- `http://127.0.0.1:8000/health` — حالة الموديلات والإعدادات والكاميرات الشغالة
- `http://127.0.0.1:8000/docs` — تجربة كل الـ endpoints بالضغط (أسهل من curl)

في `/health` لازم تشوف:

```json
"models": { "loaded": true, "error": null }
```

لو `loaded` = `false`، الرسالة في `error` بتقول ناقص إيه بالظبط.

---

## ٥. أهم حاجة: الجلسة لازم تكون ACTIVE

الباك إند بيرفض أي detection لو الجلسة مش ACTIVE، أو لو الكاميرا مش تابعة لفصل الجلسة.

أسهل طريقة تظبط الاتنين:

```powershell
python scripts\start_demo_session.py --classroom 1
```

السكريبت بيدخل بحساب الـ proctor، ولو مفيش جلسة شغالة في الفصل ده بيعمل واحدة، وبيطبعلك `SESSION_ID` وكل الكاميرات وأرقامها. حط الأرقام في `.env`.

أو من الموقع نفسه: ادخل كـ proctor وابدأ الجلسة من الداشبورد، وبعدين خد رقم الجلسة والكاميرا.

---

## ٦. تشغيل على فيديو (السيناريو الأساسي)

**أ)** في `.env`:

```env
RUN_MODE=manual
VIDEO_SOURCE=C:\videos\exam.mp4
SESSION_ID=2
CAMERA_ID=1
```

**ب)** شغّل السيرفس (الأمر في القسم ٤)، وبعدين في تيرمنال تاني:

```powershell
curl.exe -X POST http://127.0.0.1:8000/start
```

أو من `/docs` ← `POST /start` ← Try it out.

**ج)** تابع النتيجة:

```powershell
curl.exe http://127.0.0.1:8000/health
```

هتلاقي `manual_workers` فيها الكاميرا شغالة، و `frames_analyzed` بيزيد، و `backend.sent` بيزيد كل ما يبعت detection.

**د)** التنبيهات في الموقع: شاشة Alerts في الفرونت، أو من الـ API:

```powershell
curl.exe -X POST http://localhost:8080/api/auth/login -H "Content-Type: application/json" -d "{\"email\":\"admin@invigi.com\",\"password\":\"Admin@12345\"}"
curl.exe "http://localhost:8080/api/alerts?size=20" -H "Authorization: Bearer <التوكن>"
```

لإيقاف الكاميرا:

```powershell
curl.exe -X POST http://127.0.0.1:8000/stop -H "Content-Type: application/json" -d "{}"
```

### تجربة سريعة من غير تشغيل مستمر

لو عايز تشوف الموديلات بتقول إيه على مقطع واحد بس:

```powershell
curl.exe -X POST http://127.0.0.1:8000/analyze -F "file=@C:\videos\exam.mp4" -F "post=true" -F "max_frames=20"
```

بيرجعلك كل اللي الموديلات لاقته، ولو `post=true` بيبعتها للباك إند كمان. من غير `post` مفيش حاجة بتتبعت.

---

## ٧. Managed mode (لما نربط بالموقع)

بدل ما تحدد كاميرا واحدة في `.env`، السيرفس بيسأل الباك إند كل ١٠ ثواني: فيه جلسات ACTIVE؟ إيه كاميرات فصولها؟ ويشغّل worker لكل كاميرا، ويوقفها لما الجلسة تخلص.

```env
RUN_MODE=managed
PROCTOR_EMAIL=proctor@invigi.com
PROCTOR_PASSWORD=Proctor@12345
```

بعدين شغّل السيرفس بس. أول ما تبدأ جلسة من الموقع هتلاقي الكاميرات قامت لوحدها في `/health` ← `manager.workers`.

**مهم:** الكاميرات اللي في الداتابيز دلوقتي عناوينها وهمية (`rtsp://demo.local/...`)، فالسيرفس بيتخطاها ويقولك السبب في `manager.skipped_cameras`. لازم تحط عنوان حقيقي في `streamUrl` للكاميرا من الموقع (أو من `PUT /api/cameras/{id}`). وتقدر تحط `0` في `streamUrl` لو عايز الكاميرا دي تبقى ويب كام اللاب.

---

## ٨. إزاي الباك إند بيحوّل الـ detection لـ alert

من كود الباك إند:

1. كل detection بتتخزن في جدول `detections` على طول.
2. الـ alert بيتعمل بس لو الشرطين دول اتحققوا:
   - `confidence >= invigi.ai.alert-confidence-threshold` (حالياً **0.60**)
   - `objectType` موجود في `invigi.ai.suspicious-objects`
3. الباك إند نفسه بيمنع تكرار نفس التنبيه لنفس (جلسة + كاميرا + trackingId + نوع) لمدة **٢ دقيقة**.
4. السيرفس كمان بتمنع التكرار عندها لمدة **٣٠ ثانية** (`ALERT_DEDUPE_SECONDS`).

### نقطة مهمة: أسماء السلوك

القيم اللي في `suspicious-objects` حالياً: `cell phone, phone, mobile phone, book, notes, paper, laptop, tablet, smartwatch, earphone, headphones, extra person, hand gesture`.

يعني `mobile phone` بيطلع alert، لكن `cheating` / `giving code` / `looking friend` **مش** في القائمة، فالباك إند بيخزّن الـ detection من غير alert.

عشان تنبيهات السلوك تظهر، ضيف الثلاثة دول في `application.properties`:

```properties
invigi.ai.suspicious-objects=cell phone,phone,mobile phone,book,notes,paper,laptop,tablet,smartwatch,earphone,headphones,extra person,hand gesture,cheating,giving code,looking friend
```

وشغّل الباك إند تاني. (السيرفس مش محتاجة أي تعديل.)

---

## ٩. ترتيب التشغيل

1. **الباك إند** — من IntelliJ شغّل `InvigiApplication`، أو:
   ```powershell
   cd ..\invigi-backend
   mvn spring-boot:run
   ```
   وللتجربة السريعة من غير SQL Server: `mvn spring-boot:run -Dspring-boot.run.profiles=h2`
2. **الجلسة** — ابدأها من الموقع، أو `python scripts\start_demo_session.py`.
3. **ai-service** — `uvicorn app.main:app --port 8000` وبعدين `POST /start`.
4. **الفرونت** — `npm run dev` في فولدر الفرونت.

---

## ١٠. المشاكل الشائعة

| اللي بيحصل | السبب والحل |
| --- | --- |
| `401 Invalid or missing X-AI-Key` | `AI_API_KEY` في `.env` مش زي `invigi.ai.api-key` في الباك إند |
| `404 Exam session not found` | `SESSION_ID` غلط، أو الجلسة اتقفلت (الـ H2 بيمسح الداتابيز كل restart) |
| `409 Detections are only accepted for active exam sessions` | الجلسة موجودة بس مش ACTIVE — ابدأ جلسة جديدة |
| `400 Camera does not belong to the classroom of this exam session` | `CAMERA_ID` من فصل تاني |
| `503 models not loaded` | شوف `error` في `/health`: الملفات مش في `models`، أو `pip install` ناقص |
| السيرفس بتبدأ ببطء أول مرة | بتنزّل `yolov8n.pt` (٦ ميجا) — مرة واحدة بس |
| الدنيا بطيئة والـ fps واطي | CPU عادي: ٢ فريم في الثانية لكل كاميرا. قلّل `SAMPLE_FPS` أو زوّد `BEHAVIOUR_INTERVAL_SECONDS` |
| `Activate.ps1 cannot be loaded` | `Set-ExecutionPolicy -Scope Process -ExecutionPolicy Bypass` |
| مفيش alerts بتظهر خالص | راجع القسم ٨: `objectType` لازم يكون في `suspicious-objects` و `confidence >= 0.60` |

---

## ١١. إيه اللي لسه ناقص

- مصدر فيديو حقيقي للديمو (كاميرا أو ملف) — دلوقتي بيتقرأ من `.env` وخلاص.
- الـ classifier اتدرب على صورة فيها طالب واحد، فبيتحسب على قص الشخص. على فصل كامل فيه ناس بعيدة أو واقفين ورا بعض، الدقة بتقل — لازم تجربة على فيديو الفصل الحقيقي قبل ما نعتمد عليه.
- الباك إند مفيش فيه حساب مخصص للسيرفس؛ managed mode بيدخل بحساب الـ proctor من `.env`.
