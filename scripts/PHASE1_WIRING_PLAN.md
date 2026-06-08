# Phase 1 UI wiring plan — Step 0.2 sign-off

**Status:** Approved (additive only)  
**Date:** June 8, 2026  
**Plan reference:** `IMPLEMENTATION_GAP_REMEDIATION_PLAN.md` Steps 0.2, 1.1–1.4

---

## Decision

| Rule | Detail |
|------|--------|
| **Do** | Add React `<Route>` entries and nav links for requirement screens that exist as components but are unreachable |
| **Do not** | Remove, replace, or consolidate any retained POC screen |
| **Testing** | Formal test case execution at **Step 11.1** (end of implementation); optional `smoke-test.ps1` during development |

---

## Already wired — retain unchanged

| Route | Component | Requirement / note |
|-------|-----------|-------------------|
| `#/login` | `LoginPage` | Employer sign-in (kept when multi-role added in Step 2.1) |
| `#/lnd` | `LndDashboard` | UC-DASH-001 |
| `#/learning-records` | `LearningRecordsPage` | UC-PROFILE-004 (POC extension) |
| `#/admin` | `AdministrationPage` | UC-ADMIN-002 (POC extension) |
| `#/profiles` | `ProfilesPage` | UC-PROFILE-002 |
| `#/interventions` | `InterventionsPage` | UC-INTERVENTION-* |
| `#/rules` | `RulesPage` | UC-RISK-001, UC-RISK-007 (edit) |
| `#/errors` | `ErrorsPage` | UC-INGEST-005 |
| `#/audit` | `AuditPage` | UC-REPORT-003 |

**Source:** `frontend/src/App.jsx` lines ~1184–1192, `getNavForRole()` lines ~222–232.

---

## Orphan components — to wire in Phase 1

Built in `App.jsx` but **no `<Route>`** today:

| Component | Line (approx.) | Planned route | Plan step | Closes gap |
|-----------|----------------|---------------|-----------|------------|
| `ComplianceDashboard` | ~350 | `#/compliance` | **1.2** | FR-09, UC-REPORT-001/002 |
| `TrainerDashboard` | ~319 | `#/trainer` | **1.3** | UC-DASH-002 |
| `IngestionPage` | ~887 | `#/ingestion` | **1.4** — **wired** | UC-INGEST-001–003 (integrator UI) |

---

## New component — to create in Phase 1

| Component | Planned route | Plan step | Closes gap |
|-----------|---------------|-----------|------------|
| `EmployeeSelfViewPage` (new) | `#/my-learning` | **1.4** — **wired** | UC-DASH-003 |

Uses existing API: `GET /api/v1/profiles/me?employeeNumber=...`

---

## Phase 1 implementation order

1. **1.1** — Done: `EMPLOYER_PORTAL_NAV`, `ROLE_NAV`, `ROLE_HOME`, `getNavForRole()`, `homeFor()`
2. **1.2** — Done: `#/compliance` route + nav (employer + compliance role)
3. **1.3** — Done: `#/trainer` route + nav; learning records deep link
4. **1.4** — Done: `#/ingestion` + `#/my-learning` routes + nav; `EmployeeSelfViewPage`; ingestion sample payloads
5. **1.5** — Done: Chart.js on L&D (severity bar + 7-day trend) and Compliance (intervention effectiveness doughnut)

---

## Explicit non-goals (Phase 1)

- No deletion of `TrainerDashboard`, `ComplianceDashboard`, or `IngestionPage`
- No removal of Learning Records, Employees & Depts, rule edit, or search/pagination
- No replacement of employer one-click login (multi-role is Step 2.1)

---

*End of Step 0.2 deliverable*
