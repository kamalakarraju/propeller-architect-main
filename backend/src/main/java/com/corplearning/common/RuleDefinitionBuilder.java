package com.corplearning.common;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class RuleDefinitionBuilder {

    private RuleDefinitionBuilder() {}

    static String build(String ruleId, String severity, String metric, String operator, double value,
                        String scope, String alertRole, String interventionType) {
        try {
            Map<String, Object> criterion = new LinkedHashMap<>();
            criterion.put("metric", metric);
            criterion.put("operator", operator);
            criterion.put("value", value);
            if (scope != null && !scope.isBlank()) {
                criterion.put("scope", scope);
            }
            if ("attendance_percentage".equals(metric)) {
                criterion.put("period", "30_days");
            }
            if ("score_trend_decline".equals(metric) || "attendance_trend_decline".equals(metric)) {
                criterion.put("period", "60_days");
            }

            Map<String, Object> conditions = Map.of(
                    "operator", "AND",
                    "criteria", List.of(criterion)
            );
            Map<String, Object> actions = Map.of(
                    "alert", List.of(alertRole != null ? alertRole : "ld_admin"),
                    "intervention", List.of(interventionType != null ? interventionType : "remedial_training")
            );
            Map<String, Object> root = new LinkedHashMap<>();
            root.put("ruleId", ruleId);
            root.put("severity", severity);
            root.put("actions", actions);
            root.put("conditions", conditions);
            return new ObjectMapper().writeValueAsString(root);
        } catch (Exception e) {
            throw new IllegalArgumentException("Failed to build rule JSON: " + e.getMessage());
        }
    }
}
