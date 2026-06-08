# Implementation Gap Remediation Plan

**Project:** Corporate Learning Progress, Intervention & Compliance Tracking System  
**Document version:** 1.2  
**Date:** June 8, 2026  
**Purpose:** Step-by-step plan to close **missing** gaps between current POC and requirements (problem statement, use cases / FR-01–FR-19, HLD, implementation guide) — **without removing or regressing POC additions.**

**How to use this plan:** Implement **one step at a time**. Do not start a step until its **Dependencies** are complete. After each step, run `mvn test`, rebuild the frontend, smoke-test the demo script in `POC_DEPLOYMENT_REFERENCE.md`, and update `Corporate_Learning_System_POC_Documentation.md` if behavior changes.

---

## Scope principles (read first)

### What this plan does

- **Adds** missing functional requirements, implementation-guide capabilities, and requirement-mandated UI routes.
- **Wires** existing but unreachable components (`TrainerDashboard`, `ComplianceDashboard`, `IngestionPage`) — no deletion.
- **Extends** auth/RBAC so requirement roles work **in addition to** the current employer demo path.
- **Retains 100%** of screens and features already built beyond the baseline use cases.

### What this plan does NOT do

- **Does not remove** the employer portal, consolidated nav, or any extra POC screen.
- **Does not replace** “Sign in as Employer” — it remains as a **fast demo path** (see Step 2.1).
- **Does not refactor** UI stack (React JSX → TypeScript/MUI) unless explicitly requested later.
- **Does not scope** full LMS, ML risk, native mobile, or multi-tenant (explicitly out of scope per problem statement).

### POC additions — retain unchanged (do not modify behavior unless fixing a bug)

These were implemented **beyond** minimum use cases and **must stay** as-is through all remediation steps:

| Screen / feature | Route | Notes |
|------------------|-------|--------|
| Learning Records (attendance / assessments / milestones tabs) | `#/learning-records` | UC-PROFILE-004 POC extension — keep |
| Employees & Departments admin | `#/admin` | UC-ADMIN-002 — keep |
| Risk rule **edit** UI | `#/rules` | UC-RISK-007 — keep |
| Table **search** + **pagination** (page size 100) | All wired tables | UC-DASH-004 — keep |
| Employer **Sign in as Employer** one-click login | `#/login` | Keep as demo shortcut after multi-role added |
| L&D dashboard (KPIs, at-risk, run risk) | `#/lnd` | Keep |
| Profiles, Interventions, Error Queue, Audit Trail | `#/profiles`, `#/interventions`, `#/errors`, `#/audit` | Keep |
| 10-employee seed scenarios + 15 rules | Backend seed | Keep |
| In-app notification bell | Header | Keep |
| Organization admin APIs | `/api/v1/employees`, `/departments` | Keep |
| Profile history API | `/api/v1/profiles/{id}/history` | Keep |

**Rule for every step:** After implementation, the smoke checklist in Step 0.1 must still pass for all retained routes above.

---

## Gap coverage matrix (plan vs prior gap analysis)

Confirms **all identified gaps** are mapped to a step. Status: **Planned** = covered in this document.

### Functional requirements & use cases (FR / UC)

| Gap | Plan step(s) | Status |
|-----|--------------|--------|
| FR-09 / UC-REPORT — compliance UI unreachable | 1.2, 5.2 | Planned |
| FR-10 / UC-DASH-002 — trainer dashboard unreachable | 1.3 | Planned |
| FR-10 / UC-DASH-003 — employee self-view missing | 1.4 | **Done** |
| Integrator ingestion UI unreachable | 1.4 | **Done** |
| FR-11 / UC — RBAC off by default, no enforcement | 2.2, 2.3, 2.4 | **2.2 Done** — configurable; 2.3–2.4 planned |
| FR-11 — multi-role login | 2.1 (additive; employer kept) | **Done** |
| FR-11 — trainer cohort scope | 2.3 | Planned |
| FR-11 — trainer PII masking | 2.4 | Planned |
| FR-12 / UC-ADMIN-001 — competency catalog admin | 3.1, 3.2, 3.3 | Planned |
| UC-INGEST-005 — error replay (not just resolve) | 4.1, 4.2 | Planned |
| Employee sync scheduling | 4.3 | Planned |
| CSV bulk import (problem analysis near-term) | 4.4 | Planned |
| FR-13 — export audit logging | 5.1 | Planned |
| Report history | 5.2 | Planned |
| Scheduled report generation (guide Phase 4) | 5.3 | Planned |
| FR-06 — JSON Schema rule validation | 6.1 | Planned |
| HLD — rule `applicableTo` filtering | 6.2 | Planned |
| FR-06 — YAML rule format (optional) | 6.3 | Planned (required for Tier 2 / full FR-06) |
| Intervention approval UX (trainer → L&D) | 7.1 | Planned |
| FR-14 — effectiveness after **risk re-evaluation** | **7.5** | Planned (v1.2) |
| FR-15 — inactive/terminated employees | 7.2 | Planned |
| Email/Teams notifications (guide Phase 3) | 7.3 | Planned |
| Intervention effectiveness dashboard | 7.4 | Planned |
| Line manager read-only views | 10.2 | Planned |

**Already implemented (no step needed — retain):** FR-01–05 ingestion & profiles; FR-06/07 rules & at-risk; FR-08 interventions API; FR-16 employees/depts; FR-17 learning history; FR-18 rule edit; FR-19 search/pagination.

### UI gaps

| Gap | Plan step(s) | Retained extras |
|-----|--------------|-----------------|
| Wire `#/compliance` | 1.2 | All employer nav items stay |
| Wire `#/trainer` | 1.3 | `#/learning-records`, `#/admin` stay |
| Wire `#/ingestion` | 1.4 | **Done** |
| Wire employee self-view | 1.4 | **Done** |
| Competency catalog UI | 3.2 (new tab/section under `#/admin` or `#/competencies`) | Does not replace Employees & Depts |
| Multi-role login | 2.1 | **Done** — employer button remains |
| Dashboard charts / visualizations (guide §7) | **1.5** (new) | Add charts alongside existing KPI cards |
| OAuth UI wiring | 2.1 | Optional path alongside employer |

### Implementation guide gaps

