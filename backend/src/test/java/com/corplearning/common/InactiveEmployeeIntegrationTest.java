package com.corplearning.common;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class InactiveEmployeeIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired EmployeeRepository employeeRepository;
    @Autowired RiskEvaluationService riskEvaluationService;

    @Test
    void terminatedEmployeeNotInAtRiskQueue() throws Exception {
        riskEvaluationService.evaluateAll();
        mockMvc.perform(get("/api/v1/risk/at-risk")
                        .header("X-User-Role", "LND_ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.employeeNumber == 'EMP-INACTIVE-01')]").doesNotExist());
    }

    @Test
    void assignInterventionToTerminatedReturns422() throws Exception {
        Long terminatedId = employeeRepository.findByEmployeeNumber("EMP-INACTIVE-01")
                .orElseThrow().getId();
        mockMvc.perform(post("/api/v1/interventions")
                        .header("X-User-Role", "LND_ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"employeeId\":" + terminatedId + ",\"type\":\"COACHING\",\"assignee\":\"Trainer\",\"requireApproval\":false}"))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void atRiskQueueDoesNotIncludeTerminatedAfterEvaluation() {
        riskEvaluationService.evaluateAll();
        long atRiskInactive = riskEvaluationService.listAtRisk().stream()
                .filter(r -> "EMP-INACTIVE-01".equals(String.valueOf(r.get("employeeNumber"))))
                .count();
        org.junit.jupiter.api.Assertions.assertEquals(0, atRiskInactive);
    }
}
