# Codebase: Concerns — SafraLogic Backend

## Technical Debt

### Database Management
- **Issue**: Lack of Flyway/Liquibase.
- **Risk**: Implicit schema mutations at startup (`hibernate.ddl-auto=update`) are dangerous for production.
- **Action**: Introduce Flyway (Scheduled for Phase 4).

### Integration Gaps
- **Evolution API**: Sidecar exists in infrastructure but is NOT integrated into the Java backend.
- **AI Coverage**: Core product differentiator (AI Agent) has zero automated test coverage.

## Critical Risks

### WhatsApp Bans
- **Concern**: High risk of number blocking when implementing campaign features.
- **Mitigation**: Must implement strict delays, typing simulations, and instance rotation in future phases.

### Security (PII)
- **Concern**: Potential exposure of producer/user data in logs.
- **Mitigation**: Ongoing monitoring of `StringSanitizer` usage and logging levels.

---
*Last updated: 2026-03-09*
