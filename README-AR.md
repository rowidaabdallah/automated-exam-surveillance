# تشغيل التستات — مشروع Invigi

التستات مكتوبة على الكود اللي في الريبو، ومش محتاجة SQL Server ولا الموديلات ولا الباك إند شغال.

## ١) الباك إند — JUnit

المتطلب الوحيد: **JDK 17** (مش 11 ولا 8). لو مش متسطّب: <https://adoptium.net> وعلّم على Add to PATH وقت التنصيب.

افتح CMD جوه فولدر المشروع:

```
cd backend
mvnw.cmd test
```

- الـ Maven مش محتاج تنزّله، فيه `mvnw.cmd` جوّه `backend`.
- أول مرة بس هياخد وقت لأنه بينزّل المكتبات من النت.
- النتيجة بتظهر في الشاشة وفي `backend\target\surefire-reports`.
- المتوقع: **Tests run: 66, Failures: 0, Errors: 0, Skipped: 0** و BUILD SUCCESS.

تشغيل كلاس واحد بس:

```
mvnw.cmd test -Dtest=DetectionServiceTest
```

تشغيل تست واحد بالاسم:

```
mvnw.cmd test -Dtest=DetectionServiceTest#ingestCreatesAlert
```

لو ظهر `'java' is not recognized`: الـ JDK مش في الـ PATH. اقفل النافذة وافتحها تاني بعد التنصيب.

## ٢) سيرفس الـ AI — pytest

```
cd ai-service
python -m pip install -r requirements.txt
python -m pip install pytest
python -m pytest tests -v
```

- مش محتاج الـ torch ولا الموديلات ولا تشغّل السيرفس؛ التستات بتستبدل الموديلز والباك إند بـ fake.
- المتوقع: **49 passed** في أقل من ثانية.
- لو ظهر `ModuleNotFoundError: No module named 'app'` يبقى إنت شغّال من جوّه فولدر `tests` — ارجع لفولدر `ai-service` وشغّل الأمر من هناك.
- لو `pytest` مش معروف على ويندوز، استخدم `python -m pytest` زي ما هو مكتوب.

## ٣) فين أحط الملفات

```
backend/src/test/java/com/invigi/service/*.java      ← ٨ كلاسات
backend/src/test/java/com/invigi/security/JwtServiceTest.java
ai-service/tests/*.py                                 ← ٧ ملفات + conftest.py
ai-service/pytest.ini
```

انسخهم على نفس المسارات دي جوه مشروعك، وبعدين شغّل الأوامر فوق. مفيش أي تعديل مطلوب في كود المشروع نفسه.

## ٤) نتيجة آخر تشغيل

| السويت | الأمر | النتيجة |
| --- | --- | --- |
| الباك إند | `mvn test` على JDK 17.0.21 و Maven 3.9.9 | 66 من 66 نجحوا |
| سيرفس الـ AI | `python -m pytest tests -q` | 49 من 49 نجحوا |

اللوجز الكاملة موجودة في فولدر `results/`.

## ٥) اللي مش متغطي

الـ controllers والـ security filter chain (محتاجين Spring context)، ومكونات React (مفيش test runner في الواجهة)، ودقة الموديلات نفسها (مش حاجة تتقاس بتست).
