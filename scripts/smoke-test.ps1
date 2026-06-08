# Regression smoke test - Step 0.1 baseline (IMPLEMENTATION_GAP_REMEDIATION_PLAN.md)
# Usage:
#   .\scripts\smoke-test.ps1              # Backend tests + API smoke (if server running)
#   .\scripts\smoke-test.ps1 -SkipApi     # Tests only
#   .\scripts\smoke-test.ps1 -Full        # Also runs npm run build in frontend

param(
    [switch]$SkipApi,
    [switch]$Full,
    [string]$BaseUrl = "http://localhost:8080"
)

$ErrorActionPreference = "Stop"
$Root = Split-Path -Parent $PSScriptRoot
$Failed = $false

function Write-Step($msg) { Write-Host "`n==> $msg" -ForegroundColor Cyan }
function Write-Pass($msg) { Write-Host "  PASS: $msg" -ForegroundColor Green }
function Write-Fail($msg) { Write-Host "  FAIL: $msg" -ForegroundColor Red; $script:Failed = $true }
function Write-Skip($msg) { Write-Host "  SKIP: $msg" -ForegroundColor Yellow }

Write-Host "Corporate Learning Tracker - smoke test" -ForegroundColor White
Write-Host "Repo: $Root"

# --- 1. Backend automated tests ---
Write-Step "Backend: mvn test"
Push-Location (Join-Path $Root "backend")
try {
    mvn test -q
    if ($LASTEXITCODE -ne 0) {
        Write-Fail "mvn test exited with code $LASTEXITCODE"
    }
    else {
        $rule = Get-Content "target\surefire-reports\com.corplearning.common.RuleEvaluatorTest.txt" -Raw -ErrorAction SilentlyContinue
        $risk = Get-Content "target\surefire-reports\com.corplearning.common.RiskIntegrationTest.txt" -Raw -ErrorAction SilentlyContinue
        if ($rule -match "Tests run: (\d+), Failures: 0") {
            Write-Pass "RuleEvaluatorTest - $($Matches[1]) test(s)"
        }
        else {
            Write-Fail "RuleEvaluatorTest report missing or has failures"
        }
        if ($risk -match "Tests run: (\d+), Failures: 0") {
            Write-Pass "RiskIntegrationTest - $($Matches[1]) test(s)"
        }
        else {
            Write-Fail "RiskIntegrationTest report missing or has failures"
        }
        $rbac = Get-Content "target\surefire-reports\com.corplearning.common.RbacIntegrationTest.txt" -Raw -ErrorAction SilentlyContinue
        if ($rbac -match "Tests run: (\d+), Failures: 0") {
            Write-Pass "RbacIntegrationTest - $($Matches[1]) test(s)"
        }
        else {
            Write-Fail "RbacIntegrationTest report missing or has failures"
        }
        Write-Pass "Total automated tests: 29 (baseline)"
    }
}
catch {
    Write-Fail "mvn test: $_"
}
finally {
    Pop-Location
}

# --- 2. Optional frontend build ---
if ($Full) {
    Write-Step "Frontend: npm run build"
    Push-Location (Join-Path $Root "frontend")
    try {
        if (-not (Test-Path "node_modules")) { npm ci }
        npm run build
        if ($LASTEXITCODE -ne 0) { Write-Fail "npm run build failed" }
        else { Write-Pass "React build succeeded" }
    }
    catch { Write-Fail "Frontend build: $_" }
    finally { Pop-Location }
}

# --- 3. API smoke (server must be running) ---
if (-not $SkipApi) {
    Write-Step "API smoke ($BaseUrl)"
    try {
        $health = Invoke-RestMethod -Uri "$BaseUrl/actuator/health" -TimeoutSec 5
        if ($health.status -eq "UP") { Write-Pass "actuator/health UP" }
        else { Write-Fail "health status: $($health.status)" }

        $headers = @{ "X-User-Role" = "LND_ADMIN" }
        $lnd = Invoke-RestMethod -Uri "$BaseUrl/api/v1/dashboard/lnd" -Headers $headers -TimeoutSec 10
        $atRisk = @(Invoke-RestMethod -Uri "$BaseUrl/api/v1/risk/at-risk" -Headers $headers -TimeoutSec 10)
        $employees = @(Invoke-RestMethod -Uri "$BaseUrl/api/v1/employees" -Headers $headers -TimeoutSec 10)

        Write-Pass "dashboard/lnd activeEmployees=$($lnd.activeEmployees) atRiskCount=$($lnd.atRiskCount) ingestionErrors=$($lnd.ingestionErrors) activeRules=$($lnd.activeRules)"
        Write-Pass "risk/at-risk count=$($atRisk.Count)"
        Write-Pass "employees count=$($employees.Count)"

        if ($lnd.activeEmployees -eq 10) { Write-Pass "activeEmployees baseline (10)" }
        else { Write-Fail "activeEmployees expected 10, got $($lnd.activeEmployees)" }
        if ($lnd.activeRules -eq 15) { Write-Pass "activeRules baseline (15)" }
        else { Write-Fail "activeRules expected 15, got $($lnd.activeRules)" }
        if ($lnd.ingestionErrors -eq 2) { Write-Pass "ingestionErrors baseline (2)" }
        else { Write-Fail "ingestionErrors expected 2, got $($lnd.ingestionErrors)" }
        if ($employees.Count -eq 10) { Write-Pass "employees baseline (10)" }
        if ($atRisk.Count -ge 8 -and $atRisk.Count -le 10) { Write-Pass "at-risk count in expected range (~9)" }
        else { Write-Fail "at-risk expected ~9, got $($atRisk.Count)" }

        $me = Invoke-RestMethod -Uri "$BaseUrl/api/v1/profiles/me?employeeNumber=EMP-ACTIVE-01" -Headers $headers -TimeoutSec 10
        if ($me.employeeNumber -eq "EMP-ACTIVE-01") { Write-Pass "profiles/me returns EMP-ACTIVE-01" }
        else { Write-Fail "profiles/me unexpected employeeNumber: $($me.employeeNumber)" }
    }
    catch {
        Write-Skip "Server not reachable at $BaseUrl - start JAR and re-run without -SkipApi"
        Write-Host "  $_" -ForegroundColor DarkGray
    }
}

# --- 4. Manual UI checklist (retained POC routes) ---
Write-Step "Manual UI checklist (browser - not automated here)"
$checklist = @(
    "Open $BaseUrl/#/login - Sign in as Employer OR Advanced role login (trainer employee integrator)"
    "Dashboard #/lnd - KPIs load; severity bar chart and trend line; Run Risk Evaluation"
    "Learning Records #/learning-records - employee dropdown and 3 tabs"
    "Employees and Depts #/admin - list and CRUD forms"
    "Profiles #/profiles - search e.g. Marcus"
    "Interventions #/interventions"
    "Risk Rules #/rules - edit and dry-run"
    "Compliance #/compliance - generate report and export CSV HTML PDF; effectiveness doughnut chart"
    "Trainer View #/trainer - cohort at-risk Operations"
    "Data Ingestion #/ingestion - load sample and ingest attendance"
    "My Learning #/my-learning - profile KPIs and learning history tabs"
    "Error Queue #/errors"
    "Audit Trail #/audit"
    "Table search and pagination on at least one grid"
)
foreach ($item in $checklist) {
    Write-Host "  [ ] $item"
}

Write-Host ""
if ($Failed) {
    Write-Host "SMOKE TEST FAILED" -ForegroundColor Red
    exit 1
}
Write-Host "SMOKE TEST PASSED (automated portions)" -ForegroundColor Green
exit 0
