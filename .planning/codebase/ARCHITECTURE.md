# Codebase: Architecture — SafraLogic Backend

## High-Level Pattern

The system follows a **Modular Monolith** architecture with strict **Hexagonal (Ports & Adapters)** isolation within each module.

## Module Boundaries

Current Bounded Contexts:
- `user`: Identity, roles, and Keycloak synchronization.
- `producer`: Producer/Owner CRM data.
- `farm`: Farm registration and geospatial metadata.
- `field`: Specific plots, soil types, and crop history.
- `operation`: Agricultural tasks and machinery tracking.
- `agrilibrary`: Knowledge base for pests, diseases, and technical rules.
- `ai`: Agentic pipeline for agronomic analysis.

## Internal Module Structure

Each module is partitioned into:
1. **API (Adapter)**: Spring Controllers, Request/Response DTOs, MapStruct Mappers.
2. **Application (Core)**: Facades, Services (Use Cases), and Domain Event Handlers.
3. **Domain (Core)**: Pure Entities (Lombok allowed), Port Interfaces, Domain Services.
4. **Infrastructure (Adapter)**: Persistence Adapters, Repository Interfaces, External Client Implementations.

## Core Rules

- **Dependency Rule**: Dependencies flow inward. API/Infrastructure → Application → Domain.
- **Identity Pattern**: Shared identity is the Keycloak UUID (String). Modules reference each other via this UUID or Internal Long IDs where mapped.
- **Security**: Stateless JWT validation enforced globally.

---
*Last updated: 2026-03-09*