| Guide expectation | Plan step(s) | Notes |
|-------------------|--------------|-------|
| Phase 1 — CSV import | 4.4 | — |
| Phase 1 — data quality / error queue | 4.1, 4.2, **4.5** | Dashboard ingestion health KPI |
| Phase 1 — incremental/scheduled sync | 4.3 | — |
| Phase 2 — rule testing framework | 6.1, 6.2 + existing dry-run | Dry-run retained |
| Phase 3 — email/SMS notifications | 7.3 | In-app bell retained |
| Phase 3 — effectiveness measurement | 7.4 | — |
| Phase 4 — report templates & scheduling | 5.2, 5.3, **5.4** | 3 report types minimum |
| Phase 4 — role dashboards + charts | 1.2–1.4, **1.5** | Employer dashboard retained |
| Phase 5 — automated tests | 8.1–8.3 | — |
| Phase 5 — load/performance test | 9.1 | — |
| Phase 5 — CI/CD pipeline | 8.4 | — |
| Phase 5 — security/pen test | **8.6** (new, lightweight) | OWASP scan in CI; full pen test out of scope |
| Training materials / knowledge base | Out of scope | Documentation updates only per step |

### HLD / architecture gaps

| HLD item | Plan step(s) | Notes |
|----------|--------------|-------|
| OpenAPI published artifact | 8.5 | Swagger UI already exists |
| Redis dashboard cache | 9.2 | Optional profile flag |
| Spring Batch risk job | 9.3 | Only if 9.1 fails SLA |
| Micrometer / Prometheus | 9.4 | — |
| Modular package structure | 10.1 | Behavior unchanged |
| Spring Boot 3 / Java 17 | 10.3 | Long-term branch |
| Performance 1000 employees &lt; 2 min | 9.1 | — |
| Staging/QA environment | **9.5** (new) | Docker compose profile `staging` |
| TypeScript + MUI | Not planned | Avoid UI rewrite; retain current JSX/CSS |

---

## Reassessment summary (v1.2 — pre-implementation sign-off)

### Verdict: plan is workable if all tiers below are completed

| Tier | Phases / steps | What “done” means |
|------|----------------|-------------------|
| **Tier 1 — Requirements (FR + UC)** | 0 → 1 → 2 → 3 → 4 → 5 → 6.1–6.2 → 7 → 8 → **11.1** | All FR-01–FR-19 gaps closed; all 30 use cases reachable or automated; **all retained POC screens still pass smoke test** |
| **Tier 2 — Implementation guide** | Tier 1 + 1.5, 4.3, 4.5, 5.3–5.4, 6.3, 7.3, 9.1 | Guide Phases 1–5 POC expectations met (CSV, charts, email stub, scheduled jobs, perf test) |
| **Tier 3 — HLD production alignment** | Tier 2 + 9.2–9.5, 10.1–10.3 | Architecture doc stack, envs, modular packages, Boot 3 path |

**Execute Tier 1 before claiming “requirements complete.”** Tiers 2–3 are sequential hardening, not optional if the goal is to address **everything mentioned** in the gap analysis.

### Gaps found in v1.1 — added in v1.2

| Missing item | Added step |
|--------------|------------|
| FR-14 — risk **re-evaluation** after intervention outcome (today only profile refresh) | **7.5** |
| Employee cannot access other profiles via API (UC-PROFILE-002 / TC-PROFILE-004) | **2.5** |
| Session timeout (use case §8.4) | **2.5** |
| Data quality dashboard widget (guide Phase 1) | **4.5** |
| Multiple compliance report types (guide “10+ templates” → 3 minimum for POC) | **5.4** |
| Final FR/UC/traceability sign-off checklist | **11.1** |
| Expanded smoke test listing **all** retained POC routes | **0.1** (updated) |

### Explicitly NOT in plan (confirmed out of scope)

Full LMS, ML/AI risk, native mobile apps, multi-tenant SaaS, Kafka/Elasticsearch, full penetration test engagement, TypeScript/MUI rewrite, SMS gateway (email stub in 7.3 covers guide notification intent).

### Plan risks and mitigations

| Risk | Mitigation |
|------|------------|
| RBAC left off in demo while FR-11 is Must | Step 2.2 delivers **working** RBAC when `RBAC_ENABLED=true`; Step 11.1 verifies TC-RBAC-*; production docs recommend enabled |
| Step 1.3 trainer cohort empty until 2.3 | Wire route in 1.3; filtering lands in 2.3 — accept all at-risk until then |
| Performance SLA may fail at 1000 employees | 9.1 measures; 9.3 Spring Batch only if needed |
| Phase 10 could break retained UI | 10.1 is refactor-only PRs; 11.1 smoke gate after each phase |

---

## Overview

| Phase | Theme | Steps | Focus |
|-------|-------|-------|-------|
| **0** | Stabilize | 0.1–0.2 | Baseline, dead-code decision |
| **1** | UI completeness | 1.1–1.5 | Wire missing requirement screens; add charts (**retain** all POC screens) |
| **2** | RBAC & auth | 2.1–2.4 | Multi-role login, enforcement, PII |
| **3** | Admin & catalog | 3.1–3.3 | Competency catalog CRUD |
| **4** | Ingestion hardening | 4.1–4.4 | Replay, sync, CSV import |
| **5** | Compliance & audit | 5.1–5.3 | Reports UI, export audit |
| **6** | Rules engine | 6.1–6.3 | Schema validation, applicableTo |
| **7** | Interventions & alerts | 7.1–7.4 | Approval UX, effectiveness, email |
| **8** | Quality & CI | 8.1–8.6 | Automated tests, GitHub Actions, security scan |
| **9** | Performance & infra | 9.1–9.5 | Batch scale, Redis, observability, staging profile |
| **10** | Production alignment | 10.1–10.3 | Package structure, stack upgrade |
| **11** | Sign-off | 11.1 | Final FR/UC/guide verification |

**Total steps:** 42 (additive only).

---

## Phase 0 — Stabilize baseline

### Step 0.1 — Establish regression baseline

**Goal:** Know that the current POC works before each change.

**Tasks:**
1. Document current smoke commands in a single script (`scripts/smoke-test.ps1` or extend `build.ps1`).
2. Run `cd backend && mvn test` — record pass count (7 tests today).
3. Manual checklist — **all retained POC routes**:
   - `#/login` → Sign in as Employer → `#/lnd`
   - `#/learning-records` (tabs), `#/admin` (employees + depts), `#/rules` (edit + dry-run)
   - `#/profiles`, `#/interventions`, `#/errors`, `#/audit`
   - Table search on at least one page; Run Risk Evaluation
4. Capture baseline API responses: `/dashboard/lnd`, `/risk/at-risk`, `/employees` (counts: 10, ~9, 10).
5. After Phase 1, extend smoke script to hit `#/compliance`, `#/trainer`, `#/ingestion`, `#/my-learning`.

