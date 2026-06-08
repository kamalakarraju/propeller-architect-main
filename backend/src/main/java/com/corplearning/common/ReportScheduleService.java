package com.corplearning.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class ReportScheduleService {

    private static final Logger log = LoggerFactory.getLogger(ReportScheduleService.class);

    private final ReportingService reportingService;
    private final SchedulerRunService schedulerRunService;
    private final EmailDeliveryService emailDeliveryService;

    @Value("${corp-learning.report-scheduler.distribution:in-app}")
    private String distribution;

    @Value("${corp-learning.report-scheduler.emails:}")
    private String reportEmails;

    @Value("${corp-learning.report-scheduler.types:COMPLIANCE_SUMMARY}")
    private String reportTypes;

    public ReportScheduleService(ReportingService reportingService,
                                 SchedulerRunService schedulerRunService,
                                 EmailDeliveryService emailDeliveryService) {
        this.reportingService = reportingService;
        this.schedulerRunService = schedulerRunService;
        this.emailDeliveryService = emailDeliveryService;
    }

    public Map<String, Object> triggerScheduledReports() {
        return schedulerRunService.runJob("report-generation", () -> {
            LocalDate end = LocalDate.now();
            LocalDate start = end.minusDays(90);
            List<String> types = parseTypes();
            List<Long> reportIds = types.stream()
                    .map(type -> reportingService.generateReport(start, end, null, type).getId())
                    .collect(Collectors.toList());
            if (distribution.contains("email")) {
                deliverByEmail(reportIds, start, end);
            }
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("reportsGenerated", reportIds.size());
            result.put("reportIds", reportIds);
            result.put("distribution", distribution);
            log.info("Scheduled reports generated: {}", result);
            return result;
        });
    }

    public Map<String, Object> triggerMonthlyReports() {
        LocalDate end = LocalDate.now().withDayOfMonth(1).minusDays(1);
        LocalDate start = end.minusMonths(3).plusDays(1);
        return schedulerRunService.runJob("report-generation", () -> {
            List<String> types = parseTypes();
            List<Long> reportIds = types.stream()
                    .map(type -> reportingService.generateReport(start, end, null, type).getId())
                    .collect(Collectors.toList());
            if (distribution.contains("email")) {
                deliverByEmail(reportIds, start, end);
            }
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("reportsGenerated", reportIds.size());
            result.put("reportIds", reportIds);
            result.put("periodStart", start.toString());
            result.put("periodEnd", end.toString());
            return result;
        });
    }

    private List<String> parseTypes() {
        return Arrays.stream(reportTypes.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
    }

    private void deliverByEmail(List<Long> reportIds, LocalDate start, LocalDate end) {
        if (reportEmails == null || reportEmails.isBlank()) {
            return;
        }
        String subject = "Scheduled compliance reports ready";
        String body = "Reports " + reportIds + " generated for period " + start + " to " + end + ".";
        for (String email : reportEmails.split(",")) {
            String trimmed = email.trim();
            if (!trimmed.isEmpty()) {
                emailDeliveryService.send(trimmed, subject, body);
            }
        }
    }
}
