package com.corplearning.common;


import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Timer;

@Service
class RiskEvaluationService {

    private static final Logger log = LoggerFactory.getLogger(RiskEvaluationService.class);

    private final EmployeeRepository employeeRepository;
    private final RiskRuleRepository ruleRepository;
    private final RiskAssessmentRepository assessmentRepository;
    private final AtRiskClassificationRepository classificationRepository;
    private final ProfileService profileService;
    private final RuleEvaluator ruleEvaluator;
    private final ObjectMapper objectMapper;
    private final AuditService auditService;
    private final NotificationService notificationService;
    private final DashboardCacheService dashboardCacheService;
    private final Timer riskBatchDuration;
    private final Counter riskAtRiskCount;

    @Value("${corp-learning.batch-risk.enabled:false}")
    private boolean batchRiskEnabled;

    @Value("${corp-learning.batch-risk.chunk-size:100}")
    private int batchChunkSize;

    public RiskEvaluationService(EmployeeRepository employeeRepository,
                                 RiskRuleRepository ruleRepository,
                                 RiskAssessmentRepository assessmentRepository,
                                 AtRiskClassificationRepository classificationRepository,
                                 ProfileService profileService,
                                 RuleEvaluator ruleEvaluator,
                                 ObjectMapper objectMapper,
                                 AuditService auditService,
                                 NotificationService notificationService,
                                 DashboardCacheService dashboardCacheService,
                                 Timer riskBatchDuration,
                                 Counter riskAtRiskCount) {
        this.employeeRepository = employeeRepository;
        this.ruleRepository = ruleRepository;
        this.assessmentRepository = assessmentRepository;
        this.classificationRepository = classificationRepository;
        this.profileService = profileService;
        this.ruleEvaluator = ruleEvaluator;
        this.objectMapper = objectMapper;
        this.auditService = auditService;
        this.notificationService = notificationService;
        this.dashboardCacheService = dashboardCacheService;
        this.riskBatchDuration = riskBatchDuration;
        this.riskAtRiskCount = riskAtRiskCount;
    }

    @Transactional
    public Map<String, Object> evaluateAll() {
        return riskBatchDuration.record(() -> {
            List<RiskRuleEntity> activeRules = ruleRepository.findByStatus("ACTIVE");
            List<Employee> active = employeeRepository.findByStatus(EmployeeStatus.ACTIVE);
            int assessed = 0;
            int flagged = 0;
            if (batchRiskEnabled) {
                for (int i = 0; i < active.size(); i += batchChunkSize) {
                    List<Employee> chunk = active.subList(i, Math.min(i + batchChunkSize, active.size()));
                    for (Employee employee : chunk) {
                        evaluateEmployee(employee.getId(), activeRules, true);
                        assessed++;
                        if (isAtRisk(employee.getId())) flagged++;
                    }
                }
            } else {
                for (Employee employee : active) {
                    evaluateEmployee(employee.getId(), activeRules, true);
                    assessed++;
                    if (isAtRisk(employee.getId())) flagged++;
                }
            }
            clearTerminatedFromAtRisk();
            auditService.log("RISK_EVALUATION_BATCH", "RiskRun", "ALL",
                    Map.of("employeesEvaluated", assessed, "atRiskCount", flagged));
            notificationService.notifyAtRiskBatch(flagged);
            dashboardCacheService.invalidateAll();
            riskAtRiskCount.increment(flagged);
            log.info("Risk batch complete employees={} atRisk={}", assessed, flagged);
            return Map.of("employeesEvaluated", assessed, "atRiskCount", flagged, "rulesApplied", activeRules.size());
        });
    }

    @Transactional
    public String evaluateEmployee(Long employeeId) {
        List<RiskRuleEntity> activeRules = ruleRepository.findByStatus("ACTIVE");
        employeeRepository.findById(employeeId).ifPresent(e -> {
            if (e.getStatus() != EmployeeStatus.ACTIVE) {
                clearAtRisk(employeeId);
            } else {
                evaluateEmployee(employeeId, activeRules, true);
            }
        });
        dashboardCacheService.invalidateAll();
        return classificationRepository.findById(employeeId)
                .map(AtRiskClassification::getRiskLevel)
                .orElse("NONE");
    }

