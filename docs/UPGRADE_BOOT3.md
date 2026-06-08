# Boot 3 / Java 17 upgrade path (Step 10.3)

This POC runs on **Spring Boot 2.7.18** and **Java 11**. A dedicated upgrade branch should:

1. Bump `pom.xml` parent to Spring Boot 3.2+ and `java.version` to 17.
2. Replace `javax.*` imports with `jakarta.*` (Servlet, JPA, Validation).
3. Update Spring Security if introduced; migrate springdoc to `springdoc-openapi-starter-webmvc-ui` 2.x.
4. Run `mvn test` and fix deprecations.
5. Update Dockerfile base image to `eclipse-temurin:17-jre`.
6. Re-run smoke script and employer demo checklist.

Track progress on branch `upgrade/boot3` — not merged into main demo path until CI is green.
