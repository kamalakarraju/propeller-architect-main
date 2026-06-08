package com.corplearning.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
@ConditionalOnProperty(name = "corp-learning.employee-sync.enabled", havingValue = "true")
public class EmployeeSyncScheduler {

    private static final Logger log = LoggerFactory.getLogger(EmployeeSyncScheduler.class);

    private final IngestionService ingestionService;
    private final ExternalDataLoader dataLoader;
    private final SchedulerRunService schedulerRunService;

    @Value("${corp-learning.employee-sync.url:}")
    private String syncUrl;

    @Value("${corp-learning.employee-sync.file-path:}")
    private String filePath;

    @Value("${corp-learning.employee-sync.auth-token:}")
    private String authToken;

    public EmployeeSyncScheduler(IngestionService ingestionService,
                                 ExternalDataLoader dataLoader,
                                 SchedulerRunService schedulerRunService) {
        this.ingestionService = ingestionService;
        this.dataLoader = dataLoader;
        this.schedulerRunService = schedulerRunService;
    }

    @Scheduled(cron = "${corp-learning.employee-sync.cron:0 0 2 * * ?}")
    public void syncEmployees() {
        triggerEmployeeSync();
    }

    public Map<String, Object> triggerEmployeeSync() {
        return schedulerRunService.runJob("employee-sync", () -> {
            List<Map<String, Object>> records;
            try {
                records = dataLoader.loadRecords(syncUrl, filePath, authToken);
            } catch (Exception e) {
                throw new IllegalStateException("Failed to load employee sync data: " + e.getMessage(), e);
            }
            if (records.isEmpty()) {
                log.info("Employee sync skipped — no records from URL or file");
                return Map.of("skipped", true, "upserted", 0);
            }
            Map<String, Object> result = ingestionService.syncEmployees(records);
            log.info("Scheduled employee sync: {}", result);
            return result;
        });
    }
}
