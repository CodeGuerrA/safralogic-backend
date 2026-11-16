package com.safralogic.backend.modules.user.api.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

/** Pedido de troca de e-mail: o endereço novo e a senha atual, que prova que quem pede é o dono. */
public record RequestEmailChangeRequest(
        @Schema(description = "Novo e-mail da conta", example = "joao@email.com")
        @NotBlank(message = "O email é obrigatório")
        @Email(message = "O email deve ser válido")
        @Size(max = 254, message = "O email deve ter no máximo 254 caracteres")
        String newEmail,

        @Schema(description = "Senha atual do usuário", example = "SenhaAtual@123")
        @NotBlank(message = "A senha atual é obrigatória")
        @Size(max = 100, message = "A senha deve ter no máximo 100 caracteres")
        String currentPassword
) {
}
