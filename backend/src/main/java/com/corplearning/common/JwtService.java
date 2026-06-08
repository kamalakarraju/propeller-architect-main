package com.corplearning.common;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.time.Instant;
import java.util.Date;
import java.util.Map;
import java.util.Optional;

@Service
public class JwtService {

    @Value("${corp-learning.oauth.jwt-secret:corp-learning-poc-jwt-secret-key-min-32-chars}")
    private String secret;

    @Value("${corp-learning.oauth.token-ttl-seconds:3600}")
    private long ttlSeconds;

    private Key signingKey;

    @PostConstruct
    void init() {
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < 32) {
            keyBytes = (secret + "-padding-to-32-bytes-minimum").getBytes(StandardCharsets.UTF_8);
        }
        signingKey = Keys.hmacShaKeyFor(keyBytes);
    }

    public String createToken(UserRole role, String subject, String displayName, String employeeNumber) {
        Instant now = Instant.now();
        var builder = Jwts.builder()
                .setSubject(subject)
                .setIssuedAt(Date.from(now))
                .setExpiration(Date.from(now.plusSeconds(ttlSeconds)))
                .claim("role", role.name())
                .claim("name", displayName);
        if (employeeNumber != null && !employeeNumber.isBlank()) {
            builder.claim("employeeNumber", employeeNumber);
        }
        return builder.signWith(signingKey, SignatureAlgorithm.HS256).compact();
    }

    public Optional<Claims> parseToken(String token) {
        try {
            Claims claims = Jwts.parserBuilder()
                    .setSigningKey(signingKey)
                    .build()
                    .parseClaimsJws(token)
                    .getBody();
            return Optional.of(claims);
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    public Optional<UserRole> roleFromBearer(String authorizationHeader) {
        if (authorizationHeader == null || !authorizationHeader.startsWith("Bearer ")) {
            return Optional.empty();
        }
        String token = authorizationHeader.substring(7).trim();
        return parseToken(token)
                .map(c -> UserRole.parse(c.get("role", String.class)));
    }

    public Map<String, Object> tokenMetadata(Claims claims) {
        return Map.of(
                "sub", claims.getSubject(),
                "role", claims.get("role"),
                "name", claims.get("name"),
                "exp", claims.getExpiration().getTime()
        );
    }
}
