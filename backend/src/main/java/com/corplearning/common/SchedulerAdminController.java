package com.corplearning.common;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin")
public class SchedulerAdminController {

    private final SchedulerRunService schedulerRunService;

    public SchedulerAdminController(SchedulerRunService schedulerRunService) {
        this.schedulerRunService = schedulerRunService;
    }

    @GetMapping("/scheduler-runs")
    public List<Map<String, Object>> listRuns() {
        return schedulerRunService.listRecentRuns();
    }

    @GetMapping("/scheduler-status")
    public Map<String, Object> schedulerStatus() {
        return schedulerRunService.schedulerHealthSummary();
    }
}
