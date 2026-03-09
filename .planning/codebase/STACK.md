# Codebase: Stack — SafraLogic Backend

## Core Technologies

| Layer | Technology | Version | Rationale |
|-------|------------|---------|-----------|
| **Language** | Java | 21 (LTS) | Modern features (Virtual Threads), long-term support. |
| **Framework** | Spring Boot | 3.4.3 | Latest stable release, robust for microservices/monoliths. |
| **Database** | PostgreSQL | Latest | Relational data storage for complex agricultural schemas. |
| **Identity** | Keycloak | 21+ | Centralized OIDC/OAuth2 security. |
| **Cache** | Redis | Latest | Fast caching and session management. |
| **AI** | Spring AI | 1.0.0-M6 | Integration with OpenAI and MCP. |
| **Rate Limit** | Bucket4j | 8.10.1 | In-process IP-based protection. |

## Supporting Tools

- **MapStruct**: Type-safe DTO-to-Entity mapping.
- **Lombok**: Reduced boilerplate (mandatory @RequiredArgsConstructor).
- **Maven**: Dependency management and build automation.
- **Docker**: Containerized infrastructure (docker-compose).

## Technical Standards

- **Hexagonal Architecture**: Strict separation of business logic from infra.
- **Pure Domain**: Entities isolated from framework logic.
- **PII Protection**: Masking and strict logging of sensitive data.

---
*Last updated: 2026-03-09*
