# Auth-Service

[![CI](https://github.com/Mattarek/Auth-Service/actions/workflows/ci.yml/badge.svg?branch=develop)](https://github.com/Mattarek/Auth-Service/actions/workflows/ci.yml)
![Java](https://img.shields.io/badge/Java-25-ED8B00?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.1-6DB33F?logo=springboot&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-18-4169E1?logo=postgresql&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-Compose-2496ED?logo=docker&logoColor=white)
![Coverage](https://img.shields.io/badge/coverage-%E2%89%A580%25-brightgreen)

Authentication and account management microservice. It registers users with email confirmation,
issues **RS256-signed JWT access tokens**, publishes its public key as a **JWKS** endpoint for other services,
and covers the full password lifecycle: change, reset, expiry with reminders. The service is observable
(health probes, Prometheus metrics, Grafana dashboard, JSON logs with trace ids) and runs as a hardened Docker image.

---

## Table of contents

- [Features](#features)
- [Architecture](#architecture)
- [Tech stack](#tech-stack)
- [Getting started](#getting-started)
- [Try it: register, activate, log in](#try-it-register-activate-log-in)
- [API](#api)
- [Observability](#observability)
- [Configuration](#configuration)
- [Testing and quality](#testing-and-quality)
- [Design decisions](#design-decisions)
- [Known limitations](#known-limitations)
- [Project structure](#project-structure)
- [Development workflow](#development-workflow)

---

## Features

| Area | What it does |
|---|---|
| Registration | Email + password, password policy (12-128 characters, a letter and a digit), account created as `PENDING_ACTIVATION` |
| Activation | One-time token sent by email (valid 24 h), resend endpoint that does not reveal whether an email exists |
| Login | JWT access token (RS256, 15 min), account lock for 15 min after 5 failed attempts, timing-attack protection for unknown emails |
| JWKS | `GET /.well-known/jwks.json` publishes only the public key, so resource servers verify tokens without sharing a secret |
| Password change | Requires the current password; access tokens issued before the change stop working |
| Password reset | One-time token by email (valid 30 min) |
| Password expiry | Passwords expire after 180 days; reminders 30, 14, 7, 3 and 1 day before; from 7 days the email contains a change link valid until expiry |
| Rate limiting | Token bucket per client IP and endpoint on all public `POST` endpoints (10 requests / minute), `429` with `Retry-After` |
| Errors | Every error is an RFC 9457 `application/problem+json` with a stable `code` (e.g. `TOKEN_INVALID`) |
| Housekeeping | Scheduled cleanup of expired one-time tokens |
| Observability | Liveness/readiness probes, Prometheus metrics for logins, registrations, password changes and notification failures, JSON logs with `traceId` |

## Architecture

```mermaid
flowchart LR
    client([Client]) -->|HTTPS :8080| app
    rs([Other services]) -->|GET /.well-known/jwks.json| app

    subgraph compose[Docker Compose network]
        app[auth-service<br/>:8080 API<br/>:8081 actuator]
        db[(PostgreSQL)]
        prom[Prometheus]
        graf[Grafana]
        app -->|JPA / Liquibase| db
        prom -->|scrape :8081/actuator/prometheus| app
        graf -->|PromQL| prom
    end
```

Inside the application each feature lives in its own package (`account`, `auth`, `passwordreset`, `passwordexpiry`, ...).
A request goes **controller → service → entity / repository**; business rules sit in the `Account` entity
(e.g. `isPasswordExpiredAt`, `registerFailedLogin`), controllers only map HTTP to service calls.

Emails are sent **after the database transaction commits**:

```mermaid
sequenceDiagram
    actor U as Client
    participant C as AccountController
    participant S as RegistrationService
    participant DB as PostgreSQL
    participant L as ActivationLinkSender
    participant N as NotificationClient

    U->>C: POST /api/v1/accounts
    C->>S: register(email, password)
    S->>DB: INSERT account, INSERT token (SHA-256 hash)
    S-->>S: publish ActivationTokenIssuedEvent
    DB-->>S: COMMIT
    C-->>U: 201 Created
    Note over L: @TransactionalEventListener(AFTER_COMMIT)
    L->>N: send activation link (raw token)
```

## Tech stack

| Area | Technology |
|---|---|
| Language | Java 25 |
| Framework | Spring Boot 4.1 (Web MVC, Validation, Scheduling) |
| Security | Spring Security, OAuth2 Resource Server, Nimbus JOSE (RS256, JWKS), bcrypt |
| Persistence | Spring Data JPA (Hibernate), PostgreSQL 18, Liquibase |
| API docs | springdoc-openapi (Swagger UI, dev profile) |
| Observability | Spring Boot Actuator, Micrometer, Prometheus, Grafana, Micrometer Tracing (Brave), ECS JSON logs |
| Rate limiting | Token bucket + Caffeine cache |
| Testing | JUnit, Mockito, AssertJ, Testcontainers, JaCoCo (80% gate) |
| Build / run | Maven wrapper, multi-stage Docker image, Docker Compose, GitHub Actions |

## Getting started

### Prerequisites

- JDK 25+
- Docker (Docker Desktop on macOS / Windows)

No local Maven installation is needed, use the wrapper (`./mvnw`).

### 1. Environment file

```bash
cp .env.example .env
```

Fill in `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD` and `GRAFANA_ADMIN_PASSWORD`.
`.env` is git-ignored and is read by Docker Compose and by the `dev` profile.

### 2a. Development mode: app in the IDE, database in Docker

```bash
docker compose up -d                                   # starts only PostgreSQL
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev  # or IntelliJ with active profile "dev"
```

| What | Where |
|---|---|
| API | http://localhost:8080/api/v1/... |
| Swagger UI | http://localhost:8080/swagger-ui/index.html |
| Actuator | http://localhost:8081/actuator/health |
| Email tokens | application console (`Notification ordered: ... token=...`) |

The `dev` profile signs JWTs with an ephemeral RSA key, so tokens do not survive a restart.

### 2b. Full stack: everything in Docker

Generate the JWT signing keys once (the `keys/` directory is git-ignored):

```bash
mkdir keys
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out keys/jwt-private.pem
openssl pkey -in keys/jwt-private.pem -pubout -out keys/jwt-public.pem
```

Start the stack (stop the app in the IDE first, both use port 8080, or set `APP_PORT=18080`):

```bash
docker compose --profile full up -d --build
docker compose --profile full ps        # wait for app: (healthy)
```

| What | Where |
|---|---|
| API | http://localhost:8080/api/v1/... |
| Prometheus | http://localhost:9090 |
| Grafana | http://localhost:3000 (user `admin`, password from `.env`) |
| Actuator | not published; `docker compose exec app curl -s localhost:8081/actuator/health` |
| Logs (JSON) | `docker compose logs -f app` |

Stop with `docker compose --profile full down` (data stays in volumes; `down -v` deletes it).

## Try it: register, activate, log in

Works in both modes (in the full stack the activation token is read from the container logs):

```bash
# 1. register -> 201
curl -i -X POST localhost:8080/api/v1/accounts -H 'Content-Type: application/json' \
  -d '{"email":"jan@example.com","password":"batterystaple2"}'

# 2. read the activation token (full stack; in dev mode copy it from the console)
TOKEN=$(docker compose logs app | grep -o 'activation link for jan@example.com, token=[A-Za-z0-9_-]*' \
  | tail -1 | sed 's/.*token=//')

# 3. activate -> 204
curl -i -X POST localhost:8080/api/v1/accounts/activation -H 'Content-Type: application/json' \
  -d "{\"token\":\"$TOKEN\"}"

# 4. log in -> 200 {"accessToken": "...", "tokenType": "Bearer", "expiresIn": 900}
ACCESS_TOKEN=$(curl -s -X POST localhost:8080/api/v1/auth/login -H 'Content-Type: application/json' \
  -d '{"email":"jan@example.com","password":"batterystaple2"}' | sed 's/.*"accessToken":"\([^"]*\)".*/\1/')

# 5. call a protected endpoint -> 204
curl -i -X PUT localhost:8080/api/v1/accounts/me/password -H 'Content-Type: application/json' \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  -d '{"currentPassword":"batterystaple2","newPassword":"correcthorse12"}'
```

## API

Full contract with request/response schemas and error codes: Swagger UI in the `dev` profile.

| Method | Path | Auth | Success | Description |
|---|---|---|---|---|
| `POST` | `/api/v1/accounts` | public | `201` | Register an account |
| `POST` | `/api/v1/accounts/activation` | public | `204` | Activate with the email token |
| `POST` | `/api/v1/accounts/activation/resend` | public | `202` | Resend the activation link |
| `POST` | `/api/v1/auth/login` | public | `200` | Log in, returns a JWT access token |
| `PUT` | `/api/v1/accounts/me/password` | Bearer JWT | `204` | Change own password |
| `POST` | `/api/v1/password-reset/requests` | public | `202` | Request a reset link |
| `POST` | `/api/v1/password-reset/confirmation` | public | `204` | Set a new password with the reset token |
| `POST` | `/api/v1/password-expiry/confirmation` | public | `204` | Set a new password with the expiry reminder token |
| `GET` | `/.well-known/jwks.json` | public | `200` | Public signing key (JWK Set), cacheable 15 min |

Example error:

```json
{
  "title": "Validation failed",
  "status": 400,
  "detail": "Request contains invalid fields",
  "instance": "/api/v1/accounts",
  "code": "VALIDATION_FAILED",
  "errors": [{ "field": "password", "message": "must be between 12 and 128 characters" }]
}
```

## Observability

| Signal | How |
|---|---|
| Health | `/actuator/health/liveness` (process alive), `/actuator/health/readiness` (includes the database). Details only for `ADMIN` |
| Metrics | `/actuator/prometheus`, scraped by Prometheus every 15 s. Custom metrics `auth_login_attempts_total{outcome}`, `auth_registrations_total`, `auth_password_changes_total{type}` (change, reset, expiry) and `auth_notifications_failures_total{type}`, plus HTTP, JVM and connection pool metrics |
| Dashboard | Grafana dashboard *Auth Service* provisioned from `observability/grafana/`: login attempts by outcome, API p95 latency, registrations and password changes, notification failures, JVM heap |
| Logs | ECS JSON in the `prod` profile, every line of a request carries `traceId` and `spanId` |

Actuator runs on a **separate port 8081** that is not published by Docker Compose. `health` and `prometheus`
are open inside the internal network; every other actuator endpoint requires the `ADMIN` role, and only
`health`, `info`, `metrics` and `prometheus` are exposed at all (a test guards that `env` and `heapdump` stay hidden).

Useful PromQL:

```promql
sum by (outcome) (rate(auth_login_attempts_total[5m])) * 60          # login attempts per minute
sum by (status) (rate(http_server_requests_seconds_count[5m]))        # requests per second by status
sum by (type) (increase(auth_password_changes_total[1h]))             # password changes in the last hour
up{job="auth-service"}                                                # 1 = app reachable
```

## Configuration

Profiles:

| Profile | Purpose | Database | JWT keys |
|---|---|---|---|
| `dev` | Local development | Compose PostgreSQL, credentials from `.env` | Ephemeral, generated at startup |
| `test` | Integration tests | Testcontainers | Ephemeral |
| `prod` | Production / full stack | `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | PEM files from `JWT_PRIVATE_KEY_LOCATION`, `JWT_PUBLIC_KEY_LOCATION` |

Always run with an explicit profile. Main application settings (`application.properties`, overridable by environment variables):

| Property | Default | Meaning |
|---|---|---|
| `auth.jwt.access-token-validity` | `15m` | Access token lifetime |
| `auth.login.max-failed-attempts` / `lock-duration` | `5` / `15m` | Account lock after failed logins |
| `auth.tokens.activation-validity` | `24h` | Activation link lifetime |
| `auth.tokens.password-reset-validity` | `30m` | Reset link lifetime |
| `auth.rate-limit.capacity` / `refill-period` | `10` / `1m` | Requests per client and endpoint |
| `auth.password-expiry.max-age` | `180d` | Password lifetime |
| `auth.password-expiry.reminder-days` | `30,14,7,3,1` | Reminder schedule |
| `auth.tokens.cleanup.cron` | `0 0 3 * * *` | Expired token cleanup |

Docker Compose variables (`.env`): `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD`, `GRAFANA_ADMIN_PASSWORD`,
optional `DB_PORT`, `APP_PORT`, `PROMETHEUS_PORT`, `GRAFANA_PORT`, `GRAFANA_ADMIN_USER`.

## Testing and quality

```bash
./mvnw verify    # unit + integration tests, JaCoCo coverage gate
./mvnw test      # unit tests only (fast, no Docker)
```

- **Unit tests** (`*Test`, Surefire): domain rules in entities and services, with a fixed `Clock`.
- **Integration tests** (`*IT`, Failsafe): the whole application against a real PostgreSQL in Testcontainers,
  over HTTP (MockMvc, and real HTTP for the actuator port).
- **Coverage gate**: the build fails below 80% line or branch coverage (report: `target/site/jacoco/index.html`).
- **CI**: GitHub Actions runs `./mvnw verify` on every push and pull request to `develop` and `main`.

## Design decisions

**RS256 + JWKS instead of a shared secret (HS256).** With HS256 every service that verifies tokens needs the
secret, so every one of them could also forge tokens. With RS256 only auth-service holds the private key;
other services download the public key from `/.well-known/jwks.json`, cache it and can only verify.
The `kid` header allows key rotation without downtime.

**Passwords with bcrypt, one-time tokens with SHA-256.** Passwords are short and guessable, so they need a slow,
salted hash. One-time tokens are 256 random bits, impossible to brute-force, so a fast SHA-256 is enough and lets
us find the token by its hash with a single indexed query. In both cases a database leak reveals nothing usable.

**Emails after commit.** Notifications are published as events and sent by `@TransactionalEventListener(AFTER_COMMIT)`.
If the transaction rolls back, no email with a link to a non-existent token is sent; a failing email provider
does not roll back the registration.

**Token bucket rate limiting on public `POST` endpoints.** A bucket of 10 tokens refilled over a minute allows short bursts
but caps sustained guessing of passwords or tokens. It is applied per client IP and endpoint, in a servlet filter,
before the request reaches Spring MVC; clients get `429` with `Retry-After`.

**Actuator on a separate port.** Prometheus and container health checks have no JWT, so they need unauthenticated
access. Instead of opening actuator on the public port, it listens on 8081, which only the internal Docker network
can reach; sensitive endpoints are not exposed at all.

**Business rules in the entity.** `Account` decides whether it is locked, expired or due for a reminder, and has no
setters. Services orchestrate (transactions, repositories, events), so the rules are tested with plain unit tests
and cannot be bypassed by another service.

## Known limitations

- **No real email delivery.** `MockNotificationClient` logs notifications; the local Docker stack logs the raw tokens
  on purpose (`AUTH_NOTIFICATIONS_MOCK_LOGTOKENS`). A production deployment needs an SMTP / email API implementation
  of `NotificationClient`.
- **No admin provisioning.** The `ADMIN` role exists and protects actuator details, but there is no endpoint or
  bootstrap mechanism that grants it.
- **In-memory rate limiting.** Buckets live in one JVM; several instances behind a load balancer would each keep their
  own limits (a shared store such as Redis would be needed).
- **No refresh tokens.** Clients log in again after the 15-minute access token expires.

## Project structure

```
├── src/main/java/com/authservice
│   ├── account          # registration, activation, password change, Account entity
│   ├── auth             # login, login metrics
│   ├── passwordreset    # forgotten password flow
│   ├── passwordexpiry   # expiry reminders, change-by-link
│   ├── token            # one-time tokens (issue, consume, cleanup job)
│   ├── security         # Spring Security, JWT issuing/decoding, JWKS endpoint
│   ├── ratelimit        # token bucket filter
│   ├── notification     # notification model and client
│   └── common           # error handling (ProblemDetail), configuration
├── src/main/resources
│   ├── application.properties, application-{dev,test,prod}.properties
│   └── db/changelog     # Liquibase migrations
├── src/test/java        # unit (*Test) and integration (*IT) tests
├── observability        # Prometheus scrape config, Grafana provisioning and dashboard
├── Dockerfile           # multi-stage build, non-root runtime, health check
├── compose.yaml         # PostgreSQL (default) + app, Prometheus, Grafana (profile "full")
└── .env.example         # template for the local .env
```

## Development workflow

```
feature branch ──PR (squash)──▶ develop ──PR (review, merge commit)──▶ main
```

- Every change starts from an up-to-date `develop` and goes through a pull request; CI must pass before merging.
- Feature → `develop`: squash and merge, branch deleted afterwards. `develop` → `main`: merge commit.
- Branch names `<type>/<short-description>`, commit messages follow
  [Conventional Commits](https://www.conventionalcommits.org/) (`feat`, `fix`, `docs`, `refactor`, `test`, `build`, `ci`, `chore`).
