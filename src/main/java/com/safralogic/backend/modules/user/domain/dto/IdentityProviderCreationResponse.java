package com.safralogic.backend.modules.user.domain.dto;

public record IdentityProviderCreationResponse(
        String userId,
        String temporaryPassword) {
}
