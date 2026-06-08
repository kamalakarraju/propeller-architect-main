package com.corplearning.common;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class IngestionIntegrationTest {

    @Autowired MockMvc mockMvc;

    @Test
    void validAttendanceAccepted() throws Exception {
        mockMvc.perform(post("/api/v1/ingest/attendance")
                        .header("X-API-Key", "demo-ingest-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[{\"employeeNumber\":\"EMP-ACTIVE-01\",\"sessionId\":\"T-INT-1\",\"courseId\":\"MAND-101\",\"sessionDate\":\"2026-06-03\",\"status\":\"PRESENT\",\"mandatory\":true}]"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.accepted").value(1));
    }

    @Test
    void unknownEmployeeCreatesErrorQueue() throws Exception {
        mockMvc.perform(post("/api/v1/ingest/attendance")
                        .header("X-API-Key", "demo-ingest-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[{\"employeeNumber\":\"EMP-NO-SUCH\",\"sessionId\":\"T-INT-2\",\"courseId\":\"MAND-101\",\"sessionDate\":\"2026-06-03\",\"status\":\"PRESENT\",\"mandatory\":true}]"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.rejected").value(1));
    }

    @Test
    void duplicateAttendanceUpdates() throws Exception {
        String body = "[{\"employeeNumber\":\"EMP-ACTIVE-01\",\"sessionId\":\"T-DUP-1\",\"courseId\":\"MAND-101\",\"sessionDate\":\"2026-06-04\",\"status\":\"PRESENT\",\"mandatory\":true}]";
        mockMvc.perform(post("/api/v1/ingest/attendance")
                        .header("X-API-Key", "demo-ingest-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isAccepted());
        mockMvc.perform(post("/api/v1/ingest/attendance")
                        .header("X-API-Key", "demo-ingest-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.updated").value(1));
    }

    @Test
    void unknownCompetencyRejected() throws Exception {
        mockMvc.perform(post("/api/v1/ingest/milestones")
                        .header("X-API-Key", "demo-ingest-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[{\"employeeNumber\":\"EMP-ACTIVE-01\",\"competencyCode\":\"NO-SUCH\",\"achievedLevel\":1,\"effectiveDate\":\"2026-06-03\",\"status\":\"ACHIEVED\"}]"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.rejected").value(1));
    }
}