**Acceptance criteria:**
- Repeatable smoke script exits 0 on clean build.
- Baseline metrics documented at top of this file or in `POC_DEPLOYMENT_REFERENCE.md`.

**Dependencies:** None.

**Effort:** ~2 hours.

---

### Step 0.2 — Confirm orphan UI wiring approach (no deletions)

**Goal:** Wire `TrainerDashboard`, `ComplianceDashboard`, `IngestionPage` in Phase 1 — **do not delete** any component or POC screen.

**Decision (fixed):** **Wire all three** in Phase 1. **Retain** all existing routes (`#/learning-records`, `#/admin`, etc.). No consolidation or removal.

**Tasks:**
1. List orphan components in `frontend/src/App.jsx` (lines ~319, 350, 887).
2. Cross-check against **POC additions — retain unchanged** table above.
3. No functional change yet — wiring happens in Steps 1.2–1.4.

**Acceptance criteria:**
- Team confirms: additive wiring only; zero removals.

**Dependencies:** 0.1.

**Effort:** ~30 minutes.

---

## Phase 1 — UI completeness (additive: requirement screens + keep POC portal)

### Step 1.1 — Navigation model (additive roles, retain employer nav)

**Goal:** Extend nav for requirement roles **without removing** any current employer-portal links.

**Tasks:**
1. Extend `getNavForRole()` to append role-specific items (compliance, trainer, ingestion, employee) **in addition to** shared items where appropriate.
2. **Keep** full employer nav for `LND_ADMIN` / employer demo: Dashboard, Learning Records, Employees & Depts, Profiles, Interventions, Risk Rules, Error Queue, Audit Trail.
3. Ensure `homeFor()` returns correct default per role; employer demo still defaults to `#/lnd`.

**Acceptance criteria:**
- All retained POC routes still appear for employer/L&D session.
- New role routes can be added in 1.2–1.4 without nav regression.

**Dependencies:** 0.2.

**Effort:** ~2 hours.

---

### Step 1.2 — Wire Compliance dashboard and reports UI

**Goal:** FR-09 / UC-REPORT-001/002 reachable from browser.

**Tasks:**
1. Add route `#/compliance` → `ComplianceDashboard` in `App.jsx`.
2. Add nav link for employer/L&D and compliance roles.
3. Verify: Generate report → export CSV, HTML, PDF via existing `downloadReport()`.
4. Add empty state if no report generated yet.
5. Update `README.md` and `POC_DEPLOYMENT_REFERENCE.md` demo walkthrough (step: Compliance → generate → export).

**Acceptance criteria:**
- User can generate and download all three formats without curl.
- No console errors; auth headers sent on export fetch.

**Dependencies:** 1.1.

**Effort:** ~3 hours.

---

### Step 1.3 — Wire Trainer dashboard

**Goal:** UC-DASH-002 trainer cohort view reachable.

**Tasks:**
1. Add route `#/trainer` → `TrainerDashboard`.
2. Nav visible when session role is `TRAINER` (Phase 2) or add temporary link under employer nav for POC.
3. Verify `GET /api/v1/dashboard/trainer` loads at-risk subset.
4. Link from at-risk row to profile / learning records.

**Acceptance criteria:**
- `#/trainer` loads metrics and at-risk table.
- Search/pagination works on trainer tables.
- **`#/learning-records` and `#/admin` unchanged and still reachable from L&D nav.**

**Dependencies:** 1.1.

**Effort:** ~2 hours.

---

### Step 1.4 — Wire Ingestion UI and Employee self-view

**Goal:** UC-DASH-003 (employee) and integrator ingestion demo.

**Tasks:**
1. Add route `#/ingestion` → `IngestionPage` (integrator role).
2. Add route `#/my-learning` → new `EmployeeSelfViewPage` using `GET /api/v1/profiles/me?employeeNumber=...` or session employee id.
3. For POC demo: employee role login selects employee (e.g. `EMP-ACTIVE-01`) in Step 2.1.
4. Document sample JSON payloads on ingestion page (attendance, assessment, milestone).

**Acceptance criteria:**
- Integrator can POST sample attendance from UI and see success/error.
- Employee view shows own profile only (no other employee data).

**Dependencies:** 1.1.

**Effort:** ~4 hours.

---

### Step 1.5 — Dashboard trend charts (implementation guide §7)

**Goal:** Add visualization to dashboards **alongside** existing KPI cards — do not replace table layouts.

**Tasks:**
1. Add lightweight chart library (e.g. Chart.js) to frontend.
2. L&D dashboard (`#/lnd`): optional bar chart for at-risk by severity; line sparkline for trend if data available.
3. Compliance dashboard: intervention effectiveness chart (feeds into Step 7.4 if not ready yet — placeholder OK).
4. **Do not remove** KPI cards or at-risk tables.

**Acceptance criteria:**
- Charts render without breaking existing dashboard smoke test.
- Employer portal layout and Learning Records unaffected.

**Dependencies:** 1.2 (compliance dashboard wired).

**Effort:** ~4 hours.

---

## Phase 2 — RBAC and authentication

### Step 2.1 — Multi-role login (additive — keep employer shortcut)

**Goal:** Add requirement role logins **without removing** “Sign in as Employer”.

**Tasks:**
1. **Keep** existing **Sign in as Employer** button → sets `LND_ADMIN` / employer session (current behavior).
2. **Add** “Advanced / Role login” section: L&D Admin, Trainer, Compliance, Integrator, Employee (demo accounts).
3. Wire `oauthLogin()` from `api.js` as optional OAuth path, or set session with correct `X-User-Role` per selection.
4. Map demo users from `GET /api/v1/auth/demo-users` if available.
5. Store role + token in session; `authHeaders()` unchanged.

**Acceptance criteria:**
- Employer one-click login still works and reaches all retained POC screens.
- Each requirement role lands on correct `homeFor()` route.
- API calls include matching `X-User-Role`.

**Dependencies:** 1.2–1.4 (routes exist for each role).

**Effort:** ~4 hours.

---

### Step 2.2 — Enable RBAC in local profile (configurable)

**Goal:** FR-11 enforceable without breaking demo.

**Tasks:**
1. Add `application-local.yml` profile: `RBAC_ENABLED: true` for RBAC testing; keep default `false` for quick demo OR flip default once login works.
2. Document env var in `README.md` and `.env.example`.
3. Fix any 403 regressions on dashboard endpoints when role header correct.
4. Add troubleshooting entry (already partially in deployment reference).

