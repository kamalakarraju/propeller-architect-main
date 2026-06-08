package com.corplearning.common;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Optional;

@Component
@Order(2)
public class RoleAuthFilter extends OncePerRequestFilter {

    @Value("${corp-learning.rbac.enabled:false}")
    private boolean rbacEnabled;

    private final JwtService jwtService;

    public RoleAuthFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String uri = request.getRequestURI();
        if (!rbacEnabled || !uri.startsWith("/api/v1/") || uri.startsWith("/api/v1/ingest")
                || uri.startsWith("/api/v1/openapi") || uri.startsWith("/api/v1/auth")
                || uri.startsWith("/api/v1/oauth")) {
            chain.doFilter(request, response);
            return;
        }

        UserRole role = resolveRole(request);
        if (role == null || !role.canAccessApi(uri, request.getMethod())) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType("application/json");
            response.getWriter().write("{\"error\":\"Forbidden — Bearer token or X-User-Role required\"}");
            return;
        }
        request.setAttribute("userRole", role);
        enrichFromJwt(request);
        chain.doFilter(request, response);
    }

    private void enrichFromJwt(HttpServletRequest request) {
        String auth = request.getHeader("Authorization");
        if (auth == null || !auth.startsWith("Bearer ")) return;
        jwtService.parseToken(auth.substring(7).trim()).ifPresent(claims -> {
            request.setAttribute("oauthSubject", claims.getSubject());
            String empNo = claims.get("employeeNumber", String.class);
            if (empNo != null && !empNo.isBlank()) {
                request.setAttribute("employeeNumber", empNo);
            }
        });
    }

    private UserRole resolveRole(HttpServletRequest request) {
        Optional<UserRole> fromJwt = jwtService.roleFromBearer(request.getHeader("Authorization"));
        if (fromJwt.isPresent()) {
            return fromJwt.get();
        }
        return UserRole.parse(request.getHeader("X-User-Role"));
    }
}