    private boolean isAtRisk(Long employeeId) {
        return classificationRepository.findById(employeeId)
                .map(c -> !"NONE".equals(c.getRiskLevel()))
                .orElse(false);
    }

    private void clearTerminatedFromAtRisk() {
        for (Employee e : employeeRepository.findByStatus(EmployeeStatus.TERMINATED)) {
            clearAtRisk(e.getId());
        }
    }

    private void clearAtRisk(Long employeeId) {
        AtRiskClassification c = classificationRepository.findById(employeeId).orElseGet(AtRiskClassification::new);
        c.setEmployeeId(employeeId);
        c.setRiskLevel("NONE");
        c.setRuleIdsJson("[]");
        c.setRecommendedActionsJson("{}");
        c.setEvaluatedAt(Instant.now());
        classificationRepository.save(c);
    }

    @Transactional
    public List<Map<String, Object>> dryRun(String ruleDefinitionJson, List<Long> employeeIds) {
        RiskRuleEntity temp = new RiskRuleEntity();
        temp.setRuleId("DRY-RUN");
        temp.setVersion(0);
        temp.setSeverity(extractSeverity(ruleDefinitionJson));
        temp.setDefinitionJson(ruleDefinitionJson);
        List<Map<String, Object>> results = new ArrayList<>();
        for (Long id : employeeIds) {
            Optional<Employee> emp = employeeRepository.findById(id);
            if (emp.isEmpty() || emp.get().getStatus() != EmployeeStatus.ACTIVE) continue;
            if (!isRuleApplicable(temp, emp.get())) continue;
            ProfileService.ProfileMetrics metrics = profileService.metricsFor(id);
            Optional<Map<String, Object>> fire = ruleEvaluator.evaluate(temp, metrics);
            fire.ifPresent(evidence -> results.add(Map.of(
                    "employeeId", id,
                    "wouldFire", true,
                    "evidence", evidence
            )));
        }
        return results;
    }

    private void evaluateEmployee(Long employeeId, List<RiskRuleEntity> rules, boolean persist) {
        Optional<Employee> employeeOpt = employeeRepository.findById(employeeId);
        if (employeeOpt.isEmpty() || employeeOpt.get().getStatus() != EmployeeStatus.ACTIVE) {
            if (persist) clearAtRisk(employeeId);
            return;
        }
        Employee employee = employeeOpt.get();
        ProfileService.ProfileMetrics metrics = profileService.metricsFor(employeeId);
        List<String> firedRules = new ArrayList<>();
        Set<String> alerts = new LinkedHashSet<>();
        Set<String> interventions = new LinkedHashSet<>();
        RiskLevel maxLevel = RiskLevel.NONE;

        for (RiskRuleEntity rule : rules) {
            if (!isRuleApplicable(rule, employee)) continue;
            Optional<Map<String, Object>> evidence = ruleEvaluator.evaluate(rule, metrics);
            if (evidence.isPresent()) {
                firedRules.add(rule.getRuleId());
                RiskLevel level = RiskLevel.fromSeverity(rule.getSeverity());
                maxLevel = RiskLevel.max(maxLevel, level);
                @SuppressWarnings("unchecked")
                List<String> ruleAlerts = (List<String>) evidence.get().getOrDefault("alerts", List.of());
                @SuppressWarnings("unchecked")
                List<String> ruleInterventions = (List<String>) evidence.get().getOrDefault("recommendedInterventions", List.of());
                alerts.addAll(ruleAlerts);
                interventions.addAll(ruleInterventions);
                if (persist) {
                    RiskAssessmentEntity ra = new RiskAssessmentEntity();
                    ra.setEmployeeId(employeeId);
                    ra.setRuleId(rule.getRuleId());
                    ra.setRuleVersion(rule.getVersion());
                    ra.setSeverity(rule.getSeverity());
                    try {
                        ra.setEvidenceJson(objectMapper.writeValueAsString(evidence.get()));
                    } catch (Exception ignored) {}
                    ra.setEvaluatedAt(Instant.now());
                    assessmentRepository.save(ra);
                }
            }
        }

        if (persist) {
            AtRiskClassification c = classificationRepository.findById(employeeId)
                    .orElseGet(AtRiskClassification::new);
            c.setEmployeeId(employeeId);
            c.setRiskLevel(maxLevel.name());
            try {
                c.setRuleIdsJson(objectMapper.writeValueAsString(firedRules));
                Map<String, Object> actions = new LinkedHashMap<>();
                actions.put("alerts", new ArrayList<>(alerts));
                actions.put("recommendedInterventions", new ArrayList<>(interventions));
                c.setRecommendedActionsJson(objectMapper.writeValueAsString(actions));
            } catch (Exception e) {
                c.setRuleIdsJson("[]");
            }
            c.setEvaluatedAt(Instant.now());
            classificationRepository.save(c);
        }
    }

