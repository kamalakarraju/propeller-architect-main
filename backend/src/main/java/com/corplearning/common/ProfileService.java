package com.corplearning.common;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ProfileService {

    private final EmployeeRepository employeeRepository;
    private final TrainingAttendanceRepository attendanceRepository;
    private final AssessmentScoreRepository assessmentRepository;
    private final CompetencyMilestoneRepository milestoneRepository;
    private final RoleCompetencyRequirementRepository requirementRepository;
    private final CompetencyRepository competencyRepository;
    private final EmployeeLearningProfileRepository profileRepository;
    private final ObjectMapper objectMapper;

    public ProfileService(EmployeeRepository employeeRepository,
                          TrainingAttendanceRepository attendanceRepository,
                          AssessmentScoreRepository assessmentRepository,
                          CompetencyMilestoneRepository milestoneRepository,
                          RoleCompetencyRequirementRepository requirementRepository,
                          CompetencyRepository competencyRepository,
                          EmployeeLearningProfileRepository profileRepository,
                          ObjectMapper objectMapper) {
        this.employeeRepository = employeeRepository;
        this.attendanceRepository = attendanceRepository;
        this.assessmentRepository = assessmentRepository;
        this.milestoneRepository = milestoneRepository;
        this.requirementRepository = requirementRepository;
        this.competencyRepository = competencyRepository;
        this.profileRepository = profileRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public EmployeeLearningProfile refreshProfile(Long employeeId) {
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new IllegalArgumentException("Employee not found: " + employeeId));

        LocalDate since30 = LocalDate.now().minusDays(30);
        LocalDate since60 = LocalDate.now().minusDays(60);
        List<TrainingAttendance> sessions30 = attendanceRepository.findByEmployeeIdAndSessionDateAfter(employeeId, since30);
        List<TrainingAttendance> sessions60 = attendanceRepository.findByEmployeeIdAndSessionDateAfter(employeeId, since60);

        BigDecimal attendancePct = pctPresent(sessions30, false);
        BigDecimal mandatoryPct = pctPresent(sessions30, true);
        BigDecimal attendanceTrend = attendanceTrendDecline(sessions60);

        List<AssessmentScore> scores = assessmentRepository.findByEmployeeIdOrderByAssessedAtDesc(employeeId);
        BigDecimal latestPct = scores.isEmpty() ? null
                : BigDecimal.valueOf(scores.get(0).percentage()).setScale(2, RoundingMode.HALF_UP);
        int consecutiveLow = countConsecutiveLow(scores, 60.0);
        BigDecimal scoreTrend = scoreTrendDecline(scores);

        Map<String, Object> competencyStatus = buildCompetencyStatus(employee, employeeId);

        EmployeeLearningProfile profile = profileRepository.findById(employeeId)
                .orElseGet(EmployeeLearningProfile::new);
        profile.setEmployeeId(employeeId);
        profile.setAttendancePct30d(attendancePct);
        profile.setAttendancePctMandatory(mandatoryPct);
        profile.setLatestAssessmentPct(latestPct);
        profile.setConsecutiveLowScores(consecutiveLow);
        profile.setScoreTrendDeclinePct(scoreTrend);
        profile.setAttendanceTrendDeclinePct(attendanceTrend);
        try {
            profile.setCompetencyStatusJson(objectMapper.writeValueAsString(competencyStatus));
        } catch (Exception e) {
            profile.setCompetencyStatusJson("{}");
        }
        profile.setCalculatedAt(Instant.now());
        return profileRepository.save(profile);
    }

    public Map<String, Object> getProfileView(Long employeeId) {
        return getProfileView(employeeId, null);
    }

    public Map<String, Object> getProfileView(Long employeeId, UserRole viewerRole) {
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new IllegalArgumentException("Employee not found"));
        EmployeeLearningProfile profile = profileRepository.findById(employeeId).orElse(null);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("employeeId", employee.getId());
        result.put("employeeNumber", employee.getEmployeeNumber());
        result.put("fullName", maskName(employee.getFullName(), viewerRole));
        result.put("department", employee.getDepartment());
        result.put("roleId", employee.getRoleId());
        result.put("status", employee.getStatus().name());
        if (viewerRole != UserRole.TRAINER) {
            result.put("contactEmail", employee.getContactEmail());
            result.put("contactPhone", employee.getContactPhone());
        } else {
            result.put("contactEmail", maskEmail(employee.getContactEmail()));
            result.put("contactPhone", maskPhone(employee.getContactPhone()));
            result.put("piiMasked", true);
        }
        if (profile != null) {
            result.put("attendancePct30d", profile.getAttendancePct30d());
            result.put("attendancePctMandatory", profile.getAttendancePctMandatory());
            result.put("latestAssessmentPct", profile.getLatestAssessmentPct());
            result.put("consecutiveLowScores", profile.getConsecutiveLowScores());
            result.put("scoreTrendDeclinePct", profile.getScoreTrendDeclinePct());
            result.put("attendanceTrendDeclinePct", profile.getAttendanceTrendDeclinePct());
            result.put("competencyStatus", parseJson(profile.getCompetencyStatusJson()));
            result.put("calculatedAt", profile.getCalculatedAt());
        }
        return result;
    }

    private static String maskName(String fullName, UserRole viewerRole) {
        if (viewerRole != UserRole.TRAINER || fullName == null || fullName.isBlank()) return fullName;
        String[] parts = fullName.trim().split("\\s+");
        if (parts.length == 1) return parts[0].charAt(0) + ".";
        return parts[0] + " " + parts[parts.length - 1].charAt(0) + ".";
    }

    private static String maskEmail(String email) {
        if (email == null || email.isBlank() || !email.contains("@")) return "—";
        int at = email.indexOf('@');
        return email.charAt(0) + "***" + email.substring(at);
    }

    private static String maskPhone(String phone) {
        if (phone == null || phone.isBlank()) return "—";
        if (phone.length() <= 4) return "***";
        return "***-" + phone.substring(phone.length() - 4);
    }

    public Map<String, Object> getLearningHistory(Long employeeId) {
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new IllegalArgumentException("Employee not found"));

        List<Map<String, Object>> attendance = attendanceRepository
                .findByEmployeeIdOrderBySessionDateDesc(employeeId).stream()
                .map(a -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("sessionId", a.getSessionId());
                    row.put("courseId", a.getCourseId());
                    row.put("sessionDate", a.getSessionDate());
                    row.put("status", a.getStatus());
                    row.put("mandatory", a.isMandatory());
                    return row;
                })
                .collect(Collectors.toList());

        List<Map<String, Object>> assessments = assessmentRepository
                .findByEmployeeIdOrderByAssessedAtDesc(employeeId).stream()
                .map(a -> {
                    double pct = a.percentage();
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("assessmentId", a.getAssessmentId());
                    row.put("assessedAt", a.getAssessedAt());
                    row.put("score", a.getScore());
                    row.put("maxScore", a.getMaxScore());
                    row.put("percentage", BigDecimal.valueOf(pct).setScale(1, RoundingMode.HALF_UP));
                    row.put("passThreshold", 60);
                    row.put("result", pct >= 60 ? "PASS" : "NEEDS_IMPROVEMENT");
                    if (a.getCompetencyId() != null) {
                        competencyRepository.findById(a.getCompetencyId()).ifPresent(c -> {
                            row.put("competencyCode", c.getCode());
                            row.put("competencyName", c.getName());
                        });
                    }
                    return row;
                })
                .collect(Collectors.toList());

        List<Map<String, Object>> milestones = milestoneRepository
                .findByEmployeeIdOrderByEffectiveDateDesc(employeeId).stream()
                .map(m -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("achievedLevel", m.getAchievedLevel());
                    row.put("effectiveDate", m.getEffectiveDate());
                    row.put("status", m.getStatus());
                    competencyRepository.findById(m.getCompetencyId()).ifPresent(c -> {
                        row.put("competencyCode", c.getCode());
                        row.put("competencyName", c.getName());
                        requirementRepository.findByRoleId(employee.getRoleId()).stream()
                                .filter(r -> r.getCompetencyId().equals(c.getId()))
                                .findFirst()
                                .ifPresent(req -> {
                                    row.put("requiredLevel", req.getRequiredLevel());
                                    row.put("targetDate", req.getTargetDate());
                                    row.put("gap", Math.max(0, req.getRequiredLevel() - m.getAchievedLevel()));
                                });
                    });
                    return row;
                })
                .collect(Collectors.toList());

        Map<String, Object> history = new LinkedHashMap<>();
        history.put("employeeNumber", employee.getEmployeeNumber());
        history.put("fullName", employee.getFullName());
        history.put("department", employee.getDepartment());
        history.put("roleId", employee.getRoleId());
        history.put("attendance", attendance);
        history.put("assessments", assessments);
        history.put("milestones", milestones);
        history.put("clarificationNotes", Map.of(
                "assessmentPassThreshold", 60,
                "attendanceMandatoryThreshold", 75,
                "howToDispute", "Contact your assigned trainer with the Assessment ID and date. "
                        + "Include any supporting evidence (completion certificates, system screenshots). "
                        + "Requests are reviewed within 5 business days."
        ));
        return history;
    }

    public ProfileMetrics metricsFor(Long employeeId) {
        EmployeeLearningProfile p = profileRepository.findById(employeeId).orElse(null);
        if (p == null) {
            p = refreshProfile(employeeId);
        }
        return new ProfileMetrics(
                p.getAttendancePct30d() != null ? p.getAttendancePct30d().doubleValue() : 100.0,
                p.getAttendancePctMandatory() != null ? p.getAttendancePctMandatory().doubleValue() : 100.0,
                p.getLatestAssessmentPct() != null ? p.getLatestAssessmentPct().doubleValue() : 100.0,
                p.getConsecutiveLowScores() != null ? p.getConsecutiveLowScores() : 0,
                hasMilestoneGap(employeeId),
                maxCompetencyLevelGap(employeeId),
                p.getScoreTrendDeclinePct() != null ? p.getScoreTrendDeclinePct().doubleValue() : 0.0,
                p.getAttendanceTrendDeclinePct() != null ? p.getAttendanceTrendDeclinePct().doubleValue() : 0.0
        );
    }

    private boolean hasMilestoneGap(Long employeeId) {
        Employee e = employeeRepository.findById(employeeId).orElse(null);
        if (e == null) return false;
        for (RoleCompetencyRequirement req : requirementRepository.findByRoleId(e.getRoleId())) {
            if (req.getTargetDate() != null && LocalDate.now().isAfter(req.getTargetDate())) {
                int achieved = latestLevel(employeeId, req.getCompetencyId());
                if (achieved < req.getRequiredLevel()) return true;
            }
        }
        return false;
    }

    private int maxCompetencyLevelGap(Long employeeId) {
        Employee e = employeeRepository.findById(employeeId).orElse(null);
        if (e == null) return 0;
        int maxGap = 0;
        for (RoleCompetencyRequirement req : requirementRepository.findByRoleId(e.getRoleId())) {
            int achieved = latestLevel(employeeId, req.getCompetencyId());
            maxGap = Math.max(maxGap, Math.max(0, req.getRequiredLevel() - achieved));
        }
        return maxGap;
    }

    private int latestLevel(Long employeeId, Long competencyId) {
        return milestoneRepository.findByEmployeeIdOrderByEffectiveDateDesc(employeeId).stream()
                .filter(m -> m.getCompetencyId().equals(competencyId))
                .mapToInt(CompetencyMilestone::getAchievedLevel)
                .findFirst().orElse(0);
    }

    private Map<String, Object> buildCompetencyStatus(Employee employee, Long employeeId) {
        Map<String, Object> status = new LinkedHashMap<>();
        for (RoleCompetencyRequirement req : requirementRepository.findByRoleId(employee.getRoleId())) {
            competencyRepository.findById(req.getCompetencyId()).ifPresent(c -> {
                int achieved = latestLevel(employeeId, c.getId());
                Map<String, Object> entry = new LinkedHashMap<>();
                entry.put("competencyCode", c.getCode());
                entry.put("requiredLevel", req.getRequiredLevel());
                entry.put("achievedLevel", achieved);
                entry.put("targetDate", req.getTargetDate());
                entry.put("gap", Math.max(0, req.getRequiredLevel() - achieved));
                status.put(c.getCode(), entry);
            });
        }
        return status;
    }

    private BigDecimal pctPresent(List<TrainingAttendance> sessions, boolean mandatoryOnly) {
        List<TrainingAttendance> filtered = mandatoryOnly
                ? sessions.stream().filter(TrainingAttendance::isMandatory).collect(Collectors.toList())
                : sessions;
        if (filtered.isEmpty()) return BigDecimal.valueOf(100);
        long present = filtered.stream().filter(s -> "PRESENT".equalsIgnoreCase(s.getStatus())).count();
        return BigDecimal.valueOf(present * 100.0 / filtered.size()).setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal attendanceTrendDecline(List<TrainingAttendance> sessions60) {
        LocalDate now = LocalDate.now();
        LocalDate mid = now.minusDays(30);
        List<TrainingAttendance> recent = sessions60.stream()
                .filter(s -> !s.getSessionDate().isBefore(mid))
                .collect(Collectors.toList());
        List<TrainingAttendance> prior = sessions60.stream()
                .filter(s -> s.getSessionDate().isBefore(mid))
                .collect(Collectors.toList());
        double recentPct = pctPresent(recent, true).doubleValue();
        double priorPct = prior.isEmpty() ? recentPct : pctPresent(prior, true).doubleValue();
        double decline = priorPct - recentPct;
        return BigDecimal.valueOf(Math.max(0, decline)).setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal scoreTrendDecline(List<AssessmentScore> scores) {
        LocalDate cutoff = LocalDate.now().minusDays(60);
        List<AssessmentScore> recent = scores.stream()
                .filter(s -> !s.getAssessedAt().isBefore(cutoff))
                .collect(Collectors.toList());
        List<AssessmentScore> older = scores.stream()
                .filter(s -> s.getAssessedAt().isBefore(cutoff))
                .collect(Collectors.toList());
        if (recent.isEmpty() || older.isEmpty()) return BigDecimal.ZERO;
        double recentAvg = recent.stream().mapToDouble(AssessmentScore::percentage).average().orElse(100);
        double olderAvg = older.stream().mapToDouble(AssessmentScore::percentage).average().orElse(recentAvg);
        double decline = olderAvg - recentAvg;
        return BigDecimal.valueOf(Math.max(0, decline)).setScale(2, RoundingMode.HALF_UP);
    }

    private int countConsecutiveLow(List<AssessmentScore> scores, double threshold) {
        int count = 0;
        for (AssessmentScore s : scores) {
            if (s.percentage() < threshold) count++;
            else break;
        }
        return count;
    }

    private Object parseJson(String json) {
        try {
            return objectMapper.readValue(json, Object.class);
        } catch (Exception e) {
            return Map.of();
        }
    }

    public static final class ProfileMetrics {
        private final double attendancePct30d;
        private final double attendancePctMandatory;
        private final double latestAssessmentPct;
        private final int consecutiveLowScores;
        private final boolean milestoneGap;
        private final int competencyLevelGap;
        private final double scoreTrendDecline;
        private final double attendanceTrendDecline;

        public ProfileMetrics(double attendancePct30d, double attendancePctMandatory,
                              double latestAssessmentPct, int consecutiveLowScores, boolean milestoneGap,
                              int competencyLevelGap, double scoreTrendDecline, double attendanceTrendDecline) {
            this.attendancePct30d = attendancePct30d;
            this.attendancePctMandatory = attendancePctMandatory;
            this.latestAssessmentPct = latestAssessmentPct;
            this.consecutiveLowScores = consecutiveLowScores;
            this.milestoneGap = milestoneGap;
            this.competencyLevelGap = competencyLevelGap;
            this.scoreTrendDecline = scoreTrendDecline;
            this.attendanceTrendDecline = attendanceTrendDecline;
        }

        public double getAttendancePct30d() { return attendancePct30d; }
        public double getAttendancePctMandatory() { return attendancePctMandatory; }
        public double getLatestAssessmentPct() { return latestAssessmentPct; }
        public int getConsecutiveLowScores() { return consecutiveLowScores; }
        public boolean isMilestoneGap() { return milestoneGap; }
        public int getCompetencyLevelGap() { return competencyLevelGap; }
        public double getScoreTrendDecline() { return scoreTrendDecline; }
        public double getAttendanceTrendDecline() { return attendanceTrendDecline; }
    }
}
