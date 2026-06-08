package com.corplearning.common;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "corp-learning.employee-sync.enabled=true",
        "corp-learning.employee-sync.file-path=classpath:scheduler-samples/employees-sync.json",
        "corp-learning.data-sync.enabled=true",
        "corp-learning.data-sync.attendance.file-path=classpath:scheduler-samples/attendance-sync.json",
        "corp-learning.data-sync.assessments.file-path=classpath:scheduler-samples/assessments-sync.json",
        "corp-learning.profile-refresh.enabled=true",
        "corp-learning.reconciliation.enabled=true",
        "corp-learning.risk-scheduler.chain-after-profile-refresh=true"
})
class SchedulerIntegrationTest {

    @Autowired MockMvc mockMvc;

    @Test
    void attendanceSyncTriggerIngestsRecords() throws Exception {
        mockMvc.perform(post("/api/v1/scheduler/trigger/attendance-sync"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.accepted").value(1));
    }

    @Test
    void employeeSyncTriggerUpsertsRecords() throws Exception {
        mockMvc.perform(post("/api/v1/scheduler/trigger/employee-sync"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.upserted").value(1));
    }

    @Test
    void riskEvaluationTriggerRunsBatch() throws Exception {
        mockMvc.perform(post("/api/v1/scheduler/trigger/risk-evaluation"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.employeesEvaluated").exists());
    }

    @Test
    void profileRefreshChainsRiskWhenEnabled() throws Exception {
        mockMvc.perform(post("/api/v1/scheduler/trigger/profile-refresh"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.profilesRefreshed").exists())
                .andExpect(jsonPath("$.chainedRisk").value(true));
    }

    @Test
    void reconciliationTriggerReturnsHealth() throws Exception {
        mockMvc.perform(post("/api/v1/scheduler/trigger/reconciliation"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.reconciliationStatus").exists());
    }

    @Test
    void schedulerRunsAreListed() throws Exception {
        mockMvc.perform(post("/api/v1/scheduler/trigger/risk-evaluation"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/admin/scheduler-runs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].jobName").exists());
    }

    @Test
    void reportGenerationTriggerCreatesReports() throws Exception {
        mockMvc.perform(post("/api/v1/reports/trigger-scheduled"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.reportsGenerated").value(1));
    }
}
