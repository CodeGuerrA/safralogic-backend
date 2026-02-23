package com.safralogic.backend.modules.user.api.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.media.Schema;

public record UserInitialPasswordRequest(
        @Schema(description = "Username do usuario", example = "user") @NotBlank(message = "O username é obrigatório") String username,

        @Schema(description = "Nova senha permanente do usuario", example = "Senha@123") @NotBlank(message = "A nova senha é obrigatória") @Size(max = 100, message = "A senha deve ter no maximo 100 caracteres") @Pattern(regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@$!%*?&])[A-Za-z\\d@$!%*?&]{8,}$", message = "A senha deve ter no mínimo 8 caracteres, conter ao menos uma letra maiúscula, uma letra minúscula, um número e um caractere especial") String newPassword) {
}
