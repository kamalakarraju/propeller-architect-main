package com.corplearning.common;

import javax.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "scheduler_run_log")
class SchedulerRunLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "job_name", nullable = false, length = 100)
    private String jobName;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "finished_at")
    private Instant finishedAt;

    @Column(name = "records_processed")
    private Integer recordsProcessed;

    @Column(name = "detail_json", length = 4000)
    private String detailJson;

    @Column(name = "error_message", length = 2000)
    private String errorMessage;

    public Long getId() { return id; }
    public String getJobName() { return jobName; }
    public void setJobName(String jobName) { this.jobName = jobName; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Instant getStartedAt() { return startedAt; }
    public void setStartedAt(Instant startedAt) { this.startedAt = startedAt; }
    public Instant getFinishedAt() { return finishedAt; }
    public void setFinishedAt(Instant finishedAt) { this.finishedAt = finishedAt; }
    public Integer getRecordsProcessed() { return recordsProcessed; }
    public void setRecordsProcessed(Integer recordsProcessed) { this.recordsProcessed = recordsProcessed; }
    public String getDetailJson() { return detailJson; }
    public void setDetailJson(String detailJson) { this.detailJson = detailJson; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
}

@org.springframework.stereotype.Repository
interface SchedulerRunLogRepository extends org.springframework.data.jpa.repository.JpaRepository<SchedulerRunLog, Long> {
    java.util.List<SchedulerRunLog> findTop20ByOrderByStartedAtDesc();
    java.util.List<SchedulerRunLog> findTop5ByJobNameOrderByStartedAtDesc(String jobName);
    java.util.Optional<SchedulerRunLog> findTopByJobNameOrderByStartedAtDesc(String jobName);
}
