package com.safralogic.backend.modules.user.api.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

// DTO de requisição para atualização de senha
public record UpdatePasswordRequest(
        @Schema(description = "Nova senha do usuario", example = "NovaSenha@123")
        @NotBlank(message = "A senha é obrigatória")
        @Size(min = 8, max = 100, message = "A senha deve ter entre 8 e 100 caracteres")
        String password
) {
}
