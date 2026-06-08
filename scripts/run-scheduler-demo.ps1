# Demo all scheduler jobs via manual trigger endpoints (server must be running on port 8080)
$base = "http://localhost:8080/api/v1"
$jobs = @(
    "employee-sync",
    "attendance-sync",
    "assessments-sync",
    "milestones-sync",
    "profile-refresh",
    "risk-evaluation",
    "reconciliation",
    "report-generation"
)

Write-Host "=== Scheduler demo (profile: local,schedulers recommended) ===" -ForegroundColor Cyan
foreach ($job in $jobs) {
    Write-Host "Triggering $job ..."
    try {
        $res = Invoke-RestMethod -Method POST -Uri "$base/scheduler/trigger/$job"
        Write-Host "  OK: $($res | ConvertTo-Json -Compress)" -ForegroundColor Green
    } catch {
        Write-Host "  SKIP/FAIL: $($_.Exception.Message)" -ForegroundColor Yellow
    }
}

Write-Host "`nRecent scheduler runs:" -ForegroundColor Cyan
Invoke-RestMethod -Uri "$base/admin/scheduler-runs" | ConvertTo-Json -Depth 4

Write-Host "`nL&D dashboard scheduler status:" -ForegroundColor Cyan
(Invoke-RestMethod -Uri "$base/dashboard/lnd").schedulerStatus | ConvertTo-Json -Depth 4
