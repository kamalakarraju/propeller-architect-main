package com.corplearning.common;


import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

@Service
public class IngestionService {

    private final EmployeeRepository employeeRepository;
    private final TrainingAttendanceRepository attendanceRepository;
    private final AssessmentScoreRepository assessmentRepository;
    private final CompetencyMilestoneRepository milestoneRepository;
    private final CompetencyRepository competencyRepository;
    private final IngestionErrorRepository errorRepository;
    private final ProfileService profileService;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;
    private final AppMetadataService appMetadataService;
    private final DashboardCacheService dashboardCacheService;
    private final io.micrometer.core.instrument.Counter ingestRecordsFailed;

    public IngestionService(EmployeeRepository employeeRepository,
                            TrainingAttendanceRepository attendanceRepository,
                            AssessmentScoreRepository assessmentRepository,
                            CompetencyMilestoneRepository milestoneRepository,
                            CompetencyRepository competencyRepository,
                            IngestionErrorRepository errorRepository,
                            ProfileService profileService,
                            AuditService auditService,
                            ObjectMapper objectMapper,
                            AppMetadataService appMetadataService,
                            DashboardCacheService dashboardCacheService,
                            io.micrometer.core.instrument.Counter ingestRecordsFailed) {
        this.employeeRepository = employeeRepository;
        this.attendanceRepository = attendanceRepository;
        this.assessmentRepository = assessmentRepository;
        this.milestoneRepository = milestoneRepository;
        this.competencyRepository = competencyRepository;
        this.errorRepository = errorRepository;
        this.profileService = profileService;
        this.auditService = auditService;
        this.objectMapper = objectMapper;
        this.appMetadataService = appMetadataService;
        this.dashboardCacheService = dashboardCacheService;
        this.ingestRecordsFailed = ingestRecordsFailed;
    }

    @Transactional
    public Map<String, Object> ingestAttendance(List<Map<String, Object>> records) {
        int accepted = 0, rejected = 0, updated = 0;
        Set<Long> refresh = new HashSet<>();
        for (Map<String, Object> rec : records) {
            try {
                Employee emp = resolveEmployee(rec.get("employeeNumber").toString());
                String sessionId = rec.get("sessionId").toString();
                LocalDate sessionDate = LocalDate.parse(rec.get("sessionDate").toString());
                Optional<TrainingAttendance> existingAtt = attendanceRepository
                        .findByEmployeeIdAndSessionIdAndSessionDate(emp.getId(), sessionId, sessionDate);
                boolean isUpdate = existingAtt.isPresent();
                TrainingAttendance a = existingAtt.orElse(new TrainingAttendance());
                a.setEmployeeId(emp.getId());
                a.setSessionId(sessionId);
                a.setCourseId(String.valueOf(rec.getOrDefault("courseId", "")));
                a.setSessionDate(sessionDate);
                a.setStatus(rec.get("status").toString().toUpperCase());
                a.setMandatory(Boolean.parseBoolean(String.valueOf(rec.getOrDefault("mandatory", true))));
                attendanceRepository.save(a);
                refresh.add(emp.getId());
                accepted++;
                if (isUpdate) updated++;
            } catch (Exception e) {
                logError("attendance", "Row " + rec.getOrDefault("_rowNumber", "?") + ": " + e.getMessage(), rec);
                ingestRecordsFailed.increment();
                rejected++;
            }
        }
        refresh.forEach(profileService::refreshProfile);
        if (accepted > 0) {
            appMetadataService.touchLastIngest();
            dashboardCacheService.invalidateAll();
        }
        return Map.of("accepted", accepted, "rejected", rejected, "updated", updated);
    }

