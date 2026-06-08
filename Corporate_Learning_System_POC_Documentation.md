# Corporate Learning System — POC Documentation

**Document version:** 4.0  
**Date:** June 8, 2026  
**Purpose:** Fifth deliverable per evaluation rubric — POC (20 marks), aligned with implementation guide

---

## 1. Working Prototype Summary

The POC is a **Spring Boot modular monolith** + **React 18 SPA** (per HLD / implementation guide §5.1) demonstrating problem-statement must-haves and use-case workflows through a consolidated **Employer portal**.

| Feature | POC evidence |
|---------|--------------|
| API ingestion (attendance, assessments, milestones) | `IngestionController` + REST API (`X-API-Key`) |
| Employee learning profile aggregation | `ProfileService` + Profiles screen |
| Detailed learning history (attendance, assessments, milestones) | `GET /api/v1/profiles/{id}/history` + **Learning Records** screen |
| Employee and department administration | `OrganizationAdminController` + **Employees & Depts** screen |
| Configurable JSON risk rules (15 with actions) | `CorporateRiskRules` + Rules screen + dry-run + **edit** |
| At-risk learner classification | Risk engine + L&D dashboard |
| Intervention tracking (assign, progress, outcome) | `InterventionController` + Interventions screen |
| Compliance reporting | Generate + **CSV / HTML / PDF** export (API) |
| Employer operational dashboard | React L&D dashboard with KPIs and at-risk queue |
| RBAC | `RoleAuthFilter` — **disabled by default** (`RBAC_ENABLED=false`); optional multi-role when enabled |
| Trend-based rules | `score_trend_decline`, `attendance_trend_decline` |
| Scheduled risk batch | `RiskScheduler` |
| Audit trail | `AuditService` + Audit screen |
| Ingestion error reconciliation | Error queue + resolve API + UI |
| Table search and pagination | All data tables — search bar + page size 100 |
| OAuth2 login (JWT) | `POST /api/v1/oauth/token` (optional; POC uses employer sign-in) |
| In-app notifications | `notifications` table + bell UI |
| Intervention approval workflow | `PENDING_APPROVAL` → Approve → `ASSIGNED` |
| Rule creation UI | Structured form → JSON rule → save draft → activate |

**Automated tests:** 6 unit/integration tests (`RuleEvaluatorTest`, `RiskIntegrationTest`).

**Seed data:** 10 employees, 3 departments, 15 active rules, 6 interventions, 2 ingestion errors.

---

## 2. React UI Screens (Employer portal)

| # | Screen | Route | Description |
|---|--------|-------|-------------|
| 1 | Login | `#/login` | **Sign in as Employer** (single button) |
| 2 | L&D operational dashboard | `#/lnd` | KPIs, at-risk queue, run risk evaluation |
| 3 | Learning Records | `#/learning-records` | Employee dropdown + Assessments / Attendance / Milestones tabs |
| 4 | Employees & Depts | `#/admin` | Create/edit employees and departments |
| 5 | Employee profiles list | `#/profiles` | Aggregated profiles with search/pagination |
| 6 | Interventions | `#/interventions` | Assign, start, outcome, approval |
| 7 | Risk rules & dry-run | `#/rules` | Create, **edit**, dry-run, activate |
| 8 | Ingestion errors | `#/errors` | Error queue + resolve |
| 9 | Audit trail | `#/audit` | Risk and system audit events |

Source: `frontend/src/App.jsx` — builds to `backend/src/main/resources/static/`.

> **Note:** Target architecture (use case doc) defines separate Trainer, Compliance, Employee, and Integrator screens. The POC consolidates employer-facing workflows into the routes above for demo simplicity.

---

## 3. Code Repository

| Item | Location |
|------|----------|
| React UI | `frontend/` |
| Backend | `backend/src/main/java/com/corplearning/` |
| Built static assets | `backend/src/main/resources/static/` |
| DB migrations | `backend/src/main/resources/db/migration/` (includes `V4__departments.sql`) |
| Docker | `docker-compose.yml`, `backend/Dockerfile` (multi-stage: Node + Maven) |

---

## 4. Deployment Instructions

### 4.1 Full build (recommended)

```powershell
.\build.ps1
cd backend
java -jar target/corporate-learning-tracker-0.1.0-SNAPSHOT.jar --spring.profiles.active=local
```

### 4.2 Docker Compose

```bash
docker compose up --build
```

### 4.3 Environment variables

| Variable | Default | Description |
|----------|---------|-------------|
| `INGEST_API_KEY` | `demo-ingest-key` | Ingestion API header |
| `RBAC_ENABLED` | `false` | Role-based API access (off for POC demo) |
| `RISK_SCHEDULER_ENABLED` | `true` | Daily risk batch |

---

## 5. Implementation Guide Alignment (estimate)

| Area | Status |
|------|--------|
| Data ingestion layer | ✅ API + idempotent upsert |
| Profile aggregation | ✅ With trends & competency gaps |
| Learning history drill-down | ✅ Attendance, assessments, milestones tabs |
| Organization admin (employees, departments) | ✅ CRUD APIs + UI |
| Rules engine (15 JSON rules) | ✅ With actions, dry-run, versioning, **edit** |
| Intervention workflow | ✅ Assign → in progress → outcome → effectiveness |
| Compliance reporting | ✅ CSV, HTML, PDF (API) |
| Employer dashboard | ✅ React consolidated portal |
| Table search and pagination | ✅ All data grids |
| RBAC | ✅ Optional (`RBAC_ENABLED=true`); off by default in POC |
| Audit trail | ✅ |
| Batch scheduler | ✅ |
| React frontend (guide §5.1) | ✅ |
| Multi-role separate UIs (Trainer, Compliance, Employee) | ⏳ Consolidated into employer portal for POC |
| Email delivery (SMTP/Teams) | ⏳ In-app notifications implemented; email = future |
| Spring Boot 3 / Java 17 | ⏳ Documented upgrade path |

**Overall POC vs full 20-week guide:** ~**90%+** of MVP capabilities; **100%** of problem-statement must-haves.

---

## 6. Known Issues (remaining)

| # | Item | Notes |
|---|------|-------|
| 1 | Multi-role UI separation | Consolidated employer portal; enable `RBAC_ENABLED=true` for API-level role testing |
| 2 | Email notifications | Not implemented |
| 3 | Java 11 / Boot 2.7 | HLD targets 17/3 — upgrade path in architecture doc |

---

## 7. Demo Script (3 minutes)

1. **Login** — open `#/login`, click **Sign in as Employer**.  
2. **Dashboard** — confirm KPIs (10 employees, ~9 at-risk, 15 rules, 2 errors).  
3. **Learning Records** — select **Marcus Hale** (`EMP-CRIT-ATT-01`); review Attendance tab (50% mandatory attendance).  
4. **Profiles** — search `Marcus`; confirm at-risk classification.  
5. **Risk Rules** — search `R-ATT`; edit a rule or dry-run; note version behavior on active rules.  
6. **Employees & Depts** — view 3 departments; add or edit an employee.  
7. **Interventions** — review 6 seeded interventions; assign or update status.  
8. **Run Risk Evaluation** — from dashboard; confirm at-risk queue refreshes.  
9. **Error Queue / Audit** — resolve sample error; review audit entries.

---

*End of document*
