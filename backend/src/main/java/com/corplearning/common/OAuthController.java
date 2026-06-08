package com.corplearning.common;

import io.jsonwebtoken.Claims;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/v1/oauth")
public class OAuthController {

    private final JwtService jwtService;

    private static final Map<String, DemoAccount> ACCOUNTS = Map.of(
            "lnd.admin", new DemoAccount("demo", UserRole.LND_ADMIN, "Alex Admin", null),
            "trainer", new DemoAccount("demo", UserRole.TRAINER, "Sarah Jenkins", null),
            "compliance", new DemoAccount("demo", UserRole.COMPLIANCE, "Chris Compliance", null),
            "integrator", new DemoAccount("demo", UserRole.INTEGRATOR, "Dev Integrator", null),
            "employee", new DemoAccount("demo", UserRole.EMPLOYEE, "Alex Morgan", "EMP-ACTIVE-01"),
            "employee.risk", new DemoAccount("demo", UserRole.EMPLOYEE, "Sam Rivera", "EMP-RISK-SCR-01"),
            "line.manager", new DemoAccount("demo", UserRole.LINE_MANAGER, "Morgan Supervisor", "EMP-MGR-01")
    );

    public OAuthController(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @PostMapping("/token")
    public ResponseEntity<Map<String, Object>> token(@RequestBody Map<String, String> body) {
        String grantType = body.getOrDefault("grant_type", "password");
        if (!"password".equals(grantType)) {
            return ResponseEntity.badRequest().body(Map.of("error", "unsupported_grant_type",
                    "error_description", "Only grant_type=password is supported in POC"));
        }
        String username = body.get("username");
        String password = body.get("password");
        DemoAccount account = ACCOUNTS.get(username);
        if (account == null || !account.password.equals(password)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "invalid_grant", "error_description", "Invalid username or password"));
        }
        String accessToken = jwtService.createToken(account.role, username, account.displayName, account.employeeNumber);
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("access_token", accessToken);
        response.put("token_type", "Bearer");
        response.put("expires_in", 3600);
        response.put("role", account.role.name());
        response.put("name", account.displayName);
        response.put("employeeNumber", account.employeeNumber);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/userinfo")
    public ResponseEntity<Map<String, Object>> userInfo(@RequestHeader("Authorization") String auth) {
        Optional<Claims> claims = jwtService.parseToken(auth.replace("Bearer ", ""));
        return claims.map(c -> ResponseEntity.ok(jwtService.tokenMetadata(c)))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED).build());
    }

    private static final class DemoAccount {
        final String password;
        final UserRole role;
        final String displayName;
        final String employeeNumber;

        DemoAccount(String password, UserRole role, String displayName, String employeeNumber) {
            this.password = password;
            this.role = role;
            this.displayName = displayName;
            this.employeeNumber = employeeNumber;
        }
    }
}
