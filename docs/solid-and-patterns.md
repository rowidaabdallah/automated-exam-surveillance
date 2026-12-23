# Design notes: SOLID and design patterns in Invigi

This note maps the design principles and patterns used in Invigi to the actual code, so the design can be discussed file by file rather than in the abstract. It covers Labs 5 (SOLID, Strategy/Observer) and the design part of the course workflow.

## 1. How the system is shaped

Three processes, each with one job:

| Part | Stack | Responsibility |
|---|---|---|
| `ai-service/` | Python | Reads camera streams, runs detection and tracking, decides whether a detection is suspicious, posts it to the backend |
| `backend/` | Spring Boot | Owns the data model, authentication and authorisation, the alert policy, and the REST API |
| `frontend/` | React | Admin and proctor dashboards |

Inside the backend the flow is always the same direction:

```
controller  ->  service  ->  repository  ->  model
     |             |
     +--> dto <----+
```

Controllers translate HTTP and nothing else. Services hold the rules. Repositories hold the queries. DTOs cross the boundary; entities never leave the service layer.

## 2. SOLID, with evidence from the code

| Principle | Where it lives | What it means in Invigi |
|---|---|---|
| **S** — Single Responsibility | `service/` package | One service per aggregate: `AlertService` owns the alert review lifecycle, `DetectionService` owns ingestion and alert creation, `ReportService` owns session statistics, `AuthService` owns credentials and tokens, `UserService` owns user administration. `AlertService` never reads a frame; `DetectionService` never formats a response for the dashboard. |
| **O** — Open/Closed | `security/`, `config/SecurityConfig` | Behaviour is extended without editing what already works: `JwtAuthFilter` and `AiKeyFilter` are added to Spring Security's chain as new classes, and `SecurityConfig` composes them. Adding a new protected route is a new line in the authorisation rules, not a change to any filter. `Specification<Alert>` in `AlertService.list` composes query predicates instead of a growing set of if-branches. |
| **L** — Liskov Substitution | `security/*Filter`, `repository/*` | Both filters extend `OncePerRequestFilter` and honour its contract wherever a filter is expected. Every repository is used through its Spring Data interface, so the JPA-backed implementation can be replaced by a test double without touching a service. |
| **I** — Interface Segregation | `repository/`, `dto/` | There is one repository per entity rather than one fat DAO, so a service depends only on the queries it uses. Response DTOs are per use case too: `AlertResponse` carries the JPEG frame only when a single alert is opened (`toResponse(alert, true)`), never in a list. `DetectionResponse` is a different, smaller shape. |
| **D** — Dependency Inversion | every service constructor | Nothing constructs its own dependencies: `DetectionService` receives four repositories plus its policy values through its constructor, and the values themselves come from configuration (`@Value("${invigi.ai.alert-confidence-threshold}")`, `dedupe-minutes`, `suspicious-objects`) instead of being hard-coded. `AuthService` depends on the `PasswordEncoder` interface, not on BCrypt. `BackendClient` in the AI service depends on `Settings`, not on environment variables read at call sites. |

## 3. Patterns, with evidence from the code

