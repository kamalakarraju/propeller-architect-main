package com.corplearning.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
@ConditionalOnProperty(name = "corp-learning.reconciliation.enabled", havingValue = "true")
public class ReconciliationScheduler {

    private static final Logger log = LoggerFactory.getLogger(ReconciliationScheduler.class);

    private final IngestionErrorRepository errorRepository;
    private final EmployeeRepository employeeRepository;
    private final EmployeeLearningProfileRepository profileRepository;
    private final AppMetadataService appMetadataService;
    private final AuditService auditService;
    private final SchedulerRunService schedulerRunService;

    @Value("${corp-learning.reconciliation.error-warning-threshold:5}")
    private int errorWarningThreshold;

    public ReconciliationScheduler(IngestionErrorRepository errorRepository,
                                   EmployeeRepository employeeRepository,
                                   EmployeeLearningProfileRepository profileRepository,
                                   AppMetadataService appMetadataService,
                                   AuditService auditService,
                                   SchedulerRunService schedulerRunService) {
        this.errorRepository = errorRepository;
        this.employeeRepository = employeeRepository;
        this.profileRepository = profileRepository;
        this.appMetadataService = appMetadataService;
        this.auditService = auditService;
        this.schedulerRunService = schedulerRunService;
    }

    @Scheduled(cron = "${corp-learning.reconciliation.cron:0 0 1 * * ?}")
    public void scheduledReconciliation() {
        triggerReconciliation();
    }

    public Map<String, Object> triggerReconciliation() {
        return schedulerRunService.runJob("reconciliation", () -> {
            long unresolvedErrors = errorRepository.countByResolvedFalse();
            long activeEmployees = employeeRepository.findByStatus(EmployeeStatus.ACTIVE).size();
            long profileCount = profileRepository.count();
            long missingProfiles = Math.max(0, activeEmployees - profileCount);
            String lastIngest = appMetadataService.lastIngestAt().map(Instant::toString).orElse(null);

            String status = unresolvedErrors == 0 && missingProfiles == 0 ? "OK"
                    : unresolvedErrors < errorWarningThreshold ? "WARNING" : "CRITICAL";

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("reconciliationStatus", status);
            result.put("unresolvedIngestionErrors", unresolvedErrors);
            result.put("activeEmployees", activeEmployees);
            result.put("profileRecords", profileCount);
            result.put("missingProfiles", missingProfiles);
            result.put("lastIngestAt", lastIngest);

            auditService.log("RECONCILIATION_RUN", "Scheduler", "reconciliation", result);
            log.info("Reconciliation completed: {}", result);
            return result;
        });
    }
}
