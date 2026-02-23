package com.safralogic.backend.modules.user.infrastructure.external.email.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * DTO imutavel com o conteudo necessario para montar o email de boas-vindas.
 *
 * <p>Usado pela {@link WelcomeEmailStrategy} para popular as variaveis
 * do template {@code welcome-email.html}.</p>
 *
 * @param username          nome do usuario recem-criado
 * @param temporaryPassword senha temporaria gerada para o primeiro acesso
 *
 * @see WelcomeEmailStrategy
 */
public record WelcomeEmailContent(
        @NotBlank(message = "username nao pode ser vazio")
        String username,

        @NotBlank(message = "temporaryPassword nao pode ser vazio")
        String temporaryPassword
) {
}
