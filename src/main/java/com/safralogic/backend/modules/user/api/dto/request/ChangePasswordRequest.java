package com.safralogic.backend.modules.user.api.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * DTO para requisição de alteração de senha.
 */
public record ChangePasswordRequest(
        @Schema(description = "Senha atual do usuário", example = "SenhaAntiga@123") @NotBlank(message = "A senha atual é obrigatória") String currentPassword,

        @Schema(description = "Nova senha desejada", example = "NovaSenha@123") @NotBlank(message = "A nova senha é obrigatória") @Size(max = 100, message = "A senha deve ter no maximo 100 caracteres") @Pattern(regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@$!%*?&])[A-Za-z\\d@$!%*?&]{8,}$", message = "A senha deve ter no mínimo 8 caracteres, conter ao menos uma letra maiúscula, uma letra minúscula, um número e um caractere especial") String newPassword,

        @Schema(description = "Confirmação da nova senha", example = "NovaSenha@123") @NotBlank(message = "A confirmação de senha é obrigatória") String confirmationPassword) {
}