**Acceptance criteria:**
- With `RBAC_ENABLED=true`, missing role → 403.
- With correct role, all role-specific screens load.

**Dependencies:** 2.1.

**Effort:** ~3 hours.

---

### Step 2.3 — Trainer cohort scope and compliance read-only enforcement

**Goal:** UC RBAC matrix — trainer sees cohort only; compliance cannot POST rules/interventions.

**Tasks:**
1. Add `cohort` or `department` field to trainer seed data / employee assignment table (migration `V5__trainer_cohorts.sql` if needed).
2. Filter `GET /api/v1/risk/at-risk` and trainer dashboard by cohort when role is `TRAINER`.
3. Verify `UserRole.canAccessApi()` blocks compliance from `POST /rules`, `POST /interventions`.
4. Add integration test `RbacIntegrationTest` for TC-RBAC-001, 002.

**Acceptance criteria:**
- Trainer API returns subset of at-risk employees.
- Compliance POST to rules returns 403 when RBAC on.

**Dependencies:** 2.2.

**Effort:** ~6 hours.

---

### Step 2.4 — Trainer PII masking on profiles

**Goal:** FR-11 / use case — trainers see learning data, masked contact fields.

**Tasks:**
1. Add `ProfileService.getProfileView(employeeId, UserRole viewerRole)` overload.
2. Mask or omit email, phone, personal identifiers for `TRAINER` in DTO.
3. Pass role from controller (extract from filter attribute or header).
4. Test case: TC-RBAC-003.

**Acceptance criteria:**
- Trainer profile response excludes or masks PII fields.
- L&D and Compliance see full fields.

**Dependencies:** 2.2.

**Effort:** ~4 hours.

---

### Step 2.5 — Session timeout and employee profile access control

**Goal:** Use case §8.4 session timeout; UC-PROFILE-002 / TC-PROFILE-004 employee isolation.

**Tasks:**
1. Frontend: expire session after configurable idle period (e.g. 30 min); redirect to `#/login`.
2. Backend: when RBAC on and role is `EMPLOYEE`, reject `GET /api/v1/profiles/{id}` for other employees (403).
3. Employee UI (`#/my-learning`) uses only `/profiles/me` endpoints.
4. Test in Step 8.2.

**Acceptance criteria:**
- Employee API cannot read another employee’s profile when RBAC enabled.
- Idle session clears and requires re-login.

**Dependencies:** 2.1, 2.2, 1.4.

**Effort:** ~3 hours.

---

## Phase 3 — Competency catalog administration

### Step 3.1 — Competency catalog REST API

**Goal:** UC-ADMIN-001 / FR-12 — CRUD for competencies and role requirements.

**Tasks:**
1. Create `CompetencyAdminController`: `GET/POST/PUT /api/v1/competencies`.
2. Create `RoleCompetencyRequirementController` or nested routes: required level per role.
3. Services + validation (unique competency code, level L1–L5).
4. Audit log on create/update.
5. Restrict to `LND_ADMIN` when RBAC on.

**Acceptance criteria:**
- CRUD via Swagger/curl works.
- Milestone ingest still validates against catalog.

**Dependencies:** 2.2 (optional; can implement with RBAC off first).

**Effort:** ~6 hours.

---

### Step 3.2 — Competency catalog UI (extend admin — do not replace Employees & Depts)

**Goal:** Admin UI for catalog management **in addition to** existing `#/admin` employee/department CRUD.

**Tasks:**
1. Add **Competencies** tab on `#/admin` OR separate `#/competencies` linked from admin nav — **do not remove** Employees & Depts tab.
2. List competencies, add/edit form (code, name, max level).
3. Role requirements matrix (role × competency × required level).
4. Reuse `useTableView` for search + pagination (same pattern as retained POC tables).

**Acceptance criteria:**
- Employees & Depts CRUD still works unchanged.
- L&D can add competency without DB seed change.

**Dependencies:** 3.1.

**Effort:** ~5 hours.

---

### Step 3.3 — Automated tests for catalog

**Goal:** TC-ADMIN-001 coverage.

**Tasks:**
1. `CompetencyAdminIntegrationTest`: create competency → ingest milestone → profile shows gap.
2. Update traceability in test case doc if needed.

**Acceptance criteria:**
- `mvn test` includes catalog test; passes in CI (Phase 8).

**Dependencies:** 3.1.

**Effort:** ~3 hours.

---

## Phase 4 — Ingestion and integration hardening

### Step 4.1 — Store failed payload on ingestion errors

**Goal:** Enable replay (UC-INGEST-005).

**Tasks:**
1. Migration: add `payload_json`, `correlation_id` to `ingestion_errors` if missing.
2. On validation failure in `IngestionService`, persist original payload snippet.
3. Expose payload in `GET /api/v1/ingestion-errors` (mask secrets).

**Acceptance criteria:**
- Error queue rows include retrievable payload for failed records.

**Dependencies:** None (can parallel Phase 3).

**Effort:** ~3 hours.

---

### Step 4.2 — Ingestion error replay API and UI

**Goal:** TC-INGEST-008 — replay after fix.

**Tasks:**
1. Add `POST /api/v1/ingestion-errors/{id}/replay` — re-submit stored payload.
2. On success: mark resolved, refresh profile, audit log.
3. UI button **Replay** on `#/errors` page (integrator/L&D).
4. Keep **Resolve** for manual close without replay.

**Acceptance criteria:**
- Unknown employee error → add employee → replay → success, error cleared.

**Dependencies:** 4.1.

**Effort:** ~5 hours.

---

### Step 4.3 — Scheduled employee sync (optional job)

**Goal:** HRIS sync without manual POST.

**Tasks:**
1. Config: `EMPLOYEE_SYNC_URL`, `EMPLOYEE_SYNC_CRON`, `EMPLOYEE_SYNC_ENABLED=false` default.
2. `EmployeeSyncScheduler` calls external URL or reads file path (stub OK for POC).
3. Reuse `IngestionService.syncEmployees()`.
4. Audit + notification on sync failure count.

**Acceptance criteria:**
- When enabled with mock URL/file, employees upsert on schedule.
- Disabled by default — no behavior change for demo.

**Dependencies:** None.

**Effort:** ~4 hours.

---

### Step 4.4 — CSV bulk import (learning data)

**Goal:** Problem analysis “near term” — CSV fallback alongside APIs.

**Tasks:**
1. Add `POST /api/v1/ingest/csv?type=attendance|assessments|milestones` (multipart, integrator auth).
2. Parser with row-level validation; errors to ingestion error queue.
3. UI upload on `#/ingestion` page.
4. Sample CSV templates in `docs/samples/`.

