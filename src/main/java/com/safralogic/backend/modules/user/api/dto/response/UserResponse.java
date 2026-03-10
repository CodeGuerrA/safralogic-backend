package com.safralogic.backend.modules.user.api.dto.response;

import com.safralogic.backend.modules.user.domain.enums.UserRole;

import io.swagger.v3.oas.annotations.media.Schema;

// DTO de resposta com dados do usuário
public record UserResponse(
        @Schema(description = "ID do usuario (Keycloak ID)", example = "550e8400-e29b-41d4-a716-446655440000") String id,

        @Schema(description = "Nome de usuario", example = "joao.silva") String username,

        @Schema(description = "Primeiro nome", example = "João") String firstName,

        @Schema(description = "Sobrenome", example = "Silva") String lastName,

        @Schema(description = "Email do usuario", example = "joao.silva@email.com") String email,

        @Schema(description = "Cargo do usuário", example = "AGRONOMO") UserRole role) {
}