    public List<Map<String, Object>> listAtRisk() {
        return listAtRisk(null);
    }

    public List<Map<String, Object>> listAtRisk(String departmentFilter) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (AtRiskClassification c : classificationRepository.findByRiskLevelNot("NONE")) {
            employeeRepository.findById(c.getEmployeeId()).ifPresent(e -> {
                if (e.getStatus() != EmployeeStatus.ACTIVE) return;
                if (departmentFilter != null && !departmentFilter.isBlank()
                        && !departmentFilter.equalsIgnoreCase(e.getDepartment())) {
                    return;
                }
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("employeeId", e.getId());
                row.put("employeeNumber", e.getEmployeeNumber());
                row.put("fullName", e.getFullName());
                row.put("department", e.getDepartment());
                row.put("riskLevel", c.getRiskLevel());
                row.put("ruleIds", c.getRuleIdsJson());
                row.put("recommendedActions", parseJsonMap(c.getRecommendedActionsJson()));
                row.put("evaluatedAt", c.getEvaluatedAt());
                list.add(row);
            });
        }
        list.sort((a, b) -> Integer.compare(rank((String) b.get("riskLevel")), rank((String) a.get("riskLevel"))));
        return list;
    }

    private Object parseJsonMap(String json) {
        if (json == null || json.isBlank()) return Map.of();
        try {
            return objectMapper.readValue(json, Object.class);
        } catch (Exception e) {
            return Map.of();
        }
    }

    private int rank(String level) {
        if ("CRITICAL".equals(level)) return 4;
        if ("HIGH".equals(level)) return 3;
        if ("MEDIUM".equals(level)) return 2;
        if ("LOW".equals(level)) return 1;
        return 0;
    }

    private String extractSeverity(String json) {
        try {
            JsonNode node = objectMapper.readTree(json);
            return node.has("severity") ? node.get("severity").asText("MEDIUM") : "MEDIUM";
        } catch (Exception e) {
            return "MEDIUM";
        }
    }

    private boolean isRuleApplicable(RiskRuleEntity rule, Employee employee) {
        try {
            JsonNode root = objectMapper.readTree(rule.getDefinitionJson());
            if (!root.has("applicableTo")) return true;
            JsonNode at = root.get("applicableTo");
            if (at.has("roles")) {
                boolean roleMatch = false;
                for (JsonNode r : at.get("roles")) {
                    if (r.asText().equalsIgnoreCase(employee.getRoleId())) {
                        roleMatch = true;
                        break;
                    }
                }
                if (!roleMatch) return false;
            }
            if (at.has("departments")) {
                boolean deptMatch = false;
                for (JsonNode d : at.get("departments")) {
                    if (d.asText().equalsIgnoreCase(employee.getDepartment())) {
                        deptMatch = true;
                        break;
                    }
                }
                if (!deptMatch) return false;
            }
            return true;
        } catch (Exception e) {
            return true;
        }
    }
}

@Service
class RuleEvaluator {

    private final ObjectMapper objectMapper;

