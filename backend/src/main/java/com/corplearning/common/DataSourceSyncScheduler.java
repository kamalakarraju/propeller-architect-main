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
@ConditionalOnProperty(name = "corp-learning.data-sync.enabled", havingValue = "true")
public class DataSourceSyncScheduler {

    private static final Logger log = LoggerFactory.getLogger(DataSourceSyncScheduler.class);

    private final IngestionService ingestionService;
    private final ExternalDataLoader dataLoader;
    private final SchedulerRunService schedulerRunService;

    @Value("${corp-learning.data-sync.attendance.url:}")
    private String attendanceUrl;
    @Value("${corp-learning.data-sync.attendance.file-path:}")
    private String attendanceFile;
    @Value("${corp-learning.data-sync.attendance.enabled:true}")
    private boolean attendanceEnabled;
    @Value("${corp-learning.data-sync.assessments.url:}")
    private String assessmentsUrl;
    @Value("${corp-learning.data-sync.assessments.file-path:}")
    private String assessmentsFile;
    @Value("${corp-learning.data-sync.assessments.enabled:true}")
    private boolean assessmentsEnabled;
    @Value("${corp-learning.data-sync.milestones.url:}")
    private String milestonesUrl;
    @Value("${corp-learning.data-sync.milestones.file-path:}")
    private String milestonesFile;
    @Value("${corp-learning.data-sync.milestones.enabled:true}")
    private boolean milestonesEnabled;
    @Value("${corp-learning.data-sync.auth-token:}")
    private String authToken;

    public DataSourceSyncScheduler(IngestionService ingestionService,
                                   ExternalDataLoader dataLoader,
                                   SchedulerRunService schedulerRunService) {
        this.ingestionService = ingestionService;
        this.dataLoader = dataLoader;
        this.schedulerRunService = schedulerRunService;
    }

    @Scheduled(cron = "${corp-learning.data-sync.attendance.cron:0 0 * * * ?}")
    public void syncAttendance() {
        if (!attendanceEnabled) return;
        runSync("attendance-sync", attendanceUrl, attendanceFile,
                records -> ingestionService.ingestAttendance(records));
    }

    @Scheduled(cron = "${corp-learning.data-sync.assessments.cron:0 30 * * * ?}")
    public void syncAssessments() {
        if (!assessmentsEnabled) return;
        runSync("assessments-sync", assessmentsUrl, assessmentsFile,
                records -> ingestionService.ingestAssessments(records));
    }

    @Scheduled(cron = "${corp-learning.data-sync.milestones.cron:0 45 * * * ?}")
    public void syncMilestones() {
        if (!milestonesEnabled) return;
        runSync("milestones-sync", milestonesUrl, milestonesFile,
                records -> ingestionService.ingestMilestones(records));
    }

    public Map<String, Object> triggerAttendanceSync() {
        return runSync("attendance-sync", attendanceUrl, attendanceFile,
                records -> ingestionService.ingestAttendance(records));
    }

    public Map<String, Object> triggerAssessmentsSync() {
        return runSync("assessments-sync", assessmentsUrl, assessmentsFile,
                records -> ingestionService.ingestAssessments(records));
    }

    public Map<String, Object> triggerMilestonesSync() {
        return runSync("milestones-sync", milestonesUrl, milestonesFile,
                records -> ingestionService.ingestMilestones(records));
    }

    private Map<String, Object> runSync(String jobName, String url, String filePath,
                                        java.util.function.Function<List<Map<String, Object>>, Map<String, Object>> ingest) {
        return schedulerRunService.runJob(jobName, () -> {
            List<Map<String, Object>> records;
            try {
                records = dataLoader.loadRecords(url, filePath, authToken);
            } catch (Exception e) {
                throw new IllegalStateException("Failed to load " + jobName + " data: " + e.getMessage(), e);
            }
            if (records.isEmpty()) {
                log.info("{} skipped — no records from URL or file", jobName);
                return Map.of("skipped", true, "accepted", 0);
            }
            Map<String, Object> result = ingest.apply(records);
            log.info("{} completed: {}", jobName, result);
            return result;
        });
    }
}
