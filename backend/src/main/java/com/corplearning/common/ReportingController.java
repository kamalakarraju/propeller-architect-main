package com.corplearning.common;

import com.corplearning.common.ComplianceReportRun;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class ReportingController {

    private final ReportingService reportingService;

    public ReportingController(ReportingService reportingService) {
        this.reportingService = reportingService;
    }

    @GetMapping("/dashboard/lnd")
    public Map<String, Object> dashboardLnd() {
        return reportingService.dashboardLnd();
    }

    @GetMapping("/dashboard/trainer")
    public Map<String, Object> dashboardTrainer(@RequestParam(required = false) String department) {
        return reportingService.dashboardTrainer(department);
    }

    @GetMapping("/dashboard/compliance")
    public Map<String, Object> dashboardCompliance() {
        return reportingService.dashboardCompliance();
    }

    @GetMapping("/dashboard/ingestion-errors")
    public List<Map<String, Object>> ingestionErrors() {
        return reportingService.listIngestionErrors();
    }

    @GetMapping("/reports")
    public List<Map<String, Object>> listReports() {
        return reportingService.listReportRuns();
    }

    @PostMapping("/reports/compliance")
    public ComplianceReportRun generate(@RequestBody Map<String, String> body) {
        LocalDate start = LocalDate.parse(body.get("periodStart"));
        LocalDate end = LocalDate.parse(body.get("periodEnd"));
        String dept = body.get("department");
        String reportType = body.getOrDefault("reportType", "COMPLIANCE_SUMMARY");
        return reportingService.generateReport(start, end, dept, reportType);
    }

    @GetMapping("/dashboard/team")
    public Map<String, Object> dashboardTeam(HttpServletRequest request) {
        Long managerId = resolveManagerEmployeeId(request);
        if (managerId == null) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.BAD_REQUEST, "Manager employee context required");
        }
        return reportingService.dashboardTeam(managerId);
    }

    private Long resolveManagerEmployeeId(HttpServletRequest request) {
        String empNo = RequestContext.employeeNumber(request);
        if (empNo == null || empNo.isBlank()) return null;
        return reportingService.resolveEmployeeIdByNumber(empNo);
    }

    @GetMapping("/reports/{id}/export")
    public ResponseEntity<?> export(@PathVariable Long id,
                                    @RequestParam(defaultValue = "csv") String format,
                                    HttpServletRequest request) {
        UserRole role = RequestContext.role(request);
        String userRole = role != null ? role.name() : "unknown";
        if ("html".equalsIgnoreCase(format)) {
            String html = reportingService.exportHtml(id, userRole);
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=compliance-report-" + id + ".html")
                    .contentType(MediaType.TEXT_HTML)
                    .body(html);
        }
        if ("pdf".equalsIgnoreCase(format)) {
            byte[] pdf = reportingService.exportPdf(id, userRole);
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=compliance-report-" + id + ".pdf")
                    .contentType(MediaType.APPLICATION_PDF)
                    .body(pdf);
        }
        String csv = reportingService.exportCsv(id, userRole);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=compliance-report-" + id + ".csv")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(csv);
    }
}