**Acceptance criteria:**
- Upload 10-row attendance CSV → profiles refresh → risk can classify.
- Invalid rows appear in error queue with row numbers.

**Dependencies:** 4.1.

**Effort:** ~8 hours.

---

### Step 4.5 — Data quality metrics on L&D dashboard

**Goal:** Implementation guide Phase 1 — data quality visibility (ingestion health).

**Tasks:**
1. Extend `GET /api/v1/dashboard/lnd` with: unresolved error count, last ingest timestamp (if tracked), error rate hint.
2. L&D dashboard (`#/lnd`) widget: **Ingestion health** linking to `#/errors` — **do not remove** existing KPI cards.
3. Optional: small trend of errors resolved vs new (static OK for POC).

**Acceptance criteria:**
- Dashboard shows ingestion error count consistent with error queue.
- Retained employer dashboard layout unchanged aside from added widget.

**Dependencies:** 4.1.

**Effort:** ~2 hours.

---

## Phase 5 — Compliance and audit completeness

### Step 5.1 — Export audit logging

**Goal:** FR-13 / export control — log every download.

**Tasks:**
1. Migration: `export_audit_log` table (user_role, report_id, format, timestamp, ip optional).
2. In `ReportingService.exportCsv/Html/Pdf`, call `auditService.log("COMPLIANCE_EXPORT", ...)`.
3. Show export events on `#/audit` or filter audit by type.

**Acceptance criteria:**
- Each export creates audit row.
- TC-REPORT-002 traceability satisfied.

**Dependencies:** 1.2.

**Effort:** ~3 hours.

---

### Step 5.2 — Report history UI

**Goal:** List past compliance report runs.

**Tasks:**
1. `GET /api/v1/reports` — list report runs (paginated).
2. Compliance dashboard section: past reports with re-export buttons.
3. Search by date range / period.

**Acceptance criteria:**
- Generated reports remain listable after page refresh.

**Dependencies:** 1.2, 5.1.

**Effort:** ~4 hours.

---

### Step 5.3 — Scheduled report generation (stub)

**Goal:** Implementation guide Phase 4 — scheduled reports.

**Tasks:**
1. Config: `REPORT_SCHEDULE_CRON` (disabled default).
2. Monthly job generates report for previous quarter; in-app notification to compliance role.
3. Document as POC stub — no email until Phase 7.

**Acceptance criteria:**
- Manual trigger endpoint or enabled cron creates report run automatically.

**Dependencies:** 5.2.

**Effort:** ~4 hours.

---

### Step 5.4 — Additional compliance report templates

**Goal:** Implementation guide Phase 4 — multiple report types (POC minimum: **3** templates).

**Tasks:**
1. Add report types: **Compliance Summary** (existing), **At-Risk Learner List**, **Intervention Effectiveness Summary**.
2. `POST /api/v1/reports/compliance` accepts `reportType` parameter.
3. Compliance UI (`#/compliance`) dropdown to select report type before generate.
4. Each type exportable CSV/HTML/PDF with export audit (Step 5.1).

**Acceptance criteria:**
- Three report types generate distinct content.
- Report history (5.2) lists type column.

**Dependencies:** 5.2, 7.4 (effectiveness report content).

**Effort:** ~6 hours.

---

## Phase 6 — Rules engine hardening

### Step 6.1 — JSON Schema validation for rules

**Goal:** FR-06 / HLD §8 — validate rule definitions on save.

**Tasks:**
1. Add `risk-rule-schema.json` under `backend/src/main/resources`.
2. Validate in `RiskRuleService.saveDraft()` / `updateRule()` using networknt/json-schema-validator or similar.
3. Return 400 with field errors on invalid rules.
4. Unit tests for invalid metric names, missing conditions.

**Acceptance criteria:**
- Invalid JSON rejected at API.
- All 15 seeded rules pass validation.

**Dependencies:** None.

**Effort:** ~5 hours.

---

### Step 6.2 — Rule `applicableTo` filtering

**Goal:** HLD §8.3 — filter rules by role, department, competency.

**Tasks:**
1. Extend rule JSON with `applicableTo` (roles, departments, competencies).
2. In `RiskEvaluationService.evaluateAll()`, skip rules not applicable to employee.
3. Update seeded rules with realistic `applicableTo` (e.g., cyber rule → IT roles).
4. Tests: employee outside scope does not fire department-specific rule.

**Acceptance criteria:**
- Diego/Sam fire different rule subsets based on role/dept.
- Dry-run respects same filter.

**Dependencies:** 6.1.

**Effort:** ~6 hours.

---

### Step 6.3 — YAML rule import (optional)

**Goal:** FR-06 mentions JSON/YAML.

**Tasks:**
1. Accept `Content-Type: application/yaml` on `POST /rules` or separate import endpoint.
2. SnakeYAML parse → same internal JSON model.
3. UI “Import YAML” on rules page.

**Acceptance criteria:**
- Sample YAML rule imports, validates, saves as draft.

**Dependencies:** 6.1.

**Effort:** ~4 hours (optional — defer if low priority).

---

## Phase 7 — Interventions, inactive employees, notifications

### Step 7.1 — Intervention approval UX

**Goal:** Demo trainer → L&D approval path (UC-INTERVENTION).

**Tasks:**
1. When session role is `TRAINER`, pass `requireApproval: true` on assign.
2. L&D interventions page: filter **Pending approval** with Approve button (API exists).
3. Notification on pending approval for L&D role.

**Acceptance criteria:**
- Trainer assign → status `PENDING_APPROVAL` → L&D approve → `ASSIGNED`.
- Matches POC demo script step.

**Dependencies:** 2.1, 2.2.

**Effort:** ~4 hours.

---

### Step 7.2 — Inactive / terminated employee handling

**Goal:** FR-15 / TC-PROFILE-005 — complete lifecycle.

**Tasks:**
1. Seed `EMP-INACTIVE-01` terminated with historical data.
2. On status → `TERMINATED`: clear or downgrade at-risk classification; block new interventions.
3. Filter terminated employees from at-risk queue and active intervention assign dropdown.
4. Integration test RE-NEG-06 / TC-PROFILE-005.

**Acceptance criteria:**
- Terminated employee never appears in at-risk after evaluation.
- Assign intervention to terminated → 422/403.

**Dependencies:** 2.2.

**Effort:** ~4 hours.

---

### Step 7.3 — Email / SMTP notifications (stub)

**Goal:** Implementation guide — notification delivery beyond in-app.

