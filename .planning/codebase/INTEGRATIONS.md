# External Integrations

**Analysis Date:** 2026-03-09

## APIs & External Services

**AI / LLM:**
- OpenAI API — Powers all AI agents
  - SDK/Client: `spring-ai-openai-spring-boot-starter` (Spring AI 1.0.0-M6)
  - Models used: `gpt-4o-mini` (Supervisor/Router agent), `gpt-4o` (AgronomicExpertWorker)
  - Auth: `OPENAI_API_KEY` environment variable → `spring.ai.openai.api-key` property
  - Key files: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/SpringAiAgentAdapter.java`, `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/workers/AgronomicExpertWorker.java`, `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/workers/ReviewerAgentWorker.java`

**MCP (Model Context Protocol) — Agronomic Tools:**
- Python MCP server — 10 certified agronomic calculation tools (Cerrado/Embrapa manual)
  - SDK/Client: `spring-ai-mcp` + `io.modelcontextprotocol.client.McpSyncClient`
  - Transport: SSE (Server-Sent Events) via `HttpClientSseClientTransport` to `/sse` endpoint
  - Connection: `mcp.agronomia.server-url` property → env var `MCP_AGRONOMIA_SERVER_URL` (default: `http://localhost:3000`)
  - Auth: None (internal network only)
  - Fault tolerance: Startup failure is non-fatal — server logs warning and continues without tools
  - Key files: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/mcp/McpClientConfig.java`, `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/mcp/McpProperties.java`, `src/main/java/com/safralogic/backend/modules/ai/infrastructure/adapter/mcp/McpToolLoggingWrapper.java`
  - MCP server source: `/home/carlos-garcia/Documentos/mcp_agronomia/`

**WhatsApp (Evolution API) — Infrastructure level:**
- Evolution API (`evoapicloud/evolution-api:homolog`) — WhatsApp messaging gateway
  - Configured in `docker-compose.yml` to send webhook events to `http://backend:8082/api/webhook/evolution`
  - Auth: `EVOLUTION_API_KEY` environment variable
  - NOTE: The webhook receiving endpoint (`/api/webhook/evolution`) is configured in `docker-compose.yml` but no corresponding Java controller was found in the current source tree — this endpoint may be planned but not yet implemented

## Data Storage

**Databases:**
- PostgreSQL 16.11-alpine — Primary application database
  - Container: `safralogic-postgres`, port `5433:5432`
  - Database name: `safralogic`
  - Connection env vars: `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`
  - Connection property: `spring.datasource.url` (default: `jdbc:postgresql://localhost:5433/safralogic`)
  - Client: Spring Data JPA / Hibernate with `PostgreSQLDialect`
  - DDL: `spring.jpa.hibernate.ddl-auto=update` (auto-migrates on startup)

- MySQL 8.4.7 — Used exclusively by Keycloak for its own internal storage
  - Container: `safralogic-keycloak-db`, port `3307:3306`
  - Not accessed by the Java backend directly

- PostgreSQL 17.7 — Used exclusively by Evolution API (WhatsApp gateway)
  - Container: `safralogic-evolution-db`, port `5434:5432`
  - Not accessed by the Java backend directly

**File Storage:**
- MinIO (`minio/minio:RELEASE.2024-03-30T09-41-56Z`) — S3-compatible object storage, running in Docker
  - Ports: `9000` (API), `9001` (Console)
  - Container: `safralogic-minio`
  - NOTE: MinIO is provisioned in `docker-compose.yml` but no Java SDK integration (AWS S3 SDK or MinIO client) was found in `pom.xml` or source files — file upload/download not yet implemented in backend

**Caching:**
- Redis (via Evolution API stack) — Used by Evolution API for WhatsApp message caching
  - Container: `safralogic-evolution-redis`, port `6380:6379`
  - Not the same Redis instance used by the Java backend

- Redis (application Redis) — Used by Java backend for password recovery code storage
  - Connection env vars: `REDIS_HOST` (default: `evolution-redis`), `REDIS_PORT` (default: `6379`)
  - Properties: `spring.data.redis.host`, `spring.data.redis.port`
  - Client: `StringRedisTemplate` from Spring Data Redis
  - Key pattern: `password-recovery:{email}` with TTL-based expiration
  - Key file: `src/main/java/com/safralogic/backend/modules/user/infrastructure/external/redis/adapter/RedisPasswordRecoveryCodeAdapter.java`

## Authentication & Identity

