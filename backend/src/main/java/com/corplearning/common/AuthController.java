package com.corplearning.common;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    @GetMapping("/roles")
    public List<Map<String, String>> roles() {
        return Arrays.stream(UserRole.values())
                .map(r -> {
                    Map<String, String> m = new LinkedHashMap<>();
                    m.put("id", r.name());
                    m.put("label", r.name().replace('_', ' '));
                    return m;
                })
                .collect(Collectors.toList());
    }

    @GetMapping("/demo-users")
    public List<Map<String, String>> demoUsers() {
        return List.of(
                user("LND_ADMIN", "Alex Admin", "L&D Administrator", "lnd.admin", null),
                user("TRAINER", "Sarah Jenkins", "Trainer — Operations", "trainer", null),
                user("COMPLIANCE", "Chris Compliance", "Compliance Officer", "compliance", null),
                user("INTEGRATOR", "Dev Integrator", "System Integrator", "integrator", null),
                user("EMPLOYEE", "Alex Morgan", "Employee self-view (EMP-ACTIVE-01)", "employee", "EMP-ACTIVE-01"),
                user("LINE_MANAGER", "Morgan Supervisor", "Line manager team view (EMP-MGR-01)", "line.manager", "EMP-MGR-01")
        );
    }

    private static Map<String, String> user(String role, String name, String description,
                                            String oauthUsername, String employeeNumber) {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("role", role);
        m.put("name", name);
        m.put("description", description);
        m.put("oauthUsername", oauthUsername);
        if (employeeNumber != null) {
            m.put("employeeNumber", employeeNumber);
        }
        return m;
    }
}