    @Transactional
    public Map<String, Object> ingestCsv(String type, String csvContent) {
        String[] lines = csvContent.split("\\r?\\n");
        if (lines.length < 2) {
            throw new IllegalArgumentException("CSV must include header and at least one data row");
        }
        String[] headers = parseCsvLine(lines[0]);
        List<Map<String, Object>> records = new ArrayList<>();
        for (int i = 1; i < lines.length; i++) {
            if (lines[i].trim().isEmpty()) continue;
            String[] values = parseCsvLine(lines[i]);
            Map<String, Object> row = new LinkedHashMap<>();
            for (int c = 0; c < headers.length && c < values.length; c++) {
                row.put(headers[c].trim(), values[c].trim());
            }
            row.put("_rowNumber", i + 1);
            records.add(row);
        }
        Map<String, Object> result;
        if ("attendance".equalsIgnoreCase(type)) {
            result = ingestAttendance(records);
        } else if ("assessments".equalsIgnoreCase(type)) {
            result = ingestAssessments(records);
        } else if ("milestones".equalsIgnoreCase(type)) {
            result = ingestMilestones(records);
        } else {
            throw new IllegalArgumentException("Unsupported CSV type: " + type);
        }
        result.put("rowsProcessed", records.size());
        return result;
    }

    private String[] parseCsvLine(String line) {
        return line.split(",(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)", -1);
    }

    @Transactional
    public Map<String, Object> ingestAssessments(List<Map<String, Object>> records) {
        int accepted = 0, rejected = 0, updated = 0;
        for (Map<String, Object> rec : records) {
            try {
                Employee emp = resolveEmployee(rec.get("employeeNumber").toString());
                BigDecimal score = new BigDecimal(rec.get("score").toString());
                BigDecimal max = new BigDecimal(rec.get("maxScore").toString());
                if (score.compareTo(max) > 0) throw new IllegalArgumentException("Score exceeds max");
                String assessmentId = rec.get("assessmentId").toString();
                LocalDate assessedAt = LocalDate.parse(rec.get("assessedAt").toString());
                Optional<AssessmentScore> existingScore = assessmentRepository
                        .findByEmployeeIdAndAssessmentIdAndAssessedAt(emp.getId(), assessmentId, assessedAt);
                boolean isUpdate = existingScore.isPresent();
                AssessmentScore a = existingScore.orElse(new AssessmentScore());
                a.setEmployeeId(emp.getId());
                a.setAssessmentId(assessmentId);
                a.setScore(score);
                a.setMaxScore(max);
                a.setAssessedAt(assessedAt);
                if (rec.containsKey("competencyCode")) {
                    competencyRepository.findByCode(rec.get("competencyCode").toString())
                            .ifPresent(c -> a.setCompetencyId(c.getId()));
                }
                assessmentRepository.save(a);
                profileService.refreshProfile(emp.getId());
                accepted++;
                if (isUpdate) updated++;
            } catch (Exception e) {
                logError("assessment", e.getMessage(), rec);
                rejected++;
            }
        }
        return Map.of("accepted", accepted, "rejected", rejected, "updated", updated);
    }

    @Transactional
    public Map<String, Object> ingestMilestones(List<Map<String, Object>> records) {
        int accepted = 0, rejected = 0;
        for (Map<String, Object> rec : records) {
            try {
                Employee emp = resolveEmployee(rec.get("employeeNumber").toString());
                Competency comp = competencyRepository.findByCode(rec.get("competencyCode").toString())
                        .orElseThrow(() -> new IllegalArgumentException("Unknown competency"));
                CompetencyMilestone m = new CompetencyMilestone();
                m.setEmployeeId(emp.getId());
                m.setCompetencyId(comp.getId());
                m.setAchievedLevel(Integer.parseInt(rec.get("achievedLevel").toString()));
                m.setEffectiveDate(LocalDate.parse(rec.get("effectiveDate").toString()));
                m.setStatus(rec.getOrDefault("status", "ACHIEVED").toString());
                milestoneRepository.save(m);
                profileService.refreshProfile(emp.getId());
                accepted++;
            } catch (Exception e) {
                logError("milestone", e.getMessage(), rec);
                rejected++;
            }
        }
        return Map.of("accepted", accepted, "rejected", rejected);
    }

