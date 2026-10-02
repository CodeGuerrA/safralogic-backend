package com.safralogic.backend.modules.user.api.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

// DTO do primeiro acesso: a senha temporária prova a posse da conta (SEC-03)
public record UserSetPasswordRequest(
        @Schema(description = "Senha temporária recebida na criação da conta (prova de posse)", example = "Temp@123")
        @NotBlank(message = "A senha temporária é obrigatória")
        @Size(max = 100, message = "A senha deve ter no maximo 100 caracteres")
        String temporaryPassword,

        @Schema(description = "Nova senha permanente do usuario", example = "Senha@123")
        @NotBlank(message = "A nova senha é obrigatória")
        @Size(max = 100, message = "A senha deve ter no maximo 100 caracteres")
        @Pattern(
                regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@$!%*?&])[A-Za-z\\d@$!%*?&]{8,}$",
                message = "A senha deve ter no mínimo 8 caracteres, conter ao menos uma letra maiúscula, uma letra minúscula, um número e um caractere especial"
        )
        String newPassword
) {
}
