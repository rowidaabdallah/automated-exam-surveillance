# Invigi Backend — Spring Boot

الباك إند كامل للـ AI Exam Monitoring System، مبني بـ Spring Boot 3.2 و Java 17 و SQL Server، بـ JWT و Role-Based Authorization.

## اللي جوه الفولدر

```
invigi-backend/
├── pom.xml                          ملف المافن (كل المكتبات)
├── schema.sql                       سكريبت SQL Server: يعمل الداتابيز والجداول والـ seed
├── README-AR.md                     الملف ده
├── postman/
│   └── Invigi.postman_collection.json
└── src/main/
    ├── java/com/invigi/
    │   ├── InvigiApplication.java   نقطة تشغيل المشروع
    │   ├── config/                  SecurityConfig, CorsConfig, DataSeeder
    │   ├── controller/              الـ REST endpoints
    │   ├── service/                 منطق العمل والتحقق
    │   ├── repository/              التعامل مع الداتابيز
    │   ├── model/                   الـ JPA entities + الـ enums
    │   ├── dto/                     الطلبات والردود
    │   ├── security/                JWT + فلتر الـ AI key
    │   └── exception/               معالجة الأخطاء في مكان واحد
    └── resources/
        ├── application.properties            الإعدادات العامة
        ├── application-sqlserver.properties  إعدادات SQL Server
        └── application-h2.properties         بروفايل للتجربة السريعة من غير SQL Server
```

## المتطلبات

1. **JDK 17** أو أحدث (مش 11 ولا 8).
2. **Maven 3.8+** (أو استخدم الـ Maven اللي جوه IntelliJ).
3. **SQL Server** (Express أو Developer) + **SSMS**.
4. **Postman** للتجربة.

## خطوة 1: الداتابيز

عندك طريقتين، والموصى بيها الأولى:

**الطريقة الأولى (الموصى بيها): شغّل `schema.sql` بنفسك**

1. افتح SSMS واتصل بالسيرفر.
2. افتح ملف `schema.sql`.
3. اضغط Execute مرة واحدة.

السكريبت بيعمل:
- داتابيز اسمها `invigi` بكولايشن `Arabic_100_CI_AS` (عشان الأسماء العربية تتخزن صح في أعمدة varchar).
- 7 جداول: `app_users`, `classrooms`, `cameras`, `exam_sessions`, `detections`, `alerts`, `activity_logs`.
- الـ Primary Keys والـ Foreign Keys والـ CHECK constraints والـ Unique index على الإيميل.
- Indexes للأداء، و index فريد بيمنع وجود جلستين ACTIVE في نفس الفصل.
- حسابين جاهزين للدخول + فصلين + كاميرتين.

بعد كده خلي `spring.jpa.hibernate.ddl-auto=validate` في `application.properties` بدل `update`، عشان الـ Hibernate يتحقق إن الجداول مطابقة من غير ما يعدل حاجة بنفسه.

**الطريقة التانية (الأسهل): سيب Hibernate يعمل الجداول**

خلي `spring.jpa.hibernate.ddl-auto=update` زي ما هو، وشغّل المشروع على داتابيز فاضية. أول تشغيل هيعمل الجداول، و`DataSeeder` هيعمل الحسابات والفصول والكاميرات.
ميزتها إنها أسرع، وعيبها إنها مش هتاخد الـ indexes اللي في السكريبت.

الملف اللي جاي فيه `update` بالفعل، يعني المشروع هيشتغل من أول مرة من غير ما تعمل حاجة في SSMS. لو عايز الطريقة الأولى غيّرها لـ `validate` بعد ما تشغّل السكريبت.

## خطوة 2: الإعدادات

افتح `src/main/resources/application-sqlserver.properties` وعدّل:

```properties
spring.datasource.url=jdbc:sqlserver://localhost:1433;databaseName=invigi;encrypt=true;trustServerCertificate=true
spring.datasource.username=sa
spring.datasource.password=YourStrong!Passw0rd
```

- لو SQL Server عندك على بورت تاني، غيّر `1433`.
- لو بتستخدم Windows Authentication بدل `sa`، شوف قسم Troubleshooting تحت.
- `trustServerCertificate=true` مطلوبة مع الشهادة الذاتية بتاعة SQL Server المحلي.

## خطوة 3: التشغيل

من التيرمنال:

```bash
mvn spring-boot:run
```

أو من IntelliJ: افتح الفولدر كمشروع Maven، واستنى التحميل يخلص، وبعدين شغّل `InvigiApplication`.

لما تشوف `Started InvigiApplication` يبقى شغال على `http://localhost:8080`.

