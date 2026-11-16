package com.safralogic.backend.modules.user.infrastructure.external.email.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Conteúdo do aviso enviado ao endereço ANTIGO quando alguém pede a troca de e-mail.
 *
 * @param username        nome do usuário
 * @param newEmail        endereço para o qual a troca foi pedida
 * @param cancelLink      link para cancelar a troca (uso único)
 * @param validityMinutes minutos até o pedido vencer sozinho
 */
public record EmailChangeNoticeContent(
        @NotBlank String username,
        @NotBlank String newEmail,
        @NotBlank String cancelLink,
        long validityMinutes) {
}
