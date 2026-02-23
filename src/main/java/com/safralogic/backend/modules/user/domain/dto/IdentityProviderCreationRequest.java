package com.safralogic.backend.modules.user.domain.dto;

public record IdentityProviderCreationRequest(
        String username,
        String email,
        String firstName,
        String lastName) {
}
