# LinkFlow – URL Shortener & Analytics Platform

A production-style URL shortener built with Java 21 and Spring Boot 3. Users register, shorten links (random or custom alias), set expirations, manage their links and view click analytics. Redirects are served through a Redis cache-aside layer, protected by Redis-backed rate limiting, and click tracking runs asynchronously so redirects stay fast.

## Features

- JWT authentication (register, login, `me`), BCrypt password hashing
- Short links with cryptographically random Base62 codes or custom aliases
- Collision-safe code generation (pre-check plus unique-constraint retry)
- Expiration dates, enable/disable, alias changes, delete
- `302` redirects with async click tracking (no click on creation, no click on `HEAD`)
- Analytics: total clicks, last 24h, unique visitors, zero-filled daily series, top referrers
- Redis cache-aside for short-code lookups with TTL capped at link expiry and after-commit invalidation
- Fixed-window rate limiting in Redis via an atomic Lua script (per IP for auth/redirects, per user for API)
- Ownership enforcement (other users' links return `404`, never leak existence)
- Flyway migrations, schema validated by Hibernate, indexed queries
- Centralized JSON error handling, OpenAPI/Swagger UI, Actuator health
- Dockerfile (multi-stage, non-root) and Docker Compose for app + MySQL + Redis
- JUnit 5 + Mockito tests for services, security, caching, rate limiting and redirect controller

## Tech stack

Java 21 · Spring Boot 3.3 · Spring Web · Spring Data JPA / Hibernate 6 · Spring Security · JJWT 0.12 · MySQL 8 · Flyway · Redis 7 · springdoc-openapi · JUnit 5 · Mockito · Docker Compose

## Architecture

```mermaid
flowchart LR
    Client -->|HTTP| Filters
    subgraph App[Spring Boot]
        Filters[JWT filter → Rate limit filter] --> Controllers
        Controllers --> Services
        Services --> Repositories
        Services --> Cache[LinkCacheService]
        Services -. async .-> Tracker[ClickTrackingService]
        Tracker --> Repositories
    end
    Repositories --> MySQL[(MySQL)]
    Cache --> Redis[(Redis)]
    Filters --> Redis
```

Package layout: `config`, `controller`, `service`, `repository`, `entity`, `dto`, `mapper`, `security`, `exception`, `util`.

### Redirect flow

```mermaid
sequenceDiagram
    participant V as Visitor
    participant RL as RateLimitFilter
    participant RC as RedirectController
    participant RS as RedirectService
    participant R as Redis
    participant DB as MySQL
    participant CT as ClickTrackingService (async)
    V->>RL: GET /aB3xY9z
    RL->>R: INCR rate:redirect:{ip}:{window}
    RL->>RC: allowed
    RC->>RS: resolve(code)
    RS->>R: GET link:aB3xY9z
    alt cache miss
        RS->>DB: SELECT ... WHERE short_code = ?
        RS->>R: SET link:aB3xY9z (TTL ≤ expiry)
    end
    RS-->>RC: link (active, not expired)
    RC-)CT: recordClick(id, context)
    RC-->>V: 302 Location: original URL
    CT->>DB: INSERT click_events, UPDATE click_count + 1
```

## Data model

```mermaid
erDiagram
    USERS ||--o{ SHORT_URLS : owns
    SHORT_URLS ||--o{ CLICK_EVENTS : receives
    USERS {
        bigint id PK
        varchar email UK
        varchar name
        varchar password_hash
        datetime created_at
    }
    SHORT_URLS {
        bigint id PK
        varchar short_code UK "utf8mb4_bin"
        varchar original_url
        bit custom_alias
        bit active
        datetime expires_at
        bigint click_count
        bigint user_id FK
        datetime created_at
        datetime updated_at
    }
    CLICK_EVENTS {
        bigint id PK
        bigint short_url_id FK
        datetime clicked_at
        varchar visitor_hash
        varchar referrer
        varchar user_agent
    }
```

Indexes: unique `short_code` (redirect lookup), `(user_id, created_at)` (paged "my links"), `(short_url_id, clicked_at)` (analytics range scans). Foreign keys cascade on delete.

## API

| Method | Path | Auth | Description |
|---|---|---|---|
| POST | `/api/auth/register` | – | Register, returns JWT (`201`) |
| POST | `/api/auth/login` | – | Login, returns JWT |
| GET | `/api/users/me` | JWT | Current user |
| POST | `/api/urls` | JWT | Create short link (`201` + `Location`) |
| GET | `/api/urls?page=0&size=20` | JWT | List own links, newest first |
| GET | `/api/urls/{id}` | JWT | Link details |
| PATCH | `/api/urls/{id}` | JWT | Change alias, expiry, active flag |
| DELETE | `/api/urls/{id}` | JWT | Delete link (`204`) |
| GET | `/api/urls/{id}/analytics?days=30` | JWT | Click analytics (1–365 days) |
| GET | `/{shortCode}` | – | `302` redirect, `404` unknown, `410` expired/disabled |
| GET | `/actuator/health` | – | Health check |

Interactive docs: `http://localhost:8080/swagger-ui.html`

Status codes used: `200`, `201`, `204`, `302`, `400` validation, `401` auth, `404` not found / not owned, `409` duplicate email or alias, `410` expired or disabled, `429` rate limited, `500`.

### Examples

```http
POST /api/urls
Authorization: Bearer <token>
Content-Type: application/json

{ "url": "https://spring.io/projects/spring-boot", "customAlias": "spring-boot", "expiresAt": "2027-06-30T23:59:59Z" }
```

```json
{
  "id": 1,
  "shortCode": "spring-boot",
  "shortUrl": "http://localhost:8080/spring-boot",
  "originalUrl": "https://spring.io/projects/spring-boot",
  "customAlias": true,
  "active": true,
  "expired": false,
  "expiresAt": "2027-06-30T23:59:59Z",
  "clickCount": 0,
  "createdAt": "2026-12-11T10:00:00Z",
  "updatedAt": "2026-12-11T10:00:00Z"
}
```

`PATCH /api/urls/{id}` accepts any subset of `customAlias`, `expiresAt`, `removeExpiration: true`, `active`.

Error shape:

```json
{
  "timestamp": "2026-12-11T10:00:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "path": "/api/urls",
  "fieldErrors": { "url": "URL is required" }
}
```

## Running

### 1. Configure secrets

```bash
cp .env.example .env
openssl rand -base64 32
```

Put the generated value in `JWT_SECRET` and set real database passwords. `.env` is git-ignored. The app reads it automatically through `spring.config.import`, and Docker Compose reads it for variable substitution.

### 2a. Everything in Docker

```bash
docker compose up --build -d
docker compose logs -f app
curl http://localhost:8080/actuator/health
```

### 2b. App locally, infrastructure in Docker

```bash
docker compose up -d mysql redis
mvn spring-boot:run
```

Flyway creates the schema on first start (`src/main/resources/db/migration`).

### 3. Postman

Import `postman/LinkFlow.postman_collection.json`. Run **Register** (or **Login**) first — the token and created link id are saved to collection variables automatically. Disable *Settings → Automatically follow redirects* to see the raw `302` on the Redirect request.

### Tests

```bash
mvn test
```

Unit tests need no database or Redis: repositories, Redis templates and services are mocked with Mockito, and the redirect controller is tested through standalone MockMvc.

### Inspect the cache and rate limiter

```bash
docker compose exec redis redis-cli KEYS 'link:*'
docker compose exec redis redis-cli TTL link:<shortCode>
docker compose exec redis redis-cli KEYS 'rate:*'
```

## Design decisions

**302 instead of 301.** Browsers cache `301` permanently, so repeat visits would never reach the server and could not be counted, and changing or disabling a link would not take effect. `302` plus `Cache-Control: no-store` keeps every click visible.

**Random Base62 codes with retry.** 7 Base62 characters give ~3.5 trillion combinations. The service checks existence first (cheap common case) and still relies on the unique constraint as the source of truth: a concurrent insert of the same code raises `DataIntegrityViolationException`, which triggers a retry with a new code. Alternatives are counter/ID-based Base62 encoding (no collisions but predictable, enumerable URLs) or hashing the URL (deterministic but needs collision handling anyway).

**Binary collation on `short_code`.** MySQL's default collation is case-insensitive, which would make `abc` and `ABC` the same code and silently halve the keyspace. `utf8mb4_bin` makes codes case-sensitive.

**Cache-aside.** Reads check Redis first, fall back to MySQL and populate the cache. TTL is the smaller of the configured TTL and the time until the link expires, so expired links never linger in cache. Updates and deletes evict keys after the transaction commits, so a concurrent reader cannot re-cache stale data mid-transaction. Redis failures are logged and the app falls back to the database (fail-open).

**Async click tracking.** The redirect response does not wait for analytics writes. `@Async` runs `ClickTrackingService` on virtual threads; `click_count` is incremented with a single atomic `UPDATE ... SET click_count = click_count + 1` to avoid lost updates. Trade-off: a crash between response and write can lose a click; a message queue (Kafka/RabbitMQ) would make it durable.

**Rate limiting.** Fixed-window counter per key per minute, incremented and expired atomically with a Lua script. Limits: 10/min auth per IP, 60/min API per user, 120/min redirects per IP. Responses include `X-RateLimit-Limit`, `X-RateLimit-Remaining` and `Retry-After`. Sliding windows or token buckets (e.g. Bucket4j) smooth out the burst allowed at window edges.

**Privacy.** Raw IPs are not stored; `visitor_hash` is a SHA-256 of IP + User-Agent and powers the unique-visitor count. `X-Forwarded-For` is trusted for client IP, which is correct only behind a trusted proxy — restrict it in real deployments.

**Security.** Stateless JWT (HS256) carrying user id and email, so authenticated requests need no DB lookup. Passwords are BCrypt-hashed and capped at 72 characters (BCrypt's input limit). Secrets come from environment variables only. Users can only see their own links; foreign ids return `404` rather than `403` so ids can't be probed.

## Interview questions this project prepares you for

- How would you design a URL shortener for 100M links/day? Where are the bottlenecks?
- 301 vs 302 vs 307 — which and why?
- How do you guarantee unique short codes under concurrency?
- Explain cache-aside. What happens on cache stampede, and how do you invalidate correctly?
- What's inside a JWT? How is it verified? How would you revoke one?
- Why BCrypt over SHA-256 for passwords?
- Fixed window vs sliding window vs token bucket rate limiting.
- Which indexes did you add and which queries do they serve?
- Why is `@Async` + `@Transactional` on the same method fine here, and when does self-invocation break proxies?

## Possible next steps

Testcontainers integration tests · refresh tokens · QR code generation · geo/device analytics · Kafka-based click pipeline · React dashboard

## Portfolio

**GitHub description:** URL shortener & analytics API — Spring Boot 3, Java 21, MySQL, Redis cache-aside, JWT auth, rate limiting, async click tracking, Docker Compose.

**Resume entry:**

**LinkFlow – URL Shortener & Analytics Platform** | Java 21, Spring Boot, MySQL, Redis, Spring Security, JWT, Docker
- Built a Bitly-style REST API with JWT auth, custom aliases, link expiration and per-link analytics (daily series, unique visitors, top referrers).
- Cut redirect lookups to a single Redis read using a cache-aside layer with expiry-aware TTLs and after-commit invalidation.
- Implemented collision-safe Base62 code generation backed by unique constraints and retry, and Redis Lua-based rate limiting returning `429` with `Retry-After`.
- Moved click tracking off the request path with async processing and atomic counter updates; containerized app, MySQL and Redis with Docker Compose and covered services with JUnit 5/Mockito tests.
