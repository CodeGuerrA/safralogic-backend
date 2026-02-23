package com.safralogic.backend.modules.user.api.dto.request;

import jakarta.validation.constraints.NotBlank;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Payload para requisição de atualização de token.
 */
public record RefreshTokenRequest(
        @NotBlank(message = "Refresh token é obrigatório") @Schema(description = "Token de atualização (refresh token)", example = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...") String refreshToken) {
}
