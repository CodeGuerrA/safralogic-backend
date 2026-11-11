package com.safralogic.backend.modules.user.api.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.media.Schema;

public record ResetPasswordRequest(
        @Schema(description = "Email do usuário", example = "user@example.com") @NotBlank(message = "Email é obrigatório") @Email(message = "Email inválido") String email,

        @Schema(description = "Código de recuperação de 6 dígitos", example = "123456") @NotBlank(message = "Código é obrigatório") @Size(min = 6, max = 6, message = "Código deve ter 6 dígitos") String code,

        @Schema(description = "Nova senha", example = "NewStrongPassword123!") @NotBlank(message = "Nova senha é obrigatória") @Size(min = 8, max = 100, message = "A senha deve ter entre 8 e 100 caracteres") String newPassword) {
}
