package com.corplearning.common;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ReportingIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;

    @Test
    void generateReportExportCreatesAuditEntry() throws Exception {
        String body = "{\"periodStart\":\"2026-01-01\",\"periodEnd\":\"2026-03-31\",\"reportType\":\"COMPLIANCE_SUMMARY\"}";
        String json = mockMvc.perform(post("/api/v1/reports/compliance")
                        .header("X-User-Role", "COMPLIANCE")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long id = objectMapper.readTree(json).get("id").asLong();

        mockMvc.perform(get("/api/v1/reports/" + id + "/export?format=csv")
                        .header("X-User-Role", "COMPLIANCE"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/audit")
                        .header("X-User-Role", "LND_ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.action == 'COMPLIANCE_EXPORT')]").exists());
    }
}