للتجربة من غير SQL Server خالص (داتابيز في الذاكرة):

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=h2
```

## حسابات الدخول

| الدور | الإيميل | الباسورد |
|---|---|---|
| Admin | admin@invigi.com | Admin@12345 |
| Proctor | proctor@invigi.com | Proctor@12345 |

## التجربة

**Swagger UI:** افتح `http://localhost:8080/swagger-ui.html` بعد التشغيل، هتلاقي كل الـ endpoints موثقة وتقدر تجربها.

**Postman:** اعمل Import لملف `postman/Invigi.postman_collection.json`.
1. شغّل `Auth > Login (admin)` — بيحفظ التوكن في المتغير `token` تلقائيًا.
2. شغّل `Auth > Login (proctor)` — بيحفظ `proctorToken`.
3. باقي الطلبات بتستخدم التوكنات دي لوحدها.

**تجربة الـ AI من غير Python:**

```
POST http://localhost:8080/api/ai/detections
Header: X-AI-Key: invigi-ai-secret-key-change-me
Body: {"sessionId":1,"cameraId":1,"trackingId":"5","objectType":"cell phone","confidence":0.94}
```

لازم تكون فيه جلسة ACTIVE والكاميرا تابعة لنفس الفصل، وإلا هيرجع 409 أو 400.

## شكل الردود

نجاح:
```json
{ "success": true, "message": "Operation completed successfully", "data": { } }
```

خطأ:
```json
{ "success": false, "message": "User not found", "data": null }
```

الأكواد: 200 نجاح، 201 إنشاء، 400 بيانات غلط، 401 مش مسجل دخول أو توكن غلط، 403 دور مش مسموح، 404 مش موجود، 409 تعارض في قواعد العمل، 500 خطأ غير متوقع.

## شرح الملفات

| الملف | وظيفته |
|---|---|
| `InvigiApplication` | يشغل Spring Boot |
| `config/SecurityConfig` | قواعد الأمان: مين يدخل على إيه، والـ CORS، وتشفير الباسورد |
| `config/CorsConfig` | يسمح للفرونت إند (React) يتكلم مع الباك إند |
| `config/DataSeeder` | يحط بيانات أولية (حسابات + فصول + كاميرات) أول مرة بس |
| `security/JwtService` | يعمل التوكن ويقرأ منه الإيميل |
| `security/JwtAuthFilter` | يقرأ `Authorization: Bearer` في كل طلب ويحدد المستخدم |
| `security/AiKeyFilter` | يحمي `/api/ai/**` بمفتاح `X-AI-Key` بدل JWT |
| `model/` | الجداول كـ JPA entities |
| `repository/` | استعلامات الداتابيز |
| `service/` | منطق العمل والتحقق من قواعد العمل |
| `controller/` | الـ endpoints |
| `dto/` | كلاس الردود والطلبات + `ApiResponse` + `PageResponse` |
| `exception/` | `ApiException` و `GlobalExceptionHandler` |

## الأمان والأدوار

- الباسورد متشفر BCrypt.
- التوكن JWT صالح 8 ساعات (`invigi.jwt.expiration-minutes=480`).
- كل طلب بيتأكد إن الحساب لسه `active`، فلو الأدمن وقّف حساب حد، التوكن بتاعه يبطل فورًا.
- `ROLE_ADMIN`: كل حاجة.
- `ROLE_PROCTOR`: الفصول والكاميرات (قراءة)، الجلسات (بدء وإنهاء)، التنبيهات، داشبورد الـ proctor، التقارير.
- `/api/ai/**` مش محتاج JWT، محتاج `X-AI-Key` بس.
- غيّر `invigi.jwt.secret` و `invigi.ai.api-key` قبل أي تسليم أو نشر.

## قواعد العمل المطبقة

- مفيش جلستين ACTIVE في نفس الفصل (تحقق في الـ service + unique filtered index في السكريبت).
- ممنوع بدء جلسة في فصل `UNAVAILABLE`.
- بدء الجلسة بيحول الفصل لـ `IN_SESSION`، وإنهاءها بيرجعه `AVAILABLE`.
- الكاميرا لازم تكون تابعة لنفس فصل الجلسة، وإلا الـ detection يترفض 400.
- الـ detection يترفض لو الجلسة مش ACTIVE.
- التنبيه بيتعمل بس لو الكاميرا والتشويش متطابقين: `confidence >= 0.60` و`objectType` في قائمة المشبوه.
- مفيش تنبيه مكرر لنفس (جلسة + كاميرا + trackingId + objectType) خلال دقيقتين، والـ detection نفسه بيتسجل عادي.
- الفصل اللي عليه كاميرات أو تاريخ جلسات مش بيتمسح (409).
- الكاميرا اللي عليها detections أو alerts مش بتتمسح (409).
- الأدمن مش يقدر يوقف حسابه بنفسه.
- كل عملية مهمة بتتسجل في Activity Logs.

## قرارات وافتراضات

الحاجات دي كانت ناقصة أو متعارضة في المتطلبات، واتاخد فيها القرار ده:

