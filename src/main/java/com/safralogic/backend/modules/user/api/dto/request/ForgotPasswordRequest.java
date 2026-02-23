package com.safralogic.backend.modules.user.api.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import io.swagger.v3.oas.annotations.media.Schema;

public record ForgotPasswordRequest(
        @Schema(description = "Email do usuário", example = "user@example.com") @NotBlank(message = "Email é obrigatório") @Email(message = "Email inválido") String email) {
}
