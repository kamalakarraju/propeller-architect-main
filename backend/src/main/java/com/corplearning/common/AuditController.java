package com.corplearning.common;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/audit")
public class AuditController {

    private final AuditLogRepository auditLogRepository;

    public AuditController(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @GetMapping
    public List<Map<String, Object>> list() {
        List<Map<String, Object>> rows = new ArrayList<>();
        auditLogRepository.findAll().stream()
                .sorted((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()))
                .limit(200)
                .forEach(e -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("id", e.getId());
                    row.put("action", e.getAction());
                    row.put("entityType", e.getEntityType());
                    row.put("entityId", e.getEntityId());
                    row.put("detailsJson", e.getDetailsJson());
                    row.put("createdAt", e.getCreatedAt());
                    rows.add(row);
                });
        return rows;
    }
}
