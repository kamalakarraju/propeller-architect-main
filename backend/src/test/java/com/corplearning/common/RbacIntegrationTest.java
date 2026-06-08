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
import org.springframework.test.context.TestPropertySource;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = "corp-learning.rbac.enabled=true")
class RbacIntegrationTest {

    @Autowired
    private TestRestTemplate rest;

    @Autowired
    private JwtService jwtService;

    @Test
    void missingRoleHeaderReturns403() {
        ResponseEntity<String> res = rest.getForEntity("/api/v1/dashboard/lnd", String.class);
        assertEquals(HttpStatus.FORBIDDEN, res.getStatusCode());
    }

    @Test
    void lndAdminCanAccessLndDashboard() {
        ResponseEntity<Map> res = rest.exchange(
                "/api/v1/dashboard/lnd",
                HttpMethod.GET,
                entityWithRole("LND_ADMIN"),
                Map.class);
        assertEquals(HttpStatus.OK, res.getStatusCode());
        assertTrue(res.getBody().containsKey("activeEmployees"));
    }

    @Test
    void trainerCanAccessTrainerDashboardButNotLnd() {
        assertEquals(HttpStatus.OK, rest.exchange(
                "/api/v1/dashboard/trainer?department=Operations",
                HttpMethod.GET,
                entityWithRole("TRAINER"),
                Map.class).getStatusCode());

        assertEquals(HttpStatus.FORBIDDEN, rest.exchange(
                "/api/v1/dashboard/lnd",
                HttpMethod.GET,
                entityWithRole("TRAINER"),
                String.class).getStatusCode());
    }

    @Test
    void complianceCanAccessComplianceDashboardAndReports() {
        assertEquals(HttpStatus.OK, rest.exchange(
                "/api/v1/dashboard/compliance",
                HttpMethod.GET,
                entityWithRole("COMPLIANCE"),
                Map.class).getStatusCode());

        assertEquals(HttpStatus.FORBIDDEN, rest.exchange(
                "/api/v1/rules",
                HttpMethod.GET,
                entityWithRole("COMPLIANCE"),
                String.class).getStatusCode());

        assertEquals(HttpStatus.FORBIDDEN, rest.exchange(
                "/api/v1/rules",
                HttpMethod.POST,
                entityWithRoleAndBody("COMPLIANCE", Map.of("ruleId", "R-X", "name", "x", "definitionJson", "{}")),
                String.class).getStatusCode());
    }

    @Test
    void trainerAtRiskListIsCohortScoped() {
        HttpEntity<Void> trainer = entityWithRole("TRAINER");
        HttpEntity<Void> admin = entityWithRole("LND_ADMIN");
        Map[] trainerRows = rest.exchange("/api/v1/risk/at-risk", HttpMethod.GET, trainer, Map[].class).getBody();
        Map[] adminRows = rest.exchange("/api/v1/risk/at-risk", HttpMethod.GET, admin, Map[].class).getBody();
        assertTrue(trainerRows.length <= adminRows.length);
        assertTrue(trainerRows.length > 0);
        for (Map row : trainerRows) {
            assertEquals("Operations", row.get("department"));
        }
    }

    @Test
    void employeeCannotViewOtherEmployeeProfile() {
        String token = jwtService.createToken(UserRole.EMPLOYEE, "employee", "Alex Morgan", "EMP-ACTIVE-01");
        HttpHeaders headers = new HttpHeaders();
        headers.set("Authorization", "Bearer " + token);
        headers.set("X-User-Role", "EMPLOYEE");

        assertEquals(HttpStatus.OK, rest.exchange(
                "/api/v1/profiles/me?employeeNumber=EMP-ACTIVE-01",
                HttpMethod.GET,
                new HttpEntity<>(headers),
                Map.class).getStatusCode());

        assertEquals(HttpStatus.FORBIDDEN, rest.exchange(
                "/api/v1/profiles/me?employeeNumber=EMP-RISK-ATT-01",
                HttpMethod.GET,
                new HttpEntity<>(headers),
                String.class).getStatusCode());

        assertEquals(HttpStatus.FORBIDDEN, rest.exchange(
                "/api/v1/profiles/2",
                HttpMethod.GET,
                new HttpEntity<>(headers),
                String.class).getStatusCode());
    }

    @Test
    void integratorCanAccessIngestionErrors() {
        assertEquals(HttpStatus.OK, rest.exchange(
                "/api/v1/ingestion-errors",
                HttpMethod.GET,
                entityWithRole("INTEGRATOR"),
                String.class).getStatusCode());

        assertEquals(HttpStatus.FORBIDDEN, rest.exchange(
                "/api/v1/dashboard/lnd",
                HttpMethod.GET,
                entityWithRole("INTEGRATOR"),
                String.class).getStatusCode());
    }

    @Test
    void employeeCanAccessSelfProfileOnly() {
        assertEquals(HttpStatus.OK, rest.exchange(
                "/api/v1/profiles/me?employeeNumber=EMP-ACTIVE-01",
                HttpMethod.GET,
                entityWithRole("EMPLOYEE"),
                Map.class).getStatusCode());

        assertEquals(HttpStatus.FORBIDDEN, rest.exchange(
                "/api/v1/profiles",
                HttpMethod.GET,
                entityWithRole("EMPLOYEE"),
                String.class).getStatusCode());
    }

    private static HttpEntity<Void> entityWithRole(String role) {
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-User-Role", role);
        return new HttpEntity<>(headers);
    }

    private static HttpEntity<Map<String, Object>> entityWithRoleAndBody(String role, Map<String, Object> body) {
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-User-Role", role);
        headers.set("Content-Type", "application/json");
        return new HttpEntity<>(body, headers);
    }
}
