# OpsPilot - IT Operations and Incident Management Platform

Alerts come in, OpsPilot de-duplicates them, scores their priority, assigns a team and engineer, tracks the
SLA clock, escalates breaches, and shows everything on live dashboards.

**Stack:** Java 25, Spring Boot 4.0.x (MVC, Security, Data JPA, Validation, WebSocket, Scheduling), PostgreSQL 17,
Flyway, JWT (HS256) + BCrypt, plain HTML/CSS/JS with Bootstrap 5, Chart.js, Font Awesome and STOMP over WebSocket.

> **Please read first - build status.** This project was written in an environment that had no access to Maven
> Central and only JDK 21, so it has **not been compiled or run against Java 25 / Spring Boot 4**. What *was* checked:
> Java syntax and cross-class references (javac, own classes only), JavaScript syntax (`node --check`), and that every
> element ID used by the page scripts exists in the HTML. Expect that the first `mvn clean verify` may need a few small
> fixes for Spring Boot 4 API differences. If something fails, send me the first error and I will fix it.

## 1. Prerequisites

| Tool | Version |
|---|---|
| JDK | 25 (Temurin recommended) |
| Maven | 3.9+ |
| Docker Desktop | any recent (for PostgreSQL, or for the full stack) |

## 2. Run it

### Option A - everything in Docker
```bash
cp .env.example .env        # then edit POSTGRES_PASSWORD and JWT_SECRET
docker compose up --build
```
Open http://localhost:8080

### Option B - app from your IDE / Maven, database in Docker
```bash
docker compose -f docker-compose.dev.yml up -d
mvn clean verify            # compiles and runs the unit tests
mvn spring-boot:run
```
Open http://localhost:8080 . Flyway creates all tables on first start and the demo data seeder fills them.

### Environment variables
| Variable | Default | Meaning |
|---|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | local Postgres / `opspilot` | database connection |
| `JWT_SECRET` | dev-only value | **min. 32 chars; always set your own outside local dev** |
| `JWT_EXPIRATION_MINUTES` | 480 | session length |
| `DUPLICATE_WINDOW_MINUTES` | 30 | duplicate-alert window |
| `SIMULATION_ENABLED` | false | generate a random alert every ~90 s |
| `SEED_ENABLED` | true | create demo users/incidents when the users table is empty |
| `CORS_ORIGINS` | localhost | allowed browser origins |
| `JPA_DDL_AUTO` | none | set to `validate` to make Hibernate check the schema |

## 3. Demo accounts (local development only - change or disable seeding for any shared deployment)

| Role | Username | Password |
|---|---|---|
| ADMIN | `admin` | `Admin@123` |
| ENGINEER | `engineer` | `Engineer@123` |
| VIEWER | `viewer` | `Viewer@123` |

More engineers (`priya.dba`, `rahul.net`, `sneha.app`, `arjun.sec`, `vikram.api`) use `Engineer@123`.
Passwords are stored as BCrypt hashes only. Five failed logins lock an account for 5 minutes.

## 4. What each role can do

| Action | VIEWER | ENGINEER | ADMIN |
|---|:-:|:-:|:-:|
| View dashboard, incidents, services, teams, SLA, reports | yes | yes | yes |
| Create incident / send or simulate alerts | no | yes | yes |
| Change status, comment, edit | no | own or unclaimed-team incidents | all |
| Assign / reassign | no | request only | yes |
| Reopen a closed incident | no | no | yes |
| Manage services, teams, SLA policies | no | no | yes |
| Users, audit log, classification rules | no | no | yes |

Security is enforced in three layers on the server (URL rules, `@PreAuthorize`, ownership checks); hiding buttons in
the UI is only cosmetic.

## 5. How it works

- **Duplicate detection** - fingerprint = SHA-256(service + category + normalised description). Normalising lower-cases,
  strips digits/punctuation, drops stop words and sorts the words. A matching open incident inside the window absorbs the
  alert (alert count rises, severity/priority can only go up). Replays with the same `externalId` are idempotent.
- **Priority** - admin rules run in order, first match wins. Otherwise
  `score = severity(1-4) + service criticality(1-4) + 2 if customer impact + up to 2 for extra affected services`;
  `>=10` P1, `>=7` P2, `>=5` P3, else P4.
- **Assignment** - teams matching the alert category and available are preferred (teams with engineers first); P3/P4
  respect team capacity, P1/P2 may overflow. Fallback: Application Support, then any available team. The engineer with the
  lowest weighted workload (P1=4 ... P4=1) is chosen.
- **Lifecycle** - NEW -> ASSIGNED -> ACKNOWLEDGED -> IN_PROGRESS -> RESOLVED -> CLOSED, reopen via IN_PROGRESS (admin for
  closed). Every change is written to incident history and the audit log.
- **SLA** - deadlines = creation time + policy minutes. A scheduler (every 30 s) marks breaches and escalates P1/P2:
  level 1 immediately, then every 30 minutes up to level 3, notifying admins. States: ON_TRACK, AT_RISK (<25% left),
  BREACHED, MET, NO_POLICY. The default targets (P1 5 min / 1 h, P2 15 min / 4 h, P3 1 h / 8 h, P4 4 h / 24 h) are demo
  values, editable on the SLA page.
- **Realtime** - STOMP at `/ws` (JWT checked on CONNECT); topics `/topic/incidents`, `/topic/dashboard`,
  `/user/queue/notifications`.

## 6. API

Swagger UI: http://localhost:8080/swagger-ui.html - click *Authorize* and paste the token from `POST /api/auth/login`.
Health: `/actuator/health`. Main groups: `/api/auth`, `/api/users`, `/api/teams`, `/api/services`, `/api/alerts`,
`/api/incidents`, `/api/sla`, `/api/classification-rules`, `/api/dashboard`, `/api/reports` (CSV export),
`/api/audit`, `/api/notifications`, `/api/settings`.

Quick test:
```bash
TOKEN=$(curl -s localhost:8080/api/auth/login -H 'Content-Type: application/json' \
  -d '{"username":"admin","password":"Admin@123"}' | sed -E 's/.*"token":"([^"]+)".*/\1/')
curl -s localhost:8080/api/alerts/scenarios -H "Authorization: Bearer $TOKEN"
```

## 7. Project layout
```
src/main/java/com/opspilot/  config, security, controller, service, repository, entity, dto, mapper,
                             scheduler, websocket, exception, util, enums, validation
src/main/resources/          application.yml, db/migration (Flyway V1 schema, V2 reference data), static/ (14 pages)
src/test/java/               JUnit 5 unit tests (no Spring context, no database needed)
```

## 8. Known limits
- Reports export CSV only (no PDF).
- The token blacklist is in memory (single instance); use Redis for multi-instance.
- `DELETE /api/users/{id}` deactivates the account instead of deleting history.
- The simulated monitoring is generated data, not a real integration.
- Only unit tests exist; there are no integration tests against a live database yet.

## 9. Troubleshooting
- **`release version 25 not supported`** - Maven is using an older JDK. Check `mvn -version`, set `JAVA_HOME` to JDK 25.
- **Compilation error mentioning a Spring/Jackson class** - Boot 4 moved packages; send me the error line.
- **`password authentication failed`** - the Postgres volume was created with another password; run
  `docker compose down -v` (this deletes data) and start again.
- **`JWT secret must be at least 32 bytes`** - set a longer `JWT_SECRET`.
- **Port 8080 in use** - set `PORT=8081`.
- **Blank dashboard** - open the browser console; a 401 means the token expired, log in again.
