# Regression baseline — Step 0.1

**Recorded:** June 8, 2026  
**Plan:** `IMPLEMENTATION_GAP_REMEDIATION_PLAN.md` Step 0.1

Run after every remediation step:

```powershell
.\scripts\smoke-test.ps1
```

With server running (recommended):

```powershell
# Terminal 1
cd backend
java -jar target/corporate-learning-tracker-0.1.0-SNAPSHOT.jar --spring.profiles.active=local

# Terminal 2
.\scripts\smoke-test.ps1
```

Full build + tests:

```powershell
.\scripts\smoke-test.ps1 -Full
```

---

## Automated test baseline

| Suite | Tests | Status |
|-------|-------|--------|
| `RuleEvaluatorTest` | 5 | Pass |
| `RiskIntegrationTest` | 2 | Pass |
| `RbacIntegrationTest` | 9 | Pass (RBAC enabled in test only) |
| `CompetencyAdminIntegrationTest` | 1 | Pass |
| **Total** | **29** | Pass |

Command: `cd backend && mvn test`

---

## API metric baseline (seeded H2, fresh start)

| Endpoint | Field | Expected |
|----------|-------|----------|
| `GET /api/v1/dashboard/lnd` | `activeEmployees` | 10 |
| | `atRiskCount` | ~9 |
| | `ingestionErrors` | 2 |
| | `activeRules` | 15 |
| `GET /api/v1/risk/at-risk` | array length | ~9 |
| `GET /api/v1/employees` | array length | 10 |

Headers: `X-User-Role: LND_ADMIN` (RBAC disabled by default; see `RBAC_ENABLED` in `.env.example`).

**RBAC smoke (optional):** start with `RBAC_ENABLED=true` or profile `local,local-rbac`, then verify Advanced role logins load their dashboards without 403.

---

## Retained POC routes — manual smoke

| Route | Check |
|-------|--------|
| `#/login` | Sign in as Employer; try Advanced role buttons (trainer → `#/trainer`, employee → `#/my-learning`) |
| `#/lnd` | KPIs, at-risk table, **severity bar chart**, **7-day trend**, Run Risk Evaluation |
| `#/compliance` | Generate report; export CSV/HTML/PDF; **intervention effectiveness chart** |
| `#/learning-records` | Employee select, Assessments / Attendance / Milestones tabs |
| `#/admin` | Employees & departments CRUD |
| `#/profiles` | Search filter works |
| `#/interventions` | List loads |
| `#/rules` | Edit rule, dry-run |
| `#/errors` | 2 seeded errors |
| `#/audit` | Audit entries |
| `#/ingestion` | Sample payloads; ingest attendance/assessments/milestones |
| `#/my-learning` | Employee self-view; preview picker (employer demo) |

---

## Routes added in later plan steps (extend smoke after Phase 1)

| Route | Step |
|-------|------|
| `#/compliance` | Step 1.2 — **wired** |
| `#/trainer` | Step 1.3 — **wired** |
| `#/ingestion` | Step 1.4 — **wired** |
| `#/my-learning` | Step 1.4 — **wired** |
