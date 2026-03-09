# Technology Stack

**Analysis Date:** 2026-03-09

## Languages

**Primary:**
- Java 21 - All backend application code (`src/main/java/`)

**Secondary:**
- Python - MCP agronomic calculations server (external, at `/home/carlos-garcia/Documentos/mcp_agronomia/`)
- HTML (Thymeleaf templates) - Email templates (`src/main/resources/templates/email/`)

## Runtime

**Environment:**
- JVM — Eclipse Temurin 21 (JDK for build, JRE for runtime)
- Docker runtime: `eclipse-temurin:21-jre-alpine`

**Package Manager:**
- Maven via `mvnw` wrapper (Maven Wrapper 3.x)
- Lockfile: `pom.xml` (no `.mvn/wrapper/maven-wrapper.properties` lockfile equivalent)

## Frameworks

**Core:**
- Spring Boot 3.4.3 - Application framework, autoconfiguration, DI container
- Spring Security 6.x (via Boot parent) - OAuth2/JWT security, method-level authorization
- Spring Data JPA (Hibernate) - ORM for PostgreSQL
- Spring Data Redis - Redis cache/storage operations
- Spring WebFlux - Reactive streaming (SSE for AI agent responses via `Flux<String>`)
- Spring Web (MVC) - REST API controllers
- Spring Mail - SMTP email sending
- Spring Retry 2.0.11 - Automatic retry with exponential backoff (used in email sending)
- Thymeleaf - HTML email template rendering

**AI:**
- Spring AI 1.0.0-M6 - AI orchestration framework
  - `spring-ai-openai-spring-boot-starter` - OpenAI ChatClient integration
  - `spring-ai-mcp` - Model Context Protocol (MCP) client support

**Testing:**
- Spring Boot Test (JUnit 5, Mockito) - Unit and integration tests
- Spring Security Test - Security context mocking in tests
- H2 - In-memory database for test isolation

**Build/Dev:**
- Maven Compiler Plugin - Java 21 source/target with annotation processors
- Spring Boot Maven Plugin - Fat JAR packaging

## Key Dependencies

**Critical:**
- `spring-ai-openai-spring-boot-starter` (1.0.0-M6) - Powers all AI agent calls (ChatClient, streaming)
- `spring-ai-mcp` (1.0.0-M6) - MCP client for connecting to Python agronomic tools server
- `keycloak-admin-client` 26.0.7 - Programmatic user management in Keycloak (create, update, delete, assign roles)
- `spring-boot-starter-oauth2-resource-server` - JWT validation as OAuth2 resource server
- `java-jwt` 4.4.0 (Auth0) - JWT parsing utilities
- `io.modelcontextprotocol.client` (transitive via spring-ai-mcp) - MCP SSE transport (`HttpClientSseClientTransport`)

**Mapping and Code Generation:**
- MapStruct 1.6.3 - Compile-time mapper generation between domain and JPA entities
- Lombok 1.18.36 - Boilerplate reduction (`@RequiredArgsConstructor`, `@Slf4j`, `@Builder`, etc.)
- `lombok-mapstruct-binding` 0.2.0 - Annotation processor ordering for Lombok+MapStruct compatibility

**API Documentation:**
- `springdoc-openapi-starter-webmvc-ui` 2.8.4 - Swagger UI at `/swagger-ui.html`, OpenAPI docs at `/v3/api-docs`

**Infrastructure:**
- `jakarta.ws.rs-api` 4.0.0 - Required by Keycloak Admin Client for `javax.ws.rs.core.Response`
- `spring-boot-starter-validation` - Bean Validation (Jakarta Validation) for request DTOs
- `spring-boot-starter-actuator` - Health and info endpoints

## Configuration

**Environment:**
- Configured via `src/main/resources/application.properties`
- All secrets injected via environment variables; defaults provided for non-sensitive values
- Key required environment variables (no defaults — app fails without these):
  - `SPRING_DATASOURCE_PASSWORD` — PostgreSQL password
  - `KEYCLOAK_ADMIN_PASSWORD` — Keycloak admin credentials
  - `KEYCLOAK_CLIENT_SECRET` — OAuth2 client secret
  - `OPENAI_API_KEY` — OpenAI API key for AI agents
  - `SMTP_USERNAME` / `SMTP_PASSWORD` — SMTP email credentials

**Build:**
- `pom.xml` — Maven build definition with Spring Milestones repository (required for Spring AI 1.0.0-M6)
- `Dockerfile` — Multi-stage build: builder stage (`eclipse-temurin:21-jdk-alpine`) → runtime stage (`eclipse-temurin:21-jre-alpine`)
- `docker-compose.yml` — Full local stack orchestration

## Platform Requirements

**Development:**
- Java 21 JDK
- Docker and Docker Compose (for local service dependencies: PostgreSQL, Redis, Keycloak, MCP server)
- Maven (or use included `mvnw` wrapper)
- Access to Spring Milestones repository (`https://repo.spring.io/milestone`) — required for Spring AI M6

**Production:**
- Container-based deployment — Docker image built from `Dockerfile`
- Port `8082` exposed by the backend container
- Depends on healthy PostgreSQL (healthcheck enforced in `docker-compose.yml`)
- Depends on MCP agronomia server started (`mcp-agronomia` service)

---

*Stack analysis: 2026-03-09*
