package com.corplearning.common;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/scheduler")
public class SchedulerTriggerController {

    private final ObjectProvider<EmployeeSyncScheduler> employeeSyncScheduler;
    private final ObjectProvider<DataSourceSyncScheduler> dataSourceSyncScheduler;
    private final ObjectProvider<ProfileRefreshScheduler> profileRefreshScheduler;
    private final ObjectProvider<RiskScheduler> riskScheduler;
    private final ObjectProvider<ReconciliationScheduler> reconciliationScheduler;
    private final ReportScheduleService reportScheduleService;

    public SchedulerTriggerController(ObjectProvider<EmployeeSyncScheduler> employeeSyncScheduler,
                                      ObjectProvider<DataSourceSyncScheduler> dataSourceSyncScheduler,
                                      ObjectProvider<ProfileRefreshScheduler> profileRefreshScheduler,
                                      ObjectProvider<RiskScheduler> riskScheduler,
                                      ObjectProvider<ReconciliationScheduler> reconciliationScheduler,
                                      ReportScheduleService reportScheduleService) {
        this.employeeSyncScheduler = employeeSyncScheduler;
        this.dataSourceSyncScheduler = dataSourceSyncScheduler;
        this.profileRefreshScheduler = profileRefreshScheduler;
        this.riskScheduler = riskScheduler;
        this.reconciliationScheduler = reconciliationScheduler;
        this.reportScheduleService = reportScheduleService;
    }

    @PostMapping("/trigger/{job}")
    public Map<String, Object> trigger(@PathVariable String job) {
        switch (job.toLowerCase()) {
            case "employee-sync":
                return require(employeeSyncScheduler, "employee-sync").triggerEmployeeSync();
            case "attendance-sync":
                return require(dataSourceSyncScheduler, "data-sync").triggerAttendanceSync();
            case "assessments-sync":
                return require(dataSourceSyncScheduler, "data-sync").triggerAssessmentsSync();
            case "milestones-sync":
                return require(dataSourceSyncScheduler, "data-sync").triggerMilestonesSync();
            case "profile-refresh":
                return require(profileRefreshScheduler, "profile-refresh").triggerProfileRefresh();
            case "risk-evaluation":
                return require(riskScheduler, "risk-scheduler").triggerRiskEvaluation();
            case "reconciliation":
                return require(reconciliationScheduler, "reconciliation").triggerReconciliation();
            case "report-generation":
                return reportScheduleService.triggerScheduledReports();
            default:
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown scheduler job: " + job);
        }
    }

    private <T> T require(ObjectProvider<T> provider, String feature) {
        T bean = provider.getIfAvailable();
        if (bean == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Scheduler feature not enabled: " + feature);
        }
        return bean;
    }
}