    RuleEvaluator(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    Optional<Map<String, Object>> evaluate(RiskRuleEntity rule, ProfileService.ProfileMetrics metrics) {
        try {
            JsonNode root = objectMapper.readTree(rule.getDefinitionJson());
            JsonNode conditions = root.has("conditions") ? root.get("conditions") : root;
            boolean result = evaluateNode(conditions, metrics);
            if (result) {
                Map<String, Object> evidence = new LinkedHashMap<>();
                evidence.put("ruleId", rule.getRuleId());
                evidence.put("attendancePct30d", metrics.getAttendancePct30d());
                evidence.put("attendancePctMandatory", metrics.getAttendancePctMandatory());
                evidence.put("latestAssessmentPct", metrics.getLatestAssessmentPct());
                evidence.put("consecutiveLowScores", metrics.getConsecutiveLowScores());
                evidence.put("milestoneGap", metrics.isMilestoneGap());
                evidence.put("competencyLevelGap", metrics.getCompetencyLevelGap());
                evidence.put("scoreTrendDecline", metrics.getScoreTrendDecline());
                evidence.put("attendanceTrendDecline", metrics.getAttendanceTrendDecline());
                extractActions(root, evidence);
                return Optional.of(evidence);
            }
        } catch (Exception ignored) {}
        return Optional.empty();
    }

    private void extractActions(JsonNode root, Map<String, Object> evidence) {
        List<String> alerts = new ArrayList<>();
        List<String> interventions = new ArrayList<>();
        if (root.has("actions")) {
            JsonNode actions = root.get("actions");
            if (actions.has("alert")) {
                actions.get("alert").forEach(n -> alerts.add(n.asText()));
            }
            if (actions.has("intervention")) {
                actions.get("intervention").forEach(n -> interventions.add(n.asText()));
            }
        }
        evidence.put("alerts", alerts);
        evidence.put("recommendedInterventions", interventions);
    }

    private boolean evaluateNode(JsonNode node, ProfileService.ProfileMetrics metrics) {
        if (node.has("operator") && node.has("criteria")) {
            String op = node.get("operator").asText("AND");
            boolean and = "AND".equalsIgnoreCase(op);
            boolean result = and;
            for (JsonNode criterion : node.get("criteria")) {
                boolean r;
                if (criterion.has("operator") && criterion.has("criteria") && !criterion.has("metric")) {
                    r = evaluateNode(criterion, metrics);
                } else if (criterion.has("metric")) {
                    r = evaluateCriterion(criterion, metrics);
                } else {
                    r = evaluateNode(criterion, metrics);
                }
                if (and) result = result && r;
                else result = result || r;
            }
            return result;
        }
        return evaluateCriterion(node, metrics);
    }

    private boolean evaluateCriterion(JsonNode c, ProfileService.ProfileMetrics metrics) {
        String metric = c.get("metric").asText();
        String operator = c.get("operator").asText();
        double value = c.get("value").asDouble();
        double actual;
        switch (metric) {
            case "attendance_percentage":
                actual = "mandatory_courses".equals(c.path("scope").asText())
                        ? metrics.getAttendancePctMandatory() : metrics.getAttendancePct30d();
                break;
            case "latest_assessment_percentage":
                actual = metrics.getLatestAssessmentPct();
                break;
            case "consecutive_low_assessments":
                actual = metrics.getConsecutiveLowScores();
                break;
            case "competency_milestone_gap":
                actual = metrics.isMilestoneGap() ? 1 : 0;
                break;
            case "competency_level_gap":
                actual = metrics.getCompetencyLevelGap();
                break;
            case "score_trend_decline":
                actual = metrics.getScoreTrendDecline();
                break;
            case "attendance_trend_decline":
                actual = metrics.getAttendanceTrendDecline();
                break;
            default:
                actual = 0;
        }
        switch (operator) {
            case "less_than": return actual < value;
            case "less_or_equal": return actual <= value;
            case "greater_than": return actual > value;
            case "equals": return actual == value;
            default: return false;
        }
    }
}

@Service
class RiskRuleService {

    private final RiskRuleRepository ruleRepository;
    private final AuditService auditService;
    private final RiskRuleSchemaValidator schemaValidator;
    private final ObjectMapper objectMapper;

    RiskRuleService(RiskRuleRepository ruleRepository, AuditService auditService,
                    RiskRuleSchemaValidator schemaValidator, ObjectMapper objectMapper) {
        this.ruleRepository = ruleRepository;
        this.auditService = auditService;
        this.schemaValidator = schemaValidator;
        this.objectMapper = objectMapper;
    }

