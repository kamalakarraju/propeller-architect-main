package com.corplearning.common;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CompetencyAdminIntegrationTest {

    @Autowired
    private TestRestTemplate rest;

    @Test
    void createCompetencyThenIngestMilestone() {
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-User-Role", "LND_ADMIN");
        headers.set("Content-Type", "application/json");

        Map<String, Object> created = rest.exchange(
                "/api/v1/competencies",
                HttpMethod.POST,
                new HttpEntity<>(Map.of(
                        "code", "TEST-CAT-01",
                        "name", "Test Catalog Competency",
                        "maxLevel", 3
                ), headers),
                Map.class).getBody();

        assertEquals("TEST-CAT-01", created.get("code"));

        Map<String, Object> ingestResult = rest.exchange(
                "/api/v1/ingest/milestones",
                HttpMethod.POST,
                new HttpEntity<>(List.of(Map.of(
                        "employeeNumber", "EMP-ACTIVE-01",
                        "competencyCode", "TEST-CAT-01",
                        "achievedLevel", 1,
                        "effectiveDate", LocalDate.now().toString(),
                        "status", "ACHIEVED"
                )), ingestHeaders()),
                Map.class).getBody();

        assertEquals(1, ingestResult.get("accepted"));

        Map[] catalog = rest.exchange(
                "/api/v1/competencies",
                HttpMethod.GET,
                new HttpEntity<>(headers),
                Map[].class).getBody();

        boolean found = false;
        for (Map c : catalog) {
            if ("TEST-CAT-01".equals(c.get("code"))) found = true;
        }
        assertTrue(found);
    }

    private static HttpHeaders ingestHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-API-Key", "demo-ingest-key");
        headers.set("Content-Type", "application/json");
        return headers;
    }
}
