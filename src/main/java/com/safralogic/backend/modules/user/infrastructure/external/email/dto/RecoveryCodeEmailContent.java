package com.safralogic.backend.modules.user.infrastructure.external.email.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * DTO imutavel com o conteudo necessario para montar o email de codigo de recuperacao.
 *
 * <p>Usado pela {@link RecoveryCodeEmailStrategy} para popular as variaveis
 * do template {@code recovery-code.html}.</p>
 *
 * @param username     nome do usuario que solicitou a recuperacao
 * @param recoveryCode codigo de 6 digitos para redefinir a senha
 *
 * @see RecoveryCodeEmailStrategy
 */
public record RecoveryCodeEmailContent(
        @NotBlank(message = "username nao pode ser vazio")
        String username,

        @NotBlank(message = "recoveryCode nao pode ser vazio")
        String recoveryCode
) {
}