**Auth Provider:**
- Keycloak 26.0.7 — Identity and Access Management
  - Container: `safralogic-keycloak`, port `8081:8080`
  - Backend database: MySQL (`safralogic-keycloak-db`)
  - Realm: `safralogic-realm`
  - Client: `safralogic-client`

  **Two integration modes:**

  1. Admin API (user management) — `keycloak-admin-client` SDK
     - Creates, updates, deletes, reactivates users in Keycloak
     - Assigns and removes roles
     - Auth: admin credentials via `KEYCLOAK_ADMIN_USERNAME`, `KEYCLOAK_ADMIN_PASSWORD`
     - Config record: `src/main/java/com/safralogic/backend/modules/user/infrastructure/external/keycloak/config/KeycloakPropertiesAdmin.java`
     - Entry point: `src/main/java/com/safralogic/backend/shared/config/keycloak/KeycloakConfig.java`
     - Adapters: `src/main/java/com/safralogic/backend/modules/user/infrastructure/external/keycloak/adapter/`

  2. OAuth2 Resource Server (token validation) — Spring Security OAuth2
     - Validates JWT Bearer tokens on all protected endpoints
     - JWK Set URI: `${JWT_JWK_SET_URI}` (default: `http://localhost:8081/realms/safralogic-realm/protocol/openid-connect/certs`)
     - Issuer URI: `${JWT_ISSUER_URI}` (default: `http://localhost:8081/realms/safralogic-realm`)
     - JWT decoder: `NimbusJwtDecoder.withJwkSetUri()`
     - Auth converter: `src/main/java/com/safralogic/backend/shared/config/security/JwtAuthConverter.java`
     - Security config: `src/main/java/com/safralogic/backend/shared/config/security/SecurityConfig.java`

  3. Direct authentication (login/refresh/logout) — Keycloak token endpoint via HTTP
     - Grant type: `password` (Resource Owner Password Credentials)
     - Client secret: `KEYCLOAK_CLIENT_SECRET` env var
     - Config record: `src/main/java/com/safralogic/backend/modules/user/infrastructure/external/keycloak/config/KeycloakPropertiesClient.java`
     - HTTP layer: `src/main/java/com/safralogic/backend/modules/user/infrastructure/external/keycloak/http/KeycloakHttpExecutor.java`

## Monitoring & Observability

**Error Tracking:**
- Not detected (no Sentry, Datadog, or similar SDK)

**Logs:**
- SLF4J + Logback (via Spring Boot default) — `@Slf4j` used throughout all components
- No centralized log shipping configured

**Health Checks:**
- Spring Boot Actuator endpoints: `/actuator/health`, `/actuator/info`
- Docker HEALTHCHECK in `Dockerfile`: polls `http://localhost:8082/actuator/health` every 30s

## CI/CD & Deployment

**Hosting:**
- Docker Compose orchestration (`docker-compose.yml`) — full stack definition
- No cloud provider configuration detected (no AWS, GCP, Azure manifests)
- No Kubernetes manifests detected

**CI Pipeline:**
- Not detected (no `.github/workflows/`, `.gitlab-ci.yml`, or similar)

## Email (SMTP)

**Email Provider:**
- SMTP (default configured for Gmail `smtp.gmail.com:587`)
  - Auth: `SMTP_USERNAME`, `SMTP_PASSWORD` env vars
  - Properties: `spring.mail.*`
  - Client: `JavaMailSender` from `spring-boot-starter-mail`
  - Templates: Thymeleaf HTML templates in `src/main/resources/templates/email/` (welcome, password recovery)
  - Retry: Spring Retry with 3 attempts, exponential backoff (2s, 4s, 8s)
  - Async thread pool: 5 core threads, 10 max, queue 25 (`email.async.*` properties)
  - Key files: `src/main/java/com/safralogic/backend/modules/user/infrastructure/external/email/service/EmailSenderService.java`, `src/main/java/com/safralogic/backend/modules/user/infrastructure/external/email/strategy/`

## Webhooks & Callbacks

**Incoming:**
- `POST /api/webhook/evolution` — Configured in `docker-compose.yml` as Evolution API's global webhook target for WhatsApp events
  - NOTE: No controller implementing this endpoint was found in the Java source — endpoint appears to be planned but not yet implemented

**Outgoing:**
- None detected from the Java backend

## Environment Configuration

**Required env vars (no defaults — must be set):**
- `SPRING_DATASOURCE_PASSWORD` — PostgreSQL password
- `KEYCLOAK_ADMIN_PASSWORD` — Keycloak admin password
- `KC_BOOTSTRAP_ADMIN_PASSWORD` — Keycloak bootstrap admin (docker-compose only)
- `KEYCLOAK_CLIENT_SECRET` — OAuth2 client secret for backend client
- `OPENAI_API_KEY` — OpenAI API key
- `SMTP_USERNAME` — SMTP email username
- `SMTP_PASSWORD` — SMTP email password

**Optional env vars (with defaults):**
- `MCP_AGRONOMIA_SERVER_URL` — MCP server URL (default: `http://localhost:3000`)
- `SPRING_DATASOURCE_URL` — DB URL (default: `jdbc:postgresql://localhost:5433/safralogic`)
- `KEYCLOAK_SERVER_URL` — Keycloak URL (default: `http://localhost:8081`)
- `REDIS_HOST` / `REDIS_PORT` — Redis connection (defaults: `evolution-redis`, `6379`)
- `JWT_ISSUER_URI` / `JWT_JWK_SET_URI` — JWT validation URIs

**Secrets location:**
- Runtime environment variables only (`.env` file for docker-compose local development)
- No secrets committed to repository

---

*Integration audit: 2026-03-09*
