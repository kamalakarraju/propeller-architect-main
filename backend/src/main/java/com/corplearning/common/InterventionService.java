package com.corplearning.common;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

@Service
public class InterventionService {

    private final InterventionRepository interventionRepository;
    private final InterventionOutcomeRepository outcomeRepository;
    private final EmployeeRepository employeeRepository;
    private final ProfileService profileService;
    private final AuditService auditService;
    private final NotificationService notificationService;
    private final RiskEvaluationService riskEvaluationService;
    private final AtRiskClassificationRepository classificationRepository;

    public InterventionService(InterventionRepository interventionRepository,
                               InterventionOutcomeRepository outcomeRepository,
                               EmployeeRepository employeeRepository,
                               ProfileService profileService,
                               AuditService auditService,
                               NotificationService notificationService,
                               RiskEvaluationService riskEvaluationService,
                               AtRiskClassificationRepository classificationRepository) {
        this.interventionRepository = interventionRepository;
        this.outcomeRepository = outcomeRepository;
        this.employeeRepository = employeeRepository;
        this.profileService = profileService;
        this.auditService = auditService;
        this.notificationService = notificationService;
        this.riskEvaluationService = riskEvaluationService;
        this.classificationRepository = classificationRepository;
    }

    public InterventionEntity assign(Long employeeId, String type, String assignee,
                                     LocalDate scheduledDate, Long riskAssessmentId, String notes,
                                     boolean requireApproval) {
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new IllegalArgumentException("Employee not found"));
        if (employee.getStatus() == EmployeeStatus.TERMINATED) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Cannot assign intervention to terminated employee");
        }
        ProfileService.ProfileMetrics pre = profileService.metricsFor(employeeId);
        InterventionEntity i = new InterventionEntity();
        i.setEmployeeId(employeeId);
        i.setType(type);
        i.setAssignee(assignee);
        i.setScheduledDate(scheduledDate);
        i.setRiskAssessmentId(riskAssessmentId);
        i.setStatus(requireApproval ? "PENDING_APPROVAL" : "ASSIGNED");
        i.setNotes(notes);
        i.setPreAttendancePct(BigDecimal.valueOf(pre.getAttendancePctMandatory()).setScale(2, RoundingMode.HALF_UP));
        i.setPreAssessmentPct(BigDecimal.valueOf(pre.getLatestAssessmentPct()).setScale(2, RoundingMode.HALF_UP));
        InterventionEntity saved = interventionRepository.save(i);
        auditService.log("INTERVENTION_ASSIGNED", "Intervention", String.valueOf(saved.getId()),
                Map.of("employeeId", employeeId, "type", type, "status", saved.getStatus()));
        if (requireApproval) {
            notificationService.notifyRole(UserRole.LND_ADMIN, "INTERVENTION_PENDING_APPROVAL",
                    "Intervention pending approval",
                    type + " for " + employee.getFullName() + " requires L&D approval.",
                    "Intervention", String.valueOf(saved.getId()));
        } else {
            notificationService.notifyRole(UserRole.TRAINER, "INTERVENTION_ASSIGNED",
                    "New intervention assigned",
                    type + " scheduled for " + employee.getFullName() + ".",
                    "Intervention", String.valueOf(saved.getId()));
        }
        return saved;
    }

    @Transactional
    public InterventionEntity approve(Long id) {
        InterventionEntity i = interventionRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Intervention not found"));
        if (!"PENDING_APPROVAL".equals(i.getStatus())) {
            throw new IllegalStateException("Intervention is not pending approval");
        }
        i.setStatus("ASSIGNED");
        InterventionEntity saved = interventionRepository.save(i);
        auditService.log("INTERVENTION_APPROVED", "Intervention", String.valueOf(id), Map.of());
        notificationService.notifyRole(UserRole.TRAINER, "INTERVENTION_APPROVED",
                "Intervention approved",
                "Intervention #" + id + " is approved and ready to start.",
                "Intervention", String.valueOf(id));
        employeeRepository.findById(i.getEmployeeId()).ifPresent(e ->
                notificationService.notifyRole(UserRole.EMPLOYEE, "INTERVENTION_SCHEDULED",
                        "Learning support scheduled",
                        "A " + i.getType() + " intervention has been scheduled for you.",
                        "Intervention", String.valueOf(id)));
        return saved;
    }

    public InterventionEntity updateStatus(Long id, String status, String notes) {
        InterventionEntity i = interventionRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Intervention not found"));
        i.setStatus(status);
        if (notes != null) i.setNotes(notes);
        return interventionRepository.save(i);
    }

    @Transactional
    public InterventionOutcomeEntity recordOutcome(Long interventionId, String outcome, String summary) {
        InterventionEntity i = interventionRepository.findById(interventionId)
                .orElseThrow(() -> new IllegalArgumentException("Intervention not found"));
        String preRisk = classificationRepository.findById(i.getEmployeeId())
                .map(AtRiskClassification::getRiskLevel).orElse("NONE");
        profileService.refreshProfile(i.getEmployeeId());
        ProfileService.ProfileMetrics post = profileService.metricsFor(i.getEmployeeId());
        String postRisk = riskEvaluationService.evaluateEmployee(i.getEmployeeId());
        String effectiveness = computeEffectiveness(i, post, preRisk, postRisk);
        i.setStatus("COMPLETED");
        interventionRepository.save(i);
        InterventionOutcomeEntity o = new InterventionOutcomeEntity();
        o.setInterventionId(interventionId);
        o.setOutcome(outcome);
        o.setSummary(summary);
        o.setEffectiveness(effectiveness);
        o.setPostRiskLevel(postRisk);
        InterventionOutcomeEntity saved = outcomeRepository.save(o);
        auditService.log("INTERVENTION_OUTCOME", "Intervention", String.valueOf(interventionId),
                Map.of("effectiveness", effectiveness, "outcome", outcome, "preRisk", preRisk, "postRisk", postRisk));
        notificationService.notifyRole(UserRole.LND_ADMIN, "INTERVENTION_OUTCOME",
                "Intervention completed",
                "Intervention #" + interventionId + " outcome: " + effectiveness + " (risk " + preRisk + " → " + postRisk + ")",
                "Intervention", String.valueOf(interventionId));
        return saved;
    }

    private String computeEffectiveness(InterventionEntity i, ProfileService.ProfileMetrics post,
                                        String preRisk, String postRisk) {
        if (preRisk != null && postRisk != null && !preRisk.equals(postRisk)) {
            int preRank = riskRank(preRisk);
            int postRank = riskRank(postRisk);
            if (postRank < preRank) return "IMPROVED";
            if (postRank > preRank) return "DECLINED";
        }
        if (i.getPreAttendancePct() == null || i.getPreAssessmentPct() == null) {
            return "PENDING_REEVALUATION";
        }
        double preAtt = i.getPreAttendancePct().doubleValue();
        double preScr = i.getPreAssessmentPct().doubleValue();
        double postAtt = post.getAttendancePctMandatory();
        double postScr = post.getLatestAssessmentPct();
        boolean attImproved = postAtt > preAtt + 2;
        boolean scrImproved = postScr > preScr + 5;
        if (attImproved || scrImproved) return "IMPROVED";
        if (postAtt < preAtt - 2 || postScr < preScr - 5) return "DECLINED";
        return "NO_CHANGE";
    }

    private int riskRank(String level) {
        if ("CRITICAL".equals(level)) return 4;
        if ("HIGH".equals(level)) return 3;
        if ("MEDIUM".equals(level)) return 2;
        if ("LOW".equals(level)) return 1;
        return 0;
    }

    public Map<String, Object> effectivenessSummary() {
        Map<String, Long> byType = new LinkedHashMap<>();
        Map<String, Long> byOutcome = new LinkedHashMap<>();
        long improved = 0;
        long total = 0;
        for (InterventionEntity i : interventionRepository.findAll()) {
            byType.merge(i.getType(), 1L, Long::sum);
            outcomeRepository.findByInterventionId(i.getId()).ifPresent(o -> {
                byOutcome.merge(o.getEffectiveness() != null ? o.getEffectiveness() : "UNKNOWN", 1L, Long::sum);
            });
        }
        for (InterventionOutcomeEntity o : outcomeRepository.findAll()) {
            total++;
            if ("IMPROVED".equals(o.getEffectiveness())) improved++;
        }
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("totalOutcomes", total);
        summary.put("improvedCount", improved);
        summary.put("improvedRatePct", total == 0 ? 0 : Math.round(improved * 100.0 / total));
        summary.put("byType", byType);
        summary.put("byEffectiveness", byOutcome);
        return summary;
    }

    public List<Map<String, Object>> listByEmployee(Long employeeId) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (InterventionEntity i : interventionRepository.findByEmployeeId(employeeId)) {
            list.add(toMap(i));
        }
        return list;
    }

    public List<Map<String, Object>> listAll() {
        List<Map<String, Object>> list = new ArrayList<>();
        for (InterventionEntity i : interventionRepository.findAll()) {
            employeeRepository.findById(i.getEmployeeId()).ifPresent(e -> {
                if (e.getStatus() != EmployeeStatus.ACTIVE && "COMPLETED".equals(i.getStatus())) {
                    // keep completed history
                } else if (e.getStatus() != EmployeeStatus.ACTIVE) {
                    return;
                }
                Map<String, Object> m = toMap(i);
                m.put("employeeNumber", e.getEmployeeNumber());
                m.put("fullName", e.getFullName());
                m.put("department", e.getDepartment());
                list.add(m);
            });
        }
        return list;
    }

    private Map<String, Object> toMap(InterventionEntity i) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", i.getId());
        m.put("employeeId", i.getEmployeeId());
        m.put("type", i.getType());
        m.put("assignee", i.getAssignee());
        m.put("scheduledDate", i.getScheduledDate());
        m.put("status", i.getStatus());
        m.put("notes", i.getNotes());
        m.put("preAttendancePct", i.getPreAttendancePct());
        m.put("preAssessmentPct", i.getPreAssessmentPct());
        outcomeRepository.findByInterventionId(i.getId()).ifPresent(o -> {
            m.put("outcome", o.getOutcome());
            m.put("effectiveness", o.getEffectiveness());
            m.put("postRiskLevel", o.getPostRiskLevel());
        });
        return m;
    }
}
