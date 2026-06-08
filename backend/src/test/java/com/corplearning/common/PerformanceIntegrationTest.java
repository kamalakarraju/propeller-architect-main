package com.corplearning.common;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Tag("slow")
class PerformanceIntegrationTest {

    @Autowired RiskEvaluationService riskEvaluationService;

    @Test
    void riskEvaluationCompletesWithinPocLimit() {
        long start = System.currentTimeMillis();
        riskEvaluationService.evaluateAll();
        long elapsedMs = System.currentTimeMillis() - start;
        assertTrue(elapsedMs < 120_000, "Risk evaluation exceeded 2 minute POC limit: " + elapsedMs + "ms");
    }
}
