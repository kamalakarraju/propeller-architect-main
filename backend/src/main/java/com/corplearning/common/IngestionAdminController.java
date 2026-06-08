package com.corplearning.common;

import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/ingestion-errors")
public class IngestionAdminController {

    private final IngestionService ingestionService;
    private final ReportingService reportingService;

    public IngestionAdminController(IngestionService ingestionService, ReportingService reportingService) {
        this.ingestionService = ingestionService;
        this.reportingService = reportingService;
    }

    @GetMapping
    public List<Map<String, Object>> list() {
        return reportingService.listIngestionErrors();
    }

    @PostMapping("/{id}/resolve")
    public Map<String, Object> resolve(@PathVariable Long id) {
        return ingestionService.resolveError(id);
    }

    @PostMapping("/{id}/replay")
    public Map<String, Object> replay(@PathVariable Long id) {
        return ingestionService.replayError(id);
    }
}
