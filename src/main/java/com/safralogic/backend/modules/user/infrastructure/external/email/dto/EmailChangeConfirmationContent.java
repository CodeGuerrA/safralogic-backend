package com.safralogic.backend.modules.user.infrastructure.external.email.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Conteúdo do e-mail com o link para confirmar a troca, enviado ao endereço novo.
 *
 * @param username       nome do usuário
 * @param link           link de confirmação (uso único)
 * @param validityMinutes minutos de validade do link
 */
public record EmailChangeConfirmationContent(
        @NotBlank String username,
        @NotBlank String link,
        long validityMinutes) {
}