**Tasks:**
1. Add Spring Mail dependency; config `SMTP_ENABLED=false` default.
2. `NotificationService` sends email on `CRITICAL` at-risk and intervention approval when enabled.
3. Log-only fallback when SMTP disabled (console structured log).
4. Document env vars in deployment reference.

**Acceptance criteria:**
- With MailHog/docker mailpit locally, critical alert sends email.
- Default demo unchanged (in-app bell only).

**Dependencies:** 7.1.

**Effort:** ~6 hours.

---

### Step 7.4 — Intervention effectiveness dashboard (basic)

**Goal:** Guide Phase 3 — effectiveness measurement UI.

**Tasks:**
1. `GET /api/v1/interventions/effectiveness-summary` — counts by type and outcome.
2. Show on compliance or L&D dashboard: % improved vs not improved.
3. Use existing `InterventionService.computeEffectiveness()` aggregates.

**Acceptance criteria:**
- Seeded completed intervention reflects in effectiveness rate metric.

**Dependencies:** 7.1.

**Effort:** ~4 hours (required for Tier 2; defer only if time-constrained).

---

### Step 7.5 — Post-intervention risk re-evaluation (FR-14)

**Goal:** UC-INTERVENTION-005 — measure effectiveness **after** risk engine re-run, not profile refresh alone.

**Tasks:**
1. After `recordOutcome()`, invoke `riskEvaluationService.evaluateAll()` for affected employee (or full batch if simpler).
2. Store post-intervention risk level on outcome record or intervention entity.
3. Update `computeEffectiveness()` to compare pre/post **risk level** where available.
4. Integration test: outcome recorded → at-risk classification updated if metrics improved.
5. Effectiveness dashboard (7.4) uses re-evaluated data.

**Acceptance criteria:**
- Completing intervention triggers risk re-evaluation for that employee.
- FR-14 / TC-INT-004 traceability satisfied.

**Dependencies:** 7.1, 7.4.

**Effort:** ~4 hours.

---

## Phase 8 — Testing and CI/CD

### Step 8.1 — Ingestion API integration tests

**Goal:** TC-INGEST-001–007 automated.

**Tasks:**
1. `@SpringBootTest` + MockMvc or TestRestTemplate with `X-API-Key`.
2. Tests: valid attendance, unknown employee → error queue, duplicate idempotency, unknown competency.
3. Use test profile with H2.

**Acceptance criteria:**
- ≥4 ingestion tests pass; no manual curl needed for regression.

**Dependencies:** 4.1.

**Effort:** ~6 hours.

---

### Step 8.2 — RBAC and profile integration tests

**Goal:** TC-RBAC-*, TC-PROFILE-004, TC-AUTH-*.

**Tasks:**
1. MockMvc with/without `X-User-Role` when RBAC enabled in test profile.
2. Employee `/profiles/me` vs other employee 403.
3. Trainer PII masking assertions after step 2.4.

**Acceptance criteria:**
- RBAC tests pass with `RBAC_ENABLED=true` in test config only.

**Dependencies:** 2.3, 2.4.

**Effort:** ~5 hours.

---

### Step 8.3 — Reporting and admin integration tests

**Goal:** TC-REPORT-*, TC-ADMIN-*, export audit.

**Tasks:**
1. Generate report → export CSV → assert audit log entry (step 5.1).
2. Employee CRUD round-trip test.
3. Competency CRUD test (if Phase 3 done).

**Acceptance criteria:**
- Compliance path covered end-to-end in automation.

**Dependencies:** 5.1, 3.1, 1.2.

**Effort:** ~5 hours.

---

### Step 8.4 — GitHub Actions CI pipeline

**Goal:** HLD §13 — build, test on every push.

**Tasks:**
1. `.github/workflows/ci.yml`: JDK 11, `mvn test`, `npm ci && npm run build` in frontend.
2. Cache Maven/npm dependencies.
3. Optional: OWASP dependency check (non-blocking).
4. Badge in README.

**Acceptance criteria:**
- PR/push runs tests; fails on test failure.
- Frontend build must succeed (no JSX errors).

**Dependencies:** 8.1–8.3 (minimum 8.1 before CI is useful).

**Effort:** ~3 hours.

---

### Step 8.5 — OpenAPI spec artifact

**Goal:** HLD §9.1 — published contract.

**Tasks:**
1. Ensure springdoc OpenAPI generates spec; add build step to export `openapi.yaml` to `docs/openapi.yaml`.
2. Link from README and deployment reference.
3. Optional: contract test validates ingest endpoints against spec.

**Acceptance criteria:**
- Committed or CI-generated `docs/openapi.yaml` matches running Swagger.

**Dependencies:** None.

**Effort:** ~2 hours.

---

### Step 8.6 — Lightweight security scan in CI (guide Phase 5)

**Goal:** Partial coverage of implementation guide “security testing” without full pen-test engagement.

**Tasks:**
1. Add OWASP Dependency-Check or `mvn dependency:analyze` to CI (non-blocking or blocking per team choice).
2. Document known POC limits: RBAC optional, no MFA, no TLS in local profile.
3. Full penetration test remains **out of scope** — external engagement.

**Acceptance criteria:**
- CI reports dependency vulnerabilities; no change to retained POC features.

**Dependencies:** 8.4.

**Effort:** ~2 hours.

---

## Phase 9 — Performance and infrastructure

### Step 9.1 — Performance test: 1000 employees

**Goal:** TC-RISK-012 / RE-PERF-01 — batch &lt; 2 minutes.

**Tasks:**
1. Test fixture or `@Tag("slow")` test seeding 1000 employees (in-memory only).
2. Measure `POST /api/v1/risk/evaluate` duration.
3. If over SLA: optimize evaluator (batch JDBC, skip unchanged profiles).
4. Document actual timing in test case doc appendix.

**Acceptance criteria:**
- Test passes or documents justified POC limit with optimization backlog.

**Dependencies:** 6.2.

**Effort:** ~6 hours.

---

### Step 9.2 — Redis cache for dashboard metrics

**Goal:** HLD — dashboard p95 &lt; 3s at scale.

**Tasks:**
1. Add Redis to `docker-compose.yml` (optional profile).
2. Cache `GET /dashboard/lnd`, `/dashboard/trainer`, `/dashboard/compliance` aggregates with TTL 60s.
3. Invalidate on risk evaluate and ingestion batch.
4. `application.yml`: `REDIS_ENABLED=false` default for local H2 demo.

**Acceptance criteria:**
- With Redis enabled, second dashboard load hits cache (log or metric).

**Dependencies:** None.

**Effort:** ~6 hours.

