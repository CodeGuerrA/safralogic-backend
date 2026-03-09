# Codebase: Structure — SafraLogic Backend

## Project Layout

```text
src/main/java/com/safralogic/backend/
├── shared/                 # Cross-cutting concerns
│   ├── config/             # Spring Configuration (Security, Keycloak, Beans)
│   ├── exception/          # Global Exception Handling & Error DTOs
│   └── util/               # Common Utilities
└── modules/                # Domain-specific modules
    ├── user/               # Identity Module
    ├── producer/           # CRM Module
    ├── farm/               # Farm Management
    ├── field/              # Field/Plot Management
    ├── operation/          # Task Tracking
    ├── agrilibrary/        # Technical Knowledge Base
    └── ai/                 # AI Orchestration (Supervisor/Expert/Reviewer)
```

## Internal Module Blueprint

Example: `modules/agrilibrary/`
- `api/`:
    - `controller/`: REST endpoints.
    - `dto/`: Request/Response records.
    - `mapper/`: MapStruct interfaces.
- `application/`:
    - `facade/`: Main entry point for the module.
    - `service/`: Domain-specific use cases.
- `domain/`:
    - `entity/`: Pure business models.
    - `port/`: Output interface definitions.
- `infrastructure/`:
    - `adapter/`: Persistence and external implementation.
    - `repository/`: Spring Data JPA interfaces.

---
*Last updated: 2026-03-09*