    @Transactional
    public Map<String, Object> syncEmployees(List<Map<String, Object>> records) {
        int upserted = 0;
        for (Map<String, Object> rec : records) {
            String num = rec.get("employeeNumber").toString();
            Employee emp = employeeRepository.findByEmployeeNumber(num).orElse(new Employee());
            emp.setEmployeeNumber(num);
            emp.setFullName(rec.get("fullName").toString());
            emp.setDepartment(String.valueOf(rec.getOrDefault("department", "")));
            emp.setRoleId(String.valueOf(rec.getOrDefault("roleId", "GENERAL")));
            if (rec.containsKey("status")) {
                emp.setStatus(EmployeeStatus.valueOf(rec.get("status").toString()));
            }
            employeeRepository.save(emp);
            upserted++;
        }
        auditService.log("EMPLOYEE_SYNC", "Employee", "BATCH", Map.of("upserted", upserted));
        appMetadataService.touchLastIngest();
        dashboardCacheService.invalidateAll();
        return Map.of("upserted", upserted);
    }

    public long unresolvedErrorCount() {
        return errorRepository.countByResolvedFalse();
    }

    @Transactional
    public Map<String, Object> resolveError(Long id) {
        IngestionError err = errorRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Ingestion error not found"));
        err.setResolved(true);
        errorRepository.save(err);
        auditService.log("INGESTION_ERROR_RESOLVED", "IngestionError", String.valueOf(id), Map.of());
        return Map.of("id", id, "resolved", true);
    }

    @Transactional
    public Map<String, Object> replayError(Long id) {
        IngestionError err = errorRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Ingestion error not found"));
        if (err.getPayloadJson() == null || err.getPayloadJson().isBlank()) {
            throw new IllegalArgumentException("No stored payload to replay");
        }
        try {
            List<Map<String, Object>> records = objectMapper.readValue(
                    err.getPayloadJson(), new TypeReference<List<Map<String, Object>>>() {});
            Map<String, Object> result = dispatchIngest(err.getSourceType(), records);
            err.setResolved(true);
            errorRepository.save(err);
            auditService.log("INGESTION_ERROR_REPLAY", "IngestionError", String.valueOf(id),
                    Map.of("sourceType", err.getSourceType(), "result", result));
            result.put("replayed", true);
            result.put("errorId", id);
            return result;
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("Replay failed: " + e.getMessage());
        }
    }

    private Map<String, Object> dispatchIngest(String sourceType, List<Map<String, Object>> records) {
        if ("attendance".equals(sourceType)) return ingestAttendance(records);
        if ("assessment".equals(sourceType)) return ingestAssessments(records);
        if ("milestone".equals(sourceType)) return ingestMilestones(records);
        throw new IllegalArgumentException("Unsupported source type: " + sourceType);
    }

    private Employee resolveEmployee(String employeeNumber) {
        return employeeRepository.findByEmployeeNumber(employeeNumber)
                .orElseThrow(() -> new IllegalArgumentException("Unknown employee: " + employeeNumber));
    }

    private void logError(String source, String message, Map<String, Object> record) {
        IngestionError err = new IngestionError();
        err.setSourceType(source);
        err.setErrorMessage(message);
        err.setResolved(false);
        err.setCorrelationId(UUID.randomUUID().toString().substring(0, 8));
        if (record != null) {
            try {
                err.setPayloadJson(objectMapper.writeValueAsString(List.of(sanitizeRecord(record))));
            } catch (Exception ignored) {
                err.setPayloadJson("[]");
            }
        }
        errorRepository.save(err);
    }

    private Map<String, Object> sanitizeRecord(Map<String, Object> record) {
        Map<String, Object> copy = new LinkedHashMap<>(record);
        copy.remove("apiKey");
        copy.remove("password");
        return copy;
    }
}