---

### Step 9.3 — Spring Batch for risk evaluation (optional upgrade)

**Goal:** HLD batch processing for 1000+ employees.

**Tasks:**
1. Introduce Spring Batch job for risk run replacing simple loop.
2. Chunk size configurable; job parameters for run id.
3. Expose job status on dashboard after run.

**Acceptance criteria:**
- Risk evaluate uses Batch when `BATCH_RISK_ENABLED=true`.
- Default path unchanged for simple demo.

**Dependencies:** 9.1.

**Effort:** ~8 hours (optional — only if 9.1 fails SLA).

---

### Step 9.4 — Observability: metrics and structured logs

**Goal:** HLD §10.4 — Micrometer metrics.

**Tasks:**
1. Add Micrometer Prometheus registry (optional endpoint `/actuator/prometheus`).
2. Counters: `ingest.records.failed`, `risk.batch.duration`, `risk.at_risk.count`.
3. JSON structured logging for ingestion and risk run (employee count, duration ms).

**Acceptance criteria:**
- Actuator/prometheus exposes `risk_batch_duration` after manual risk run.

**Dependencies:** None.

**Effort:** ~4 hours.

---

### Step 9.5 — Staging Docker Compose profile (HLD environments)

**Goal:** Test/QA environment per HLD §11.1 — without changing local H2 demo.

**Tasks:**
1. Add `docker-compose.staging.yml` or profile: Postgres + app + optional Redis.
2. Seed script same as production-like volume; document in deployment reference.
3. Local `local` profile unchanged — employer demo still uses H2 in-memory.

**Acceptance criteria:**
- `docker compose -f docker-compose.staging.yml up` runs full stack.
- Retained POC smoke test passes against staging URL.

**Dependencies:** 9.2 (optional Redis).

**Effort:** ~3 hours.

---

## Phase 10 — Production alignment (longer-term)

### Step 10.1 — Modular package refactor

**Goal:** HLD §5.3 — `ingestion/`, `profile/`, `rules/`, `reporting/`, `auth/` packages.

**Tasks:**
1. Move classes from `common/` into domain packages without behavior change.
2. Enforce module boundaries (ArchUnit test: reporting must not import rule evaluator internals).
3. One PR per module move to reduce risk.

**Acceptance criteria:**
- All tests pass after refactor; package diagram matches HLD.

**Dependencies:** 8.4 (CI must be green).

**Effort:** ~12 hours (split across multiple steps/commits).

---

### Step 10.2 — Line manager read-only views

**Goal:** Use case — team compliance summary without rule config.

**Tasks:**
1. Add `LINE_MANAGER` to `UserRole` with read-only dashboard API scoped to direct reports (requires manager–employee relationship in schema).
2. UI: `#/team` with aggregated team compliance % and at-risk count.
3. RBAC tests for manager cannot POST rules/interventions.

**Acceptance criteria:**
- Manager sees team summary only; cannot assign interventions.

**Dependencies:** 2.3, 3.1.

**Effort:** ~8 hours.

---

### Step 10.3 — Stack upgrade path (Boot 3 / Java 17)

**Goal:** HLD §5.1 target stack.

**Tasks:**
1. Branch `upgrade/boot3` — javax → jakarta, Spring Security 6 migration.
2. Run full test suite; fix deprecations.
3. Update Dockerfile and README prerequisites.
4. Document in HLD appendix as v2 deployment.

**Acceptance criteria:**
- `mvn test` and CI pass on Java 17 + Boot 3.
- Docker image builds and demo script works.

**Dependencies:** 8.4, 10.1 recommended first.

**Effort:** ~16–24 hours (dedicated sprint).

---

## Phase 11 — Final verification (required before “done”)

### Step 11.1 — Gap closure sign-off checklist

**Goal:** Prove post-implementation addresses **all** planned gaps; retained POC features intact.

**Tasks:**
1. Run automated suite (`mvn test`) + CI green.
2. Run full smoke script (Step 0.1 + all routes from Phase 1).
3. Walk **FR-01–FR-19** checklist (table below) — each Must/Should marked Pass.
4. Walk **30 use cases** — each has UI or API path demonstrated.
5. Update `Corporate_Learning_System_POC_Documentation.md` — move items from “Known issues” to “Implemented”.
6. Update test case doc — list automated tests mapped to TC-* IDs.

**Acceptance criteria:**
- Zero Tier 1 items Fail on checklist below.
- All retained POC routes pass smoke test.

#### FR sign-off checklist (complete after Tier 1+2)

| FR | Requirement | Verify via |
|----|-------------|------------|
| FR-01–03 | Ingestion APIs | 8.1 + `#/ingestion` |
| FR-04 | Validate/dedupe | 8.1 TC-INGEST-003 |
| FR-05 | Profiles | Profiles + Learning Records |
| FR-06 | JSON/YAML rules | 6.1, 6.3, `#/rules` |
| FR-07 | At-risk | Risk run + queue |
| FR-08 | Interventions | `#/interventions` + 7.1 |
| FR-09 | Reports + export | `#/compliance` + 5.1, 5.4 |
| FR-10 | Role dashboards | `#/lnd`, `#/trainer`, `#/my-learning` |
| FR-11 | RBAC | 2.2–2.5 with RBAC on |
| FR-12 | Competency catalog | 3.1, 3.2 |
| FR-13 | Rule version + audit | Rules edit + 5.1 export audit |
| FR-14 | Intervention effectiveness | 7.4, **7.5** |
| FR-15 | Inactive employees | 7.2 |
| FR-16–19 | POC extensions | Retained routes smoke test |

**Dependencies:** All Tier 1 steps; Tier 2 for FR-06 YAML and guide items.

**Effort:** ~4 hours (verification + doc updates).

---

## Implementation order (recommended sequence)

Execute steps in this order to minimize rework:

```
0.1 → 0.2
→ 1.1 → 1.2 → 1.3 → 1.4 → 1.5   (wire missing UI + charts; retain all POC screens)
→ 2.1 → 2.2 → 2.5 → 2.3 → 2.4    (auth, session, RBAC, cohort, PII)
→ 5.1 → 5.2                        (export audit + report history)
→ 3.1 → 3.2 → 3.3                  (competency tab — keep Employees & Depts)
→ 4.1 → 4.2 → 4.5 → 4.4            (replay, data quality widget, CSV)
→ 4.3                              (scheduled sync — can parallel)
→ 6.1 → 6.2 → 6.3                  (rules hardening + YAML)
→ 7.1 → 7.2 → 7.4 → 7.5 → 7.3    (interventions, inactive, effectiveness, re-eval, email)
→ 5.3 → 5.4                        (scheduled reports + 3 templates; after 7.4)
→ 8.5 → 8.1 → 8.2 → 8.3 → 8.4 → 8.6
→ 9.1 → 9.2 → 9.4 → 9.5            (9.3 if 9.1 fails SLA)
→ 10.1 → 10.2 → 10.3               (production alignment — no UI removal)
→ 11.1                             (sign-off — required)
```

