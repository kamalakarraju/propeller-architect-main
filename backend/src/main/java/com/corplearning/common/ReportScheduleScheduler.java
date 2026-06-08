package com.corplearning.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@Component
@ConditionalOnProperty(name = "corp-learning.report-scheduler.enabled", havingValue = "true")
class ReportScheduleScheduler {

    private static final Logger log = LoggerFactory.getLogger(ReportScheduleScheduler.class);

    private final ReportScheduleService reportScheduleService;

    ReportScheduleScheduler(ReportScheduleService reportScheduleService) {
        this.reportScheduleService = reportScheduleService;
    }

    @Scheduled(cron = "${corp-learning.report-scheduler.cron:0 0 7 1 * ?}")
    public void generateMonthlyReport() {
        Map<String, Object> result = reportScheduleService.triggerMonthlyReports();
        log.info("Scheduled compliance reports: {}", result);
    }
}

@RestController
@RequestMapping("/api/v1/reports")
class ReportScheduleController {

    private final ReportScheduleService reportScheduleService;

    ReportScheduleController(ReportScheduleService reportScheduleService) {
        this.reportScheduleService = reportScheduleService;
    }

    @PostMapping("/trigger-scheduled")
    public Map<String, Object> triggerScheduled() {
        return reportScheduleService.triggerScheduledReports();
    }
}
