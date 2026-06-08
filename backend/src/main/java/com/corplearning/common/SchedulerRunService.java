package com.corplearning.common;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class SchedulerRunService {

    private final SchedulerRunLogRepository repository;
    private final NotificationService notificationService;
    private final ObjectMapper objectMapper;
    private final Timer jobDuration;
    private final Counter jobFailures;

    public SchedulerRunService(SchedulerRunLogRepository repository,
                               NotificationService notificationService,
                               ObjectMapper objectMapper,
                               MeterRegistry meterRegistry) {
        this.repository = repository;
        this.notificationService = notificationService;
        this.objectMapper = objectMapper;
        this.jobDuration = Timer.builder("scheduler.job.duration")
                .description("Scheduled job duration")
                .register(meterRegistry);
        this.jobFailures = Counter.builder("scheduler.job.failures")
                .description("Scheduled job failures")
                .register(meterRegistry);
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public Map<String, Object> runJob(String jobName, JobAction action) {
        SchedulerRunLog log = new SchedulerRunLog();
        log.setJobName(jobName);
        log.setStatus("RUNNING");
        log.setStartedAt(Instant.now());
        final Long runId = repository.save(log).getId();

        try {
            return jobDuration.record(() -> {
                Map<String, Object> result = new LinkedHashMap<>(action.execute());
                int processed = extractProcessed(result);
                finish(runId, "SUCCESS", processed, result, null);
                result.put("jobName", jobName);
                result.put("status", "SUCCESS");
                return result;
            });
        } catch (Exception e) {
            jobFailures.increment();
            finish(runId, "FAILED", 0, Map.of(), e.getMessage());
            notificationService.notifyRole(UserRole.LND_ADMIN, "SCHEDULER_JOB_FAILED",
                    "Scheduler job failed: " + jobName,
                    e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName(),
                    "SchedulerJob", jobName);
            throw new IllegalStateException("Scheduler job " + jobName + " failed: " + e.getMessage(), e);
        }
    }

    @Transactional
    public void finish(Long id, String status, int processed, Map<String, Object> detail, String error) {
        repository.findById(id).ifPresent(log -> {
            log.setStatus(status);
            log.setFinishedAt(Instant.now());
            log.setRecordsProcessed(processed);
            if (detail != null && !detail.isEmpty()) {
                try {
                    log.setDetailJson(objectMapper.writeValueAsString(detail));
                } catch (Exception ignored) {
                    log.setDetailJson(detail.toString());
                }
            }
            log.setErrorMessage(error);
            repository.save(log);
        });
    }

    public List<Map<String, Object>> listRecentRuns() {
        return repository.findTop20ByOrderByStartedAtDesc().stream()
                .map(this::toMap)
                .collect(Collectors.toList());
    }

    public Map<String, Object> lastRunByJob(String jobName) {
        return repository.findTopByJobNameOrderByStartedAtDesc(jobName)
                .map(this::toMap)
                .orElse(Map.of("jobName", jobName, "status", "NEVER_RUN"));
    }

    public Map<String, Object> schedulerHealthSummary() {
        Map<String, Object> summary = new LinkedHashMap<>();
        for (String job : List.of("employee-sync", "attendance-sync", "assessments-sync", "milestones-sync",
                "profile-refresh", "risk-evaluation", "reconciliation", "report-generation")) {
            summary.put(job, lastRunByJob(job));
        }
        Optional<SchedulerRunLog> lastFailed = repository.findTop20ByOrderByStartedAtDesc().stream()
                .filter(r -> "FAILED".equals(r.getStatus()))
                .findFirst();
        summary.put("lastFailure", lastFailed.map(this::toMap).orElse(null));
        return summary;
    }

    private Map<String, Object> toMap(SchedulerRunLog log) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", log.getId());
        m.put("jobName", log.getJobName());
        m.put("status", log.getStatus());
        m.put("startedAt", log.getStartedAt() != null ? log.getStartedAt().toString() : null);
        m.put("finishedAt", log.getFinishedAt() != null ? log.getFinishedAt().toString() : null);
        m.put("recordsProcessed", log.getRecordsProcessed());
        m.put("errorMessage", log.getErrorMessage());
        return m;
    }

    private int extractProcessed(Map<String, Object> result) {
        if (result == null) return 0;
        for (String key : List.of("accepted", "upserted", "employeesEvaluated", "profilesRefreshed", "reportsGenerated")) {
            Object v = result.get(key);
            if (v instanceof Number) {
                return ((Number) v).intValue();
            }
        }
        return 0;
    }

    @FunctionalInterface
    public interface JobAction {
        Map<String, Object> execute();
    }
}
