package com.safralogic.backend.modules.user.infrastructure.external.email.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Conteúdo do aviso enviado ao endereço ANTIGO depois que a troca de e-mail foi concluída.
 *
 * @param username     nome do usuário
 * @param newEmail     endereço que passou a ser o da conta
 * @param supportEmail contato do suporte; vazio quando não configurado
 */
public record EmailChangeCompletedContent(
        @NotBlank String username,
        @NotBlank String newEmail,
        String supportEmail) {
}