1. **جدول `detections`**: المتطلبات بتقول "store detections" والتقرير بيعدّها، بس الجداول مكنتش فيها. اتضاف جدول `detections` والـ `alerts` بيفضل فيه نسخة من بيانات الـ detection عشان يشتغل لوحده.
2. **`ExamSession` مكانش فيه مين بدأ الجلسة**. اتضاف `started_by_id` (FK على المستخدم).
3. **حالة `SCHEDULED`** موجودة في الـ enum بس مفيش endpoint بيستخدمها، لأن المتطلبات مفيهاش "إنشاء جلسة مجدولة". الجلسات بتتخلق بـ ACTIVE من `/start` مباشرة.
4. **`IN_SESSION`** بتتحدد أوتوماتيك من النظام، وممنوع الأدمن يحطها بإيده (400).
5. **`REVIEWED`** اتعاملت كحالة وسطية: من PENDING لـ REVIEWED أو CONFIRMED أو FALSE_POSITIVE، ومن REVIEWED لـ CONFIRMED أو FALSE_POSITIVE. التنبيه المقفول (CONFIRMED/FALSE_POSITIVE) مش بيتغير تاني.
6. **مفتاح الـ AI**: الـ Python service بيتكلم بـ `X-AI-Key` بدل JWT، عشان ميعملش login بحساب مستخدم.
7. **التوقيت**: كل التواريخ بتتخزن UTC وبتترجع ISO-8601 بـ `Z`. لو الـ Python بعت وقت من غير timezone، بيتفسر بتوقيت السيرفر.
8. **الـ Pagination**: قوائم المستخدمين والفصول والكاميرات والجلسات والتنبيهات والسجلات كلها `page` و`size` وبترجع `content` و`totalElements` و`totalPages`.
9. **الأسماء العربية**: الداتابيز بتتعمل بكولايشن `Arabic_100_CI_AS` عشان varchar يقدر يخزن عربي. لو عملت الداتابيز بنفسك، اعملها بالكولايشن ده.

## ربط الفرونت إند (React)

الفرونت إند الحالي بيستخدم mock بيقرأ من مسارات مختلفة شوية. التعديل في طبقة `src/api` بس، مش في الشاشات:

| في الـ mock | في الباك إند |
|---|---|
| `POST /auth/login` | `POST /api/auth/login` |
| `GET /users?search=&page=` | `GET /api/users?search=&page=&size=` |
| `DELETE /users/:id` | `PATCH /api/users/:id/status` بجسم `{"active": false}` |
| `GET /classrooms?search=` | `GET /api/classrooms?search=&page=&size=` |
| `GET /cameras?search=` | `GET /api/cameras?search=&classroomId=&page=&size=` |
| `GET /sessions` | `GET /api/sessions?status=&page=&size` |
| `POST /sessions/:id/end` | `PATCH /api/sessions/:id/end` |
| `GET /alerts?severity=` | `GET /api/alerts?status=&sessionId=&page=&size` |
| `PATCH /alerts/:id` | `PATCH /api/alerts/:id/status` بجسم `{"status":"CONFIRMED"}` |
| `GET /activity?search=&range=` | `GET /api/activity-logs?search=&page=&size` |
| `GET /monitoring/feeds` | مفيش endpoint ليه. الكاميرات من `GET /api/cameras?classroomId=` |

كمان كل الردود بقت ملفوفة في `{success, message, data}`، والـ enums بترجع بأسماء كبيرة (`ADMIN`, `ACTIVE`, `PENDING`) مش بالشكل اللي في الـ mock (`Admin`, `Active`).

## Troubleshooting

**`Port 8080 was already in use`** — فيه برنامج تاني على البورت. غيّر `server.port` في `application.properties`.

**`Schema-validation: missing table`** — شغّلت `validate` من غير ما تشغّل `schema.sql`. يا إما شغّله، يا إما رجّع `ddl-auto=update`.

**`The TCP/IP connection to the host localhost, port 1433 has failed`** — اتأكد إن خدمة SQL Server شغالة، وفعّل TCP/IP من SQL Server Configuration Manager، والبورت 1433.

**`Login failed for user 'sa'`** — اتأكد إن الـ Mixed Mode Authentication مفعّل، والباسورد في `application-sqlserver.properties` صح.

**`The server selected protocol version TLS10 is not accepted`** — الـ JDBC الجديد بيرفض TLS قديم. حدّث SQL Server لأحدث cumulative update.

**Windows Authentication بدل sa:**
```
spring.datasource.url=jdbc:sqlserver://localhost:1433;databaseName=invigi;integratedSecurity=true;encrypt=true;trustServerCertificate=true
```
ومحتاج `mssql-jdbc_auth` في الـ PATH، أو استخدم `sa` وأبسط.
