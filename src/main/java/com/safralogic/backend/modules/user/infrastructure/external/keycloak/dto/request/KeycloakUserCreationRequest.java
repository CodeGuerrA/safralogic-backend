package com.safralogic.backend.modules.user.infrastructure.external.keycloak.dto.request;

//  - Infrastructure DTOs (infrastructure/.../dto/) - específicos de cada sistema externo (Keycloak, Email). Mudam quando o provider externo muda, sem afetar
//domínio.
public record KeycloakUserCreationRequest(
                String username,
                String email,
                String firstName,
                String lastName) {
}
