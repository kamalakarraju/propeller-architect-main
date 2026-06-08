package com.corplearning.common;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lowagie.text.Document;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ReportingService {

    private final ComplianceReportRunRepository reportRepository;
    private final EmployeeRepository employeeRepository;
    private final AtRiskClassificationRepository classificationRepository;
    private final InterventionRepository interventionRepository;
    private final InterventionOutcomeRepository outcomeRepository;
    private final RiskAssessmentRepository riskAssessmentRepository;
    private final RiskRuleRepository ruleRepository;
    private final IngestionErrorRepository errorRepository;
    private final AuditLogRepository auditLogRepository;
    private final ObjectMapper objectMapper;
    private final AuditService auditService;
    private final NotificationService notificationService;
    private final ExportAuditLogRepository exportAuditLogRepository;
    private final DashboardCacheService dashboardCacheService;
    private final AppMetadataService appMetadataService;
    private final SchedulerRunService schedulerRunService;

    public ReportingService(ComplianceReportRunRepository reportRepository,
                            EmployeeRepository employeeRepository,
                            AtRiskClassificationRepository classificationRepository,
                            InterventionRepository interventionRepository,
                            InterventionOutcomeRepository outcomeRepository,
                            RiskAssessmentRepository riskAssessmentRepository,
                            RiskRuleRepository ruleRepository,
                            IngestionErrorRepository errorRepository,
                            AuditLogRepository auditLogRepository,
                            ObjectMapper objectMapper,
                            AuditService auditService,
                            NotificationService notificationService,
                            ExportAuditLogRepository exportAuditLogRepository,
                            DashboardCacheService dashboardCacheService,
                            AppMetadataService appMetadataService,
                            SchedulerRunService schedulerRunService) {
        this.reportRepository = reportRepository;
        this.employeeRepository = employeeRepository;
        this.classificationRepository = classificationRepository;
        this.interventionRepository = interventionRepository;
        this.outcomeRepository = outcomeRepository;
        this.riskAssessmentRepository = riskAssessmentRepository;
        this.ruleRepository = ruleRepository;
        this.errorRepository = errorRepository;
        this.auditLogRepository = auditLogRepository;
        this.objectMapper = objectMapper;
        this.auditService = auditService;
        this.notificationService = notificationService;
        this.exportAuditLogRepository = exportAuditLogRepository;
        this.dashboardCacheService = dashboardCacheService;
        this.appMetadataService = appMetadataService;
        this.schedulerRunService = schedulerRunService;
    }

    public Map<String, Object> dashboardLnd() {
        Map<String, Object> d = dashboardCacheService.getOrLoad("dashboard:lnd", () -> {
            Map<String, Object> base = baseDashboard();
            base.put("role", "L&D Administrator");
            base.put("description", "Organization-wide risk, interventions, and ingestion health");
            return base;
        });
        return d;
    }

    public Map<String, Object> dashboardTrainer(String department) {
        String dept = department != null && !department.isBlank() ? department : "Operations";
        String cacheKey = "dashboard:trainer:" + dept.toLowerCase();
        return dashboardCacheService.getOrLoad(cacheKey, () -> buildTrainerDashboard(dept));
    }

    private Map<String, Object> buildTrainerDashboard(String dept) {
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("role", "Trainer");
        d.put("department", dept);
        List<Employee> cohort = employeeRepository.findAll().stream()
                .filter(e -> dept.equalsIgnoreCase(e.getDepartment()))
                .collect(Collectors.toList());
        d.put("cohortSize", cohort.size());
        long atRisk = cohort.stream()
                .map(e -> classificationRepository.findById(e.getId()))
                .filter(Optional::isPresent)
                .map(Optional::get)
                .filter(c -> !"NONE".equals(c.getRiskLevel()))
                .count();
        d.put("atRiskInCohort", atRisk);
        d.put("openInterventions", interventionRepository.findAll().stream()
                .filter(i -> cohort.stream().anyMatch(e -> e.getId().equals(i.getEmployeeId())))
                .filter(i -> !"COMPLETED".equals(i.getStatus()) && !"CANCELLED".equals(i.getStatus()))
                .count());
        List<Map<String, Object>> cohortAtRisk = new ArrayList<>();
        for (Employee e : cohort) {
            classificationRepository.findById(e.getId()).ifPresent(c -> {
                if (!"NONE".equals(c.getRiskLevel())) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("employeeId", e.getId());
                    row.put("employeeNumber", e.getEmployeeNumber());
                    row.put("fullName", e.getFullName());
                    row.put("riskLevel", c.getRiskLevel());
                    row.put("recommendedActions", parseJsonSafe(c.getRecommendedActionsJson()));
                    cohortAtRisk.add(row);
                }
            });
        }
        d.put("cohortAtRisk", cohortAtRisk);
        return d;
    }

    public Map<String, Object> dashboardCompliance() {
        return dashboardCacheService.getOrLoad("dashboard:compliance", () -> {
            Map<String, Object> d = baseDashboard();
            d.put("role", "Compliance Officer");
            d.put("reportRunsTotal", reportRepository.count());
            d.put("auditEntries", auditLogRepository.count());
            d.put("complianceDeadlines", List.of(
                    Map.of("report", "Quarterly Training Attendance", "dueDate", LocalDate.now().plusDays(14)),
                    Map.of("report", "Competency Achievement Summary", "dueDate", LocalDate.now().plusDays(30))
            ));
            long improved = outcomeRepository.findAll().stream()
                    .filter(o -> "IMPROVED".equals(o.getEffectiveness())).count();
            long totalOutcomes = outcomeRepository.count();
            d.put("interventionEffectivenessRate",
                    totalOutcomes == 0 ? 0 : Math.round(improved * 100.0 / totalOutcomes));
            Map<String, Long> effectivenessBreakdown = new LinkedHashMap<>();
            for (InterventionOutcomeEntity o : outcomeRepository.findAll()) {
                String key = o.getEffectiveness() != null ? o.getEffectiveness() : "UNKNOWN";
                effectivenessBreakdown.merge(key, 1L, Long::sum);
            }
            d.put("interventionEffectivenessBreakdown", effectivenessBreakdown);
            return d;
        });
    }

    public Map<String, Object> dashboardTeam(Long managerEmployeeId) {
        List<Employee> team = employeeRepository.findByManagerId(managerEmployeeId);
        long active = team.stream().filter(e -> e.getStatus() == EmployeeStatus.ACTIVE).count();
        long atRisk = team.stream()
                .filter(e -> e.getStatus() == EmployeeStatus.ACTIVE)
                .map(e -> classificationRepository.findById(e.getId()))
                .filter(Optional::isPresent)
                .map(Optional::get)
                .filter(c -> !"NONE".equals(c.getRiskLevel()))
                .count();
        double compliancePct = active == 0 ? 100.0 : Math.round((active - atRisk) * 100.0 / active);
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("role", "Line Manager");
        d.put("teamSize", team.size());
        d.put("activeTeamMembers", active);
        d.put("atRiskCount", atRisk);
        d.put("teamCompliancePct", compliancePct);
        List<Map<String, Object>> members = new ArrayList<>();
        for (Employee e : team) {
            if (e.getStatus() != EmployeeStatus.ACTIVE) continue;
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("employeeNumber", e.getEmployeeNumber());
            row.put("fullName", e.getFullName());
            row.put("department", e.getDepartment());
            classificationRepository.findById(e.getId()).ifPresent(c ->
                    row.put("riskLevel", c.getRiskLevel()));
            if (!row.containsKey("riskLevel")) row.put("riskLevel", "NONE");
            members.add(row);
        }
        d.put("teamMembers", members);
        return d;
    }

    private Map<String, Object> baseDashboard() {
        Map<String, Object> d = new LinkedHashMap<>();
        long atRisk = classificationRepository.findByRiskLevelNot("NONE").size();
        long activeEmployees = employeeRepository.findByStatus(EmployeeStatus.ACTIVE).size();
        long unresolvedErrors = errorRepository.countByResolvedFalse();
        d.put("activeEmployees", activeEmployees);
        d.put("atRiskCount", atRisk);
        d.put("ingestionErrors", unresolvedErrors);
        d.put("unresolvedIngestionErrors", unresolvedErrors);
        appMetadataService.lastIngestAt().ifPresent(ts -> d.put("lastIngestAt", ts.toString()));
        d.put("ingestionHealthStatus", unresolvedErrors == 0 ? "HEALTHY" : unresolvedErrors < 5 ? "WARNING" : "CRITICAL");
        d.put("schedulerStatus", schedulerRunService.schedulerHealthSummary());
        d.put("openInterventions", interventionRepository.findAll().stream()
                .filter(i -> !"COMPLETED".equals(i.getStatus()) && !"CANCELLED".equals(i.getStatus())).count());
        Map<String, Long> byLevel = new LinkedHashMap<>();
        for (AtRiskClassification c : classificationRepository.findByRiskLevelNot("NONE")) {
            employeeRepository.findById(c.getEmployeeId()).ifPresent(e -> {
                if (e.getStatus() == EmployeeStatus.ACTIVE) {
                    byLevel.merge(c.getRiskLevel(), 1L, Long::sum);
                }
            });
        }
        d.put("atRiskByLevel", byLevel);
        d.put("atRiskTrend", buildAtRiskTrend());
        d.put("activeRules", ruleRepository.findByStatus("ACTIVE").size());
        return d;
    }

    /** Last 7 days of risk rule evaluation hits (for dashboard sparkline). */
    private List<Map<String, Object>> buildAtRiskTrend() {
        LocalDate today = LocalDate.now();
        Map<LocalDate, Long> buckets = new LinkedHashMap<>();
        for (int i = 6; i >= 0; i--) {
            buckets.put(today.minusDays(i), 0L);
        }
        for (RiskAssessmentEntity ra : riskAssessmentRepository.findAll()) {
            if (ra.getEvaluatedAt() == null) continue;
            LocalDate day = ra.getEvaluatedAt().atZone(ZoneId.systemDefault()).toLocalDate();
            if (buckets.containsKey(day)) {
                buckets.merge(day, 1L, Long::sum);
            }
        }
        List<Map<String, Object>> trend = new ArrayList<>();
        for (Map.Entry<LocalDate, Long> e : buckets.entrySet()) {
            trend.add(Map.of("date", e.getKey().toString(), "evaluations", e.getValue()));
        }
        return trend;
    }

    public List<Map<String, Object>> listIngestionErrors() {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (IngestionError err : errorRepository.findByResolvedFalseOrderByIdDesc()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", err.getId());
            row.put("sourceType", err.getSourceType());
            row.put("errorMessage", err.getErrorMessage());
            row.put("payloadJson", err.getPayloadJson());
            row.put("correlationId", err.getCorrelationId());
            row.put("createdAt", err.getCreatedAt());
            row.put("resolved", err.isResolved());
            rows.add(row);
        }
        return rows;
    }

    public List<Map<String, Object>> listReportRuns() {
        return reportRepository.findAllByOrderByGeneratedAtDesc().stream().map(r -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", r.getId());
            row.put("periodStart", r.getPeriodStart());
            row.put("periodEnd", r.getPeriodEnd());
            row.put("department", r.getDepartment() != null ? r.getDepartment() : "ALL");
            row.put("reportType", r.getReportType() != null ? r.getReportType() : "COMPLIANCE_SUMMARY");
            row.put("generatedAt", r.getGeneratedAt());
            return row;
        }).collect(Collectors.toList());
    }

    public ComplianceReportRun generateReport(LocalDate start, LocalDate end, String department) {
        return generateReport(start, end, department, "COMPLIANCE_SUMMARY");
    }

    public ComplianceReportRun generateReport(LocalDate start, LocalDate end, String department, String reportType) {
        String type = reportType != null ? reportType : "COMPLIANCE_SUMMARY";
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("reportType", type);
        report.put("periodStart", start);
        report.put("periodEnd", end);
        report.put("department", department != null ? department : "ALL");
        report.put("generatedAt", Instant.now());

        if ("AT_RISK_LEARNER_LIST".equals(type)) {
            report.put("learners", buildAtRiskLearnerList(department));
        } else if ("INTERVENTION_EFFECTIVENESS".equals(type)) {
            report.put("effectiveness", buildEffectivenessReport());
        } else {
            report.put("ruleVersions", ruleRepository.findByStatus("ACTIVE").stream()
                    .map(r -> {
                        Map<String, Object> m = new LinkedHashMap<>();
                        m.put("ruleId", r.getRuleId());
                        m.put("version", r.getVersion());
                        return m;
                    }).collect(Collectors.toList()));
            List<Map<String, Object>> employees = buildComplianceEmployeeRows(department);
            report.put("employees", employees);
            report.put("summary", summaryMap(employees));
        }

        ComplianceReportRun run = new ComplianceReportRun();
        run.setPeriodStart(start);
        run.setPeriodEnd(end);
        run.setDepartment(department);
        run.setReportType(type);
        run.setGeneratedAt(Instant.now());
        try {
            run.setReportJson(objectMapper.writeValueAsString(report));
        } catch (Exception e) {
            run.setReportJson("{}");
        }
        ComplianceReportRun saved = reportRepository.save(run);
        auditService.log("COMPLIANCE_REPORT_GENERATED", "ComplianceReport", String.valueOf(saved.getId()),
                Map.of("periodStart", start.toString(), "periodEnd", end.toString(), "reportType", type));
        notificationService.notifyRole(UserRole.COMPLIANCE, "COMPLIANCE_REPORT_READY",
                "Compliance report ready",
                "Report #" + saved.getId() + " (" + type + ") generated for period " + start + " to " + end + ".",
                "ComplianceReport", String.valueOf(saved.getId()));
        return saved;
    }

    private List<Map<String, Object>> buildComplianceEmployeeRows(String department) {
        List<Map<String, Object>> employees = new ArrayList<>();
        for (Employee e : employeeRepository.findByStatus(EmployeeStatus.ACTIVE)) {
            if (department != null && !department.isBlank() && !department.equals(e.getDepartment())) continue;
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("employeeNumber", e.getEmployeeNumber());
            row.put("fullName", e.getFullName());
            row.put("department", e.getDepartment());
            classificationRepository.findById(e.getId()).ifPresent(c -> {
                row.put("riskLevel", c.getRiskLevel());
                row.put("recommendedActions", parseJsonSafe(c.getRecommendedActionsJson()));
            });
            row.put("interventions", interventionRepository.findByEmployeeId(e.getId()).size());
            row.put("riskEvents", riskAssessmentRepository.findByEmployeeIdOrderByEvaluatedAtDesc(e.getId()).size());
            employees.add(row);
        }
        return employees;
    }

    private List<Map<String, Object>> buildAtRiskLearnerList(String department) {
        List<Map<String, Object>> learners = new ArrayList<>();
        for (AtRiskClassification c : classificationRepository.findByRiskLevelNot("NONE")) {
            employeeRepository.findById(c.getEmployeeId()).ifPresent(e -> {
                if (e.getStatus() != EmployeeStatus.ACTIVE) return;
                if (department != null && !department.isBlank() && !department.equals(e.getDepartment())) return;
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("employeeNumber", e.getEmployeeNumber());
                row.put("fullName", e.getFullName());
                row.put("department", e.getDepartment());
                row.put("riskLevel", c.getRiskLevel());
                row.put("recommendedActions", parseJsonSafe(c.getRecommendedActionsJson()));
                learners.add(row);
            });
        }
        return learners;
    }

    private Map<String, Object> buildEffectivenessReport() {
        long improved = outcomeRepository.findAll().stream()
                .filter(o -> "IMPROVED".equals(o.getEffectiveness())).count();
        long total = outcomeRepository.count();
        Map<String, Long> breakdown = new LinkedHashMap<>();
        for (InterventionOutcomeEntity o : outcomeRepository.findAll()) {
            breakdown.merge(o.getEffectiveness() != null ? o.getEffectiveness() : "UNKNOWN", 1L, Long::sum);
        }
        return Map.of(
                "totalOutcomes", total,
                "improvedCount", improved,
                "improvedRatePct", total == 0 ? 0 : Math.round(improved * 100.0 / total),
                "breakdown", breakdown
        );
    }

    public Long resolveEmployeeIdByNumber(String employeeNumber) {
        return employeeRepository.findByEmployeeNumber(employeeNumber)
                .map(Employee::getId)
                .orElse(null);
    }

    public String exportCsv(Long reportId, String userRole) {
        logExport(reportId, "csv", userRole);
        ComplianceReportRun run = reportRepository.findById(reportId)
                .orElseThrow(() -> new IllegalArgumentException("Report not found"));
        StringBuilder sb = new StringBuilder("employeeNumber,fullName,department,riskLevel,interventions,riskEvents\n");
        try {
            Map<?, ?> report = objectMapper.readValue(run.getReportJson(), Map.class);
            List<?> employees = (List<?>) report.get("employees");
            for (Object o : employees) {
                Map<?, ?> row = (Map<?, ?>) o;
                sb.append(row.get("employeeNumber")).append(',')
                        .append(row.get("fullName")).append(',')
                        .append(row.containsKey("department") ? row.get("department") : "").append(',')
                        .append(row.containsKey("riskLevel") ? row.get("riskLevel") : "NONE").append(',')
                        .append(row.get("interventions")).append(',')
                        .append(row.get("riskEvents")).append('\n');
            }
        } catch (Exception e) {
            sb.append("error,").append(e.getMessage()).append('\n');
        }
        return sb.toString();
    }

    public String exportHtml(Long reportId, String userRole) {
        logExport(reportId, "html", userRole);
        ComplianceReportRun run = reportRepository.findById(reportId)
                .orElseThrow(() -> new IllegalArgumentException("Report not found"));
        StringBuilder sb = new StringBuilder();
        sb.append("<!DOCTYPE html><html><head><meta charset=\"UTF-8\"><title>Compliance Report #")
                .append(reportId).append("</title>")
                .append("<style>body{font-family:Segoe UI,sans-serif;margin:2rem}table{border-collapse:collapse;width:100%}")
                .append("th,td{border:1px solid #ccc;padding:8px}th{background:#f0f0f0}</style></head><body>");
        sb.append("<h1>Corporate Learning Compliance Report</h1>");
        sb.append("<p>Period: ").append(run.getPeriodStart()).append(" — ").append(run.getPeriodEnd());
        sb.append(" | Department: ").append(run.getDepartment() != null ? run.getDepartment() : "ALL");
        sb.append(" | Generated: ").append(run.getGeneratedAt()).append("</p>");
        sb.append("<table><thead><tr><th>Employee</th><th>Name</th><th>Dept</th><th>Risk</th><th>Interventions</th></tr></thead><tbody>");
        try {
            Map<?, ?> report = objectMapper.readValue(run.getReportJson(), Map.class);
            List<?> employees = (List<?>) report.get("employees");
            for (Object o : employees) {
                Map<?, ?> row = (Map<?, ?>) o;
                sb.append("<tr><td>").append(row.get("employeeNumber")).append("</td><td>")
                        .append(row.get("fullName")).append("</td><td>")
                        .append(row.containsKey("department") ? row.get("department") : "").append("</td><td>")
                        .append(row.containsKey("riskLevel") ? row.get("riskLevel") : "NONE").append("</td><td>")
                        .append(row.get("interventions")).append("</td></tr>");
            }
        } catch (Exception e) {
            sb.append("<tr><td colspan=\"5\">Error: ").append(e.getMessage()).append("</td></tr>");
        }
        sb.append("</tbody></table><p><em>Audit-ready export — Corporate Learning Tracker POC</em></p></body></html>");
        return sb.toString();
    }

    public byte[] exportPdf(Long reportId, String userRole) {
        logExport(reportId, "pdf", userRole);
        ComplianceReportRun run = reportRepository.findById(reportId)
                .orElseThrow(() -> new IllegalArgumentException("Report not found"));
        try {
            Document document = new Document();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            PdfWriter.getInstance(document, out);
            document.open();
            Font title = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16);
            document.add(new Paragraph("Corporate Learning Compliance Report", title));
            document.add(new Paragraph("Report ID: " + reportId));
            document.add(new Paragraph("Period: " + run.getPeriodStart() + " to " + run.getPeriodEnd()));
            document.add(new Paragraph("Department: " + (run.getDepartment() != null ? run.getDepartment() : "ALL")));
            document.add(new Paragraph("Generated: " + run.getGeneratedAt()));
            document.add(new Paragraph(" "));

            PdfPTable table = new PdfPTable(5);
            table.addCell("Employee");
            table.addCell("Name");
            table.addCell("Dept");
            table.addCell("Risk");
            table.addCell("Interventions");

            Map<?, ?> report = objectMapper.readValue(run.getReportJson(), Map.class);
            List<?> employees = (List<?>) report.get("employees");
            for (Object o : employees) {
                Map<?, ?> row = (Map<?, ?>) o;
                table.addCell(String.valueOf(row.get("employeeNumber")));
                table.addCell(String.valueOf(row.get("fullName")));
                table.addCell(String.valueOf(row.containsKey("department") ? row.get("department") : ""));
                table.addCell(String.valueOf(row.containsKey("riskLevel") ? row.get("riskLevel") : "NONE"));
                table.addCell(String.valueOf(row.get("interventions")));
            }
            document.add(table);
            document.add(new Paragraph(" "));
            document.add(new Paragraph("Audit-ready export — Corporate Learning Tracker"));
            document.close();
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("PDF generation failed: " + e.getMessage(), e);
        }
    }

    private void logExport(Long reportId, String format, String userRole) {
        ExportAuditLog entry = new ExportAuditLog();
        entry.setUserRole(userRole != null ? userRole : "unknown");
        entry.setReportId(reportId);
        entry.setFormat(format);
        exportAuditLogRepository.save(entry);
        auditService.log("COMPLIANCE_EXPORT", "ComplianceReport", String.valueOf(reportId),
                Map.of("format", format, "userRole", userRole != null ? userRole : "unknown"));
    }

    private Object parseJsonSafe(String json) {
        if (json == null || json.isBlank()) return Map.of();
        try {
            return objectMapper.readValue(json, Object.class);
        } catch (Exception e) {
            return Map.of();
        }
    }

    private Map<String, Object> summaryMap(List<Map<String, Object>> employees) {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("totalEmployees", employees.size());
        long atRisk = 0;
        for (Map<String, Object> r : employees) {
            if (r.containsKey("riskLevel") && !"NONE".equals(String.valueOf(r.get("riskLevel")))) {
                atRisk++;
            }
        }
        summary.put("atRisk", atRisk);
        return summary;
    }
}
