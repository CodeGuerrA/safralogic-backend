package com.safralogic.backend.modules.user.infrastructure.external.email.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Conteúdo do e-mail enviado ao endereço ATUAL quando alguém pede a troca de e-mail: confirmar e "não fui eu".
 *
 * @param username        nome do usuário
 * @param newEmail        endereço para o qual a troca foi pedida
 * @param confirmLink     link para confirmar a troca neste endereço (uso único)
 * @param cancelLink      link "não fui eu", que cancela a troca (uso único)
 * @param validityMinutes minutos até o pedido vencer sozinho
 */
public record EmailChangeCurrentAddressContent(
        @NotBlank String username,
        @NotBlank String newEmail,
        @NotBlank String confirmLink,
        @NotBlank String cancelLink,
        long validityMinutes) {
}
