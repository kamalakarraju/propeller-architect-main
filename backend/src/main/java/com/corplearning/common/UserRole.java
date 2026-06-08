package com.corplearning.common;

import java.util.Arrays;
import java.util.Collections;
import java.util.Set;

public enum UserRole {
    LND_ADMIN,
    TRAINER,
    COMPLIANCE,
    INTEGRATOR,
    EMPLOYEE,
    LINE_MANAGER;

    public static UserRole parse(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return UserRole.valueOf(value.trim().toUpperCase().replace('-', '_').replace(' ', '_'));
    }

    public boolean canAccessApi(String uri, String method) {
        if (uri.startsWith("/api/v1/ingest")) {
            return this == INTEGRATOR;
        }
        if (uri.startsWith("/api/v1/auth") || uri.startsWith("/api/v1/oauth")) {
            return true;
        }
        if (uri.startsWith("/api/v1/notifications")) {
            return this == LND_ADMIN || this == TRAINER || this == COMPLIANCE;
        }
        if (uri.startsWith("/api/v1/competencies") || uri.startsWith("/api/v1/competency-requirements")) {
            return this == LND_ADMIN;
        }
        switch (this) {
            case LND_ADMIN:
                return true;
            case TRAINER:
                return trainerAccess(uri, method);
            case COMPLIANCE:
                return complianceAccess(uri, method);
            case INTEGRATOR:
                return uri.startsWith("/api/v1/dashboard/ingestion-errors")
                        || uri.startsWith("/api/v1/ingestion-errors");
            case EMPLOYEE:
                return uri.startsWith("/api/v1/profiles/me")
                        || uri.startsWith("/api/v1/notifications");
            case LINE_MANAGER:
                return lineManagerAccess(uri, method);
            default:
                return false;
        }
    }

    private boolean lineManagerAccess(String uri, String method) {
        if ("POST".equals(method) || "PUT".equals(method) || "PATCH".equals(method) || "DELETE".equals(method)) {
            if (uri.startsWith("/api/v1/rules") || uri.startsWith("/api/v1/interventions")) {
                return false;
            }
        }
        if (uri.startsWith("/api/v1/dashboard/team")) return true;
        if (uri.startsWith("/api/v1/risk/at-risk")) return "GET".equals(method);
        if (uri.startsWith("/api/v1/profiles")) return "GET".equals(method);
        return false;
    }

    private boolean trainerAccess(String uri, String method) {
        if (uri.startsWith("/api/v1/dashboard/trainer")) return true;
        if (uri.startsWith("/api/v1/profiles")) return "GET".equals(method);
        if (uri.startsWith("/api/v1/risk/at-risk")) return "GET".equals(method);
        if (uri.startsWith("/api/v1/interventions")) return true;
        if (uri.startsWith("/api/v1/employees")) return "GET".equals(method);
        return false;
    }

    private boolean complianceAccess(String uri, String method) {
        if (uri.startsWith("/api/v1/dashboard/compliance")) return true;
        if (uri.startsWith("/api/v1/reports")) return true;
        if (uri.startsWith("/api/v1/audit")) return true;
        if (uri.startsWith("/api/v1/risk/at-risk")) return "GET".equals(method);
        if (uri.startsWith("/api/v1/profiles")) return "GET".equals(method);
        return false;
    }

    public Set<UserRole> allowedLoginRoles() {
        return Collections.unmodifiableSet(Arrays.stream(values()).collect(java.util.stream.Collectors.toSet()));
    }
}
