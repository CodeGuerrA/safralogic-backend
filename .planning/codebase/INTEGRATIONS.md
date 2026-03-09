# Codebase: Integrations — SafraLogic Backend

## Identity & Access Management (IAM)

### Keycloak
- **Role**: Identity Provider (IdP).
- **Integration**: Spring Security OAuth2 Resource Server.
- **Identity Pattern**: `Authentication.getName()` retrieves the Keycloak UUID (`sub`), used as the primary identifier across all modules.
- **Conversion**: `JwtAuthConverter` maps Keycloak roles to Spring Security `GrantedAuthority`.

## Artificial Intelligence

### OpenAI (via Spring AI)
- **Model**: GPT-4o / GPT-4o-mini.
- **Streaming**: Implemented using SSE (Server-Sent Events) via `reactor.core.publisher.Flux`.

### MCP (Model Context Protocol)
- **Servers**: `agronomia` (Python SSE).
- **Integration**: `McpSyncClient` provided as `ToolCallback` to Spring AI.

## Infrastructure Sidecars

### Evolution API (WhatsApp)
- **Status**: ⚠️ **INFRASTRUCTURE ONLY**.
- **Details**: Present in `docker-compose.yml` but Java backend integration is not yet implemented.

### Redis
- **Role**: Caching and potentially session storage.

---
*Last updated: 2026-03-09*