| Pattern | Where | Why it is there |
|---|---|---|
| **Repository** | `repository/*Repository` | Persistence is expressed as queries on an interface; no SQL in services. |
| **Dependency Injection / IoC** | Spring container, all constructors | Wiring is configuration, and every class is testable with substitutes. |
| **Strategy** | `security/SecurityConfig` -> `PasswordEncoder` | The password hashing algorithm is an interface with a `BCryptPasswordEncoder` implementation injected as a bean. Swapping to Argon2 is a bean change, not a code change. |
| **Strategy (2)** | `ai-service/app/pipeline.py` -> `DecisionEngine` | The "is this suspicious?" decision is isolated from the capture loop. `CameraWorker` receives an engine, so the same loop can run with a different decision policy (for example a dry-run engine that only logs). |
| **Chain of Responsibility** | `AiKeyFilter` -> `JwtAuthFilter` -> controller | Machine-to-machine calls are authenticated by an API key, human calls by a JWT; each link handles its own case and passes the request on. |
| **Template Method** | `OncePerRequestFilter.doFilterInternal`, `threading.Thread.run` | The framework fixes the algorithm (`shouldNotFilter` -> `doFilterInternal`); the class supplies only the step that differs. |
| **Adapter** | `ai-service/app/backend_client.py` -> `BackendClient` | Turns the backend's REST contract (`POST /api/ai/detections`, `X-AI-Key`, camelCase payload, local timestamps) into a Python method call with keyword arguments, so the rest of the AI service never builds a URL or a header. |
| **DTO + Mapper** | `dto/`, `AlertService.toResponse`, `UserService.toResponse` | The wire format is decoupled from the entity, so a new field on `Alert` does not silently change the API. |
| **Singleton (scope)** | Spring beans | One `SecurityConfig`, one `JwtService`, one encoder per context. |
| **Producer / worker** | `ai-service/app/manager.py` -> `SessionManager`, `CameraWorker` | One manager thread discovers active sessions and starts one worker thread per camera, which is what allows several exam halls to be monitored at once. |

### On Observer

The course deck lists Observer next to Strategy. Invigi does **not** use Observer: nothing subscribes to events. The AI service polls the backend for active sessions (`SessionManager.sync`) and posts detections; the frontend polls for dashboard data. That is a deliberate trade: with a handful of cameras, polling is simpler and has no lost-event failure mode. If the system needed push updates, the natural place would be a WebSocket/SSE channel from the backend to the proctor dashboard, which would turn the dashboard into an Observer.

## 4. Where the design is weakest

Being explicit about this is more useful than claiming the design is perfect.

1. **`DetectionService` carries too much.** In about 190 lines it validates the session and camera, applies the suspicion policy, suppresses duplicates, decodes a base64 frame, clamps the bounding box and maps the response. Four of those are separable: `DetectionValidator`, `AlertPolicy`, `FrameCodec`. This is the clearest SRP violation in the codebase.
2. **Duplicate suppression exists twice.** `DetectionService` queries for an existing `PENDING` alert within `dedupe-minutes`, and `DecisionEngine._dedupe_ok` keeps its own `_last_alert` map in memory. The backend rule is authoritative; the AI-side map saves a wasted HTTP call but means two places can disagree after a restart. One source of truth would be better.
3. **The alert lifecycle is enforced by if-statements.** `AlertService.updateStatus` rejects `PENDING`, same-status and already-closed transitions inline. An explicit transition table would match the state diagram in Lab 4 exactly, and would be the first thing a unit test should cover.
4. **Services are concrete classes.** Dependency inversion holds at the repository and encoder boundaries, but `DetectionService` depends on `AlertRepository` rather than an `AlertPolicy` interface. At this size that is a reasonable trade; it becomes worth changing when a second policy (for example per-classroom thresholds) appears.
5. **No automated tests.** None of the rules above are pinned by a test, which is why Lab 7 matters more than any refactor here: the confidence threshold, the dedupe window and the status transitions are exactly the behaviour a test suite should lock down.

## 5. Files referenced

- `backend/src/main/java/com/invigi/config/SecurityConfig.java`
- `backend/src/main/java/com/invigi/security/JwtAuthFilter.java`, `AiKeyFilter.java`, `JwtService.java`
- `backend/src/main/java/com/invigi/service/` — `AlertService`, `DetectionService`, `ReportService`, `AuthService`, `UserService`
- `backend/src/main/java/com/invigi/repository/` — one interface per entity
- `backend/src/main/java/com/invigi/dto/` — request/response shapes
- `ai-service/app/pipeline.py` — `DecisionEngine`, `CameraWorker`
- `ai-service/app/manager.py` — `SessionManager`
- `ai-service/app/tracker.py` — `PersonTracker`
- `ai-service/app/backend_client.py` — `BackendClient`