    public RiskRuleEntity saveDraft(String ruleId, String name, String severity, String definitionJson) {
        schemaValidator.validate(definitionJson);
        int version = ruleRepository.findTopByRuleIdOrderByVersionDesc(ruleId)
                .map(r -> r.getVersion() + 1).orElse(1);
        RiskRuleEntity rule = new RiskRuleEntity();
        rule.setRuleId(ruleId);
        rule.setVersion(version);
        rule.setName(name);
        rule.setSeverity(severity);
        rule.setStatus("DRAFT");
        rule.setDefinitionJson(definitionJson);
        return ruleRepository.save(rule);
    }

    @Transactional
    public RiskRuleEntity activate(Long id) {
        RiskRuleEntity rule = ruleRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Rule not found"));
        ruleRepository.findByStatus("ACTIVE").stream()
                .filter(r -> r.getRuleId().equals(rule.getRuleId()))
                .forEach(r -> { r.setStatus("ARCHIVED"); ruleRepository.save(r); });
        rule.setStatus("ACTIVE");
        rule.setActivatedAt(Instant.now());
        RiskRuleEntity saved = ruleRepository.save(rule);
        auditService.log("RULE_ACTIVATED", "RiskRule", rule.getRuleId(),
                Map.of("version", rule.getVersion(), "name", rule.getName()));
        return saved;
    }

    public List<RiskRuleEntity> listAll() {
        return ruleRepository.findAll();
    }

    @Transactional
    public RiskRuleEntity updateRule(Long id, Map<String, String> body) {
        RiskRuleEntity existing = ruleRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Rule not found"));

        String name = body.getOrDefault("name", existing.getName());
        String severity = body.getOrDefault("severity", existing.getSeverity());
        String definitionJson = body.get("definitionJson");
        if (definitionJson == null || definitionJson.isBlank()) {
            if (body.get("metric") != null && body.get("operator") != null && body.get("value") != null) {
                definitionJson = RuleDefinitionBuilder.build(
                        body.getOrDefault("ruleId", existing.getRuleId()),
                        severity,
                        body.get("metric"),
                        body.get("operator"),
                        Double.parseDouble(body.get("value")),
                        body.get("scope"),
                        body.getOrDefault("alertRole", "ld_admin"),
                        body.getOrDefault("interventionType", "remedial_training")
                );
            } else {
                definitionJson = existing.getDefinitionJson();
            }
        }
        schemaValidator.validate(definitionJson);

        if ("DRAFT".equals(existing.getStatus())) {
            existing.setName(name);
            existing.setSeverity(severity);
            existing.setDefinitionJson(definitionJson);
            RiskRuleEntity saved = ruleRepository.save(existing);
            auditService.log("RULE_UPDATED", "RiskRule", saved.getRuleId(),
                    Map.of("version", saved.getVersion(), "status", "DRAFT"));
            return saved;
        }

        RiskRuleEntity draft = saveDraft(existing.getRuleId(), name, severity, definitionJson);
        auditService.log("RULE_UPDATED", "RiskRule", draft.getRuleId(),
                Map.of("version", draft.getVersion(), "status", "DRAFT", "fromVersion", existing.getVersion()));
        return draft;
    }

    @SuppressWarnings("unchecked")
    public RiskRuleEntity importYaml(String yamlContent) {
        org.yaml.snakeyaml.Yaml yaml = new org.yaml.snakeyaml.Yaml();
        Map<String, Object> map = yaml.load(yamlContent);
        if (map == null) throw new IllegalArgumentException("Empty YAML");
        String ruleId = String.valueOf(map.getOrDefault("ruleId", "R-YAML-IMPORT"));
        String name = String.valueOf(map.getOrDefault("name", ruleId));
        String severity = String.valueOf(map.getOrDefault("severity", "MEDIUM"));
        try {
            String definitionJson = objectMapper.writeValueAsString(map);
            return saveDraft(ruleId, name, severity, definitionJson);
        } catch (Exception e) {
            throw new IllegalArgumentException("YAML import failed: " + e.getMessage());
        }
    }
}
