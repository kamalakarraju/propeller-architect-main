package com.corplearning.common;

import com.corplearning.common.RiskRuleEntity;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class RuleEvaluatorTest {

    private final RuleEvaluator evaluator = new RuleEvaluator(new com.fasterxml.jackson.databind.ObjectMapper());

    private static ProfileService.ProfileMetrics metrics(double mandAtt, double latestScr, int lowStreak,
                                                         boolean milestoneGap, double scoreTrend) {
        return new ProfileService.ProfileMetrics(80, mandAtt, latestScr, lowStreak, milestoneGap, 1, scoreTrend, 5);
    }

    @Test
    void attendanceRuleFiresBelowThreshold() {
        RiskRuleEntity rule = new RiskRuleEntity();
        rule.setRuleId("R-ATT-01");
        rule.setDefinitionJson("{\"conditions\":{\"operator\":\"AND\",\"criteria\":[{\"metric\":\"attendance_percentage\",\"scope\":\"mandatory_courses\",\"operator\":\"less_than\",\"value\":75}]}}");
        assertTrue(evaluator.evaluate(rule, metrics(74, 90, 0, false, 0)).isPresent());
    }

    @Test
    void attendanceBoundaryDoesNotFire() {
        RiskRuleEntity rule = new RiskRuleEntity();
        rule.setRuleId("R-ATT-01");
        rule.setDefinitionJson("{\"conditions\":{\"operator\":\"AND\",\"criteria\":[{\"metric\":\"attendance_percentage\",\"scope\":\"mandatory_courses\",\"operator\":\"less_than\",\"value\":75}]}}");
        assertTrue(evaluator.evaluate(rule, metrics(75, 90, 0, false, 0)).isEmpty());
    }

    @Test
    void consecutiveLowScoreRuleFires() {
        RiskRuleEntity rule = new RiskRuleEntity();
        rule.setDefinitionJson("{\"conditions\":{\"operator\":\"AND\",\"criteria\":[{\"metric\":\"consecutive_low_assessments\",\"operator\":\"greater_than\",\"value\":1}]}}");
        Optional<java.util.Map<String, Object>> result = evaluator.evaluate(rule, metrics(100, 55, 2, false, 0));
        assertTrue(result.isPresent());
    }

    @Test
    void scoreTrendRuleFires() {
        RiskRuleEntity rule = new RiskRuleEntity();
        rule.setDefinitionJson("{\"conditions\":{\"operator\":\"AND\",\"criteria\":[{\"metric\":\"score_trend_decline\",\"operator\":\"greater_than\",\"value\":20}]}}");
        assertTrue(evaluator.evaluate(rule, metrics(100, 55, 0, false, 25)).isPresent());
    }

    @Test
    void ruleActionsExtractedWhenPresent() {
        RiskRuleEntity rule = new RiskRuleEntity();
        rule.setDefinitionJson("{\"actions\":{\"alert\":[\"ld_admin\"],\"intervention\":[\"coaching\"]},\"conditions\":{\"operator\":\"AND\",\"criteria\":[{\"metric\":\"latest_assessment_percentage\",\"operator\":\"less_than\",\"value\":60}]}}");
        var evidence = evaluator.evaluate(rule, metrics(100, 55, 0, false, 0));
        assertTrue(evidence.isPresent());
        assertTrue(((java.util.List<?>) evidence.get().get("recommendedInterventions")).contains("coaching"));
    }
}