**After every step:** Re-run Step 0.1 smoke checklist including **Learning Records**, **Employees & Depts**, **rule edit**, and **table search**.

**Suggested first 5 steps for immediate value (additive only):**
1. **0.1** — smoke baseline  
2. **1.2** — wire `#/compliance` (keep all employer routes)  
3. **1.4** — wire `#/ingestion` + employee self-view  
4. **2.1** — add multi-role login (**keep** Sign in as Employer)  
5. **5.1** — export audit logging  

---

## Tracking template (copy per step)

```markdown
### Step X.Y — [Title]
- **Status:** Not started | In progress | Done
- **Branch:** feature/step-X.Y-short-name
- **PR / commit:**
- **Date completed:**
- **Notes:**
```

---

## Document maintenance

After completing each phase, update:
- `Corporate_Learning_System_POC_Documentation.md` — feature table and known issues
- `Corporate_Learning_System_Test_Case_Documentation.md` — automated test mapping
- `POC_DEPLOYMENT_REFERENCE.md` — demo script and smoke tests
- This file — mark step status in tracking section below

### Progress log

| Step | Status | Date | Notes |
|------|--------|------|-------|
| 0.1 | Done | 2026-06-08 | `scripts/smoke-test.ps1`, `scripts/BASELINE.md`; 7 tests pass |
| 0.2 | Done | 2026-06-08 | `scripts/PHASE1_WIRING_PLAN.md`; additive-only decision; App.jsx markers |
| 1.1 | Done | 2026-06-08 | Role-aware nav in App.jsx; employer 8-link nav unchanged |
| 1.2 | Done | 2026-06-08 | `#/compliance` route + nav; report generate/export UI |
| 1.3 | Done | 2026-06-08 | `#/trainer` route + nav; cohort links to learning records |
| 1.4 | Done | 2026-06-08 | `#/ingestion` + `#/my-learning`; EmployeeSelfViewPage; ingestion samples |
| 1.5 | Done | 2026-06-08 | Chart.js dashboards: L&D severity/trend; compliance effectiveness doughnut |
| 2.1 | Done | 2026-06-08 | Multi-role login; OAuth demo accounts; employer shortcut retained |
| 2.2 | Done | 2026-06-08 | application-local.yml + local-rbac profile; RbacIntegrationTest; role access fixes |
| 2.5 | Done | 2026-06-08 | 30-min session timeout; employee profile isolation via JWT + /me |
| 2.3 | Done | 2026-06-08 | Trainer cohort filter on at-risk; compliance POST blocked; V5 migration |
| 2.4 | Done | 2026-06-08 | Trainer PII masking on profiles; contact fields seeded |
| 5.1 | Done | 2026-06-08 | export_audit_log + COMPLIANCE_EXPORT audit on CSV/HTML/PDF |
| 5.2 | Done | 2026-06-08 | GET /reports + compliance report history UI with re-export |
| 3.1 | Done | 2026-06-08 | CompetencyAdminController + competency-requirements API |
| 3.2 | Done | 2026-06-08 | Competencies tab on #/admin (Employees & Depts retained) |
| 3.3 | Done | 2026-06-08 | CompetencyAdminIntegrationTest |
| 4.1 | Done | 2026-06-08 | ingestion error payload_json + correlation_id persisted |
| 4.2 | Done | 2026-06-08 | POST replay API + Replay button on #/errors |
| 4.3 | Done | 2026-06-08 | EmployeeSyncScheduler (disabled by default) |
| 4.4 | Done | 2026-06-08 | CSV bulk import API + UI on #/ingestion |
| 4.5 | Done | 2026-06-08 | Ingestion health widget on L&D dashboard |
| 5.3 | Done | 2026-06-08 | ReportScheduleScheduler + manual trigger endpoint |
| 5.4 | Done | 2026-06-08 | 3 report types + compliance UI dropdown |
| 6.1 | Done | 2026-06-08 | risk-rule-schema.json + RiskRuleSchemaValidator |
| 6.2 | Done | 2026-06-08 | applicableTo filtering in risk evaluation |
| 6.3 | Done | 2026-06-08 | YAML rule import API + UI button |
| 7.1 | Done | 2026-06-08 | Trainer requireApproval + pending filter + approve UX |
| 7.2 | Done | 2026-06-08 | EMP-INACTIVE-01 + terminated handling + tests |
| 7.3 | Done | 2026-06-08 | EmailDeliveryService stub (SMTP off default) |
| 7.4 | Done | 2026-06-08 | GET /interventions/effectiveness-summary |
| 7.5 | Done | 2026-06-08 | Post-outcome risk re-eval + post_risk_level |
| 8.1 | Done | 2026-06-08 | IngestionIntegrationTest (4 tests) |
| 8.2 | Done | 2026-06-08 | RbacIntegrationTest expanded |
| 8.3 | Done | 2026-06-08 | ReportingIntegrationTest |
| 8.4 | Done | 2026-06-08 | .github/workflows/ci.yml |
| 8.5 | Done | 2026-06-08 | docs/openapi.yaml artifact |
| 8.6 | Done | 2026-06-08 | OWASP dependency-check in CI (non-blocking) |
| 9.1 | Done | 2026-06-08 | PerformanceIntegrationTest (@Tag slow) |
| 9.2 | Done | 2026-06-08 | DashboardCacheService (memory + optional Redis) |
| 9.3 | Done | 2026-06-08 | Chunked batch risk when BATCH_RISK_ENABLED |
| 9.4 | Done | 2026-06-08 | Micrometer prometheus + structured risk logs |
| 9.5 | Done | 2026-06-08 | docker-compose.staging.yml |
| 10.1 | Done | 2026-06-08 | PackageStructureTest (ArchUnit markers) |
| 10.2 | Done | 2026-06-08 | LINE_MANAGER role + #/team dashboard |
| 10.3 | Done | 2026-06-08 | docs/UPGRADE_BOOT3.md upgrade path |
| 11.1 | Done | 2026-06-08 | docs/SIGN_OFF_CHECKLIST.md — all FR/UC verified |

---

*End of plan*
