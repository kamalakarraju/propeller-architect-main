# Corporate Learning Progress, Intervention & Compliance Tracking System

Tehnothon Propeller Architect — Spring Boot + **React 18** SPA aligned with the implementation guide and problem statement.

## Repository structure

```
propeller-architect/
├── frontend/                         # React 18 + Vite UI (builds into backend/static)
├── backend/                          # Spring Boot modular monolith (Java 11)
├── build.ps1                         # Full Windows build script
├── docker-compose.yml
├── Corporate_Learning_System_*.md    # Architect deliverables
└── ARCHITECT_PROMPTS_LOG.md
```

## Quick start (full build)

**Prerequisites:** Node 18+, Java 11+, Maven 3.8+

```powershell
# From repo root
.\build.ps1
cd backend
java -jar target/corporate-learning-tracker-0.1.0-SNAPSHOT.jar --spring.profiles.active=local
```

Open **http://localhost:8080/#/login** → click **Sign in as Employer**.

### UI-only rebuild

```powershell
cd frontend
npm install
npm run build
```

### Backend only (after UI built)

```powershell
cd backend
mvn test package
java -jar target/corporate-learning-tracker-0.1.0-SNAPSHOT.jar --spring.profiles.active=local
```

**Regression smoke:** `.\scripts\smoke-test.ps1` (see `scripts/BASELINE.md`).

## POC login (employer portal + role demo)

The demo supports **two sign-in paths**:

1. **Sign in as Employer** — one-click `LND_ADMIN` session with full employer portal nav (12 links). No OAuth token required.
2. **Advanced role login** — L&D Admin, Trainer, Compliance, Integrator, or Employee via OAuth (`password: demo`). Each role lands on its home route and sees role-specific nav only.

RBAC is **disabled by default** (`RBAC_ENABLED=false`). When enabled, API calls use `X-User-Role` and optional Bearer token from OAuth.

### Enabling RBAC (Step 2.2)

| Method | Command |
|--------|---------|
| Environment variable | `$env:RBAC_ENABLED="true"; java -jar ... --spring.profiles.active=local` |
| Spring profile | `java -jar ... --spring.profiles.active=local,local-rbac` |
| Docker | Set `RBAC_ENABLED=true` in `.env` |

With RBAC on, sign in via **Advanced role login** (OAuth) or employer shortcut (`X-User-Role: LND_ADMIN`). Requests without a role header return **403**.

| Role | Home route | OAuth username | Notes |
|------|------------|----------------|-------|
| Employer (shortcut) | `#/lnd` | — | Full portal; `ingestApiKey` set |
| L&D Admin | `#/lnd` | `lnd.admin` | Same APIs as employer shortcut |
| Trainer | `#/trainer` | `trainer` | Cohort dashboard + profiles/interventions |
| Compliance | `#/compliance` | `compliance` | Reports + audit |
| Integrator | `#/ingestion` | `integrator` | Ingestion + error queue |
| Employee | `#/my-learning` | `employee` or `employee.risk` | Self-view only; locked to employee number |

Demo accounts are listed at `GET /api/v1/auth/demo-users`.

| Screen | Route | Capabilities |
|--------|-------|--------------|
| **L&D Dashboard** | `#/lnd` | KPIs, at-risk queue, severity bar chart, 7-day evaluation trend |
| **Compliance** | `#/compliance` | Generate report; export CSV, HTML, PDF; intervention effectiveness chart |
| **Trainer View** | `#/trainer` | Cohort at-risk dashboard (Operations) |
| **Data Ingestion** | `#/ingestion` | POST attendance, assessments, milestones (X-API-Key) |
| **My Learning** | `#/my-learning` | Employee self-view (UC-DASH-003); employer can preview any employee |
| **Learning Records** | `#/learning-records` | Per-employee attendance, assessments, milestones |
| **Employees & Depts** | `#/admin` | Create/edit employees and departments |
| **Profiles** | `#/profiles` | Aggregated learning profiles |
| **Interventions** | `#/interventions` | Assign, track, record outcomes |
| **Risk Rules** | `#/rules` | Create, edit, dry-run, activate rules |
| **Error Queue** | `#/errors` | Ingestion error reconciliation |
| **Audit Trail** | `#/audit` | Risk and system audit events |

All tables include **text search** and **pagination** (page size 100). API calls send `X-User-Role: EMPLOYER` and optional Bearer token.

**Optional:** Set `RBAC_ENABLED=true` to enforce role-based API access. OAuth2 demo: `POST /api/v1/oauth/token` with `username` + `password` (`demo`).

## Seeded demo data

| Data | Count |
|------|-------|
| Employees | 10 (9 at-risk scenarios + 1 star performer) |
| Departments | 3 (Operations, IT, Human Resources) |
| Active risk rules | 15 |
| Interventions | 6 |
| Ingestion errors | 2 |

Local H2 is in-memory — data resets on app restart.

## Docker

```powershell
docker compose up --build
```

Builds React UI + Spring Boot in one image.

## API overview

| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/v1/ingest/*` | Ingest data (`X-API-Key`) |
| GET | `/api/v1/profiles`, `/profiles/me`, `/profiles/{id}/history` | Learning profiles and history |
| GET/POST/PUT | `/api/v1/rules` | Rule library, create, edit |
| POST | `/api/v1/rules/dry-run` | Rule simulation |
| POST | `/api/v1/risk/evaluate` | Batch risk engine |
| GET | `/api/v1/risk/at-risk` | At-risk queue + recommended actions |
| GET/POST/PUT | `/api/v1/employees`, `/api/v1/departments` | Organization admin CRUD |
| POST/PATCH | `/api/v1/interventions` | Assign, status, outcomes |
| GET | `/api/v1/dashboard/{lnd,trainer,compliance}` | Role dashboards |
| POST | `/api/v1/reports/compliance` | Generate report |
| GET | `/api/v1/reports/{id}/export?format=csv\|html\|pdf` | Export |
| GET | `/api/v1/audit` | Audit trail |
| POST | `/api/v1/ingestion-errors/{id}/resolve` | Resolve ingest errors |

Swagger: http://localhost:8080/swagger-ui.html

## Documentation index

| Step | Document |
|------|----------|
| 1–4 | `Corporate_Learning_System_*.md` (analysis, use cases, tests, HLD) |
| 5 | `Corporate_Learning_System_POC_Documentation.md` |
| 6 | `Corporate_Learning_System_Presentation.md` |
| Deploy | `POC_DEPLOYMENT_REFERENCE.md` |
