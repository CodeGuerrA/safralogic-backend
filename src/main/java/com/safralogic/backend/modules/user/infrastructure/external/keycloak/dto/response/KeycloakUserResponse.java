package com.safralogic.backend.modules.user.infrastructure.external.keycloak.dto.response;

public record KeycloakUserResponse(
                String userId,
                String temporaryPassword) {
}
