package com.safralogic.backend.modules.user.api.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

import io.swagger.v3.oas.annotations.media.Schema;

// DTO de requisição para atualização de email
public record UpdateEmailRequest(
        @Schema(description = "Novo email do usuario", example = "joao@email.com")
        @NotBlank(message = "O email é obrigatório")
        @Email(message = "O email deve ser válido")
        String email
) {
}
